package com.programmesport.adaptive

import android.app.Application
import android.content.*
import android.os.*
import com.programmesport.*
import java.lang.reflect.Proxy
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*

/** Android Messenger boundary only, with no app startup, native library, model or network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], manifest=Config.NONE, application=Application::class)
@LooperMode(LooperMode.Mode.LEGACY)
class RemoteBinderSendFailureTest {
    private class BindingContext : ContextWrapper(RuntimeEnvironment.getApplication()) {
        val attempts=mutableListOf<ServiceConnection>()
        val unbound=mutableListOf<ServiceConnection>()
        lateinit var next: () -> IBinder
        override fun bindService(intent:Intent,connection:ServiceConnection,flags:Int):Boolean {
            attempts+=connection; connection.onServiceConnected(null,next()); return true
        }
        override fun unbindService(connection:ServiceConnection) { unbound+=connection }
    }
    private fun binder(onSend: () -> Unit): IBinder = Proxy.newProxyInstance(
        IBinder::class.java.classLoader,arrayOf(IBinder::class.java)) { _,method,_ ->
        when(method.name) {
            "queryLocalInterface" -> null
            "getInterfaceDescriptor" -> "android.os.IMessenger"
            "transact" -> {onSend();true}
            "isBinderAlive","pingBinder" -> true
            "hashCode" -> 1
            "equals" -> false
            "toString" -> "SYNTHETIC binder"
            else -> null
        }
    } as IBinder
    private fun liveBinder():IBinder = Messenger(Handler(Looper.getMainLooper()) { request ->
        if(request.what==InferenceProtocol.MSG_PREPARE) request.replyTo.send(Message.obtain(null,InferenceProtocol.MSG_PREPARED).apply {
            data=Bundle().apply {
                putString(InferenceProtocol.KEY_REQUEST_ID,request.data.getString(InferenceProtocol.KEY_REQUEST_ID))
                putString(InferenceProtocol.KEY_REPLY,Codec.json.encodeToString(PrepareWire("SYNTHETIC CPU","fixture")))
            }
        })
        true
    }).binder
    private suspend fun prepare(client:RemoteInferenceClient)=client.prepare(
        ChatConversation("SYNTHETIC","",emptyList(),0),InferenceBudgets.PRUDENT,"cpu",32)
    private fun assertLost(failure:Throwable?) {
        assertTrue(failure.toString(),failure is LocalInferenceUnavailable)
        assertEquals(AssistantFallbackReason.ENGINE_PROCESS_LOST,(failure as LocalInferenceUnavailable).reason)
    }
    @Test fun deadSendUnbindsAndNextConversationGetsANewMessengerWithoutWaitingForAndroidCallback()=runBlocking {
        val context=BindingContext().apply {next={binder {throw DeadObjectException()}}}
        var notifications=0
        val client=RemoteInferenceClient(context) {notifications++}
        try {
            assertLost(runCatching {prepare(client)}.exceptionOrNull())
            assertEquals("dead messenger must be retired immediately",1,context.unbound.size)
            assertEquals(1,notifications)
            val old=context.attempts.single()
            context.next={liveBinder()}
            assertEquals("SYNTHETIC CPU",withTimeout(1000) {prepare(client)}.backend)
            assertEquals(2,context.attempts.size)
            old.onBindingDied(null)
            assertEquals("late death cannot retire fresh binding",1,context.unbound.size)
            assertEquals("SYNTHETIC CPU",withTimeout(1000) {prepare(client)}.backend)
        } finally {client.release()}
    }
    @Test fun failedSendAlsoTerminatesOtherRequestsOwnedByTheDeadProcess()=runBlocking {
        var sends=0
        val context=BindingContext().apply {next={binder {if(++sends>1)throw DeadObjectException()}}}
        val client=RemoteInferenceClient(context)
        val first=async(start=CoroutineStart.UNDISPATCHED) {runCatching {prepare(client)}.exceptionOrNull()}
        try {
            yield();assertEquals(1,sends);assertFalse(first.isCompleted)
            assertLost(runCatching {prepare(client)}.exceptionOrNull())
            yield()
            assertTrue("an accepted request cannot wait until timeout after confirmed binder death",first.isCompleted)
            assertLost(first.await())
        } finally {client.release();first.cancelAndJoin()}
    }
    @Test fun failedStopSignalCannotLeaveTheChatWaitingForAnImpossibleReply()=runBlocking {
        var sends=0
        val context=BindingContext().apply {next={binder {if(++sends>1)throw DeadObjectException()}}}
        val client=RemoteInferenceClient(context)
        val turn=async(start=CoroutineStart.UNDISPATCHED) {runCatching {
            client.chat(ChatConversation("SYNTHETIC","",emptyList(),0),"Question",InferenceBudgets.PRUDENT,"cpu",32) {}
        }.exceptionOrNull()}
        try {
            yield();assertEquals(1,sends)
            client.cancelChat();yield()
            assertTrue("Stop with a dead binder is failure, not an interrupted success or a timeout",turn.isCompleted)
            assertLost(turn.await())
            assertEquals(1,context.unbound.size)
        } finally {client.release();turn.cancelAndJoin()}
    }
    @Test fun oversizedTransactionDoesNotRetireOtherAcceptedRequests()=runBlocking {
        var sends=0;var notifications=0
        val context=BindingContext().apply {next={binder {if(++sends>1)throw TransactionTooLargeException()}}}
        val client=RemoteInferenceClient(context) {notifications++}
        val first=async(start=CoroutineStart.UNDISPATCHED) {runCatching {prepare(client)}.exceptionOrNull()}
        try {
            yield();assertEquals(1,sends)
            val failure=runCatching {prepare(client)}.exceptionOrNull()
            assertTrue(failure?.cause is TransactionTooLargeException)
            assertFalse(first.isCompleted)
            assertTrue(context.unbound.isEmpty())
            assertEquals(0,notifications)
        } finally {client.release();first.cancelAndJoin()}
    }
    @Test fun oldSendFailureCannotRetireANewerBindingOrItsPendingReply()=runBlocking {
        val context=BindingContext()
        lateinit var client:RemoteInferenceClient
        var retry:Deferred<PrepareWire>?=null
        var notifications=0
        context.next={binder {
            client.release()
            context.next={liveBinder()}
            retry=async(start=CoroutineStart.UNDISPATCHED) {prepare(client)}
            throw DeadObjectException()
        }}
        client=RemoteInferenceClient(context) {notifications++}
        try {
            assertLost(runCatching {prepare(client)}.exceptionOrNull())
            assertEquals("SYNTHETIC CPU",withTimeout(1000) {checkNotNull(retry).await()}.backend)
            assertEquals(2,context.attempts.size)
            assertEquals(1,context.unbound.size)
            assertEquals(0,notifications)
        } finally {client.release();retry?.cancelAndJoin()}
    }
    @Test fun rawSendFailureRetiresBindingWithoutInventingAProcessDeath()=runBlocking {
        val context=BindingContext().apply {next={binder {throw DeadObjectException()}}}
        val client=RemoteInferenceClient(context)
        try {
            val report=withTimeout(3000) {client.rawInfer("SYNTHETIC",1000,InferenceBudgets.PRUDENT)}
            assertEquals("ERROR",report.terminationReason)
            assertFalse(report.timedOut)
            assertFalse("Binder failure alone is not an Android process-death record",report.processDied)
            assertEquals(1,context.unbound.size)
        } finally {client.release()}
    }
}

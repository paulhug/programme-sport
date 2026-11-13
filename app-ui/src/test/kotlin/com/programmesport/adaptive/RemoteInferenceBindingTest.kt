package com.programmesport.adaptive

import android.content.*
import android.os.*
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@LooperMode(LooperMode.Mode.LEGACY)
class RemoteInferenceBindingTest {
    private class BindingContext : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        val attempts=mutableListOf<ServiceConnection>();val unbound=mutableListOf<ServiceConnection>()
        override fun bindService(intent:Intent,connection:ServiceConnection,flags:Int):Boolean { attempts+=connection;return true }
        override fun unbindService(connection:ServiceConnection) { unbound+=connection }
    }
    private suspend fun request(client:RemoteInferenceClient)=client.prepare(
        ChatConversation("SYNTHETIC", "", emptyList(), 0),InferenceBudgets.PRUDENT,"cpu",32)

    @Test fun aRequestCapturedBeforeReleaseCannotRegisterUnderTheFreshTransportGeneration() = runBlocking {
        val context = BindingContext(); val client = RemoteInferenceClient(context)
        val old = client.requestGeneration()
        client.release()
        try {
            val failure = runCatching { client.prepare(ChatConversation("SYNTHETIC", "", emptyList(), 0),
                InferenceBudgets.PRUDENT, "cpu", 32, expectedGeneration = old) }.exceptionOrNull()
            assertTrue(failure is LocalInferenceUnavailable)
            assertTrue("A retired runtime request must not bind a new process", context.attempts.isEmpty())
        } finally { client.release() }
    }

    @Test fun releaseDuringPayloadSerializationCannotSendAPreparationToTheRetiredMessenger() = runBlocking {
        val context = BindingContext(); val client = RemoteInferenceClient(context)
        val received = mutableListOf<Int>()
        val server = Messenger(Handler(Looper.getMainLooper()) { received += it.what; true })
        val replay = object : AbstractList<Pair<String, String>>() {
            override val size = 1
            override fun get(index: Int): Pair<String, String> {
                client.release()
                return "SYNTHETIC question" to "SYNTHETIC answer"
            }
        }
        val request = async(start = CoroutineStart.UNDISPATCHED) { runCatching {
            client.prepare(ChatConversation("SYNTHETIC", "", replay, 1), InferenceBudgets.PRUDENT, "cpu", 32)
        }.exceptionOrNull() }
        try {
            context.attempts.single().onServiceConnected(null, server.binder)
            assertTrue(withTimeout(5000) { request.await() } is LocalInferenceUnavailable)
            org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle()
            assertTrue("No late PREPARE may reload the released model", received.isEmpty())
        } finally { client.release(); request.cancelAndJoin() }
    }

    @Test fun deliberateReleaseIsNeverRecordedAsAProcessDeath() {
        val context = BindingContext(); val client = RemoteInferenceClient(context)
        client.release()
        val death = RemoteInferenceClient::class.java.getDeclaredField("lastProcessDeath").apply { isAccessible = true }.getLong(client)
        assertEquals(0L, death)
    }

    @Test fun cancelledBindingIsUnboundAndLateConnectionCannotResurrectIt()=runBlocking {
        val context=BindingContext();val client=RemoteInferenceClient(context)
        val job=async(start=CoroutineStart.UNDISPATCHED) {request(client)}
        assertEquals(1,context.attempts.size)
        val old=context.attempts.single()
        job.cancelAndJoin()
        assertEquals(listOf(old),context.unbound)
        old.onServiceConnected(null,Messenger(Handler(Looper.getMainLooper())).binder)
        val retry=async(start=CoroutineStart.UNDISPATCHED) {runCatching {request(client)}.exceptionOrNull()}
        assertEquals(2,context.attempts.size)
        old.onServiceConnected(null,Messenger(Handler(Looper.getMainLooper())).binder)
        assertFalse(retry.isCompleted)
        client.release()
        assertTrue(retry.await() is LocalInferenceUnavailable)
        assertEquals(2,context.unbound.size)
    }

    @Test fun bindingDeathWakesInitialWaiterAndAllowsFreshAttempt()=runBlocking {
        val context=BindingContext();val client=RemoteInferenceClient(context)
        val job=async(start=CoroutineStart.UNDISPATCHED) {runCatching {request(client)}.exceptionOrNull()}
        context.attempts.single().onBindingDied(null)
        assertEquals(AssistantFallbackReason.ENGINE_PROCESS_LOST,(job.await() as LocalInferenceUnavailable).reason)
        assertEquals(1,context.unbound.size)
        val retry=async(start=CoroutineStart.UNDISPATCHED) {runCatching {request(client)}.exceptionOrNull()}
        context.attempts.last().onNullBinding(null)
        assertEquals(AssistantFallbackReason.ENGINE_START_FAILED,(retry.await() as LocalInferenceUnavailable).reason)
        assertEquals(2,context.attempts.size);assertEquals(2,context.unbound.size)
        client.release();assertEquals(2,context.unbound.size)
    }

    @Test fun unavailableCallbackCannotSweepTheFreshRequestItStarts()=runBlocking {
        val context=BindingContext()
        lateinit var client:RemoteInferenceClient
        var retry:Deferred<Throwable?>?=null
        client=RemoteInferenceClient(context) {
            retry=async(start=CoroutineStart.UNDISPATCHED) {runCatching {request(client)}.exceptionOrNull()}
        }
        val first=async(start=CoroutineStart.UNDISPATCHED) {runCatching {request(client)}.exceptionOrNull()}
        val old=context.attempts.single()
        old.onServiceConnected(null,Messenger(Handler(Looper.getMainLooper())).binder)
        yield()
        try {
            old.onServiceDisconnected(null)
            assertEquals(AssistantFallbackReason.ENGINE_PROCESS_LOST,(first.await() as LocalInferenceUnavailable).reason)
            val fresh=checkNotNull(retry)
            assertFalse(fresh.isCompleted)
            assertEquals(2,context.attempts.size)
            context.attempts.last().onNullBinding(null)
            assertEquals(AssistantFallbackReason.ENGINE_START_FAILED,(fresh.await() as LocalInferenceUnavailable).reason)
        } finally {client.release()}
    }
    @Test fun connectionTimeoutUnbindsExactlyOnceAndDoesNotLeakIntoNextAttempt()=runBlocking {
        val context=BindingContext();val client=RemoteInferenceClient(context,bindTimeoutMs=25)
        val failure=runCatching {request(client)}.exceptionOrNull()
        assertTrue(failure is TimeoutCancellationException)
        assertEquals(1,context.attempts.size);assertEquals(context.attempts,context.unbound)
        client.release();assertEquals(1,context.unbound.size)
    }

    @Test fun releasingWhileTwoRequestsWaitCannotRebindTheRetiredRequest()=runBlocking {
        val context=BindingContext();val client=RemoteInferenceClient(context)
        val first=async(start=CoroutineStart.UNDISPATCHED) {runCatching {request(client)}.exceptionOrNull()}
        val queued=async(start=CoroutineStart.UNDISPATCHED) {runCatching {request(client)}.exceptionOrNull()}
        try {
            assertEquals(1,context.attempts.size)
            client.release()
            assertTrue(withTimeout(1000) {first.await()} is LocalInferenceUnavailable)
            yield()
            assertEquals("A queued request predating release must not start a new process",1,context.attempts.size)
            assertTrue(withTimeout(1000) {queued.await()} is LocalInferenceUnavailable)
            val fresh=async(start=CoroutineStart.UNDISPATCHED) {runCatching {request(client)}.exceptionOrNull()}
            assertEquals(2,context.attempts.size)
            client.release()
            assertTrue(fresh.await() is LocalInferenceUnavailable)
        } finally {client.release();first.cancelAndJoin();queued.cancelAndJoin()}
    }

    @Test fun refusedServiceIsAnErrorReportRatherThanAFabricatedTimeout()=runBlocking {
        val context=object:ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun bindService(intent:Intent,connection:ServiceConnection,flags:Int)=false
            override fun unbindService(connection:ServiceConnection) = Unit
        }
        val client=RemoteInferenceClient(context)
        try {
            val report=client.rawInfer("SYNTHETIC",1000,InferenceBudgets.PRUDENT)
            assertEquals("ERROR",report.terminationReason)
            assertFalse(report.timedOut);assertFalse(report.processDied)
            assertTrue(report.errorClass?.contains("LocalInferenceUnavailable")==true)
        } finally {client.release()}
    }

}

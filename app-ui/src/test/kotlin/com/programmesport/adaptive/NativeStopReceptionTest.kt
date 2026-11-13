package com.programmesport.adaptive

import android.app.Service
import android.content.*
import android.os.*
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*
import org.robolectric.android.controller.ServiceController

/** Actual service/client protocol, with only the native engine replaced. No weights/JNI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,
    instrumentedPackages=["com.programmesport.adaptive.NativeInferenceEngine"],
    shadows=[NativeStopReceptionTest.EngineShadow::class])
@LooperMode(LooperMode.Mode.LEGACY)
class NativeStopReceptionTest {
    internal class Scenario {
        val entered=CompletableDeferred<Unit>();val cancelled=CompletableDeferred<Unit>();val finish=CompletableDeferred<Unit>()
        var fragments:((String)->Unit)?=null
        var stop:NativeChatStop?=null
        var holdEntry:CompletableDeferred<Unit>?=null
        var emit=true
        var deferCancellationAttachment=false
        var fault:Throwable?=null
        var ownerCancelled=false
        val exited=CompletableDeferred<Unit>()
    }
    companion object {internal lateinit var scenario:Scenario}
    @Implements(NativeInferenceEngine::class,isInAndroidSdk=false)
    internal class EngineShadow {
        @Implementation
        suspend fun chat(conversation:ChatConversation,message:String,budget:InferenceBudget,preference:String,
            maxOutput:Int,expected:InferenceModelIdentity?,onEntered:()->Unit,stop:NativeChatStop,onChunk:(String)->Unit):ChatReply {
            val state=scenario
            state.stop=stop
            try {
                state.holdEntry?.await()
                if(stop.requested)return ChatReply("",stopped=true)
                onEntered();state.fragments=onChunk
                if(state.emit)onChunk("SYNTHETIC début.")
                state.entered.complete(Unit)
                if(!state.deferCancellationAttachment)stop.attach {state.cancelled.complete(Unit)}
                state.finish.await()
                state.fault?.let {throw it}
                return ChatReply(if(state.emit)"SYNTHETIC début." else "",ChatStats(backend="CPU"),stopped=stop.requested)
            } finally {state.ownerCancelled=!currentCoroutineContext().isActive;state.exited.complete(Unit)}
        }
        @Implementation fun cancel() {scenario.cancelled.complete(Unit)}
        @Implementation fun close()=Unit
    }
    private lateinit var controller:ServiceController<InferenceService>
    private lateinit var client:RemoteInferenceClient
    private var autoConnect=true
    private lateinit var connection:ServiceConnection
    private var destroyed=false
    private lateinit var binder:IBinder
    private val identity=InferenceModelIdentity("gemma4-e4b","SYNTHETIC-native-stop")
    @Before fun setup() {
        scenario=Scenario()
        controller=Robolectric.buildService(InferenceService::class.java).create()
        binder=checkNotNull(controller.get().onBind(Intent()))
        val context=object:ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun bindService(intent:Intent,connection:ServiceConnection,flags:Int):Boolean {
                this@NativeStopReceptionTest.connection=connection
                if(autoConnect)connection.onServiceConnected(ComponentName(this,InferenceService::class.java),binder)
                return true
            }
            override fun unbindService(connection:ServiceConnection)=Unit
        }
        client=RemoteInferenceClient(context)
    }
    @After fun cleanup() {client.release();if(!destroyed)controller.destroy()}
    private suspend fun until(condition:()->Boolean)=withTimeout(5000) {
        while(!condition()) {shadowOf(Looper.getMainLooper()).idle();delay(5)}
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun serviceMemoryPressureCancelsTheRequestWithoutReturningAFakeFailureOrAnotherModel() = runBlocking {
        scenario.emit = false
        val turn = async(start = CoroutineStart.UNDISPATCHED) { runCatching { ask() }.exceptionOrNull() }
        try {
            until { scenario.entered.isCompleted }
            controller.get().onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
            until { turn.isCompleted }
            assertTrue(turn.await() is CancellationException)
            until { scenario.exited.isCompleted }
            assertTrue(scenario.ownerCancelled)
        } finally { scenario.finish.complete(Unit); turn.cancelAndJoin() }
    }

    @Test fun forgettingAConversationRetiresItsInFlightNativeOwnerBeforeTheNextThread() = runBlocking {
        scenario.emit = false
        val turn = async(start = CoroutineStart.UNDISPATCHED) { runCatching { ask() }.exceptionOrNull() }
        try {
            until { scenario.entered.isCompleted }
            client.forget()
            until { turn.isCompleted }
            assertTrue(turn.await() is CancellationException)
            until { scenario.exited.isCompleted }
            assertTrue(scenario.ownerCancelled)
        } finally { scenario.finish.complete(Unit); turn.cancelAndJoin() }
    }
    @Test fun voluntaryStopReturnsPartialReplyInsteadOfAnAvailabilityError()=runBlocking {
        val chunks=mutableListOf<String>()
        val turn=async(start=CoroutineStart.UNDISPATCHED) {runCatching {
            client.chat(ChatConversation("SYNTHETIC","",emptyList(),0),"Question",InferenceBudgets.PRUDENT,"cpu",32,identity) {chunks+=it}
        }}
        until {scenario.entered.isCompleted && chunks.isNotEmpty()}
        client.cancelChat();until {scenario.cancelled.isCompleted}
        scenario.finish.complete(Unit);until {turn.isCompleted}
        val result=turn.await()
        assertNull("voluntary Stop must not become availability failure: ${result.exceptionOrNull()}",result.exceptionOrNull())
        val reply=result.getOrThrow();assertTrue(reply.stopped)
        assertEquals("SYNTHETIC début.",reply.text);assertEquals(identity,reply.modelIdentity)
        assertTrue(reply.toDomain().stopped);assertEquals(identity.modelId,reply.toDomain().modelId)
        scenario.fragments?.invoke("SYNTHETIC late");shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("SYNTHETIC début."),chunks)
    }
    private suspend fun ask(chunks:MutableList<String> = mutableListOf())=client.chat(
        ChatConversation("SYNTHETIC","",emptyList(),0),"Question",InferenceBudgets.PRUDENT,"cpu",32,identity) {chunks+=it}

    @Test fun stopBeforeBindingAndNativeEntryIsRememberedWithoutInventingText()=runBlocking {
        autoConnect=false;scenario.holdEntry=CompletableDeferred()
        val chunks=mutableListOf<String>()
        val turn=async(start=CoroutineStart.UNDISPATCHED) {ask(chunks)}
        client.cancelChat()
        connection.onServiceConnected(null,binder)
        until {scenario.stop?.requested==true}
        assertFalse(scenario.entered.isCompleted)
        scenario.holdEntry!!.complete(Unit);until {turn.isCompleted}
        val reply=turn.await()
        assertTrue(reply.stopped);assertTrue(reply.text.isEmpty());assertTrue(reply.backend.isEmpty())
        assertEquals(0,reply.decodeTokens);assertEquals(identity,reply.modelIdentity);assertTrue(chunks.isEmpty())
    }

    @Test fun lifecycleCancellationIsAbandonmentAndNeverAVoluntaryReply()=runBlocking {
        val turn=async(start=CoroutineStart.UNDISPATCHED) {ask()}
        until {scenario.entered.isCompleted}
        turn.cancelAndJoin();until {scenario.exited.isCompleted}
        assertTrue(turn.isCancelled);assertTrue(scenario.ownerCancelled)
        assertFalse(scenario.stop!!.requested)
    }

    @Test fun lifecycleAbandonmentRemainsRememberedUntilNativeStartupReturns()=runBlocking {
        scenario.deferCancellationAttachment=true
        val turn=async(start=CoroutineStart.UNDISPATCHED) {ask()}
        until {scenario.entered.isCompleted}
        turn.cancelAndJoin()
        val requests=InferenceService::class.java.getDeclaredField("requests").apply {isAccessible=true}
        until {scenario.exited.isCompleted && (requests.get(controller.get()) as Map<*,*>).isEmpty()}
        // NativeTaskWorker may still be starting JNI after the service coroutine has left.
        var nativeCancels=0
        scenario.stop!!.attach {nativeCancels++}
        assertEquals("abandonment must survive the service coroutine's finally",1,nativeCancels)
        assertFalse(scenario.stop!!.requested)
    }

    @Test fun nativeFailureDuringAStopRemainsAnError()=runBlocking {
        val turn=async(start=CoroutineStart.UNDISPATCHED) {runCatching {ask()}}
        until {scenario.entered.isCompleted}
        client.cancelChat();until {scenario.cancelled.isCompleted}
        scenario.fault=IllegalStateException("SYNTHETIC JNI failure")
        scenario.finish.complete(Unit);until {turn.isCompleted}
        val error=turn.await().exceptionOrNull() as LocalInferenceUnavailable
        assertEquals("SYNTHETIC JNI failure",error.message)
    }

    @Test fun serviceDeathIsNotReportedAsAStoppedSuccess()=runBlocking {
        val turn=async(start=CoroutineStart.UNDISPATCHED) {runCatching {ask()}}
        until {scenario.entered.isCompleted}
        controller.destroy();destroyed=true
        connection.onServiceDisconnected(null);until {turn.isCompleted}
        val error=turn.await().exceptionOrNull() as LocalInferenceUnavailable
        assertEquals(AssistantFallbackReason.ENGINE_PROCESS_LOST,error.reason)
    }

    @Test fun stoppedRequestCannotPublishIntoTheNextRequest()=runBlocking {
        val old=scenario
        val first=async(start=CoroutineStart.UNDISPATCHED) {ask()}
        until {old.entered.isCompleted};client.cancelChat();until {old.cancelled.isCompleted}
        old.finish.complete(Unit);until {first.isCompleted};assertTrue(first.await().stopped)
        scenario=Scenario();val next=mutableListOf<String>()
        val second=async(start=CoroutineStart.UNDISPATCHED) {ask(next)}
        until {scenario.entered.isCompleted}
        old.fragments!!.invoke("SYNTHETIC stale request")
        scenario.finish.complete(Unit);until {second.isCompleted}
        assertFalse(second.await().stopped);assertEquals(identity,second.await().modelIdentity)
        assertEquals(listOf("SYNTHETIC début."),next)
    }

    @Test fun terminalStreamKeepsPartialTextAndRejectsLateCallbacks() {
        val stop=NativeChatStop();val chunks=mutableListOf<String>()
        val stream=NativeChatStream(stop) {chunks+=it}
        stream.accept("FALAISE.");stop.request();stream.accept("not accepted after Stop")
        stream.complete(java.util.concurrent.CancellationException("SYNTHETIC native cancellation"))
        stream.accept("late");stream.complete(IllegalStateException("late error"))
        assertTrue(stream.await(100));assertTrue(stream.stopped);assertNull(stream.failure)
        assertEquals("FALAISE.",stream.text());assertEquals(listOf("FALAISE."),chunks)
    }

    @Test fun stopDoesNotTurnNativeErrorsOrUnrequestedCancellationIntoSuccess() {
        for(error in listOf(IllegalStateException("SYNTHETIC JNI error"),java.util.concurrent.CancellationException("SYNTHETIC unrequested"))) {
            val stop=NativeChatStop()
            if(error !is java.util.concurrent.CancellationException)stop.request()
            val stream=NativeChatStream(stop) {}
            stream.complete(error)
            assertFalse(stream.stopped);assertSame(error,stream.failure)
        }
    }

    @Test fun stopRacingAsyncStartupIsAppliedOnceAfterRegistration() {
        val stop=NativeChatStop();var cancelled=0
        stop.request();stop.attach {cancelled++};stop.request()
        assertEquals(1,cancelled)
        stop.finish();stop.request();assertEquals(1,cancelled)
    }

    @Test fun cancellationApiFailureIsNotMaskedByARequestedStop() {
        val stop=NativeChatStop();val failure=IllegalStateException("SYNTHETIC cancel JNI failure")
        stop.attach {throw failure};stop.request()
        val stream=NativeChatStream(stop) {}
        stream.complete(java.util.concurrent.CancellationException("SYNTHETIC late acknowledgement"))
        assertFalse(stream.stopped);assertSame(failure,stream.failure)
    }

}

package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class InferencePreparationRaceTest {
    @Test fun releasingAQueuedPreparationPreventsItFromEnteringOrReloadingTheEngine() = runBlocking {
        val engine = NativeInferenceEngine(ApplicationProvider.getApplicationContext<Context>())
        val gate = NativeInferenceEngine::class.java.getDeclaredField("mutex").apply { isAccessible = true }.get(engine) as Mutex
        var entries = 0
        gate.lock()
        val request = async(start = CoroutineStart.UNDISPATCHED) { runCatching {
            engine.prepare(ChatConversation("SYNTHETIC", "", emptyList(), 0), InferenceBudgets.PRUDENT, "cpu", 32,
                onEntered = { entries++ })
        }.exceptionOrNull() }
        try {
            engine.releaseEngine(); gate.unlock()
            assertTrue(withTimeout(5000) { request.await() } is CancellationException)
            assertEquals(0, entries)
        } finally { if (gate.isLocked) gate.unlock(); engine.close() }
    }

    @Test fun releasingAQueuedChatPreventsItsNativeEntryAndAnyLateFragment() = runBlocking {
        val engine = NativeInferenceEngine(ApplicationProvider.getApplicationContext<Context>())
        val gate = NativeInferenceEngine::class.java.getDeclaredField("mutex").apply { isAccessible = true }.get(engine) as Mutex
        var entries = 0; val chunks = mutableListOf<String>()
        gate.lock()
        val request = async(start = CoroutineStart.UNDISPATCHED) { runCatching {
            engine.chat(ChatConversation("SYNTHETIC", "", emptyList(), 0), "Question", InferenceBudgets.PRUDENT, "cpu", 32,
                onEntered = { entries++ }) { chunks += it }
        }.exceptionOrNull() }
        try {
            engine.releaseEngine(); gate.unlock()
            assertTrue(withTimeout(5000) { request.await() } is CancellationException)
            assertEquals(0, entries); assertTrue(chunks.isEmpty())
        } finally { if (gate.isLocked) gate.unlock(); engine.close() }
    }
    @Test fun messageWaitsForPreparationInsteadOfReportingAnUnavailableModel() = runBlocking {
        val engine = NativeInferenceEngine(ApplicationProvider.getApplicationContext<Context>())
        val field = NativeInferenceEngine::class.java.getDeclaredField("mutex").apply { isAccessible=true }
        val gate = field.get(engine) as Mutex
        gate.lock()
        val request = async(start=CoroutineStart.UNDISPATCHED) {
            try {
                engine.chat(ChatConversation("SYNTHETIC", "", emptyList(), 0), "Comment tu vas ?", InferenceBudgets.PRUDENT, "cpu", 32) {}
                null
            } catch (failure: LocalInferenceUnavailable) { failure.reason }
        }
        try {
            assertFalse("A queued conversation must not fail just because preparation holds the gate", request.isCompleted)
        } finally { gate.unlock() }
        assertEquals(AssistantFallbackReason.MODEL_NOT_INSTALLED, withTimeout(5000) { request.await() })
    }

    @Test fun cancellingAQueuedMessageDoesNotReleaseThePreparationGate() = runBlocking {
        val engine = NativeInferenceEngine(ApplicationProvider.getApplicationContext<Context>())
        val field = NativeInferenceEngine::class.java.getDeclaredField("mutex").apply { isAccessible=true }
        val gate = field.get(engine) as Mutex
        gate.lock()
        val request = launch(start=CoroutineStart.UNDISPATCHED) {
            engine.chat(ChatConversation("SYNTHETIC", "", emptyList(), 0), "Bonjour", InferenceBudgets.PRUDENT, "cpu", 32) {}
        }
        request.cancelAndJoin()
        assertTrue(gate.isLocked)
        gate.unlock()
    }
    @Test fun queuedPreparationCannotReturnAnUnverifiedBackendWhileAnotherRequestOwnsEngine()=runBlocking {
        val engine=NativeInferenceEngine(ApplicationProvider.getApplicationContext<Context>())
        val field=NativeInferenceEngine::class.java.getDeclaredField("mutex").apply {isAccessible=true}
        val gate=field.get(engine) as Mutex
        gate.lock()
        val request=async(start=CoroutineStart.UNDISPATCHED) {runCatching {
            engine.prepare(ChatConversation("SYNTHETIC", "", emptyList(), 0),InferenceBudgets.PRUDENT,"cpu",32)
        }.exceptionOrNull()}
        assertFalse(request.isCompleted);gate.unlock()
        assertEquals(AssistantFallbackReason.MODEL_NOT_INSTALLED,(request.await() as LocalInferenceUnavailable).reason)
    }

    @Test fun voluntaryStopBeforeEntryReturnsEmptyInterruptedResultWithoutOpeningAModel()=runBlocking {
        val engine=NativeInferenceEngine(ApplicationProvider.getApplicationContext<Context>())
        try {
            val stop=NativeChatStop().apply {request()}
            val reply=engine.chat(ChatConversation("SYNTHETIC","",emptyList(),0),"Question",InferenceBudgets.PRUDENT,"cpu",32,stop=stop) {}
            assertTrue(reply.stopped);assertTrue(reply.text.isEmpty());assertTrue(reply.stats.backend.isEmpty())
            val failure=runCatching {engine.chat(ChatConversation("SYNTHETIC","",emptyList(),0),"Question",InferenceBudgets.PRUDENT,"cpu",32) {}}.exceptionOrNull()
            assertEquals(AssistantFallbackReason.MODEL_NOT_INSTALLED,(failure as LocalInferenceUnavailable).reason)
        } finally {engine.close()}
    }

    @Test fun queuedVoluntaryStopDoesNotCancelThePreparationOwner()=runBlocking {
        val engine=NativeInferenceEngine(ApplicationProvider.getApplicationContext<Context>())
        val field=NativeInferenceEngine::class.java.getDeclaredField("mutex").apply {isAccessible=true}
        val gate=field.get(engine) as Mutex;gate.lock()
        val stop=NativeChatStop()
        val request=async(start=CoroutineStart.UNDISPATCHED) {engine.chat(
            ChatConversation("SYNTHETIC","",emptyList(),0),"Question",InferenceBudgets.PRUDENT,"cpu",32,stop=stop) {}}
        try {
            stop.request();assertTrue(gate.isLocked);assertFalse(request.isCompleted)
            gate.unlock();assertTrue(request.await().stopped)
        } finally {if(gate.isLocked)gate.unlock();engine.close()}
    }

}

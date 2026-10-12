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

}

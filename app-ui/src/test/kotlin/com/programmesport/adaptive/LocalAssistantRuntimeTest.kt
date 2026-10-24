package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The native engine never runs in this process (see NativeInferenceEngine/InferenceService):
 *  chat() must fail as an ordinary catchable exception, never crash the JVM/app, in every
 *  case where the isolated engine cannot be used — starting with "no model installed". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class LocalAssistantRuntimeTest {
    @Test fun `replacement view models share the application installation and memory owner`() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val first=AppModel(app);val next=AppModel(app)
        assertSame(first.localAssistant,next.localAssistant)
        assertSame(app.assistantRuntime,next.localAssistant)
        first.localAssistant.select(com.programmesport.LocalModels.MINISTRAL_3B)
        assertEquals(com.programmesport.LocalModels.MINISTRAL_3B.id,next.localAssistant.modelId)
        app.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        assertFalse(next.localAssistant.runtimeEvidence.value.modelLoaded)
        assertFalse(next.localAssistant.runtimeEvidence.value.inferenceOperational)
    }

    @Test fun `chat fails cleanly without crashing when no model is installed`() = runBlocking {
        val runtime = LocalAssistantRuntime(ApplicationProvider.getApplicationContext<Context>())
        assertFalse(runtime.installed())
        var caught: Throwable? = null
        try {
            runtime.chat(com.programmesport.ChatConversation("k", "préface", emptyList(), 0), "bonjour") {}
        } catch (t: Throwable) {
            caught = t
        }
        assertTrue("chat() must throw a typed, catchable exception when unavailable : $caught",
            caught is com.programmesport.LocalInferenceUnavailable)
    }

    @Test fun `preparing without a model is a no-op, and stop or forget never throw`() {
        val runtime = LocalAssistantRuntime(ApplicationProvider.getApplicationContext<Context>())
        runtime.prepare(com.programmesport.ChatConversation("k", "préface", emptyList(), 0))
        assertFalse(runtime.preparing.value)
        runtime.stop()
        runtime.forget()
    }

    @Test fun `releaseEngine and onTrimMemory never throw even without a bound service`() {
        val runtime = LocalAssistantRuntime(ApplicationProvider.getApplicationContext<Context>())
        runtime.releaseEngine()
        runtime.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
    }
}

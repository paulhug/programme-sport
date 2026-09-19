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
 *  interpret() must fail as an ordinary catchable exception, never crash the JVM/app, in every
 *  case where the isolated engine cannot be used — starting with "no model installed". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class LocalAssistantRuntimeTest {
    @Test fun `interpret fails cleanly without crashing when no model is installed`() = runBlocking {
        val runtime = LocalAssistantRuntime(ApplicationProvider.getApplicationContext<Context>())
        assertFalse(runtime.installed())
        var caught: Throwable? = null
        try {
            runtime.interpret("system", "bonjour")
        } catch (t: Throwable) {
            caught = t
        }
        assertNotNull("interpret() must throw a catchable exception, not crash, when unavailable", caught)
    }

    @Test fun `releaseEngine and onTrimMemory never throw even without a bound service`() {
        val runtime = LocalAssistantRuntime(ApplicationProvider.getApplicationContext<Context>())
        runtime.releaseEngine()
        runtime.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
    }
}

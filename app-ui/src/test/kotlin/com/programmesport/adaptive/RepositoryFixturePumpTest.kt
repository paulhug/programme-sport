package com.programmesport.adaptive

import android.os.Handler
import android.os.Looper
import androidx.compose.ui.test.junit4.createComposeRule
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class RepositoryFixturePumpTest {
    @get:Rule val compose = createComposeRule()

    @Test fun completedFixtureDoesNotRequireAnActiveMainProducerToStop() {
        // Before setContent, a fixture may need Main while callbacks keep arriving.
        // Its completion must not depend on making the entire UI queue empty.
        val handler = Handler(Looper.getMainLooper())
        val stopped = AtomicBoolean(false)
        val safetyStop = AtomicBoolean(false)
        val callbacks = AtomicInteger()
        val producer = object : Runnable {
            override fun run() {
                if (!stopped.get()) {
                    callbacks.incrementAndGet()
                    handler.post(this)
                }
            }
        }
        val safety = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "fixture-pump-safety").apply { isDaemon = true }
        }
        // Only a safety escape for a broken pump, not an assertion of UI latency.
        val escape = safety.schedule({
            safetyStop.set(true)
            stopped.set(true)
        }, 2, TimeUnit.SECONDS)
        try {
            handler.post(producer)
            val value = compose.repositoryFixture {
                withContext(Dispatchers.Main) { 42 }
            }
            assertEquals(42, value)
            assertTrue("Main callbacks must actually run", callbacks.get() > 0)
            assertFalse("Fixture completion required stopping the Main producer", safetyStop.get())
        } finally {
            stopped.set(true)
            handler.removeCallbacks(producer)
            escape.cancel(false)
            safety.shutdownNow()
        }
    }
}

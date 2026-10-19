package com.programmesport.adaptive

import android.os.Looper
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Vrais dispatchers/handler Robolectric, sans setMain, délai artificiel ni moteur visuel doublé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class VisualPreparationThreadTest {
    private fun pump(until: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!until() && System.nanoTime() < deadline) {
            pumpDueMainTask()
            Thread.yield()
        }
        assertTrue("La phase technique doit réellement terminer", until())
    }
    private fun close(scope: CoroutineScope) {
        scope.cancel()
        pump { scope.coroutineContext[Job]!!.isCompleted }
    }
    @Test fun calculationStaysOffMainAndPublicationReturnsToMainFromEitherCaller() {
        for (caller in listOf(Dispatchers.Default, Dispatchers.Main.immediate)) {
            val scope = CoroutineScope(SupervisorJob() + caller)
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            var published: String? = null
            try {
                val job = scope.async {
                    prepareVisual({
                        assertNotSame(Looper.getMainLooper(), Looper.myLooper())
                        assertNotSame(Looper.getMainLooper().thread, Thread.currentThread())
                        entered.complete(Unit)
                        release.await()
                        "SYNTHETIC prepared scene"
                    }) {
                        assertSame(Looper.getMainLooper(), Looper.myLooper())
                        assertSame(Looper.getMainLooper().thread, Thread.currentThread())
                        published = it
                    }
                }
                pump { entered.isCompleted || job.isCompleted }
                if (!entered.isCompleted) runBlocking { job.await() }
                assertTrue(entered.isCompleted)
                assertNull(published)
                release.complete(Unit)
                pump { job.isCompleted }
                runBlocking { job.await() } // Déjà terminé : ne bloque pas le looper.
                assertEquals("SYNTHETIC prepared scene", published)
            } finally { close(scope) }
        }
    }
    @Test fun cancellationDuringCalculationNeverPublishesAResult() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var publications = 0
        try {
            val job = scope.async {
                prepareVisual({ entered.complete(Unit); release.await(); 42 }) { publications++ }
            }
            pump { entered.isCompleted }
            job.cancel()
            release.complete(Unit)
            pump { job.isCompleted }
            assertTrue(job.isCancelled)
            assertEquals(0, publications)
        } finally { close(scope) }
    }
    @Test fun calculationFailureIsPropagatedWithoutPublishingAReplacement() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var publications = 0
        try {
            val job = scope.async {
                prepareVisual<Int>({ throw IllegalStateException("SYNTHETIC preparation refused") }) { publications++ }
            }
            pump { job.isCompleted }
            val error = runCatching { runBlocking { job.await() } }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(0, publications)
        } finally { close(scope) }
    }
}

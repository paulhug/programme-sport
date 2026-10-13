package com.programmesport.adaptive

import android.content.Context
import android.media.AudioManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class ShuttleAudioTest {
    @Before fun resetPreparationHooks() {
        ShuttlePreparationSync.beforeWave = null
        ShuttlePreparationSync.playbackQueued = null
        ShadowMediaPlayer.resetStaticState()
    }

    private fun audioTest(block: suspend CoroutineScope.() -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val result = scope.async(block = block)
        try {
            val until = System.nanoTime() + 5_000_000_000L
            while (!result.isCompleted && System.nanoTime() < until) {
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(10))
                Thread.sleep(5)
            }
            assertTrue("Audio operation did not finish", result.isCompleted)
            runBlocking { result.await() }
        } finally {
            scope.cancel()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun DeniedFocusMutedVolumeAndFocusLossNeverSilentlyResume(): Unit = audioTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audio = context.getSystemService(AudioManager::class.java)
        val shadow = shadowOf(audio)
        val original = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(12500, 0) }
        var failures = 0
        val player = ShuttlePlayer(context, { failures++ }, {})
        try {
            player.prepare(context, preview = true)
            shadow.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
            assertFalse(player.start())
            assertEquals(original, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            shadow.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            assertFalse(player.start())
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, maxOf(1, original), 0)
            assertTrue(player.start())
            val request = requireNotNull(shadow.lastAudioFocusRequest)
            requireNotNull(request.listener)
                .onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
            assertEquals(1, failures)
            assertFalse(player.start())
            assertEquals(request.audioFocusRequest, shadow.lastAbandonedAudioFocusRequest)
            assertTrue(context.cacheDir.listFiles().orEmpty().none { it.name.startsWith("leger-") })
        } finally {
            player.close()
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, original, 0)
            ShadowMediaPlayer.resetStaticState()
        }
    }

    @Test
    fun ClosingDuringAsynchronousPreparationCancelsItAndCannotStartLater() = audioTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // The old 100 ms delay landed in prepareAsync on API 34 and inside WAV generation on API 36.
        closeWhile(context, duringWave = true)
        closeWhile(context, duringWave = false)
    }

    private suspend fun CoroutineScope.closeWhile(context: Context, duringWave: Boolean) {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(12500, 60_000) }
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        if (duringWave) {
            ShuttlePreparationSync.beforeWave = {
                entered.complete(Unit)
                release.await()
            }
            ShuttlePreparationSync.playbackQueued = null
        } else {
            ShuttlePreparationSync.beforeWave = null
            ShuttlePreparationSync.playbackQueued = { entered.complete(Unit) }
        }
        var failures = 0
        var completions = 0
        val player = ShuttlePlayer(context, { failures++ }, { completions++ })
        try {
            val pending = async { player.prepare(context, preview = true) }
            entered.await()
            player.close()
            release.complete(Unit)
            var cancelled = false
            try {
                pending.await()
            } catch (_: CancellationException) {
                cancelled = true
            }
            assertTrue("preparation must cancel when the player closes", cancelled)
            shadowOf(Looper.getMainLooper()).idle()
            player.deliverLateCallbacksForTest()
            assertEquals(0, failures)
            assertEquals(0, completions)
            assertFalse(player.start())
            assertTrue(context.cacheDir.listFiles().orEmpty().none { it.name.startsWith("leger-") })
        } finally {
            release.complete(Unit)
            ShuttlePreparationSync.beforeWave = null
            ShuttlePreparationSync.playbackQueued = null
            player.close()
            ShadowMediaPlayer.resetStaticState()
        }
    }
}

package com.programmesport.adaptive

import android.content.Context
import android.media.AudioManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class ShuttleAudioTest {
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
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(12500, 60000) }
        val player = ShuttlePlayer(context, {}, {})
        try {
            val pending = async { player.prepare(context, preview = true) }
            delay(100)
            player.close()
            var cancelled = false
            try {
                pending.await()
            } catch (_: CancellationException) {
                cancelled = true
            }
            assertTrue(cancelled)
            assertFalse(player.start())
            assertTrue(context.cacheDir.listFiles().orEmpty().none { it.name.startsWith("leger-") })
        } finally {
            player.close()
            ShadowMediaPlayer.resetStaticState()
        }
    }
}

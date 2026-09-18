package com.programmesport.adaptive

import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToneGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class BenchmarkAudioFocusTest {
    @Test
    fun DeniedFocusStaysSilentAndFocusLossOrCloseReleasePlaybackWithoutChangingVolume() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audio = context.getSystemService(AudioManager::class.java)
        val shadow = shadowOf(audio)
        val volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val count = ShadowToneGenerator.getPlayedTones().size
        val player = BenchmarkTone(context)
        shadow.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        assertFalse(player.play())
        assertEquals(count, ShadowToneGenerator.getPlayedTones().size)
        shadow.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        assertTrue(player.play(end = true))
        assertEquals(count + 1, ShadowToneGenerator.getPlayedTones().size)
        val request = requireNotNull(shadow.lastAudioFocusRequest)
        requireNotNull(request.listener).onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        assertEquals(request.audioFocusRequest, shadow.lastAbandonedAudioFocusRequest)
        player.close()
        assertFalse(player.play())
        assertEquals(count + 1, ShadowToneGenerator.getPlayedTones().size)
        assertEquals(volume, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
}

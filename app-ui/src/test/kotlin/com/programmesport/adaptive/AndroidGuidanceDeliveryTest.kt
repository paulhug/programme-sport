package com.programmesport.adaptive

import android.media.AudioManager
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import com.programmesport.nav.CourseCues
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowTextToSpeech

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class AndroidGuidanceDeliveryTest {
    private val app get() = ApplicationProvider.getApplicationContext<TestSportApplication>()
    private fun cue(text: String, priority: CourseCues.Priority = CourseCues.Priority.NORMAL) = CourseCues.Cue(
        text, CourseCues.Kind.WAYPOINT_REACHED, priority, text, null, null, null,
        setOf(CourseCues.Channel.SPEECH), null)

    @Test fun postedProgrammeVoiceAndVibrationAreDiscardedAfterRecordingStops() {
        val pulses = mutableListOf<CourseCues.Haptic>()
        val out = AndroidGuidanceOutput(app) { pulses += it }
        Thread {
            out.warmUp()
            out.speakProgram(cue("Ancien bloc"))
            out.hapticProgram(CourseCues.Haptic.CONFIRM)
            out.silence()
        }.apply { start(); join() }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(AndroidGuidanceOutput.Voice.NOT_STARTED, out.voice.value)
        assertTrue(pulses.isEmpty())
    }

    @Test fun programmePauseKeepsNavigationCueAndPendingPulsePreferenceIsReadAtDelivery() {
        val pulses = mutableListOf<CourseCues.Haptic>()
        val out = AndroidGuidanceOutput(app) { pulses += it }
        Thread {
            out.hapticProgram(CourseCues.Haptic.CONFIRM)
            out.pauseProgram()
            out.haptic(CourseCues.Haptic.WARN)
        }.apply { start(); join() }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf(CourseCues.Haptic.WARN), pulses)
        out.pause()
        Thread { out.hapticProgram(CourseCues.Haptic.CONFIRM) }.apply { start(); join() }
        out.vibrationAllowed = false
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, pulses.size)
        out.silence()
    }

    @Test fun criticalNavigationCannotBeInterruptedByProgrammeOrOrdinaryNavigation() {
        ShadowTextToSpeech.addVoice(Voice("local-fr", Locale.FRANCE, Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false, emptySet()))
        val out = AndroidGuidanceOutput(app)
        out.warmUp()
        val tts = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        tts.onInitListener.onInit(TextToSpeech.SUCCESS)
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(app.getSystemService(AudioManager::class.java)).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        out.speak(cue("Reviens sur le parcours", CourseCues.Priority.CRITICAL))
        out.speakProgram(cue("Bloc suivant"))
        out.speak(cue("Repère ordinaire"))
        out.pauseProgram()
        assertEquals(listOf("Reviens sur le parcours"), tts.spokenTextList)
        assertFalse(tts.isStopped)
        out.silence()
        assertTrue(tts.isStopped)
    }
}

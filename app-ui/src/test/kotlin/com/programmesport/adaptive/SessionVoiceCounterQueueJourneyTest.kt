package com.programmesport.adaptive

import android.media.AudioManager
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

/** Actual local TTS admission; no assertion of device audibility. Written, not run locally. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class SessionVoiceCounterQueueJourneyTest {
    private val app get() = ApplicationProvider.getApplicationContext<TestSportApplication>()
    private val at = BenchmarkClock(1800000000000, 1000, "boot")
    private val step = Step("work", "front_plank", Block.CORE, 2, seconds = 60, rest = 30, instruction = "", purpose = "")
    private fun prepare() {
        ShadowTextToSpeech.addVoice(Voice("local-counter-fr", Locale.FRANCE, Voice.QUALITY_NORMAL,
            Voice.LATENCY_NORMAL, false, emptySet()))
        shadowOf(app.getSystemService(AudioManager::class.java)).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
    }
    private fun init() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).also {
        it.onInitListener.onInit(TextToSpeech.SUCCESS)
        shadowOf(Looper.getMainLooper()).idle()
    }
    private fun source() = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(step)), at.wall, at)

    @Test fun delayedInitDropsTheOldSecondButKeepsReadyConsentAndFreshReplayWithoutAnActivity() {
        prepare()
        var clock = at
        val source = source().copy(stage = Stage.REST, timer = Timer(at.wall, at.mono, at.boot, 60))
        val coach = SessionVoiceCoach(app, { source }, { clock })
        try {
            coach.enable(source, clock) { "Planche" }
            clock = at.copy(mono = at.mono + 2000, wall = at.wall + 2000)
            val tts = init()
            assertTrue(tts.spokenTextList.isEmpty())
            assertTrue(coach.enabled(source.id))
            assertEquals(SessionVoiceCoach.Voice.READY, coach.voice.value)
            coach.update(source, clock, { "Planche" }, explicit = true)
            assertEquals(1, tts.spokenTextList.size)
            assertTrue(tts.spokenTextList.single().toString().contains("58 secondes"))
            assertFalse(tts.spokenTextList.single().toString().contains("1 minute"))
            assertTrue(source.actual.isEmpty())
            assertEquals(60, source.timer!!.seconds)
        } finally { coach.disable() }
    }

    @Test fun newTimedWorkSourceCancelsAnOlderCounterAndReadsCurrentPausedOrUnknownState() {
        prepare()
        var clock = at
        var source = source().copy(workTimer = Timer(at.wall, at.mono, at.boot, 60))
        val coach = SessionVoiceCoach(app, { source }, { clock })
        try {
            coach.enable(source, clock) { "Planche" }
            source = source.copy(workTimer = source.workTimer!!.copy(frozen = 45))
            val tts = init()
            assertTrue(tts.spokenTextList.isEmpty())
            assertEquals(SessionVoiceCoach.Voice.READY, coach.voice.value)
            coach.update(source, clock, { "Planche" }, explicit = true)
            assertTrue(tts.spokenTextList.last().toString().contains("en pause"))
            assertTrue(tts.spokenTextList.last().toString().contains("45 secondes"))
            source = source.copy(workTimer = source.workTimer!!.copy(frozen = null, boot = "unknown-origin"))
            clock = clock.copy(mono = clock.mono + 1000)
            coach.update(source, clock, { "Planche" }, explicit = true)
            assertTrue(tts.spokenTextList.last().toString().contains("chronomètre inconnu"))
            assertTrue(source.actual.isEmpty())
            coach.disable()
            val count = tts.spokenTextList.size
            coach.update(source, clock, { "Planche" }, explicit = true)
            assertEquals(count, tts.spokenTextList.size)
        } finally { coach.disable() }
    }
}

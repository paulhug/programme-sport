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

/** Real local output and reducer. Device audibility is not asserted by this SDK test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class SessionVoiceSourceJourneyTest {
    private val app get() = ApplicationProvider.getApplicationContext<TestSportApplication>()
    private val at = BenchmarkClock(1_800_000_000_000L, 1000, "SYNTHETIC-boot")
    private val step = Step("step", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60,
        instruction = "Consigne synthétique", purpose = "Guidage synthétique")
    private fun session() = SessionReducer.start("s", Plan("p", "Séance", "strength", listOf(step)), at.wall, at)
    private fun prepare() {
        ShadowTextToSpeech.addVoice(Voice("local-training-fr", Locale.FRANCE, Voice.QUALITY_NORMAL,
            Voice.LATENCY_NORMAL, false, emptySet()))
        shadowOf(app.getSystemService(AudioManager::class.java)).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
    }
    private fun init() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).also {
        it.onInitListener.onInit(TextToSpeech.SUCCESS)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun pendingVoiceIsNotDeliveredAfterCanonicalPauseEvenBeforeCoachObserverRuns() {
        prepare()
        var current = session()
        val coach = SessionVoiceCoach(app, { current }, { at })
        try {
            coach.enable(current, at) { "Pompes" }
            current = SessionReducer.apply(current, Action("pause", current.id, ActionKind.PAUSE, at.wall, at.mono, at.boot))
            val tts = init()
            assertTrue(tts.spokenTextList.isEmpty())
            assertTrue(current.actual.isEmpty())
            coach.update(current, at, { "Pompes" }, explicit = true)
            assertEquals(1, tts.spokenTextList.size)
            assertTrue(tts.spokenTextList.single().toString().contains("pause"))
        } finally { coach.disable() }
    }

    @Test fun initializationAfterRestDeadlineCannotSpeakOldRestButExplicitReplayUsesElapsedState() {
        prepare()
        var clock = at
        val current = session().copy(stage = Stage.REST, timer = Timer(at.wall, at.mono, at.boot, 2))
        val coach = SessionVoiceCoach(app, { current }, { clock })
        try {
            coach.enable(current, clock) { "Pompes" }
            clock = at.copy(mono = at.mono + 2000, wall = at.wall + 2000)
            val tts = init()
            assertTrue(tts.spokenTextList.isEmpty())
            coach.update(current, clock, { "Pompes" }, explicit = true)
            assertEquals(1, tts.spokenTextList.size)
            assertTrue(tts.spokenTextList.single().toString().contains("écoulé"))
            assertTrue(current.actual.isEmpty())
            assertNull(current.finished)
        } finally { coach.disable() }
    }

    @Test fun currentSessionGuidanceWorksWithoutAnActivityAndStaleUpdateCannotRetireNewInstruction() {
        prepare()
        var current = session()
        val coach = SessionVoiceCoach(app, { current }, { at })
        try {
            val old = current
            coach.enable(current, at) { "Pompes" }
            val tts = init()
            assertEquals(1, tts.spokenTextList.size)
            current = current.copy(plan = current.plan.copy(steps = listOf(step.copy(reps = 6))))
            coach.update(current, at, { "Pompes" }, explicit = true)
            assertTrue(tts.spokenTextList.last().toString().contains("6 répétitions"))
            val count = tts.spokenTextList.size
            coach.update(old, at, { "Pompes" }, explicit = true)
            assertEquals(count, tts.spokenTextList.size)
            assertFalse(tts.isStopped)
            assertTrue(coach.enabled(current.id))
            coach.disable()
            coach.update(current, at, { "Pompes" }, explicit = true)
            assertEquals(count, tts.spokenTextList.size)
        } finally { coach.disable() }
    }
}

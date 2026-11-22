package com.programmesport.adaptive

import com.programmesport.Block
import com.programmesport.Plan
import com.programmesport.Step
import com.programmesport.nav.CourseCues
import com.programmesport.outing.*
import java.nio.file.Files
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Synthetic fixes through the real recording owner: never a session completion or an invented GPS dose. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class OutdoorProgrammeGuidanceChainTest {
    private class MemoryJournal : OutingPersistence {
        val entries = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { entries.getOrPut(id) { mutableListOf() } += line }
        override fun lines(id: String) = entries[id]?.toList().orEmpty()
        override fun ids() = entries.keys.toList()
        override fun delete(id: String) = entries.remove(id) != null
    }
    private class Heard : GuidanceOutput {
        val programme = mutableListOf<CourseCues.Cue>()
        val pulses = mutableListOf<CourseCues.Haptic>()
        var pauses = 0
        var programmePauses = 0
        var stops = 0
        var failVoice = false
        override fun speak(cue: CourseCues.Cue) { error("Programme must use its own shared-output lane") }
        override fun speakProgram(cue: CourseCues.Cue) {
            if (failVoice) throw IllegalStateException("synthetic voice failure")
            programme += cue
        }
        override fun haptic(pattern: CourseCues.Haptic) { pulses += pattern }
        override fun pause() { pauses++ }
        override fun pauseProgram() { programmePauses++ }
        override fun silence() { stops++ }
    }
    private var time = Instant.parse("2026-11-13T10:00:00Z")
    private val journal = MemoryJournal()
    private val heard = Heard()
    private val guidance = OutdoorGuidanceRuntime(Files.createTempDirectory("programme-guidance").toFile(), { time }).also { it.output = heard }
    private val recording = OutdoorRecordingRuntime(OutingStore(journal)) { time }.also { it.guidance = guidance }
    private val plan = Plan("programme-a", "Deux blocs", "run", listOf(
        Step("run", "run", Block.MAIN, 2, seconds = 10, rest = 5, paceLow = 300, paceHigh = 310,
            instruction = "Course contrôlée", purpose = "Allure")))
    private suspend fun start() {
        recording.refresh()
        recording.start(OutdoorKind.RUN, "Synthétique", null, null, true, true)
        guidance.startProgramPace(plan, recording.state.value.metadata!!.id)
    }
    private suspend fun fix(seconds: Long, latitude: Double = 45.0, accuracy: Double = 5.0) {
        time = time.plusSeconds(seconds)
        recording.accept(latitude, 6.0, time, accuracy, null)
    }

    @Test fun pauseResumeRejectedFixAndFinishUseOnlyMeasuredContinuityAndOriginalRecording() = runBlocking {
        start()
        val id = recording.state.value.metadata!!.id
        assertTrue(heard.programme.single().textFr.contains("5:00 à 5:10/km"))
        fix(0); fix(5, 45.00005)
        assertEquals(5_000L, guidance.programPace.state.value.elapsedMs)
        recording.pause()
        fix(60, 45.001)
        assertEquals(5_000L, guidance.programPace.state.value.elapsedMs)
        recording.resume(true, true)
        fix(1, 45.001)
        fix(5, 45.00105)
        assertEquals(1, guidance.programPace.state.value.index)
        assertTrue(heard.programme.last().textFr.contains("Récupération"))
        fix(5, 45.0011, 500.0)
        assertEquals(1, guidance.programPace.state.value.index)
        fix(5, 45.00115)
        assertEquals(0L, guidance.programPace.state.value.elapsedMs)
        fix(5, 45.0012)
        assertEquals(2, guidance.programPace.state.value.index)
        recording.finish()
        val count = heard.programme.size
        guidance.onFix(45.1, 6.0, time.plusSeconds(100).toEpochMilli(), 5.0, 5000.0, SampleUse.ACCEPTED, id)
        assertEquals(count, heard.programme.size)
        assertEquals(id, guidance.programPace.lastReading.value!!.recordingId)
        assertFalse(guidance.programPace.lastReading.value!!.finished)
        assertEquals(listOf(id), journal.ids())
        assertEquals(OutdoorRecordingPhase.FINISHED, recording.state.value.phase)
        assertTrue(heard.stops >= 2) // new-record cleanup and canonical STOP
    }

    @Test fun programmeOnlyGuidancePauseAndOldRecordingFixCannotAdvanceOrReplaceTheSession() = runBlocking {
        start(); fix(0); fix(5)
        val id = recording.state.value.metadata!!.id
        guidance.pauseGuidance()
        guidance.startProgramPace(plan.copy(id = "replacement"), id)
        fix(10)
        assertEquals("programme-a", guidance.programPace.state.value.planId)
        assertEquals(5_000L, guidance.programPace.state.value.elapsedMs)
        guidance.resumeGuidance()
        guidance.onFix(45.0, 6.0, time.plusSeconds(5).toEpochMilli(), 5.0, 1000.0, SampleUse.ACCEPTED, "old-recording")
        fix(5)
        assertEquals(5_000L, guidance.programPace.state.value.elapsedMs)
        fix(5)
        assertEquals(1, guidance.programPace.state.value.index)
        guidance.pauseGuidance()
        recording.finish()
        recording.start(OutdoorKind.RUN, "Nouvelle sortie", null, null, true, true)
        assertFalse(guidance.state.value.pausedByUser)
        val nextId = recording.state.value.metadata!!.id
        guidance.startProgramPace(plan, nextId)
        val before = heard.programme.size
        guidance.onFix(45.0, 6.0, time.toEpochMilli(), 5.0, 0.0, SampleUse.ACCEPTED, id)
        assertEquals(before, heard.programme.size)
        assertEquals(nextId, guidance.programPace.state.value.recordingId)
    }

    @Test fun voicePreferenceOrVoiceFailureKeepsIndependentHapticsAndRecording() = runBlocking {
        guidance.preferences(false, true, true)
        start()
        assertTrue(heard.programme.isEmpty())
        assertEquals(1, heard.pulses.size)
        guidance.preferences(true, true, true)
        heard.failVoice = true
        fix(0); fix(10)
        assertEquals(2, heard.pulses.size)
        assertEquals(OutdoorGuidanceRuntime.ANNOUNCE_FAILED, guidance.state.value.message)
        assertEquals(OutdoorRecordingPhase.RECORDING, recording.state.value.phase)
        assertEquals(1, guidance.programPace.state.value.index)
    }

    @Test fun mutingProgrammeSurvivesReplacementWithoutStoppingItsMeasuredProgress() = runBlocking {
        start(); fix(0)
        guidance.muteProgramAnnouncements(true)
        val before = heard.programme.size
        fix(10)
        assertEquals(1, guidance.programPace.state.value.index)
        assertEquals(before, heard.programme.size)
        val stopped = heard.stops
        guidance.startProgramPace(plan.copy(id = "replacement"), recording.state.value.metadata!!.id)
        assertTrue(guidance.programPace.state.value.announcementsMuted)
        assertEquals(before, heard.programme.size)
        assertEquals("Muting programme must not silence route output", stopped, heard.stops)
        guidance.muteProgramAnnouncements(false)
        // A stationary fix within two seconds is DUPLICATE, so cannot anchor the new dose.
        fix(3)
        assertEquals(SampleUse.STILL, recording.store.loadRecording(recording.state.value.metadata!!.id)!!.samples.last().use)
        fix(10)
        assertEquals(before + 1, heard.programme.size)
        assertTrue(heard.programme.last().key.contains("replacement"))
    }

    @Test fun permissionInterruptionCancelsOutputAndResumingDoesNotCountTheUnobservedPeriod() = runBlocking {
        start(); fix(0); fix(5)
        val before = heard.programme.size
        val pauses = heard.pauses
        recording.interrupt("Autorisation retirée")
        assertEquals(pauses + 1, heard.pauses)
        assertEquals(OutdoorRecordingPhase.INTERRUPTED, recording.state.value.phase)
        fix(60)
        assertEquals(before, heard.programme.size)
        assertEquals(5_000L, guidance.programPace.state.value.elapsedMs)
        recording.resume(true, true)
        fix(1)
        assertEquals(5_000L, guidance.programPace.state.value.elapsedMs)
        fix(5)
        assertEquals(before + 1, heard.programme.size)
        assertEquals(1, guidance.programPace.state.value.index)
    }
}

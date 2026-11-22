package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.experience.ambition.SessionScene
import com.programmesport.programme.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class FirstProgramReferenceBindingTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val phrase = "Je veux faire 140 kg au développé couché"
    private val settings = Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))
    private fun facts(activities: List<Activity> = emptyList()): PathFacts {
        val heads = listOf(Entry("settings-r", "preferences", "settings", now, now, "UTC", Codec.json.encodeToString(settings))) +
            pack.equipment.map { Entry("equipment-${it.id}-r", it.id, "equipment", now, now, "UTC", Codec.json.encodeToString(it.copy(confirmed = true))) } +
            activities.map { Entry("activity-${it.id}-r", it.id, "activity", it.at, now, "UTC", Codec.json.encodeToString(it)) }
        return AmbitionAdoption.facts(pack, heads, now).copy(understandingConfirmed = true)
    }
    private fun read(facts: PathFacts): Pair<FirstProgramReferenceRead, PathProject> {
        val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts)
        val sessions = project.sessions.map { SessionScene(it, it.plan.name, emptyList(), "Option réelle : ${it.envelope?.civilDay}") }
        val sheet = ProgramSheet.parse(phrase, LocalDate.of(2026, 11, 13), pack.exercises)
        val references = ProgramReferences.read(sheet, facts.journal.input, facts.journal.tests, now)
        return FirstProgramReferenceBinding.read(references, sessions) to project
    }
    @Test fun unknownStrengthKeepsTheExactCanonicalCalibrationCandidateAndNeverSetsAStartingCharge() {
        val facts = facts()
        val (reading, project) = read(facts)
        assertEquals(listOf("Développé couché"), reading.unknownLabels)
        val measurement = reading.measurementSessions.first().candidate
        assertSame(project.sessions.single { it.id == measurement.id }, measurement)
        assertTrue(measurement.plan.calibration)
        val bench = measurement.plan.steps.single { it.exercise == "bench" }
        assertEquals(LoadKind.EQUIPMENT_UNKNOWN, bench.load.kind)
        assertNull(bench.load.kg)
        assertTrue(facts.journal.input.activities.isEmpty())
        assertNotNull(measurement.envelope)
    }
    @Test fun recordedComparableWorkRemovesTheUnknownStateAndDoesNotKeepAskingForTheSameLevel() {
        val sets = (1..3).map { SetResult("synthetic-set-$it", "synthetic-step", "bench", Block.MAIN, it, now - 86_400_000,
            Load(LoadKind.BAR_TOTAL, 80.0, "bar20", 20.0), reps = 5, rir = 2, techniqueOk = true) }
        val activity = Activity("synthetic-source", "strength", now - 86_400_000, "UTC", duration = 1800, sources = emptyList(), sets = sets)
        val (reading, _) = read(facts(listOf(activity)))
        assertTrue(reading.unknownLabels.isEmpty())
        assertTrue(reading.measurementSessions.isEmpty())
    }
    @Test fun anUnrelatedCalibrationCannotBeAdvertisedAsMeasuringTheNamedExercise() {
        val (reading, project) = read(facts())
        val original = reading.measurementSessions.first()
        val unrelated = original.copy(candidate = original.candidate.copy(id = "synthetic-unrelated",
            plan = original.candidate.plan.copy(steps = original.candidate.plan.steps.map { it.copy(exercise = "squat") })))
        val sheet = ProgramSheet.parse(phrase, LocalDate.of(2026, 11, 13), pack.exercises)
        val references = ProgramReferences.read(sheet, facts().journal.input, emptyList(), now)
        val filtered = FirstProgramReferenceBinding.read(references, listOf(unrelated))
        assertTrue(filtered.measurementSessions.isEmpty())
        assertEquals(reading.unknownLabels, filtered.unknownLabels)
        assertTrue(project.sessions.isNotEmpty())
    }
}

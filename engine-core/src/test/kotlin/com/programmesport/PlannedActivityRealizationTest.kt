package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class PlannedActivityRealizationTest {
    private val now = 1794561600000L
    private val step = Step("prescribed", "bench", Block.MAIN, 3, reps = 10,
        load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 60, instruction = "Prévu", purpose = "Prescrit")
    private val source = Source(Origin.IMPORTED, "SYNTHETIC_PRIVATE_PLAN_SOURCE", "plan-source", now - 1000, SourceDataDomain.HEALTH)
    private fun planned() = Activity("planned", "strength", now + 3600000, "Europe/Paris", duration = 3600, distanceM = 10000.0,
        rpe = 8.0, carriedKg = 20.0, sources = listOf(source),
        sets = listOf(SetResult("not-a-result", step.id, step.exercise, Block.MAIN, 1, now, step.load, reps = 10)),
        targets = listOf(step), planned = mapOf(step.id to 3), state = ActivityState.PLANNED,
        context = "pain", notes = "Prescription, pas compte rendu", corrected = true,
        fieldSources = mapOf("duration" to source, "distanceM" to source, "sport" to source), rawObservationIds = setOf("raw-plan"),
        conflicts = mapOf("duration" to listOf(3600.0, 3700.0)), reviewState = ReviewState.TO_REVIEW,
        activeDuration = 3300, effortContinuity = EffortContinuity.CONTINUOUS, course = ActivityCourseRef("course", now))

    @Test fun prescriptionNeverBecomesObservedMeasurementsOrSetsByDefault() {
        val expected = planned()
        val draft = PlannedActivityRealization.prepare(expected, now, "UTC")
        assertEquals(expected, draft.source); assertEquals(ActivityState.PLANNED, draft.source.state)
        val value = draft.initial
        assertEquals(expected.id, value.id); assertEquals(now, value.at); assertEquals("UTC", value.zone)
        assertEquals(ActivityState.COMPLETED, value.state)
        assertNull(value.duration); assertNull(value.distanceM); assertNull(value.rpe); assertNull(value.carriedKg)
        assertNull(value.activeDuration); assertTrue(value.sets.isEmpty()); assertNull(value.notes)
        assertEquals("normal", value.context); assertEquals(EffortContinuity.PAR_DEFAULT, value.effortContinuity)
        assertFalse(value.corrected); assertTrue(value.conflicts.isEmpty())
        assertEquals(expected.targets, value.targets); assertEquals(expected.planned, value.planned); assertEquals(expected.course, value.course)
        assertEquals(expected.sources, value.sources); assertEquals(expected.rawObservationIds, value.rawObservationIds)
        assertFalse(value.fieldSources.containsKey("duration")); assertFalse(value.fieldSources.containsKey("distanceM"))
        assertTrue(AssistantModelPrivacy.containsHealth(value)) // No fabricated public provenance from a private plan.
    }
    @Test fun bothExpectedAndDisplayFreezeTheExactMutablePrescriptionBeforeAnyLateEdit() {
        val targets = mutableListOf(step)
        val rawIds = mutableSetOf("raw-plan")
        val expected = planned().copy(targets = targets, rawObservationIds = rawIds)
        val draft = PlannedActivityRealization.prepare(expected, now)
        targets.clear(); rawIds.clear()
        assertEquals(listOf(step), draft.source.targets); assertEquals(listOf(step), draft.initial.targets)
        assertEquals(setOf("raw-plan"), draft.source.rawObservationIds); assertEquals(setOf("raw-plan"), draft.initial.rawObservationIds)
    }
    @Test fun reloadingAChangedPlanStillProducesUnknownRealizedValuesAndKeepsItsNewRawSource() {
        val changed = planned().copy(duration = 9000, distanceM = 21097.0, targets = listOf(step.copy(sets = 5)))
        val refreshed = PlannedActivityRealization.prepare(changed, now)
        assertEquals(changed, refreshed.source); assertNull(refreshed.initial.duration); assertNull(refreshed.initial.distanceM)
        assertTrue(refreshed.initial.sets.isEmpty()); assertEquals(5, refreshed.initial.targets.single().sets)
        assertEquals(now, refreshed.initial.at)
    }
    @Test fun anExistingRealizationOrCancelledSourceCannotStartASecondRealization() {
        for (state in ActivityState.entries.filter { it != ActivityState.PLANNED }) {
            try { PlannedActivityRealization.prepare(planned().copy(state = state), now); fail("Only RAW PLANNED is admissible") }
            catch (_: IllegalArgumentException) { }
        }
    }
    @Test fun preservedPrescriptionTargetsCannotCreateAnExerciseReferenceWithoutAnEnteredResult() {
        val pack = ContentPack.load()
        val value = PlannedActivityRealization.prepare(planned(), now).initial
        val sheet = com.programmesport.programme.ProgramSheet.parse("Développé couché 140 kg (actuellement 60 kg)",
            java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.of("Europe/Paris")).toLocalDate(), pack.exercises)
        val input = Input(listOf(value), emptyList(), emptyList(), pack.equipment, Settings())
        val reading = com.programmesport.programme.ProgramProgress.read(sheet, input, emptyList(), now).single()
        assertTrue(reading.points.isEmpty())
        assertEquals(listOf(step), value.targets)
        assertEquals(mapOf(step.id to 3), value.planned)
    }
}

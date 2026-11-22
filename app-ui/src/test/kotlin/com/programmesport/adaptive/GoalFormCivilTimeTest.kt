package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class GoalFormCivilTimeTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Australia/Sydney")
    private val now = Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val spec = ExerciseGoalSpec("pullup", GoalMeasure.REPS, Load(LoadKind.BODYWEIGHT))

    @Test fun creatingAnExerciseTargetUsesTheFormsZoneRatherThanTheDeviceDefault() {
        val draft = ExerciseGoalDraft(null, spec, pack, zone)
        draft.withoutTarget = false
        draft.updateTarget("20")
        draft.due = "20/11/2026"
        val saved = draft.goal(emptyList(), now)
        assertEquals(LocalDate.of(2026, 11, 20).atStartOfDay(zone).toInstant().toEpochMilli(), saved.deadline)
        assertNotEquals(LocalDate.of(2026, 11, 20).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli(), saved.deadline)
        assertEquals(20.0, saved.target)
        assertEquals(spec, saved.exerciseTarget)
    }

    @Test fun editingAnotherFieldPreservesTheExactDeadlineAndBaselineInstants() {
        val deadline = Instant.parse("2026-11-19T16:31:42.123Z").toEpochMilli()
        val baselineAt = Instant.parse("2026-10-25T01:30:42.456Z").toEpochMilli()
        val old = Goal("goal", "Tractions", "pull", "exercise_pullup_reps", 20.0, "répétitions",
            1.0, deadline, GoalStatus.ACTIVE, now - 1, now - 1,
            baseline = 6.0, baselineAt = baselineAt, exerciseTarget = spec)
        val draft = ExerciseGoalDraft(old, null, pack, zone)
        draft.name = "Tractions strictes"
        val saved = draft.goal(emptyList(), now)
        assertEquals("Tractions strictes", saved.name)
        assertEquals(deadline, saved.deadline)
        assertEquals(old.baseline, saved.baseline)
        assertEquals(baselineAt, saved.baselineAt)
        assertEquals(old.exerciseTarget, saved.exerciseTarget)
    }

    @Test fun ambiguousAndMissingMeasurementHoursNeedAnExplicitNewTime() {
        val clock = GoalFormCivilTime(ZoneId.of("Europe/Paris"))
        for (text in listOf("2026-03-29 02:30", "2026-10-25 02:30")) {
            try { clock.parseMeasuredAt(text); fail("An ambiguous or nonexistent hour must not choose an offset") }
            catch (_: IllegalArgumentException) { }
        }
        val original = Instant.parse("2026-10-25T01:30:42.456Z").toEpochMilli()
        val unchanged = clock.measuredAt(original)
        assertEquals(original, ObservationFormValues.measuredAt(original, unchanged, unchanged, clock::parseMeasuredAt))
        assertEquals(Instant.parse("2026-10-25T02:30:00Z").toEpochMilli(), clock.parseMeasuredAt("2026-10-25 03:30"))
    }
}

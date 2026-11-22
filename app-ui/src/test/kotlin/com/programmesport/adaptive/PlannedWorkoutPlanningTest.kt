package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PlannedWorkoutPlanningTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val plan = pack.templates.first { it.id == "foundation" }
    private fun activity(at: Long = now + 86_400_000) = Activity("synthetic-planned", plan.sport, at, zone.id,
        sources = listOf(Source(Origin.MANUAL, "SYNTHETIC programme", at = now, recordId = "planner:${plan.id}")),
        targets = plan.steps, state = ActivityState.PLANNED)

    @Test fun canonicalPlannedSourcesRemainVisibleAlthoughTheyAreExcludedFromTrainingEvidence() {
        val planned = activity()
        val entry = Entry("activity-revision", planned.id, "activity", planned.at, now, zone.id, Codec.json.encodeToString(planned))
        val snapshot = SportJournalSnapshot.fromCurrent(pack, listOf(entry))
        assertTrue(snapshot.input.activities.isEmpty())
        val canonical = SportPlanningBinding.canonicalActivities(snapshot)
        val row = PlannedWorkoutPlanning.rows(canonical, zone).single()
        assertEquals(planned, row.expected)
        assertEquals("SYNTHETIC programme", row.titleFr)
        assertNull(row.protectedReason)
        assertNull(row.expected.duration) // An unknown duration stays unknown.
    }

    @Test fun completedStartedCancelledAndCourseRecordsCannotBecomeDraggablePrescriptions() {
        val source = activity()
        for (state in ActivityState.entries.filter { it != ActivityState.PLANNED }) {
            assertNotNull(PlannedWorkoutPlanning.protectedReason(source.copy(state = state)))
            assertTrue(PlannedWorkoutPlanning.rows(listOf(source.copy(state = state)), zone).isEmpty())
        }
        val course = source.copy(course = ActivityCourseRef("synthetic-course", now))
        assertNotNull(PlannedWorkoutPlanning.protectedReason(course))
        assertTrue(PlannedWorkoutPlanning.rows(listOf(course), zone).isEmpty())
        assertNotNull(PlannedWorkoutPlanning.protectedReason(source.copy(targets = emptyList())))
        val step = source.targets.first()
        val withResult = source.copy(sets = listOf(SetResult("synthetic-set", step.id, step.exercise, step.block, 1, now, step.load)))
        assertNotNull(PlannedWorkoutPlanning.protectedReason(withResult))
    }

    @Test fun aDayDropRetainsWallTimeMillisecondsPrescriptionAndIdentityAcrossAnOffsetChange() {
        val source = activity(Instant.parse("2027-03-27T17:23:14.567Z").toEpochMilli())
        val draft = PlannedWorkoutPlanning.draft(source, LocalDate.parse("2027-03-28"), zone)
        assertEquals(source, draft.expected)
        assertEquals("18:23:14.567", draft.timeText)
        val check = draft.check(now)
        assertNull(check.error)
        assertEquals(Instant.parse("2027-03-28T16:23:14.567Z").toEpochMilli(), check.at)
        assertEquals(source.targets, draft.expected.targets)
        assertEquals(source.sources, draft.expected.sources)
        assertEquals(source.id, draft.expected.id)
        assertEquals(source.at, draft.expected.at)
    }

    @Test fun springGapIsRefusedAndAutumnFoldRequiresAnExplicitOffset() {
        val source = activity()
        val gap = PlannedWorkoutMoveDraft(source, "2027-03-28", "02:30", zone.id).check(now)
        assertNull(gap.at)
        assertTrue(gap.error!!.contains("n'existe pas"))
        val fold = PlannedWorkoutMoveDraft(source, "2027-10-31", "02:30:12.345", zone.id)
        val ambiguous = fold.check(now)
        assertNull(ambiguous.at)
        assertEquals(listOf(7200, 3600), ambiguous.offsets.map { it.totalSeconds })
        val earlier = fold.copy(offsetSeconds = 7200).check(now)
        val later = fold.copy(offsetSeconds = 3600).check(now)
        assertEquals(3_600_000L, later.at!! - earlier.at!!)
        assertEquals(Instant.parse("2027-10-31T00:30:12.345Z").toEpochMilli(), earlier.at)
        assertEquals(Instant.parse("2027-10-31T01:30:12.345Z").toEpochMilli(), later.at)
    }

    @Test fun invalidDatesPastTimeAndExcessPrecisionCannotPrepareAMove() {
        val source = activity()
        for ((date, time) in listOf("2027-02-29" to "18:00", "2026-11-12" to "18:00", "2027-11-13" to "25:00", "2027-11-13" to "18:00:00.123456")) {
            assertNull(PlannedWorkoutMoveDraft(source, date, time, zone.id).check(now).at)
        }
        val unchanged = PlannedWorkoutPlanning.draft(source, Instant.ofEpochMilli(source.at).atZone(zone).toLocalDate(), zone)
        assertNull(unchanged.check(now).at)
    }
}

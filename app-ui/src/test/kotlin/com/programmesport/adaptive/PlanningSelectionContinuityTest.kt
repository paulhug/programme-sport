package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.planning.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class PlanningSelectionContinuityTest {
    private val now = Instant.parse("2027-11-08T08:00:00Z").toEpochMilli()
    private val day = LocalDate.of(2027, 11, 8)
    private val row = ProposedRow("same-slot", now, "08:00", "SYNTHETIC proposition", "Séance", "SYNTHETIC raison", true, "same-plan")
    @Test fun aSlotKeyCannotAuthorizeANewCandidateCivilDayZoneOrJournalRevision() {
        val selected = PlanningRowSelection(row, listOf("head"), "UTC", day, emptyList(), null)
        assertTrue(selected.current(listOf(row), listOf("head"), "UTC", day))
        assertFalse(selected.current(listOf(row.copy(titleFr = "SYNTHETIC autre candidat")), listOf("head"), "UTC", day))
        assertFalse(selected.current(listOf(row), listOf("new-head"), "UTC", day))
        assertFalse(selected.current(listOf(row), listOf("head"), "Europe/Paris", day))
        assertFalse(selected.current(listOf(row), listOf("head"), "UTC", day.plusDays(1)))
    }
    @Test fun theExistingEngineProposalMustMatchTheWholePrescriptionEvenWhenPlanAndSlotIdsAreUnchanged() {
        val pack = ContentPack.load()
        val goal = Goal("g", "SYNTHETIC poussée", "push", "general_push", null, "", 1.0, null, GoalStatus.ACTIVE, now, now)
        val input = Input(emptyList(), listOf(goal), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings(timeZoneId = "UTC"))
        val offered = SessionOnDemand.propose(pack, input, now, SessionOnDemandRequest(SessionKind.STRENGTH, 45, false, emptySet(), now))
        val plan = requireNotNull(offered.plan) { offered.blockers.joinToString() }
        val proposal = SportPlanner.ProposedSession(SportPlanner.FreeSlot(day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), 8 * 60, 45, now), offered, "SYNTHETIC placement")
        val displayed = row.copy(planId = plan.plan.id)
        val selected = PlanningRowSelection(displayed, listOf("head"), "UTC", day, emptyList(), proposal)
        assertEquals(proposal, selected.proposal(listOf(proposal)))
        val changed = proposal.copy(proposal = offered.copy(plan = plan.copy(plan = plan.plan.copy(
            steps = plan.plan.steps.mapIndexed { index, step -> if (index == 0) step.copy(sets = step.sets + 1) else step }))))
        assertEquals(proposal.slot, changed.slot); assertEquals(plan.plan.id, changed.proposal.plan!!.plan.id)
        assertNull(selected.proposal(listOf(changed)))
        assertEquals(plan.plan, selected.plan)
    }
    @Test fun oldWriteAndPreparationCallbacksCannotSettleTheExplicitRetry() {
        val writes = PlanningWriteContinuity()
        val first = requireNotNull(writes.begin(1, EngagementDraft(), MoveDraft("09/11/2027", "18:30"), "source"))
        writes.fail(first, "SYNTHETIC refus")
        val retry = requireNotNull(writes.begin(1, EngagementDraft(), MoveDraft("10/11/2027", "18:30"), "source"))
        writes.accepted(first, "Ancien reçu", emptyList(), emptyList(), listOf("old"))
        assertSame(retry, writes.pending); assertNull(writes.receipt.value)
        writes.accepted(retry, "Reçu exact", emptyList(), emptyList(), listOf("current"))
        assertSame(retry, writes.completed); assertEquals("Reçu exact", writes.receipt.value)
        val source = Activity("planned", "strength", now + 3600000, "UTC", sources = emptyList(), state = ActivityState.PLANNED)
        val draft = PlannedWorkoutMoveDraft(source, "2027-11-10", "18:30", "UTC")
        val reviews = PlanningWorkoutReviewContinuity()
        val previous = requireNotNull(reviews.begin(2, draft)); reviews.fail(previous, "SYNTHETIC refus")
        val current = requireNotNull(reviews.begin(2, draft.copy(timeText = "19:00")))
        reviews.prepared(previous); assertSame(current, reviews.pending); assertNull(reviews.ready)
        reviews.prepared(current); assertSame(current, reviews.ready)
        val starts = PlanningSessionStartContinuity()
        val oldStart = starts.begin(3, "old-source")
        val currentStart = starts.begin(4, "current-source")
        starts.accepted(oldStart); assertNull(starts.completed)
        starts.accepted(currentStart); assertSame(currentStart, starts.completed)
        assertFalse(starts.consume(5, "new-editor")) // A real old success cannot close another opening.
        starts.accepted(currentStart); assertNull(starts.completed) // The delivered receipt cannot replay.
    }
    @Test fun aLateEpochFenceRollsBackBothTheCourseChangeAndItsImplicitExistingTimezonePreferenceWrite() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val course = SportEngagement("course", "SYNTHETIC cours", "swim", SportEngagement.Recurrence.RECURRENT,
                dayIso = 2, startMinute = 18 * 60 + 30, minutes = 60, zoneId = "America/New_York")
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings()), now)
            repo.saveSportEngagement(course)
            val before = repo.current(); var checks = 0
            try {
                repo.replaceSportEngagements(listOf(course), listOf(course.copy(minutes = 90)), course.zoneId) {
                    if (++checks == 2) throw IllegalArgumentException("SYNTHETIC generation changed")
                }
                fail("Late source fence must refuse")
            } catch (_: IllegalArgumentException) { }
            assertEquals(before, repo.current())
            val state = repo.sportSnapshot(ContentPack.load())
            assertEquals(listOf(course), state.engagements); assertNull(state.input.settings.timeZoneId)
            assertTrue(state.input.activities.isEmpty()); assertTrue(state.tests.isEmpty())
        } finally { db.close() }
    }
}

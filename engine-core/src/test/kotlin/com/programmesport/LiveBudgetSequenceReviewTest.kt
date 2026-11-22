package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class LiveBudgetSequenceReviewTest {
    @Test fun replayUsesCanonicalEditsAndOneValidUndoRestoresTheWholeReviewedPlan() {
        val f = BudgetSequenceFixture()
        val p = f.proposal()
        val review = LiveBudgetAdaptation.review(f.pack, f.input, f.source, p, 12, LiveBudgetBasis.REMAINING, f.clock, f.clock)
        val next = LiveBudgetAdaptation.replay(f.pack, f.input, review, f.clock, listOf("edit-one", "edit-two"))
        assertEquals(p.finalPlan, next.plan)
        assertEquals(f.source.actual, next.actual)
        assertEquals(f.source.current, next.current)
        assertEquals(f.source.stage, next.stage)
        assertEquals(f.source.timer, next.timer)
        assertEquals(f.source.workTimer, next.workTimer)
        assertEquals(f.source.pending, next.pending)
        assertEquals(f.source.done, next.done)
        assertEquals(f.source.actions + setOf("edit-one", "edit-two"), next.actions)
        assertEquals(2, next.timelineActions.count { it.kind == ActionKind.EDIT_PLAN })
        assertEquals(next.plan, next.timelineActions.last().prescriptionAfter)
        assertTrue(LiveSessionEditing.validUndo(next))
        assertTrue(LiveSessionEditing.canUndo(next))
        assertEquals(f.source.plan, next.planUndo!!.plan)
        val undone = SessionReducer.apply(next, Action("undo-budget", next.id, ActionKind.UNDO_PLAN_EDIT,
            f.clock.wall + 100, f.clock.mono + 100, f.clock.boot))
        assertEquals(f.source.plan, undone.plan)
        assertEquals(f.source.actual, undone.actual)
        assertEquals(f.source.current, undone.current)
        assertEquals(f.source.timer, undone.timer)
        assertEquals(f.source.retired, undone.retired)
        assertEquals(f.source.skipped, undone.skipped)
        assertNull(undone.finished)
        assertEquals(120_100L, SessionTime.reading(undone, f.clock.copy(mono = f.clock.mono + 100, wall = f.clock.wall + 100)).exactMillis)
    }

    @Test fun totalAndRemainingBudgetsAreRecheckedAtReplayWithoutRestartingTheirOrigin() {
        val f = BudgetSequenceFixture()
        val p = f.proposal(basis = LiveBudgetBasis.TOTAL)
        assertEquals(2, p.edits.size)
        assertTrue(p.estimatedRemainingSeconds!! < 600)
        val review = LiveBudgetAdaptation.review(f.pack, f.input, f.source, p, 12, LiveBudgetBasis.TOTAL, f.clock, f.clock)
        val later = f.clock.copy(mono = f.clock.mono + 1, wall = f.clock.wall - 3_600_000)
        val result = LiveBudgetAdaptation.replay(f.pack, f.input, review, later, listOf("one", "two"))
        assertEquals(p.finalPlan, result.plan)
        assertEquals(f.source.actual, result.actual)
        val expired = f.clock.copy(mono = f.clock.mono + 720_000, wall = f.clock.wall + 720_000)
        assertThrows(IllegalArgumentException::class.java) {
            LiveBudgetAdaptation.replay(f.pack, f.input, review, expired, listOf("late-one", "late-two"))
        }
        assertNull(f.source.finished)
    }

    @Test fun changedFactsTamperedPlansAndRepeatedActionIdsRefuseTheWholeSequence() {
        val f = BudgetSequenceFixture()
        val p = f.proposal()
        val review = LiveBudgetAdaptation.review(f.pack, f.input, f.source, p, 12, LiveBudgetBasis.REMAINING, f.clock, f.clock)
        val changed = SessionReducer.apply(f.source, Action("correction", f.source.id, ActionKind.EDIT_RESULT,
            f.clock.wall, f.clock.mono, f.clock.boot, f.actual.copy(rpe = 7.5), f.actual.id))
        assertThrows(IllegalArgumentException::class.java) {
            LiveBudgetAdaptation.review(f.pack, f.input, changed, p, 12, LiveBudgetBasis.REMAINING, f.clock, f.clock)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LiveBudgetAdaptation.replay(f.pack, f.input, review, f.clock, listOf("one", "two"), current = changed)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LiveBudgetAdaptation.replay(f.pack, f.input, review.copy(finalPlan = review.finalPlan.copy(name = "Autre plan")), f.clock, listOf("one", "two"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            LiveBudgetAdaptation.replay(f.pack, f.input, review, f.clock, listOf("same", "same"))
        }
        assertEquals(listOf(f.actual.copy(rpe = 7.5)), changed.actual)
        assertEquals(f.source.plan, changed.plan)
        assertEquals(f.source.timer, changed.timer)
        assertFalse(changed.actions.any { it == "one" || it == "two" })
    }

    @Test fun aFollowingActionMakesTheAggregateUndoUnavailableWithoutChangingItsFacts() {
        val f = BudgetSequenceFixture()
        val p = f.proposal()
        val review = LiveBudgetAdaptation.review(f.pack, f.input, f.source, p, 12, LiveBudgetBasis.REMAINING, f.clock, f.clock)
        val next = LiveBudgetAdaptation.replay(f.pack, f.input, review, f.clock, listOf("one", "two"))
        val ready = SessionReducer.apply(next, Action("ready", next.id, ActionKind.READY,
            f.clock.wall + 100, f.clock.mono + 100, f.clock.boot))
        assertFalse(LiveSessionEditing.canUndo(ready))
        assertEquals(next.actual, ready.actual)
        assertThrows(IllegalArgumentException::class.java) {
            SessionReducer.apply(ready, Action("old-undo", ready.id, ActionKind.UNDO_PLAN_EDIT,
                f.clock.wall + 200, f.clock.mono + 200, f.clock.boot))
        }
    }

    @Test fun boundsAndPrerequisitesRefuseWithoutReturningAPartialApplicablePlan() {
        val f = BudgetSequenceFixture()
        val prerequisite = f.futures[1].copy(dependsOn = setOf(f.futures[0].id))
        val source = f.source.copy(plan = f.plan.copy(steps = f.plan.steps.map { if (it.id == prerequisite.id) prerequisite else it }))
        val blocked = f.proposal(source)
        assertTrue(blocked.edits.isEmpty())
        assertNull(blocked.finalPlan)
        assertNotNull(blocked.unavailableFr)
        val many = BudgetSequenceFixture(9)
        val limited = many.proposal(minutes = 5)
        assertTrue(limited.edits.isEmpty())
        assertNull(limited.finalPlan)
        assertNotNull(limited.unavailableFr)
        assertEquals(listOf(many.actual), many.source.actual)
        assertEquals(many.plan, many.source.plan)
    }
}

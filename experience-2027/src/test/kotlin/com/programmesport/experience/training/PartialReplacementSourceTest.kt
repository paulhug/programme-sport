package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

/** Actual reducer edit/validation/correction; preserving a source never authorizes undo. */
class PartialReplacementSourceTest {
    private val clock = BenchmarkClock(1800000000000, 10000, "partial-replacement")
    private val old = Step("old", "bench", Block.MAIN, 3, reps = 8, rest = 90,
        load = Load(LoadKind.BAR_TOTAL, 55.125, "bar20", 20.125), instruction = "", purpose = "")
    private val replacement = old.copy(id = "replacement", exercise = "wall_pushup", sets = 2, reps = 6,
        load = Load(LoadKind.BODYWEIGHT))
    private val actual = SetResult("actual-bench", old.id, old.exercise, old.block, 1, clock.wall + 1000,
        old.load.copy(kg = 50.0625), reps = 7, rpe = 7.125)
    private fun act(s: Session, kind: ActionKind, tick: Int, result: SetResult? = null, target: String? = null, edit: PlanEdit? = null) =
        SessionReducer.apply(s, Action("action-$tick", s.id, kind, clock.wall + tick * 1000, clock.mono + tick * 1000, clock.boot, result, target, edit))
    private fun source(): Session {
        val s = SessionReducer.start("session", Plan("plan", "Source synthétique", "strength", listOf(old)), clock.wall, clock)
        return act(s, ActionKind.VALIDATE, 1, actual)
    }
    private fun scene(s: Session) = LiveSessions.scene(LiveInputs(s, emptyMap(), ProbeClock(clock.wall + 10000, clock.mono + 10000, clock.boot)))
    private fun adapted() = act(source(), ActionKind.EDIT_PLAN, 2,
        edit = PlanEdit(PlanEditKind.REPLACE, old.id, replacement))

    @Test fun replacingOnlyTheFutureDoseKeepsTheActualOldExerciseReadableButDoesNotOfferUndoOrBorrowItsLoad() {
        val before = source()
        assertTrue(scene(before).actions.undoLast)
        val changed = adapted()
        assertEquals(before.actual, changed.actual)
        assertEquals(before.timer, changed.timer)
        assertTrue(old.id in changed.retired)
        val live = scene(changed)
        assertFalse(live.actions.undoLast)
        val kept = requireNotNull(live.lastSet)
        assertEquals(actual, kept.result)
        assertTrue(kept.textFr.contains("50,0625")); assertTrue(kept.textFr.contains("7,125"))
        assertEquals(old.exercise, kept.result.exercise)
        assertEquals(listOf(actual.id), live.rail.single { it.id == old.id }.results.map { it.resultId })
        assertTrue(live.rail.single { it.id == replacement.id }.results.isEmpty())
        val ready = act(changed, ActionKind.READY, 3)
        val work = scene(ready).focus as Focus.Work
        assertEquals(replacement.id, work.step.id); assertEquals(1, work.ordinal)
        assertEquals(Load(LoadKind.BODYWEIGHT), work.draft.load)
        assertFalse(work.draft.loadFromPrevious)
        val fresh = requireNotNull(work.draft.withReps(5).withRpe(8.125).build("actual-wall", clock.wall + 4000))
        val recorded = act(ready, ActionKind.VALIDATE, 4, fresh)
        assertEquals(listOf(actual, fresh), recorded.actual)
        assertEquals(actual, recorded.actual.first())
        assertEquals(fresh, scene(recorded).lastSet?.result)
        assertTrue(scene(recorded).actions.undoLast)
        val finished = act(recorded, ActionKind.ABORT, 5)
        val report = TrainingReports.of(finished, emptyMap(), DurationView.Unknown("origine non fournie"), ZoneOffset.UTC)
        assertEquals(listOf(actual.id), report.lines.single { it.stepId == old.id }.sets.map { it.resultId })
        assertEquals(listOf(fresh.id), report.lines.single { it.stepId == replacement.id }.sets.map { it.resultId })
        assertEquals(LineStatus.RETIRED, report.lines.single { it.stepId == old.id }.status)
        assertEquals(3, TrainingReports.retainedSets(finished)) // One retained fact + two future prescribed sets.
    }

    @Test fun correctingTheRetiredSourceUpdatesItsReadableFactWithoutReactivatingItAndUndoingTheAdaptationPreservesTheOriginalFact() {
        val changed = adapted()
        val corrected = actual.copy(reps = 6, rpe = 8.125)
        val after = act(changed, ActionKind.EDIT_RESULT, 3, corrected, actual.id)
        assertEquals(corrected, scene(after).lastSet?.result)
        assertFalse(scene(after).actions.undoLast)
        assertTrue(old.id in after.retired)
        assertEquals(changed.plan, after.plan)
        assertEquals(changed.timer, after.timer)
        assertEquals(actual.id, after.actual.single().id); assertEquals(actual.at, after.actual.single().at)
        val undone = act(changed, ActionKind.UNDO_PLAN_EDIT, 3)
        assertEquals(source().plan, undone.plan)
        assertEquals(listOf(actual), undone.actual)
        assertTrue(undone.retired.isEmpty())
        assertTrue(scene(undone).actions.undoLast)
        assertEquals(actual, scene(undone).lastSet?.result)
    }
}

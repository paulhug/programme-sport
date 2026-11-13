package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/** Actual reducer revisions and source doses, without any new live adaptation engine. */
class LiveReviewSourcesTest {
    private val pack = ContentPack.load()
    private val base = pack.templates.single { it.id == "foundation" }
    private val clock = BenchmarkClock(1_800_000_000_000L, 1000, "SYNTHETIC-boot")
    private val work = base.steps.single { it.exercise == "wall_pushup" }.copy(id = "work", sets = 2, rest = 60)
    private val future = base.steps.single { it.exercise == "squat" }.copy(id = "future", sets = 4, rest = 60)
    private val warm = base.steps.first { it.block == Block.WARMUP }
    private val cool = base.steps.last { it.block == Block.COOLDOWN }
    private val initial: Session = SessionReducer.start("session", base.copy(id = "plan", name = "Séance synthétique", steps = listOf(warm, work, future, cool)), clock.wall, clock)
    private val warmed: Session = SessionReducer.apply(initial, Action("warm", initial.id, ActionKind.VALIDATE, clock.wall, clock.mono, clock.boot,
        SetResult("warm-record", warm.id, warm.exercise, warm.block, 1, clock.wall, warm.load, reps = warm.reps, seconds = warm.seconds, distanceM = warm.distanceM)))
    private val start: Session = SessionReducer.apply(warmed, Action("ready-work", initial.id, ActionKind.READY, clock.wall, clock.mono, clock.boot))
    private val record = SetResult("record", work.id, work.exercise, work.block, 1, clock.wall, work.load, reps = 7, rir = 3)
    private val resting: Session = SessionReducer.apply(start, Action("validate", start.id, ActionKind.VALIDATE, clock.wall, clock.mono, clock.boot, record))
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings())

    @Test fun aPreparedSignalCannotMigrateToTheNextSetOrToAUserPauseWithTheSameSessionId() {
        val stamp = LiveReviewSources.stamp(resting)
        assertTrue(LiveReviewSources.matches(resting, stamp, resting, resting))
        val ready = SessionReducer.apply(resting, Action("ready", resting.id, ActionKind.READY, clock.wall + 1, clock.mono + 1, clock.boot))
        val paused = SessionReducer.apply(resting, Action("pause", resting.id, ActionKind.PAUSE, clock.wall + 1, clock.mono + 1, clock.boot))
        for (newSource in listOf(ready, paused)) {
            assertEquals(resting.id, newSource.id)
            assertEquals(resting.actual, newSource.actual)
            assertFalse(LiveReviewSources.matches(resting, stamp, newSource, newSource))
            assertFalse(LiveReviewSources.matches(newSource, stamp, newSource, newSource))
            assertTrue(LiveReviewSources.matches(newSource, LiveReviewSources.stamp(newSource), newSource, newSource))
        }
    }

    @Test fun aFutureEditDuringPausedRestKeepsTimerAndFactsButRetiresThePreparedSource() {
        val paused = SessionReducer.apply(resting, Action("pause", resting.id, ActionKind.PAUSE, clock.wall + 1000, clock.mono + 1000, clock.boot))
        val edit = PlanEdit(PlanEditKind.REPLACE, future.id, future.copy(id = "future-lighter", sets = 2))
        val next = LiveEditChoices.project(pack, input, paused, edit, clock.copy(wall = clock.wall + 2000, mono = clock.mono + 2000))
        assertEquals(paused.stage, next.stage); assertEquals(paused.previous, next.previous)
        assertEquals(paused.timer, next.timer); assertEquals(paused.workTimer, next.workTimer)
        assertEquals(paused.actual, next.actual); assertEquals(paused.current, next.current)
        assertFalse(LiveReviewSources.matches(paused, LiveReviewSources.stamp(paused), next, next))
        assertNull(next.finished)
    }

    @Test fun undoRestoresThePrescriptionButDoesNotRestoreAnOldReviewAuthority() {
        val edit = PlanEdit(PlanEditKind.REPLACE, future.id, future.copy(id = "future-lighter", sets = 2))
        val edited = LiveEditChoices.project(pack, input, resting, edit, clock)
        val undone = SessionReducer.apply(edited, Action("undo", edited.id, ActionKind.UNDO_PLAN_EDIT, clock.wall + 1, clock.mono + 1, clock.boot))
        assertEquals(resting.plan, undone.plan)
        assertEquals(resting.actual, undone.actual)
        assertEquals(resting.timer, undone.timer)
        assertFalse(LiveReviewSources.matches(resting, LiveReviewSources.stamp(resting), undone, undone))
    }

    @Test fun anotherSessionOrAClosedSessionNeverReusesTheSamePlanIdentityAsAuthority() {
        val other = resting.copy(id = "another-session")
        assertEquals(resting.plan, other.plan)
        assertFalse(LiveReviewSources.matches(resting, LiveReviewSources.stamp(resting), other, other))
        val closed = SessionReducer.apply(resting, Action("abort", resting.id, ActionKind.ABORT, clock.wall + 1, clock.mono + 1, clock.boot))
        assertFalse(LiveReviewSources.matches(closed, LiveReviewSources.stamp(closed), closed, closed))
        assertEquals(resting.actual, closed.actual)
    }

    @Test fun correctedFactsAndEquipmentConventionsChangeTheBindingWithoutChangingThePlanId() {
        val corrected = SessionReducer.apply(resting, Action("correction", resting.id, ActionKind.EDIT_RESULT, clock.wall + 1,
            clock.mono + 1, clock.boot, record.copy(reps = 5), record.id))
        val changedConvention = resting.copy(plan = resting.plan.copy(steps = resting.plan.steps.map {
            if (it.id == future.id) it.copy(load = Load(LoadKind.PAIR, 10.0, "pair"), perSide = true) else it
        }))
        for (next in listOf(corrected, changedConvention)) {
            assertEquals(resting.plan.id, next.plan.id)
            assertNotEquals(LiveReviewSources.stamp(resting), LiveReviewSources.stamp(next))
            assertFalse(LiveReviewSources.matches(resting, LiveReviewSources.stamp(resting), next, next))
        }
    }
}

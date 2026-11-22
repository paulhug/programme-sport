package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SessionRecoveryTest {
    private val pack = ContentPack.load()
    private val warm = pack.templates.single { it.id == "foundation" }.steps.first { it.block == Block.WARMUP }
    private val work = Step("SYNTHETIC-recovery-work", "front_plank", Block.CORE, 2, seconds = 60,
        rest = 90, dependsOn = setOf(warm.id), instruction = "Consigne synthétique", purpose = "Test de reprise")
    private val plan = Plan("SYNTHETIC-recovery-plan", "Reprise synthétique", "strength", listOf(warm, work))
    private val initialClock = BenchmarkClock(1_800_000_000_000, 1000, "SYNTHETIC-before")
    private val reboot = initialClock.copy(mono = 10, boot = "SYNTHETIC-after")
    private fun action(s: Session, kind: ActionKind, clock: BenchmarkClock, id: String = "SYNTHETIC-${s.actions.size}", result: SetResult? = null) =
        SessionReducer.apply(s, Action(id, s.id, kind, clock.wall, clock.mono, clock.boot, result, result?.id))
    private fun source(): Session {
        val source = SessionReducer.start("SYNTHETIC-recovery", plan, initialClock.wall, initialClock).copy(
            current = work.id, stage = Stage.WORK, done = setOf(warm.id))
        val result = SetResult("SYNTHETIC-first", work.id, work.exercise, work.block, 1, initialClock.wall,
            work.load, seconds = 50, rpe = 7.5)
        return action(source, ActionKind.VALIDATE, initialClock, result = result)
    }

    @Test fun unknownRunningWorkCanResetOnlyItsOwnTimerOrPauseWithoutCreatingAnyFact() {
        val source = action(action(source(), ActionKind.READY, initialClock), ActionKind.START_TIMER, initialClock)
        val review = SessionRecovery.inspect(source, reboot)
        assertTrue(review.needed); assertNull(review.duration.exactMillis); assertNull(review.work!!.millis)
        assertTrue(review.actions.containsAll(setOf(ActionKind.PAUSE, ActionKind.RESET_TIMER, ActionKind.ABORT)))
        assertFalse(ActionKind.VALIDATE in review.actions); assertFalse(ActionKind.READY in review.actions)
        assertFalse(ActionKind.RESET_SESSION in review.actions); assertFalse(ActionKind.RESET_STEP in review.actions)
        assertTrue(SessionRecovery.accepts(review, source, ActionKind.RESET_TIMER, reboot))
        val reset = action(source, ActionKind.RESET_TIMER, reboot)
        assertNull(reset.workTimer); assertEquals(source.actual, reset.actual); assertEquals(source.plan, reset.plan)
        assertNull(SessionTime.reading(reset, reboot).exactMillis)
        val restarted = action(reset, ActionKind.START_TIMER, reboot)
        assertEquals(60_000L, SessionTime.remaining(restarted.workTimer!!, reboot).millis)
        assertEquals(source.actual, restarted.actual); assertNull(restarted.finished)
        assertNull(SessionTime.reading(restarted, reboot.copy(mono = reboot.mono + 60_000)).exactMillis)
    }

    @Test fun unknownRestRequiresAnExplicitReadyAndAnAlreadyFrozenRemainderSurvivesBoot() {
        val source = source()
        val review = SessionRecovery.inspect(source, reboot)
        assertTrue(ActionKind.READY in review.actions)
        assertFalse(ActionKind.EXTEND in review.actions); assertFalse(ActionKind.VALIDATE in review.actions)
        val ready = action(source, ActionKind.READY, reboot)
        assertEquals(source.actual, ready.actual); assertNull(ready.timer); assertEquals(Stage.WORK, ready.stage)
        assertNull(SessionTime.reading(ready, reboot).exactMillis)
        val paused = action(source, ActionKind.PAUSE, initialClock.copy(mono = initialClock.mono + 500))
        val pausedReview = SessionRecovery.inspect(paused, reboot)
        assertEquals(89_500L, pausedReview.rest!!.millis)
        assertNull(pausedReview.duration.exactMillis)
        assertEquals(setOf(ActionKind.RESUME, ActionKind.ABORT), pausedReview.actions)
        val resumed = action(paused, ActionKind.RESUME, reboot)
        assertEquals(89_500L, SessionTime.remaining(resumed.timer!!, reboot).millis)
        assertEquals(source.actual, resumed.actual)
    }

    @Test fun wallClockRollbackKeepsExactMonotonicTimeAndLegacyTotalsNeverOverrideKnownTimers() {
        val source = source()
        val wallRollback = initialClock.copy(wall = 1, mono = initialClock.mono + 1500)
        val normal = SessionRecovery.inspect(source, wallRollback)
        assertFalse(normal.needed); assertTrue(normal.actions.isEmpty())
        assertEquals(1500L, normal.duration.exactMillis); assertEquals(88_500L, normal.rest!!.millis)
        val legacy = SessionRecovery.inspect(source.copy(timing = null), wallRollback)
        assertTrue(legacy.needed); assertEquals(SessionClockIssue.LEGACY_NO_ORIGIN, legacy.duration.issue)
        assertNull(legacy.duration.exactMillis); assertEquals(88_500L, legacy.rest!!.millis)
        assertFalse(ActionKind.READY in legacy.actions)
        assertTrue(ActionKind.PAUSE in legacy.actions)
    }

    @Test fun aCorrectionOrADifferentClockDiagnosisRevokesTheOldRecoveryChoiceAndPartialStopKeepsItsFacts() {
        val source = source()
        val review = SessionRecovery.inspect(source, reboot)
        val revisedResult = source.actual.single().copy(seconds = 55, rpe = 8.0)
        val corrected = action(source, ActionKind.EDIT_RESULT, reboot, result = revisedResult)
        assertFalse(SessionRecovery.accepts(review, corrected, ActionKind.READY, reboot))
        assertFalse(SessionRecovery.accepts(review, source, ActionKind.READY, initialClock))
        assertFalse(SessionRecovery.accepts(review, source, ActionKind.VALIDATE, reboot))
        val fresh = SessionRecovery.inspect(corrected, reboot)
        assertTrue(SessionRecovery.accepts(fresh, corrected, ActionKind.ABORT, reboot))
        val stopped = action(corrected, ActionKind.ABORT, reboot)
        assertFalse(SessionRecovery.inspect(stopped, reboot).needed)
        val activity = SessionReducer.activity(stopped, "UTC")
        assertEquals(ActivityState.PARTIAL, activity.state); assertEquals(listOf(revisedResult), activity.sets)
        assertNull(activity.duration); assertEquals(source.plan.steps, activity.targets)
    }
}

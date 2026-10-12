package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import org.junit.Assert.*
import org.junit.Test

class SessionTimeTest {
    private val plan = ContentPack.load().templates.first()
    private fun clock(mono: Long, wall: Long = 100000, boot: String = "boot") = BenchmarkClock(wall, mono, boot)
    private fun start() = SessionReducer.start("s", plan, 100000, clock(1000))
    private fun act(s: Session, kind: ActionKind, mono: Long, wall: Long = 100000, boot: String = "boot", result: SetResult? = null) =
        SessionReducer.apply(s, Action("a${s.actions.size}", s.id, kind, wall, mono, boot, result))

    @Test fun totalAndStagesUseMonotonicTimeThroughCivilClockChanges() {
        var s = start()
        s = act(s, ActionKind.PAUSE, 21000, 1)
        s = act(s, ActionKind.RESUME, 51000, 999999999)
        val r = SessionTime.reading(s, clock(61000, 1))
        assertEquals(60000L, r.exactMillis)
        assertEquals(30000L, r.byStageMillis[Stage.PAUSED])
        assertEquals(30000L, r.byStageMillis[Stage.WARMUP])
    }
    @Test fun longBackgroundHasNoTransitionsOrFabricatedResults() {
        val s = start().copy(stage = Stage.REST, timer = Timer(100000, 1000, "boot", 60))
        assertEquals(0, SessionTime.remaining(s.timer!!, clock(7_201_000)).seconds)
        assertEquals(7_200_000L, SessionTime.reading(s, clock(7_201_000)).exactMillis)
        assertTrue(s.actual.isEmpty()); assertNull(s.finished); assertEquals(Stage.REST, s.stage)
    }
    @Test fun pauseAndResumePreserveSubsecondTimerExactly() {
        var s = start().copy(stage = Stage.REST, timer = Timer(100000, 1000, "boot", 60))
        s = act(s, ActionKind.PAUSE, 1750)
        assertEquals(59250L, s.timer!!.frozenMillis)
        s = act(s, ActionKind.RESUME, 100000)
        assertEquals(59000L, SessionTime.remaining(s.timer!!, clock(100250)).millis)
        repeat(10) {
            s = act(s, ActionKind.PAUSE, 100250 + it * 1000L)
            s = act(s, ActionKind.RESUME, 100500 + it * 1000L)
        }
        assertEquals(51750L, SessionTime.remaining(s.timer!!, clock(110000)).millis)
    }
    @Test fun rebootNeverUsesCivilClockAsElapsedDuration() {
        val t = Timer(100000, 1000, "boot", 60)
        assertNull(SessionTime.remaining(t, clock(2000, 999999999, "next")).seconds)
        assertEquals(SessionClockIssue.ORIGIN_CHANGED, SessionTime.remaining(t, clock(2000, 0, "next")).issue)
    }
    @Test fun regressionAndUnknownOriginAreExplicit() {
        val t = Timer(100000, 1000, "boot", 60)
        assertEquals(SessionClockIssue.MONOTONIC_REGRESSION, SessionTime.remaining(t, clock(999)).issue)
        assertEquals(SessionClockIssue.UNKNOWN_ORIGIN, SessionTime.remaining(t.copy(boot = "unknown"), clock(1000, boot = "unknown")).issue)
    }
    @Test fun pausedKnownRemainderSurvivesRebootButRunningUnknownDoesNotBecomeKnown() {
        val t = Timer(100000, 1000, "boot", 60, 45, frozenMillis = 44500)
        assertEquals(44500L, SessionTime.remaining(t, clock(1, boot = "next")).millis)
        val bad = SessionTime.freeze(t.copy(frozen = null, frozenMillis = null), clock(1, boot = "next"))
        assertNull(SessionTime.remaining(SessionTime.resume(bad, clock(1, boot = "next")), clock(100, boot = "next")).seconds)
    }
    @Test fun uncertaintyStaysDurableAcrossNewAnchorsAndFinish() {
        var s = act(start(), ActionKind.PAUSE, 100, boot = "next")
        s = act(s, ActionKind.RESUME, 1100, boot = "next")
        s = act(s, ActionKind.FINISH, 2100, boot = "next")
        assertEquals(SessionClockIssue.ORIGIN_CHANGED, s.timing!!.issue)
        assertNull(SessionReducer.activity(s, "UTC").duration)
        assertEquals(s, Codec.json.decodeFromString<Session>(Codec.json.encodeToString(s)))
    }
    @Test fun finishStopsDurationAndKeepsMeasuredActivity() {
        val s = act(start(), ActionKind.FINISH, 61000, wall = 1)
        assertEquals(60000L, SessionTime.reading(s, clock(Long.MAX_VALUE)).exactMillis)
        assertEquals(60L, SessionReducer.activity(s, "Pacific/Auckland").duration)
    }
    @Test fun extensionPreservesFractionAndClampsWithoutOverflow() {
        val t = Timer(100000, 1000, "boot", 60)
        assertEquals(89250L, SessionTime.remaining(SessionTime.extend(t, clock(1750)), clock(1750)).millis)
        val huge = t.copy(seconds = Int.MAX_VALUE)
        assertEquals(Int.MAX_VALUE, SessionTime.extend(huge, clock(1000)).seconds)
    }
    @Test fun legacyHasUnknownTotalWithoutInvalidatingItsKnownTimer() {
        val s = SessionReducer.start("s", plan, 100000)
        assertNull(SessionTime.reading(s, clock(999999)).exactMillis)
        assertEquals(59, SessionTime.remaining(Timer(100000, 1000, "boot", 60), clock(2000)).seconds)
    }
    @Test fun corruptAndFutureTimingSchemasAreRejected() {
        assertFalse(SessionTime.valid(SessionTiming(clock(1000), schema = 2)))
        assertFalse(SessionTime.valid(SessionTiming(clock(1000), mapOf(Stage.WORK to -1))))
        assertFalse(SessionTime.valid(SessionTiming(clock(1000), mapOf(Stage.WORK to Long.MAX_VALUE, Stage.REST to 1))))
        assertFalse(SessionTime.valid(Timer(0, -1, "boot", 60)))
        assertFalse(SessionTime.valid(Timer(0, 0, "boot", -1)))
        assertFalse(SessionTime.valid(Timer(0, 0, "boot", 60, frozen = 10, frozenMillis = 60001)))
    }
    @Test fun accumulatorOverflowIsUnknownNotNegative() {
        val s = start().copy(timing = SessionTiming(clock(1000), mapOf(Stage.WORK to Long.MAX_VALUE)))
        assertEquals(SessionClockIssue.INVALID_CLOCK, SessionTime.reading(s, clock(1001)).issue)
    }
    @Test fun workTimerAndStageChangeStayUnderReducerAuthority() {
        val step = plan.steps.first { it.seconds != null }
        var s = start().copy(current = step.id, stage = Stage.WORK)
        s = act(s, ActionKind.START_TIMER, 1000)
        s = act(s, ActionKind.PAUSE_TIMER, 1750)
        val frozen = s.workTimer!!.frozenMillis
        s = act(s, ActionKind.START_TIMER, 9999)
        assertEquals(frozen, SessionTime.remaining(s.workTimer!!, clock(9999)).millis)
        val r = SetResult("r", step.id, step.exercise, step.block, 1, 100000, step.load,
            seconds = step.seconds, reps = step.reps, distanceM = step.distanceM, perSide = step.perSide)
        s = act(s, ActionKind.VALIDATE, 10000, result = r)
        assertNull(s.workTimer); assertEquals(1, s.actual.size)
        s = act(s, ActionKind.READY, 11000)
        assertNull(s.timer); assertNull(s.workTimer); assertEquals(1, s.actual.size)
    }
}

package com.programmesport

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SessionTest {
    private val plan = ContentPack.load().templates.first { it.id == "foundation" }

    private fun action(
        s: Session,
        kind: ActionKind,
        result: SetResult? = null,
        id: String = "${s.actions.size}",
        target: String? = null,
    ) =
        Action(
            id,
            s.id,
            kind,
            100000 + s.actions.size * 1000L,
            10000 + s.actions.size * 1000L,
            "boot1",
            result,
            target,
        )

    private fun actual(s: Session): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult(
            "r${s.actual.size}",
            step.id,
            step.exercise,
            step.block,
            s.actual.count { it.step == step.id } + 1,
            100000,
            step.load,
            step.reps,
            step.seconds,
            step.distanceM,
            perSide = step.perSide,
        )
    }

    @Test
    fun validationIsIdempotent() {
        val s = SessionReducer.start("s", plan, 100000)
        val a = action(s, ActionKind.VALIDATE, actual(s))
        val once = SessionReducer.apply(s, a)
        assertEquals(once, SessionReducer.apply(once, a))
        assertEquals(1, once.actual.size)
    }

    @Test
    fun timerCannotValidateAnything() {
        val s = SessionReducer.start("s", plan, 100000)
        val next = SessionReducer.apply(s, action(s, ActionKind.VALIDATE, actual(s)))
        assertEquals(1, next.actual.size)
        assertNull(next.finished)
    }

    @Test
    fun monotonicTimeWinsOverWallClockEdits() {
        val t = Timer(100000, 10000, "boot", 90)
        assertEquals(80, SessionReducer.remaining(t, 9999999, 20000, "boot"))
        assertEquals(80, SessionReducer.remaining(t, 0, 20000, "boot"))
    }

    @Test
    fun rebootIsExplicitlyUnknownRatherThanWallClockFallback() {
        val t = Timer(100000, 10000, "a", 60)
        assertEquals(SessionClockIssue.ORIGIN_CHANGED,
            SessionTime.remaining(t, BenchmarkClock(120000, 100, "b")).issue)
        assertNull(SessionTime.remaining(t, BenchmarkClock(9999999, 100, "b")).seconds)
    }

    @Test
    fun pauseFreezesTimerUntilExplicitResume() {
        var s =
            SessionReducer.start("s", plan, 100000)
                .copy(stage = Stage.REST, timer = Timer(100000, 10000, "boot1", 60))
        s = SessionReducer.apply(s, action(s, ActionKind.PAUSE))
        assertEquals(Stage.PAUSED, s.stage)
        assertEquals(60, SessionReducer.remaining(s.timer!!, 999999, 999999, "boot1"))
        s = SessionReducer.apply(s, action(s, ActionKind.RESUME))
        assertEquals(Stage.REST, s.stage)
        assertNull(s.timer!!.frozen)
    }

    @Test
    fun occupiedStepCanBeReturnedTo() {
        var s = SessionReducer.start("s", plan, 100000)
        val first = s.current!!
        s = SessionReducer.apply(s, action(s, ActionKind.OCCUPIED))
        assertTrue(first in s.pending)
        assertNotEquals(first, s.current)
        s = SessionReducer.apply(s, action(s, ActionKind.RETURN, target = first))
        assertEquals(first, s.current)
        assertEquals(Stage.TRANSITION, s.stage)
    }

    @Test
    fun serializedSessionResumesWithoutFabricatingResults() {
        var s = SessionReducer.start("s", plan, 100000)
        s = SessionReducer.apply(s, action(s, ActionKind.VALIDATE, actual(s)))
        assertEquals(s, Codec.json.decodeFromString<Session>(Codec.json.encodeToString(s)))
    }

    @Test
    fun earlyStopOnlyCountsValidatedSteps() {
        var s = SessionReducer.start("s", plan, 100000)
        s = SessionReducer.apply(s, action(s, ActionKind.VALIDATE, actual(s)))
        s = SessionReducer.apply(s, action(s, ActionKind.ABORT))
        val a = SessionReducer.activity(s, "UTC")
        assertEquals(1, a.sets.size)
        assertEquals(Block.WARMUP, a.sets.single().block)
        assertEquals(Stage.ABORTED, s.stage)
    }

    @Test
    fun fullSessionNeedsAnExplicitFinish() {
        var s = SessionReducer.start("s", plan, 100000)
        var guard = 0
        while (s.done.size < plan.steps.size && guard++ < 200) {
            s =
                if (s.stage in setOf(Stage.REST, Stage.TRANSITION))
                    SessionReducer.apply(s, action(s, ActionKind.READY))
                else SessionReducer.apply(s, action(s, ActionKind.VALIDATE, actual(s)))
        }
        assertEquals(plan.steps.sumOf { it.sets }, s.actual.size)
        assertNull(s.finished)
        s = SessionReducer.apply(s, action(s, ActionKind.FINISH))
        assertNotNull(s.finished)
    }

    @Test
    fun actualRirIsNeverCopiedFromTheTarget() {
        val s = SessionReducer.start("s", plan, 100000)
        assertNull(actual(s).rir)
    }

    @Test
    fun cannotLogInRestState() {
        val s = SessionReducer.start("s", plan, 100000).copy(stage = Stage.REST)
        assertThrows(IllegalArgumentException::class.java) {
            SessionReducer.apply(s, action(s, ActionKind.VALIDATE, actual(s)))
        }
    }

    @Test
    fun differentSessionActionIsRejected() {
        val s = SessionReducer.start("s", plan, 100000)
        assertThrows(IllegalArgumentException::class.java) {
            SessionReducer.apply(s, action(s, ActionKind.PAUSE).copy(session = "other"))
        }
    }
}

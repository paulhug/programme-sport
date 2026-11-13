package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class NextSessionObservedDurationTest {
    private val at = BenchmarkClock(1800000000000, 1000, "boot")
    private val step = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = "")
    private fun start() = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(step)), at.wall, at)
    private fun apply(s: Session, kind: ActionKind, seconds: Long, result: SetResult? = null) = SessionReducer.apply(s,
        Action("action-${s.actions.size}", s.id, kind, at.wall + seconds * 1000, at.mono + seconds * 1000, at.boot, result))

    @Test fun theNextPreviewNamesTheSameOutsidePauseClockAsTheRecapIncludingItsRestTime() {
        val actual = SetResult("actual", step.id, step.exercise, step.block, 1, at.wall + 10000, step.load, reps = 7)
        var s = apply(start(), ActionKind.VALIDATE, 10, actual)
        s = apply(s, ActionKind.PAUSE, 20)
        s = apply(s, ActionKind.RESUME, 40)
        s = apply(s, ActionKind.ABORT, 70)
        val minutes = NextSportSession.observedMinutes(s)
        assertEquals(1, minutes)
        assertEquals("Durée observée : ≈ 1 min de séance hors pause, repos inclus", NextSportSessionBinding.observedDurationFr(minutes))
        assertEquals(listOf(actual), s.actual)
        assertNull(actual.seconds); assertNull(actual.realRest)
        assertFalse(NextSportSessionBinding.observedDurationFr(minutes).contains("effort mesuré"))
    }

    @Test fun unknownOriginDoesNotBecomeZeroMinutesInTheFollowingPreview() {
        val initial = start()
        val s = SessionReducer.apply(initial, Action("reboot-close", initial.id, ActionKind.ABORT, at.wall + 10000, 10, "new-boot"))
        val minutes = NextSportSession.observedMinutes(s)
        assertNull(minutes)
        val text = NextSportSessionBinding.observedDurationFr(minutes)
        assertTrue(text.contains("durée non mesurée"))
        assertFalse(text.contains("0 min"))
        assertTrue(s.actual.isEmpty())
    }

    @Test fun knownSessionPresenceWithoutAValidatedSetIsNotNamedMeasuredEffort() {
        val s = apply(start(), ActionKind.ABORT, 60)
        assertTrue(s.actual.isEmpty())
        val minutes = NextSportSession.observedMinutes(s)
        assertEquals(1, minutes)
        assertTrue(NextSportSessionBinding.observedDurationFr(minutes).contains("min de séance"))
        assertFalse(NextSportSessionBinding.observedDurationFr(minutes).contains("effort"))
    }
}

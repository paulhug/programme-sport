package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class SessionTimerObservationTest {
    private val clock = BenchmarkClock(1800000000000, 1000, "boot")
    private val step = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = "")
    private val timer = Timer(clock.wall, clock.mono, clock.boot, 60)
    private val source = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(step)), clock.wall, clock).copy(stage = Stage.REST, timer = timer)

    @Test fun onlyAKnownVisibleRunningCountdownCanSignalItsEndOnce() {
        val observation = SessionTimerObservation(source, timer)
        assertFalse(observation.takeEnd(source, timer, 0, true))
        observation.observe(source, timer, 10, true)
        assertTrue(observation.takeEnd(source, timer, 0, true))
        assertFalse(observation.takeEnd(source, timer, 0, true))
        assertTrue(source.actual.isEmpty())
    }

    @Test fun leavingForegroundAfterSourceCorrectionClearsTheCurrentObservationNotAnOlderOne() {
        val old = SessionTimerObservation(source, timer)
        old.observe(source, timer, 50000, true)
        val corrected = source.copy(corrections = listOf(SessionCorrection("correction", ActionKind.EDIT_RESULT.name, clock.wall, "historical")))
        val current = SessionTimerObservation(corrected, timer)
        current.observe(corrected, timer, 45000, true)
        current.leaveForeground()
        assertFalse(current.takeEnd(corrected, timer, 0, true))
        assertFalse(old.takeEnd(corrected, timer, 0, true))
        assertEquals(source.timer, corrected.timer)
        assertEquals(source.actual, corrected.actual)
    }

    @Test fun returningBeforeTheEndCanObserveANewPositiveReadingButUnknownAndFrozenNeverArm() {
        val observation = SessionTimerObservation(source, timer)
        observation.observe(source, timer, 50000, true)
        observation.leaveForeground()
        observation.observe(source, timer, 1000, true)
        assertTrue(observation.takeEnd(source, timer, 0, true))
        val unknown = SessionTimerObservation(source, timer)
        unknown.observe(source, timer, 1000, true)
        unknown.observe(source, timer, null, true)
        assertFalse(unknown.takeEnd(source, timer, 0, true))
        val frozen = timer.copy(frozen = 45)
        val paused = SessionTimerObservation(source, frozen)
        paused.observe(source, frozen, 45000, true)
        assertFalse(paused.takeEnd(source, frozen, 0, true))
    }

    @Test fun skipResetOrAnotherSessionCannotBorrowAVisibleOlderCounter() {
        val observation = SessionTimerObservation(source, timer)
        observation.observe(source, timer, 1000, true)
        assertFalse(observation.takeEnd(source.copy(id = "other"), timer, 0, true))
        observation.observe(source, timer, 1000, true)
        assertFalse(observation.takeEnd(source, timer.copy(mono = timer.mono + 1), 0, true))
        observation.observe(source, timer, 1000, true)
        assertFalse(observation.takeEnd(source, timer, 0, false))
    }
}

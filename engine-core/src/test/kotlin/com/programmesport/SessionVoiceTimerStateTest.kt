package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SessionVoiceTimerStateTest {
    private val clock = BenchmarkClock(1800000000000, 1000, "boot")
    private val step = Step("work", "front_plank", Block.CORE, 2, seconds = 60, rest = 30, instruction = "", purpose = "")
    private val source = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(step)), clock.wall, clock)
        .copy(workTimer = Timer(clock.wall, clock.mono, clock.boot, 60))
    private fun words(s: Session, now: BenchmarkClock) = requireNotNull(SessionVoicePolicy().update(s, now, { "Planche" }, explicit = true).text)

    @Test fun replaySeparatesThePrescribedMinuteFromTheCurrentRemainingFortyFiveSeconds() {
        val now = clock.copy(mono = clock.mono + 15000)
        val text = words(source, now)
        assertTrue(text, text.contains("Travail prévu : 1 minute"))
        assertTrue(text, text.contains("Temps restant du chronomètre : 45 secondes"))
        assertTrue(source.actual.isEmpty())
        assertEquals(60, source.plan.steps.single().seconds)
    }

    @Test fun aFrozenWorkClockIsNamedAsPausedAndNeverRestartsThePrescription() {
        val s = source.copy(workTimer = requireNotNull(source.workTimer).copy(frozen = 45))
        val text = words(s, clock.copy(mono = clock.mono + 30000))
        assertTrue(text, text.contains("Chronomètre du travail en pause"))
        assertTrue(text, text.contains("Temps restant du chronomètre : 45 secondes"))
        assertTrue(s.actual.isEmpty())
        assertEquals(45, s.workTimer!!.frozen)
    }

    @Test fun unknownOriginDoesNotReadThePrescribedMinuteAsRemainingTimeOrAsMeasuredWork() {
        val s = source.copy(workTimer = requireNotNull(source.workTimer).copy(boot = "old-boot"))
        val text = words(s, clock)
        assertTrue(text, text.contains("Travail prévu : 1 minute"))
        assertTrue(text, text.contains("Temps restant du chronomètre inconnu"))
        assertFalse(text, text.contains("Temps restant du chronomètre : 1 minute"))
        assertTrue(s.actual.isEmpty())
    }

    @Test fun resetAndSkipCannotReadTheOldRunningCounterOrItsElapsedAlarm() {
        val next = step.copy(id = "next", seconds = 15)
        val original = source.copy(plan = source.plan.copy(steps = listOf(step, next)))
        val policy = SessionVoicePolicy()
        policy.update(original, clock, { "Planche" }, explicit = true)
        val skipped = SessionReducer.apply(original, Action("skip", original.id, ActionKind.SKIP,
            clock.wall + 1000, clock.mono + 1000, clock.boot))
        val text = requireNotNull(policy.update(skipped, clock.copy(mono = clock.mono + 1000), { "Planche" }).text)
        assertTrue(text.contains("15 secondes"))
        assertFalse(text.contains("1 minute"))
        assertFalse(text.contains("Temps restant du chronomètre"))
        assertNull(policy.update(skipped, clock.copy(mono = clock.mono + 60000), { "Planche" }).text)
        assertTrue(skipped.actual.isEmpty())
        assertNull(skipped.workTimer)
    }

    @Test fun correctingARecordedSetDoesNotConsumeAFutureRestDeadlineOrReplayAPastOne() {
        val actual = SetResult("actual", step.id, step.exercise, step.block, 1, clock.wall, step.load, seconds = 45, rpe = 7.0)
        val resting = source.copy(stage = Stage.REST, workTimer = null, timer = source.workTimer, actual = listOf(actual))
        val policy = SessionVoicePolicy()
        policy.update(resting, clock, { "Planche" }, explicit = true)
        val correctionClock = clock.copy(wall = clock.wall + 1000, mono = clock.mono + 1000)
        val corrected = SessionReducer.apply(resting, Action("correct", resting.id, ActionKind.EDIT_RESULT,
            correctionClock.wall, correctionClock.mono, correctionClock.boot, actual.copy(rpe = 8.0), actual.id))
        assertNull(policy.update(corrected, correctionClock, { "Planche" }).text)
        val end = clock.copy(wall = clock.wall + 60000, mono = clock.mono + 60000)
        val spoken = requireNotNull(policy.update(corrected, end, { "Planche" }).text)
        assertTrue(spoken.contains("repos prévu écoulé"))
        assertNull(policy.update(corrected, end, { "Planche" }).text)
        val lateCorrection = SessionReducer.apply(corrected, Action("correct-again", corrected.id, ActionKind.EDIT_RESULT,
            end.wall + 1, end.mono + 1, end.boot, actual.copy(rpe = 6.0), actual.id))
        assertNull(policy.update(lateCorrection, end.copy(mono = end.mono + 1), { "Planche" }).text)
        assertNull(policy.update(lateCorrection, end.copy(mono = end.mono + 2), { "Planche" }).text)
        assertEquals(resting.timer, corrected.timer)
        assertEquals(listOf(actual.copy(rpe = 8.0)), corrected.actual)
    }
}

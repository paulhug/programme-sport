package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class SessionTimerPresentationTest {
    private val clock = BenchmarkClock(1800000000000, 1000, "boot")
    private val step = Step("timed", "wall_pushup", Block.MAIN, 2, seconds = 60, rest = 60, instruction = "", purpose = "")
    private fun start() = SessionReducer.start("session", Plan("plan", "Chronomètre", "strength", listOf(step)), clock.wall, clock)
    private fun act(s: Session, kind: ActionKind, c: BenchmarkClock, result: SetResult? = null, target: String? = null) =
        SessionReducer.apply(s, Action("action-${s.actions.size}", s.id, kind, c.wall, c.mono, c.boot, result, target))
    private fun view(s: Session, c: BenchmarkClock) = SessionTimerPresentation.work(s.workTimer, step.seconds!!,
        s.workTimer?.let { SessionTime.remaining(it, c).millis }, false)

    @Test fun absentOrExplicitlyResetTimerNeverTurnsItsPrescriptionIntoAnObservedRemainingDuration() {
        val source = start()
        val initial = view(source, clock)
        assertNull(initial.remainingMillis)
        assertEquals("minuteur non démarré", initial.labelFr)
        assertTrue(initial.descriptionFr!!.contains("durée prévue"))
        var s = act(source, ActionKind.START_TIMER, clock)
        val later = clock.copy(wall = clock.wall + 14877, mono = clock.mono + 14877)
        assertEquals(45123L, view(s, later).remainingMillis)
        s = act(s, ActionKind.RESET_TIMER, later)
        assertNull(view(s, later).remainingMillis)
        assertEquals(source.plan, s.plan)
        assertTrue(s.actual.isEmpty())
        assertNull(s.finished)
    }

    @Test fun knownFrozenRemainderSurvivesLongPauseWallRegressionAndBootWithoutBecomingFullTarget() {
        var s = act(start(), ActionKind.START_TIMER, clock)
        val pause = clock.copy(wall = clock.wall + 14877, mono = clock.mono + 14877)
        s = act(s, ActionKind.PAUSE, pause)
        val reboot = BenchmarkClock(clock.wall - 600000, 10, "boot-2")
        assertEquals(45123L, view(s, reboot).remainingMillis)
        assertEquals("minuteur suspendu", view(s, reboot).labelFr)
        assertTrue(SessionTimerPresentation.paused(listOf(45123L)).contains("connus"))
        s = act(s, ActionKind.RESUME, reboot)
        assertEquals(45123L, view(s, reboot).remainingMillis)
        assertEquals(44122L, view(s, reboot.copy(mono = 1011)).remainingMillis)
        assertEquals(step, s.plan.steps.single())
        assertTrue(s.actual.isEmpty())
    }

    @Test fun pauseAndResumeAfterUnknownOriginNeverClaimThatLostCountdownWasSuspendedOrReconstructed() {
        var s = act(start(), ActionKind.START_TIMER, clock)
        val reboot = BenchmarkClock(clock.wall + 100000, 10, "boot-2")
        assertNull(view(s, reboot).remainingMillis)
        s = act(s, ActionKind.PAUSE, reboot)
        val paused = view(s, reboot)
        assertNull(paused.remainingMillis)
        assertTrue(SessionTimerPresentation.paused(listOf(paused.remainingMillis)).contains("inconnu"))
        assertFalse(SessionTimerPresentation.paused(listOf(paused.remainingMillis)).contains("Les minuteurs sont suspendus"))
        s = act(s, ActionKind.RESUME, reboot.copy(mono = 50))
        assertNull(view(s, reboot.copy(mono = 50)).remainingMillis)
        assertTrue(view(s, reboot).stateFr.contains("réellement effectué"))
        assertEquals(step, s.plan.steps.single())
        assertTrue(s.actual.isEmpty())
    }

    @Test fun wallClockChangeAloneKeepsTheActualMonotonicReadingAndNeverDeclaresASet() {
        val s = act(start(), ActionKind.START_TIMER, clock)
        val c = clock.copy(wall = clock.wall - 3600000, mono = clock.mono + 42000)
        assertEquals(18000L, view(s, c).remainingMillis)
        assertEquals("temps restant", view(s, c).labelFr)
        assertTrue(s.actual.isEmpty())
        assertNull(s.finished)
    }

    @Test fun correctionOfTheRestSourceKeepsItsTimerAndUnknownDoesNotBecomeElapsedOrPrescribedRest() {
        val result = SetResult("actual", step.id, step.exercise, step.block, 1, clock.wall, step.load, seconds = 12, rpe = 7.5)
        val rest = act(start(), ActionKind.VALIDATE, clock, result)
        val c = clock.copy(wall = clock.wall + 1000, mono = clock.mono + 1000)
        val corrected = act(rest, ActionKind.EDIT_RESULT, c, result.copy(seconds = 13, rpe = 8.0), result.id)
        assertEquals(rest.timer, corrected.timer)
        assertEquals(59000L, SessionTime.remaining(corrected.timer!!, c).millis)
        val reboot = c.copy(boot = "other", mono = 10)
        val paused = act(corrected, ActionKind.PAUSE, reboot)
        val reading = SessionTime.remaining(paused.timer!!, reboot).millis
        assertNull(reading)
        assertTrue(SessionTimerPresentation.paused(listOf(reading)).contains("inconnu"))
        val resumed = act(paused, ActionKind.RESUME, reboot.copy(mono = 20))
        assertEquals(Stage.REST, resumed.stage)
        assertNull(SessionTime.remaining(resumed.timer!!, reboot.copy(mono = 20)).millis)
        assertEquals(listOf(result.copy(seconds = 13, rpe = 8.0)), resumed.actual)
    }

    @Test fun elapsedIsOnlyARealKnownZeroAndAPauseWithoutTimersDoesNotInventOne() {
        val s = act(start(), ActionKind.START_TIMER, clock)
        val c = clock.copy(wall = clock.wall + 61000, mono = clock.mono + 61000)
        assertEquals(0L, view(s, c).remainingMillis)
        assertTrue(view(s, c).stateFr.contains("puis valide"))
        assertTrue(SessionTimerPresentation.paused(emptyList()).contains("Aucun minuteur"))
        assertFalse(SessionTimerPresentation.paused(listOf(null)).contains("0"))
        assertTrue(s.actual.isEmpty())
    }
}

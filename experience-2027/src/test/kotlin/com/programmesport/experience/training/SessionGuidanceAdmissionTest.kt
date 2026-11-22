package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class SessionGuidanceAdmissionTest {
    private val at = BenchmarkClock(1_800_000_000_000L, 1000, "SYNTHETIC-boot")
    private val step = Step("SYNTHETIC-step", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60,
        instruction = "Consigne synthétique", purpose = "Source synthétique")
    private val source = SessionReducer.start("SYNTHETIC-session", Plan("SYNTHETIC-plan", "Séance", "strength", listOf(step)), at.wall, at)

    @Test fun pendingUtteranceIsRejectedAfterPauseCorrectionOrFullPrescriptionChangeEvenWithSameIds() {
        val ticket = SessionGuidanceAdmission.capture(source, at)
        assertTrue(SessionGuidanceAdmission.admits(ticket, source, at))
        val paused = SessionReducer.apply(source, Action("pause", source.id, ActionKind.PAUSE, at.wall, at.mono, at.boot))
        val revised = source.copy(plan = source.plan.copy(steps = listOf(step.copy(load = Load(LoadKind.PAIR, 6.0)))))
        val corrected = source.copy(actual = listOf(SetResult("set", step.id, step.exercise, step.block, 1, at.wall,
            step.load, reps = 7, rpe = 9.0)))
        for (current in listOf(paused, revised, corrected, null, source.copy(id = "another")))
            assertFalse(SessionGuidanceAdmission.admits(ticket, current, at))
        assertTrue(source.actual.isEmpty())
    }

    @Test fun timerExpiryRetiresPendingRestWordsWithoutChangingSessionOrValidatingASet() {
        val resting = source.copy(stage = Stage.REST, timer = Timer(at.wall, at.mono, at.boot, 2))
        val ticket = SessionGuidanceAdmission.capture(resting, at)
        assertFalse("le compteur annoncé a déjà changé de seconde", SessionGuidanceAdmission.admits(ticket, resting, at.copy(mono = at.mono + 1999)))
        val fresh = at.copy(mono = at.mono + 1999)
        assertTrue(SessionGuidanceAdmission.admits(SessionGuidanceAdmission.capture(resting, fresh), resting, fresh))
        assertFalse(SessionGuidanceAdmission.admits(ticket, resting, at.copy(mono = at.mono + 2000)))
        assertTrue(resting.actual.isEmpty())
        assertEquals(2, resting.timer!!.seconds)
    }

    @Test fun currentBackgroundSourceDoesNotNeedAnActivityAndAnExpiredCueCannotReappearAfterClockReset() {
        val ticket = SessionGuidanceAdmission.capture(source, at)
        assertTrue(SessionGuidanceAdmission.admits(ticket, source, at.copy(wall = at.wall - 3_600_000, mono = at.mono + 1000)))
        assertFalse(SessionGuidanceAdmission.admits(ticket, source, at.copy(mono = at.mono + 5001)))
        assertFalse(SessionGuidanceAdmission.admits(ticket, source, at.copy(boot = "other")))
        assertFalse(SessionGuidanceAdmission.admits(ticket, source, at.copy(mono = at.mono - 1)))
    }

    @Test fun unknownTimerRemainsUnknownAndNeverBecomesATimerEndedFact() {
        val unknown = source.copy(stage = Stage.REST, timer = Timer(at.wall, at.mono, "old-boot", 60))
        val ticket = SessionGuidanceAdmission.capture(unknown, at)
        assertNull(ticket.remainingMillis)
        assertTrue(SessionGuidanceAdmission.admits(ticket, unknown, at))
        val known = unknown.copy(timer = unknown.timer!!.copy(boot = at.boot))
        assertFalse(SessionGuidanceAdmission.admits(ticket, known, at))
    }

    @Test fun cueForAnEarlierCommittedActionDoesNotBorrowALaterPublishedRestOrResult() {
        val paused = SessionReducer.apply(source, Action("pause", source.id, ActionKind.PAUSE, at.wall, at.mono, at.boot))
        val resumed = SessionReducer.apply(paused, Action("resume", source.id, ActionKind.RESUME, at.wall + 1, at.mono + 1, at.boot))
        assertTrue(SessionGuidanceAdmission.actionIsCurrent(paused, "pause", paused))
        assertFalse(SessionGuidanceAdmission.actionIsCurrent(paused, "pause", resumed))
        assertFalse(SessionGuidanceAdmission.actionIsCurrent(resumed, "pause", resumed))
        assertTrue(SessionGuidanceAdmission.actionIsCurrent(resumed, "resume", resumed))
    }
}

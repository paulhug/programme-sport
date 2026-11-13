package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class GuidedEmptyCompletionTest {
    private val warm = Step("warm", "march_place", Block.WARMUP, 1, seconds = 30, rest = 0, instruction = "", purpose = "")
    private val work = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = "")
    private val plan = Plan("plan", "Source", "strength", listOf(warm, work))
    private val zone = ZoneId.of("Europe/Paris")
    private fun action(s: Session, kind: ActionKind, second: Long, result: SetResult? = null, target: String? = null) =
        SessionReducer.apply(s, Action("a-${s.actions.size}", s.id, kind, 1000 + second * 1000, second * 1000, "boot", result, target))
    private fun report(s: Session): SessionReport {
        val time = SessionTime.reading(s, BenchmarkClock(s.finished ?: 1000, 0, "boot"))
        val duration = time.exactMillis?.let { DurationView.Measured(it - (time.byStageMillis[Stage.PAUSED] ?: 0), time.byStageMillis[Stage.PAUSED] ?: 0) }
            ?: DurationView.Unknown(time.issue?.name ?: "origine inconnue")
        return TrainingReports.of(s, emptyMap(), duration, zone)
    }
    private fun source() = SessionReducer.start("source", plan, 1000, BenchmarkClock(1000, 0, "boot"))

    @Test fun elapsedGuidedTimeWithoutASetNeverBecomesMeasuredEffort() {
        val closed = action(source(), ActionKind.ABORT, 60)
        val report = report(closed)
        assertEquals(0, report.totals.setsDone)
        assertTrue(closed.actual.isEmpty())
        assertNull(report.totals.loadVolumeKg)
        assertFalse(report.durationFr, report.durationFr.contains("effort mesuré"))
        assertTrue(report.durationFr, report.durationFr.contains("repos inclus"))
        assertTrue(report.outcomeFr.contains("avant la première série"))
        assertFalse(report.complete)
    }

    @Test fun deliberatelySkippingWorkAfterWarmupDoesNotDescribeTheWorkAsRealized() {
        val actual = SetResult("warm-result", warm.id, warm.exercise, warm.block, 1, 11000, warm.load, seconds = 25)
        var s = action(source(), ActionKind.VALIDATE, 10, actual)
        s = action(s, ActionKind.READY, 11)
        s = action(s, ActionKind.SKIP, 20)
        val scene = LiveSessions.scene(LiveInputs(s, emptyMap(), ProbeClock(21000, 20000, "boot")))
        assertEquals(ActionKind.FINISH, scene.actions.finish.kind)
        val closed = action(s, scene.actions.finish.kind, 30)
        val report = report(closed)
        assertEquals(Stage.COMPLETE, closed.stage)
        assertEquals(listOf(actual), closed.actual)
        assertEquals(LineStatus.SKIPPED, report.lines.last().status)
        assertTrue(report.lines.last().sets.isEmpty())
        assertFalse(report.outcomeFr, report.outcomeFr.contains("Séance réalisée"))
        assertTrue(report.outcomeFr, report.outcomeFr.contains("aucune série de travail"))
        assertNull(report.totals.loadVolumeKg)
    }

    @Test fun closingWithoutAnyRecordIsNeverPresentedAsARealizedPerformance() {
        val closed = action(source(), ActionKind.FINISH, 60)
        val report = report(closed)
        assertEquals(Stage.COMPLETE, closed.stage)
        assertTrue(report.closed)
        assertEquals(0, report.totals.workSetsDone)
        assertEquals(0, report.totals.preparationSetsDone)
        assertTrue(report.outcomeFr, report.outcomeFr.contains("sans série validée"))
        assertTrue(report.lines.all { it.sets.isEmpty() })
        assertEquals(plan, closed.plan)
        assertNull(report.totals.loadVolumeKg)
    }

    @Test fun knownOutsidePauseTimeIncludesRestAndDoesNotBecomeEffortOrSeriesDuration() {
        val actual = SetResult("work-result", work.id, work.exercise, work.block, 1, 11000, work.load, reps = 7)
        var s = SessionReducer.start("source", plan.copy(steps = listOf(work)), 1000, BenchmarkClock(1000, 0, "boot"))
        s = action(s, ActionKind.VALIDATE, 10, actual)
        s = action(s, ActionKind.PAUSE, 20)
        s = action(s, ActionKind.RESUME, 40)
        s = action(s, ActionKind.ABORT, 70)
        val time = SessionTime.reading(s, requireNotNull(s.timing).anchor)
        assertEquals(70000L, time.exactMillis)
        assertEquals(20000L, time.byStageMillis[Stage.PAUSED])
        val report = report(s)
        assertEquals("50 s de séance hors pause, repos inclus · 20 s de pause", report.durationFr)
        assertEquals(1, report.totals.workSetsDone)
        assertEquals(0, report.totals.preparationSetsDone)
        assertNull(s.actual.single().seconds)
        assertNull(s.actual.single().realRest)
        assertNull(s.actual.single().rpe)
        assertNull(s.actual.single().rir)
    }

    @Test fun warmupOnlyWithUnknownClockStaysUnknownAfterCorrectionAndExplicitReset() {
        val actual = SetResult("warm-result", warm.id, warm.exercise, warm.block, 1, 11000, warm.load, seconds = 25)
        val warmDone = action(source(), ActionKind.VALIDATE, 10, actual)
        val closed = SessionReducer.apply(warmDone, Action("reboot-close", warmDone.id, ActionKind.ABORT,
            21000, 500, "new-boot"))
        val original = report(closed)
        assertTrue(original.durationFr, original.durationFr.startsWith("Durée inconnue"))
        assertTrue(original.outcomeFr, original.outcomeFr.contains("aucune série de travail"))
        assertEquals(0, original.totals.workSetsDone)
        assertEquals(1, original.totals.preparationSetsDone)
        val correction = actual.copy(seconds = 20)
        val corrected = SessionReducer.apply(closed, Action("correct", closed.id, ActionKind.EDIT_RESULT,
            22000, 1500, "new-boot", correction, actual.id))
        assertEquals(closed.finished, corrected.finished)
        assertEquals(Stage.ABORTED, corrected.stage)
        val correctedReport = report(corrected)
        assertTrue(correctedReport.durationFr.startsWith("Durée inconnue"))
        assertTrue(correctedReport.lines.first().sets.single().corrected)
        assertTrue(correctedReport.lines.first().sets.single().actualFr.contains("20 s"))
        assertEquals(0, correctedReport.totals.workSetsDone)
        assertThrows(IllegalArgumentException::class.java) {
            SessionReducer.apply(corrected, Action("invalid-reopen", corrected.id, ActionKind.RESET_STEP,
                23000, 2500, "new-boot", target = work.id))
        }
        assertEquals(listOf(correction), corrected.actual)
        val reopened = SessionReducer.apply(corrected, Action("explicit-reset-warm", corrected.id, ActionKind.RESET_STEP,
            23000, 2500, "new-boot", target = warm.id))
        assertEquals(closed.finished, reopened.finished)
        assertEquals(Stage.ABORTED, reopened.stage)
        assertTrue(reopened.actual.isEmpty())
        assertEquals(plan, reopened.plan)
        assertEquals(0, report(reopened).totals.workSetsDone)
        assertTrue(report(reopened).durationFr.startsWith("Durée inconnue"))
    }

    @Test fun specificPreparationIsNotWorkEvenWhenStoredInTheMainBlock() {
        val preparation = warm.copy(id = "specific", block = Block.MAIN, prepares = work.id)
        val actual = SetResult("prep-result", preparation.id, preparation.exercise, preparation.block, 1, 11000, preparation.load, seconds = 25)
        var s = SessionReducer.start("source", plan.copy(steps = listOf(preparation, work)), 1000, BenchmarkClock(1000, 0, "boot"))
        s = action(s, ActionKind.VALIDATE, 10, actual)
        s = action(s, ActionKind.ABORT, 20)
        val report = report(s)
        assertEquals(0, report.totals.workSetsDone)
        assertEquals(1, report.totals.preparationSetsDone)
        assertTrue(report.outcomeFr.contains("aucune série de travail"))
        assertEquals(listOf(actual), s.actual)
    }

    @Test fun finishingAfterOneWorkSetAndSkippingTheRestKeepsExactWorkWithoutCreditingTheMissingSet() {
        val actual = SetResult("work-result", work.id, work.exercise, work.block, 1, 11000, work.load, reps = 7)
        var s = SessionReducer.start("source", plan.copy(steps = listOf(work)), 1000, BenchmarkClock(1000, 0, "boot"))
        s = action(s, ActionKind.VALIDATE, 10, actual)
        s = action(s, ActionKind.SKIP, 15)
        s = action(s, ActionKind.FINISH, 20)
        val report = report(s)
        assertEquals(1, report.totals.workSetsDone)
        assertEquals(2, report.totals.setsPlanned)
        assertEquals(LineStatus.PARTIAL, report.lines.single().status)
        assertEquals(listOf(actual.id), report.lines.single().sets.map { it.resultId })
        assertTrue(report.outcomeFr, report.outcomeFr.contains("1 série validée sur 2 prévues"))
        assertEquals(Stage.COMPLETE, s.stage)
        assertEquals(7, s.actual.single().reps)
    }
}

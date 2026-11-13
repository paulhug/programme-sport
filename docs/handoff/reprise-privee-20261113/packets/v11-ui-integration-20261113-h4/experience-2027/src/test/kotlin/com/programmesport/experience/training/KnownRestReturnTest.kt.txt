package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

/** Real reducer/clock/draft/report: known background presence never substitutes for a declared rest or work dose. */
class KnownRestReturnTest {
    private val origin = BenchmarkClock(1800000000000, 1000, "SYNTHETIC-known-rest")
    private val step = Step("work", "squat", Block.MAIN, 3, reps = 8, rest = 90, instruction = "", purpose = "")
    private fun clock(seconds: Long) = origin.copy(wall = origin.wall + seconds * 1000, mono = origin.mono + seconds * 1000)
    private fun start() = SessionReducer.start("source", Plan("plan", "Repos connu", "strength", listOf(step)), origin.wall, origin)
    private fun act(s: Session, kind: ActionKind, seconds: Long, result: SetResult? = null, target: String? = null) =
        SessionReducer.apply(s, Action("action-${s.actions.size}", s.id, kind, clock(seconds).wall, clock(seconds).mono, origin.boot, result, target))
    private fun first() = requireNotNull(SetDraft.seed(step, 1, null).withReps(7).withRpe(7.5).build("first", clock(2).wall))

    @Test fun explicitPauseFreezesOnlyTheCountdownWhilePresenceIncludesThePauseAndNeitherBecomesARealRestMeasurement() {
        val first = first()
        val rest = act(start(), ActionKind.VALIDATE, 2, first)
        val paused = act(rest, ActionKind.PAUSE, 22)
        assertEquals(70000L, SessionTime.remaining(paused.timer!!, clock(622)).millis)
        val duringPause = SessionTime.reading(paused, clock(622))
        assertEquals(622000L, duringPause.exactMillis)
        assertEquals(600000L, duringPause.byStageMillis[Stage.PAUSED])
        assertEquals(listOf(first), paused.actual)
        val resumed = act(paused, ActionKind.RESUME, 622)
        assertEquals(70000L, resumed.timer!!.durationMillis)
        assertEquals(70000L, SessionTime.remaining(resumed.timer!!, clock(622)).millis)
        val ready = act(resumed, ActionKind.READY, 623)
        assertEquals(Stage.WORK, ready.stage)
        assertEquals(listOf(first), ready.actual)
        assertNull(ready.timer)
        val next = SetDraft.seed(step, 2, first).withReps(6).withRpe(8.0)
        assertNull(next.realRest); assertNull(next.seconds); assertNull(next.rir)
        val second = requireNotNull(next.build("second", clock(627).wall))
        val finished = act(act(ready, ActionKind.VALIDATE, 627, second), ActionKind.ABORT, 632)
        val time = SessionTime.reading(finished, clock(632))
        assertEquals(632000L, time.exactMillis)
        assertEquals(26000L, time.byStageMillis[Stage.REST])
        assertEquals(6000L, time.byStageMillis[Stage.WORK])
        val report = TrainingReports.of(finished, emptyMap(), DurationView.Measured(time.measuredMillis - (time.byStageMillis[Stage.PAUSED] ?: 0),
            time.byStageMillis[Stage.PAUSED]), ZoneOffset.UTC)
        assertTrue(report.durationFr, report.durationFr.contains("de séance hors pause, repos inclus"))
        assertEquals(2, report.totals.setsDone)
        assertEquals(632L, SessionReducer.activity(finished, "UTC").duration) // Whole session presence, including explicit pause.
        assertTrue(finished.actual.all { it.realRest == null && it.seconds == null })
        assertEquals(listOf(7, 6), finished.actual.map { it.reps })
        assertEquals(step, finished.plan.steps.single())
    }

    @Test fun backgroundWithoutAnExplicitPauseExpiresTheCountdownButNeverAdvancesOrDeclaresTheNextSet() {
        val first = first()
        val rest = act(start(), ActionKind.VALIDATE, 2, first)
        assertEquals(0L, SessionTime.remaining(rest.timer!!, clock(602)).millis)
        assertEquals(Stage.REST, rest.stage)
        assertEquals(listOf(first), rest.actual)
        val scene = LiveSessions.scene(LiveInputs(rest, emptyMap(), ProbeClock(clock(602).wall, clock(602).mono, origin.boot)))
        assertTrue(scene.focus is Focus.Rest)
        assertTrue(scene.actions.ready)
        val ready = act(rest, ActionKind.READY, 602)
        val draft = (LiveSessions.scene(LiveInputs(ready, emptyMap(), ProbeClock(clock(602).wall, clock(602).mono, origin.boot))).focus as Focus.Work).draft
        assertEquals(2, draft.ordinal)
        assertNull(draft.realRest); assertNull(draft.rpe); assertNull(draft.rir); assertNull(draft.seconds)
        assertEquals(listOf(first), ready.actual)
        assertEquals(step, ready.plan.steps.single())
    }

    @Test fun correctingTheRecordedSetWhileBackInRestDoesNotRestartItsResumedClockOrConvertTimeIntoAnotherActual() {
        val first = first()
        val rest = act(start(), ActionKind.VALIDATE, 2, first)
        val resumed = act(act(rest, ActionKind.PAUSE, 22), ActionKind.RESUME, 622)
        val revised = first.copy(rpe = 8.125)
        val corrected = act(resumed, ActionKind.EDIT_RESULT, 623, revised, first.id)
        assertEquals(resumed.timer, corrected.timer)
        assertEquals(64000L, SessionTime.remaining(corrected.timer!!, clock(628)).millis)
        assertEquals(Stage.REST, corrected.stage)
        assertEquals(listOf(revised), corrected.actual)
        assertEquals(first.id, revised.id); assertEquals(first.at, revised.at)
        assertNull(revised.realRest); assertNull(revised.seconds); assertNull(revised.rir)
        val ready = act(corrected, ActionKind.READY, 628)
        assertEquals(Stage.WORK, ready.stage)
        assertEquals(listOf(revised), ready.actual)
        assertNull(ready.timer)
        assertEquals(3, ready.plan.steps.single().sets)
    }
}

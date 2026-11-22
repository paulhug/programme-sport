package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class TrainingRecapActionsTest {
    private val at = BenchmarkClock(1_800_000_000_000L, 1000, "SYNTHETIC-boot")
    private val step = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = "")
    private val start = SessionReducer.start("session", Plan("p", "Séance", "strength", listOf(step)), at.wall, at)
    private val result = SetResult("set", step.id, step.exercise, step.block, 1, at.wall, step.load, reps = 7)
    private val resting = SessionReducer.apply(start, Action("validate", start.id, ActionKind.VALIDATE, at.wall, at.mono, at.boot, result))
    private fun report(source: Session) = TrainingReports.of(source, emptyMap(), DurationView.Unknown("sans origine"), ZoneId.of("Europe/Paris"))
    private fun closed() = SessionReducer.apply(resting, Action("abort", start.id, ActionKind.ABORT, at.wall + 1000, at.mono + 1000, at.boot))
    private fun entry(id: String, kind: String, entityId: String, payload: String) = Entry(id, "$kind:$entityId", kind,
        at.wall, at.wall, "Europe/Paris", payload)

    @Test fun leavingInRestDoesNotPauseOrValidateWhileUserPauseFreezesOnlyTheRemainingRest() {
        val later = at.copy(wall = at.wall + 15_000, mono = at.mono + 15_000)
        assertEquals(Stage.REST, resting.stage)
        assertEquals(45_000L, SessionTime.remaining(resting.timer!!, later).millis)
        assertEquals(15_000L, SessionTime.reading(resting, later).byStageMillis[Stage.REST])
        val paused = SessionReducer.apply(resting, Action("pause", resting.id, ActionKind.PAUSE, later.wall, later.mono, later.boot))
        val returned = later.copy(wall = later.wall + 30_000, mono = later.mono + 30_000)
        assertEquals(45_000L, SessionTime.remaining(paused.timer!!, returned).millis)
        assertEquals(30_000L, SessionTime.reading(paused, returned).byStageMillis[Stage.PAUSED])
        assertEquals(listOf(result), paused.actual)
        assertEquals(listOf(result), resting.actual)
        assertNull(TrainingRecapActions.review(paused, report(paused)))
    }

    @Test fun abortRetainsOnlyPerformedWorkAndARecapReviewNeverResumesTheClosedSession() {
        val source = closed()
        val reading = report(source)
        assertEquals(Stage.ABORTED, source.stage)
        assertEquals(listOf(result), source.actual)
        assertFalse(reading.complete)
        val review = requireNotNull(TrainingRecapActions.review(source, reading))
        assertTrue(TrainingRecapActions.accepts(review, source, reading))
        assertTrue(runCatching { SessionReducer.apply(source, Action("resume", source.id, ActionKind.RESUME,
            at.wall + 2000, at.mono + 2000, at.boot)) }.isFailure)
        assertEquals(listOf(result), source.actual)
    }

    @Test fun correctingTheClosedSourceInvalidatesTheOldDestructiveReviewAndKeepsItsIdentity() {
        val source = closed()
        val review = requireNotNull(TrainingRecapActions.review(source, report(source)))
        val corrected = SessionReducer.apply(source, Action("correction", source.id, ActionKind.EDIT_RESULT,
            at.wall + 2000, at.mono + 2000, at.boot, result.copy(reps = 5), result.id))
        assertEquals(source.id, corrected.id)
        assertEquals(source.finished, corrected.finished)
        assertFalse(TrainingRecapActions.accepts(review, corrected, report(corrected)))
        assertNotNull(TrainingRecapActions.review(corrected, report(corrected)))
        assertEquals(listOf(result), source.actual)
    }

    @Test fun theFullSourceIsRequiredEvenWhenTheRenderedReportIsIdentical() {
        val source = closed()
        val reading = report(source)
        val review = requireNotNull(TrainingRecapActions.review(source, reading))
        val differentSource = source.copy(actions = source.actions + "different-revision")
        assertEquals(reading, report(differentSource))
        assertFalse(TrainingRecapActions.accepts(review, differentSource, reading))
        assertNull(TrainingRecapActions.review(source.copy(finished = null), reading))
    }

    @Test fun headsIncludeExactlyTheWorkoutAndLinkedRawSourcesWhileUnrelatedSyncDoesNotRetireIt() {
        val source = closed()
        val activity = SessionReducer.activity(source, "Europe/Paris").copy(rawObservationIds = setOf("raw-linked"))
        val session = entry("head-session", "session", source.id, Codec.json.encodeToString(source))
        val act = entry("head-activity", "activity", source.id, Codec.json.encodeToString(activity))
        val raw = entry("head-raw", "raw_activity", "raw-linked", "{}")
        val unrelated = entry("head-unrelated", "raw_activity", "other", "{}")
        val shown = listOf(session, act, raw)
        val heads = requireNotNull(TrainingRecapActions.heads(source.id, shown))
        assertEquals(setOf(session.id, act.id, raw.id), heads)
        assertEquals(heads, TrainingRecapActions.heads(source.id, shown + unrelated))
        assertNotEquals(heads, TrainingRecapActions.heads(source.id, listOf(session, act, raw.copy(id = "raw-new-head"))))
        assertNotEquals(heads, TrainingRecapActions.heads(source.id, listOf(session.copy(id = "session-new-head"), act, raw)))
        assertNull(TrainingRecapActions.heads("unknown", shown))
    }
}

package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class TrainingRecapReadsTest {
    private val warm = Step("warm", "wall_pushup", Block.WARMUP, 1, reps = 8, rest = 0, instruction = "", purpose = "")
    private val work = warm.copy(id = "work", block = Block.MAIN, sets = 2, load = Load(LoadKind.PAIR, 12.125, "pair"), perSide = true)
    private val actual = SetResult("actual", work.id, work.exercise, work.block, 1, 1200, work.load, reps = 7, rpe = 7.5, perSide = true)
    private val source = Session("source", Plan("plan", "Source", "strength", listOf(warm, work)), 1000, null,
        stage = Stage.ABORTED, actual = listOf(actual), finished = 2000)
    private fun report(s: Session) = TrainingReports.of(s, emptyMap(), DurationView.Unknown("origine inconnue"), ZoneId.of("Europe/Paris"))

    @Test fun exactStepAndSetTargetsStayDistinctWhenWarmupAndWorkShareAnExercise() {
        val shown = report(source)
        val review = requireNotNull(TrainingRecapReads.review(source, shown))
        assertTrue(TrainingRecapReads.accepts(review, source, shown))
        assertTrue(TrainingRecapReads.hasStep(review, warm.id))
        assertTrue(TrainingRecapReads.hasStep(review, work.id))
        assertTrue(TrainingRecapReads.hasSet(review, actual.id))
        assertFalse(TrainingRecapReads.hasSet(review, warm.id))
        assertFalse(TrainingRecapReads.hasStep(review, "absent"))
        assertEquals(actual, review.source.actual.single())
    }

    @Test fun correctionSameIdsSameTimeCannotReuseTheOldRenderedFacts() {
        val shown = report(source)
        val review = requireNotNull(TrainingRecapReads.review(source, shown))
        val corrected = source.copy(actual = listOf(actual.copy(load = actual.load.copy(kg = 10.0625), rpe = null, rir = 3)))
        assertFalse(TrainingRecapReads.accepts(review, corrected, shown))
        assertNull(TrainingRecapReads.review(corrected, shown))
        val fresh = report(corrected)
        assertFalse(TrainingRecapReads.accepts(review, corrected, fresh))
        assertNotNull(TrainingRecapReads.review(corrected, fresh))
        assertEquals(12.125, actual.load.kg!!, 0.0)
    }

    @Test fun removedSessionOrRemovedResultIsRefusedWithoutLookingAtTheTimeWindow() {
        val shown = report(source)
        val review = requireNotNull(TrainingRecapReads.review(source, shown))
        assertNull(TrainingRecapReads.review(null, shown))
        assertFalse(TrainingRecapReads.accepts(review, null, shown))
        val removed = source.copy(actual = emptyList())
        assertNull(TrainingRecapReads.review(removed, shown))
        val fresh = report(removed)
        val emptyReview = requireNotNull(TrainingRecapReads.review(removed, fresh))
        assertFalse(TrainingRecapReads.hasSet(emptyReview, actual.id))
        assertTrue(TrainingRecapReads.hasStep(emptyReview, work.id))
        assertNull(TrainingRecapReads.review(source.copy(id = "other"), shown))
    }

    @Test fun foreignOrDuplicateReportTargetsCannotBecomeAnAssistantSource() {
        val shown = report(source)
        val line = shown.lines.last()
        assertNull(TrainingRecapReads.review(source, shown.copy(lines = listOf(shown.lines.first(), line.copy(exerciseId = "other")))))
        assertNull(TrainingRecapReads.review(source, shown.copy(lines = shown.lines + line)))
        assertNull(TrainingRecapReads.review(source, shown.copy(lines = listOf(shown.lines.first(), line.copy(sets = line.sets.map { it.copy(resultId = "foreign") })))))
        assertNull(TrainingRecapReads.review(source, shown.copy(closed = false)))
    }

    @Test fun restoringTheSameActualSourceIsReadableButDoesNotMakeAnOlderRevisionCurrent() {
        val shown = report(source)
        val review = requireNotNull(TrainingRecapReads.review(source, shown))
        val reopened = Codec.json.decodeFromString(Session.serializer(), Codec.json.encodeToString(Session.serializer(), source))
        assertTrue(TrainingRecapReads.accepts(review, reopened, shown))
        val changed = reopened.copy(corrections = listOf(SessionCorrection("correction", ActionKind.EDIT_RESULT.name, 2100, actual.id)))
        assertFalse(TrainingRecapReads.accepts(review, changed, shown))
        assertNull(TrainingRecapReads.review(changed, shown))
        assertEquals(source, reopened)
    }
}

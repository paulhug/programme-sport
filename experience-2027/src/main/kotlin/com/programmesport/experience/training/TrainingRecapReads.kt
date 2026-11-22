package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.Session

/** RAM binding of the actual source and rendered recap. Never reconstruct it from a date or ID. */
data class TrainingRecapReadReview(val source: Session, val report: SessionReport)

object TrainingRecapReads {
    fun review(source: Session?, report: SessionReport): TrainingRecapReadReview? {
        source ?: return null
        if (source.id != report.sessionId || report.closed != (source.finished != null) ||
            report.totals.setsDone != source.actual.size || report.lines.map { it.stepId } != source.plan.steps.map { it.id }) return null
        val actual = source.actual.associateBy { it.id }
        if (actual.size != source.actual.size) return null
        val shownIds = report.lines.flatMap { it.sets }.map { it.resultId }
        if (shownIds.size != actual.size || shownIds.toSet() != actual.keys) return null
        val corrected = source.corrections.filter { it.kind == ActionKind.EDIT_RESULT.name }.map { it.target }.toSet()
        for (line in report.lines) {
            val step = source.plan.steps.singleOrNull { it.id == line.stepId } ?: return null
            if (line.exerciseId != step.exercise || line.block != step.block) return null
            for (shown in line.sets) {
                val result = actual[shown.resultId] ?: return null
                if (result.step != step.id || result.exercise != step.exercise || result.block != step.block ||
                    result.ordinal != shown.ordinal || shown.corrected != (result.id in corrected) ||
                    LiveSessions.setText(result) != shown.actualFr) return null
            }
        }
        return TrainingRecapReadReview(source, report)
    }

    fun accepts(review: TrainingRecapReadReview?, source: Session?, report: SessionReport): Boolean =
        review != null && source == review.source && report == review.report

    fun hasStep(review: TrainingRecapReadReview?, stepId: String): Boolean =
        review?.report?.lines?.any { it.stepId == stepId } == true

    fun hasExercise(review: TrainingRecapReadReview?, exerciseId: String): Boolean =
        review?.report?.lines?.any { it.exerciseId == exerciseId } == true

    fun hasSet(review: TrainingRecapReadReview?, resultId: String): Boolean =
        review?.source?.actual?.singleOrNull { it.id == resultId } != null
}

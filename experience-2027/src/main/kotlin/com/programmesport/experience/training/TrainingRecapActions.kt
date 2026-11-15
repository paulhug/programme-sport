package com.programmesport.experience.training

import com.programmesport.*
import kotlinx.serialization.decodeFromString

/** Volatile review only. A closed recap cannot authorize deletion of a later revision. */
data class TrainingRecapDeleteReview(val source: Session?, val report: SessionReport)

object TrainingRecapActions {
    fun review(source: Session?, report: SessionReport): TrainingRecapDeleteReview? =
        if (!report.closed || source != null && (source.id != report.sessionId || source.finished == null)) null
        else TrainingRecapDeleteReview(source, report)

    fun accepts(review: TrainingRecapDeleteReview, source: Session?, report: SessionReport): Boolean =
        source == review.source && report == review.report && TrainingRecapActions.review(source, report) != null

    /** Only the workout and its linked raw observations participate, never unrelated synchronization. */
    fun heads(id: String, entries: List<Entry>): Set<String>? = runCatching {
        val related = entries.filter { !it.deleted && it.kind in setOf("session", "activity", "benchmark", "test") &&
            // The repository writes the bare entity id; its head key alone is "kind:entity".
            (it.entity == id || it.entity == "${it.kind}:$id") }
        require(related.any { it.kind == "session" })
        val rawIds = related.singleOrNull { it.kind == "activity" }?.let { Codec.json.decodeFromString<Activity>(it.payload).rawObservationIds }.orEmpty()
        (related + entries.filter { !it.deleted && it.kind == "raw_activity" && it.entity.removePrefix("raw_activity:") in rawIds }).map { it.id }.toSet()
    }.getOrNull()
}

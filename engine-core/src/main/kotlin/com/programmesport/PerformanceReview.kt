package com.programmesport

enum class PerformanceMetric(val label: String, val unit: String) {
    REPS("Répétitions totales", "rép."),
    BEST_REPS("Meilleure série en répétitions", "rép."),
    MEAN_REPS("Répétitions moyennes par série", "rép./série"),
    SECONDS("Durée totale effectuée", "s"),
    BEST_SECONDS("Plus longue série en durée", "s"),
    DISTANCE("Distance totale effectuée", "m");

    fun value(e: ExerciseExposure): Double? =
        when (this) {
            REPS -> e.totalReps?.toDouble()
            BEST_REPS -> if (e.totalReps != null) e.bestReps?.toDouble() else null
            MEAN_REPS -> e.totalReps?.takeIf { e.sets.isNotEmpty() }?.toDouble()?.div(e.sets.size)
            SECONDS -> e.totalSeconds?.toDouble()
            BEST_SECONDS -> if (e.totalSeconds != null) e.bestSeconds?.toDouble() else null
            DISTANCE -> e.totalDistance
        }?.takeIf { it.isFinite() }
}

data class PerformancePoint(val at: Long, val activity: String, val value: Double?)

data class ComparableReference(
    val median: Double,
    val points: List<PerformancePoint>,
    val change: Double,
    val restsKnown: Boolean,
)

data class HistoricalEstimate(val value: Double, val set: SetResult)

data class PerformanceReview(
    val latest: PerformancePoint?,
    val bestHistorical: PerformancePoint?,
    val bestRecent: PerformancePoint?,
    val workingReference: ExerciseExposure?,
    val comparable: ComparableReference?,
    val e1rm: HistoricalEstimate?,
) {
    companion object {
        const val RECENT_DAYS = 28
        const val DAY = 86400000L

        /** Read-only facts for ONE exercise, exact load/material and side convention. */
        fun build(
            activities: List<Activity>,
            exercise: String,
            key: ExerciseLoad,
            metric: PerformanceMetric,
            now: Long,
        ): PerformanceReview {
            val rows =
                ExerciseProgress.exposures(activities, exercise, now).filter { it.key == key }
            fun point(e: ExerciseExposure) = PerformancePoint(e.at, e.activity, metric.value(e))
            val recentFrom = now - RECENT_DAYS * DAY
            val reliable = rows.filter { it.completed && it.usual && it.techniqueKnown }
            fun best(exposures: List<ExerciseExposure>) =
                exposures
                    .map(::point)
                    .filter { it.value != null }
                    .maxWithOrNull(
                        compareBy<PerformancePoint> { it.value!! }
                            .thenBy { it.at }
                            .thenBy { it.activity }
                    )
            val latest = rows.lastOrNull()
            fun complete(e: ExerciseExposure): Boolean {
                val target = e.target ?: return false
                return e.completed && e.sets.size == target.sets &&
                    e.sets.map { it.ordinal }.sorted() == (1..target.sets).toList() &&
                    e.sets.all {
                        it.step == target.id &&
                            it.exercise == target.exercise &&
                            it.block == target.block &&
                            it.load == target.load &&
                            it.perSide == target.perSide
                    }
            }
            // Never skip a latest unknown, modified-context or stale performance to imply a current
            // trend.
            val comparable =
                if (
                    latest != null &&
                        latest.at >= recentFrom &&
                        latest.usual &&
                        latest.techniqueKnown &&
                        complete(latest) &&
                        metric.value(latest) != null
                ) {
                    reliable
                        .filter {
                            it.at >= recentFrom &&
                                complete(it) &&
                                it.samePrescription(latest) &&
                                metric.value(it) != null
                        }
                        .takeLast(5)
                        .takeIf { it.size >= 3 }
                        ?.let { group ->
                            val points = group.map(::point)
                            ComparableReference(
                                Analytics.median(points.map { it.value!! }),
                                points,
                                points.last().value!! - points.first().value!!,
                                group.all { e -> e.sets.all { it.realRest != null } },
                            )
                        }
                } else null
            val estimate =
                reliable
                    .flatMap { it.sets }
                    .mapNotNull { set ->
                        Analytics.e1rm(set)?.let { HistoricalEstimate(it, set) }
                    }
                    .maxWithOrNull(
                        compareBy<HistoricalEstimate> { it.value }
                            .thenBy { it.set.at }
                            .thenBy { it.set.id }
                    )
            return PerformanceReview(
                latest?.let(::point),
                best(reliable),
                best(reliable.filter { it.at >= recentFrom }),
                rows.lastOrNull { WorkReference.issues(it).isEmpty() },
                comparable,
                estimate,
            )
        }
    }
}

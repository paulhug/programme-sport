package com.programmesport

import kotlin.math.abs

data class EndurancePoint(
    val activity: String,
    val at: Long,
    val distanceM: Double?,
    val durationSeconds: Long?,
    val paceSecondsPerKm: Double?,
    val carriedKg: Double?,
    val rpe: Double?,
    val context: String,
    /** The canonical activity remains readable; unresolved facts cannot become a benchmark. */
    val reviewRequired: Boolean = false,
)

data class EnduranceComparison(
    val points: List<EndurancePoint>,
    val medianPaceSecondsPerKm: Double,
    val paceChangeSecondsPerKm: Double,
)

data class EnduranceReview(
    val sport: String,
    val rows: List<EndurancePoint>,
    val latest: EndurancePoint?,
    val longest: EndurancePoint?,
    val fastestHistorical: EndurancePoint?,
    val fastestRecent: EndurancePoint?,
    val comparable: EnduranceComparison?,
)

object EnduranceProgress {
    const val RECENT_DAYS = 28
    private const val DAY = 86_400_000L
    private const val DISTANCE_TOLERANCE = .05
    private val comparableContexts = setOf("normal", "test")

    /**
     * Descriptive review of running or loaded walking facts. The latest row is never skipped to
     * manufacture a current trend: missing distance, duration or carried load keeps the comparison
     * unavailable. A comparison only joins activities within ±5% of the latest distance and, for
     * ruck, with the exact same declared load.
     * Activities awaiting review remain dated rows, with their numeric evidence available in the
     * canonical detail. Their unresolved values cannot feed pace, volume, records or comparisons.
     */
    fun build(activities: List<Activity>, sport: String, now: Long): EnduranceReview {
        require(sport in setOf("run", "ruck"))
        val observed =
            activities
                .asSequence()
                .filter { ActivityFacts.setsAreFacts(it) && it.sport == sport && it.at <= now }
                .sortedWith(compareBy<Activity> { it.at }.thenBy { it.id })
                .distinctBy { it.id }
                .toList()
        val rows = observed.map(::point)
        // Partial work remains visible as volume; it cannot validate a record or trend.
        val completedIds = observed.filter(ActivityFacts::isCompleted).mapTo(hashSetOf()) { it.id }
        // An elapsed average and an active average are distinct source conventions.
        // For running, continuous effort and effort volume retain the existing verdict distinction.
        val durationBases = observed.associate { activity ->
            val verdict = ActiveDuration.verdict(activity)
            activity.id to ((verdict.activeSeconds != null) to
                (sport == "run" && verdict.continuousEffortDemonstrated))
        }
        val latest = rows.lastOrNull()
        val complete = rows.filter { it.activity in completedIds && it.paceSecondsPerKm != null }
        val longest =
            rows.filter { it.activity in completedIds && it.distanceM != null }.maxWithOrNull(
                compareBy<EndurancePoint> { it.distanceM!! }
                    .thenBy { it.at }
                    .thenBy { it.activity }
            )
        val profile = latest?.takeIf { eligibleProfile(it, sport) }
        val comparableRows =
            profile?.let { reference ->
                complete.filter { comparable(it, reference, sport) &&
                    durationBases[it.activity] == durationBases[reference.activity] }
            } ?: emptyList()
        val fastestHistorical = fastest(comparableRows)
        val recentFrom = now - RECENT_DAYS * DAY
        val recent = comparableRows.filter { it.at >= recentFrom }
        val fastestRecent = fastest(recent)
        val trendRows = recent.takeLast(5)
        val comparison =
            trendRows.takeIf { it.size >= 3 && it.last().activity == latest?.activity }?.let {
                val paces = it.map { point -> point.paceSecondsPerKm!! }
                EnduranceComparison(
                    it,
                    Analytics.median(paces),
                    paces.last() - paces.first(),
                )
            }
        return EnduranceReview(
            sport,
            rows,
            latest,
            longest,
            fastestHistorical,
            fastestRecent,
            comparison,
        )
    }

    private fun point(activity: Activity): EndurancePoint {
        val onlyDurationMissing = activity.duration == null && activity.activeDuration == null &&
            activity.effortContinuity == EffortContinuity.PAR_DEFAULT
        if ((!onlyDurationMissing && ActiveDuration.verdict(activity).admissibility == ActiveDuration.Admissibility.REJECTED) || ActivityFacts.outdoorNeedsReview(activity) || activity.reviewState == ReviewState.TO_REVIEW || activity.conflicts.isNotEmpty())
            return EndurancePoint(activity.id, activity.at, null, null, null, null, null,
                activity.context, reviewRequired = true)
        val distance = activity.distanceM?.takeIf { it.isFinite() && it > 0 }
        val duration = ActiveDuration.admissibleSeconds(activity)
        val pace =
            if (distance != null && duration != null)
                (duration * 1000.0 / distance).takeIf { it.isFinite() && it > 0 }
            else null
        return EndurancePoint(
            activity.id,
            activity.at,
            distance,
            duration,
            pace,
            activity.carriedKg?.takeIf { it.isFinite() && it >= 0 },
            activity.rpe?.takeIf { it.isFinite() && it in 0.0..10.0 },
            activity.context,
        )
    }

    private fun eligibleProfile(point: EndurancePoint, sport: String): Boolean =
        point.paceSecondsPerKm != null &&
            point.context in comparableContexts &&
            (sport != "ruck" || point.carriedKg != null)

    private fun comparable(
        point: EndurancePoint,
        reference: EndurancePoint,
        sport: String,
    ): Boolean =
        point.context == reference.context &&
            abs(point.distanceM!! - reference.distanceM!!) / reference.distanceM <=
                DISTANCE_TOLERANCE &&
            (sport != "ruck" || point.carriedKg == reference.carriedKg)

    private fun fastest(points: List<EndurancePoint>) =
        points.minWithOrNull(
            compareBy<EndurancePoint> { it.paceSecondsPerKm!! }
                .thenByDescending { it.at }
                .thenBy { it.activity }
        )
}

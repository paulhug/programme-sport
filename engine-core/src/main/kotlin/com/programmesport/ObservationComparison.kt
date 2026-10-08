package com.programmesport

import kotlin.math.floor

data class ObservedQuartileRange(
    val lowerQuartile: Double,
    val upperQuartile: Double,
    val count: Int,
)

data class ObservationSourceComparison(
    val sourceName: String,
    val origin: Origin,
    val currentCount: Int,
    val previousCount: Int,
    val currentMean: Double?,
    val previousMean: Double?,
    val meanDelta: Double?,
    val relativeMeanDeltaPercent: Double?,
    val habitualRange: ObservedQuartileRange?,
)

data class ObservationPeriodComparison(
    val previousFrom: Long?,
    val previousUntil: Long?,
    val sources: List<ObservationSourceComparison>,
)

/**
 * Describes current, materialized observations only. A caller must supply the journal's
 * current projection, never historical revisions or deleted observations. All statistics
 * use the complete filtered records, independently of the chart's 180-point display cap.
 *
 * A habitual range is the empirical interquartile range of the preceding interval, not a
 * clinical reference or a prediction. Estimates and calculated values cannot establish it.
 */
object ObservationComparison {
    const val MIN_BASELINE_OBSERVATIONS = 8

    fun build(
        observations: List<Observation>,
        metric: String,
        unit: String,
        from: Long,
        until: Long,
        zone: String,
        origin: Origin? = null,
        source: String? = null,
    ): ObservationPeriodComparison {
        require(from <= until)
        val preceding =
            if (from == Long.MIN_VALUE) null
            else try {
                val duration = Math.addExact(Math.subtractExact(until, from), 1L)
                Math.subtractExact(from, duration) to Math.subtractExact(from, 1L)
            } catch (_: ArithmeticException) {
                null
            }
        fun series(values: List<Observation>, start: Long, end: Long) =
            ObservationAnalytics.series(values, metric, unit, start, end, zone,
                MeasureGrouping.RAW, origin, source)
        val current = series(observations, from, until).raw
        val previous = preceding?.let { (start, end) -> series(observations, start, end).raw }.orEmpty()
        val currentSources = current.groupBy { it.source.name to it.source.origin }
        val previousSources = previous.groupBy { it.source.name to it.source.origin }
        val keys = (currentSources.keys + previousSources.keys)
            .sortedWith(compareBy<Pair<String, Origin>> { it.first }.thenBy { it.second.name })
        val rows = keys.map { key ->
            val currentValues = currentSources[key].orEmpty()
            val previousValues = previousSources[key].orEmpty()
            val currentMean = currentValues.takeIf { it.isNotEmpty() }
                ?.let { series(it, from, until).summary?.mean }
            val previousMean = preceding?.let { (start, end) ->
                previousValues.takeIf { it.isNotEmpty() }?.let { series(it, start, end).summary?.mean }
            }
            val delta = if (currentMean != null && previousMean != null)
                (currentMean - previousMean).takeIf { it.isFinite() } else null
            val relative = if (delta != null && previousMean != null && previousMean != 0.0)
                (delta / previousMean * 100).takeIf { it.isFinite() } else null
            val range = if (previousValues.size >= MIN_BASELINE_OBSERVATIONS &&
                key.second !in setOf(Origin.ESTIMATED, Origin.CALCULATED)) {
                val sorted = previousValues.map { it.value }.sorted()
                ObservedQuartileRange(quantile(sorted, .25), quantile(sorted, .75), sorted.size)
            } else null
            ObservationSourceComparison(key.first, key.second, currentValues.size,
                previousValues.size, currentMean, previousMean, delta, relative, range)
        }
        return ObservationPeriodComparison(preceding?.first, preceding?.second, rows)
    }

    /** Linear interpolation uses convex weights to avoid overflow of upper - lower. */
    private fun quantile(sorted: List<Double>, fraction: Double): Double {
        val position = (sorted.size - 1) * fraction
        val lower = floor(position).toInt()
        val weight = position - lower
        val upper = minOf(lower + 1, sorted.lastIndex)
        return sorted[lower] * (1.0 - weight) + sorted[upper] * weight
    }
}

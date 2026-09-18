package com.programmesport

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class MeasureGrouping {
    RAW,
    DAY,
    WEEK,
    MONTH,
}

enum class MeasureStatistic {
    MEAN,
    MINIMUM,
    MAXIMUM,
    MEDIAN,
    LAST,
}

data class MeasureSummary(
    val count: Int,
    val minimum: Double,
    val maximum: Double,
    val mean: Double,
    val median: Double,
    val first: Double,
    val last: Double,
    val change: Double?,
    val relativeChangePercent: Double?,
)

data class MeasureBucket(val at: Long, val summary: MeasureSummary) {
    fun value(statistic: MeasureStatistic): Double =
        when (statistic) {
            MeasureStatistic.MEAN -> summary.mean
            MeasureStatistic.MINIMUM -> summary.minimum
            MeasureStatistic.MAXIMUM -> summary.maximum
            MeasureStatistic.MEDIAN -> summary.median
            MeasureStatistic.LAST -> summary.last
        }
}

data class MeasureDistribution(val lower: Double, val upper: Double, val count: Int)

data class MeasureSeries(
    val raw: List<Observation>,
    val summary: MeasureSummary?,
    val buckets: List<MeasureBucket>,
    val distribution: List<MeasureDistribution>,
)

/** Descriptive statistics only. Never changes journal facts or training prescriptions. */
object ObservationAnalytics {
    fun series(
        observations: List<Observation>,
        metric: String,
        unit: String,
        from: Long,
        until: Long,
        zone: String,
        grouping: MeasureGrouping = MeasureGrouping.DAY,
        origin: Origin? = null,
        source: String? = null,
    ): MeasureSeries {
        require(from <= until)
        val calendar = ZoneId.of(zone)
        val raw =
            observations
                .filter {
                    it.metric == metric &&
                        it.unit == unit &&
                        it.at in from..until &&
                        it.value.isFinite() &&
                        it.value >= 0 &&
                        (origin == null || it.source.origin == origin) &&
                        (source == null || it.source.name == source)
                }
                .sortedWith(compareBy<Observation> { it.at }.thenBy { it.id })
        if (raw.isEmpty()) return MeasureSeries(emptyList(), null, emptyList(), emptyList())
        val buckets =
            if (grouping == MeasureGrouping.RAW) {
                raw.map { MeasureBucket(it.at, summarize(listOf(it.value))) }
            } else
                raw.groupBy {
                        val day = Instant.ofEpochMilli(it.at).atZone(calendar).toLocalDate()
                        val start =
                            when (grouping) {
                                MeasureGrouping.WEEK ->
                                    day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                MeasureGrouping.MONTH -> day.withDayOfMonth(1)
                                else -> day
                            }
                        start.atStartOfDay(calendar).toInstant().toEpochMilli()
                    }
                    .map { (at, values) -> MeasureBucket(at, summarize(values.map { it.value })) }
        val values = raw.map { it.value }
        return MeasureSeries(raw, summarize(values), buckets, distribution(values))
    }

    private fun summarize(values: List<Double>): MeasureSummary {
        val sorted = values.sorted()
        val count = sorted.size
        val middle = count / 2
        val median =
            if (count % 2 == 0) sorted[middle - 1] / 2 + sorted[middle] / 2 else sorted[middle]
        val change =
            if (count >= 2) (values.last() - values.first()).takeIf { it.isFinite() } else null
        val relative =
            if (change != null && values.first() != 0.0)
                (change / values.first() * 100).takeIf { it.isFinite() }
            else null
        return MeasureSummary(
            count,
            sorted.first(),
            sorted.last(),
            values.sumOf { it / count },
            median,
            values.first(),
            values.last(),
            change,
            relative,
        )
    }

    private fun distribution(values: List<Double>): List<MeasureDistribution> {
        val low = values.min()
        val high = values.max()
        if (low == high) return listOf(MeasureDistribution(low, high, values.size))
        val size = minOf(8, values.size)
        val range = high - low
        val counts = IntArray(size)
        values.forEach { counts[((it - low) / range * size).toInt().coerceIn(0, size - 1)]++ }
        return List(size) { i ->
            MeasureDistribution(
                low + range * (i.toDouble() / size),
                if (i == size - 1) high else low + range * ((i + 1.0) / size),
                counts[i],
            )
        }
    }
}

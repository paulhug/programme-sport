package com.programmesport.healtharchive

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*

/** A calculated day is not an original sample. Empty days are absent rather than zero. */
data class HealthMetricDayAggregate(val day: LocalDate, val from: Instant, val until: Instant,
    val count: Long, val sum: BigDecimal, val minimum: HealthDashboardValue,
    val maximum: HealthDashboardValue, val latest: HealthDashboardValue,
    /** Derived from all received intervals of this day; null when no interval proof was read. */
    val quantity: HealthIntervalTotal? = null) {
    init { require(from < until && count > 0) }
    val mean get() = sum.divide(BigDecimal(count), 6, RoundingMode.HALF_UP)
    override fun toString() = "HealthMetricDayAggregate(REDACTED)"
}

/** Only the number/sum and true extrema survive each bounded reading batch. */
class HealthMetricDayAccumulator(val day: LocalDate, val from: Instant, val until: Instant) {
    private var count = 0L
    private var sum = BigDecimal.ZERO
    private var minimum: HealthDashboardValue? = null
    private var maximum: HealthDashboardValue? = null
    private var latest: HealthDashboardValue? = null
    fun add(values: List<HealthDashboardValue>) {
        values.distinctBy { it.id }.forEach(::addObservation)
    }
    /** The streaming reader already deduplicates each source record. Avoid constructing
     * a singleton list, hash set and two series triples for every archived sample. */
    fun addObservation(value: HealthDashboardValue) {
        require(value.at >= from && value.at < until)
        minimum?.let { require(it.metric == value.metric && it.unit == value.unit && it.sourceKey == value.sourceKey) }
        count = Math.addExact(count, 1); sum = sum.add(value.value)
        if (minimum == null || value.value < minimum!!.value) minimum = value
        if (maximum == null || value.value > maximum!!.value) maximum = value
        if (latest == null || value.at > latest!!.at) latest = value
    }
    fun build(): HealthMetricDayAggregate? = minimum?.let {
        HealthMetricDayAggregate(day, from, until, count, sum, it, maximum!!, latest!!)
    }
    override fun toString() = "HealthMetricDayAccumulator(REDACTED)"
}

data class HealthMetricAggregateStatistics(val observations: Long, val daysObserved: Int,
    val mean: BigDecimal, val minimum: HealthDashboardValue, val maximum: HealthDashboardValue,
    val latest: HealthDashboardValue, val dayLowerQuartile: BigDecimal?, val dayUpperQuartile: BigDecimal?) {
    override fun toString() = "HealthMetricAggregateStatistics(REDACTED)"
}

object HealthMetricAggregates {
    fun statistics(days: List<HealthMetricDayAggregate>): HealthMetricAggregateStatistics? {
        if (days.isEmpty()) return null
        require(days.map { Triple(it.minimum.metric, it.minimum.unit, it.minimum.sourceKey) }.distinct().size == 1)
        require(days.groupBy { it.day }.values.all { group -> group.distinct().size == 1 }) { "HEALTH_AGGREGATE_DAY_DUPLICATE" }
        val unique = days.distinctBy { it.day }
        val count = unique.fold(0L) { count, day -> Math.addExact(count, day.count) }
        val mean = unique.fold(BigDecimal.ZERO) { sum, day -> sum.add(day.sum) }.divide(BigDecimal(count), 6, RoundingMode.HALF_UP)
        val sorted = unique.map { it.mean }.sorted()
        fun quartile(p: String): BigDecimal? {
            if (sorted.size < 8) return null
            val rank = BigDecimal(p).multiply(BigDecimal(sorted.lastIndex)); val low = rank.toInt()
            return sorted[low].add((sorted.getOrNull(low + 1) ?: sorted[low]).subtract(sorted[low]).multiply(rank.subtract(BigDecimal(low))))
        }
        return HealthMetricAggregateStatistics(count, unique.size, mean, unique.minBy { it.minimum.value }.minimum,
            unique.maxBy { it.maximum.value }.maximum, unique.maxBy { it.latest.at }.latest, quartile("0.25"), quartile("0.75"))
    }
}

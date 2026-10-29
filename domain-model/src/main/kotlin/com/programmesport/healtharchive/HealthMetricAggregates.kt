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
    private interface Witness {
        val number:BigDecimal
        val at:Instant
        fun materialize():HealthDashboardValue
    }
    private class Eager(val value:HealthDashboardValue):Witness {
        override val number get()=value.value
        override val at get()=value.at
        override fun materialize()=value
    }
    private class Numeric(val point:HealthEpisodes.QuantifiedPoint,val source:HealthMetricExplorer.PointSource):Witness {
        override val number get()=point.value
        override val at get()=point.start
        override fun materialize()=requireNotNull(HealthMetricExplorer.value(point,source))
    }
    private var minimum:Witness?=null
    private var maximum:Witness?=null
    private var latest:Witness?=null
    private var metric:String?=null
    private var unit:String?=null
    private var sourceKey:String?=null
    fun add(values: List<HealthDashboardValue>) {
        values.distinctBy { it.id }.forEach(::addObservation)
    }
    fun addObservation(value:HealthDashboardValue)=addCandidate(value.metric,value.unit,value.sourceKey,value.value,value.at) {Eager(value)}
    fun addQuantified(point:HealthEpisodes.QuantifiedPoint,source:HealthMetricExplorer.PointSource) {
        require(HealthMetricExplorer.acceptsPoint(point))
        addCandidate(HealthMetricExplorer.metricName(point.metric),point.unit,source.identity,point.value,point.start) {Numeric(point,source)}
    }
    /** Keep three small witnesses per day, never a decoded source record or sample array. */
    private inline fun addCandidate(metric:String,unit:String,sourceKey:String,number:BigDecimal,at:Instant,create:()->Witness) {
        require(at>=from && at<until)
        if(this.metric!=null)require(this.metric==metric && this.unit==unit && this.sourceKey==sourceKey)
        else {this.metric=metric;this.unit=unit;this.sourceKey=sourceKey}
        count=Math.addExact(count,1);sum=sum.add(number)
        val low=minimum==null || number<minimum!!.number
        val high=maximum==null || number>maximum!!.number
        val last=latest==null || at>latest!!.at
        if(low || high || last) {
            val witness=create()
            if(low)minimum=witness
            if(high)maximum=witness
            if(last)latest=witness
        }
    }
    fun build():HealthMetricDayAggregate? {
        if(minimum==null)return null
        fun materialize(w:Witness):HealthDashboardValue=w.materialize().also {
            require(it.metric==metric && it.unit==unit && it.sourceKey==sourceKey && it.at==w.at && it.value==w.number)
        }
        return HealthMetricDayAggregate(day,from,until,count,sum,materialize(minimum!!),materialize(maximum!!),materialize(latest!!))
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

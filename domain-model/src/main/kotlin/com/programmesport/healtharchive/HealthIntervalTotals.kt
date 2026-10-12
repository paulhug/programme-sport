package com.programmesport.healtharchive

import java.math.BigDecimal
import java.time.*

enum class HealthIntervalRelation { DISJOINT, ADJACENT, PARTIAL_OVERLAP, EXACT_DUPLICATE, CONTAINMENT, INVALID }
enum class HealthQuantityIssue { INCOMPLETE_READING, INVALID_INTERVAL, INVALID_QUANTITY, OVERLAP, DUPLICATE_INTERVAL,
    CROSSES_WINDOW, MULTIPLE_REVISIONS, HISTORICAL_VERSION, COLLIDING_ID, SOURCE_UNSPECIFIED }
data class HealthQuantityRead(val totals:List<HealthIntervalTotal>,val complete:Boolean) {
    override fun toString()="HealthQuantityRead(REDACTED)"
}
data class HealthIntervalTotal(val series: HealthSeriesId, val from: Instant, val until: Instant,
    val observations: Int, val verifiedTotal: BigDecimal?, val issues: Set<HealthQuantityIssue>,
    val receivedIntervalsCoverWindow: Boolean = false) {
    /** Verifies only the sum of RECEIVED intervals, never provider/import exhaustiveness. */
    val scope get() = "RECEIVED_INTERVALS"
    override fun toString() = "HealthIntervalTotal(REDACTED)"
}

/** Exact half-open intervals; no quantity proration and no inference of transport duplicates. */
object HealthIntervalTotals {
    val metrics = setOf("steps", "active_energy", "total_energy")
    fun relation(a: Instant, b: Instant, c: Instant, d: Instant): HealthIntervalRelation = when {
        b <= a || d <= c -> HealthIntervalRelation.INVALID
        b < c || d < a -> HealthIntervalRelation.DISJOINT
        b == c || d == a -> HealthIntervalRelation.ADJACENT
        a == c && b == d -> HealthIntervalRelation.EXACT_DUPLICATE
        a <= c && b >= d || c <= a && d >= b -> HealthIntervalRelation.CONTAINMENT
        else -> HealthIntervalRelation.PARTIAL_OVERLAP
    }
    fun day(values: List<HealthDashboardValue>, day: LocalDate, zone: ZoneId, complete: Boolean = true) =
        inspect(values, day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant(), complete)

    fun inspect(values: List<HealthDashboardValue>, from: Instant, until: Instant,
        complete: Boolean = true): List<HealthIntervalTotal> {
        require(from < until && values.size <= 20_000) { "HEALTH_FACT_POINT_LIMIT" }
        return values.filter { it.metric in metrics && it.personalDecision != HealthPointDecision.EXCLUDED &&
            it.at < until && (it.until?.let { end -> end > from || end <= it.at && it.at >= from } ?: (it.at >= from)) }
            .groupBy(HealthSeriesId::of).map { (series, supplied) ->
                val issues = linkedSetOf<HealthQuantityIssue>()
                if (!complete) issues.add(HealthQuantityIssue.INCOMPLETE_READING)
                val unique = supplied.distinctBy { it.id }
                if(unique.any { it.revisionInfo?.current==false })issues.add(HealthQuantityIssue.HISTORICAL_VERSION)
                if (supplied.groupBy { it.id }.values.any { it.distinct().size != 1 }) issues.add(HealthQuantityIssue.COLLIDING_ID)
                if (unique.groupBy { it.recordKey }.any { (key, versions) -> key != null && versions.map { it.revision }.distinct().size > 1 })
                    issues.add(HealthQuantityIssue.MULTIPLE_REVISIONS)
                // Null producer is not repaired by treating a transport channel as a producer.
                val source = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(series.sourceKey) as? kotlinx.serialization.json.JsonArray }.getOrNull()
                if (source?.getOrNull(1) == null || source[1] == kotlinx.serialization.json.JsonNull)
                    issues.add(HealthQuantityIssue.SOURCE_UNSPECIFIED)
                val valid = unique.filter { v ->
                    val end = v.until
                    if(v.value.precision()>128 || v.value.scale() !in -128..128) {
                        issues.add(HealthQuantityIssue.INVALID_QUANTITY);false
                    } else if (end == null || end <= v.at || v.value.signum() < 0) {
                        issues.add(HealthQuantityIssue.INVALID_INTERVAL); false
                    } else {
                        if (v.at < from || end > until) issues.add(HealthQuantityIssue.CROSSES_WINDOW)
                        true
                    }
                }.sortedWith(compareBy<HealthDashboardValue> { it.at }.thenBy { it.until }.thenBy { it.id })
                var covering: HealthDashboardValue? = null
                valid.forEach { next ->
                    covering?.let { previous ->
                        when (relation(previous.at, previous.until!!, next.at, next.until!!)) {
                            HealthIntervalRelation.EXACT_DUPLICATE -> issues.add(HealthQuantityIssue.DUPLICATE_INTERVAL)
                            HealthIntervalRelation.CONTAINMENT, HealthIntervalRelation.PARTIAL_OVERLAP -> issues.add(HealthQuantityIssue.OVERLAP)
                            else -> Unit
                        }
                    }
                    if (covering == null || next.until!! > covering!!.until!!) covering = next
                }
                HealthIntervalTotal(series, from, until, unique.size,
                    if (issues.isEmpty() && valid.isNotEmpty()) valid.fold(BigDecimal.ZERO) { total, v -> total.add(v.value) } else null, issues,
                    valid.isNotEmpty() && valid.first().at==from && valid.last().until==until &&
                        valid.zipWithNext().all { (a,b) -> a.until==b.at })
            }
    }
}

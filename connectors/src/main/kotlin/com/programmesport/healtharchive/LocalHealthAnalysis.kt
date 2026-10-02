package com.programmesport.healtharchive

import java.time.Instant
import java.time.Duration
import kotlin.math.sqrt

enum class HealthFamily { RUNNING, LOAD, PAIN, SLEEP, HRV, RESTING_HR, ENERGY_SCORE, BODY, VITALS, NUTRITION, LOCATION }
enum class FindingKind { OBSERVATION, TREND, CORRELATION, HYPOTHESIS, INSUFFICIENT_DATA }
enum class AnalysisNeed { RUNNING_FORM, RECOVERY, BODY_CHANGE, RECENT_RUNNING, AVAILABLE_DATA }

data class RetrievalPlan(val primary: Set<HealthFamily>, val optionalFollowUp: Set<HealthFamily>)
object HealthRetrieval {
    fun plan(need: AnalysisNeed): RetrievalPlan = when (need) {
        AnalysisNeed.RUNNING_FORM -> RetrievalPlan(setOf(HealthFamily.RUNNING, HealthFamily.LOAD, HealthFamily.PAIN),
            setOf(HealthFamily.SLEEP, HealthFamily.HRV, HealthFamily.RESTING_HR, HealthFamily.ENERGY_SCORE))
        AnalysisNeed.RECOVERY -> RetrievalPlan(setOf(HealthFamily.LOAD, HealthFamily.SLEEP, HealthFamily.HRV, HealthFamily.RESTING_HR),
            setOf(HealthFamily.PAIN, HealthFamily.ENERGY_SCORE))
        AnalysisNeed.BODY_CHANGE -> RetrievalPlan(setOf(HealthFamily.BODY), setOf(HealthFamily.LOAD, HealthFamily.NUTRITION))
        AnalysisNeed.RECENT_RUNNING -> RetrievalPlan(setOf(HealthFamily.RUNNING), emptySet())
        AnalysisNeed.AVAILABLE_DATA -> RetrievalPlan(emptySet(), emptySet()) // catalog counts only, never all raw records.
    }
}

data class NormalizedPoint(val metric: String, val value: Double, val unit: String,
    val at: Instant, val source: RecordKey, val sourceRevision: String,
    val quality: String? = null, val derivedBy: String? = null) {
    override fun toString() = "NormalizedPoint(REDACTED)"
}
data class Normalization(val point: NormalizedPoint?, val issue: String?)
object HealthUnits {
    /** The raw original is retained elsewhere. Rejected/unknown units never become an estimate. */
    fun normalize(metric: String, value: Double?, unit: String, at: Instant,
        source: RecordKey, revision: String): Normalization {
        if (value == null) return Normalization(null, "MISSING")
        if (!value.isFinite()) return Normalization(null, "NON_FINITE")
        val conversion = when(metric to unit) {
            "speed" to "m/s" -> value to "m/s"
            "speed" to "km/h" -> value / 3.6 to "m/s"
            "weight" to "kg" -> value to "kg"
            "weight" to "g" -> value / 1000.0 to "kg"
            "heart_rate" to "bpm" -> value to "bpm"
            "hrv_rmssd" to "ms" -> value to "ms"
            "hrv_rmssd" to "s" -> value * 1000 to "ms"
            "cadence" to "steps/min" -> value to "steps/min"
            "power" to "W" -> value to "W"
            "spo2" to "%" -> value to "%"
            else -> return Normalization(null, "UNKNOWN_METRIC_OR_UNIT")
        }
        val x = conversion.first
        val range = when(metric) {
            "speed" -> 0.0..150.0; "weight" -> 0.1..1000.0; "heart_rate" -> 1.0..350.0
            "hrv_rmssd" -> 0.0..10000.0; "cadence" -> 0.0..500.0; "power" -> 0.0..10000.0
            "spo2" -> 0.0..100.0; else -> error("UNKNOWN_METRIC")
        }
        if (x !in range) return Normalization(null, "OUTSIDE_TECHNICAL_RANGE")
        return Normalization(NormalizedPoint(metric,x,conversion.second,at,source,revision),null)
    }
}

data class HealthQuery(val families: Set<HealthFamily>, val from: Instant, val until: Instant,
    val maxPoints: Int = 10000) {
    init { require(from < until && families.size in 1..8 && maxPoints in 1..10000)
        require(Duration.between(from,until) <= Duration.ofDays(366)) }
}

/** Implementation must use parameterized, indexed queries over confirmed canonical heads only. */
interface LocalHealthQueryPort {
    fun select(query: HealthQuery): QueryPage
}
data class QueryPage(val points: List<NormalizedPoint>, val truncated: Boolean,
    val missingFamilies: Set<HealthFamily> = emptySet())
data class MetricSummary(val metric: String, val unit: String, val count: Int,
    val mean: Double, val min: Double, val max: Double, val first: Instant, val last: Instant)
data class EvidenceRef(val key: RecordKey, val revision: String)
data class AnalysisSummary(val kind: FindingKind, val metrics: List<MetricSummary>,
    val evidence: List<EvidenceRef>, val evidenceTruncated: Boolean,
    val missingFamilies: Set<HealthFamily>, val partial: Boolean,
    val causalityEstablished: Boolean = false, val methodVersion: String = "descriptive-v1")

class LocalHealthAnalysis(private val source: LocalHealthQueryPort) {
    /** Explicit scope allows a second retrieval without giving the model SQL or database access. */
    fun summarize(query: HealthQuery, allowed: Set<HealthFamily>): AnalysisSummary {
        require(query.families.all { it in allowed }) { "ANALYSIS_SCOPE_NOT_AUTHORIZED" }
        require(HealthFamily.LOCATION !in query.families) { "PRECISE_LOCATION_NOT_IN_COMPACT_CONTEXT" }
        val page = source.select(query)
        require(page.points.size <= query.maxPoints)
        require(page.points.all { it.value.isFinite() && it.at >= query.from && it.at < query.until })
        val groups = page.points.groupBy { it.metric to it.unit }
        require(groups.size <= 16) { "ANALYSIS_SCOPE_TOO_WIDE" }
        val metrics = groups.entries.sortedBy { it.key.first + it.key.second }.map { (key, p) ->
            // Stable incremental mean; reject overflow instead of emitting Infinity to the LLM.
            var mean = 0.0
            p.forEachIndexed { i, point -> mean += (point.value - mean) / (i + 1) }
            require(mean.isFinite())
            MetricSummary(key.first,key.second,p.size,mean,p.minOf { it.value },p.maxOf { it.value },
                p.minOf { it.at },p.maxOf { it.at })
        }
        val refs = page.points.map { EvidenceRef(it.source,it.sourceRevision) }.distinct()
        return AnalysisSummary(if (metrics.isEmpty()) FindingKind.INSUFFICIENT_DATA else FindingKind.OBSERVATION,
            metrics,refs.take(32),refs.size>32,page.missingFamilies,page.truncated)
    }
}

data class Association(val kind: FindingKind, val pairs: Int, val coefficient: Double?,
    val causalityEstablished: Boolean = false, val method: String = "Pearson on caller-paired independent observations")
object HealthAssociations {
    /** Caller must pair by explicit session/date, report confounders, and avoid treating samples as independent sessions. */
    fun pearson(pairs: List<Pair<Double,Double>>): Association {
        require(pairs.size <= 10000 && pairs.all { it.first.isFinite() && it.second.isFinite() })
        if (pairs.size < 5) return Association(FindingKind.INSUFFICIENT_DATA,pairs.size,null)
        val mx = pairs.map { it.first }.average(); val my = pairs.map { it.second }.average()
        val vx = pairs.sumOf { (it.first-mx)*(it.first-mx) }; val vy = pairs.sumOf { (it.second-my)*(it.second-my) }
        val den = sqrt(vx) * sqrt(vy)
        if (!den.isFinite() || den == 0.0) return Association(FindingKind.INSUFFICIENT_DATA,pairs.size,null)
        val r = pairs.sumOf { (it.first-mx)*(it.second-my) } / den
        return if (r.isFinite()) Association(FindingKind.CORRELATION,pairs.size,r.coerceIn(-1.0,1.0))
            else Association(FindingKind.INSUFFICIENT_DATA,pairs.size,null)
    }
}

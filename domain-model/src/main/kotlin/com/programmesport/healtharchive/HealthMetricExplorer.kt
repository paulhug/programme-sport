package com.programmesport.healtharchive

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import kotlinx.serialization.json.*

/** Display windows use calendar boundaries; hourly movement uses Instants, including repeated DST hours. */
enum class HealthMetricPeriod(val label: String) {
    HOUR("Heures"), DAY("Jour"), WEEK("Semaine"), MONTH("Mois"), QUARTER("3 mois"), YEAR("Année"), ALL("Tout");
    fun range(day: LocalDate, zone: ZoneId, first: LocalDate? = null, hourOffset: Long = 0,
        hourMinutes: Int = 60): HealthMetricRange {
        val until = day.plusDays(1).atStartOfDay(zone).toInstant()
        if (this == HOUR) {
            require(hourMinutes in setOf(15, 60, 360))
            val start = day.atStartOfDay(zone).toInstant().plusSeconds(hourOffset.coerceAtLeast(0))
                .coerceAtMost(until.minusNanos(1))
            return HealthMetricRange(start, minOf(start.plusSeconds(hourMinutes * 60L), until))
        }
        val start = when (this) {
            DAY -> day
            WEEK -> day.minusDays(6)
            MONTH -> day.plusDays(1).minusMonths(1)
            QUARTER -> day.plusDays(1).minusMonths(3)
            YEAR -> day.plusDays(1).minusYears(1)
            // A future archive boundary must leave an honest empty past window, never an inverted range.
            ALL -> minOf(first ?: day.minusMonths(1).plusDays(1), day)
            HOUR -> error("handled above")
        }
        return HealthMetricRange(start.atStartOfDay(zone).toInstant(), until)
    }
    fun move(day: LocalDate, direction: Int): LocalDate = when (this) {
        HOUR, DAY -> day.plusDays(direction.toLong())
        WEEK -> day.plusWeeks(direction.toLong())
        MONTH -> day.plusMonths(direction.toLong())
        QUARTER -> day.plusMonths(3L * direction)
        YEAR, ALL -> day.plusYears(direction.toLong())
    }
}

data class HealthMetricRange(val from: Instant, val until: Instant) {
    init { require(from < until) }
    fun contains(at: Instant) = at >= from && at < until
    fun previous() = HealthMetricRange(from.minus(Duration.between(from, until)), from)
}

data class HealthMetricDescriptor(val metric: String, val family: String, val label: String,
    val unit: String, val source: String, val sourceKey: String, val revision: String, val at: Instant, val fine: Boolean = false) {
    val key get() = "$metric|$unit|$sourceKey"
    override fun toString() = "HealthMetricDescriptor(REDACTED)"
}

data class HealthMetricStatistics(val observations: Int, val daysObserved: Int,
    val minimum: HealthDashboardValue, val maximum: HealthDashboardValue,
    val mean: BigDecimal, val median: BigDecimal, val lowerQuartile: BigDecimal?, val upperQuartile: BigDecimal?) {
    override fun toString() = "HealthMetricStatistics(REDACTED)"
}

/** Source-specific descriptive calculations. A usual range is empirical, never a clinical target. */
object HealthMetricExplorer {
    const val CATALOG_FIELD = "_PS_METRIC_CATALOG"
    val fineTypes = setOf("HeartRateRecord", "SpeedRecord", "PowerRecord", "StepsCadenceRecord",
        "CyclingPedalingCadenceRecord", "SkinTemperatureRecord")
    fun sourceKey(raw: RawHealthRecord) = JsonArray(listOf(raw.key.provider, raw.provenance.application,
        raw.provenance.deviceId, raw.provenance.manufacturer, raw.provenance.model)
        .map { it?.let(::JsonPrimitive) ?: JsonNull }).toString()
    fun sourceLabel(raw: RawHealthRecord): String {
        val producer = HealthProducerLabels.known(raw.provenance.application)
            ?: if (raw.provenance.application == null) "Producteur non fourni" else "Autre application"
        val channel = when (raw.key.provider) {
            "samsung_direct" -> "Samsung direct"; "health_connect" -> "Health Connect"; else -> "Source locale"
        }
        return listOfNotNull(producer, channel, raw.provenance.model).joinToString(" · ")
    }
    fun metricName(metric: String) = when (metric) {
        "spo2" -> "oxygen"; "body_temperature" -> "temperature"; "respiratory_rate" -> "respiration"
        else -> metric
    }
    private val metricDetails = mapOf(
        "heart_rate" to ("Cardio" to "Fréquence cardiaque"),
        "resting_heart_rate" to ("Cardio" to "Fréquence cardiaque au repos"),
        "oxygen" to ("Cardio" to "Saturation en oxygène"),
        "hrv_rmssd" to ("Récupération" to "Variabilité cardiaque RMSSD"),
        "temperature" to ("Récupération" to "Température corporelle"),
        "skin_temperature" to ("Récupération" to "Température cutanée"),
        "skin_temperature_delta" to ("Récupération" to "Écart de température cutanée"),
        "respiration" to ("Récupération" to "Fréquence respiratoire"),
        "speed" to ("Activité" to "Vitesse"),
        "cadence" to ("Activité" to "Cadence"),
        "power" to ("Activité" to "Puissance"),
        "altitude" to ("Activité" to "Altitude"),
    )
    private fun details(metric: String): Pair<String, String>? = metricDetails[metric]
    private fun validSign(metric: String, value: BigDecimal) = value.signum() >= 0 || metric in
        setOf("temperature", "skin_temperature", "skin_temperature_delta", "altitude")

    /** A small discovery sample creates identities only. No sampled value becomes a long-term summary. */
    fun catalog(raw: RawHealthRecord): JsonArray {
        var budget = 512
        fun small(value: JsonElement): JsonElement {
            if (--budget < 0) return JsonNull
            return when (value) {
                is JsonArray -> JsonArray(value.take(16).map(::small))
                is JsonObject -> JsonObject(value.mapValues { small(it.value) })
                else -> value
            }
        }
        val sample = raw.copy(fields = small(raw.fields) as? JsonObject ?: JsonObject(emptyMap()))
        val discovered = buildList {
            HealthEpisodes.visitQuantities(VersionedHealthRecord("catalog",sample)) {point->
                if(point.isSummary || !point.path.contains("[") && raw.key.type !in fineTypes)return@visitQuantities
                val metric=metricName(point.metric)
                val labels=details(metric) ?: return@visitQuantities
                if(!validSign(metric,point.value))return@visitQuantities
                add(buildJsonObject {
                    put("metric",metric);put("unit",point.unit);put("family",labels.first);put("label",labels.second);put("at",point.start.toString())
                })
            }
            }.groupBy { it.getValue("metric").jsonPrimitive.content to it.getValue("unit").jsonPrimitive.content }
            .values.map { rows -> rows.maxBy { Instant.parse(it.getValue("at").jsonPrimitive.content) } }
        return JsonArray(discovered)
    }
    fun descriptors(record: VersionedHealthRecord): List<HealthMetricDescriptor> {
        if (record.navigationIssue != null || !HealthTimeAudit.inspect(record.raw).coherent) return emptyList()
        return (record.raw.fields[CATALOG_FIELD] as? JsonArray).orEmpty().mapNotNull { element ->
            val row = element as? JsonObject ?: return@mapNotNull null
            fun s(name: String) = (row[name] as? JsonPrimitive)?.contentOrNull
            HealthMetricDescriptor(s("metric") ?: return@mapNotNull null, s("family") ?: return@mapNotNull null,
                s("label") ?: return@mapNotNull null, s("unit") ?: return@mapNotNull null,
                sourceLabel(record.raw), sourceKey(record.raw), record.revision, Instant.parse(s("at") ?: record.raw.time.start), fine = true)
        }
    }
    fun value(point: EpisodeMetricPoint, raw: RawHealthRecord, revisionInfo: HealthRevisionInfo? = null,
        personalDecision: HealthPointDecision = if(point.excludedByUser) HealthPointDecision.EXCLUDED else HealthPointDecision.INCLUDED,
        includeExcluded: Boolean = false, sourceLabel: String = HealthMetricExplorer.sourceLabel(raw), sourceKey: String = HealthMetricExplorer.sourceKey(raw)): HealthDashboardValue? {
        if (point.excludedByUser && !includeExcluded || point.isSummary) return null
        val metric = metricName(point.metric)
        val labels = details(metric) ?: return null
        val number = point.evidence.normalizedValue ?: return null
        if (!validSign(metric, number)) return null
        return HealthDashboardValue(metric, labels.first, labels.second, number,
            point.evidence.normalizedUnit ?: return null, point.start, point.revision, sourceLabel, point.path, sourceKey,
            point.key, point.end, revisionInfo, personalDecision,
            if(personalDecision==HealthPointDecision.INCLUDED)null else HealthCorrection.pointId(point))
    }
    /** Small immutable identity: no RawHealthRecord/source arrays retained by day witnesses. */
    data class PointSource(val revision:String,val key:RecordKey,val info:HealthRevisionInfo?,val label:String,val identity:String)
    /** Resolve the alias and validate once; callers reuse the accepted identity.
     * This is the same summary/known-metric/sign gate as the evidence API. */
    fun acceptedMetric(point:HealthEpisodes.QuantifiedPoint):String? {
        if(point.isSummary)return null
        val metric=metricName(point.metric)
        return metric.takeIf {details(it)!=null && validSign(it,point.value)}
    }
    fun acceptsPoint(point:HealthEpisodes.QuantifiedPoint)=acceptedMetric(point)!=null
    fun value(point:HealthEpisodes.QuantifiedPoint,source:PointSource):HealthDashboardValue? {
        val metric=acceptedMetric(point) ?: return null
        val labels=details(metric) ?: return null
        return HealthDashboardValue(metric,labels.first,labels.second,point.value,point.unit,point.start,
            source.revision,source.label,point.path,source.identity,source.key,point.end,source.info)
    }
    fun statistics(values: List<HealthDashboardValue>, zone: ZoneId): HealthMetricStatistics? {
        if (values.isEmpty()) return null
        require(values.map { Triple(it.metric, it.unit, it.sourceKey) }.distinct().size == 1) { "HEALTH_INCOMPARABLE_SERIES" }
        val unique = values.distinctBy { it.id }
        val sorted = unique.map { it.value }.sorted()
        fun quantile(p: BigDecimal): BigDecimal {
            val rank = p.multiply(BigDecimal(sorted.lastIndex))
            val low = rank.toInt(); val part = rank.subtract(BigDecimal(low))
            return sorted[low].add((sorted.getOrNull(low + 1) ?: sorted[low]).subtract(sorted[low]).multiply(part))
        }
        return HealthMetricStatistics(unique.size, unique.map { it.at.atZone(zone).toLocalDate() }.distinct().size,
            unique.minBy { it.value }, unique.maxBy { it.value },
            sorted.reduce(BigDecimal::add).divide(BigDecimal(sorted.size), 6, RoundingMode.HALF_UP),
            quantile(BigDecimal("0.5")), quantile(BigDecimal("0.25")).takeIf { sorted.size >= 8 },
            quantile(BigDecimal("0.75")).takeIf { sorted.size >= 8 })
    }
    /** Temporal co-occurrence is exposed as such. An unmatched heart rate never means resting. */
    fun associated(value: HealthDashboardValue, episodes: List<HealthEpisode>): List<HealthEpisode> = episodes.filter {
        value.at >= it.start && value.at < it.end
    }
    fun contextIndex(values: List<HealthDashboardValue>, episodes: List<HealthEpisode>): Map<String, List<HealthEpisode>> {
        val sorted = episodes.sortedBy { it.start }
        val ends = ArrayList<Instant>(sorted.size)
        sorted.forEach { ends.add(maxOf(ends.lastOrNull() ?: it.end, it.end)) }
        var relations = 0
        return values.associate { value ->
            var low = 0; var high = sorted.size
            while (low < high) { val middle = (low + high) / 2; if (sorted[middle].start <= value.at) low = middle + 1 else high = middle }
            val matches = ArrayList<HealthEpisode>()
            var index = low - 1
            while (index >= 0 && ends[index] > value.at) {
                if (sorted[index].end > value.at) {
                    check(++relations <= 40_000) { "HEALTH_METRIC_CONTEXT_LIMIT" }
                    matches.add(sorted[index])
                }
                index--
            }
            value.id to matches
        }
    }
}

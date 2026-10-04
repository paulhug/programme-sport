package com.programmesport.healtharchive

import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.math.BigDecimal
import java.time.Instant
import kotlinx.serialization.json.*

/** A scalar observation is never a total across competing sources or a diagnostic score. */
data class HealthDashboardValue(val metric: String, val family: String, val label: String,
    val value: BigDecimal, val unit: String, val at: Instant, val revision: String,
    val source: String, val path: String, val sourceKey: String) {
    val id get() = "$revision:$path"
    override fun toString() = "HealthDashboardValue(REDACTED)"
}

object HealthDashboard {
    const val VERSION = "health-dashboard-source-scalars-1"
    private data class Field(val metric: String, val family: String, val label: String, val units: Set<String>)
    private fun field(type: String, name: String): Field? = when {
        type in setOf("SleepType", "SleepSessionRecord") && name in setOf("DURATION", "duration") ->
            Field("sleep_duration", "Sommeil", "Durée de sommeil fournie", setOf("s"))
        type == "SleepType" && name == "SLEEP_SCORE" ->
            Field("sleep_score", "Sommeil", "Score de sommeil Samsung", setOf("score Samsung", "score Samsung 0..100"))
        type in setOf("BodyCompositionType", "WeightRecord") && name in setOf("WEIGHT", "weight") ->
            Field("weight", "Corps", "Poids", setOf("kg"))
        type in setOf("BodyCompositionType", "BodyFatRecord") && name in setOf("BODY_FAT", "percentage") ->
            Field("body_fat", "Corps", "Masse grasse", setOf("%"))
        type == "BodyCompositionType" && name == "SKELETAL_MUSCLE_MASS" ->
            Field("muscle", "Corps", "Muscle squelettique", setOf("kg"))
        type == "RestingHeartRateRecord" && name == "beatsPerMinute" ->
            Field("resting_heart_rate", "Cardio", "Fréquence cardiaque au repos", setOf("bpm"))
        type == "HeartRateVariabilityRmssdRecord" && name == "heartRateVariabilityMillis" ->
            Field("hrv_rmssd", "Récupération", "Variabilité cardiaque RMSSD", setOf("ms"))
        type == "StepsRecord" && name == "count" ->
            Field("steps", "Activité", "Pas · intervalle source", setOf("step", "count"))
        type in setOf("WaterIntakeType", "HydrationRecord") && name in setOf("AMOUNT", "volume") ->
            Field("water", "Nutrition", "Eau enregistrée", setOf("L"))
        else -> null
    }

    fun values(record: VersionedHealthRecord, corrections: HealthCorrections = HealthCorrections()): List<HealthDashboardValue> {
        // An invalid compact projection must not be mistaken for a measured zero.
        if (record.navigationIssue != null || !HealthTimeAudit.inspect(record.raw).coherent) return emptyList()
        val raw = record.raw
        return raw.fields.mapNotNull { (name, encoded) ->
            val field = field(raw.key.type, name) ?: return@mapNotNull null
            val quantity = encoded as? JsonObject ?: return@mapNotNull null
            val path = "fields.$name"
            val evidence = TrustedHealthDisplay.quantity(raw, path, quantity) ?: return@mapNotNull null
            val value = evidence.normalizedValue ?: return@mapNotNull null
            val unit = evidence.normalizedUnit ?: return@mapNotNull null
            if (!evidence.interpreted || unit !in field.units || value.signum() < 0) return@mapNotNull null
            val point = EpisodeMetricPoint(record.revision, raw.key, path, field.metric, Instant.parse(raw.time.start),
                Instant.parse(raw.time.end ?: raw.time.start), evidence)
            if (corrections.markPoints(HealthEpisodes.stableId(raw.key), listOf(point)).single().excludedByUser) return@mapNotNull null
            HealthDashboardValue(field.metric, field.family, field.label, value, unit,
                Instant.parse(raw.time.start), record.revision,
                listOfNotNull(raw.provenance.application ?: raw.key.provider, raw.provenance.model).joinToString(" · "), path,
                JsonArray(listOf(raw.key.provider, raw.provenance.application, raw.provenance.deviceId,
                    raw.provenance.manufacturer, raw.provenance.model).map { it?.let(::JsonPrimitive) ?: JsonNull }).toString())
        }
    }

    /** Values are grouped by source and unit before comparison; no cross-provider average. */
    fun series(values: List<HealthDashboardValue>): List<List<HealthDashboardValue>> =
        values.distinctBy { it.id }.groupBy { Triple(it.metric, it.unit, it.sourceKey) }.values
            .map { it.sortedWith(compareBy<HealthDashboardValue> { v -> v.at }.thenBy { v -> v.id }) }
            .sortedWith(compareBy<List<HealthDashboardValue>> { it.first().family }.thenBy { it.first().label }.thenBy { it.first().source })
}

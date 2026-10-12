package com.programmesport.healtharchive

import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.math.BigDecimal
import java.time.Instant
import java.time.Duration
import kotlinx.serialization.json.*

/** A scalar observation is never a total across competing sources or a diagnostic score. */
data class HealthDashboardValue(val metric: String, val family: String, val label: String,
    val value: BigDecimal, val unit: String, val at: Instant, val revision: String,
    val source: String, val path: String, val sourceKey: String,
    val recordKey: RecordKey? = null, val until: Instant? = null, val revisionInfo: HealthRevisionInfo? = null,
    val personalDecision: HealthPointDecision = HealthPointDecision.INCLUDED, val observationKey: String? = null) {
    val id get() = "$revision:$path"
    override fun toString() = "HealthDashboardValue(REDACTED)"
}

object HealthDashboard {
    const val VERSION = "health-dashboard-source-observations-2"
    /** Search source dates, not import dates. Every meaningful word must match. */
    fun matches(query: String, text: String, at: Instant, zone: java.time.ZoneId): Boolean {
        fun words(value: String) = Regex("[a-z0-9]+").findAll(java.text.Normalizer.normalize(value.lowercase(java.util.Locale.FRENCH), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")).map { it.value }.toList()
        val date = at.atZone(zone)
        val haystack = words(text + " " + date.toLocalDate() + " " + date.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.FRENCH))).joinToString(" ")
        return words(query).filterNot { it in setOf("le", "la", "les", "de", "du", "des", "en", "mes", "mon", "ma", "au") }.all(haystack::contains)
    }
    private data class Field(val metric: String, val family: String, val label: String, val units: Set<String>,
        val allowNegative: Boolean = false, val maximum: BigDecimal? = null)
    private fun field(type: String, name: String): Field? = when {
        type in setOf("SleepType", "SleepSessionRecord") && name in setOf("DURATION", "duration") ->
            Field("sleep_duration", "Sommeil", "Durée de sommeil fournie", setOf("s"))
        type == "SleepType" && name == "SLEEP_SCORE" ->
            Field("sleep_score", "Sommeil", "Score de sommeil Samsung", setOf("score Samsung", "score Samsung 0..100"))
        type == "EnergyScoreType" && name == "ENERGY_SCORE" ->
            Field("energy_score", "Récupération", "Score d’énergie Samsung", setOf("score Samsung", "score Samsung 0..100"), maximum = BigDecimal("100"))
        type == "SkinTemperatureType" && name == "SKIN_TEMPERATURE" ->
            Field("skin_temperature", "Récupération", "Température cutanée", setOf("degC"), allowNegative = true)
        type == "SkinTemperatureType" && name == "MIN_SKIN_TEMPERATURE" ->
            Field("skin_temperature_min_source", "Récupération", "Température cutanée minimale · source", setOf("degC"), allowNegative = true)
        type == "SkinTemperatureType" && name == "MAX_SKIN_TEMPERATURE" ->
            Field("skin_temperature_max_source", "Récupération", "Température cutanée maximale · source", setOf("degC"), allowNegative = true)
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
        type == "HeartRateType" && name == "HEART_RATE" ->
            Field("heart_rate", "Cardio", "Fréquence cardiaque fournie", setOf("bpm"))
        type in setOf("BloodOxygenType","OxygenSaturationRecord") && name in setOf("OXYGEN_SATURATION","percentage") ->
            Field("oxygen", "Cardio", "Saturation en oxygène", setOf("%"))
        type in setOf("BloodPressureType","BloodPressureRecord") && name in setOf("SYSTOLIC","systolic") ->
            Field("systolic", "Cardio", "Pression systolique", setOf("mmHg"))
        type in setOf("BloodPressureType","BloodPressureRecord") && name in setOf("DIASTOLIC","diastolic") ->
            Field("diastolic", "Cardio", "Pression diastolique", setOf("mmHg"))
        type in setOf("BodyTemperatureType","BodyTemperatureRecord") && name in setOf("BODY_TEMPERATURE","temperature") ->
            Field("temperature", "Récupération", "Température corporelle", setOf("degC"))
        type == "RespiratoryRateRecord" && name == "rate" ->
            Field("respiration", "Récupération", "Fréquence respiratoire", setOf("breaths/min"))
        type == "LeanBodyMassRecord" && name == "mass" || type == "BodyCompositionType" && name == "FAT_FREE_MASS" ->
            Field("lean_mass", "Corps", "Masse maigre", setOf("kg"))
        type == "BodyWaterMassRecord" && name == "mass" ->
            Field("body_water_mass", "Corps", "Eau corporelle · masse", setOf("kg"))
        type == "BodyCompositionType" && name == "TOTAL_BODY_WATER" ->
            Field("body_water_volume", "Corps", "Eau corporelle · volume", setOf("L"))
        type in setOf("NutritionType","NutritionRecord") && name in setOf("CALORIES","energy") ->
            Field("food_energy", "Nutrition", "Énergie alimentaire enregistrée", setOf("kcal"))
        type == "ActiveCaloriesBurnedRecord" && name == "energy" ->
            Field("active_energy", "Activité", "Énergie active · intervalle source", setOf("kcal"))
        type == "TotalCaloriesBurnedRecord" && name == "energy" ->
            Field("total_energy", "Activité", "Énergie totale · intervalle source", setOf("kcal"))
        else -> null
    }

    fun values(record: VersionedHealthRecord, corrections: HealthCorrections = HealthCorrections(),
        includeExcluded: Boolean = false): List<HealthDashboardValue> {
        // An invalid compact projection must not be mistaken for a measured zero.
        if (record.navigationIssue != null || !HealthTimeAudit.inspect(record.raw).coherent) return emptyList()
        val raw = record.raw
        val anchor=if(corrections.history.isEmpty())null else HealthEpisodes.stableId(raw.key)
        val supplied = raw.fields.mapNotNull { (name, encoded) ->
            val field = field(raw.key.type, name) ?: return@mapNotNull null
            val quantity = encoded as? JsonObject ?: return@mapNotNull null
            val path = "fields.$name"
            val evidence = TrustedHealthDisplay.quantity(raw, path, quantity) ?: return@mapNotNull null
            val value = evidence.normalizedValue ?: return@mapNotNull null
            val unit = evidence.normalizedUnit ?: return@mapNotNull null
            if (!evidence.interpreted || unit !in field.units || value.signum() < 0 && !field.allowNegative ||
                field.maximum?.let { value > it } == true) return@mapNotNull null
            val correctionMetric = when (field.metric) {
                "oxygen" -> "spo2"; "temperature" -> "body_temperature"; "respiration" -> "respiratory_rate"
                else -> field.metric
            }
            val point = EpisodeMetricPoint(record.revision, raw.key, path, correctionMetric, Instant.parse(raw.time.start),
                Instant.parse(raw.time.end ?: raw.time.start), evidence)
            val decision = corrections.pointDecision(point,anchor)
            if (!includeExcluded && decision == HealthPointDecision.EXCLUDED) return@mapNotNull null
            HealthDashboardValue(field.metric, field.family, field.label, value, unit,
                point.start, record.revision,
                HealthMetricExplorer.sourceLabel(raw), path,
                JsonArray(listOf(raw.key.provider, raw.provenance.application, raw.provenance.deviceId,
                    raw.provenance.manufacturer, raw.provenance.model).map { it?.let(::JsonPrimitive) ?: JsonNull }).toString(),
                raw.key, point.end, record.revisionInfo, decision,
                if(decision==HealthPointDecision.INCLUDED)null else HealthCorrection.pointId(point,anchor ?: HealthEpisodes.stableId(raw.key)))
        }
        // Health Connect sends the declared session interval, not necessarily time asleep.
        // This separate calculated dimension includes awakenings and never fills sleep_duration.
        val window = if (raw.key.type == "SleepSessionRecord" && raw.time.end != null) {
            val duration = Duration.between(Instant.parse(raw.time.start), Instant.parse(raw.time.end))
            if (duration.isZero || duration.isNegative) null else HealthDashboardValue(
                "sleep_window", "Sommeil", "Fenêtre de sommeil · calcul",
                BigDecimal.valueOf(duration.seconds).add(BigDecimal.valueOf(duration.nano.toLong(), 9)),
                "s", Instant.parse(raw.time.start), record.revision, HealthMetricExplorer.sourceLabel(raw),
                "time.interval", HealthMetricExplorer.sourceKey(raw), raw.key, Instant.parse(raw.time.end), record.revisionInfo)
        } else null
        return supplied + listOfNotNull(window)
    }

    /** Values are grouped by source and unit before comparison; no cross-provider average. */
    fun series(values: List<HealthDashboardValue>): List<List<HealthDashboardValue>> =
        values.distinctBy { it.id }.groupBy { Triple(it.metric, it.unit, it.sourceKey) }.values
            .map { it.sortedWith(compareBy<HealthDashboardValue> { v -> v.at }.thenBy { v -> v.id }) }
            .sortedWith(compareBy<List<HealthDashboardValue>> { it.first().family }.thenBy { it.first().label }.thenBy { it.first().source })
}

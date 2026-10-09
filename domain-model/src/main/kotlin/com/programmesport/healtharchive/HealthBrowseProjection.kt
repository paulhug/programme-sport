package com.programmesport.healtharchive

import java.time.Instant
import kotlinx.serialization.json.*

/** Rebuildable navigation projection. Never a replacement for an archived source record. */
object HealthBrowseProjection {
    const val VERSION = "health-browse-7"
    val eventTypes = setOf("ExerciseType", "ExerciseSessionRecord", "SleepType", "SleepSessionRecord")
    val overviewTypes = eventTypes + setOf("DistanceRecord", "ActiveCaloriesBurnedRecord", "RestingHeartRateRecord")
    val dashboardTypes = eventTypes + setOf("BodyCompositionType", "WeightRecord", "BodyFatRecord",
        "RestingHeartRateRecord", "HeartRateVariabilityRmssdRecord", "StepsRecord", "WaterIntakeType", "HydrationRecord",
        "HeartRateType", "BloodOxygenType", "OxygenSaturationRecord", "BloodPressureType", "BloodPressureRecord",
        "BodyTemperatureType", "BodyTemperatureRecord", "RespiratoryRateRecord", "LeanBodyMassRecord",
        "BodyWaterMassRecord", "NutritionType", "NutritionRecord", "ActiveCaloriesBurnedRecord", "TotalCaloriesBurnedRecord",
        "EnergyScoreType", "SkinTemperatureType") + HealthMetricExplorer.fineTypes
    val summaryTypes = overviewTypes + dashboardTypes
    private fun scalar(value: JsonElement): Boolean = value is JsonPrimitive ||
        value is JsonObject && "unit" in value && value.values.all { it is JsonPrimitive }

    fun compact(raw: RawHealthRecord): RawHealthRecord {
        val fields = raw.fields.filterValues(::scalar).toMutableMap()
        val catalog = HealthMetricExplorer.catalog(raw)
        if (catalog.isNotEmpty()) fields[HealthMetricExplorer.CATALOG_FIELD] = catalog
        if(raw.key.type in setOf("SleepType", "SleepSessionRecord")) fields[HealthSleepSummaries.FIELD] = HealthSleepSummaries.encode(raw)
        // Keep scalar source summaries and session dates, never exercise logs, GPS or sleep stages.
        (raw.fields["SESSIONS"] as? JsonArray)?.let { sessions ->
            require(sessions.size <= 256) { "HEALTH_VIEW_SESSION_LIMIT" }
            fields["SESSIONS"] = JsonArray(sessions.map { session ->
                JsonObject((session as? JsonObject)?.filterValues(::scalar).orEmpty())
            })
        }
        val projected = raw.copy(fields = JsonObject(fields))
        require(projected.fields.toString().toByteArray().size <= 48 * 1024) { "HEALTH_VIEW_SUMMARY_LIMIT" }
        return projected
    }
}

data class HealthTimeEvidence(val sourceStart: String, val sourceEnd: String?,
    val importedAt: String, val modifiedAt: String?, val sessionIntervals: List<Pair<String, String>>,
    val issues: Set<String>) {
    val coherent get() = issues.isEmpty()
    override fun toString() = "HealthTimeEvidence(REDACTED)"
}

/** Dates are evidence, not guesses. Inconsistent sessions do not silently move the parent. */
object HealthTimeAudit {
    const val VERSION = "health-source-time-1"
    fun inspect(raw: RawHealthRecord): HealthTimeEvidence {
        val start = Instant.parse(raw.time.start)
        val end = Instant.parse(raw.time.end ?: raw.time.start)
        val issues = linkedSetOf<String>()
        val sessions=(raw.fields["SESSIONS"] as? JsonArray).orEmpty()
        if(sessions.size>256)issues += "SESSION_AUDIT_LIMIT"
        val intervals = sessions.take(256).mapNotNull { element ->
            val session = element as? JsonObject ?: run { issues += "SESSION_TIME_INVALID"; return@mapNotNull null }
            val a = (session["startTime"] as? JsonPrimitive)?.contentOrNull
            val b = (session["endTime"] as? JsonPrimitive)?.contentOrNull
            val x = a?.let { runCatching { Instant.parse(it) }.getOrNull() }
            val y = b?.let { runCatching { Instant.parse(it) }.getOrNull() }
            if (x == null || y == null || y <= x) {
                issues += "SESSION_TIME_INVALID"; return@mapNotNull null
            }
            if (x < start || y > end) issues += "SESSION_OUTSIDE_SOURCE_INTERVAL"
            a!! to b!!
        }
        if(sessions.size==1 && intervals.size==1 && (Instant.parse(intervals[0].first)!=start || Instant.parse(intervals[0].second)!=end))issues += "SINGLE_SESSION_ENVELOPE_MISMATCH"
        val sorted=intervals.sortedBy { it.first }
        if(sorted.zipWithNext().any { (a,b)->Instant.parse(a.second)>Instant.parse(b.first) })issues += "SESSION_INTERVAL_OVERLAP"
        if (raw.key.type in HealthBrowseProjection.eventTypes && end <= start) issues += "EVENT_INTERVAL_INVALID"
        return HealthTimeEvidence(raw.time.start, raw.time.end, raw.importedAt,
            raw.provenance.modifiedAt, intervals, issues)
    }
}

/** Ephemeral detail projection, preserving array indices used by source paths and corrections.
 * Out-of-window values become null slots; no timestamp is rewritten and archive bytes are intact. */
object HealthDetailProjection {
    fun slice(raw:RawHealthRecord,from:Instant,until:Instant):RawHealthRecord {
        require(from<until)
        var elements=0
        fun time(value:JsonObject,name:String)= (value[name] as? JsonPrimitive)?.contentOrNull?.let {
            runCatching { Instant.parse(it) }.getOrNull()
        }
        fun overlaps(value:JsonObject):Boolean {
            val at=time(value,"timestamp") ?: time(value,"time") ?: time(value,"startTime") ?: return true
            val end=time(value,"endTime") ?: at
            return at<until && if(end==at)at>=from else end>from
        }
        fun visit(value:JsonElement,field:String=""):JsonElement {
            check(++elements<=40_000) { "HEALTH_DETAIL_ELEMENT_LIMIT" }
            return when(value) {
                is JsonObject->JsonObject(value.mapValues { visit(it.value,it.key) })
                is JsonArray->{
                    check(value.size<=200_000) { "HEALTH_DETAIL_ELEMENT_LIMIT" }
                    JsonArray(value.map { if(field!="SESSIONS" && it is JsonObject && !overlaps(it))JsonNull else visit(it) })
                }
                else->value
            }
        }
        return raw.copy(fields=visit(raw.fields) as JsonObject)
    }
}

package com.programmesport.healtharchive.samsung

import com.samsung.android.sdk.health.data.data.entries.*
import java.time.*
import kotlinx.serialization.json.*

/** SDK values only. An unknown runtime type fails instead of becoming a lossy toString dump. */
object SamsungValues {
    fun encode(value: Any?, unit: String, includeRoute: Boolean = false): JsonElement = when (value) {
        null -> JsonNull
        is Number -> quantity(value, unit)
        is Boolean -> JsonPrimitive(value)
        is String -> JsonPrimitive(value)
        is Enum<*> -> JsonPrimitive(value.name)
        is Instant -> JsonPrimitive(value.toString())
        is LocalDate -> JsonPrimitive(value.toString())
        is LocalTime -> JsonPrimitive(value.toString())
        is Duration -> buildJsonObject { put("iso8601", value.toString()); put("unit", "duration") }
        is List<*> -> {
            require(value.size <= 100_000) { "SAMSUNG_SERIES_REQUIRES_CHUNKING" }
            JsonArray(value.map { encode(it, unit, includeRoute) })
        }
        is ExerciseSession -> exercise(value, includeRoute)
        is ExerciseLog -> buildJsonObject {
            put("timestamp", value.timestamp.toString())
            q("heartRate", value.heartRate, "bpm"); q("cadence", value.cadence, "movement/min")
            q("count", value.count, "SDK_LOG_COUNT"); q("power", value.power, "W"); q("speed", value.speed, "m/s")
        }
        is ExerciseLocation -> {
            check(includeRoute) { "SAMSUNG_ROUTE_NOT_AUTHORIZED" }
            buildJsonObject {
                put("timestamp", value.timestamp.toString())
                q("latitude", value.latitude, "deg WGS84"); q("longitude", value.longitude, "deg WGS84")
                q("altitude", value.altitude, "m"); q("accuracy", value.accuracy, "m")
            }
        }
        is HeartRate -> buildJsonObject {
            times(value.startTime, value.endTime); q("heartRate", value.heartRate, "bpm")
            q("min", value.min, "bpm"); q("max", value.max, "bpm")
        }
        is OxygenSaturation -> buildJsonObject {
            times(value.startTime, value.endTime); q("oxygenSaturation", value.oxygenSaturation, "%")
            q("min", value.min, "%"); q("max", value.max, "%")
        }
        is SkinTemperature -> buildJsonObject {
            times(value.startTime, value.endTime); q("skinTemperature", value.skinTemperature, "degC")
            q("min", value.min, "degC"); q("max", value.max, "degC")
        }
        is BloodGlucose -> buildJsonObject {
            put("timestamp", value.timestamp.toString()); q("glucose", value.glucose, "mmol/L")
        }
        is SleepSession -> buildJsonObject {
            times(value.startTime, value.endTime); put("duration", encode(value.duration,"duration"))
            put("stages", encode(value.stages,"stage"))
        }
        is SleepSession.SleepStage -> buildJsonObject {
            times(value.startTime, value.endTime); put("stage", value.stage.name)
        }
        is SwimmingLog -> buildJsonObject {
            q("poolLength", value.poolLength, value.poolLengthUnit)
            // Keep the provider's pool unit; do not assume all lengths are meters.
            put("poolLengthUnit", value.poolLengthUnit)
            q("totalDistance", value.totalDistance, "UNVERIFIED_SOURCE_UNIT")
            put("totalDuration", encode(value.totalDuration,"duration"))
            put("intervals", encode(value.swimmingIntervals,"interval"))
        }
        is SwimmingLog.SwimmingInterval -> buildJsonObject {
            put("duration", encode(value.duration,"duration")); put("interval", value.interval)
            put("strokeCount", value.strokeCount); put("strokeType", value.strokeType.name)
        }
        else -> error("UNSUPPORTED_SAMSUNG_FIELD_TYPE")
    }

    private fun quantity(n: Number, unit: String): JsonObject = buildJsonObject {
        put("unit", unit)
        if (n is Float && !n.isFinite() || n is Double && !n.isFinite()) {
            put("value", JsonNull); put("sourceNonFinite", n.toString()); put("quality", "INVALID_NUMERIC")
        } else put("value", JsonPrimitive(n))
    }
    private fun JsonObjectBuilder.q(name: String, value: Number?, unit: String) { put(name, encode(value,unit)) }
    private fun JsonObjectBuilder.times(start: Instant, end: Instant) {
        put("startTime", start.toString()); put("endTime", end.toString())
    }
    private fun exercise(s: ExerciseSession, includeRoute: Boolean): JsonObject = buildJsonObject {
        times(s.startTime,s.endTime); put("exerciseType",s.exerciseType.name)
        put("duration",encode(s.duration,"duration")); q("calories",s.calories,"kcal")
        q("distance",s.distance,"m"); q("count",s.count,"count"); put("countType",s.countType.name)
        put("customTitle",s.customTitle); put("comment",s.comment)
        q("altitudeGain",s.altitudeGain,"m"); q("altitudeLoss",s.altitudeLoss,"m")
        q("maxAltitude",s.maxAltitude,"m"); q("minAltitude",s.minAltitude,"m")
        q("inclineDistance",s.inclineDistance,"m"); q("declineDistance",s.declineDistance,"m")
        q("maxSpeed",s.maxSpeed,"m/s"); q("meanSpeed",s.meanSpeed,"m/s")
        q("maxPower",s.maxPower,"W"); q("meanPower",s.meanPower,"W")
        q("maxHeartRate",s.maxHeartRate,"bpm"); q("meanHeartRate",s.meanHeartRate,"bpm"); q("minHeartRate",s.minHeartRate,"bpm")
        q("maxCadence",s.maxCadence,"movement/min"); q("meanCadence",s.meanCadence,"movement/min")
        q("maxRpm",s.maxRpm,"rev/min"); q("meanRpm",s.meanRpm,"rev/min")
        q("maxCalorieBurnRate",s.maxCalorieBurnRate,"UNVERIFIED_SOURCE_UNIT")
        q("meanCalorieBurnRate",s.meanCalorieBurnRate,"UNVERIFIED_SOURCE_UNIT")
        q("vo2Max",s.vo2Max,"UNVERIFIED_SOURCE_UNIT")
        // Verified in the supplied AAR and the dedicated official auto-detected property reference.
        put("autoDetected",s.autoDetected)
        put("log",encode(s.log,"series")); put("swimmingLog",encode(s.swimmingLog,"swimming"))
        put("routeStatus", if (includeRoute) "AUTHORIZED_READ_NULL_MEANS_NOT_RETURNED" else "EXCLUDED_BY_POLICY")
        if (includeRoute) put("route",encode(s.route,"route",true))
    }
}

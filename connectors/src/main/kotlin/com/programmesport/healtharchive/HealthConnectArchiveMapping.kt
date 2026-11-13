@file:OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)

package com.programmesport.healtharchive

import androidx.health.connect.client.records.*
import java.time.Instant
import kotlin.reflect.KClass
import kotlinx.serialization.json.*

/** Explicit projection compiled against official Health Connect 1.1.0. No reflection or toString fallback. */
object HealthConnectArchiveMapping {
    val supported: Set<KClass<out Record>> = setOf(
        ActiveCaloriesBurnedRecord::class,
        BasalBodyTemperatureRecord::class,
        BasalMetabolicRateRecord::class,
        BloodGlucoseRecord::class,
        BloodPressureRecord::class,
        BodyFatRecord::class,
        BodyTemperatureRecord::class,
        BodyWaterMassRecord::class,
        BoneMassRecord::class,
        CervicalMucusRecord::class,
        CyclingPedalingCadenceRecord::class,
        DistanceRecord::class,
        ElevationGainedRecord::class,
        ExerciseSessionRecord::class,
        FloorsClimbedRecord::class,
        HeartRateRecord::class,
        HeartRateVariabilityRmssdRecord::class,
        HeightRecord::class,
        HydrationRecord::class,
        IntermenstrualBleedingRecord::class,
        LeanBodyMassRecord::class,
        MenstruationFlowRecord::class,
        MenstruationPeriodRecord::class,
        MindfulnessSessionRecord::class,
        NutritionRecord::class,
        OvulationTestRecord::class,
        OxygenSaturationRecord::class,
        PowerRecord::class,
        RespiratoryRateRecord::class,
        RestingHeartRateRecord::class,
        SexualActivityRecord::class,
        SkinTemperatureRecord::class,
        SleepSessionRecord::class,
        SpeedRecord::class,
        StepsCadenceRecord::class,
        StepsRecord::class,
        TotalCaloriesBurnedRecord::class,
        Vo2MaxRecord::class,
        WeightRecord::class,
        WheelchairPushesRecord::class,
    )

    /**
     * V1.1 lot 8 (décision du propriétaire, 12/11/2026) : seules les familles utiles au sport et au suivi de santé
     * sportif sont demandées. Les familles du cycle féminin, l'activité sexuelle, la glycémie et les fauteuils
     * roulants ne sont plus lues. Une archive ancienne qui en contient reste décodable ; rien n'est effacé.
     */
    val notRequested: Set<KClass<out Record>> = setOf(BasalBodyTemperatureRecord::class, CervicalMucusRecord::class,
        IntermenstrualBleedingRecord::class, MenstruationFlowRecord::class, MenstruationPeriodRecord::class,
        OvulationTestRecord::class, SexualActivityRecord::class, BloodGlucoseRecord::class, WheelchairPushesRecord::class)
    val requested: List<KClass<out Record>> get() = supported.filter { it !in notRequested }

    fun map(r: Record, importedAt: Instant, includeRoute: Boolean = false,checkActive:()->Unit={}): RawHealthRecord {
        checkActive()
        HealthConnectPageBudget.requireRecord(r)
        require(r::class in supported) { "UNSUPPORTED_HEALTH_RECORD" }
        require(r.metadata.id.isNotBlank()) { "HEALTH_RECORD_WITHOUT_PROVIDER_ID" }
        val time = when (r) {
            is ActiveCaloriesBurnedRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is BasalBodyTemperatureRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is BasalMetabolicRateRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is BloodGlucoseRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is BloodPressureRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is BodyFatRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is BodyTemperatureRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is BodyWaterMassRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is BoneMassRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is CervicalMucusRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is CyclingPedalingCadenceRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is DistanceRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is ElevationGainedRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is ExerciseSessionRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is FloorsClimbedRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is HeartRateRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is HeartRateVariabilityRmssdRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is HeightRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is HydrationRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is IntermenstrualBleedingRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is LeanBodyMassRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is MenstruationFlowRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is MenstruationPeriodRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is MindfulnessSessionRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is NutritionRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is OvulationTestRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is OxygenSaturationRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is PowerRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is RespiratoryRateRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is RestingHeartRateRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is SexualActivityRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is SkinTemperatureRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is SleepSessionRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is SpeedRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is StepsCadenceRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is StepsRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is TotalCaloriesBurnedRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            is Vo2MaxRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is WeightRecord -> MeasureTime(r.time.toString(), startOffsetSeconds = r.zoneOffset?.totalSeconds)
            is WheelchairPushesRecord -> MeasureTime(r.startTime.toString(), r.endTime.toString(), r.startZoneOffset?.totalSeconds, r.endZoneOffset?.totalSeconds)
            else -> error("UNSUPPORTED_HEALTH_RECORD")
        }
        val fields = buildJsonObject {
            when (r) {
                is ActiveCaloriesBurnedRecord -> {
                    quantity("energy", r.energy.inKilocalories, "kcal")
                }
                is BasalBodyTemperatureRecord -> {
                    quantity("temperature", r.temperature.inCelsius, "degC")
                    put("measurementLocation", r.measurementLocation)
                }
                is BasalMetabolicRateRecord -> {
                    quantity("basalMetabolicRate", r.basalMetabolicRate.inWatts, "W")
                }
                is BloodGlucoseRecord -> {
                    quantity("level", r.level.inMillimolesPerLiter, "mmol/L")
                    put("specimenSource", r.specimenSource)
                    put("mealType", r.mealType)
                    put("relationToMeal", r.relationToMeal)
                }
                is BloodPressureRecord -> {
                    quantity("systolic", r.systolic.inMillimetersOfMercury, "mmHg")
                    quantity("diastolic", r.diastolic.inMillimetersOfMercury, "mmHg")
                    put("bodyPosition", r.bodyPosition)
                    put("measurementLocation", r.measurementLocation)
                }
                is BodyFatRecord -> {
                    quantity("percentage", r.percentage.value, "%")
                }
                is BodyTemperatureRecord -> {
                    quantity("temperature", r.temperature.inCelsius, "degC")
                    put("measurementLocation", r.measurementLocation)
                }
                is BodyWaterMassRecord -> {
                    quantity("mass", r.mass.inKilograms, "kg")
                }
                is BoneMassRecord -> {
                    quantity("mass", r.mass.inKilograms, "kg")
                }
                is CervicalMucusRecord -> {
                    put("appearance", r.appearance)
                    put("sensation", r.sensation)
                }
                is CyclingPedalingCadenceRecord -> {
                    putJsonArray("samples") { r.samples.forEach { s -> checkActive();add(buildJsonObject {
                        put("time", s.time.toString()); quantity("revolutionsPerMinute", s.revolutionsPerMinute, "rev/min")
                    }) } }
                }
                is DistanceRecord -> {
                    quantity("distance", r.distance.inMeters, "m")
                }
                is ElevationGainedRecord -> {
                    quantity("elevation", r.elevation.inMeters, "m")
                }
                is ExerciseSessionRecord -> {
                    put("exerciseType", r.exerciseType)
                    put("title", r.title)
                    put("notes", r.notes)
                    putJsonArray("segments") { r.segments.forEach { s -> checkActive();add(buildJsonObject {
                        put("startTime", s.startTime.toString()); put("endTime", s.endTime.toString())
                        put("segmentType", s.segmentType); put("repetitions", s.repetitions)
                    }) } }
                    putJsonArray("laps") { r.laps.forEach { s -> checkActive();add(buildJsonObject {
                        put("startTime", s.startTime.toString()); put("endTime", s.endTime.toString()); quantity("length", s.length?.inMeters, "m")
                    }) } }
                    put("route", route(r.exerciseRouteResult, includeRoute))
                    put("plannedExerciseSessionId", r.plannedExerciseSessionId)
                }
                is FloorsClimbedRecord -> {
                    quantity("floors", r.floors, "floor")
                }
                is HeartRateRecord -> {
                    putJsonArray("samples") { r.samples.forEach { s -> checkActive();add(buildJsonObject {
                        put("time", s.time.toString()); quantity("beatsPerMinute", s.beatsPerMinute, "bpm")
                    }) } }
                }
                is HeartRateVariabilityRmssdRecord -> {
                    quantity("heartRateVariabilityMillis", r.heartRateVariabilityMillis, "ms")
                }
                is HeightRecord -> {
                    quantity("height", r.height.inMeters, "m")
                }
                is HydrationRecord -> {
                    quantity("volume", r.volume.inLiters, "L")
                }
                is IntermenstrualBleedingRecord -> {
                }
                is LeanBodyMassRecord -> {
                    quantity("mass", r.mass.inKilograms, "kg")
                }
                is MenstruationFlowRecord -> {
                    put("flow", r.flow)
                }
                is MenstruationPeriodRecord -> {
                }
                is MindfulnessSessionRecord -> {
                    put("mindfulnessSessionType", r.mindfulnessSessionType)
                    put("title", r.title)
                    put("notes", r.notes)
                }
                is NutritionRecord -> {
                    quantity("biotin", r.biotin?.inKilograms, "kg")
                    quantity("caffeine", r.caffeine?.inKilograms, "kg")
                    quantity("calcium", r.calcium?.inKilograms, "kg")
                    quantity("energy", r.energy?.inKilocalories, "kcal")
                    quantity("energyFromFat", r.energyFromFat?.inKilocalories, "kcal")
                    quantity("chloride", r.chloride?.inKilograms, "kg")
                    quantity("cholesterol", r.cholesterol?.inKilograms, "kg")
                    quantity("chromium", r.chromium?.inKilograms, "kg")
                    quantity("copper", r.copper?.inKilograms, "kg")
                    quantity("dietaryFiber", r.dietaryFiber?.inKilograms, "kg")
                    quantity("folate", r.folate?.inKilograms, "kg")
                    quantity("folicAcid", r.folicAcid?.inKilograms, "kg")
                    quantity("iodine", r.iodine?.inKilograms, "kg")
                    quantity("iron", r.iron?.inKilograms, "kg")
                    quantity("magnesium", r.magnesium?.inKilograms, "kg")
                    quantity("manganese", r.manganese?.inKilograms, "kg")
                    quantity("molybdenum", r.molybdenum?.inKilograms, "kg")
                    quantity("monounsaturatedFat", r.monounsaturatedFat?.inKilograms, "kg")
                    quantity("niacin", r.niacin?.inKilograms, "kg")
                    quantity("pantothenicAcid", r.pantothenicAcid?.inKilograms, "kg")
                    quantity("phosphorus", r.phosphorus?.inKilograms, "kg")
                    quantity("polyunsaturatedFat", r.polyunsaturatedFat?.inKilograms, "kg")
                    quantity("potassium", r.potassium?.inKilograms, "kg")
                    quantity("protein", r.protein?.inKilograms, "kg")
                    quantity("riboflavin", r.riboflavin?.inKilograms, "kg")
                    quantity("saturatedFat", r.saturatedFat?.inKilograms, "kg")
                    quantity("selenium", r.selenium?.inKilograms, "kg")
                    quantity("sodium", r.sodium?.inKilograms, "kg")
                    quantity("sugar", r.sugar?.inKilograms, "kg")
                    quantity("thiamin", r.thiamin?.inKilograms, "kg")
                    quantity("totalCarbohydrate", r.totalCarbohydrate?.inKilograms, "kg")
                    quantity("totalFat", r.totalFat?.inKilograms, "kg")
                    quantity("transFat", r.transFat?.inKilograms, "kg")
                    quantity("unsaturatedFat", r.unsaturatedFat?.inKilograms, "kg")
                    quantity("vitaminA", r.vitaminA?.inKilograms, "kg")
                    quantity("vitaminB12", r.vitaminB12?.inKilograms, "kg")
                    quantity("vitaminB6", r.vitaminB6?.inKilograms, "kg")
                    quantity("vitaminC", r.vitaminC?.inKilograms, "kg")
                    quantity("vitaminD", r.vitaminD?.inKilograms, "kg")
                    quantity("vitaminE", r.vitaminE?.inKilograms, "kg")
                    quantity("vitaminK", r.vitaminK?.inKilograms, "kg")
                    quantity("zinc", r.zinc?.inKilograms, "kg")
                    put("name", r.name)
                    put("mealType", r.mealType)
                }
                is OvulationTestRecord -> {
                    put("result", r.result)
                }
                is OxygenSaturationRecord -> {
                    quantity("percentage", r.percentage.value, "%")
                }
                is PowerRecord -> {
                    putJsonArray("samples") { r.samples.forEach { s -> checkActive();add(buildJsonObject {
                        put("time", s.time.toString()); quantity("power", s.power.inWatts, "W")
                    }) } }
                }
                is RespiratoryRateRecord -> {
                    quantity("rate", r.rate, "breaths/min")
                }
                is RestingHeartRateRecord -> {
                    quantity("beatsPerMinute", r.beatsPerMinute, "bpm")
                }
                is SexualActivityRecord -> {
                    put("protectionUsed", r.protectionUsed)
                }
                is SkinTemperatureRecord -> {
                    putJsonArray("deltas") { r.deltas.forEach { s -> checkActive();add(buildJsonObject {
                        put("time", s.time.toString()); quantity("delta", s.delta.inCelsius, "degC_delta")
                    }) } }
                    quantity("baseline", r.baseline?.inCelsius, "degC")
                    put("measurementLocation", r.measurementLocation)
                }
                is SleepSessionRecord -> {
                    put("title", r.title)
                    put("notes", r.notes)
                    putJsonArray("stages") { r.stages.forEach { s -> checkActive();add(buildJsonObject {
                        put("startTime", s.startTime.toString()); put("endTime", s.endTime.toString()); put("stage", s.stage)
                    }) } }
                }
                is SpeedRecord -> {
                    putJsonArray("samples") { r.samples.forEach { s -> checkActive();add(buildJsonObject {
                        put("time", s.time.toString()); quantity("speed", s.speed.inMetersPerSecond, "m/s")
                    }) } }
                }
                is StepsCadenceRecord -> {
                    putJsonArray("samples") { r.samples.forEach { s -> checkActive();add(buildJsonObject {
                        put("time", s.time.toString()); quantity("rate", s.rate, "steps/min")
                    }) } }
                }
                is StepsRecord -> {
                    quantity("count", r.count, "count")
                }
                is TotalCaloriesBurnedRecord -> {
                    quantity("energy", r.energy.inKilocalories, "kcal")
                }
                is Vo2MaxRecord -> {
                    quantity("vo2MillilitersPerMinuteKilogram", r.vo2MillilitersPerMinuteKilogram, "mL/kg/min")
                    put("measurementMethod", r.measurementMethod)
                }
                is WeightRecord -> {
                    quantity("weight", r.weight.inKilograms, "kg")
                }
                is WheelchairPushesRecord -> {
                    quantity("count", r.count, "count")
                }
                else -> error("UNSUPPORTED_HEALTH_RECORD")
            }
        }
        val m = r.metadata
        return RawHealthRecord(
            RecordKey("health_connect", r::class.simpleName!!, m.id), time,
            Provenance(m.dataOrigin.packageName.takeIf { it.isNotBlank() },
                manufacturer = m.device?.manufacturer, model = m.device?.model,
                deviceType = m.device?.type, recordingMethod = m.recordingMethod,
                clientRecordId = m.clientRecordId, clientRecordVersion = m.clientRecordVersion,
                modifiedAt = m.lastModifiedTime.toString(), sdkVersion = "connect-client:1.1.0"),
            importedAt.toString(), fields,
        ).also(ArchiveLimits::record)
    }

    private fun JsonObjectBuilder.quantity(name: String, value: Number?, unit: String) {
        put(name, if (value == null) JsonNull else buildJsonObject {
            require(value.toDouble().isFinite()) { "NON_FINITE_HEALTH_VALUE" }
            put("value", value); put("unit", unit)
        })
    }

    private fun route(route: ExerciseRouteResult, allowed: Boolean): JsonObject = buildJsonObject {
        when {
            !allowed -> put("status", "NOT_REQUESTED_BY_APP")
            route is ExerciseRouteResult.ConsentRequired -> put("status", "CONSENT_REQUIRED")
            route is ExerciseRouteResult.NoData -> put("status", "NO_DATA")
            route is ExerciseRouteResult.Data -> {
                put("status", "PRESENT")
                putJsonArray("points") { route.exerciseRoute.route.forEach { p -> add(buildJsonObject {
                    put("time", p.time.toString()); quantity("latitude", p.latitude, "degree")
                    quantity("longitude", p.longitude, "degree"); quantity("altitude", p.altitude?.inMeters, "m")
                    quantity("horizontalAccuracy", p.horizontalAccuracy?.inMeters, "m")
                    quantity("verticalAccuracy", p.verticalAccuracy?.inMeters, "m")
                }) } }
            }
            else -> error("UNSUPPORTED_ROUTE_STATE")
        }
    }
}

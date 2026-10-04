package com.programmesport.healtharchive.samsung

import com.programmesport.healtharchive.*
import com.samsung.android.sdk.health.data.data.*
import com.samsung.android.sdk.health.data.request.DataType
import java.time.Instant
import kotlinx.serialization.json.*

/** Explicit public SDK fields, compiled against the supplied 1.1.0 AAR. No reflection fallback. */
object SamsungRecordMapping {
    fun map(type: SamsungRecordType, point: HealthDataPoint, importedAt: Instant, includeRoute: Boolean = false, validate: Boolean = true): RawHealthRecord {
        require(point.uid.isNotBlank()) { "SAMSUNG_RECORD_WITHOUT_UID" }
        val fields = buildJsonObject {
            put("routePolicy", if (includeRoute) "EXPLICITLY_AUTHORIZED" else "EXCLUDED")
            when (type) {
                SamsungRecordType.BLOOD_GLUCOSE -> {
                    put("GLUCOSE_LEVEL", SamsungValues.encode(point.getValue(DataType.BloodGlucoseType.GLUCOSE_LEVEL), "mmol/L", includeRoute))
                    put("SERIES_DATA", SamsungValues.encode(point.getValue(DataType.BloodGlucoseType.SERIES_DATA), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("MEASUREMENT_TYPE", SamsungValues.encode(point.getValue(DataType.BloodGlucoseType.MEASUREMENT_TYPE), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("SAMPLE_SOURCE_TYPE", SamsungValues.encode(point.getValue(DataType.BloodGlucoseType.SAMPLE_SOURCE_TYPE), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("MEAL_TIME", SamsungValues.encode(point.getValue(DataType.BloodGlucoseType.MEAL_TIME), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("MEAL_STATUS", SamsungValues.encode(point.getValue(DataType.BloodGlucoseType.MEAL_STATUS), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("INSULIN_INJECTED", SamsungValues.encode(point.getValue(DataType.BloodGlucoseType.INSULIN_INJECTED), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("MEDICATION_TAKEN", SamsungValues.encode(point.getValue(DataType.BloodGlucoseType.MEDICATION_TAKEN), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                }
                SamsungRecordType.BLOOD_OXYGEN -> {
                    put("OXYGEN_SATURATION", SamsungValues.encode(point.getValue(DataType.BloodOxygenType.OXYGEN_SATURATION), "%", includeRoute))
                    put("MIN_OXYGEN_SATURATION", SamsungValues.encode(point.getValue(DataType.BloodOxygenType.MIN_OXYGEN_SATURATION), "%", includeRoute))
                    put("MAX_OXYGEN_SATURATION", SamsungValues.encode(point.getValue(DataType.BloodOxygenType.MAX_OXYGEN_SATURATION), "%", includeRoute))
                    put("SERIES_DATA", SamsungValues.encode(point.getValue(DataType.BloodOxygenType.SERIES_DATA), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                }
                SamsungRecordType.BLOOD_PRESSURE -> {
                    put("SYSTOLIC", SamsungValues.encode(point.getValue(DataType.BloodPressureType.SYSTOLIC), "mmHg", includeRoute))
                    put("DIASTOLIC", SamsungValues.encode(point.getValue(DataType.BloodPressureType.DIASTOLIC), "mmHg", includeRoute))
                    put("MEAN", SamsungValues.encode(point.getValue(DataType.BloodPressureType.MEAN), "mmHg", includeRoute))
                    put("PULSE_RATE", SamsungValues.encode(point.getValue(DataType.BloodPressureType.PULSE_RATE), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("MEDICATION_TAKEN", SamsungValues.encode(point.getValue(DataType.BloodPressureType.MEDICATION_TAKEN), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                }
                SamsungRecordType.BODY_COMPOSITION -> {
                    put("WEIGHT", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.WEIGHT), "kg", includeRoute))
                    put("HEIGHT", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.HEIGHT), "cm", includeRoute))
                    put("BODY_FAT", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.BODY_FAT), "%", includeRoute))
                    put("SKELETAL_MUSCLE", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.SKELETAL_MUSCLE), "%", includeRoute))
                    put("MUSCLE_MASS", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.MUSCLE_MASS), "%", includeRoute))
                    put("BASAL_METABOLIC_RATE", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.BASAL_METABOLIC_RATE), "kcal/day", includeRoute))
                    put("BODY_FAT_MASS", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.BODY_FAT_MASS), "kg", includeRoute))
                    put("FAT_FREE_MASS", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.FAT_FREE_MASS), "kg", includeRoute))
                    put("FAT_FREE", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.FAT_FREE), "%", includeRoute))
                    put("SKELETAL_MUSCLE_MASS", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.SKELETAL_MUSCLE_MASS), "kg", includeRoute))
                    put("TOTAL_BODY_WATER", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.TOTAL_BODY_WATER), "L", includeRoute))
                    put("BODY_MASS_INDEX", SamsungValues.encode(point.getValue(DataType.BodyCompositionType.BODY_MASS_INDEX), "kg/m2 (derive Samsung)", includeRoute))
                }
                SamsungRecordType.BODY_TEMPERATURE -> {
                    put("BODY_TEMPERATURE", SamsungValues.encode(point.getValue(DataType.BodyTemperatureType.BODY_TEMPERATURE), "degC", includeRoute))
                }
                SamsungRecordType.ENERGY_SCORE -> {
                    put("ENERGY_SCORE", SamsungValues.encode(point.getValue(DataType.EnergyScoreType.ENERGY_SCORE), "score Samsung 0..100", includeRoute))
                }
                SamsungRecordType.EXERCISE -> {
                    put("EXERCISE_TYPE", SamsungValues.encode(point.getValue(DataType.ExerciseType.EXERCISE_TYPE), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("CUSTOM_TITLE", SamsungValues.encode(point.getValue(DataType.ExerciseType.CUSTOM_TITLE), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("SESSIONS", SamsungValues.encode(point.getValue(DataType.ExerciseType.SESSIONS), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                }
                SamsungRecordType.FLOORS_CLIMBED -> {
                    put("FLOOR", SamsungValues.encode(point.getValue(DataType.FloorsClimbedType.FLOOR), "floor", includeRoute))
                }
                SamsungRecordType.HEART_RATE -> {
                    put("HEART_RATE", SamsungValues.encode(point.getValue(DataType.HeartRateType.HEART_RATE), "bpm", includeRoute))
                    put("MIN_HEART_RATE", SamsungValues.encode(point.getValue(DataType.HeartRateType.MIN_HEART_RATE), "bpm", includeRoute))
                    put("MAX_HEART_RATE", SamsungValues.encode(point.getValue(DataType.HeartRateType.MAX_HEART_RATE), "bpm", includeRoute))
                    put("SERIES_DATA", SamsungValues.encode(point.getValue(DataType.HeartRateType.SERIES_DATA), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                }
                SamsungRecordType.IRREGULAR_HEART_RHYTHM_NOTIFICATION -> {
                    put("STATUS", SamsungValues.encode(point.getValue(DataType.IrregularHeartRhythmNotificationType.STATUS), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                }
                SamsungRecordType.NUTRITION -> {
                    put("MEAL_TYPE", SamsungValues.encode(point.getValue(DataType.NutritionType.MEAL_TYPE), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("CALORIES", SamsungValues.encode(point.getValue(DataType.NutritionType.CALORIES), "kcal", includeRoute))
                    put("TITLE", SamsungValues.encode(point.getValue(DataType.NutritionType.TITLE), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("TOTAL_FAT", SamsungValues.encode(point.getValue(DataType.NutritionType.TOTAL_FAT), "g", includeRoute))
                    put("SATURATED_FAT", SamsungValues.encode(point.getValue(DataType.NutritionType.SATURATED_FAT), "g", includeRoute))
                    put("POLYSATURATED_FAT", SamsungValues.encode(point.getValue(DataType.NutritionType.POLYSATURATED_FAT), "g", includeRoute))
                    put("MONOSATURATED_FAT", SamsungValues.encode(point.getValue(DataType.NutritionType.MONOSATURATED_FAT), "g", includeRoute))
                    put("TRANS_FAT", SamsungValues.encode(point.getValue(DataType.NutritionType.TRANS_FAT), "g", includeRoute))
                    put("CARBOHYDRATE", SamsungValues.encode(point.getValue(DataType.NutritionType.CARBOHYDRATE), "g", includeRoute))
                    put("DIETARY_FIBER", SamsungValues.encode(point.getValue(DataType.NutritionType.DIETARY_FIBER), "g", includeRoute))
                    put("SUGAR", SamsungValues.encode(point.getValue(DataType.NutritionType.SUGAR), "g", includeRoute))
                    put("PROTEIN", SamsungValues.encode(point.getValue(DataType.NutritionType.PROTEIN), "g", includeRoute))
                    put("CHOLESTEROL", SamsungValues.encode(point.getValue(DataType.NutritionType.CHOLESTEROL), "mg", includeRoute))
                    put("SODIUM", SamsungValues.encode(point.getValue(DataType.NutritionType.SODIUM), "mg", includeRoute))
                    put("POTASSIUM", SamsungValues.encode(point.getValue(DataType.NutritionType.POTASSIUM), "mg", includeRoute))
                    put("VITAMIN_A", SamsungValues.encode(point.getValue(DataType.NutritionType.VITAMIN_A), "ug", includeRoute))
                    put("VITAMIN_C", SamsungValues.encode(point.getValue(DataType.NutritionType.VITAMIN_C), "mg", includeRoute))
                    put("CALCIUM", SamsungValues.encode(point.getValue(DataType.NutritionType.CALCIUM), "mg", includeRoute))
                    put("IRON", SamsungValues.encode(point.getValue(DataType.NutritionType.IRON), "mg", includeRoute))
                }
                SamsungRecordType.SKIN_TEMPERATURE -> {
                    put("SKIN_TEMPERATURE", SamsungValues.encode(point.getValue(DataType.SkinTemperatureType.SKIN_TEMPERATURE), "degC", includeRoute))
                    put("MIN_SKIN_TEMPERATURE", SamsungValues.encode(point.getValue(DataType.SkinTemperatureType.MIN_SKIN_TEMPERATURE), "degC", includeRoute))
                    put("MAX_SKIN_TEMPERATURE", SamsungValues.encode(point.getValue(DataType.SkinTemperatureType.MAX_SKIN_TEMPERATURE), "degC", includeRoute))
                    put("SERIES_DATA", SamsungValues.encode(point.getValue(DataType.SkinTemperatureType.SERIES_DATA), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                }
                SamsungRecordType.SLEEP_APNEA -> {
                    put("DETECTED_SIGN", SamsungValues.encode(point.getValue(DataType.SleepApneaType.DETECTED_SIGN), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                }
                SamsungRecordType.SLEEP -> {
                    put("DURATION", SamsungValues.encode(point.getValue(DataType.SleepType.DURATION), "min", includeRoute))
                    put("SESSIONS", SamsungValues.encode(point.getValue(DataType.SleepType.SESSIONS), "UNVERIFIED_SOURCE_UNIT", includeRoute))
                    put("SLEEP_SCORE", SamsungValues.encode(point.getValue(DataType.SleepType.SLEEP_SCORE), "score Samsung", includeRoute))
                }
                SamsungRecordType.WATER_INTAKE -> {
                    put("AMOUNT", SamsungValues.encode(point.getValue(DataType.WaterIntakeType.AMOUNT), "mL", includeRoute))
                }
            }
        }
        return RawHealthRecord(
            RecordKey("samsung_direct", type.externalType, point.uid),
            // Samsung documents one offset for both endpoints; no independent ending offset is exposed.
            MeasureTime(point.startTime.toString(), point.endTime?.toString(),
                point.zoneOffset?.totalSeconds, point.zoneOffset?.totalSeconds),
            Provenance(point.dataSource?.appId, deviceId = point.dataSource?.deviceId,
                clientRecordId = point.clientDataId, clientRecordVersion = point.clientVersion?.toLong(),
                modifiedAt = point.updateTime?.toString(), sdkVersion = "samsung-health-data-sdk-1.1.0"),
            importedAt.toString(), fields, mapperVersion = "samsung-archive-1"
        ).also { if(validate)ArchiveLimits.record(it) }
    }
}

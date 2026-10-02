package com.programmesport.healtharchive.samsung

import com.samsung.android.sdk.health.data.data.HealthDataPoint
import com.samsung.android.sdk.health.data.request.*

/** Only SDK record families; profile, aggregates and route permission have separate contracts. */
enum class SamsungRecordType(val sdkType: DataType, val externalType: String) {
    BLOOD_GLUCOSE(DataTypes.BLOOD_GLUCOSE, "BloodGlucoseType"),
    BLOOD_OXYGEN(DataTypes.BLOOD_OXYGEN, "BloodOxygenType"),
    BLOOD_PRESSURE(DataTypes.BLOOD_PRESSURE, "BloodPressureType"),
    BODY_COMPOSITION(DataTypes.BODY_COMPOSITION, "BodyCompositionType"),
    BODY_TEMPERATURE(DataTypes.BODY_TEMPERATURE, "BodyTemperatureType"),
    ENERGY_SCORE(DataTypes.ENERGY_SCORE, "EnergyScoreType"),
    EXERCISE(DataTypes.EXERCISE, "ExerciseType"),
    FLOORS_CLIMBED(DataTypes.FLOORS_CLIMBED, "FloorsClimbedType"),
    HEART_RATE(DataTypes.HEART_RATE, "HeartRateType"),
    IRREGULAR_HEART_RHYTHM_NOTIFICATION(DataTypes.IRREGULAR_HEART_RHYTHM_NOTIFICATION, "IrregularHeartRhythmNotificationType"),
    NUTRITION(DataTypes.NUTRITION, "NutritionType"),
    SKIN_TEMPERATURE(DataTypes.SKIN_TEMPERATURE, "SkinTemperatureType"),
    SLEEP_APNEA(DataTypes.SLEEP_APNEA, "SleepApneaType"),
    SLEEP(DataTypes.SLEEP, "SleepType"),
    WATER_INTAKE(DataTypes.WATER_INTAKE, "WaterIntakeType"),
    ;

    fun changesBuilder(): ChangedDataRequest.BasicBuilder<HealthDataPoint> = when (this) {
        BLOOD_GLUCOSE -> DataTypes.BLOOD_GLUCOSE.changedDataRequestBuilder
        BLOOD_OXYGEN -> DataTypes.BLOOD_OXYGEN.changedDataRequestBuilder
        BLOOD_PRESSURE -> DataTypes.BLOOD_PRESSURE.changedDataRequestBuilder
        BODY_COMPOSITION -> DataTypes.BODY_COMPOSITION.changedDataRequestBuilder
        BODY_TEMPERATURE -> DataTypes.BODY_TEMPERATURE.changedDataRequestBuilder
        ENERGY_SCORE -> DataTypes.ENERGY_SCORE.changedDataRequestBuilder
        EXERCISE -> DataTypes.EXERCISE.changedDataRequestBuilder
        FLOORS_CLIMBED -> DataTypes.FLOORS_CLIMBED.changedDataRequestBuilder
        HEART_RATE -> DataTypes.HEART_RATE.changedDataRequestBuilder
        IRREGULAR_HEART_RHYTHM_NOTIFICATION -> DataTypes.IRREGULAR_HEART_RHYTHM_NOTIFICATION.changedDataRequestBuilder
        NUTRITION -> DataTypes.NUTRITION.changedDataRequestBuilder
        SKIN_TEMPERATURE -> DataTypes.SKIN_TEMPERATURE.changedDataRequestBuilder
        SLEEP_APNEA -> DataTypes.SLEEP_APNEA.changedDataRequestBuilder
        SLEEP -> DataTypes.SLEEP.changedDataRequestBuilder
        WATER_INTAKE -> DataTypes.WATER_INTAKE.changedDataRequestBuilder
    }

    fun instantBuilder(): ReadDataRequest.DualTimeBuilder<HealthDataPoint> = when (this) {
        BLOOD_GLUCOSE -> DataTypes.BLOOD_GLUCOSE.readDataRequestBuilder
        BLOOD_OXYGEN -> DataTypes.BLOOD_OXYGEN.readDataRequestBuilder
        BLOOD_PRESSURE -> DataTypes.BLOOD_PRESSURE.readDataRequestBuilder
        BODY_COMPOSITION -> DataTypes.BODY_COMPOSITION.readDataRequestBuilder
        BODY_TEMPERATURE -> DataTypes.BODY_TEMPERATURE.readDataRequestBuilder
        EXERCISE -> DataTypes.EXERCISE.readDataRequestBuilder
        FLOORS_CLIMBED -> DataTypes.FLOORS_CLIMBED.readDataRequestBuilder
        HEART_RATE -> DataTypes.HEART_RATE.readDataRequestBuilder
        IRREGULAR_HEART_RHYTHM_NOTIFICATION -> DataTypes.IRREGULAR_HEART_RHYTHM_NOTIFICATION.readDataRequestBuilder
        NUTRITION -> DataTypes.NUTRITION.readDataRequestBuilder
        SKIN_TEMPERATURE -> DataTypes.SKIN_TEMPERATURE.readDataRequestBuilder
        SLEEP_APNEA -> DataTypes.SLEEP_APNEA.readDataRequestBuilder
        SLEEP -> DataTypes.SLEEP.readDataRequestBuilder
        WATER_INTAKE -> DataTypes.WATER_INTAKE.readDataRequestBuilder
        ENERGY_SCORE -> error("SAMSUNG_ENERGY_REQUIRES_LOCAL_DATES")
    }
}

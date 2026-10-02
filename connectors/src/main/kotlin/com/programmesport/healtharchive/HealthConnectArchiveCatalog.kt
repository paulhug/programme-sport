@file:OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)

package com.programmesport.healtharchive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import kotlin.reflect.KClass

enum class ArchivePermissionGroup {
    ACTIVITY,
    RECOVERY,
    BODY,
    VITALS,
    NUTRITION,
    WELLNESS,
    REPRODUCTIVE,
}

/**
 * Single registry for the Health Connect record types that the raw archive can preserve.
 *
 * "defaultEnabled" is a privacy default, not a statement about usefulness. Programme Sport can
 * support a type without requesting it automatically. Reproductive/sexual data stay explicit
 * opt-ins even though the mapper can preserve them.
 */
data class HealthConnectArchiveType(
    val id: String,
    val label: String,
    val recordType: KClass<out Record>,
    val group: ArchivePermissionGroup,
    val defaultEnabled: Boolean = true,
) {
    val permission: String
        get() = HealthPermission.getReadPermission(recordType)
}

object HealthConnectArchiveCatalog {
    val types: List<HealthConnectArchiveType> =
        listOf(
            HealthConnectArchiveType("active_calories", "Calories actives", ActiveCaloriesBurnedRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("basal_body_temperature", "Température basale", BasalBodyTemperatureRecord::class, ArchivePermissionGroup.REPRODUCTIVE, false),
            HealthConnectArchiveType("basal_metabolic_rate", "Métabolisme basal", BasalMetabolicRateRecord::class, ArchivePermissionGroup.BODY),
            HealthConnectArchiveType("blood_glucose", "Glycémie", BloodGlucoseRecord::class, ArchivePermissionGroup.VITALS),
            HealthConnectArchiveType("blood_pressure", "Tension artérielle", BloodPressureRecord::class, ArchivePermissionGroup.VITALS),
            HealthConnectArchiveType("body_fat", "Masse grasse", BodyFatRecord::class, ArchivePermissionGroup.BODY),
            HealthConnectArchiveType("body_temperature", "Température corporelle", BodyTemperatureRecord::class, ArchivePermissionGroup.VITALS),
            HealthConnectArchiveType("body_water", "Eau corporelle", BodyWaterMassRecord::class, ArchivePermissionGroup.BODY),
            HealthConnectArchiveType("bone_mass", "Masse osseuse", BoneMassRecord::class, ArchivePermissionGroup.BODY),
            HealthConnectArchiveType("cervical_mucus", "Glaire cervicale", CervicalMucusRecord::class, ArchivePermissionGroup.REPRODUCTIVE, false),
            HealthConnectArchiveType("cycling_cadence", "Cadence vélo", CyclingPedalingCadenceRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("distance", "Distance", DistanceRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("elevation", "Dénivelé positif", ElevationGainedRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("exercise", "Séances sportives", ExerciseSessionRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("floors", "Étages montés", FloorsClimbedRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("heart_rate", "Fréquence cardiaque", HeartRateRecord::class, ArchivePermissionGroup.RECOVERY),
            HealthConnectArchiveType("hrv", "VFC / HRV RMSSD", HeartRateVariabilityRmssdRecord::class, ArchivePermissionGroup.RECOVERY),
            HealthConnectArchiveType("height", "Taille", HeightRecord::class, ArchivePermissionGroup.BODY),
            HealthConnectArchiveType("hydration", "Hydratation", HydrationRecord::class, ArchivePermissionGroup.NUTRITION),
            HealthConnectArchiveType("intermenstrual_bleeding", "Saignements intermenstruels", IntermenstrualBleedingRecord::class, ArchivePermissionGroup.REPRODUCTIVE, false),
            HealthConnectArchiveType("lean_body_mass", "Masse maigre", LeanBodyMassRecord::class, ArchivePermissionGroup.BODY),
            HealthConnectArchiveType("menstruation_flow", "Flux menstruel", MenstruationFlowRecord::class, ArchivePermissionGroup.REPRODUCTIVE, false),
            HealthConnectArchiveType("menstruation_period", "Période menstruelle", MenstruationPeriodRecord::class, ArchivePermissionGroup.REPRODUCTIVE, false),
            HealthConnectArchiveType("mindfulness", "Pleine conscience", MindfulnessSessionRecord::class, ArchivePermissionGroup.WELLNESS),
            HealthConnectArchiveType("nutrition", "Nutrition", NutritionRecord::class, ArchivePermissionGroup.NUTRITION),
            HealthConnectArchiveType("ovulation", "Test d’ovulation", OvulationTestRecord::class, ArchivePermissionGroup.REPRODUCTIVE, false),
            HealthConnectArchiveType("oxygen_saturation", "Saturation en oxygène", OxygenSaturationRecord::class, ArchivePermissionGroup.VITALS),
            HealthConnectArchiveType("power", "Puissance", PowerRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("respiratory_rate", "Fréquence respiratoire", RespiratoryRateRecord::class, ArchivePermissionGroup.VITALS),
            HealthConnectArchiveType("resting_heart_rate", "Fréquence cardiaque au repos", RestingHeartRateRecord::class, ArchivePermissionGroup.RECOVERY),
            HealthConnectArchiveType("sexual_activity", "Activité sexuelle", SexualActivityRecord::class, ArchivePermissionGroup.REPRODUCTIVE, false),
            HealthConnectArchiveType("skin_temperature", "Température cutanée", SkinTemperatureRecord::class, ArchivePermissionGroup.VITALS),
            HealthConnectArchiveType("sleep", "Sommeil et stades", SleepSessionRecord::class, ArchivePermissionGroup.RECOVERY),
            HealthConnectArchiveType("speed", "Vitesse", SpeedRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("steps_cadence", "Cadence de pas", StepsCadenceRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("steps", "Pas", StepsRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("total_calories", "Calories totales", TotalCaloriesBurnedRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("vo2max", "VO₂ max", Vo2MaxRecord::class, ArchivePermissionGroup.ACTIVITY),
            HealthConnectArchiveType("weight", "Poids", WeightRecord::class, ArchivePermissionGroup.BODY),
            HealthConnectArchiveType("wheelchair_pushes", "Poussées fauteuil", WheelchairPushesRecord::class, ArchivePermissionGroup.ACTIVITY),
        )

    init {
        require(types.map { it.id }.distinct().size == types.size)
        require(types.map { it.recordType }.toSet() == HealthConnectArchiveMapping.supported)
    }

    val defaults: List<HealthConnectArchiveType>
        get() = types.filter { it.defaultEnabled }

    fun permissions(selected: Collection<HealthConnectArchiveType>): Set<String> =
        selected.map { it.permission }.toSet()

    fun byId(id: String): HealthConnectArchiveType? = types.firstOrNull { it.id == id }

    fun featureAvailable(client: HealthConnectClient, type: HealthConnectArchiveType): Boolean {
        val feature =
            when (type.recordType) {
                SkinTemperatureRecord::class -> HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE
                MindfulnessSessionRecord::class -> HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION
                else -> return true
            }
        return client.features.getFeatureStatus(feature) ==
            HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
    }
}

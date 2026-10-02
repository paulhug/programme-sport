package com.programmesport.healtharchive.samsung

import com.samsung.android.sdk.health.data.request.*

/** Public SDK aggregates. Values retain their provider semantics; no invented sensor UID. */
enum class SamsungAggregateKind(val sdkType: DataType, val operation: String, val unit: String, val sourceScope: String) {
    ACTIVE_CALORIES_BURNED_GOAL_LAST(DataTypes.ACTIVE_CALORIES_BURNED_GOAL, "DataType.ActiveCaloriesBurnedGoalType.LAST", "kcal", "ALL_SOURCES_API"),
    ACTIVE_TIME_GOAL_LAST(DataTypes.ACTIVE_TIME_GOAL, "DataType.ActiveTimeGoalType.LAST", "duration", "ALL_SOURCES_API"),
    ACTIVITY_SUMMARY_TOTAL_ACTIVE_CALORIES_BURNED(DataTypes.ACTIVITY_SUMMARY, "DataType.ActivitySummaryType.TOTAL_ACTIVE_CALORIES_BURNED", "kcal", "SDK_DEFAULT_SOURCE_FILTER"),
    ACTIVITY_SUMMARY_TOTAL_CALORIES_BURNED(DataTypes.ACTIVITY_SUMMARY, "DataType.ActivitySummaryType.TOTAL_CALORIES_BURNED", "kcal", "SDK_DEFAULT_SOURCE_FILTER"),
    ACTIVITY_SUMMARY_TOTAL_ACTIVE_TIME(DataTypes.ACTIVITY_SUMMARY, "DataType.ActivitySummaryType.TOTAL_ACTIVE_TIME", "duration", "SDK_DEFAULT_SOURCE_FILTER"),
    ACTIVITY_SUMMARY_TOTAL_DISTANCE(DataTypes.ACTIVITY_SUMMARY, "DataType.ActivitySummaryType.TOTAL_DISTANCE", "m", "SDK_DEFAULT_SOURCE_FILTER"),
    EXERCISE_TOTAL_CALORIES(DataTypes.EXERCISE, "DataType.ExerciseType.TOTAL_CALORIES", "kcal", "SDK_DEFAULT_SOURCE_FILTER"),
    EXERCISE_TOTAL_DURATION(DataTypes.EXERCISE, "DataType.ExerciseType.TOTAL_DURATION", "Duration (conserver objet/unite source)", "SDK_DEFAULT_SOURCE_FILTER"),
    FLOORS_CLIMBED_TOTAL(DataTypes.FLOORS_CLIMBED, "DataType.FloorsClimbedType.TOTAL", "floor", "SDK_DEFAULT_SOURCE_FILTER"),
    HEART_RATE_MIN(DataTypes.HEART_RATE, "DataType.HeartRateType.MIN", "bpm", "SDK_DEFAULT_SOURCE_FILTER"),
    HEART_RATE_MAX(DataTypes.HEART_RATE, "DataType.HeartRateType.MAX", "bpm", "SDK_DEFAULT_SOURCE_FILTER"),
    NUTRITION_GOAL_LAST_CALORIES(DataTypes.NUTRITION_GOAL, "DataType.NutritionGoalType.LAST_CALORIES", "kcal", "ALL_SOURCES_API"),
    NUTRITION_TOTAL_CALORIES(DataTypes.NUTRITION, "DataType.NutritionType.TOTAL_CALORIES", "kcal", "SDK_DEFAULT_SOURCE_FILTER"),
    SLEEP_GOAL_LAST_BED_TIME(DataTypes.SLEEP_GOAL, "DataType.SleepGoalType.LAST_BED_TIME", "local time", "ALL_SOURCES_API"),
    SLEEP_GOAL_LAST_WAKE_UP_TIME(DataTypes.SLEEP_GOAL, "DataType.SleepGoalType.LAST_WAKE_UP_TIME", "local time", "ALL_SOURCES_API"),
    SLEEP_TOTAL_DURATION(DataTypes.SLEEP, "DataType.SleepType.TOTAL_DURATION", "Duration (conserver objet/unite source)", "SDK_DEFAULT_SOURCE_FILTER"),
    STEPS_GOAL_LAST(DataTypes.STEPS_GOAL, "DataType.StepsGoalType.LAST", "step", "ALL_SOURCES_API"),
    STEPS_TOTAL(DataTypes.STEPS, "DataType.StepsType.TOTAL", "step", "SDK_DEFAULT_SOURCE_FILTER"),
    WATER_INTAKE_GOAL_LAST(DataTypes.WATER_INTAKE_GOAL, "DataType.WaterIntakeGoalType.LAST", "mL", "ALL_SOURCES_API"),
    WATER_INTAKE_TOTAL(DataTypes.WATER_INTAKE, "DataType.WaterIntakeType.TOTAL", "mL", "SDK_DEFAULT_SOURCE_FILTER"),
    ;
    fun request(days: SamsungWindow.Days, token: String?): AggregateRequest<*> = when (this) {
        ACTIVE_CALORIES_BURNED_GOAL_LAST -> DataType.ActiveCaloriesBurnedGoalType.LAST.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        ACTIVE_TIME_GOAL_LAST -> DataType.ActiveTimeGoalType.LAST.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        ACTIVITY_SUMMARY_TOTAL_ACTIVE_CALORIES_BURNED -> DataType.ActivitySummaryType.TOTAL_ACTIVE_CALORIES_BURNED.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        ACTIVITY_SUMMARY_TOTAL_CALORIES_BURNED -> DataType.ActivitySummaryType.TOTAL_CALORIES_BURNED.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        ACTIVITY_SUMMARY_TOTAL_ACTIVE_TIME -> DataType.ActivitySummaryType.TOTAL_ACTIVE_TIME.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        ACTIVITY_SUMMARY_TOTAL_DISTANCE -> DataType.ActivitySummaryType.TOTAL_DISTANCE.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        EXERCISE_TOTAL_CALORIES -> DataType.ExerciseType.TOTAL_CALORIES.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        EXERCISE_TOTAL_DURATION -> DataType.ExerciseType.TOTAL_DURATION.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        FLOORS_CLIMBED_TOTAL -> DataType.FloorsClimbedType.TOTAL.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        HEART_RATE_MIN -> DataType.HeartRateType.MIN.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        HEART_RATE_MAX -> DataType.HeartRateType.MAX.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        NUTRITION_GOAL_LAST_CALORIES -> DataType.NutritionGoalType.LAST_CALORIES.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        NUTRITION_TOTAL_CALORIES -> DataType.NutritionType.TOTAL_CALORIES.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        SLEEP_GOAL_LAST_BED_TIME -> DataType.SleepGoalType.LAST_BED_TIME.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        SLEEP_GOAL_LAST_WAKE_UP_TIME -> DataType.SleepGoalType.LAST_WAKE_UP_TIME.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        SLEEP_TOTAL_DURATION -> DataType.SleepType.TOTAL_DURATION.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        STEPS_GOAL_LAST -> DataType.StepsGoalType.LAST.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        STEPS_TOTAL -> DataType.StepsType.TOTAL.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        WATER_INTAKE_GOAL_LAST -> DataType.WaterIntakeGoalType.LAST.requestBuilder
            .setLocalDateFilter(LocalDateFilter.of(days.from,days.until,true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
        WATER_INTAKE_TOTAL -> DataType.WaterIntakeType.TOTAL.requestBuilder
            .setLocalTimeFilter(LocalTimeFilter.of(days.from.atStartOfDay(),days.until.atStartOfDay(),true,false))
            .setPageSize(250).setOrdering(Ordering.ASC).apply { token?.let { setPageToken(it) } }.build()
    }
}

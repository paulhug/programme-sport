package com.programmesport

import kotlinx.serialization.Serializable

enum class ProgrammingPriority(val label: String, val weight: Double) {
    HIGH("HAUTE", 1.5), MEDIUM("MOYENNE", 1.0), LOW("FAIBLE", 0.5);
    companion object {
        fun from(weight: Double) = when { weight > 1.0 -> HIGH; weight < 1.0 -> LOW; else -> MEDIUM }
    }
}

@Serializable
enum class GoalMeasure(val label: String, val unit: String) {
    REPS("Répétitions sur une série", "répétitions"),
    LOAD("Charge pour un nombre de répétitions", "kg"),
    SECONDS("Durée sur une série", "s"),
    DISTANCE("Distance sur une série", "m"),
    DENSITY("Répétitions par minute sur une série", "rép/min")
}

@Serializable
data class ExerciseGoalSpec(
    val exercise: String,
    val measure: GoalMeasure,
    val load: Load = Load(LoadKind.BODYWEIGHT),
    val reps: Int? = null,
    val windowSeconds: Int? = null,
    val perSide: Boolean = false,
) {
    fun acceptsTarget(value: Double?): Boolean = value == null || value.isFinite() && value > 0 &&
        (measure != GoalMeasure.REPS || value % 1.0 == 0.0) &&
        (measure != GoalMeasure.LOAD || load.kind != LoadKind.BAR_TOTAL || value >= (load.tare ?: Double.POSITIVE_INFINITY))

    fun valid(): Boolean = exercise.isNotBlank() && load.valid() &&
        (reps == null || reps in 1..10000) && (windowSeconds == null || windowSeconds in 1..86400) &&
        (measure != GoalMeasure.LOAD || reps != null && load.kg != null && load.kind !in setOf(LoadKind.BAND, LoadKind.ADDED_UNKNOWN_TARE)) &&
        (windowSeconds == null || measure in setOf(GoalMeasure.REPS, GoalMeasure.DENSITY))
}

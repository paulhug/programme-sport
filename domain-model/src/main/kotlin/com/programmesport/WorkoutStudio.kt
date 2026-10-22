package com.programmesport

import kotlinx.serialization.Serializable

/** Personal choices only. A template is never an activity or a previously approved prescription. */
@Serializable
data class WorkoutTemplate(
    val id: String,
    val name: String,
    val calibration: Boolean = true,
    val steps: List<Step> = emptyList(),
    val version: Int = 1,
    val blocks: List<WorkoutBlock> = emptyList(),
    val guided: List<WorkoutGuidedPart> = emptyList(),
)

/** Also retains unfinished field input; deliberately stored in the encrypted journal, not preferences. */
@Serializable
data class WorkoutDraft(
    val templateId: String? = null,
    val templateRevision: String? = null,
    val name: String = "Ma séance",
    val calibration: Boolean = true,
    val steps: List<Step> = emptyList(),
    val selected: String = "squat",
    val search: String = "",
    val sets: String = "2",
    val reps: String = "8",
    val seconds: String = "",
    val rest: String = "60",
    val rir: String = "4",
    val tempo: String = "2 / 1 / 2",
    val loadId: String = "body",
    val kg: String = "",
    val block: Block = Block.MAIN,
    val editing: String? = null,
    val version: Int = 1,
    val blocks: List<WorkoutBlock> = emptyList(),
    val guided: List<WorkoutGuidedPart> = emptyList(),
    val guidedSport: WorkoutGuidedSport = WorkoutGuidedSport.RUN,
    val guidedMinutes: String = "20",
    val guidedRunKind: String = "EASY",
    val guidedEditing: String? = null,
    val swimFocus: String = "ENDURANCE",
    val poolLength: String = "25",
)

@Serializable
enum class WorkoutBlockMode { SEQUENTIAL, SUPERSET }

/** Membership and rest are explicit; canonical steps are generated only for the accepted session. */
@Serializable
data class WorkoutBlock(
    val id: String,
    val name: String,
    val steps: List<String>,
    val mode: WorkoutBlockMode = WorkoutBlockMode.SEQUENTIAL,
    val betweenSeconds: Int = 0,
    val afterSeconds: Int = 60,
)

@Serializable
enum class WorkoutGuidedSport(val label: String, val sport: String) {
    RUN("Course", "run"), BIKE("Vélo d’intérieur", "bike"), SWIM("Piscine surveillée", "swim"), WALK("Marche", "walk"),
}

/** A request, never a cached sporting approval. Its anchor cannot enter the live session. */
@Serializable
data class WorkoutGuidedPart(
    val stepId: String,
    val sport: WorkoutGuidedSport,
    val minutes: Int,
    val runKind: String = "EASY",
    val swimFocus: String = "ENDURANCE",
    val poolLengthM: Double? = null,
)

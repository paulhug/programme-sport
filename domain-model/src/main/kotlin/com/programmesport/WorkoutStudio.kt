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
)

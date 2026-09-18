package com.programmesport

import kotlinx.serialization.Serializable

@Serializable
enum class PlanEditKind {
    ADD,
    REPLACE,
    REMOVE,
    REORDER,
}

/** An explicit user request; never supplied by a background import. */
@Serializable
data class PlanEdit(
    val kind: PlanEditKind,
    val target: String? = null,
    val step: Step? = null,
    val order: List<String> = emptyList(),
    val preparation: Step? = null,
)

/**
 * Only the latest edit is undoable, before another session action. Older states stay in the
 * journal.
 */
@Serializable
data class PlanEditUndo(
    val action: String,
    val actionCount: Int,
    val plan: Plan,
    val current: String?,
    val stage: Stage,
    val previous: Stage?,
    val pending: Set<String>,
    val skipped: Set<String>,
    val timer: Timer?,
    val workTimer: Timer?,
    val resumeWorkTimer: Boolean,
    val retired: Set<String>,
    val plannedReference: Map<String, Int>?,
)

data class LiveEditReview(
    val session: String,
    val edit: PlanEdit,
    val revisions: Set<String>,
    val summary: List<String>,
)

package com.programmesport

import kotlinx.serialization.Serializable

/** Proposed values are distinct from the confirmed prescription and from actual results. */
@Serializable
data class SuggestedValues(
    val sets: Int,
    val reps: Int? = null,
    val seconds: Int? = null,
    val distanceM: Double? = null,
    val load: Load? = null,
    val rest: Int,
    val tempo: String? = null,
    val rir: Int? = null,
    val paceLow: Int? = null,
    val paceHigh: Int? = null,
)

@Serializable
data class SuggestionTrace(
    val at: Long,
    val exercise: String,
    val basis: String,
    val sources: List<String>,
    val proposed: SuggestedValues,
    val reasons: List<String>,
    val engine: String = Versions.ENGINE,
)

data class LiveSuggestion(
    val trace: SuggestionTrace? = null,
    val explanation: List<String>,
    val missing: List<String> = emptyList(),
) {
    val values
        get() = trace?.proposed
}

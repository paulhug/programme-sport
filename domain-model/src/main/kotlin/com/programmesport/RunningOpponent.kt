package com.programmesport

import kotlinx.serialization.Serializable

/** Intent only. Measurements remain in the existing encrypted Outdoor trace. */
@Serializable
data class RunningOpponent(
    val recordingId: String,
    val distanceM: Double? = null,
    val targetSeconds: Int? = null,
    val referenceId: String? = null,
)

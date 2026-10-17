package com.programmesport

import kotlinx.serialization.Serializable

/** Association only. Coordinates stay in the private, independently encrypted source journal. */
@Serializable
data class OutdoorActivityLink(
    val recordingId: String,
    val rawId: String,
    val activityId: String,
    val fingerprint: String,
    val confirmedAt: Long,
    val qualified: Boolean,
)

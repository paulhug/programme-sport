package com.programmesport

import kotlinx.serialization.Serializable

/** Association uniquement : la mesure reste dans le TestResult canonique du journal. */
@Serializable
data class BatteryResultLink(val batteryId: String, val itemId: String, val testId: String, val attemptedAt: Long) {
    val entity: String get() = "$batteryId:$itemId"
}

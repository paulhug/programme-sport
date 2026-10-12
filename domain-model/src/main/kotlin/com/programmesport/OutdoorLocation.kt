package com.programmesport

/** Runtime consent for this foreground Outdoor session, never a background grant. */
enum class OutdoorLocationPermission { NONE, APPROXIMATE, PRECISE }

enum class OutdoorLocationStatus {
    INACTIVE, WAITING, ACTIVE, DENIED, DISABLED, UNAVAILABLE, STALE,
}

/**
 * Ephemeral Android position. The monotonic clock avoids wall-clock changes or a cached
 * location being presented as live. This model is deliberately not serializable: it is not
 * a journal entry, an export, or permission to send a location anywhere.
 */
data class OutdoorLocationFix(
    val point: GeoPoint,
    val accuracyM: Double?,
    val elapsedRealtimeNanos: Long,
    val provider: String? = null,
) {
    fun valid(): Boolean = point.valid() && elapsedRealtimeNanos >= 0 &&
        (accuracyM == null || accuracyM.isFinite() && accuracyM in 0.0..1_000_000.0)

    fun ageMillis(nowElapsedRealtimeNanos: Long): Long? =
        if (!valid() || nowElapsedRealtimeNanos < elapsedRealtimeNanos) null
        else (nowElapsedRealtimeNanos - elapsedRealtimeNanos) / 1_000_000L

    fun fresh(nowElapsedRealtimeNanos: Long, maxAgeMillis: Long = 30_000L): Boolean {
        require(maxAgeMillis in 0..Long.MAX_VALUE / 1_000_000L)
        return valid() && nowElapsedRealtimeNanos >= elapsedRealtimeNanos &&
            nowElapsedRealtimeNanos - elapsedRealtimeNanos <= maxAgeMillis * 1_000_000L
    }

    // Coordinates must not leak if a controller or diagnostic prints an object accidentally.
    override fun toString() = "OutdoorLocationFix(accuracyM=$accuracyM, elapsedRealtimeNanos=$elapsedRealtimeNanos)"
}

data class OutdoorLocationState(
    val status: OutdoorLocationStatus = OutdoorLocationStatus.INACTIVE,
    val permission: OutdoorLocationPermission = OutdoorLocationPermission.NONE,
    val fix: OutdoorLocationFix? = null,
)

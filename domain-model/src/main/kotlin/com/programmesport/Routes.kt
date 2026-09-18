package com.programmesport

import kotlinx.serialization.Serializable

@Serializable
data class GeoPoint(val lat: Double, val lon: Double, val elevation: Double? = null) {
    fun valid() =
        lat.isFinite() &&
            lon.isFinite() &&
            lat in -85.0..85.0 &&
            lon in -180.0..180.0 &&
            (elevation == null || elevation.isFinite() && elevation in -500.0..9000.0)
}

@Serializable
enum class TravelMode {
    RUN,
    WALK,
    BIKE,
}

@Serializable
enum class RunMode {
    EASY,
    ROAD,
    TRAIL,
    INTERVALS,
    SHUTTLE,
    HILLS,
}

@Serializable
data class RouteRequest(
    val origin: GeoPoint,
    val mode: RunMode = RunMode.EASY,
    val distanceM: Double? = null,
    val durationSeconds: Int? = null,
    val paceSecondsPerKm: Int? = null,
    val desiredAscentM: Double? = null,
    val venue: GeoPoint? = null,
    val seed: Int = 0,
    val travel: TravelMode = TravelMode.RUN,
    val speedKmh: Double? = null,
)

@Serializable
data class RunningRoute(
    val id: String,
    val name: String,
    val origin: GeoPoint,
    val points: List<GeoPoint>,
    val distanceM: Double,
    val requestedDistanceM: Double?,
    val durationEstimateSeconds: Int?,
    val ascentM: Double? = null,
    val trailShare: Double? = null,
    val mode: RunMode,
    val outAndBack: Boolean = false,
    val source: String = "IGN · BD TOPO",
    val sourceVersion: String? = null,
    val computedAt: Long,
    val notes: List<String> = emptyList(),
    val elevationProfile: List<GeoPoint> = emptyList(),
    val segments: List<List<GeoPoint>> = emptyList(),
    val imported: Boolean = false,
    val closed: Boolean = true,
    val travel: TravelMode = TravelMode.RUN,
)

data class PlaceResult(
    val label: String,
    val point: GeoPoint,
    val city: String? = null,
    val kind: String? = null,
)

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
enum class RouteShape { GENERATED_LOOP, ORDERED, CIRCUIT, OUT_AND_BACK, POINT_TO_POINT }

@Serializable
data class RouteWaypoint(val id:String,val label:String,val point:GeoPoint)

@Serializable
data class RouteTerrain(val nature:String,val distanceM:Double,val access:String?=null,
    val surface:String?=null,val smoothness:String?=null,val hikingGrade:String?=null,val mtbGrade:String?=null,
    val bridge:String?=null,val ford:String?=null,val barrier:String?=null)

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
    val shape:RouteShape=RouteShape.GENERATED_LOOP,
    /** Ordered mandatory stops after origin. Return legs are explicit in ordered/circuit routes. */
    val waypoints:List<RouteWaypoint> = emptyList(),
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
    /** Per-leg sampled relief; empty entries mean unavailable, never interpolate across legs. */
    val elevationSegments: List<List<GeoPoint>> = emptyList(),
    val imported: Boolean = false,
    val closed: Boolean = true,
    val travel: TravelMode = TravelMode.RUN,
    val waypoints:List<RouteWaypoint> = emptyList(),
    val shape:RouteShape=RouteShape.GENERATED_LOOP,
    val terrain:List<RouteTerrain> = emptyList(),
    val repeatedDistanceM:Double?=null,
)

data class PlaceResult(
    val label: String,
    val point: GeoPoint,
    val city: String? = null,
    val kind: String? = null,
    /** Catégories IGN déjà reçues. Jamais déduites du nom. */
    val categories: List<String> = emptyList(),
    /** Champ `type` du géocodeur (`housenumber`, `municipality`, `street`, `locality`). */
    val ignType: String? = null,
    /** Pays ISO 3166-1 alpha-2 tel que le géocodeur le donne (« FR » pour l'IGN) ; null s'il ne le dit pas. */
    val countryCode: String? = null,
    /** Importance OpenStreetMap reçue de Photon (rang de lieu), plus grand = plus important ; null sinon. */
    val importance: Double? = null,
)

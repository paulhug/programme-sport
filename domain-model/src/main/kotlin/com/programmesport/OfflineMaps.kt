package com.programmesport

import kotlinx.serialization.Serializable

@Serializable
data class MapBounds(val west:Double,val south:Double,val east:Double,val north:Double) {
    fun valid()=listOf(west,south,east,north).all { it.isFinite() } && west in -180.0..180.0 && east in -180.0..180.0 &&
        south in -85.0..85.0 && north in -85.0..85.0 && west<east && south<north
    fun intersects(other:MapBounds)=west<=other.east && east>=other.west && south<=other.north && north>=other.south
    fun contains(p:GeoPoint)=p.lon in west..east && p.lat in south..north
    fun contains(b:MapBounds)=west<=b.west && east>=b.east && south<=b.south && north>=b.north
}

@Serializable
enum class OfflineMapLayer(val source:String,val label:String) {
    ROADS("BDTOPO_V3:troncon_de_route","Routes et chemins"),
    BUILDINGS("BDTOPO_V3:batiment","Bâtiments"),
    WATER("BDTOPO_V3:surface_hydrographique","Plans d’eau"),
    STREAMS("BDTOPO_V3:troncon_hydrographique","Cours d’eau"),
    VEGETATION("BDTOPO_V3:zone_de_vegetation","Végétation"),
    CONTOURS("ELEVATION.CONTOUR.LINE:courbe","Courbes de niveau"),
    HYDRO_POI("BDTOPO_V3:detail_hydrographique","Sources et cascades"),
    SUMMIT_POI("BDTOPO_V3:detail_orographique","Sommets et cols"),
    PLACES("BDTOPO_V3:zone_d_activite_ou_d_interet","Refuges et sites"),
    TRANSPORT("BDTOPO_V3:equipement_de_transport","Transport et stationnement"),
    SETTLEMENTS("BDTOPO_V3:zone_d_habitation","Hameaux et lieux habités"),
    LOCALITIES("BDTOPO_V3:lieu_dit_non_habite","Lieux-dits"),
}

@Serializable
data class OfflineMapFeature(val id:String,val layer:OfflineMapLayer,val geometry:String,
    val paths:List<List<GeoPoint>>,val bounds:MapBounds,val name:String?=null,val nature:String?=null,
    val altitudeM:Double?=null,val access:String?=null) {
    override fun toString()="OfflineMapFeature(REDACTED)"
}
@Serializable
data class OfflineMapPage(val features:List<OfflineMapFeature>)
@Serializable
data class OfflineMapPageRef(val name:String,val sha256:String,val bytes:Int,val bounds:MapBounds,
    val layer:OfflineMapLayer,val features:Int)
@Serializable
data class OfflineLayerEstimate(val layer:OfflineMapLayer,val count:Int,val estimatedBytes:Long)
@Serializable
data class OfflineMapSection(val bounds:MapBounds,val layers:List<OfflineLayerEstimate>)
@Serializable
data class OfflineMapEstimate(val route:RunningRoute,val bounds:MapBounds,val marginM:Int,
    val layers:List<OfflineLayerEstimate>,val estimatedBytes:Long,val at:Long,val estimatedStoredBytes:Long=0,val sections:List<OfflineMapSection> = emptyList()) {
    override fun toString()="OfflineMapEstimate(REDACTED)"
}
@Serializable
data class OfflineMapManifest(val schema:Int=1,val route:RunningRoute,val bounds:MapBounds,val marginM:Int,
    val pages:List<OfflineMapPageRef>,val layerCounts:Map<OfflineMapLayer,Int>,val downloadedAt:Long,
    val storedBytes:Long,val coverageAreas:List<MapBounds> = emptyList(),val licence:String="IGN · BD TOPO / Courbes de niveau · Licence Ouverte 2.0") {
    override fun toString()="OfflineMapManifest(REDACTED)"
}
data class OfflineMapViewport(val features:List<OfflineMapFeature>,val limited:Boolean=false,
    val insideCoverage:Boolean=true,val message:String?=null)
data class OfflineMapSummary(val routeId:String,val name:String,val downloadedAt:Long,val bytes:Long,val bounds:MapBounds)

object OfflineMapLimits {
    const val PAGE_BYTES=4*1024*1024
    const val TRANSFER_BYTES=256L*1024*1024
    const val PACKAGE_BYTES=64L*1024*1024
    const val TOTAL_BYTES=256L*1024*1024
    const val MAX_FEATURES=30000
    const val MAX_PAGES=2000
    const val MAX_SECTIONS=128
    const val VIEW_POINTS=60000
    const val VIEW_FEATURES=2500
}

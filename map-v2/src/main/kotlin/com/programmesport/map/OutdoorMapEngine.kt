package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.MapBounds

/**
 * Contrat de moteur de rendu Outdoor (MAP-V2). `MapLibreRouteRenderer` de Work (b8f60a3) en est
 * déjà une implémentation de fait ; ce contrat la rend remplaçable et testable :
 *
 * - toutes les méthodes sont appelées sur le fil principal (exigence MapLibre Native) ;
 * - les données (GeoJSON, profil, index) sont préparées AVANT, hors fil principal, par ce module ;
 * - le moteur ne fait aucune requête réseau hors de son transport protégé, et ne connaît pas la
 *   position de la personne.
 */
interface OutdoorMapEngine {
    /** Remplace le style entier (thème, fonds, mode hors ligne). Coûteux : seulement si les options changent. */
    fun setStyle(styleJson: String)

    /** Met à jour une source GeoJSON du style sans le recharger (`route`, `waypoints`, `labels`, `offline`…). */
    fun setSource(id: String, geoJson: String)

    fun move(command: CameraCommand, animation: CameraAnimation)

    fun setListener(listener: Listener?)

    /** Cycle de vie relayé depuis Compose (`LifecycleEventObserver`), et mémoire basse. */
    fun onStart(); fun onResume(); fun onPause(); fun onStop(); fun onLowMemory(); fun onDestroy()

    interface Listener {
        fun onEvent(event: MapEvent)
    }
}

sealed interface MapEvent {
    data class MapTapped(val at: GeoPoint) : MapEvent
    /** Toucher projeté sur l'itinéraire (via [RouteIndex.locate]) : le profil s'y synchronise. */
    data class RouteTapped(val position: RouteIndex.RoutePosition) : MapEvent
    data class WaypointTapped(val order: Int) : MapEvent
    /** Étape déplacée : l'écran redemande un calcul ; il ne trace jamais de segment provisoire en ligne droite. */
    data class WaypointDragged(val order: Int, val to: GeoPoint) : MapEvent
    data class CameraIdle(val state: CameraState, val visible: MapBounds) : MapEvent
    /** Le moteur a refusé le style : l'écran garde le rendu précédent et le dit. */
    data class StyleFailed(val reason: String) : MapEvent
}

/** Distribution d'un toucher : itinéraire d'abord (avec tolérance), sinon point de carte. */
object MapTapRouter {
    /** `cursorM` : position actuelle du curseur du profil, pour départager un endroit traversé deux fois. */
    fun route(at: GeoPoint, index: RouteIndex?, zoom: Double, cursorM: Double? = null): MapEvent {
        val position = index?.locate(at, RouteAccessibility.touchToleranceM(zoom, at.lat), cursorM)
        return if (position != null) MapEvent.RouteTapped(position) else MapEvent.MapTapped(at)
    }
}

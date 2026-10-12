package com.programmesport.experience.outdoor

import com.programmesport.OfflineMapSummary
import com.programmesport.PlaceResult
import com.programmesport.RouteSegmentResult
import com.programmesport.RouteSegmentStatus
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint

/**
 * Raccord des écrans R10–R12 aux faits déjà détenus par l'hôte.
 * Aucune recherche, aucun tracé et aucun téléchargement ne sont lancés ici.
 * La distance d'un tronçon est celle déjà comptée. Elle n'est pas multipliée par une répétition.
 */
object OutdoorPlanningBinding {
    fun placeHits(results: List<PlaceResult>): List<PlaceHit> =
        results.mapIndexed { index, place -> PlaceHit("place-$index", place.label, place.city, place.kind) }

    fun stageKind(shape: RouteShape): StageKind = when (shape) {
        RouteShape.OUT_AND_BACK -> StageKind.OUT_AND_BACK
        RouteShape.GENERATED_LOOP, RouteShape.CIRCUIT -> StageKind.LOOP
        RouteShape.ORDERED, RouteShape.POINT_TO_POINT -> StageKind.LINK
    }

    fun stages(shape: RouteShape, stops: List<RouteWaypoint>, segments: List<RouteSegmentResult>): List<RouteStageInput> {
        val kind = stageKind(shape)
        if (segments.isNotEmpty()) {
            return segments.map { segment ->
                RouteStageInput(
                    "leg-${segment.index}",
                    listOf(segment.from, segment.to).filter { it.isNotBlank() }.joinToString(" → ").ifBlank { "Partie ${segment.index + 1}" },
                    kind,
                    repeats = 1,
                    distanceM = segment.route?.distanceM?.takeIf { segment.status == RouteSegmentStatus.READY },
                )
            }
        }
        return stops.map { stop -> RouteStageInput(stop.id, stop.label, kind, repeats = 1, distanceM = null) }
    }

    /** Un paquet enregistré est disponible. Périmé ou en échec seulement pour le paquet courant, si l'hôte le dit. */
    fun zones(summaries: List<OfflineMapSummary>, currentRouteId: String?, outdated: Boolean, failed: Boolean): List<ZoneInput> =
        summaries.map { summary ->
            val state = when {
                summary.routeId == currentRouteId && failed -> ZoneState.FAILED
                summary.routeId == currentRouteId && outdated -> ZoneState.STALE
                else -> ZoneState.READY
            }
            ZoneInput(summary.routeId, summary.name, state, summary.bytes.takeIf { it > 0L })
        }
}

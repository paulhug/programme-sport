package com.programmesport

import com.programmesport.outing.OutdoorKind

/**
 * Chaîne entre un tracé, son relief et ce qu'Atlas a pu en lire.
 * Un nom de fichier ou une source de géométrie n'établit pas l'altitude.
 * Aucune écriture de journal, aucune seconde carte.
 */
object AtlasProvenance {
    enum class Standing { ESTABLISHED, UNCERTAIN, ABSENT }

    data class Altitude(val standing: Standing, val sourceFr: String?, val reasonFr: String)

    /**
     * Terrain connu, durée estimée et temps mesuré restent trois lectures.
     * [geometryIsElevationProof] est toujours faux.
     */
    data class Chain(
        val routeKey: String,
        val geometryLabel: String?,
        val geometryIsElevationProof: Boolean,
        val altitude: Altitude,
        val segmentIds: List<String>,
        val activity: OutdoorKind?,
        val travel: TravelMode?,
        val passage: AtlasFollow.Passage?,
        val ghostKind: AtlasGhost.Kind?,
        val terrainDistanceM: Double?,
        val terrainAscentM: Double?,
        val terrainKnown: Boolean,
        val estimatedDurationSeconds: Double?,
        val estimatedKind: OutingFigures.Kind?,
        val measuredMovingSeconds: Int?,
        val writesJournal: Boolean,
        val limitsFr: List<String>,
    ) {
        init {
            require(!geometryIsElevationProof)
            require(!writesJournal)
        }
    }

    /** Vrai seulement pour une phrase de source, pas pour un fichier ni pour la géométrie. */
    fun establishes(label: String?): Boolean {
        val text = label?.trim().orEmpty()
        if (text.length !in 3..200) return false
        val lower = text.lowercase()
        val file = lower.endsWith(".gpx") || lower.endsWith(".fit") || lower.endsWith(".tcx") ||
            lower.endsWith(".kml") || lower.endsWith(".geojson") || lower.endsWith(".gpx.gz")
        if (file) return false
        if ('/' in text || '\\' in text) return false
        if (lower == "gpx" || lower == "geometry" || lower == "géométrie" || lower == "received_geometry") return false
        if (lower.startsWith("fichier") || lower.startsWith("file:") || lower.contains("fichier gpx")) return false
        return true
    }

    fun altitudeOf(sources: List<String>): Altitude {
        val cleaned = sources.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) {
            return Altitude(Standing.ABSENT, null, "Aucune source d'altitude. Le relief n'est pas connu.")
        }
        val established = cleaned.filter(::establishes)
        val rejected = cleaned.filterNot(::establishes)
        if (established.isEmpty()) {
            return Altitude(
                Standing.UNCERTAIN,
                null,
                "Source refusée (${rejected.joinToString(", ")}). Un fichier ou une géométrie ne prouve pas l'altitude.",
            )
        }
        val reason = if (rejected.isEmpty()) {
            "Altitude portée par une source déclarée."
        } else {
            "Une partie des mentions est refusée (${rejected.joinToString(", ")}). Seule la source déclarée est retenue."
        }
        return Altitude(Standing.ESTABLISHED, established.joinToString(" · "), reason)
    }

    fun chain(
        routeKey: String,
        geometryLabel: String?,
        profile: AtlasSegmentEffort.Profile,
        activity: AtlasActivity.Report? = null,
        follow: AtlasFollow.Report? = null,
        ghost: AtlasGhost.Frame? = null,
        activityKind: OutdoorKind? = null,
    ): Chain {
        val altitude = altitudeOf(profile.sources)
        val terrainKnown = altitude.standing == Standing.ESTABLISHED && profile.ascentM != null && profile.distanceM > 0.0
        val limits = mutableListOf(
            "Le terrain connu n'est pas une durée.",
            "La durée estimée n'est pas un temps mesuré.",
            "Le temps mesuré ne comble pas un relief manquant.",
            "Aucun journal n'est écrit ici.",
        )
        if (altitude.standing != Standing.ESTABLISHED) {
            limits += altitude.reasonFr
        }
        activity?.history?.limits?.let { limits += it }
        return Chain(
            routeKey = routeKey,
            geometryLabel = geometryLabel?.trim()?.takeIf { it.isNotEmpty() },
            geometryIsElevationProof = false,
            altitude = altitude,
            segmentIds = profile.segments.map { AtlasContract.idOf(routeKey, it) },
            activity = activityKind,
            travel = activity?.travel,
            passage = follow?.passage,
            ghostKind = ghost?.kind,
            terrainDistanceM = profile.distanceM.takeIf { it > 0.0 },
            terrainAscentM = if (terrainKnown) profile.ascentM else null,
            terrainKnown = terrainKnown,
            estimatedDurationSeconds = activity?.duration?.value,
            estimatedKind = activity?.duration?.kind,
            measuredMovingSeconds = follow?.activeSeconds,
            writesJournal = false,
            limitsFr = limits.distinct(),
        )
    }
}

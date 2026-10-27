package com.programmesport

import com.programmesport.outing.OutdoorKind

/**
 * Chaîne entre un tracé, son relief et ce qu'Atlas a pu en lire.
 * Une phrase libre, un nom de fichier ou une source de géométrie n'établit pas l'altitude.
 * Seules les phrases écrites par IGN, Copernicus ou les tuiles terrain déjà en place sont recevables.
 * Aucune écriture de journal, aucune seconde carte, aucun nouveau fournisseur.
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

    /**
     * Vrai seulement si [label] est la phrase d'un fournisseur déjà en place.
     * [IgnRelief.SOURCE_FR], [CopernicusDem.source] ou [Terrarium.source].
     * Le moteur ne retélécharge pas la tuile : il reconnaît la phrase que ces objets écrivent.
     */
    fun establishes(label: String?): Boolean {
        val text = label?.trim().orEmpty()
        if (text.isEmpty()) return false
        val lower = text.lowercase()
        if (denied(lower) || geometryLabel(lower)) return false
        return text == IgnRelief.SOURCE_FR || copernicus(text) || terrarium(text)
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
                "Source refusée (${rejected.joinToString(", ")}). Une phrase, un fichier ou une géométrie ne prouve pas l'altitude.",
            )
        }
        val reason = if (rejected.isEmpty()) {
            "Altitude portée par une source de relief déjà en place."
        } else {
            "Une partie des mentions est refusée (${rejected.joinToString(", ")}). Seule la source de relief est retenue."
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

    private fun denied(lower: String): Boolean {
        val markers = listOf(
            "synthétique",
            "synthetique",
            "synthetic",
            "pas une source",
            "n'est pas une source",
            "n’est pas une source",
            "aucune source",
            "source absente",
            "source manquante",
            "fixture",
            "hors plage",
            "trou conservé",
            "inexploitable",
            "altitude zéro",
            "altitude zero",
            "pas du relief",
            "n'est pas un dénivelé",
            "n’est pas un dénivelé",
            "non demandé",
            "indisponible",
            "contradictoire",
            "non vérifiée",
            "non verifiee",
        )
        return markers.any { it in lower }
    }

    private fun geometryLabel(lower: String): Boolean {
        if (lower == "gpx" || lower == "geometry" || lower == "géométrie" || lower == "received_geometry") return true
        if (lower.startsWith("fichier") || lower.startsWith("file:") || "fichier gpx" in lower) return true
        val extensions = listOf(".gpx", ".fit", ".tcx", ".kml", ".geojson")
        return extensions.any { extension ->
            lower.endsWith(extension) || lower.endsWith("$extension.gz") || lower.contains("/$extension") ||
                lower.contains(" $extension") || lower.contains("\\$extension")
        }
    }

    private fun copernicus(text: String): Boolean {
        if (!text.startsWith("Copernicus WorldDEM-30, tuile Copernicus_DSM_COG_10_")) return false
        if (CopernicusDem.DOI !in text || CopernicusDem.REGISTRY !in text) return false
        if ("produced using Copernicus WorldDEM-30" !in text) return false
        return text.endsWith("Échantillon de la tuile, pas une interpolation.")
    }

    private fun terrarium(text: String): Boolean {
        if (!text.startsWith("AWS Terrain Tiles, terrarium/")) return false
        if (Terrarium.ATTRIBUTION !in text || "Ce n'est pas Copernicus." !in text) return false
        return text.endsWith("Échantillon, pas une interpolation.")
    }
}

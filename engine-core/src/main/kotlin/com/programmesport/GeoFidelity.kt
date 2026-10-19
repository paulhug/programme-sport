package com.programmesport

/**
 * Lecture typée des décisions déjà prises par [OutingFigures] et [RouteDuration].
 * Aucun second calcul de distance. L'objet reçu n'est pas modifié.
 * Une valeur inconnue est null, jamais zéro. `guaranteedSafe` est toujours faux.
 */
object GeoFidelity {
    enum class Display { MEASURED, ESTIMATED, UNKNOWN }

    data class Value(
        val amount: Double?,
        val display: Display,
        /** Vrai seulement pour une mesure ou une estimation justifiée, sans cause qui l'empêche. */
        val reliable: Boolean,
        val causes: List<GeoCause>,
        val source: GeoSource,
    ) {
        val canDisplay: Boolean get() = display != Display.UNKNOWN && amount != null

        init {
            if (display == Display.UNKNOWN) require(amount == null) { "Une valeur inconnue n'est pas un nombre." }
            if (amount == null) require(display == Display.UNKNOWN)
            if (amount != null) require(amount.isFinite() && amount >= 0.0)
        }
    }

    data class RouteReading(
        val distance: Value,
        val ascent: Value,
        val duration: Value,
        /** Le relief est entré dans la durée affichée. */
        val reliefInDuration: Boolean,
        /** Heure limite de départ : seulement une durée justifiée. Jamais une estimation vélo hors relief. */
        val deadlineAllowed: Boolean,
        val segmentsContinuous: Boolean,
        val continuityCauses: List<GeoCause>,
        /**
         * Null si aucune lecture de tuiles n'a été fournie.
         * Faux si le tracé est là mais les tuiles n'ont pas été lues : le tracé ne prouve pas la carte.
         */
        val offlineMapReady: Boolean?,
        val offlineCauses: List<GeoCause>,
        val guaranteedSafe: Boolean,
    ) {
        init {
            require(!guaranteedSafe)
        }
    }

    /**
     * Vrai seulement si les pages demandées du paquet ont toutes été relues.
     * Un manifest absent, périmé ou dont la lecture a échoué ne compte pas.
     */
    fun tilesRead(verifiedPages: Int, requiredPages: Int, outdated: Boolean, integrityFailure: Boolean): Boolean =
        !integrityFailure && !outdated && requiredPages > 0 && verifiedPages == requiredPages

    /**
     * @param tilesRead true seulement si les tuiles demandées ont été lues. Un tracé présent ne suffit pas.
     */
    fun route(route: RunningRoute, request: RouteRequest? = null, tilesRead: Boolean? = null): RouteReading {
        val decision = request?.let { RouteDuration.decide(route, it) }
        val seconds = decision?.seconds?.toDouble() ?: route.durationEstimateSeconds?.toDouble()
        val durationCauses = when {
            decision != null -> decision.causes
            route.travel == TravelMode.BIKE && seconds != null ->
                listOf(GeoCause.RELIEF_EXCLUDED, GeoCause.ARRIVAL_NOT_RELIABLE)
            seconds == null -> listOf(GeoCause.PACE_OR_SPEED_ABSENT)
            else -> listOf(GeoCause.ARRIVAL_NOT_RELIABLE)
        }
        val durationSource = decision?.source ?: if (seconds == null) GeoSource.NONE else GeoSource.ENTERED_PACE
        val durationReliable = seconds != null && durationCauses.none {
            it == GeoCause.ARRIVAL_NOT_RELIABLE || it == GeoCause.RELIEF_EXCLUDED ||
                it == GeoCause.GAP_OR_DISCONTINUITY || it == GeoCause.SLOPE_TOO_STEEP ||
                it == GeoCause.ELEVATION_UNKNOWN || it == GeoCause.GEOMETRY_INSUFFICIENT
        }
        val duration = if (seconds == null || !seconds.isFinite() || seconds < 0.0)
            Value(null, Display.UNKNOWN, false, durationCauses, GeoSource.NONE)
        else Value(seconds, Display.ESTIMATED, durationReliable, durationCauses, durationSource)

        val gap = OutingFigures.reliefGapM(route)
        val ascentCauses = when {
            route.ascentM == null -> listOf(GeoCause.ELEVATION_UNKNOWN)
            gap == null -> listOf(GeoCause.RELIEF_NOT_COMPARABLE)
            gap > OutingFigures.BROKEN_M -> listOf(GeoCause.ELEVATION_INCOMPLETE)
            else -> emptyList()
        }
        val ascent = if (route.ascentM == null)
            Value(null, Display.UNKNOWN, false, ascentCauses, GeoSource.NONE)
        else Value(
            route.ascentM,
            Display.ESTIMATED,
            ascentCauses.isEmpty() && gap != null && gap <= OutingFigures.LOOSE_M,
            ascentCauses,
            if (gap == null) GeoSource.PROVIDER_TOTAL else GeoSource.RECEIVED_PROFILE,
        )

        val continuity = continuityOf(route)
        val distanceAmount = route.distanceM.takeIf { it.isFinite() && it > 0.0 }
        val distance = if (distanceAmount == null)
            Value(null, Display.UNKNOWN, false, listOf(GeoCause.GEOMETRY_INSUFFICIENT), GeoSource.NONE)
        else Value(
            distanceAmount,
            if (continuity.first) Display.MEASURED else Display.ESTIMATED,
            continuity.first,
            continuity.second,
            GeoSource.RECEIVED_GEOMETRY,
        )
        val offlineCauses = if (tilesRead == false && route.points.isNotEmpty())
            listOf(GeoCause.OFFLINE_MAP_ABSENT) else emptyList()
        return RouteReading(
            distance = distance,
            ascent = ascent,
            duration = duration,
            reliefInDuration = duration.reliable && GeoCause.RELIEF_EXCLUDED !in duration.causes,
            deadlineAllowed = duration.reliable,
            segmentsContinuous = continuity.first,
            continuityCauses = continuity.second,
            offlineMapReady = tilesRead,
            offlineCauses = offlineCauses,
            guaranteedSafe = false,
        )
    }

    private fun continuityOf(route: RunningRoute): Pair<Boolean, List<GeoCause>> {
        val segs = RouteMath.segments(route)
        if (segs.isEmpty() || segs.any { it.size < 2 }) return false to listOf(GeoCause.GEOMETRY_INSUFFICIENT)
        val joined = segs.zipWithNext().all { (a, b) -> RouteMath.distance(a.last(), b.first()) <= 10.0 }
        val causes = if (!joined || OutingFigures.longChordM(route) > OutingFigures.BROKEN_M)
            listOf(GeoCause.GAP_OR_DISCONTINUITY) else emptyList()
        return causes.isEmpty() to causes
    }
}

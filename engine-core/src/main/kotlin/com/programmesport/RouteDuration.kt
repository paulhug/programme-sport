package com.programmesport

import kotlin.math.roundToInt

/** An indicative moving time, never a safety assessment or a multi-day schedule.
 * Walking: Naismith's planning rule (4 km/h + 1 minute per 10 m climbed), with an
 * explicitly entered walking pace replacing the flat-ground assumption.
 * A flat running pace is not used when the climb term would be at least half of it,
 * nor when the geometry or the relief samples jump by more than 2 km. Road running
 * and cycling keep their pace marker and say that relief is excluded. */
object RouteDuration {
    fun apply(route: RunningRoute, request: RouteRequest): RunningRoute {
        require(route.travel == request.travel)
        val pace = RouteMath.pace(request)
        val gain = route.ascentM
        val seconds: Double?
        val note: String
        val broken = OutingFigures.tooBrokenForTime(route) &&
            (request.travel == TravelMode.WALK || (request.travel == TravelMode.RUN && request.mode != RunMode.ROAD))
        when (request.travel) {
            TravelMode.WALK -> {
                seconds = if (broken) null
                else gain?.let { route.distanceM / 1000 * (pace ?: 900.0) + it * OutingFigures.CLIMB_SECONDS_PER_METRE }
                val basis = if (pace == null) "base indicative de 4 km/h" else "allure de marche saisie"
                note = when {
                    broken -> "Durée indicative non calculée : la géométrie ou le relief est trop discontinu."
                    gain == null -> "Durée indicative non calculée : le dénivelé reste inconnu."
                    else -> "Durée indicative de marche : $basis, plus 1 min par 10 m de montée. " +
                        "Pauses, descente, terrain technique, météo et charge non modélisés ; ce n’est pas un découpage en journées."
                }
            }
            TravelMode.RUN -> {
                // A flat easy-running pace must not masquerade as a mountain trek estimate.
                // Relief inconnu en trail/côtes : il n'est pas plat pour autant (même règle que la marche).
                val hilly = request.mode in setOf(RunMode.TRAIL, RunMode.HILLS)
                val flat = pace?.let { route.distanceM / 1000 * it }
                val climb = gain?.times(OutingFigures.CLIMB_SECONDS_PER_METRE)
                val climbBesideFlat = request.mode != RunMode.ROAD && flat != null && climb != null && gain > 0 &&
                    climb >= flat * OutingFigures.CLIMB_SHARE_OF_FLAT
                seconds = when {
                    hilly && (gain == null || gain > 0) -> null
                    broken || climbBesideFlat -> null
                    else -> flat
                }
                note = when {
                    seconds == null && pace != null && hilly && gain == null ->
                        "Durée indicative de course non calculée : le dénivelé reste inconnu et l’allure sur le plat ne suffit pas en trail."
                    seconds == null && broken ->
                        "Durée indicative de course non calculée : la géométrie ou le relief est trop discontinu."
                    seconds == null && pace != null && hilly && gain != null && gain > 0 ->
                        "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour ce relief. Pour un trek, choisissez Marche."
                    seconds == null && pace != null && gain != null && gain > 0 ->
                        "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour cette montée. Aucune allure de montagne n’est inventée."
                    else -> "Repère d’allure de course : distance × allure saisie, hors relief, difficulté et pauses ; ce n’est pas une durée de trek."
                }
            }
            TravelMode.BIKE -> {
                seconds = pace?.let { route.distanceM / 1000 * it }
                note = "Repère de vitesse à vélo : hors relief, difficulté, circulation et pauses."
            }
        }
        val bounded = seconds?.takeIf { it.isFinite() && it > 0 && it <= Int.MAX_VALUE }?.roundToInt()?.coerceAtLeast(1)
        return route.copy(durationEstimateSeconds = bounded,
            notes = route.notes.filterNot { it.startsWith("Durée indicative") || it.startsWith("Repère d’allure") || it.startsWith("Repère de vitesse") } + note)
    }
}

package com.programmesport

import kotlin.math.roundToInt

/** An indicative moving time, never a safety assessment or a multi-day schedule.
 * Walking: Naismith's planning rule (4 km/h + 1 minute per 10 m climbed), with an
 * explicitly entered walking pace replacing the flat-ground assumption. */
object RouteDuration {
    fun apply(route: RunningRoute, request: RouteRequest): RunningRoute {
        require(route.travel == request.travel)
        val pace = RouteMath.pace(request)
        val gain = route.ascentM
        val seconds: Double?
        val note: String
        when (request.travel) {
            TravelMode.WALK -> {
                seconds = gain?.let { route.distanceM / 1000 * (pace ?: 900.0) + it * 6 }
                val basis = if (pace == null) "base indicative de 4 km/h" else "allure de marche saisie"
                note = if (gain == null) "Durée indicative non calculée : le dénivelé reste inconnu."
                else "Durée indicative de marche : $basis, plus 1 min par 10 m de montée. " +
                    "Pauses, descente, terrain technique, météo et charge non modélisés ; ce n’est pas un découpage en journées."
            }
            TravelMode.RUN -> {
                // A flat easy-running pace must not masquerade as a mountain trek estimate.
                seconds = if (gain != null && gain > 0 && request.mode in setOf(RunMode.TRAIL, RunMode.HILLS)) null
                    else pace?.let { route.distanceM / 1000 * it }
                note = if (seconds == null && pace != null && gain != null && gain > 0)
                    "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour ce relief. Pour un trek, choisissez Marche."
                else "Repère d’allure de course : distance × allure saisie, hors relief, difficulté et pauses ; ce n’est pas une durée de trek."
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

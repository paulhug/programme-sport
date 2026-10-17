package com.programmesport.outing

import com.programmesport.OutingFigures
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode

/** G49 50a70b13: product read-only subset of Grok OutdoorUse.
 * No alternate routing/recorder. Session/offline/GPX APIs are deliberately absent until
 * their real Android storage and lifecycle adapters exist. Missing capability is not a stub.
 */
object OutdoorUse {
    data class Plan(
        val distance: OutingFigures.Figure,
        val ascent: OutingFigures.Figure,
        val duration: OutingFigures.Figure,
    )

    data class Mode(
        val travel: TravelMode,
        val mode: RunMode,
        val constraints: List<String>,
        val durationFr: String,
    )

    fun plan(route: RunningRoute): Plan {
        val report = OutingFigures.assess(route.withAscentFromProfile())
        return Plan(report.distance, report.ascent, report.duration)
    }

    fun modes(): List<Mode> = listOf(
        Mode(TravelMode.WALK, RunMode.TRAIL, RouteMath.footConstraints(RunMode.TRAIL, TravelMode.WALK),
            "Marche : 4 km/h ou allure saisie, plus 1 min par 10 m, seulement si le dénivelé est connu et la géométrie n'est pas trop lâche."),
        Mode(TravelMode.RUN, RunMode.TRAIL, RouteMath.footConstraints(RunMode.TRAIL, TravelMode.RUN),
            "Trail : pas de durée d'allure plate dès que le relief est inconnu ou important."),
        Mode(TravelMode.RUN, RunMode.EASY, RouteMath.footConstraints(RunMode.EASY, TravelMode.RUN),
            "Course facile : allure saisie. Refusée quand la montée pèse au moins la moitié du temps de plat."),
        Mode(TravelMode.RUN, RunMode.ROAD, RouteMath.footConstraints(RunMode.ROAD, TravelMode.RUN),
            "Course sur route : repère hors relief. La demande bannit sentier, chemin et escalier."),
        Mode(TravelMode.BIKE, RunMode.ROAD, RouteMath.footConstraints(RunMode.ROAD, TravelMode.BIKE),
            "Vélo : distance / vitesse, hors relief. Aucune contrainte piétonne."),
    )

    private fun RunningRoute.withAscentFromProfile(): RunningRoute {
        if (ascentM != null) return this
        val legs = segments.filter { it.size >= 2 }.ifEmpty { listOf(points) }
        val gains = legs.map { RouteMath.ascent(it) }
        if (gains.isEmpty() || gains.any { it == null }) return this
        return copy(ascentM = gains.sumOf { it!! })
    }
}

package com.programmesport.navigation

import com.programmesport.GeoPoint
import com.programmesport.map.CameraAnimation
import com.programmesport.map.CameraCommand
import com.programmesport.map.CameraState
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import kotlin.math.abs

/**
 * Suivi de la caméra séparé du suivi de l'itinéraire : déplacer la carte à la main ne change
 * RIEN à la progression. La personne explore (mode libre), puis « Recentrer » ramène la caméra
 * sur la dernière position retenue — calculée pendant l'exploration.
 */
class CameraFollow(var zoom: Double = 15.5) {
    enum class Mode { FOLLOW, FREE }

    var mode: Mode = Mode.FOLLOW
        private set

    /** Geste de l'utilisateur sur la carte (glisser, pincer) : la caméra cesse de suivre. */
    fun onUserGesture() { mode = Mode.FREE }

    /** Commande à appliquer après une mise à jour ; `null` en mode libre (la carte ne bouge pas toute seule). */
    fun onState(state: NavigationState, reducedMotion: Boolean): Pair<CameraCommand, CameraAnimation>? =
        if (mode == Mode.FREE) null else command(state, reducedMotion)

    /** « Recentrer » : retour au suivi, sur la position la plus récente. */
    fun resume(state: NavigationState, reducedMotion: Boolean): Pair<CameraCommand, CameraAnimation>? {
        mode = Mode.FOLLOW
        return command(state, reducedMotion)
    }

    private fun command(state: NavigationState, reducedMotion: Boolean): Pair<CameraCommand, CameraAnimation>? {
        val target = target(state) ?: return null
        return CameraCommand.FlyTo(CameraState(target, zoom)) to CameraAnimation.forMotion(reducedMotion)
    }

    companion object {
        /**
         * Sur le tracé : la projection (stable, sans tremblement du GPS). Hors tracé : la position
         * brute — montrer la personne sur l'itinéraire alors qu'elle n'y est pas serait faux.
         */
        fun target(state: NavigationState): GeoPoint? = when (state.status) {
            TrackStatus.ON_ROUTE, TrackStatus.DRIFTING -> state.match?.point ?: state.lastFixPoint
            else -> state.lastFixPoint
        }
    }
}

/** Données pour un futur guidage, tirées UNIQUEMENT de la géométrie du tracé. */
object RouteGuidance {
    /** Changement de direction notable devant soi. Aucun nom de rue ni consigne inventés. */
    data class Turn(val distanceM: Double, val point: GeoPoint, val angleDeg: Double) {
        val left: Boolean get() = angleDeg < 0
    }

    /**
     * Points réels du tracé de `fromM` à `fromM + aheadM`, sans franchir la fin du tronçon : au-delà,
     * le tronçon suivant n'est pas relié et n'est pas joint.
     */
    fun ahead(index: RouteIndex, fromM: Double, aheadM: Double): List<GeoPoint> {
        val leg = index.legAt(fromM) ?: return emptyList()
        val end = minOf(fromM + aheadM, leg.endM)
        val out = mutableListOf<GeoPoint>()
        index.pointAt(fromM)?.let { out += it.point }
        for (k in leg.points.indices) {
            val d = leg.startM + leg.cumulative[k]
            if (d > fromM && d < end) out += leg.points[k]
        }
        index.pointAt(end)?.let { if (it.leg == leg.index) out += it.point }
        return out
    }

    /**
     * Virages devant soi : cap mesuré sur `baseM` mètres avant et après chaque point, pour ignorer
     * les zigzags de numérisation. Angle signé (négatif = gauche).
     */
    fun turns(index: RouteIndex, fromM: Double, aheadM: Double, minAngleDeg: Double = 40.0, baseM: Double = 20.0, stepM: Double = 10.0): List<Turn> {
        val leg = index.legAt(fromM) ?: return emptyList()
        val end = minOf(fromM + aheadM, leg.endM - baseM)
        val found = mutableListOf<Turn>()
        var d = maxOf(fromM, leg.startM + baseM)
        while (d <= end) {
            val before = index.pointAt(d - baseM); val here = index.pointAt(d); val after = index.pointAt(d + baseM)
            if (before != null && here != null && after != null && before.leg == leg.index && after.leg == leg.index) {
                val a = RouteNavigator.bearing(before.point, here.point)
                val b = RouteNavigator.bearing(here.point, after.point)
                val delta = ((b - a + 540) % 360) - 180
                if (abs(delta) >= minAngleDeg) {
                    val last = found.lastOrNull()
                    if (last != null && d - last.distanceM < 2 * baseM) { if (abs(delta) > abs(last.angleDeg)) found[found.lastIndex] = Turn(d, here.point, delta) }
                    else found += Turn(d, here.point, delta)
                }
            }
            d += stepM
        }
        return found
    }

    /** Dénivelé restant jusqu'à l'arrivée, ou `null` si le relief manque sur un tronçon (jamais deviné). */
    fun remainingClimb(profile: RouteProfile, fromM: Double): Double? {
        if (profile.legs.any { it.samples.isEmpty() }) return null
        var climb = 0.0
        profile.legs.forEach { leg ->
            val z = leg.samples.filter { it.distanceM >= fromM }.map { it.elevationM }
            if (z.size >= 2) climb += RouteProfile.hysteresis(z).first
        }
        return climb
    }
}

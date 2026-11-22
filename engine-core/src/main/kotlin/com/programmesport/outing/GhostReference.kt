package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RouteShape
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import kotlin.math.abs

/**
 * Mode fantôme : construit la référence ([GhostSample]) d'une sortie déjà enregistrée, et la ligne à tracer
 * pour la refaire. Pur calcul en mémoire : rien n'est écrit, rien ne sort de l'appareil.
 *
 * Le temps de la référence est le temps ACTIF : on ne compte que l'écart entre deux points consécutifs
 * d'un même tronçon tracé. Une pause, une interruption ou un trou de signal (qui coupent le tronçon,
 * comme dans le comptage de l'enregistreur) ne comptent donc pas, exactement comme le temps actif de la sortie en cours.
 */
object GhostReference {
    /** Une référence prête à servir : échantillons horodatés (temps actif), tronçons à tracer, totaux. */
    class Built(
        val samples: List<GhostSample>,
        val legs: List<List<GeoPoint>>,
        val distanceM: Double,
        val activeMs: Long,
    ) {
        fun race(): GhostRace = GhostRace(samples)
        override fun toString() = "GhostReference.Built(samples=${samples.size}, activeMs=$activeMs, trace=<masquée>)"
    }

    /** Distance minimale entre deux points gardés pour la ligne à suivre (la référence, elle, reste complète). */
    private const val ROUTE_STEP_M = 8.0
    private const val ROUTE_MAX_POINTS = 5000

    /** Null si la trace n'a pas deux points horodatés qui avancent dans le temps. */
    fun build(samples: List<GpsSample>, marks: List<OutingMark>): Built? {
        val legs = MeasuredTrace.movementLegs(samples, marks)
        val ghost = ArrayList<GhostSample>()
        val drawn = ArrayList<List<GeoPoint>>()
        var elapsed = 0L
        var distance = 0.0
        for (leg in legs) {
            // Même règle que l'enregistreur : seul un point ACCEPTED compte, depuis l'ancre de mouvement.
            // Un point STILL (à l'arrêt) ne fait avancer ni le temps ni la distance.
            val anchor = MovementAnchor()
            val points = ArrayList<GeoPoint>()
            for (s in leg) {
                val point = GeoPoint(s.lat, s.lon, s.elevationM).let { if (it.valid()) it else GeoPoint(s.lat, s.lon, null) }
                if (!point.valid()) continue
                val from = anchor.advance(s)
                if (from == null) {
                    // Premier point d'un tronçon, ou point à l'arrêt : la position reste sur la ligne, pas dans le temps.
                    if (s.use == SampleUse.ACCEPTED || points.isEmpty()) points += point
                    if (points.size == 1 && ghost.isEmpty()) ghost += GhostSample(0L, point)
                    else if (points.size == 1) ghost += GhostSample(elapsed + 1L, point).also { elapsed += 1L } // reprise : 1 ms pour rester strictement croissant
                    continue
                }
                val dt = s.timeMs - from.timeMs
                if (dt <= 0) continue // temps qui n'avance pas : le point est ignoré, jamais corrigé
                elapsed += dt
                distance += RouteMath.distance(GeoPoint(from.lat, from.lon), GeoPoint(s.lat, s.lon))
                points += point
                ghost += GhostSample(elapsed, point)
            }
            if (points.size >= 2) drawn += points
        }
        if (ghost.size < 2 || drawn.isEmpty()) return null
        return Built(ghost, drawn, distance, elapsed)
    }

    /** La ligne à suivre, importée comme tracé : points éclaircis, tronçons conservés, jamais plus de 5 000 points. */
    fun route(
        id: String,
        name: String,
        built: Built,
        mode: RunMode,
        travel: TravelMode,
        computedAt: Long,
    ): RunningRoute? {
        val thinned = built.legs.map { thin(it) }.filter { it.size >= 2 }
        if (thinned.isEmpty()) return null
        val capped = capped(thinned)
        val points = capped.flatten()
        var length = 0.0
        capped.forEach { seg -> seg.zipWithNext { a, b -> length += RouteMath.distance(a, b) } }
        if (points.size < 2 || length < 1.0) return null
        val route = RunningRoute(
            id = id, name = name, origin = points.first(), points = points, distanceM = length,
            requestedDistanceM = null, durationEstimateSeconds = (built.activeMs / 1000).toInt().takeIf { it > 0 },
            mode = mode, source = "Ta sortie enregistrée", computedAt = computedAt,
            notes = listOf("Refaire avec le fantôme : ta sortie précédente court devant toi, sur ce tracé."),
            segments = capped, imported = true, closed = false, travel = travel,
            shape = RouteShape.POINT_TO_POINT,
        )
        return route.takeIf { RouteMath.valid(it) }
    }

    private fun thin(points: List<GeoPoint>): List<GeoPoint> {
        if (points.size <= 2) return points
        val kept = ArrayList<GeoPoint>()
        kept += points.first()
        for (i in 1 until points.lastIndex) {
            if (RouteMath.distance(kept.last(), points[i]) >= ROUTE_STEP_M) kept += points[i]
        }
        kept += points.last()
        return kept
    }

    private fun capped(legs: List<List<GeoPoint>>): List<List<GeoPoint>> {
        val total = legs.sumOf { it.size }
        if (total <= ROUTE_MAX_POINTS) return legs
        val stride = (total + ROUTE_MAX_POINTS - 1) / ROUTE_MAX_POINTS
        return legs.map { leg ->
            val out = leg.filterIndexed { i, _ -> i % stride == 0 }.toMutableList()
            if (out.last() != leg.last()) out += leg.last()
            out
        }.filter { it.size >= 2 }
    }

    /** « Fantôme : +12 s » (en avance) ou « Fantôme : −12 s » (en retard) ; au-delà d'une minute, « +1 min 05 s ». */
    fun deltaLabel(deltaSeconds: Long): String {
        val sign = when {
            deltaSeconds > 0 -> "+"
            deltaSeconds < 0 -> "−"
            else -> ""
        }
        val a = abs(deltaSeconds)
        val body = if (a >= 60) "${a / 60} min ${"%02d".format(a % 60)} s" else "$a s"
        return "Fantôme : $sign$body"
    }
}

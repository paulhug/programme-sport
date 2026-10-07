package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute

/**
 * Profil altimétrique par tronçon, aligné sur la distance de [RouteIndex].
 *
 * Source des altitudes, dans l'ordre : `elevationSegments[i]` (relief échantillonné par tronçon),
 * puis `elevationProfile` si l'itinéraire n'a qu'un tronçon, puis les altitudes portées par les
 * points eux-mêmes. Un tronçon sans relief reste SANS relief : pas de zéro, pas d'interpolation
 * avec le voisin. D+ et D- suivent l'hystérésis de 3 m de `RouteMath.ascent` (vérifié par test).
 */
class RouteProfile(val index: RouteIndex) {
    data class Sample(val leg: Int, val distanceM: Double, val elevationM: Double, val point: GeoPoint)

    data class LegProfile(val leg: Int, val samples: List<Sample>) {
        val available get() = samples.size >= 2
    }

    data class Stats(
        val lengthM: Double,
        /** Null si au moins un tronçon n'a pas de relief : un total partiel ne se présente pas comme complet. */
        val ascentM: Double?,
        val descentM: Double?,
        val minElevationM: Double?,
        val maxElevationM: Double?,
        val legsWithoutRelief: List<Int>,
        /** Somme sur les seuls tronçons qui ont un relief, avec la liste de ceux qui en manquent. */
        val partialAscentM: Double?,
    )

    val legs: List<LegProfile> = index.legs.map { leg ->
        val route = index.route
        val source: List<GeoPoint> = route.elevationSegments.getOrNull(leg.index)?.takeIf { it.isNotEmpty() }
            ?: route.elevationProfile.takeIf { index.legs.size == 1 && it.isNotEmpty() }
            ?: leg.points.takeIf { pts -> pts.all { it.elevation != null } }
            ?: emptyList()
        val samples = source.filter { it.elevation != null }.mapNotNull { p ->
            // Les échantillons sont des points de la géométrie : on retrouve leur distance le long du tronçon.
            val pos = index.locate(p, 30.0)?.takeIf { it.leg == leg.index } ?: return@mapNotNull null
            Sample(leg.index, pos.distanceM, p.elevation!!, p)
        }.sortedBy { it.distanceM }
        LegProfile(leg.index, samples)
    }

    val stats: Stats by lazy {
        val missing = legs.filter { !it.available }.map { it.leg }
        val ascents = legs.filter { it.available }.map { hysteresis(it.samples.map { s -> s.elevationM }) }
        val elevations = legs.flatMap { it.samples.map { s -> s.elevationM } }
        Stats(
            lengthM = index.lengthM,
            ascentM = if (missing.isEmpty() && ascents.isNotEmpty()) ascents.sumOf { it.first } else null,
            descentM = if (missing.isEmpty() && ascents.isNotEmpty()) ascents.sumOf { it.second } else null,
            minElevationM = elevations.minOrNull(),
            maxElevationM = elevations.maxOrNull(),
            legsWithoutRelief = missing,
            partialAscentM = ascents.takeIf { it.isNotEmpty() }?.sumOf { it.first },
        )
    }

    /** Altitude à une distance donnée, interpolée entre deux échantillons DU MÊME tronçon ; sinon null. */
    fun elevationAt(distanceM: Double): Double? {
        val pos = index.pointAt(distanceM) ?: return null
        val samples = legs[pos.leg].samples
        if (samples.size < 2) return null
        if (distanceM < samples.first().distanceM - 1e-6 || distanceM > samples.last().distanceM + 1e-6) return null
        val k = samples.indexOfFirst { it.distanceM >= distanceM }.coerceAtLeast(1)
        val a = samples[k - 1]; val b = samples[k]
        val span = b.distanceM - a.distanceM
        return if (span <= 0) a.elevationM else a.elevationM + (b.elevationM - a.elevationM) * (distanceM - a.distanceM) / span
    }

    companion object {
        const val HYSTERESIS_M = 3.0

        /** (D+, D-) avec la même hystérésis que `RouteMath.ascent`. */
        fun hysteresis(z: List<Double>): Pair<Double, Double> {
            if (z.size < 2) return 0.0 to 0.0
            var anchor = z.first(); var up = 0.0; var down = 0.0
            z.drop(1).forEach { v ->
                if (v - anchor >= HYSTERESIS_M) { up += v - anchor; anchor = v }
                else if (anchor - v >= HYSTERESIS_M) { down += anchor - v; anchor = v }
            }
            return up to down
        }
    }
}

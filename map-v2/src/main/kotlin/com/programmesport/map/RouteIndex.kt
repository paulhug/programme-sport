package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Index d'un itinéraire pour synchroniser carte et profil (contrat docs/contracts/MAP-V2.md).
 *
 * Il travaille sur la géométrie RÉELLE, tronçon par tronçon (`RunningRoute.segments`), sans jamais
 * relier deux tronçons ni interpoler une altitude d'un tronçon à l'autre (règle de `Routes.kt`).
 * Distances : la même formule de haversine que `RouteMath.distance` (vérifié par test).
 */
class RouteIndex(val route: RunningRoute) {
    data class Leg(val index: Int, val points: List<GeoPoint>, val cumulative: DoubleArray, val startM: Double) {
        val lengthM: Double get() = cumulative.last()
        val endM: Double get() = startM + lengthM
    }

    /** Position sur l'itinéraire : tronçon, distance depuis le départ, point exact sur la géométrie. */
    data class RoutePosition(val leg: Int, val distanceM: Double, val point: GeoPoint, val offsetM: Double)

    val legs: List<Leg>
    val lengthM: Double
    private val grid = HashMap<Long, MutableList<Pair<Int, Int>>>()
    private val cellDeg: Double

    init {
        val segments = route.segments.ifEmpty { listOf(route.points) }
        var offset = 0.0
        legs = segments.mapIndexed { i, pts ->
            val cum = DoubleArray(pts.size)
            for (k in 1 until pts.size) cum[k] = cum[k - 1] + haversine(pts[k - 1], pts[k])
            Leg(i, pts, cum, offset).also { offset += it.lengthM }
        }
        lengthM = offset
        // Grille d'environ 150 m pour retrouver les segments proches d'un toucher sans tout parcourir.
        cellDeg = 150.0 / 111_320.0
        legs.forEach { leg ->
            for (k in 0 until leg.points.size - 1) {
                val a = leg.points[k]; val b = leg.points[k + 1]
                val x0 = floor(minOf(a.lon, b.lon) / cellDeg).toLong(); val x1 = floor(maxOf(a.lon, b.lon) / cellDeg).toLong()
                val y0 = floor(minOf(a.lat, b.lat) / cellDeg).toLong(); val y1 = floor(maxOf(a.lat, b.lat) / cellDeg).toLong()
                for (x in x0..x1) for (y in y0..y1) grid.getOrPut(key(x, y)) { mutableListOf() } += leg.index to k
            }
        }
    }

    /** Profil → carte : le point à une distance donnée depuis le départ (interpolé DANS un tronçon). */
    fun pointAt(distanceM: Double): RoutePosition? {
        if (legs.isEmpty() || distanceM < 0 || distanceM > lengthM + 1e-6) return null
        val leg = legs.firstOrNull { distanceM <= it.endM + 1e-9 } ?: legs.last()
        val local = (distanceM - leg.startM).coerceIn(0.0, leg.lengthM)
        val k = upperIndex(leg.cumulative, local)
        if (k == 0) return RoutePosition(leg.index, leg.startM, leg.points[0], 0.0)
        val a = leg.points[k - 1]; val b = leg.points[k]
        val span = leg.cumulative[k] - leg.cumulative[k - 1]
        val f = if (span <= 0) 0.0 else (local - leg.cumulative[k - 1]) / span
        return RoutePosition(leg.index, distanceM, GeoPoint(a.lat + (b.lat - a.lat) * f, a.lon + (b.lon - a.lon) * f), 0.0)
    }

    /**
     * Carte → profil : projection d'un toucher sur l'itinéraire. Rien au-delà de `toleranceM` : un
     * toucher dans un champ voisin ne choisit pas « le point le plus proche quand même ».
     *
     * Un itinéraire peut repasser au même endroit (boucle, aller-retour, trek qui revient à son
     * village de départ). Dans ce cas plusieurs positions sont également justes : [locateAll] les
     * rend toutes, et `near` (distance actuelle du curseur du profil) choisit la plus proche de la
     * lecture en cours. Sans indice, la première dans l'ordre du parcours.
     */
    fun locate(at: GeoPoint, toleranceM: Double, near: Double? = null): RoutePosition? {
        val all = locateAll(at, toleranceM)
        if (all.isEmpty()) return null
        return if (near != null) all.minBy { abs(it.distanceM - near) } else all.first()
    }

    /** Toutes les positions distinctes de l'itinéraire à portée du toucher, dans l'ordre du parcours. */
    fun locateAll(at: GeoPoint, toleranceM: Double): List<RoutePosition> {
        val hits = hits(at, toleranceM)
        if (hits.isEmpty()) return emptyList()
        val best = hits.minOf { it.offsetM }
        // Passages distincts : on regroupe les segments voisins d'un même passage (< 2 × tolérance le long du parcours)
        // et on garde, dans chaque passage, la projection la plus proche ; on écarte les passages nettement plus loin.
        return passes(hits.filter { it.offsetM <= best + maxOf(3.0, toleranceM * 0.25) }, toleranceM)
    }

    /**
     * Toutes les projections à portée, une par segment du tracé, triées le long du parcours, SANS
     * regroupement ni filtre relatif. Un moteur de navigation choisit par continuité (là où la
     * personne était) : regrouper par distance fusionnerait l'aller et le retour près d'un demi-tour.
     */
    fun candidates(at: GeoPoint, toleranceM: Double): List<RoutePosition> = hits(at, toleranceM).sortedBy { it.distanceM }

    private fun hits(at: GeoPoint, toleranceM: Double): List<RoutePosition> {
        val cx = floor(at.lon / cellDeg).toLong(); val cy = floor(at.lat / cellDeg).toLong()
        val reach = (toleranceM / 150.0).toLong() + 1
        val hits = mutableListOf<RoutePosition>()
        val seen = HashSet<Pair<Int, Int>>()
        for (x in cx - reach..cx + reach) for (y in cy - reach..cy + reach) {
            grid[key(x, y)]?.forEach { seg ->
                if (!seen.add(seg)) return@forEach
                val leg = legs[seg.first]; val k = seg.second
                val (f, offset) = project(at, leg.points[k], leg.points[k + 1])
                if (offset <= toleranceM) {
                    val a = leg.points[k]; val b = leg.points[k + 1]
                    val along = leg.cumulative[k] + (leg.cumulative[k + 1] - leg.cumulative[k]) * f
                    hits += RoutePosition(leg.index, leg.startM + along, GeoPoint(a.lat + (b.lat - a.lat) * f, a.lon + (b.lon - a.lon) * f), offset)
                }
            }
        }
        return hits
    }

    private fun passes(hits: List<RoutePosition>, toleranceM: Double): List<RoutePosition> {
        val passes = mutableListOf<RoutePosition>()
        hits.sortedBy { it.distanceM }.forEach { h ->
            val last = passes.lastOrNull()
            if (last != null && h.distanceM - last.distanceM < 2 * toleranceM) { if (h.offsetM < last.offsetM) passes[passes.lastIndex] = h }
            else passes += h
        }
        return passes
    }

    /** Projection exacte sur toute la géométrie (sans grille) : la plus proche, quelle que soit la distance. */
    fun nearest(at: GeoPoint): RoutePosition? {
        var best: RoutePosition? = null
        legs.forEach { leg ->
            if (leg.points.size == 1) {
                val d = haversine(at, leg.points[0])
                if (best == null || d < best!!.offsetM) best = RoutePosition(leg.index, leg.startM, leg.points[0], d)
            }
            for (k in 0 until leg.points.size - 1) {
                val (f, offset) = project(at, leg.points[k], leg.points[k + 1])
                if (best == null || offset < best!!.offsetM) {
                    val a = leg.points[k]; val b = leg.points[k + 1]
                    val along = leg.cumulative[k] + (leg.cumulative[k + 1] - leg.cumulative[k]) * f
                    best = RoutePosition(leg.index, leg.startM + along, GeoPoint(a.lat + (b.lat - a.lat) * f, a.lon + (b.lon - a.lon) * f), offset)
                }
            }
        }
        return best
    }

    /** Tronçon contenant une distance depuis le départ (le dernier en cas d'égalité de bornes : jamais entre deux). */
    fun legAt(distanceM: Double): Leg? = legs.firstOrNull { distanceM <= it.endM + 1e-9 } ?: legs.lastOrNull()

    private fun key(x: Long, y: Long) = (x shl 32) xor (y and 0xffffffffL)

    /** Projection locale équirectangulaire (précise à mieux que 0,1 % sur quelques centaines de mètres). */
    private fun project(p: GeoPoint, a: GeoPoint, b: GeoPoint): Pair<Double, Double> {
        val k = cos(p.lat * PI / 180) * EARTH_M * PI / 180
        val m = EARTH_M * PI / 180
        val ax = (a.lon - p.lon) * k; val ay = (a.lat - p.lat) * m
        val bx = (b.lon - p.lon) * k; val by = (b.lat - p.lat) * m
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
        val qx = ax + t * dx; val qy = ay + t * dy
        return t to sqrt(qx * qx + qy * qy)
    }

    companion object {
        /** Rayon terrestre de `RouteMath.EARTH_M`. */
        const val EARTH_M = 6371008.8

        fun haversine(a: GeoPoint, b: GeoPoint): Double {
            val dLat = Math.toRadians(b.lat - a.lat)
            val dLon = Math.toRadians(b.lon - a.lon)
            val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
            return 2 * EARTH_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
        }

        /** Premier indice dont la distance cumulée est ≥ `value` (recherche dichotomique). */
        internal fun upperIndex(c: DoubleArray, value: Double): Int {
            var lo = 0; var hi = c.size - 1
            while (lo < hi) { val mid = (lo + hi) ushr 1; if (c[mid] < value) lo = mid + 1 else hi = mid }
            return lo
        }
    }
}

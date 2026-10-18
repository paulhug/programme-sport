package com.programmesport.offline

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute
import kotlin.math.cos

/**
 * Couverture d'un itinéraire par une ou plusieurs archives PMTiles À UN ZOOM DONNÉ : chaque point échantillonné (tous les `stepM`)
 * et un couloir de ±`marginM` autour doivent tomber dans des tuiles présentes. ±180° : les colonnes de tuiles bouclent (modulo 2^z).
 */
object TileCoverage {
    data class Result(val zoom: Int, val requiredTiles: Int, val missingTiles: List<Triple<Int, Int, Int>>, val coveredFraction: Double, val noticeFr: String)

    fun check(route: RunningRoute, archives: List<PmTiles>, zoom: Int, marginM: Double = 300.0, stepM: Double = 50.0): Result {
        val req = LinkedHashSet<Pair<Int, Int>>()
        val segs = route.segments.ifEmpty { listOf(route.points) }
        fun addAround(p: GeoPoint) {
            val dLat = marginM / 111_195.0; val dLon = marginM / (111_195.0 * cos(Math.toRadians(p.lat)).coerceAtLeast(0.05))
            for (la in listOf(p.lat - dLat, p.lat, p.lat + dLat)) for (lo in listOf(p.lon - dLon, p.lon, p.lon + dLon)) req += PmTiles.lonLatToTile(wrap(lo), la, zoom)
        }
        segs.forEach { s -> s.zipWithNext().forEach { (a, b) ->
            val dl = com.programmesport.map.GeoWrap.deltaLon(a.lon, b.lon)
            val dist = com.programmesport.RouteMath.distance(a, b); val n = maxOf(1, (dist / stepM).toInt())
            for (k in 0..n) { val f = k.toDouble() / n; addAround(GeoPoint(a.lat + (b.lat - a.lat) * f, wrap(a.lon + dl * f))) }
        }; if (s.size == 1) addAround(s[0]) }
        val missing = req.filter { (x, y) -> archives.none { it.header.minZoom <= zoom && zoom <= it.header.maxZoom && it.has(zoom, x, y) } }.map { Triple(zoom, it.first, it.second) }
        val frac = if (req.isEmpty()) 0.0 else 1.0 - missing.size.toDouble() / req.size
        val notice = when {
            req.isEmpty() -> "Itinéraire vide."
            missing.isEmpty() -> "Carte hors ligne complète au zoom $zoom le long de l'itinéraire."
            else -> "Carte hors ligne incomplète au zoom $zoom : ${missing.size} tuile(s) manquante(s) sur ${req.size}."
        }
        return Result(zoom, req.size, missing, frac, notice)
    }
    private fun wrap(lon: Double): Double { var l = lon; while (l > 180) l -= 360; while (l < -180) l += 360; return l }
}

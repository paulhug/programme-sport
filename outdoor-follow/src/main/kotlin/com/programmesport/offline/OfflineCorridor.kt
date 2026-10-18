package com.programmesport.offline

import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import com.programmesport.OfflineMapGeometry
import com.programmesport.RouteMath
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.RunMode

/**
 * Découpe d'un long tracé en plusieurs emprises hors ligne, chacune acceptée par
 * `OfflineMapGeometry.areas` (même marge, même plafond de 500 km²) : aucune règle de taille réinventée.
 * Une arête qui franchit ±180° devient plusieurs `MapBounds`, une de chaque côté. Aucune emprise mondiale.
 * Le téléchargement et le stockage restent à `OfflineMapService` (Work).
 */
object OfflineCorridor {
    data class Part(val bounds: MapBounds, val fromPoint: Int, val toPoint: Int)
    data class Plan(val parts: List<Part>, val uncrossableEdges: List<Int>)

    private fun sub(points: List<GeoPoint>) = RunningRoute("corridor", "corridor", points.first(), points,
        points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }.coerceAtLeast(1.0), null, null,
        mode = RunMode.EASY, computedAt = 0, travel = TravelMode.WALK, imported = true)

    private fun cover(points: List<GeoPoint>, marginM: Int): List<MapBounds>? =
        if (points.size < 2) null else runCatching { OfflineMapGeometry.areas(sub(points), marginM) }.getOrNull()

    private fun crosses(a: GeoPoint, b: GeoPoint) = kotlin.math.abs(b.lon - a.lon) > 180.0

    fun plan(route: RunningRoute, marginM: Int): Plan {
        val pts = route.points
        require(pts.size >= 2)
        val parts = mutableListOf<Part>(); val uncrossable = mutableListOf<Int>()
        var start = 0
        while (start < pts.size - 1) {
            if (crosses(pts[start], pts[start + 1])) {
                val boxes = cover(pts.subList(start, start + 2), marginM)
                    ?: throw IllegalArgumentException("Arête trop longue pour un paquet (point $start)")
                boxes.forEach { parts += Part(it, start, start + 1) }
                start++
                continue
            }
            var limit = start + 1
            while (limit + 1 < pts.size && !crosses(pts[limit], pts[limit + 1])) limit++
            var good = start + 1
            if (cover(pts.subList(start, good + 1), marginM) == null) throw IllegalArgumentException("Arête trop longue pour un paquet (point $start)")
            var step = 1
            while (good + step <= limit && cover(pts.subList(start, good + step + 1), marginM) != null) { good += step; step *= 2 }
            var lo = good; var hi = minOf(good + step, limit + 1)
            while (hi - lo > 1) { val mid = (lo + hi) / 2; if (cover(pts.subList(start, mid + 1), marginM) != null) lo = mid else hi = mid }
            good = lo
            cover(pts.subList(start, good + 1), marginM)!!.forEach { parts += Part(it, start, good) }
            start = good
        }
        return Plan(parts, uncrossable)
    }

    /** Part des points du tracé contenus dans au moins une emprise (contrôle indépendant du découpage). */
    fun coveredFraction(route: RunningRoute, boxes: List<MapBounds>): Double =
        route.points.count { p -> boxes.any { b -> p.lat in b.south..b.north && p.lon in b.west..b.east } }.toDouble() / route.points.size

    /** Mise à jour après édition : paquets encore utiles, paquets devenus inutiles, nouveaux paquets SEULEMENT pour les portions non couvertes. */
    data class Update(val keep: List<MapBounds>, val obsolete: List<MapBounds>, val added: Plan, val uncoveredPoints: Int)

    fun update(route: RunningRoute, existing: List<MapBounds>, marginM: Int): Update {
        val pts = route.points
        fun inside(p: GeoPoint, b: MapBounds, marginM: Int): Boolean {
            // Même convention que OfflineMapGeometry.area (Work) : 111 000 m/degré, cosinus plancher 0,05 ; tolérance 1e-9 °.
            val dLat = marginM / 111_000.0; val dLon = dLat / Math.cos(Math.toRadians(kotlin.math.abs(p.lat))).coerceAtLeast(.05); val e = 1e-9
            return p.lat - dLat >= b.south - e && p.lat + dLat <= b.north + e && p.lon - dLon >= b.west - e && p.lon + dLon <= b.east + e
        }
        fun coveredPoint(p: GeoPoint, boxes: List<MapBounds>, marginM: Int): Boolean {
            val dLat = marginM / 111_000.0
            val dLon = dLat / Math.cos(Math.toRadians(kotlin.math.abs(p.lat))).coerceAtLeast(.05)
            val west = p.lon - dLon; val east = p.lon + dLon
            if (west >= -180.0 && east <= 180.0) return boxes.any { inside(p, it, marginM) }
            val e = 1e-9
            val south = p.lat - dLat; val north = p.lat + dLat
            fun piece(w: Double, ea: Double) = boxes.any { b ->
                south >= b.south - e && north <= b.north + e && w >= b.west - e && ea <= b.east + e
            }
            val pieces = mutableListOf<Pair<Double, Double>>()
            if (west < -180.0) {
                pieces += -180.0 to minOf(east, 180.0)
                pieces += (180.0 - (-180.0 - west)) to 180.0
            }
            if (east > 180.0) {
                pieces += maxOf(west, -180.0) to 180.0
                pieces += -180.0 to (-180.0 + (east - 180.0))
            }
            return pieces.isNotEmpty() && pieces.all { (w, ea) -> w < ea && piece(w, ea) }
        }
        fun spills(p: GeoPoint): Boolean {
            val dLon = marginM / 111_000.0 / Math.cos(Math.toRadians(kotlin.math.abs(p.lat))).coerceAtLeast(.05)
            return p.lon - dLon < -180.0 || p.lon + dLon > 180.0
        }
        fun edgeCovered(i: Int, boxes: List<MapBounds>): Boolean {
            val a = pts[i]; val b = pts[i + 1]
            if (!crosses(a, b)) {
                if (boxes.any { box -> inside(a, box, marginM) && inside(b, box, marginM) }) return true
                // La marge d'un point près de ±180° se coupe en deux. L'arête, elle, ne franchit pas.
                return (spills(a) || spills(b)) && coveredPoint(a, boxes, marginM) && coveredPoint(b, boxes, marginM)
            }
            val needed = cover(pts.subList(i, i + 2), marginM) ?: return false
            return needed.all { n -> boxes.any { it.contains(n) } }
        }
        val covered = BooleanArray(pts.size) { i -> coveredPoint(pts[i], existing, marginM) }
        val edgeOk = BooleanArray(maxOf(pts.size - 1, 0)) { i -> edgeCovered(i, existing) }
        val parts = mutableListOf<Part>(); val unc = mutableListOf<Int>()
        var i = 0
        while (i < edgeOk.size) {
            if (edgeOk[i]) { i++; continue }
            var j = i; while (j < edgeOk.size && !edgeOk[j]) j++
            val sub = pts.subList(i, j + 1)
            if (sub.size >= 2) { val pl = plan(sub(sub), marginM)
                parts += pl.parts.map { it.copy(fromPoint = it.fromPoint + i, toPoint = it.toPoint + i) }; unc += pl.uncrossableEdges.map { it + i } }
            i = j
        }
        val keep = existing.filter { b ->
            val rest = existing.filter { it !== b }
            val pointNeeds = pts.any { p -> coveredPoint(p, existing, marginM) && !coveredPoint(p, rest, marginM) }
            val edgeNeeds = (0 until pts.lastIndex).any { i -> crosses(pts[i], pts[i + 1]) && edgeCovered(i, existing) && !edgeCovered(i, rest) }
            pointNeeds || edgeNeeds
        }
        return Update(keep, existing - keep.toSet(), Plan(parts, unc), covered.count { !it })
    }
}

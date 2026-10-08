package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.OfflineMapFeature
import com.programmesport.OfflineMapLayer
import com.programmesport.RunningRoute
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos

/**
 * Simplification DE RENDU (Douglas–Peucker en mètres, tolérance liée au zoom). Les extrémités de
 * tronçon, les étapes et les extrêmes d'altitude sont conservés ; la géométrie source, les calculs
 * et les tables exactes n'utilisent jamais le résultat (directive V2 §17).
 */
object RenderSimplifier {
    fun simplify(points: List<GeoPoint>, toleranceM: Double, keep: Set<Int> = emptySet()): List<GeoPoint> {
        if (points.size <= 2 || toleranceM <= 0) return points
        val lat0 = points.sumOf { it.lat } / points.size
        val kx = cos(lat0 * PI / 180) * RouteIndex.EARTH_M * PI / 180
        val ky = RouteIndex.EARTH_M * PI / 180
        val lons = GeoWrap.unwrapped(points) // continu à travers l'antiméridien
        val xs = DoubleArray(points.size) { lons[it] * kx }
        val ys = DoubleArray(points.size) { points[it].lat * ky }
        val mark = BooleanArray(points.size)
        mark[0] = true; mark[points.lastIndex] = true
        keep.filter { it in points.indices }.forEach { mark[it] = true }
        // Extrêmes d'altitude : un sommet ou un col ne disparaît pas du tracé simplifié.
        points.withIndex().filter { it.value.elevation != null }.let { e ->
            e.maxByOrNull { it.value.elevation!! }?.let { mark[it.index] = true }
            e.minByOrNull { it.value.elevation!! }?.let { mark[it.index] = true }
        }
        val anchors = mark.indices.filter { mark[it] }
        val stack = ArrayDeque<Pair<Int, Int>>()
        anchors.zipWithNext().forEach { stack.add(it) }
        val tol2 = toleranceM * toleranceM
        while (stack.isNotEmpty()) {
            val (a, b) = stack.removeLast()
            if (b - a < 2) continue
            var worst = -1; var worstD = -1.0
            val dx = xs[b] - xs[a]; val dy = ys[b] - ys[a]; val len2 = dx * dx + dy * dy
            for (i in a + 1 until b) {
                val t = if (len2 == 0.0) 0.0 else (((xs[i] - xs[a]) * dx + (ys[i] - ys[a]) * dy) / len2).coerceIn(0.0, 1.0)
                val ex = xs[a] + t * dx - xs[i]; val ey = ys[a] + t * dy - ys[i]
                val d = ex * ex + ey * ey
                if (d > worstD) { worstD = d; worst = i }
            }
            if (worstD > tol2) { mark[worst] = true; stack.add(a to worst); stack.add(worst to b) }
        }
        return points.filterIndexed { i, _ -> mark[i] }
    }

    /** Tolérance de 0,5 pixel logique au zoom courant. */
    fun toleranceFor(zoom: Double, lat: Double, tileSize: Double = 512.0) = 0.5 * CameraPlanner.metersPerPixel(zoom, lat, tileSize)
}

/**
 * GeoJSON des couches d'itinéraire, compatible avec les sources de `MapLibreRouteRenderer` de Work
 * (`route`, `alternatives`, `waypoints`) et enrichi de propriétés : index du tronçon, rôle de l'étape.
 * Chaque LineString est un tronçon source ; deux tronçons ne sont jamais reliés.
 */
object RouteGeoJson {
    enum class WaypointRole(val code: String, val labelFr: String) { START("start", "Départ"), STAGE("stage", "Étape"), FINISH("finish", "Arrivée") }

    fun legs(route: RunningRoute, simplifyToleranceM: Double = 0.0): String {
        val segments = route.segments.ifEmpty { listOf(route.points) }
        val features = segments.mapIndexedNotNull { i, seg ->
            if (seg.size < 2) return@mapIndexedNotNull null
            val pts = if (simplifyToleranceM > 0) RenderSimplifier.simplify(seg, simplifyToleranceM) else seg
            """{"type":"Feature","properties":{"leg":$i},"geometry":{"type":"LineString","coordinates":[${pts.joinToString(",") { c(it) }}]}}"""
        }
        return """{"type":"FeatureCollection","features":[${features.joinToString(",")}]}"""
    }

    /** Étapes ordonnées : départ, étapes intermédiaires, arrivée (la dernière étape d'un trajet A → B). */
    fun waypoints(route: RunningRoute): String {
        val stops = listOf(Triple(route.origin, WaypointRole.START, "Départ")) + route.waypoints.mapIndexed { i, w ->
            Triple(w.point, if (i == route.waypoints.lastIndex && !route.closed) WaypointRole.FINISH else WaypointRole.STAGE, w.label)
        }
        val features = stops.mapIndexed { i, (p, role, label) ->
            """{"type":"Feature","properties":{"order":$i,"role":"${role.code}","label":${quote(label.take(40))}},"geometry":{"type":"Point","coordinates":${c(p)}}}"""
        }
        return """{"type":"FeatureCollection","features":[${features.joinToString(",")}]}"""
    }

    fun point(p: GeoPoint?): String =
        """{"type":"FeatureCollection","features":[${p?.let { """{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":${c(it)}}}""" } ?: ""}]}"""

    internal fun c(p: GeoPoint) = "[" + String.format(Locale.ROOT, "%.6f,%.6f", p.lon, p.lat) + "]"
    internal fun quote(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\""
}

/**
 * Hiérarchie des lieux à étiqueter : sommets et cols, plans d'eau nommés, refuges et sites,
 * hameaux, transports, lieux-dits. Seuls les objets NOMMÉS par la source sont étiquetés ; les
 * intitulés génériques ne sont jamais affichés. Le budget par zoom reprend celui de
 * `OfflineMapDrawing.kt` (4 / 10 / 18 / 28), pour qu'un passage à MapLibre ne change pas la densité.
 */
object PoiHierarchy {
    data class Label(val point: GeoPoint, val text: String, val rank: Int, val layer: OfflineMapLayer)

    private val rankByLayer = mapOf(
        OfflineMapLayer.SUMMIT_POI to 1, OfflineMapLayer.WATER to 2, OfflineMapLayer.HYDRO_POI to 2, OfflineMapLayer.PLACES to 3,
        OfflineMapLayer.SETTLEMENTS to 4, OfflineMapLayer.TRANSPORT to 5, OfflineMapLayer.LOCALITIES to 6,
    )
    private val generic = Regex("(?i)^(aire de|élément naturel|lieu-dit|parking|zone |sans nom|non renseigné)")

    fun budget(zoom: Double) = when {
        zoom < 13.0 -> 4
        zoom < 15.0 -> 10
        zoom < 17.0 -> 18
        else -> 28
    }

    /** Rang minimal affiché par zoom : au large, seuls les sommets, lacs et refuges. */
    fun maxRank(zoom: Double) = when {
        zoom < 12.5 -> 0
        zoom < 13.5 -> 3
        zoom < 15.0 -> 4
        else -> 6
    }

    fun labels(features: List<OfflineMapFeature>, zoom: Double, visible: com.programmesport.MapBounds? = null): List<Label> =
        features.asSequence()
            .mapNotNull { f ->
                val rank = rankByLayer[f.layer] ?: return@mapNotNull null
                val name = f.name?.trim()?.takeIf { it.isNotEmpty() && !generic.containsMatchIn(it) } ?: return@mapNotNull null
                val at = if (f.geometry.contains("Point")) f.paths.firstOrNull()?.firstOrNull() else
                    GeoPoint((f.bounds.south + f.bounds.north) / 2, (f.bounds.west + f.bounds.east) / 2)
                at?.let { Label(it, name.take(32), rank, f.layer) }
            }
            .filter { it.rank <= maxRank(zoom) && (visible == null || visible.contains(it.point)) }
            .distinctBy { it.text.lowercase(Locale.FRENCH) }
            .sortedWith(compareBy<Label> { it.rank }.thenBy { it.text })
            .take(budget(zoom))
            .toList()
}

/** L'itinéraire en phrases : la carte n'est jamais le seul accès à l'information (directive V2 §36). */
object RouteAccessibility {
    fun summary(route: RunningRoute, profile: RouteProfile, stopNames: List<String> = emptyList()): List<String> {
        val km = String.format(Locale.FRANCE, "%.1f", profile.index.lengthM / 1000)
        val stats = profile.stats
        val relief = when {
            stats.ascentM != null -> "dénivelé positif estimé ${stats.ascentM.toInt()} m, négatif ${stats.descentM!!.toInt()} m"
            stats.partialAscentM != null -> "relief indisponible sur ${stats.legsWithoutRelief.size} tronçon(s) ; aucun total de dénivelé n'est donné"
            else -> "relief non disponible"
        }
        val legs = profile.index.legs
        val lines = mutableListOf("${route.name} : $km km en ${legs.size} tronçon${if (legs.size > 1) "s" else ""}, $relief.")
        legs.forEach { leg ->
            val from = stopNames.getOrNull(leg.index); val to = stopNames.getOrNull(leg.index + 1)
            val name = if (from != null && to != null) "$from → $to" else "tronçon ${leg.index + 1}"
            lines += "Tronçon ${leg.index + 1} : $name, ${String.format(Locale.FRANCE, "%.1f", leg.lengthM / 1000)} km" +
                (if (!profile.legs[leg.index].available) ", relief non disponible." else ".")
        }
        return lines
    }

    /** Tolérance d'un toucher : la moitié d'une cible de 48 dp, convertie en mètres au zoom courant. */
    fun touchToleranceM(zoom: Double, lat: Double, tileSize: Double = 512.0) = 24.0 * CameraPlanner.metersPerPixel(zoom, lat, tileSize)
}

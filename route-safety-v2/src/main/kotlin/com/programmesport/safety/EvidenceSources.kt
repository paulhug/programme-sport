package com.programmesport.safety

import com.programmesport.OfflineMapFeature
import com.programmesport.OfflineMapLayer
import com.programmesport.RunningRoute
import com.programmesport.map.RouteIndex
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Lecture des données de voie que Work possède DÉJÀ (aucune requête ici, aucun réseau) :
 * la réponse brute de l'itinéraire IGN ou BRouter, le résumé `RouteTerrain` de `RunningRoute`, et
 * les tronçons BD TOPO des cartes hors ligne. Toutes rendent des intervalles le long de l'itinéraire.
 */
object EvidenceSources {
    /** Tolérance entre la somme des longueurs d'une source et la longueur du tronçon pour la PLACER le long du tracé. */
    const val POSITION_TOLERANCE = 0.03

    data class Placed(val evidence: List<SegmentEvidence>, val positional: Boolean, val elevations: List<Pair<Double, Double>> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    fun norm(s: String): String =
        Normalizer.normalize(s.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[\\s'’-]+"), "_")

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull

    /**
     * Étapes d'une réponse d'itinéraire IGN (portions → steps → attributes) : nature, accès
     * piéton, restriction, position par rapport au sol. `legStartM` décale dans l'itinéraire complet.
     */
    fun ign(text: String, legStartM: Double, legLengthM: Double): Placed {
        require(text.length <= 4_000_000)
        val root = json.parseToJsonElement(text).jsonObject
        val steps = root["portions"]?.jsonArray.orEmpty().flatMap { it.jsonObject["steps"]?.jsonArray.orEmpty() }.map { it.jsonObject }
        var at = 0.0
        val out = mutableListOf<SegmentEvidence>()
        steps.forEach { st ->
            val d = st["distance"]?.jsonPrimitive?.doubleOrNull?.takeIf { it.isFinite() && it >= 0 } ?: 0.0
            val a = st["attributes"]?.jsonObject
            val tags = buildMap {
                a?.str("nature")?.takeIf { it.isNotBlank() }?.let { put("nature", norm(it)) }
                a?.str("acces_pieton")?.takeIf { it.isNotBlank() }?.let { put("acces_pieton", norm(it)) }
                a?.str("nature_de_la_restriction")?.takeIf { it.isNotBlank() }?.let { put("nature_de_la_restriction", norm(it)) }
                a?.str("position_par_rapport_au_sol")?.takeIf { it.isNotBlank() && it != "0" }?.let { put("position_par_rapport_au_sol", it) }
            }
            if (d > 0) out += SegmentEvidence(legStartM + at, legStartM + at + d, EvidenceSource.IGN, tags)
            at += d
        }
        return Placed(out, positional = legLengthM > 0 && abs(at - legLengthM) / legLengthM <= POSITION_TOLERANCE)
    }

    /**
     * Lignes d'une réponse BRouter (`messages`) : tags OSM du chemin et du nœud, altitude, distance.
     * La somme des distances doit retrouver la longueur du tracé pour placer les données.
     */
    fun brouter(text: String, legStartM: Double, legLengthM: Double): Placed {
        require(text.length <= 4_000_000)
        val root = json.parseToJsonElement(text).jsonObject
        val props = root["features"]!!.jsonArray.single().jsonObject["properties"]!!.jsonObject
        val rows = props["messages"]!!.jsonArray
        val head = rows.first().jsonArray.map { it.jsonPrimitive.content }
        val iDist = head.indexOf("Distance"); val iWay = head.indexOf("WayTags"); val iNode = head.indexOf("NodeTags"); val iEle = head.indexOf("Elevation")
        require(iDist >= 0 && iWay >= 0) { "Réponse BRouter sans distances ni tags" }
        var at = 0.0
        val out = mutableListOf<SegmentEvidence>()
        val ele = mutableListOf<Pair<Double, Double>>()
        rows.drop(1).forEach { r ->
            val row = r.jsonArray
            val d = row.getOrNull(iDist)?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0.0
            fun kv(i: Int) = if (i < 0) emptyMap() else row.getOrNull(i)?.jsonPrimitive?.contentOrNull.orEmpty().split(' ').mapNotNull {
                val p = it.split('=', limit = 2); if (p.size == 2 && p[0].isNotBlank()) p[0].take(40) to p[1].take(80) else null
            }.toMap()
            val tags = kv(iWay) + kv(iNode).filterKeys { it in setOf("barrier", "ford", "access", "foot", "bicycle") }.mapKeys { (k, _) -> "node:$k" }
            if (d > 0) out += SegmentEvidence(legStartM + at, legStartM + at + d, EvidenceSource.OSM, tags)
            at += d
            if (iEle >= 0) row.getOrNull(iEle)?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.takeIf { it.isFinite() && it in -500.0..9000.0 }?.let { ele += (legStartM + at) to it }
        }
        return Placed(out, positional = legLengthM > 0 && abs(at - legLengthM) / legLengthM <= POSITION_TOLERANCE, elevations = ele)
    }

    /**
     * Résumé `RouteTerrain` de Work. Il est ordonné mais l'IGN y OMET les étapes sans nature :
     * on ne le place le long du tracé que si sa somme retrouve la longueur ; sinon il ne sert qu'au
     * résumé global (constat transmis à Work : garder chaque étape, même « non renseignée »).
     */
    fun terrain(route: RunningRoute): Placed {
        var at = 0.0
        val out = route.terrain.map { t ->
            val tags = buildMap {
                put(if (route.travel == com.programmesport.TravelMode.BIKE) "highway" else "nature", norm(t.nature))
                t.access?.let { put(if (route.travel == com.programmesport.TravelMode.BIKE) "access" else "acces_pieton", norm(it)) }
                t.surface?.let { put("surface", it) }; t.smoothness?.let { put("smoothness", it) }
                t.hikingGrade?.let { put("sac_scale", it) }; t.mtbGrade?.let { put("mtb:scale", it) }
                t.bridge?.let { put("bridge", it) }; t.ford?.let { put("ford", it) }; t.barrier?.let { put("node:barrier", it) }
            }.filterValues { it != "nature_non_renseignee" }
            SegmentEvidence(at, at + t.distanceM, EvidenceSource.WORK_TERRAIN, tags).also { at += t.distanceM }
        }
        val length = RouteIndex(route).lengthM
        return Placed(out, positional = length > 0 && abs(at - length) / length <= POSITION_TOLERANCE)
    }

    /**
     * Tronçons BD TOPO d'une carte hors ligne : pour un tracé importé ou une portion non renseignée,
     * le tronçon de route le plus proche (≤ `maxOffsetM`) de chaque échantillon donne nature et accès.
     * C'est une inférence par proximité, annoncée comme telle.
     */
    fun offlineRoads(route: RunningRoute, features: List<OfflineMapFeature>, stepM: Double = 25.0, maxOffsetM: Double = 8.0): Placed {
        val roads = features.filter { it.layer == OfflineMapLayer.ROADS && it.nature != null }
        if (roads.isEmpty()) return Placed(emptyList(), positional = true)
        val index = RouteIndex(route)
        val probes = roads.map { f -> f to f.paths.filter { it.size >= 2 }.map { p -> RouteIndex(route.copy(points = p, segments = listOf(p))) } }
        val out = mutableListOf<SegmentEvidence>()
        var d = 0.0
        while (d < index.lengthM) {
            val p = index.pointAt(d)?.point ?: break
            var best: Pair<OfflineMapFeature, Double>? = null
            probes.forEach { (f, idx) ->
                if (!f.bounds.let { b -> p.lon in b.west - 0.0005..b.east + 0.0005 && p.lat in b.south - 0.0005..b.north + 0.0005 }) return@forEach
                idx.forEach { i -> i.nearest(p)?.offsetM?.let { o -> if (o <= maxOffsetM && (best == null || o < best!!.second)) best = f to o } }
            }
            best?.let { (f, _) ->
                val tags = buildMap { put("nature", norm(f.nature!!)); f.access?.let { put("acces_pieton", norm(it)) } }
                val last = out.lastOrNull()
                if (last != null && last.tags == tags && abs(last.toM - d) < 1e-6) out[out.lastIndex] = last.copy(toM = minOf(d + stepM, index.lengthM))
                else out += SegmentEvidence(d, minOf(d + stepM, index.lengthM), EvidenceSource.OFFLINE_MAP, tags)
            }
            d += stepM
        }
        return Placed(out, positional = true)
    }

    /** Altitudes connues le long du tracé (points de la géométrie ou profils échantillonnés de chaque tronçon). */
    fun routeElevations(route: RunningRoute): List<Pair<Double, Double>> {
        val index = RouteIndex(route)
        val out = mutableListOf<Pair<Double, Double>>()
        index.legs.forEach { leg ->
            leg.points.forEachIndexed { k, p -> p.elevation?.let { out += (leg.startM + leg.cumulative[k]) to it } }
        }
        if (out.size >= 2) return out
        route.elevationSegments.forEachIndexed { i, prof ->
            val leg = index.legs.getOrNull(i) ?: return@forEachIndexed
            prof.forEach { p -> p.elevation?.let { e -> index.locate(p, 30.0, null)?.takeIf { it.leg == i }?.let { out += it.distanceM to e } } }
        }
        return out.sortedBy { it.first }
    }
}

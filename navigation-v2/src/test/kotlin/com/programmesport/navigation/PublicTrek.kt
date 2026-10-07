package com.programmesport.navigation

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Le trek public RÉEL archivé par Work (connectors/src/test/resources/run52-public-trek : réponses
 * IGN collectées le 4 octobre 2026, Guillestre → Ceillac → Lac Miroir → Lac Sainte-Anne →
 * Saint-Véran → Ceillac). Lu tel quel : 5 tronçons, aucune altitude (relief non téléchargé).
 */
object PublicTrek {
    private val dir: File by lazy {
        generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .map { File(it, "connectors/src/test/resources/run52-public-trek") }.first { it.isDirectory }
    }

    val stops: List<Pair<String, GeoPoint>> by lazy {
        Json.parseToJsonElement(File(dir, "stops.json").readText()).jsonArray.map {
            val a = it.jsonArray
            a[0].jsonPrimitive.content to GeoPoint(a[2].jsonPrimitive.double, a[1].jsonPrimitive.double)
        }
    }

    val ignDistances: List<Double> by lazy {
        Json.parseToJsonElement(File(dir, "downloads.json").readText()).jsonArray.map { it.jsonObject["distance"]!!.jsonPrimitive.double }
    }

    val legs: List<List<GeoPoint>> by lazy {
        (0..4).map { i ->
            Json.parseToJsonElement(File(dir, "leg-$i.json").readText()).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
                .map { c -> GeoPoint(c.jsonArray[1].jsonPrimitive.double, c.jsonArray[0].jsonPrimitive.double) }
        }
    }

    val route: RunningRoute by lazy {
        RunningRoute(
            id = "public-trek", name = "Trek Guillestre – Saint-Véran", origin = stops.first().second,
            points = legs.flatten(), distanceM = ignDistances.sum(), requestedDistanceM = null, durationEstimateSeconds = null,
            mode = RunMode.TRAIL, computedAt = 0L, segments = legs, closed = false, travel = TravelMode.WALK,
            waypoints = stops.drop(1).mapIndexed { i, (name, p) -> RouteWaypoint("w$i", name, p) }, shape = RouteShape.ORDERED,
        )
    }
}

package com.programmesport.safety

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Itinéraires de test reconstruits depuis les réponses publiques archivées (sans réseau). */
object Trek {
    fun route(legTexts: List<String>): RunningRoute {
        val legs = legTexts.map { t ->
            Json.parseToJsonElement(t).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
                .map { c -> GeoPoint(c.jsonArray[1].jsonPrimitive.double, c.jsonArray[0].jsonPrimitive.double) }
        }
        return RunningRoute("trek", "Trek public", legs.first().first(), legs.flatten(), 0.0, null, null, mode = RunMode.TRAIL,
            computedAt = 0L, segments = legs, closed = false, travel = TravelMode.WALK, shape = RouteShape.ORDERED)
    }

    fun brouterPoints(text: String): List<GeoPoint> =
        Json.parseToJsonElement(text).jsonObject["features"]!!.jsonArray.single().jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
            .map { c -> GeoPoint(c.jsonArray[1].jsonPrimitive.double, c.jsonArray[0].jsonPrimitive.double) }
}

package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RouteReliefDurationRecipeTest {
    @Test fun elevationEnrichmentUpdatesWalkingDurationInsteadOfKeepingTheFlatEstimate() = runBlocking {
        val a = GeoPoint(44.66, 6.77)
        val b = RouteMath.destination(a, 1000.0, 90.0)
        val route = RunningRoute("SYNTHETIC", "Marche", a, listOf(a, b), 1000.0, null, null,
            mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        val request = RouteRequest(a, mode = RunMode.TRAIL, travel = TravelMode.WALK)
        val service = RouteService { """{"elevations":[1000,1100]}""" }
        val result = service.withElevation(route, request)
        assertEquals(100.0, result.ascentM!!, 0.001)
        assertEquals(1500, result.durationEstimateSeconds)
        val unknown = RouteService { """{"elevations":[1000,null]}""" }.withElevation(result, request)
        assertNull(unknown.ascentM); assertNull(unknown.durationEstimateSeconds)
    }

    @Test fun publicQueyrasFixtureDisclosesRoadsAndUnknownTechnicalDifficulty() {
        val raw = javaClass.getResource("/run52-public-trek/leg-0.json")!!.readText()
        val json = Codec.json.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject
        val coordinates = (json["geometry"] as kotlinx.serialization.json.JsonObject)["coordinates"] as kotlinx.serialization.json.JsonArray
        fun point(row: kotlinx.serialization.json.JsonElement): GeoPoint {
            val pair = row as kotlinx.serialization.json.JsonArray
            return GeoPoint(pair[1].toString().toDouble(), pair[0].toString().toDouble())
        }
        val start = point(coordinates.first()); val end = point(coordinates.last())
        val route = RouteMath.parseRoute(raw, RouteRequest(start, shape = RouteShape.POINT_TO_POINT, travel = TravelMode.WALK,
            waypoints = listOf(RouteWaypoint("end", "Arrivée", end))), 0)
        assertTrue(route.notes.any { it.contains("voirie routière") })
        assertTrue(route.notes.any { it.contains("Difficulté technique") && it.contains("non évaluée") })
        assertNull(route.durationEstimateSeconds)
    }
}

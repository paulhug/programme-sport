package com.programmesport

import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bodies recorded from the public services on 25 October 2026. The tests do not open the network.
 * They prove the engine accepts those exact responses, and refuses the OSM policy image.
 */
class LiveServiceProofTest {
    @Test
    fun recordedParisLoopIsClosedAndInsideTenPercentOfFiveKilometres() {
        val text = javaClass.getResourceAsStream("/proof-20261025-paris-loop.json")!!.bufferedReader().readText()
        val origin = GeoPoint(48.8674, 2.3637)
        val request = RouteRequest(origin, distanceM = 5000.0, travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP)
        val route = RouteMath.parseRoute(text, request, 1)
        assertTrue(route.closed)
        assertEquals(0.0, RouteMath.distance(route.points.first(), route.points.last()), 0.05)
        assertEquals(4924.0, route.distanceM, 1.0)
        assertTrue(abs(route.distanceM - 5000.0) / 5000.0 <= 0.10)
        assertTrue(route.points.size > 100)
        assertTrue(route.source.contains("OpenStreetMap"))
        assertTrue(RouteMath.distance(route.points.first(), origin) < 30.0)
    }

    @Test
    fun recordedParisBikeLegParsesWithoutABicycleBan() {
        val text = javaClass.getResourceAsStream("/proof-20261025-paris-bike.json")!!.bufferedReader().readText()
        val origin = GeoPoint(48.8674, 2.3637)
        val end = GeoPoint(48.8720, 2.3700)
        val request = RouteRequest(
            origin,
            travel = TravelMode.BIKE,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("b", "Arrivée", end)),
        )
        val route = BicycleRoutes.parse(text, request, 1)
        assertEquals(897.0, route.distanceM, 1.0)
        assertTrue(route.points.size > 10)
        assertEquals(TravelMode.BIKE, route.travel)
        assertTrue(route.points.first().lat in 48.86..48.87)
        assertTrue(RouteMath.distance(route.points.last(), end) < 50.0)
    }

    @Test
    fun osmPolicyImageIsNotAcceptedAsAMapTile() {
        val bytes = javaClass.getResourceAsStream("/osm-policy-block-20261025.png")!!.readBytes()
        assertEquals(6987, bytes.size)
        assertTrue(MapTileHttp.osmPolicyBlock(bytes))
        assertFalse(MapTileHttp.osmPolicyBlock(ByteArray(6987)))
    }

    @Test
    fun aFranceWalkUsesTheHikingProfileOnceWhenIgnItineraryIsAbsent() = runBlocking {
        val origin = GeoPoint(48.8674, 2.3637)
        val end = GeoPoint(48.8700, 2.3680)
        val mid = GeoPoint(48.8686, 2.3658)
        val length = RouteMath.distance(origin, mid) + RouteMath.distance(mid, end)
        val coords = listOf(origin, mid, end).joinToString(",") { "[${it.lon},${it.lat}]" }
        val d1 = RouteMath.distance(origin, mid)
        val d2 = RouteMath.distance(mid, end)
        val hiking = """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"creator":"BRouter-1.7.11-beta","name":"brouter_hiking-beta_0","track-length":"$length","messages":[["Longitude","Latitude","Elevation","Distance","WayTags","NodeTags"],["${origin.lon}","${origin.lat}","30","$d1","highway=footway foot=designated","foot=yes"],["${mid.lon}","${mid.lat}","32","$d2","highway=footway foot=designated","foot=yes"]]},"geometry":{"type":"LineString","coordinates":[$coords]}}]}"""
        val urls = mutableListOf<String>()
        val request = RouteRequest(
            origin,
            mode = RunMode.EASY,
            travel = TravelMode.WALK,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("b", "Arrivée", end)),
        )
        val routes = RouteService { url ->
            urls += url
            when {
                "navigation/itineraire" in url -> throw MapRequestRejected("IGN absent", 404)
                "hiking-beta" in url -> hiking
                "altimetrie" in url -> throw java.io.IOException("altitude non demandée pour cette preuve")
                else -> error(url)
            }
        }.compute(request)
        assertEquals(1, routes.size)
        assertEquals(origin.lat, routes.single().points.first().lat, 0.0)
        assertEquals(end.lat, routes.single().points.last().lat, 0.0)
        assertTrue(routes.single().notes.any { "404" in it && "marche" in it })
        assertEquals(1, urls.count { "navigation/itineraire" in it })
        assertEquals(1, urls.count { "hiking-beta" in it })
        assertTrue(urls.none { "profile=trekking" in it })
    }
}

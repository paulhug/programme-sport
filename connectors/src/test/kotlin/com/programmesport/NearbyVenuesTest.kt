package com.programmesport

import java.io.IOException
import java.net.URLDecoder
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class NearbyVenuesTest {
    private val origin = GeoPoint(50.63, 3.06)
    private fun places(vararg items: Pair<String, GeoPoint>) =
        """{"features":[""" + items.joinToString(",") { (name, p) ->
            """{"geometry":{"type":"Point","coordinates":[${p.lon},${p.lat}]},"properties":{"name":["$name"],"city":["Ville"],"_type":"poi"}}"""
        } + "]}"

    @Test
    fun DiscoveryNeedsNoVenueNameAndBoundsDeduplicatesAndSortsResults() = runBlocking {
        val near = "Proche" to RouteMath.destination(origin, 100.0, 0.0)
        val middle = "Moyen" to RouteMath.destination(origin, 1500.0, 90.0)
        val far = "Loin" to RouteMath.destination(origin, 6000.0, 0.0)
        val calls = mutableListOf<String>()
        val service = RouteService { url ->
            calls += URLDecoder.decode(url, "UTF-8")
            if (calls.size == 1) places(middle, far) else places(near, middle)
        }
        val results = service.nearbyVenues(origin)
        assertEquals(listOf("Proche", "Moyen"), results.map { it.label })
        assertEquals(2, calls.size)
        assertTrue(calls.all { it.contains("lat=50.63") && it.contains("lon=3.06") && it.contains("index=poi") && it.contains("autocomplete=0") })
        assertTrue(calls[0].contains("category=stade"))
        assertTrue(calls[1].contains("category=complexe sportif couvert"))
    }

    @Test
    fun PartialFailureKeepsFirstFacilitiesAndRetryCompletesTheSearch() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var count = 0
        val service = RouteService {
            count++
            if (count == 2) throw IOException("offline")
            places("Stade" to origin)
        }
        val controller = RouteController(scope, service)
        try {
            controller.nearbyVenues(origin)
            assertEquals("Stade", controller.state.value.places.single().label)
            assertNotNull(controller.state.value.error)
            assertTrue(controller.state.value.canRetry)
            controller.retry()
            assertNull(controller.state.value.error)
            assertEquals(1, controller.state.value.places.size)
            assertEquals(4, count)
        } finally { scope.cancel() }
    }

    @Test
    fun InvalidOriginNeverReachesTheNetwork() = runBlocking {
        var calls = 0
        val service = RouteService { calls++; places() }
        try {
            service.nearbyVenues(GeoPoint(95.0, 3.0))
            fail("Invalid point accepted")
        } catch (_: IllegalArgumentException) { assertEquals(0, calls) }
    }
}

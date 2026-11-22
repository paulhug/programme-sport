package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class RouteServiceTest {
    @Test
    fun autocompleteRetainsProviderPrecisionBeforePlaceAdmission() = runBlocking {
        val calls = mutableListOf<String>()
        val service = RouteService { url ->
            // La recherche mondiale part en parallèle ; elle ne répond rien ici, l'IGN reste la seule source.
            if (url.contains("photon.komoot.io")) return@RouteService """{"features":[]}"""
            calls += url
            """{"status":"OK","results":[{"x":5.3698,"y":43.2965,"fulltext":"Marseille","city":"Marseille","country":"PositionOfInterest","kind":"commune","poiType":["commune"]}]}"""
        }
        val place = service.search("Marseille", autocomplete = true).single()
        assertTrue(calls.single().contains("/geocodage/completion/"))
        assertEquals(listOf("commune"), place.categories)
        assertFalse(com.programmesport.experience.outdoor.PlaceAdmission.providerPointConfirmable(place))
        assertEquals(GeoPoint(43.2965, 5.3698), place.point)
    }

    @Test
    fun identicalProviderLoopsAreNotPresentedAsFiveDifferentOptions() = runBlocking {
        val response =
            javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val calls = mutableListOf<String>()
        val service = RouteService {
            calls += it
            response
        }
        val routes = service.compute(RouteRequest(GeoPoint(48.8674, 2.3637), distanceM = 2500.0))
        assertEquals(5, calls.distinct().size)
        assertEquals(1, routes.size)
        assertEquals(108, routes.single().points.size)
    }

    @Test
    fun aNetworkFailureDoesNotReturnFabricatedGeometry() = runBlocking {
        var calls = 0
        val service = RouteService {
            calls++
            throw java.io.IOException("offline")
        }
        try {
            service.compute(RouteRequest(GeoPoint(48.8674, 2.3637), distanceM = 2500.0))
            fail("No route is available")
        } catch (_: java.io.IOException) {
            assertEquals(1, calls)
        }
    }

    @Test
    fun aLaterNetworkFailurePreservesTheAlreadyMeasuredLoop() = runBlocking {
        val response =
            javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        var calls = 0
        val service = RouteService {
            if (++calls == 1) response else throw java.io.IOException("connection lost")
        }
        val routes = service.compute(RouteRequest(GeoPoint(48.8674, 2.3637), distanceM = 2500.0))
        assertEquals(2, calls)
        assertEquals(1, routes.size)
        assertEquals(2589.6, routes.single().distanceM, .01)
        assertTrue(routes.single().notes.any { it.contains("interrompue") })
    }

    @Test
    fun fiveDistinctNetworkGeometriesRemainFiveSelectableLoops() = runBlocking {
        val origin = GeoPoint(48.8674, 2.3637)
        var calls = 0
        val service = RouteService {
            // Synthetic network response, for geometry/dedup testing only; never sent to a
            // provider.
            val bearing = (calls++ * 72).toDouble()
            val center = RouteMath.destination(origin, 400.0, bearing)
            val points =
                (0..60).map { RouteMath.destination(center, 400.0, bearing + 180 + it * 6) }
            val distance = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
            buildJsonObject {
                put("profile", "pedestrian")
                put("distance", distance)
                putJsonObject("geometry") {
                    put("type", "LineString")
                    putJsonArray("coordinates") {
                        points.forEach { p ->
                            addJsonArray {
                                add(p.lon)
                                add(p.lat)
                            }
                        }
                    }
                }
            }
                .toString()
        }
        val routes =
            service.compute(
                RouteRequest(
                    origin,
                    distanceM = 2500.0,
                    travel = TravelMode.WALK,
                    paceSecondsPerKm = 720,
                )
            )
        assertEquals(5, calls)
        assertEquals(5, routes.size)
        assertEquals(5, routes.map { it.points }.distinct().size)
        assertTrue(routes.all { it.travel == TravelMode.WALK })
        // These synthetic loops carry no ascent. Naismith's rule must not invent a walking time.
        assertTrue(routes.all { it.ascentM == null && it.durationEstimateSeconds == null })
        assertTrue(routes.all { route -> route.notes.any { it.contains("dénivelé reste inconnu") } })
    }
}

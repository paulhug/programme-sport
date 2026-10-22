package com.programmesport.experience.outdoor

import com.programmesport.GeoCause
import com.programmesport.GeoFidelity
import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** JVM seulement. L'écran « Avant de partir » n'est pas réécrit : le raccord retire les garanties indues. */
class OutdoorReceptionTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val at = ZonedDateTime.of(LocalDate.parse("2026-06-21"), LocalTime.parse("10:00"), paris).toInstant()

    @Test fun aBikeEstimateIsNotAGuaranteedArrivalAndATraceIsNotAMap() {
        val a = GeoPoint(44.9, 6.6, 1_000.0)
        val b = RouteMath.destination(a, 10_000.0, 90.0).copy(elevation = 1_100.0)
        val request = RouteRequest(a, mode = RunMode.ROAD, travel = TravelMode.BIKE, speedKmh = 20.0)
        val route = com.programmesport.RouteDuration.apply(
            RunningRoute("v", "Vélo", a, listOf(a, b), RouteMath.distance(a, b), null, null, ascentM = 100.0,
                mode = RunMode.ROAD, computedAt = 0, travel = TravelMode.BIKE, closed = false, shape = RouteShape.POINT_TO_POINT),
            request,
        )
        val reading = GeoFidelity.route(route, request, tilesRead = false)
        assertFalse(reading.deadlineAllowed)
        assertTrue(reading.duration.causes.contains(GeoCause.RELIEF_EXCLUDED))
        val scene = scene(route, OfflineCoverage.CURRENT,reading)
        assertFalse(scene.items.single { it.key == "daylight" }.detailFr.contains("partez avant"))
        assertEquals(PrepState.READY, scene.items.single { it.key == "offline" }.state)
        val legacy=scene.copy(items=scene.items.map { if(it.key=="daylight") it.copy(state=PrepState.READY,
            detailFr="Durée estimée 30 min ; coucher du soleil à 20:00 — partez avant 19:30 pour finir de jour.") else it })
        assertFalse(OutdoorReception.present(legacy,reading).items.single {it.key=="daylight"}.detailFr.contains("partez avant"))
        val shown = OutdoorReception.present(scene, reading)
        val daylight = shown.items.single { it.key == "daylight" }
        assertFalse(daylight.detailFr.contains("partez avant"))
        assertTrue(daylight.detailFr.contains("pas une heure d’arrivée"))
        assertEquals(PrepState.UNKNOWN, daylight.state)
        assertEquals(PrepAction.NONE, daylight.action)
        val offline = shown.items.single { it.key == "offline" }
        assertEquals(PrepState.ATTENTION, offline.state)
        assertTrue(offline.detailFr.contains("n’ont pas été lues"))
        assertFalse(reading.guaranteedSafe)
    }

    @Test fun aJustifiedWalkKeepsTheDepartureDeadlineAndAnUnreadMapQuestion() {
        val origin = GeoPoint(44.9, 6.6, 1_000.0)
        val points = (0..20).map { k ->
            RouteMath.destination(origin, k * 80.0, 90.0).copy(elevation = 1_000.0 + k * 2.0)
        }
        val length = points.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum()
        val request = RouteRequest(origin, mode = RunMode.TRAIL, travel = TravelMode.WALK)
        val route = com.programmesport.RouteDuration.apply(
            RunningRoute("m", "Marche", points.first(), points, length, null, null, ascentM = RouteMath.ascent(points),
                mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK, closed = false, shape = RouteShape.POINT_TO_POINT),
            request,
        )
        val reading = GeoFidelity.route(route, request, tilesRead = null)
        assertTrue(reading.deadlineAllowed)
        val scene = scene(route, OfflineCoverage.CURRENT,reading)
        val shown = OutdoorReception.present(scene, reading)
        assertEquals(scene, shown)
        assertTrue(shown.items.single { it.key == "daylight" }.detailFr.contains("partez avant"))
        assertEquals(PrepState.READY, shown.items.single { it.key == "offline" }.state)
    }

    private fun scene(route: RunningRoute, offline: OfflineCoverage,reading:GeoFidelity.RouteReading): PreparationScene {
        val profile = OutdoorScenes.profile(route)
        return OutdoorPreparation.scene(PrepInputs(
            OutdoorInputs(route, offline = offline, zone = paris,planReading=com.programmesport.outing.OutdoorUse.plan(route),geographicReading=reading),
            profile,
            profile?.let(OutdoorRelief::scene),
            OutdoorConfidence.scene(route, profile?.totalM ?: route.distanceM),
            at,
        ))!!
    }
}

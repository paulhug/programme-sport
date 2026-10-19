package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoFidelityTest {
    private val origin = GeoPoint(44.9, 6.6)

    @Test fun decideUsesTheSameSecondsAsTheExistingDuration() {
        val p = GeoPoint(44.66, 6.77)
        val walk = RunningRoute("SYNTHETIC", "Trek", p, listOf(p, p), 81_000.0, null, 29_160,
            ascentM = 4588.0, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        val walkRequest = RouteRequest(p, mode = RunMode.TRAIL, travel = TravelMode.WALK)
        assertEquals(RouteDuration.apply(walk, walkRequest).durationEstimateSeconds, RouteDuration.decide(walk, walkRequest).seconds)
        assertEquals(100_428, RouteDuration.decide(walk, walkRequest).seconds)
        val bike = walk.copy(travel = TravelMode.BIKE)
        val bikeRequest = RouteRequest(p, mode = RunMode.ROAD, travel = TravelMode.BIKE, speedKmh = 15.0)
        val decided = RouteDuration.decide(bike, bikeRequest)
        assertEquals(RouteDuration.apply(bike, bikeRequest).durationEstimateSeconds, decided.seconds)
        assertEquals(19_440, decided.seconds)
        assertEquals(listOf(GeoCause.RELIEF_EXCLUDED, GeoCause.ARRIVAL_NOT_RELIABLE), decided.causes)
        assertEquals(GeoSource.ENTERED_SPEED, decided.source)
        assertTrue(RouteDuration.apply(bike, bikeRequest).notes.single().startsWith("Repère de vitesse à vélo"))
    }

    @Test fun aBikeDurationWithoutReliefIsNotAnArrival() {
        val route = timedBike()
        val reading = GeoFidelity.route(route.first, route.second, tilesRead = false)
        assertTrue(reading.duration.amount != null && reading.duration.amount!! > 0.0)
        assertFalse(reading.duration.reliable)
        assertFalse(reading.deadlineAllowed)
        assertFalse(reading.reliefInDuration)
        assertTrue(reading.duration.causes.contains(GeoCause.RELIEF_EXCLUDED))
        assertTrue(reading.duration.causes.contains(GeoCause.ARRIVAL_NOT_RELIABLE))
        assertEquals(false, reading.offlineMapReady)
        assertEquals(listOf(GeoCause.OFFLINE_MAP_ABSENT), reading.offlineCauses)
        assertFalse(GeoFidelity.tilesRead(0, 4, outdated = false, integrityFailure = false))
        assertFalse(GeoFidelity.tilesRead(4, 4, outdated = true, integrityFailure = false))
        assertTrue(GeoFidelity.tilesRead(4, 4, outdated = false, integrityFailure = false))
        assertFalse(reading.guaranteedSafe)
    }

    @Test fun missingTilesAreNotProvedByTheTraceAndAnUnreadQuestionStaysOpen() {
        val (route, request) = timedBike()
        assertNull(GeoFidelity.route(route, request, tilesRead = null).offlineMapReady)
        assertTrue(GeoFidelity.route(route, request, tilesRead = null).offlineCauses.isEmpty())
        assertEquals(true, GeoFidelity.route(route, request, tilesRead = true).offlineMapReady)
        assertTrue(GeoFidelity.route(route, request, tilesRead = true).offlineCauses.isEmpty())
    }

    @Test fun aTightWalkCanBeADepartureDeadline() {
        val (route, request) = tightWalk()
        val reading = GeoFidelity.route(route, request)
        assertTrue(reading.duration.reliable)
        assertTrue(reading.deadlineAllowed)
        assertTrue(reading.reliefInDuration)
        assertEquals(GeoSource.WALK_RULE, reading.duration.source)
        assertTrue(reading.duration.causes.isEmpty())
        assertTrue(reading.ascent.reliable)
        assertTrue(reading.segmentsContinuous)
        assertTrue(reading.distance.amount!! > 1_000.0)
    }

    @Test fun looseReliefIsShownButIsNotAnArrival() {
        val points = (0..40).map { k ->
            val moved = RouteMath.destination(origin, k * 100.0, 90.0)
            if (k % 4 == 0) moved.copy(elevation = 1_000.0 + k) else moved
        }
        val raw = RunningRoute("r", "Relief lâche", points.first(), points, length(points), null, null,
            ascentM = 40.0, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK, closed = false)
        val request = RouteRequest(origin, mode = RunMode.TRAIL, travel = TravelMode.WALK)
        val decision = RouteDuration.decide(raw, request)
        assertTrue(decision.seconds != null && decision.seconds!! > 0)
        assertTrue(decision.causes.contains(GeoCause.ARRIVAL_NOT_RELIABLE))
        val reading = GeoFidelity.route(raw, request)
        assertFalse(reading.duration.reliable)
        assertFalse(reading.deadlineAllowed)
        assertFalse(reading.ascent.reliable)
        assertTrue(reading.ascent.amount != null)
    }

    @Test fun unknownReliefAndAMissingTraceInventNothing() {
        val p = GeoPoint(44.66, 6.77)
        val bare = RunningRoute("b", "Sans relief", p, listOf(p, RouteMath.destination(p, 500.0, 0.0)), 500.0, null, null,
            ascentM = null, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        val decision = RouteDuration.decide(bare, RouteRequest(p, mode = RunMode.TRAIL, travel = TravelMode.WALK))
        assertNull(decision.seconds)
        assertEquals(listOf(GeoCause.ELEVATION_UNKNOWN), decision.causes)
        val empty = RunningRoute("e", "Vide", p, emptyList(), 0.0, null, null, mode = RunMode.EASY, computedAt = 0)
        val reading = GeoFidelity.route(empty)
        assertNull(reading.distance.amount)
        assertEquals(listOf(GeoCause.GEOMETRY_INSUFFICIENT), reading.distance.causes)
        assertTrue(empty.points.isEmpty())
    }

    private fun timedBike(): Pair<RunningRoute, RouteRequest> {
        val a = origin.copy(elevation = 1_000.0)
        val b = RouteMath.destination(a, 10_000.0, 90.0).copy(elevation = 1_100.0)
        val raw = RunningRoute("v", "Vélo", a, listOf(a, b), RouteMath.distance(a, b), null, null,
            ascentM = 100.0, mode = RunMode.ROAD, computedAt = 0, travel = TravelMode.BIKE, closed = false)
        val request = RouteRequest(a, mode = RunMode.ROAD, travel = TravelMode.BIKE, speedKmh = 20.0)
        return RouteDuration.apply(raw, request) to request
    }

    private fun tightWalk(): Pair<RunningRoute, RouteRequest> {
        val points = (0..20).map { k ->
            RouteMath.destination(origin.copy(elevation = 1_000.0), k * 80.0, 90.0).copy(elevation = 1_000.0 + k * 2.0)
        }
        val raw = RunningRoute("m", "Marche", points.first(), points, length(points), null, null,
            ascentM = RouteMath.ascent(points), mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK, closed = false)
        val request = RouteRequest(origin, mode = RunMode.TRAIL, travel = TravelMode.WALK)
        return RouteDuration.apply(raw, request) to request
    }

    private fun length(points: List<GeoPoint>) = points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
}

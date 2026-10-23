package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class OutdoorProgressTest {
    private val origin = GeoPoint(44.666, 6.775)
    private val now = 100_000_000_000L
    private fun point(m: Double, bearing: Double = 90.0) = RouteMath.destination(origin, m, bearing)
    private fun fix(point: GeoPoint, accuracy: Double? = 5.0, at: Long = now) =
        OutdoorLocationFix(point, accuracy, at)
    private fun route(points: List<GeoPoint>, segments: List<List<GeoPoint>> = emptyList(),
        waypoints: List<RouteWaypoint> = emptyList(), closed: Boolean = false,
        shape: RouteShape = RouteShape.POINT_TO_POINT) = RunningRoute(
        id = "synthetic-progress", name = "Synthetic public geometry", origin = points.first(),
        points = points, distanceM = 1200.0, requestedDistanceM = null,
        durationEstimateSeconds = null, mode = RunMode.EASY, computedAt = 0,
        segments = segments, waypoints = waypoints, closed = closed, shape = shape,
    )
    private fun calculate(route: RunningRoute?, point: OutdoorLocationFix?,
        permission: OutdoorLocationPermission = OutdoorLocationPermission.PRECISE) =
        OutdoorProgress.calculate(route, point, now, permission)

    @Test fun projectionUsesActualGeometryAndReportedAccuracyInsteadOfServiceDistance() {
        val waypoint = RouteWaypoint("end", "Arrivée", point(1000.0))
        val route = route(listOf(origin, point(1000.0)), waypoints = listOf(waypoint))
        val near = RouteMath.destination(point(250.0), 10.0, 0.0)
        val result = calculate(route, fix(near))
        assertTrue(result.reliable)
        assertEquals(10.0, result.distanceToTraceM!!, 0.05)
        assertEquals(5.0, result.distanceLowerBoundM!!, 0.05)
        assertEquals(15.0, result.distanceUpperBoundM!!, 0.05)
        assertEquals(1000.0, result.routeDistanceM!!, 0.01)
        assertEquals(250.0, result.progressM!!, 0.1)
        assertEquals(0.25, result.progressFraction!!, 0.001)
        assertEquals(750.0, result.remainingM!!, 0.1)
        assertEquals(waypoint, result.nextWaypoint)
        assertEquals(750.0, result.distanceToNextWaypointM!!, 0.1)
        assertTrue(RouteMath.distance(point(250.0), result.snappedPoint!!) < 0.1)
    }

    @Test fun approximateGrantKeepsUncertainDistanceButNeverPreciseProgress() {
        val result = calculate(route(listOf(origin, point(1000.0))), fix(point(300.0), 3.0),
            OutdoorLocationPermission.APPROXIMATE)
        assertEquals(OutdoorProgressReason.APPROXIMATE, result.reason)
        assertNotNull(result.distanceToTraceM)
        assertNull(result.progressM)
        assertNull(result.nextWaypoint)
        assertNull(result.snappedPoint)
    }

    @Test fun accuracyMissingOrAboveCeilingWithholdsProgressEvenWithFinePermission() {
        val route = route(listOf(origin, point(1000.0)))
        for (accuracy in listOf(null, 50.01, 500.0)) {
            val result = calculate(route, fix(point(300.0), accuracy))
            assertEquals(OutdoorProgressReason.LOW_ACCURACY, result.reason)
            assertNotNull(result.distanceToTraceM)
            assertNull(result.progressM)
            if (accuracy == null) assertNull(result.distanceLowerBoundM)
        }
        assertTrue(calculate(route, fix(point(300.0), 50.0)).reliable)
    }

    @Test fun deniedPermissionCannotExposeAPreviousLivePoint() {
        val result = calculate(route(listOf(origin, point(1000.0))), fix(point(300.0)),
            OutdoorLocationPermission.NONE)
        assertEquals(OutdoorProgressReason.NO_FIX, result.reason)
        assertNull(result.distanceToTraceM)
        assertNull(result.snappedPoint)
        assertNull(result.progressM)
    }

    @Test fun staleOrFutureMonotonicFixIsNotDisplayedAsLive() {
        val route = route(listOf(origin, point(1000.0)))
        for (at in listOf(now - 30_000_000_001L, now + 1)) {
            val result = calculate(route, fix(point(300.0), at = at))
            assertEquals(OutdoorProgressReason.STALE, result.reason)
            assertNull(result.distanceToTraceM)
            assertNull(result.progressM)
        }
        assertTrue(calculate(route, fix(point(300.0), at = now - 30_000_000_000L)).reliable)
    }

    @Test fun lateInvalidOrEqualCallbacksDoNotRewindFreshPosition() {
        val old = fix(point(300.0), at = now - 1_000_000_000L)
        val older = fix(point(200.0), at = now - 2_000_000_000L)
        val same = fix(point(100.0), at = old.elapsedRealtimeNanos)
        val invalid = fix(GeoPoint(Double.NaN, 6.0))
        for (incoming in listOf(older, same, invalid, fix(point(1.0), at = now + 1)))
            assertEquals(old, OutdoorProgress.acceptedFix(old, incoming, now))
        val latest = fix(point(400.0))
        assertEquals(latest, OutdoorProgress.acceptedFix(old, latest, now))
        val poor = fix(point(900.0), accuracy = 1000.0)
        assertEquals(old, OutdoorProgress.acceptedFix(old, poor, now))
        assertEquals(poor, OutdoorProgress.acceptedFix(old.copy(elapsedRealtimeNanos=now-11_000_000_000L), poor, now))
        val sharper = old.copy(accuracyM=1.0)
        assertEquals(sharper, OutdoorProgress.acceptedFix(old, sharper, now))
        assertNull(OutdoorProgress.acceptedFix(old.copy(elapsedRealtimeNanos = 0), older.copy(elapsedRealtimeNanos = 0), now))
    }

    @Test fun positionMetadataRejectsInvalidAccuracyAndRedactsCoordinates() {
        for (accuracy in listOf(Double.NaN, Double.POSITIVE_INFINITY, -1.0))
            assertFalse(fix(origin, accuracy).valid())
        assertFalse(fix(origin, at = -1).valid())
        assertTrue(fix(origin, null).valid())
        assertEquals(1000L, fix(origin, at = now - 1_000_000_000L).ageMillis(now))
        assertNull(fix(origin, at = now + 1).ageMillis(now))
        assertFalse(fix(origin).toString().contains("44.666"))
        assertFalse(fix(origin).toString().contains("6.775"))
    }

    @Test fun offRouteDistanceIsAvailableWithoutFalseAlongRouteDirection() {
        val off = RouteMath.destination(point(300.0), 100.0, 0.0)
        val result = calculate(route(listOf(origin, point(1000.0))), fix(off))
        assertEquals(OutdoorProgressReason.OFF_ROUTE, result.reason)
        assertEquals(100.0, result.distanceToTraceM!!, 0.1)
        assertNull(result.progressM)
        assertNull(result.distanceToNextWaypointM)
    }

    @Test fun disconnectedTrekNeverProjectsOnAnInventedJoiningEdge() {
        val first = listOf(origin, point(100.0))
        val second = listOf(point(1000.0), point(1100.0))
        val segments = listOf(first, second)
        val route = route(segments.flatten(), segments, listOf(RouteWaypoint("end", "Fin", second.last())))
        val inGap = calculate(route, fix(point(500.0)))
        assertEquals(OutdoorProgressReason.OFF_ROUTE, inGap.reason)
        assertEquals(400.0, inGap.distanceToTraceM!!, 0.05)
        assertEquals(200.0, inGap.routeDistanceM!!, 0.05)
        val beforeGap = calculate(route, fix(point(50.0)))
        assertTrue(beforeGap.reliable)
        assertEquals(50.0, beforeGap.progressM!!, 0.05)
        assertNull(beforeGap.remainingM)
        assertNull(beforeGap.distanceToNextWaypointM)
        val afterGap = calculate(route, fix(point(1050.0)))
        assertTrue(afterGap.reliable)
        assertEquals(150.0, afterGap.progressM!!, 0.05)
        assertEquals(50.0, afterGap.distanceToNextWaypointM!!, 0.05)
    }

    @Test fun malformedSegmentsDoNotFallbackToFlattenedFakeRoute() {
        val points = listOf(origin, point(100.0), point(1000.0))
        val route = route(points, listOf(points.take(2)))
        val result = calculate(route, fix(point(500.0)))
        assertEquals(OutdoorProgressReason.NO_ROUTE, result.reason)
        assertNull(result.distanceToTraceM)
    }

    @Test fun evenASmallMissingJoinWithholdsContinuationAndNextStop() {
        val first = listOf(origin, point(100.0))
        val second = listOf(point(105.0), point(205.0))
        val segments = listOf(first, second)
        val route = route(segments.flatten(), segments,
            listOf(RouteWaypoint("end", "Fin", second.last())))
        val result = calculate(route, fix(point(50.0)))
        assertTrue(result.reliable)
        assertEquals(200.0, result.routeDistanceM!!, 0.05)
        assertEquals(50.0, result.progressM!!, 0.05)
        assertNull(result.remainingM)
        assertNull(result.nextWaypoint)
        assertNull(result.distanceToNextWaypointM)
    }

    @Test fun aStopJustBehindTheCurrentComponentDoesNotCreateANegativeSegmentRange() {
        val first = listOf(origin, point(100.0))
        val second = listOf(point(100.0), point(200.0))
        val segments = listOf(first, second)
        val route = route(segments.flatten(), segments, listOf(
            RouteWaypoint("transition", "Étape franchie", first.last()),
            RouteWaypoint("end", "Fin", second.last()),
        ))
        val result = calculate(route, fix(point(102.0)))
        assertTrue(result.reliable)
        assertEquals("end", result.nextWaypoint?.id)
        assertEquals(98.0, result.distanceToNextWaypointM!!, 0.1)
    }

    @Test fun singletonComponentsNeverCreateAnEdgeToAnotherComponent() {
        val segments = listOf(listOf(origin), listOf(point(1000.0), point(1100.0)))
        val result = calculate(route(segments.flatten(), segments), fix(point(500.0)))
        assertEquals(OutdoorProgressReason.OFF_ROUTE, result.reason)
        assertEquals(500.0, result.distanceToTraceM!!, 0.05)
        assertEquals(100.0, result.routeDistanceM!!, 0.05)
    }

    @Test fun outAndBackOverlappingLegsCannotInventOutboundOrReturnProgress() {
        val route = route(listOf(origin, point(1000.0), origin), closed = true,
            shape = RouteShape.OUT_AND_BACK)
        val result = calculate(route, fix(point(300.0)))
        assertEquals(OutdoorProgressReason.AMBIGUOUS, result.reason)
        assertNotNull(result.distanceToTraceM)
        assertNull(result.progressM)
        assertNull(result.nextWaypoint)
    }

    @Test fun loopStartAndCrossingWithDistinctRoutePositionsAreAmbiguous() {
        val square = listOf(origin, point(400.0), RouteMath.destination(point(400.0), 400.0, 0.0),
            point(400.0, 0.0), origin)
        assertEquals(OutdoorProgressReason.AMBIGUOUS, calculate(route(square, closed = true), fix(origin)).reason)
        val north = point(200.0, 0.0)
        val south = point(200.0, 180.0)
        val west = point(200.0, 270.0)
        val east = point(200.0, 90.0)
        val crossing = listOf(west, east, north, south)
        val result = calculate(route(crossing), fix(origin))
        assertEquals(OutdoorProgressReason.AMBIGUOUS, result.reason)
        assertNull(result.progressM)
    }

    @Test fun adjacentEdgesAtAnOrdinaryCornerAreOneLocalPosition() {
        val corner = point(400.0)
        val points = listOf(origin, corner, RouteMath.destination(corner, 400.0, 0.0))
        val result = calculate(route(points), fix(corner))
        assertTrue(result.reliable)
        assertEquals(400.0, result.progressM!!, 0.1)
    }

    @Test fun geocodedWaypointAwayFromNetworkCannotBecomeStraightDistanceToNextStep() {
        val requested = RouteMath.destination(point(1000.0), 113.0, 0.0)
        val route = route(listOf(origin, point(1000.0)),
            waypoints = listOf(RouteWaypoint("lake-centre", "Centre demandé", requested)))
        val result = calculate(route, fix(point(300.0)))
        assertTrue(result.reliable)
        assertNull(result.distanceToNextWaypointM)
        assertNull(result.nextWaypoint)
        assertEquals(700.0, result.remainingM!!, 0.1)
    }

    @Test fun waypointPassedInTheSameComponentAdvancesInRequestedOrder() {
        val first = RouteWaypoint("first", "Première", point(400.0))
        val second = RouteWaypoint("second", "Seconde", point(1000.0))
        val route = route(listOf(origin, point(1000.0)), waypoints = listOf(first, second))
        val result = calculate(route, fix(point(600.0)))
        assertTrue(result.reliable)
        assertEquals(second, result.nextWaypoint)
        assertEquals(1, result.nextWaypointIndex)
        assertEquals(400.0, result.distanceToNextWaypointM!!, 0.1)
    }

    @Test fun projectionAcrossDatelineUsesTheShortActualArc() {
        val points = listOf(GeoPoint(0.0, 179.999), GeoPoint(0.0, -179.999))
        val result = calculate(route(points), fix(GeoPoint(0.0, 180.0)))
        assertTrue(result.reliable)
        assertEquals(222.39, result.routeDistanceM!!, 0.05)
        assertEquals(111.195, result.progressM!!, 0.05)
        assertEquals(0.0, result.distanceToTraceM!!, 0.05)
    }

    @Test fun uniquePositionMidwayOnGeneratedLoopKeepsTheActualTerminalArrival() {
        val east = point(400.0)
        val northEast = RouteMath.destination(east, 400.0, 0.0)
        val north = point(400.0, 0.0)
        val points = listOf(origin, east, northEast, north, origin)
        val route = route(points, closed = true, shape = RouteShape.GENERATED_LOOP)
        val halfwayUp = RouteMath.destination(east, 200.0, 0.0)
        val result = calculate(route, fix(halfwayUp))
        assertTrue(result.reliable)
        assertEquals(600.0, result.progressM!!, 0.1)
        assertEquals(origin, result.nextWaypoint?.point)
        assertEquals(result.remainingM!!, result.distanceToNextWaypointM!!, 0.01)
        assertEquals(result.routeDistanceM!!, result.progressM!! + result.distanceToNextWaypointM!!, 0.01)
        assertTrue(result.distanceToNextWaypointM!! > 900.0)
        // The origin itself still cannot reveal whether this is departure or arrival.
        assertEquals(OutdoorProgressReason.AMBIGUOUS, calculate(route, fix(origin)).reason)
    }

    @Test fun explicitReturnToOriginIsMatchedToTheFinalOccurrence() {
        val east = point(400.0)
        val northEast = RouteMath.destination(east, 400.0, 0.0)
        val north = point(400.0, 0.0)
        val back = RouteWaypoint("return", "Retour au départ", origin)
        val route = route(listOf(origin, east, northEast, north, origin),
            waypoints = listOf(back), closed = true, shape = RouteShape.CIRCUIT)
        val result = calculate(route, fix(point(200.0, 0.0)))
        assertTrue(result.reliable)
        assertEquals(back, result.nextWaypoint)
        assertEquals(200.0, result.distanceToNextWaypointM!!, 0.1)
    }

    @Test fun repeatedOrderedStopUsesALaterOccurrenceInsteadOfSkippingARequiredReturn() {
        val east = point(400.0)
        val northEast = RouteMath.destination(east, 400.0, 0.0)
        val end = point(800.0)
        val first = RouteWaypoint("first-visit", "Premier passage", east)
        val repeat = RouteWaypoint("return-visit", "Retour au même lieu", east)
        val arrival = RouteWaypoint("end", "Arrivée", end)
        val route = route(listOf(origin, east, northEast, east, end),
            waypoints = listOf(first, repeat, arrival), shape = RouteShape.ORDERED)
        // At the turnaround both adjacent occurrences have the same progress. No branch
        // ambiguity is introduced here, while overlapping positions elsewhere stay unknown.
        val result = calculate(route, fix(northEast))
        assertTrue(result.reliable)
        assertEquals(repeat, result.nextWaypoint)
        assertEquals(1, result.nextWaypointIndex)
        assertEquals(400.0, result.distanceToNextWaypointM!!, 0.1)
        assertEquals(OutdoorProgressReason.AMBIGUOUS,
            calculate(route, fix(RouteMath.destination(east, 200.0, 0.0))).reason)
    }
}

package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.OfflineMapSummary
import com.programmesport.PlaceResult
import com.programmesport.RouteSegmentResult
import com.programmesport.RouteSegmentStatus
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutdoorPlanningBindingTest {
    private val point = GeoPoint(45.0, 6.0)

    @Test fun countedLegDistanceIsNotMultiplied() {
        val leg = route(4_200.0)
        val stages = OutdoorPlanningBinding.stages(RouteShape.ORDERED, emptyList(), listOf(
            RouteSegmentResult(0, "Départ", "Lac", RouteSegmentStatus.READY, leg),
            RouteSegmentResult(1, "Lac", "Refuge", RouteSegmentStatus.READY, route(1_800.0)),
        ))
        assertEquals(listOf(1, 1), stages.map { it.repeats })
        assertEquals(listOf(4_200.0, 1_800.0), stages.map { it.distanceM })
        val scene = OutdoorPlanning.route(stages)
        assertEquals("6 km", scene.totalFr)
    }

    @Test fun aLegStillRunningHasNoInventedDistance() {
        val stages = OutdoorPlanningBinding.stages(RouteShape.OUT_AND_BACK, emptyList(), listOf(
            RouteSegmentResult(0, "Départ", "Retour", RouteSegmentStatus.RUNNING, route(3_000.0)),
        ))
        assertEquals(StageKind.OUT_AND_BACK, stages.single().kind)
        assertNull(stages.single().distanceM)
        assertNull(OutdoorPlanning.route(stages).totalFr)
    }

    @Test fun plannedStopsStayUnmeasuredUntilALegExists() {
        val stop = RouteWaypoint("s1", "Col", point)
        val stages = OutdoorPlanningBinding.stages(RouteShape.CIRCUIT, listOf(stop), emptyList())
        assertEquals("s1", stages.single().id)
        assertEquals(StageKind.LOOP, stages.single().kind)
        assertNull(stages.single().distanceM)
    }

    @Test fun placeHitsUseTheReceivedLabelAndDoNotInventAnArea() {
        val hits = OutdoorPlanningBinding.placeHits(listOf(PlaceResult("Annecy", point, city = null, kind = "commune")))
        assertEquals("place-0", hits.single().id)
        assertEquals("Annecy", hits.single().name)
        assertNull(hits.single().area)
    }

    @Test fun aSavedZoneKeepsItsBytesAndAStaleCurrentPackageIsSaid() {
        val zones = OutdoorPlanningBinding.zones(
            listOf(OfflineMapSummary("r", "Vercors", 1L, 2_000_000L, com.programmesport.MapBounds(0.0, 0.0, 1.0, 1.0))),
            currentRouteId = "r", outdated = true, failed = false,
        )
        assertEquals(ZoneState.STALE, zones.single().state)
        assertEquals(2_000_000L, zones.single().bytes)
    }

    private fun route(distance: Double) = RunningRoute(
        "id", "partie", point, listOf(point, point), distance, null, null,
        mode = RunMode.EASY, computedAt = 1L,
    )
}

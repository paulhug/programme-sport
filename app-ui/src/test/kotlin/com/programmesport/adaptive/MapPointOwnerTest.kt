package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class MapPointOwnerTest {
    private val stop = RouteWaypoint("arrival", "Arrivée", GeoPoint(45.0, 6.0))
    @Test fun logicalTargetSurvivesNewCallbacksButCannotCrossToAnotherWaypointOrRemovedOwner() {
        val owner = MapPointOwner("waypoint:arrival")
        repeat(3) { assertTrue(owner.available("waypoint:arrival", true, emptyList(), false)) }
        assertFalse(owner.available("waypoint:other", true, emptyList(), false))
        assertFalse(owner.available("waypoint:arrival", false, emptyList(), false))
    }
    @Test fun directMarkerPreviewRequiresTheSameCanonicalWaypointAndAnActiveEditor() {
        val owner = MapPointOwner("departure", stop)
        assertTrue(owner.available("departure", false, listOf(stop.copy()), true))
        assertFalse(owner.available("departure", false, listOf(stop.copy(point=GeoPoint(45.001, 6.0))), true))
        assertFalse(owner.available("departure", false, emptyList(), true))
        assertFalse(owner.available("departure", false, listOf(stop), false))
        assertFalse(owner.available("waypoint:other", false, listOf(stop), true))
        assertFalse(owner.available("departure", true, listOf(stop), true))
    }
}

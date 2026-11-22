package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.outdoor.OutdoorCameraPose
import org.junit.Assert.*
import org.junit.Test

class RoutePlannerMapStateTest {
    private val point=GeoPoint(48.8566,2.3522)
    private fun bind(controls:OutdoorMapControls,owner:Any,calls:MutableList<Pair<GeoPoint,Double>>) {
        controls.attachOwner(owner)
        controls.centerOn={calls+=it to requireNotNull(controls.nextCenterZoom);controls.nextCenterZoom=null}
        controls.markCenterReady(owner)
    }
    @Test fun aDestinationWaitsForReadyControlsAndIsRedeliveredOnlyToItsReplacementUntilMatchingIdle() {
        val memory=RoutePlannerMapState();val controls=OutdoorMapControls();val calls=mutableListOf<Pair<GeoPoint,Double>>()
        memory.requestCenter(point,16.5)
        memory.deliver(controls);assertTrue(calls.isEmpty());assertNotNull(memory.pendingCenter)
        val first=Any();controls.attachOwner(first)
        memory.deliver(controls);assertTrue(calls.isEmpty())
        bind(controls,first,calls);memory.deliver(controls);memory.deliver(controls)
        assertEquals(listOf(point to 16.5),calls)
        // Rotation/replaced native host before an animation has reached the destination.
        val second=Any();bind(controls,second,calls)
        controls.detachOwner(first) // old disposal cannot detach the replacement
        memory.deliver(controls)
        assertEquals(listOf(point to 16.5,point to 16.5),calls)
        val pose=OutdoorCameraPose(point,16.5,37.0,50.0)
        memory.settled(pose,first);assertNotNull(memory.pendingCenter)
        memory.settled(pose.copy(zoom=13.0),second);assertNotNull(memory.pendingCenter)
        memory.settled(pose,second);assertNull(memory.pendingCenter)
        assertEquals(pose,memory.restoredCamera(null))
        memory.deliver(controls);assertEquals(2,calls.size)
    }
    @Test fun aNewPlaceOrAGestureRetiresTheOldRequestWithoutDiscardingTheExactMarker() {
        val memory=RoutePlannerMapState();val controls=OutdoorMapControls();val calls=mutableListOf<Pair<GeoPoint,Double>>()
        val owner=Any();bind(controls,owner,calls)
        val latest=PlaceResult("SYNTHETIC exact address",GeoPoint(49.2583,4.0317),ignType="housenumber")
        memory.place.value=latest;memory.noticeVisible.value=true
        assertTrue(memory.admits(latest))
        val old=PlaceResult("SYNTHETIC old address",point)
        assertFalse(memory.admits(old));memory.reopen(old);assertSame(latest,memory.place.value)
        memory.requestCenter(point,12.0);memory.deliver(controls)
        memory.requestCenter(latest.point,16.5);memory.deliver(controls)
        memory.settled(OutdoorCameraPose(point,12.0,0.0),owner)
        assertEquals(latest.point,memory.pendingCenter!!.point)
        memory.interact();assertFalse(memory.noticeVisible.value);assertNull(memory.pendingCenter)
        assertSame(latest,memory.place.value);assertFalse(memory.admits(latest))
        memory.reopen(old);assertFalse(memory.noticeVisible.value)
        val replacement=Any();bind(controls,replacement,calls);memory.deliver(controls)
        assertEquals(2,calls.size)
        memory.noticeVisible.value=true;assertSame(latest,memory.place.value)
    }
    @Test fun recomposingTheSameRouteKeepsItsClosedPlaceCardAndRequestedAngleButARealSelectionClearsThePlace() {
        val memory=RoutePlannerMapState();assertTrue(memory.observeRoute("route"))
        val place=PlaceResult("SYNTHETIC marker",point)
        memory.place.value=place;memory.noticeVisible.value=false
        val old=OutdoorCameraPose(point,15.0,27.0,0.0)
        memory.settled(old,Any());memory.requestPerspective(50.0)
        assertFalse(memory.observeRoute("route"));assertSame(place,memory.place.value);assertFalse(memory.noticeVisible.value)
        assertEquals(old.copy(tilt=50.0),memory.restoredCamera(old.copy(zoom=5.0)))
        memory.settled(old,Any()) // cancelled old 2D idle must not undo a requested 3D view
        assertEquals(50.0,memory.restoredCamera(null)!!.tilt,0.0)
        memory.interact();val explored=old.copy(center=GeoPoint(45.0,6.0),tilt=22.0)
        memory.settled(explored,Any(),privateView=true);assertEquals(explored,memory.restoredCamera(old))
        assertTrue(memory.privateViewport)
        assertFalse(outdoorOnlineAllowed(true,memory.privateViewport,false))
        assertTrue(memory.observeRoute("new-route"));assertNull(memory.place.value)
        assertEquals(explored,memory.restoredCamera(old)) // route selection does not reset a valid camera
    }
    @Test fun dataResetAndARealNewProcessDiscardAllPlaceCameraAndAngleMemory() {
        val draft=RoutePlannerPrivateDraft();val old=draft.current
        old.map.place.value=PlaceResult("SYNTHETIC private",point)
        old.map.settled(OutdoorCameraPose(point,16.5,0.0),Any());old.map.requestCenter(point,16.5)
        old.map.requestPerspective(50.0);old.map.markPrivate()
        draft.clear()
        for(fresh in listOf(draft.current,RoutePlannerPrivateDraft().current)) {
            assertNull(fresh.map.place.value);assertFalse(fresh.map.noticeVisible.value)
            assertNull(fresh.map.pendingCenter);assertNull(fresh.map.restoredCamera(null));assertFalse(fresh.map.privateViewport)
        }
    }
}

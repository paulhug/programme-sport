package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class RoutePlannerAssistantDraftTest {
    private val origin=GeoPoint(44.123,6.456)
    private val arrival=RouteWaypoint("SYNTHETIC-arrival","SYNTHETIC chosen arrival",GeoPoint(44.145,6.49))
    private val request=RouteRequest(origin,travel=TravelMode.WALK,shape=RouteShape.POINT_TO_POINT,
        waypoints=listOf(arrival),paceSecondsPerKm=800)
    private fun route(request:RouteRequest=this.request)=RunningRoute("SYNTHETIC-route","SYNTHETIC",request.origin,
        listOf(request.origin,arrival.point),3000.0,null,2400,mode=request.mode,computedAt=0,
        closed=false,travel=request.travel,waypoints=request.waypoints,shape=request.shape)

    @Test fun completeCurrentRequestReplacesOldGeographyAndGpsProvenanceOnce() {
        val holder=RoutePlannerPrivateDraft()
        val fields=holder.current
        fields.seed(Settings(departure=GeoPoint(45.0,7.0)))
        fields.query.value="SYNTHETIC old query";fields.undoStopsJson.value="SYNTHETIC old undo"
        fields.gpsWaypointsJson.value="SYNTHETIC old GPS";fields.originFromGps.value=true
        fields.openedSavedRoute.value="SYNTHETIC old saved route"
        holder.offerAssistantRequest(request,"SYNTHETIC chosen departure")
        val result=holder.consumeAssistantRequest(request,route(),setOf("SYNTHETIC-route"))
        assertEquals(request,result!!.request)
        assertEquals(origin.lat.toString(),fields.lat.value);assertEquals(origin.lon.toString(),fields.lon.value)
        assertEquals("SYNTHETIC chosen departure",fields.startLabel.value)
        assertEquals(Codec.json.encodeToString(request.waypoints),fields.stopsJson.value)
        assertFalse(fields.originFromGps.value);assertEquals("[]",fields.gpsWaypointsJson.value)
        assertEquals("",fields.query.value);assertNull(fields.undoStopsJson.value);assertNull(fields.openedSavedRoute.value)
        assertNull(holder.pendingAssistantRequest)
        fields.startLabel.value="SYNTHETIC subsequent manual edit"
        assertNull(holder.consumeAssistantRequest(request,route(),setOf("SYNTHETIC-route")))
        assertEquals("SYNTHETIC subsequent manual edit",fields.startLabel.value)
    }

    @Test fun sameGeometryFromAnotherDoseOrSeedCannotAdoptAnOldOffer() {
        val holder=RoutePlannerPrivateDraft()
        holder.current.lat.value="SYNTHETIC old field"
        holder.offerAssistantRequest(request,"SYNTHETIC")
        assertNull(holder.consumeAssistantRequest(request.copy(seed=1),route(),setOf("SYNTHETIC-route")))
        assertEquals("SYNTHETIC old field",holder.current.lat.value)
        assertNull(holder.pendingAssistantRequest)
    }

    @Test fun retainedPartialOrAnotherSelectionCannotSeedTheForm() {
        for((selected,ids) in listOf(route() to emptySet(),route(request.copy(origin=GeoPoint(45.0,7.0))) to setOf("SYNTHETIC-route"))) {
            val holder=RoutePlannerPrivateDraft()
            holder.offerAssistantRequest(request,"SYNTHETIC")
            assertNull(holder.consumeAssistantRequest(request,selected,ids))
            assertEquals("",holder.current.lat.value)
        }
    }

    @Test fun dataResetOrProcessDeathNeverRestoresAnAssistantRequest() {
        val holder=RoutePlannerPrivateDraft()
        holder.offerAssistantRequest(request,"SYNTHETIC private departure")
        assertFalse(holder.pendingAssistantRequest.toString().contains("44.123"))
        holder.clear()
        assertNull(holder.pendingAssistantRequest)
        assertNull(holder.consumeAssistantRequest(request,route(),setOf("SYNTHETIC-route")))
        assertNull(RoutePlannerPrivateDraft().pendingAssistantRequest)
        holder.current.seed(Settings(departure=origin))
        assertEquals("",holder.current.lat.value)
    }
    @Test fun rejectedAssistantTransferKeepsTheDraftAndCannotReleaseAutomaticGpsSubstitution() {
        val holder=RoutePlannerPrivateDraft()
        val fields=holder.current
        fields.seed(Settings())
        assertTrue(fields.permitsAutomaticDeparture(false))
        holder.offerAssistantRequest(request,"Synthetic explicit departure")
        assertFalse(fields.permitsAutomaticDeparture(true))
        assertNull(holder.consumeAssistantRequest(null,null,emptySet()))
        assertNull(holder.pendingAssistantRequest)
        assertNotNull(fields.assistantTransferIssue.value)
        assertEquals("",fields.lat.value);assertEquals("",fields.lon.value)
        assertFalse(fields.permitsAutomaticDeparture(false))
        assertFalse(fields.originFromGps.value)
        holder.offerAssistantRequest(request,"Synthetic explicit departure")
        assertNotNull(holder.consumeAssistantRequest(request,route(),setOf("SYNTHETIC-route")))
        assertNull(fields.assistantTransferIssue.value)
        assertEquals(origin.lat.toString(),fields.lat.value)
        assertEquals("Synthetic explicit departure",fields.startLabel.value)
        assertFalse(fields.originFromGps.value)
    }

    @Test fun rejectingAnOfferDoesNotPromoteAnOlderManualPlaceOrGpsProvenanceIntoTheNewProposal() {
        val holder=RoutePlannerPrivateDraft()
        holder.current.seed(Settings(departure=GeoPoint(45.0,7.0),departureLabel="Previously chosen place"))
        val before=holder.current.lat.value to holder.current.lon.value
        holder.offerAssistantRequest(request,"New explicit place")
        assertNull(holder.consumeAssistantRequest(request.copy(seed=1),route(),setOf("SYNTHETIC-route")))
        assertEquals(before,holder.current.lat.value to holder.current.lon.value)
        assertEquals("Previously chosen place",holder.current.startLabel.value)
        assertNotNull(holder.current.assistantTransferIssue.value)
        assertFalse(holder.current.permitsAutomaticDeparture(false))
        holder.clear()
        assertNull(holder.current.assistantTransferIssue.value)
        assertEquals("",holder.current.lat.value)
    }

    @Test fun anExplicitManualDepartureSupersedesThePendingOfferButAnOldDraftCannotDismissANewOne() {
        val holder=RoutePlannerPrivateDraft();val original=holder.current
        holder.offerAssistantRequest(request,"Synthetic offer")
        assertTrue(holder.confirmManualDeparture(original))
        assertNull(holder.pendingAssistantRequest)
        assertNull(holder.consumeAssistantRequest(request,route(),setOf("SYNTHETIC-route")))
        holder.clear()
        holder.offerAssistantRequest(request,"New synthetic offer")
        assertFalse(holder.confirmManualDeparture(original))
        assertNotNull(holder.pendingAssistantRequest)
        assertNotNull(holder.consumeAssistantRequest(request,route(),setOf("SYNTHETIC-route")))
        assertEquals("New synthetic offer",holder.current.startLabel.value)
    }

}

package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

/** Actual RouteController/RouteService with synthetic routing responses. No Main/Android/GPS execution is claimed. */
class OutdoorAssistantRouteContinuityTest {
    private val a=GeoPoint(45.0,6.0)
    private val b=GeoPoint(45.01,6.0)
    private val request=RouteRequest(a,travel=TravelMode.WALK,shape=RouteShape.POINT_TO_POINT,
        waypoints=listOf(RouteWaypoint("end","Synthetic destination",b)))
    private fun controller(scope:CoroutineScope)=RouteController(scope,RouteService {url ->
        if("altimetrie" in url)throw java.io.IOException("Synthetic missing relief")
        """{"profile":"pedestrian","distance":${RouteMath.distance(a,b)},"geometry":{"type":"LineString","coordinates":[[6.0,45.0],[6.0,45.01]]}}"""
    })
    private suspend fun select(controller:RouteController):RunningRoute {
        controller.calculate(request)
        val state=withTimeout(20_000) {controller.state.first{!it.loading && it.currentRouteIds.isNotEmpty()}}
        val route=state.routes.first{it.id in state.currentRouteIds}
        controller.select(route,state.operation)
        return route
    }
    @Test fun onlyTheExactCurrentSelectedCalculationCarriesAnAssistantHandoffIntoThePlanner()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        try {
            val controller=controller(scope);val route=select(controller);val operation=controller.state.value.operation
            val holder=RoutePlannerPrivateDraft()
            holder.offerAssistantRequest(request,"Chosen explicit departure",controller)
            assertTrue(holder.hasCurrentAssistantTransfer(controller))
            val offered=holder.pendingAssistantRequest!!
            assertSame(operation,offered.operation)
            assertEquals(route,offered.selected)
            assertNotSame(route.points,offered.selected!!.points)
            val consumed=holder.consumeAssistantRequest(controller.plannedRequest(),controller.state.value.selected,
                controller.state.value.currentRouteIds,controller.state.value.operation)
            assertNotNull(consumed)
            assertEquals(route,controller.state.value.selected)
            assertEquals(request,controller.plannedRequest())
            assertEquals(a.lat.toString(),holder.current.lat.value)
            assertFalse(holder.current.originFromGps.value)
            assertNull(holder.pendingAssistantRequest)
        } finally {scope.cancel()}
    }
    @Test fun repeatingTheSameRequestCannotReuseThePreviousOperationProof()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        try {
            val controller=controller(scope);select(controller)
            val holder=RoutePlannerPrivateDraft()
            holder.offerAssistantRequest(request,"Chosen explicit departure",controller)
            val before=holder.pendingAssistantRequest!!
            controller.calculate(request)
            assertNotSame(before.operation,controller.state.value.operation)
            assertFalse(holder.hasCurrentAssistantTransfer(controller))
            assertNull(holder.consumeAssistantRequest(controller.plannedRequest(),controller.state.value.selected,
                controller.state.value.currentRouteIds,controller.state.value.operation))
            assertNotNull(holder.current.assistantTransferIssue.value)
            assertFalse(holder.current.permitsAutomaticDeparture(false))
        } finally {scope.cancel()}
    }
    @Test fun anUntypedOfferOrAChangedSameIdGeometryCannotKeepAnOldProgrammeRouteAlive()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        try {
            val controller=controller(scope);val selected=select(controller)
            val holder=RoutePlannerPrivateDraft()
            holder.offerAssistantRequest(request,"Legacy unproven offer")
            assertFalse(holder.hasCurrentAssistantTransfer(controller))
            holder.offerAssistantRequest(request,"Proven offer",controller)
            assertTrue(holder.hasCurrentAssistantTransfer(controller))
            val operation=controller.state.value.operation
            val changed=selected.copy(points=selected.points.dropLast(1)+GeoPoint(45.01,6.001))
            assertNull(holder.consumeAssistantRequest(request,changed,setOf(changed.id),operation))
            assertEquals("",holder.current.lat.value)
            holder.offerAssistantRequest(request,"Proven offer",controller)
            controller.showSaved(changed)
            assertFalse(holder.hasCurrentAssistantTransfer(controller))
        } finally {scope.cancel()}
    }
    @Test fun aFailedNewHandoffWithdrawsTheOlderOfferInsteadOfSilentlyReusingItsPlace()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        try {
            val controller=controller(scope);select(controller)
            val holder=RoutePlannerPrivateDraft()
            holder.offerAssistantRequest(request,"Earlier proven departure",controller)
            assertTrue(holder.hasCurrentAssistantTransfer(controller))
            holder.offerAssistantRequest(request.copy(seed=99),"New request which is no longer current",controller)
            assertNull(holder.pendingAssistantRequest)
            assertFalse(holder.hasCurrentAssistantTransfer(controller))
            assertNotNull(holder.current.assistantTransferIssue.value)
            assertFalse(holder.current.permitsAutomaticDeparture(false))
            assertEquals("",holder.current.lat.value)
        } finally {scope.cancel()}
    }

}

package com.programmesport

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class RouteControllerG49Test {
    @Test fun theExistingControllerReadsOnlyTheCurrentlySelectedRouteWithoutAnyNetwork()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val controller=RouteController(scope,RouteService {error("network forbidden")})
        val a=GeoPoint(45.0,6.0,1000.0);val b=a.copy(lat=45.001,elevation=1010.0)
        val route=RunningRoute("read-a","A",a,listOf(a,b),RouteMath.distance(a,b),null,null,mode=RunMode.EASY,computedAt=1)
        try {
            controller.showSaved(route)
            val reading=controller.selectedPlanReading()!!
            assertEquals(route,reading.first)
            assertEquals(10.0,reading.second.ascent.value!!,0.1)
            assertEquals(OutingFigures.Kind.NOT_CALCULABLE,reading.second.duration.kind)
            val next=route.copy(id="read-b",ascentM=55.0)
            controller.showSaved(next)
            assertEquals(next,controller.selectedPlanReading()!!.first)
            controller.invalidate()
            assertNull(controller.selectedPlanReading())
        } finally {scope.cancel()}
    }
}

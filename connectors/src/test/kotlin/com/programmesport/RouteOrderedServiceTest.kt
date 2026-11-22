package com.programmesport

import java.net.URLDecoder
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class RouteOrderedServiceTest {
    private val a=GeoPoint(44.66,6.77)
    private val b=RouteMath.destination(a,400.0,90.0)
    private val c=RouteMath.destination(b,400.0,180.0)
    private val request=RouteRequest(a,shape=RouteShape.ORDERED,waypoints=listOf(RouteWaypoint("b","B",b),RouteWaypoint("c","C",c)))
    private fun response(from:GeoPoint,to:GeoPoint)=buildJsonObject {
        put("profile","pedestrian");put("distance",RouteMath.distance(from,to))
        putJsonObject("geometry") { put("type","LineString");putJsonArray("coordinates") { listOf(from,to).forEach { p->addJsonArray { add(p.lon);add(p.lat) } } } }
    }.toString()

    @Test fun controllerKeepsOrderedDestinationAndValidatesEachLegWithoutLoopTarget()=runBlocking {
        val urls=mutableListOf<String>()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val controller=RouteController(scope,RouteService { url->
            val decoded=URLDecoder.decode(url,"UTF-8");urls+=decoded
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC optional relief unavailable")
            if("start=${a.lon},${a.lat}" in decoded)response(a,b) else response(b,c)
        })
        try {
            controller.calculate(request)
            val s=controller.state.value
            assertNull(s.error);assertEquals(1,s.routes.size);assertEquals(1,s.attempts.size)
            assertFalse(s.selected!!.closed);assertEquals("Trek multiétapes",s.selected!!.name)
            assertTrue(urls.first().contains("end=${b.lon},${b.lat}"));assertFalse(urls.first().contains("intermediates=${b.lon},${b.lat}"))
            assertEquals(4,urls.size);assertTrue(s.selected!!.notes.any { it.contains("indisponible") })
            assertEquals(2,s.segments.size);assertTrue(s.segments.all { it.status==RouteSegmentStatus.READY })
            assertEquals(listOf(listOf(a,b),listOf(b,c)),s.selected!!.segments)
            assertEquals(800.0,s.selected!!.distanceM,0.1)
        } finally { scope.cancel() }
    }

    @Test fun failedLegIsNamedAndRetryReusesGoodGeometryWithoutAnotherNetworkCall()=runBlocking {
        var broken=true;var firstCalls=0;var secondCalls=0
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val controller=RouteController(scope,RouteService { url->
            val decoded=URLDecoder.decode(url,"UTF-8")
            if("altimetrie" in url)throw java.io.IOException("No relief")
            if("start=${a.lon},${a.lat}" in decoded) { firstCalls++;response(a,b) }
            else { secondCalls++;if(broken)throw java.io.IOException("No route");response(b,c) }
        })
        try {
            controller.calculate(request)
            val partial=controller.state.value
            assertNotNull(partial.error);assertTrue(partial.canRetry);assertEquals(1,partial.routes.size)
            assertEquals("B",partial.segments[1].from);assertEquals("C",partial.segments[1].to)
            assertEquals(RouteSegmentStatus.FAILED,partial.segments[1].status)
            assertEquals(listOf(a,b),partial.routes.single().points)
            broken=false;controller.retry()
            val complete=controller.state.value
            assertNull(complete.error);assertEquals(1,firstCalls);assertEquals(2,secondCalls)
            assertTrue(complete.segments.first().reused);assertEquals(1,complete.routes.size)
            assertEquals(800.0,complete.selected!!.distanceM,0.1)
        } finally { scope.cancel() }
    }

    @Test fun editedLastStopReusesTheUnchangedFirstLeg()=runBlocking {
        var firstCalls=0
        val d=RouteMath.destination(b,500.0,180.0)
        var destination=c
        val service=RouteService { url->
            val decoded=URLDecoder.decode(url,"UTF-8")
            if("altimetrie" in url)throw java.io.IOException("No relief")
            if("start=${a.lon},${a.lat}" in decoded) { firstCalls++;response(a,b) } else response(b,destination)
        }
        service.compute(request);destination=d
        val changed=service.compute(request.copy(waypoints=request.waypoints.dropLast(1)+RouteWaypoint("d","D",d))).single()
        assertEquals(1,firstCalls);assertEquals(d,changed.points.last());assertEquals(900.0,changed.distanceM,0.1)
    }

    @Test fun aSuccessfulLaterLegRemainsAPartialRouteWithItsOwnOrigin()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val controller=RouteController(scope,RouteService { url ->
            val decoded=URLDecoder.decode(url,"UTF-8")
            if("altimetrie" in url || "start=${a.lon},${a.lat}" in decoded)
                throw java.io.IOException("SYNTHETIC first leg unavailable")
            response(b,c)
        })
        try {
            controller.calculate(request)
            val partial=controller.state.value
            assertNotNull(partial.error)
            assertEquals(RouteSegmentStatus.FAILED,partial.segments[0].status)
            assertEquals(RouteSegmentStatus.READY,partial.segments[1].status)
            val leg=partial.routes.single()
            assertEquals(listOf(b,c),leg.points)
            assertEquals(b,leg.origin)
            assertEquals(RouteShape.POINT_TO_POINT,leg.shape)
            assertEquals(listOf(c),leg.waypoints.map { it.point })
            assertTrue(leg.name.contains("B → C"))
            assertNull(RouteFreshness.publishable(leg,RouteFreshness.Request(
                request.origin,request.waypoints,request.shape,request.travel,
            )))
            controller.invalidate()
            assertTrue(controller.state.value.routes.isEmpty())
            assertTrue(controller.state.value.segments.isEmpty())
        } finally { scope.cancel() }
    }

    @Test fun autocompleteDisambiguatesAndBiasesNearbyWithoutInventingCoordinates()=runBlocking {
        var seen=""
        val service=RouteService { if(it.contains("photon.komoot.io")) return@RouteService """{"features":[]}"""; seen=URLDecoder.decode(it,"UTF-8");"""{"status":"OK","results":[{"x":6.811687,"y":44.61678,"names":["Lac Sainte-Anne"],"city":"Ceillac","zipcode":"05600","kind":"lac"},{"x":181,"y":95,"names":["Invalid"]}]}""" }
        val places=service.search("Lac Sainte-Anne",around=GeoPoint(44.667,6.777),autocomplete=true)
        assertEquals("Lac Sainte-Anne — Ceillac, 05600, France",places.single().label)
        assertEquals(6.811687,places.single().point.lon,0.0)
        assertTrue(seen.contains("lonlat=6.777,44.667"));assertTrue(seen.contains("maximumResponses=15"))
    }
    @Test fun sameWaypointIdWithNewCoordinatesRejectsLateOldGeometryAfterInvalidation()=runBlocking {
        val oldResponse=CompletableDeferred<Unit>()
        val d=RouteMath.destination(b,500.0,180.0)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val controller=RouteController(scope,RouteService { url ->
            val decoded=URLDecoder.decode(url,"UTF-8")
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC no relief")
            if("start=${a.lon},${a.lat}" in decoded)response(a,b)
            else if("end=${c.lon},${c.lat}" in decoded) {
                withContext(NonCancellable) { oldResponse.await() };response(b,c)
            } else response(b,d)
        })
        try {
            controller.calculate(request)
            assertTrue(controller.state.value.loading)
            controller.invalidate()
            assertNull(controller.state.value.selected)
            controller.calculate(request.copy(waypoints=request.waypoints.dropLast(1)+request.waypoints.last().copy(point=d)))
            val fresh=controller.state.value.selected!!
            assertEquals(d,fresh.points.last())
            oldResponse.complete(Unit);yield()
            assertEquals(fresh,controller.state.value.selected)
            assertEquals(d,controller.state.value.segments.last().route!!.points.last())
        } finally { oldResponse.complete(Unit);scope.cancel() }
    }
    @Test fun aFailedOrPartialReplacementDoesNotDiscardTheExplicitlyRetainedRoute() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val retained = RunningRoute("SYNTHETIC-retained", "Parcours conservé", a, listOf(a, c),
            RouteMath.distance(a, c), null, null, mode=RunMode.EASY, computedAt=System.currentTimeMillis(),
            shape=RouteShape.POINT_TO_POINT, waypoints=listOf(RouteWaypoint("c", "C", c)))
        val controller = RouteController(scope, RouteService { url ->
            if ("altimetrie" in url || "start=${a.lon},${a.lat}" in URLDecoder.decode(url, "UTF-8"))
                throw java.io.IOException("SYNTHETIC missing leg")
            response(b, c)
        })
        try {
            controller.showSaved(retained)
            controller.calculate(request)
            val result = controller.state.value
            assertNotNull(result.error)
            assertEquals(retained, result.selected)
            assertEquals(RouteProposalKind.RETAINED, result.kind(retained))
            assertTrue(result.currentRouteIds.isEmpty())
            assertTrue(result.routes.any { it.id == retained.id })
            assertEquals(listOf(b, c), result.segments[1].route!!.points)
            assertNull("the previous route is not the new request", controller.plannedRequest())
            controller.selectSegment(1)
            assertEquals(RouteProposalKind.PARTIAL, controller.state.value.kind(controller.state.value.selected!!))
            assertEquals(listOf(b, c), controller.state.value.selected!!.points)
            controller.invalidate()
            assertNull(controller.state.value.selected)
        } finally { scope.cancel() }
    }
    @Test fun anAutomaticallyDisplayedCompleteRouteSurvivesAFailedNewCalculation() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var broken = false
        val controller = RouteController(scope, RouteService { url ->
            if ("altimetrie" in url) throw java.io.IOException("SYNTHETIC no relief")
            if ("start=${a.lon},${a.lat}" in URLDecoder.decode(url, "UTF-8")) response(a, b)
            else if (broken) throw java.io.IOException("SYNTHETIC second leg unavailable") else response(b, c)
        })
        try {
            controller.calculate(request)
            val previous = requireNotNull(controller.state.value.selected)
            broken = true
            val moved = c.copy(lat = c.lat + .001)
            controller.calculate(request.copy(waypoints = request.waypoints.dropLast(1) + RouteWaypoint("c", "C", moved)))
            assertNotNull(controller.state.value.error)
            assertEquals(previous, controller.state.value.selected)
            assertEquals(previous, controller.state.value.routes.first { it.id == previous.id })
        } finally { scope.cancel() }
    }
}

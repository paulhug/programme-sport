package com.programmesport

import java.util.ArrayDeque
import java.net.URLDecoder
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Real RouteService/controller with a deterministic, deliberately non-cooperative transport. */
class RouteOperationOwnershipTest {
    private class Queue:CoroutineDispatcher() {
        val tasks=ArrayDeque<Runnable>()
        override fun dispatch(context:CoroutineContext,block:Runnable){tasks.addLast(block)}
        fun drain(){while(tasks.isNotEmpty())tasks.removeFirst().run()}
    }
    private val a=GeoPoint(44.66,6.77)
    private val b=RouteMath.destination(a,400.0,90.0)
    private val c=RouteMath.destination(a,600.0,180.0)
    private val d=RouteMath.destination(a,500.0,270.0)
    private fun request(vararg points:GeoPoint)=RouteRequest(a,shape=if(points.size==1)RouteShape.POINT_TO_POINT else RouteShape.ORDERED,
        waypoints=points.mapIndexed {i,p->RouteWaypoint("stop-$i","Stop $i",p)})
    private fun points(url:String):Pair<GeoPoint,GeoPoint> {
        val decoded=URLDecoder.decode(url,"UTF-8")
        fun point(key:String):GeoPoint {
            val xy=Regex("[?&]$key=([^&]+)").find(decoded)!!.groupValues[1].split(',').map(String::toDouble)
            return GeoPoint(xy[1],xy[0])
        }
        return point("start") to point("end")
    }
    private fun response(from:GeoPoint,to:GeoPoint)="""{"profile":"pedestrian","distance":${RouteMath.distance(from,to)},"geometry":{"type":"LineString","coordinates":[[${from.lon},${from.lat}],[${to.lon},${to.lat}]]}}"""

    @Test fun oldCancelAndDismissControlsCannotStopTheNewRequestAndInvertedCompletionCannotRestoreItsOldVia() {
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val pending=mutableListOf<Pair<Pair<GeoPoint,GeoPoint>,Continuation<String>>>()
        val controller=RouteController(scope,RouteService {url->
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC relief unavailable")
            val geometry=points(url);suspendCoroutine {pending+=geometry to it}
        })
        try {
            controller.calculate(request(b));val old=controller.state.value.operation
            queue.drain();assertEquals(1,pending.size)
            controller.calculate(request(c));val current=controller.state.value.operation
            assertNotSame(old,current);assertTrue(controller.state.value.segments.isEmpty())
            assertNull(controller.requestFor(old));assertEquals(request(c),controller.requestFor(current))
            queue.drain();assertEquals(2,pending.size)
            controller.cancel(old);controller.dismissPlaces(old);controller.retry(old)
            assertTrue(controller.state.value.loading);assertSame(current,controller.state.value.operation)
            pending[1].second.resume(response(a,c));queue.drain()
            val selected=controller.state.value.selected!!
            assertEquals(c,selected.waypoints.single().point)
            assertEquals(request(c),controller.plannedRequest())
            pending[0].second.resume(response(a,b));queue.drain()
            assertEquals(selected,controller.state.value.selected)
            assertEquals(request(c),controller.plannedRequest())
            assertFalse(controller.state.value.loading)
        } finally {scope.cancel();queue.drain()}
    }

    @Test fun aPlacesDismissCannotCancelAnIndependentCalculationAndCurrentIdentityIsRetiredBeforeDispatch() {
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        var hold=false;var delayed:Continuation<String>?=null
        val controller=RouteController(scope,RouteService {url->
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC relief unavailable")
            val (from,to)=points(url)
            if(hold)suspendCoroutine {delayed=it} else response(from,to)
        })
        try {
            controller.calculate(request(b));queue.drain()
            assertTrue(controller.state.value.currentRouteIds.isNotEmpty())
            hold=true;controller.calculate(request(c))
            assertTrue(controller.state.value.currentRouteIds.isEmpty())
            assertTrue(controller.state.value.segments.isEmpty());assertNull(controller.plannedRequest())
            val current=controller.state.value.operation
            assertEquals(request(c),controller.requestFor(current))
            controller.dismissPlaces()
            assertSame(current,controller.state.value.operation);assertTrue(controller.state.value.loading)
            queue.drain();assertNotNull(delayed)
            controller.cancel(current);assertFalse(controller.state.value.loading)
            delayed!!.resume(response(a,c));queue.drain()
            assertNull(controller.plannedRequest())
            assertTrue(controller.state.value.currentRouteIds.isEmpty())
        } finally {scope.cancel();queue.drain()}
    }

    @Test fun requestWaypointsAndTheReturnedRequestAreSnapshotsRatherThanMutableAliases() {
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val controller=RouteController(scope,RouteService {url->
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC relief unavailable")
            val(from,to)=points(url);response(from,to)
        })
        val stops=mutableListOf(RouteWaypoint("via","B",b),RouteWaypoint("arrival","C",c))
        val source=RouteRequest(a,shape=RouteShape.ORDERED,waypoints=stops)
        try {
            controller.calculate(source)
            stops[0]=RouteWaypoint("via","Corrected to D",d)
            queue.drain()
            assertEquals(b,controller.state.value.selected!!.waypoints.first().point)
            val returned=controller.plannedRequest()!!
            assertEquals(b,returned.waypoints.first().point)
            // A returned mutable JVM List implementation is not the controller's retained proof.
            (returned.waypoints as MutableList<RouteWaypoint>)[0]=RouteWaypoint("via","D",d)
            assertEquals(b,controller.plannedRequest()!!.waypoints.first().point)
        } finally {scope.cancel();queue.drain()}
    }

    @Test fun aRemovedOrCorrectedWaypointCannotBeSelectedByAnOldSegmentIndexOrReusedRouteId() {
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val controller=RouteController(scope,RouteService {url->
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC relief unavailable")
            val(from,to)=points(url);response(from,to)
        })
        try {
            controller.calculate(request(b,c));queue.drain()
            val oldOperation=controller.state.value.operation
            val oldLeg=controller.state.value.segments[1].route!!
            controller.calculate(request(d,c));queue.drain()
            val complete=controller.state.value.selected!!;val current=controller.state.value.operation
            controller.selectSegment(1,oldOperation,oldLeg)
            controller.selectSegment(1,current,oldLeg)
            assertEquals(complete,controller.state.value.selected)
            controller.calculate(request(c));queue.drain()
            val reduced=controller.state.value.selected!!
            controller.selectSegment(1,current,oldLeg)
            assertEquals(reduced,controller.state.value.selected)
            val changed=reduced.copy(name="same id, corrected geometry",points=listOf(a,d,c),segments=listOf(listOf(a,d,c)))
            val other=changed.copy(id="other",name="Explicit other")
            controller.showImported(listOf(changed,other))
            val imported=controller.state.value.operation
            controller.select(other,imported)
            controller.select(reduced) // old identical id must not select the newer geometry in that row
            assertEquals(other,controller.state.value.selected)
            controller.select(changed,imported);assertEquals(changed,controller.state.value.selected)
        } finally {scope.cancel();queue.drain()}
    }

    @Test fun anUnsearchableNewIntentionActuallyCancelsTheOldBackendCalculation() {
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        var delayed:Continuation<String>?=null
        val controller=RouteController(scope,RouteService {url->
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC relief unavailable")
            suspendCoroutine {delayed=it}
        })
        try {
            controller.calculate(request(b));queue.drain();assertNotNull(delayed)
            controller.inquire(AtlasChoice.Intention(AtlasChoice.Discipline.ROAD_RUN,a,shape=RouteShape.ORDERED,waypoints=emptyList()))
            assertFalse(controller.atlasPublication.value!!.projection.searchable)
            assertFalse(controller.state.value.loading);assertNull(controller.plannedRequest())
            assertEquals(RouteOperation.Kind.IDLE,controller.state.value.operation!!.kind)
            delayed!!.resume(response(a,b));queue.drain()
            assertTrue(controller.state.value.routes.isEmpty())
            assertTrue(controller.state.value.currentRouteIds.isEmpty())
        } finally {scope.cancel();queue.drain()}
    }
    @Test fun aRetryFromAnOldErrorCannotStartTheNewerRequestsRetryEvenWhenBothOperationsHaveFinished() {
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val urls=mutableListOf<String>()
        val controller=RouteController(scope,RouteService {url->urls+=url;throw java.io.IOException("SYNTHETIC route unavailable")})
        try {
            controller.calculate(request(b));queue.drain()
            val old=controller.state.value.operation
            assertTrue(controller.state.value.canRetry)
            controller.calculate(request(c));queue.drain()
            val current=controller.state.value.operation;val before=urls.size
            assertTrue(controller.state.value.canRetry)
            controller.retry(old);queue.drain()
            assertEquals(before,urls.size);assertSame(current,controller.state.value.operation)
            controller.retry(current);queue.drain()
            assertTrue(urls.size>before);assertNotSame(current,controller.state.value.operation)
            assertTrue(URLDecoder.decode(urls[before],"UTF-8").contains("end=${c.lon},${c.lat}"))
        } finally {scope.cancel();queue.drain()}
    }

}

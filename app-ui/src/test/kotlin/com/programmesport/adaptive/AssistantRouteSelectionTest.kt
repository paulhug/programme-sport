package com.programmesport.adaptive

import com.programmesport.*
import java.net.URLDecoder
import java.util.ArrayDeque
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Actual controller/service; only routing provider responses are synthetic, with no network. */
class AssistantRouteSelectionTest {
    private class Queue : CoroutineDispatcher() {
        val tasks = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { tasks.addLast(block) }
        fun drain() { while (tasks.isNotEmpty()) tasks.removeFirst().run() }
    }
    private val a = GeoPoint(44.66, 6.77)
    private val b = RouteMath.destination(a, 400.0, 90.0)
    private val c = RouteMath.destination(a, 600.0, 180.0)
    private fun request(point: GeoPoint) = RouteRequest(a, shape = RouteShape.POINT_TO_POINT,
        waypoints = listOf(RouteWaypoint("arrival", "Arrival", point)))
    private fun service() = RouteService { url ->
        if ("altimetrie" in url) throw java.io.IOException("SYNTHETIC relief unavailable")
        val decoded = URLDecoder.decode(url, "UTF-8")
        fun point(key: String): GeoPoint {
            val xy = Regex("[?&]$key=([^&]+)").find(decoded)!!.groupValues[1].split(',').map(String::toDouble)
            return GeoPoint(xy[1], xy[0])
        }
        val from = point("start"); val to = point("end")
        """{"profile":"pedestrian","distance":${RouteMath.distance(from, to)},"geometry":{"type":"LineString","coordinates":[[${from.lon},${from.lat}],[${to.lon},${to.lat}]]}}"""
    }

    @Test fun currentCandidateCanBeChosenBehindARetainedOldSelectionUsingItsOwnRequestProof() {
        val queue = Queue(); val scope = CoroutineScope(SupervisorJob() + queue)
        val controller = RouteController(scope, service())
        try {
            controller.calculate(request(b)); queue.drain()
            val old = controller.state.value.selected!!
            controller.select(old, controller.state.value.operation)
            controller.calculate(request(c)); queue.drain()
            val operation = controller.state.value.operation
            val current = controller.state.value.routes.first { it.id in controller.state.value.currentRouteIds }
            assertEquals(old, controller.state.value.selected)
            assertNull(controller.plannedRequest())
            assertEquals(request(c), controller.requestFor(operation))
            assertTrue(selectAssistantRoute(controller, current, request(c), operation))
            assertEquals(current, controller.state.value.selected)
            assertEquals(request(c), controller.plannedRequest())
        } finally { scope.cancel(); queue.drain() }
    }

    @Test fun anOldRenderedOperationCannotReplaceANewerSelectionEvenForTheSameRequest() {
        val queue = Queue(); val scope = CoroutineScope(SupervisorJob() + queue)
        val controller = RouteController(scope, service())
        try {
            controller.calculate(request(b)); queue.drain()
            val oldOperation = controller.state.value.operation
            val oldRoute = controller.state.value.selected!!
            controller.calculate(request(b)); queue.drain()
            val before = controller.state.value.selected
            assertFalse(selectAssistantRoute(controller, oldRoute, request(b), oldOperation))
            assertEquals(before, controller.state.value.selected)
            assertFalse(controller.isCurrent(oldOperation))
        } finally { scope.cancel(); queue.drain() }
    }

    @Test fun exactCandidateEqualityIsRequiredEvenWhenAnotherSelectedRouteAlreadyHasTheExpectedRequest() {
        val queue = Queue(); val scope = CoroutineScope(SupervisorJob() + queue)
        val controller = RouteController(scope, service())
        try {
            controller.calculate(request(b)); queue.drain()
            val route = controller.state.value.selected!!
            val operation = controller.state.value.operation
            assertEquals(request(b), controller.plannedRequest())
            assertFalse(selectAssistantRoute(controller, route.copy(name = "SYNTHETIC stale candidate"), request(b), operation))
            assertEquals(route, controller.state.value.selected)
            assertFalse(selectAssistantRoute(controller, route, request(c), operation))
            assertEquals(route, controller.state.value.selected)
        } finally { scope.cancel(); queue.drain() }
    }
}

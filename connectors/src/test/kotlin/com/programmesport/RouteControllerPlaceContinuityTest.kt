package com.programmesport

import java.util.ArrayDeque
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class RouteControllerPlaceContinuityTest {
    private class Queue : CoroutineDispatcher() {
        val tasks = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { tasks.addLast(block) }
        fun drain() { while (tasks.isNotEmpty()) tasks.removeFirst().run() }
    }
    private fun response(name: String, longitude: Double) = """{"features":[{"geometry":{"type":"Point","coordinates":[$longitude,45.0]},"properties":{"label":"$name","name":"$name","city":"Ville synthétique","type":"street"}}]}"""

    @Test fun newQueryRetiresOldPlacesBeforeItsCoroutineRunsAndOldNetworkCannotReplaceIt() {
        val queue = Queue()
        val scope = CoroutineScope(SupervisorJob() + queue)
        var oldResponse: Continuation<String>? = null
        val controller = RouteController(scope, RouteService { url ->
            if (url.contains("photon.komoot.io")) """{"features":[]}""" // recherche mondiale parallèle : rien hors de France ici
            else if (url.contains("q=ancienne")) suspendCoroutine { oldResponse = it }
            else response("Lieu nouveau", 6.2)
        })
        try {
            controller.search("initiale", false)
            queue.drain()
            assertEquals("Lieu nouveau — Ville synthétique, France", controller.state.value.places.single().label)
            controller.search("ancienne", false)
            assertTrue("Old hits are gone before launch dispatch", controller.state.value.places.isEmpty())
            queue.drain()
            assertNotNull(oldResponse)
            controller.search("nouvelle", false)
            queue.drain()
            val fresh = controller.state.value.places.single()
            assertEquals(6.2, fresh.point.lon, 0.0)
            // Deliberately non-cooperative transport: publication still belongs to the retired request.
            oldResponse!!.resume(response("Ancien résultat tardif", 6.9))
            queue.drain()
            assertEquals(listOf(fresh), controller.state.value.places)
            assertFalse(controller.state.value.loading)
        } finally { scope.cancel(); queue.drain() }
    }

    @Test fun closingLookupRetiresLateResponseAndRetryWhileKeepingTheExactSelectedGeometry() {
        val queue = Queue()
        val scope = CoroutineScope(SupervisorJob() + queue)
        var delayed: Continuation<String>? = null
        val controller = RouteController(scope, RouteService { suspendCoroutine { delayed = it } })
        val origin = GeoPoint(45.0, 6.0)
        val route = RunningRoute("chosen", "Synthétique", origin,
            listOf(origin, GeoPoint(45.001,6.001)), 140.0, null, null, mode = RunMode.EASY, computedAt = 1)
        try {
            controller.showSaved(route)
            controller.search("ancienne", false)
            queue.drain()
            controller.dismissPlaces()
            delayed!!.resume(response("Lieu tardif", 6.9))
            queue.drain()
            assertEquals(route, controller.state.value.selected)
            assertEquals(listOf(route), controller.state.value.routes)
            assertTrue(controller.state.value.places.isEmpty())
            assertFalse(controller.state.value.canRetry)
            assertFalse(controller.state.value.loading)
            controller.retry()
            assertTrue(queue.tasks.isEmpty())
        } finally { scope.cancel(); queue.drain() }
    }
}

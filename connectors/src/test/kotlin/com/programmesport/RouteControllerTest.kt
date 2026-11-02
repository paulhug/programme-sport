package com.programmesport

import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class RouteControllerTest {
    private val origin = GeoPoint(48.8674, 2.3637)
    private val request = RouteRequest(origin, distanceM = 2500.0, seed = 8)
    private val fixture =
        javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()

    private fun circle(bearing: Double, radius: Double): String {
        // Synthetic network geometry used only to test selection while results are sorted.
        val center = RouteMath.destination(origin, radius, bearing)
        val points = (0..60).map { RouteMath.destination(center, radius, bearing + 180 + it * 6) }
        return buildJsonObject {
            put("profile", "pedestrian")
            put("distance", points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) })
            putJsonObject("geometry") {
                put("type", "LineString")
                putJsonArray("coordinates") {
                    points.forEach { p ->
                        addJsonArray {
                            add(p.lon)
                            add(p.lat)
                        }
                    }
                }
            }
        }
            .toString()
    }

    /** Stall the real publication boundary while the user invalidates the route. */
    @Test fun anInFlightPublicationCannotRestoreGeometryAfterInvalidation() {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val controller=RouteController(scope,RouteService { error("NO_NETWORK_EXPECTED") })
        val route=RunningRoute("stale-publication","SYNTHETIC",origin,listOf(origin,origin.copy(lat=origin.lat+.01)),1110.0,null,null,mode=RunMode.TRAIL,computedAt=1)
        controller.showSaved(route)
        val generation=controller.javaClass.getDeclaredField("generation").apply { isAccessible=true }.getLong(controller)
        val boundary=controller.javaClass.getDeclaredMethod("update",java.lang.Long.TYPE,kotlin.jvm.functions.Function1::class.java).apply { isAccessible=true }
        val entered=java.util.concurrent.CountDownLatch(1)
        val release=java.util.concurrent.CountDownLatch(1)
        val invalidatorDone=java.util.concurrent.CountDownLatch(1)
        val first=java.util.concurrent.atomic.AtomicBoolean(true)
        val error=java.util.concurrent.atomic.AtomicReference<Throwable?>()
        val change:(PlannerState)->PlannerState = { state ->
            if(first.getAndSet(false)) { entered.countDown();check(release.await(5,java.util.concurrent.TimeUnit.SECONDS)) }
            state.copy(routes=listOf(route),selected=route)
        }
        val publisher=kotlin.concurrent.thread { try { boundary.invoke(controller,generation,change) } catch(t:Throwable) { error.set(t) } }
        var invalidator:Thread?=null
        try {
            assertTrue(entered.await(5,java.util.concurrent.TimeUnit.SECONDS))
            invalidator=kotlin.concurrent.thread { try { controller.invalidate() } finally { invalidatorDone.countDown() } }
            // Both serialised and immediate invalidation are allowed; the final durable UI truth is empty.
            invalidatorDone.await(1,java.util.concurrent.TimeUnit.SECONDS)
        } finally {
            release.countDown();publisher.join(5000);invalidator?.join(5000);scope.cancel()
        }
        assertFalse(publisher.isAlive);assertFalse(invalidator?.isAlive==true)
        error.get()?.let { throw AssertionError("Publication failed",it) }
        assertTrue("An obsolete geometry crossed the generation boundary",controller.state.value.routes.isEmpty())
        assertNull(controller.state.value.selected)
    }

    @Test
    fun searchingAgainAddsMissingLoopsWithoutLosingTheSelectionOrDuplicatingKnownGeometry() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var round = 0
            var calls = 0
            val controller =
                RouteController(
                    scope,
                    RouteService {
                        calls++
                        when (round) {
                            0 -> fixture
                            1 -> circle(100.0, 398.0)
                            2 -> throw MapServiceUnavailable("Service momentanément occupé")
                            else -> awaitCancellation()
                        }
                    },
                )
            try {
                controller.calculate(request)
                val first = controller.state.value.selected!!
                assertEquals(1, controller.state.value.routes.size)
                round = 1
                controller.calculate(request.copy(seed = request.seed + 1))
                assertEquals(2, controller.state.value.routes.size)
                assertEquals(first.id, controller.state.value.selected!!.id)
                assertEquals(
                    setOf("Boucle 1", "Boucle 2"),
                    controller.state.value.routes.map { it.name }.toSet(),
                )
                val retained = controller.state.value.routes.associate { it.name to it.id }
                controller.retry() // The same geometry arrives with a new server-side local UUID.
                assertEquals(
                    RouteAttemptStatus.DUPLICATE,
                    controller.state.value.attempts.first().status,
                )
                assertEquals(retained, controller.state.value.routes.associate { it.name to it.id })
                round = 2
                controller.retry()
                assertEquals(2, controller.state.value.routes.size)
                assertEquals(first.id, controller.state.value.selected!!.id)
                assertNotNull(controller.state.value.error)
                assertEquals(
                    RouteAttemptStatus.INTERRUPTED,
                    controller.state.value.attempts.first().status,
                )
                assertTrue(
                    controller.state.value.attempts.drop(1).all {
                        it.status == RouteAttemptStatus.NOT_TRIED
                    }
                )
                round = 3
                controller.calculate(request.copy(distanceM = 10000.0))
                // A different pending request must not erase the valid route already displayed.
                assertEquals(listOf(first.id), controller.state.value.routes.map { it.id })
                assertEquals(first.id, controller.state.value.selected!!.id)
                assertNull("the previous loop is not the new 10 km request", controller.plannedRequest())
                controller.cancel()
                assertEquals(17, calls)
            } finally {
                scope.cancel()
            }
        }

    @Test fun onlyTheTwelveNewestAlternativesRemainAcrossFiftyComputationsAndParameterChanges() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var round = 0
        val controller = RouteController(scope, RouteService { circle(round * 6.5, 398.0) })
        val arrivals = mutableListOf<String>()
        try {
            assertTrue(controller.state.value.routes.isEmpty())
            repeat(50) { n ->
                round = n
                controller.calculate(request.copy(seed = n))
                val newest = controller.state.value.routes.first { it.id !in arrivals }
                arrivals += newest.id
                assertEquals(minOf(n + 1, 12), controller.state.value.routes.size)
                assertEquals(arrivals.takeLast(12).toSet(), controller.state.value.routes.map { it.id }.toSet())
                assertTrue(controller.state.value.selected!!.id in controller.state.value.routes.map { it.id })
            }
            assertTrue(controller.state.value.alternativesRemoved > 0)
            val kept = controller.state.value.routes.map { it.id }.toSet()
            controller.retry()
            assertEquals(kept, controller.state.value.routes.map { it.id }.toSet())
            controller.calculate(request.copy(distanceM = 2600.0))
            assertEquals(1, controller.state.value.routes.size)
            assertEquals(0, controller.state.value.alternativesRemoved)
            controller.calculate(request)
            assertEquals(1, controller.state.value.routes.size)
            // A new process/controller never silently recovers an unpersisted parameter cache.
            val fresh = RouteController(scope, RouteService { error("no request") })
            assertTrue(fresh.state.value.routes.isEmpty())
        } finally { scope.cancel() }
    }

    @Test
    fun aSharedCorridorDoesNotEraseADistinctBranchAndAnIdenticalReversePathIsMerged() {
        val route = RouteMath.parseRoute(fixture, request, 10)
        val branch =
            route.copy(
                id = "branch",
                points =
                    route.points.mapIndexed { index, p ->
                        if (index == route.points.size / 2) p.copy(lon = p.lon + .001) else p
                    },
            )
        assertFalse(RouteCollection.samePath(route, branch))
        val both = RouteCollection.merge(emptyList(), listOf(route, branch), request)
        assertEquals(2, both.size)
        val reverse = route.copy(id = "new-id", points = route.points.reversed(), computedAt = 20)
        val merged = RouteCollection.merge(both, listOf(reverse), request)
        assertEquals(2, merged.size)
        assertEquals(route.id, merged.first { it.computedAt == 20L }.id)
        assertEquals("Boucle 1", merged.first { it.computedAt == 20L }.name)
    }

    @Test
    fun everyOrientationHasAnOutcomeWhenRoutesAreRejectedRepeatedOrInterrupted() = runBlocking {
        val outcomes = mutableMapOf<Int, RouteAttempt>()
        var calls = 0
        val service = RouteService {
            when (++calls) {
                1 -> throw IllegalArgumentException("Passage restreint")
                2 -> fixture
                3 -> fixture
                4 -> throw MapCandidateInterrupted("Tentative interrompue")
                else -> circle(100.0, 398.0)
            }
        }
        val routes = service.compute(request, onAttempt = { outcomes[it.index] = it })
        assertEquals(2, routes.size)
        assertEquals(
            listOf(
                RouteAttemptStatus.REJECTED,
                RouteAttemptStatus.FOUND,
                RouteAttemptStatus.DUPLICATE,
                RouteAttemptStatus.INTERRUPTED,
                RouteAttemptStatus.FOUND,
            ),
            outcomes.toSortedMap().values.map { it.status },
        )
        assertEquals("Passage restreint", outcomes.getValue(0).detail)
        assertEquals(5, calls)
    }

    @Test
    fun partialResultsStaySelectableWhileTheNextLoopIsPending() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val second = CompletableDeferred<Unit>()
        var calls = 0
        val controller =
            RouteController(
                scope,
                RouteService {
                    when (++calls) {
                        1 -> circle(0.0, 405.0)
                        2 -> {
                            second.await()
                            circle(100.0, 398.0)
                        }
                        else -> awaitCancellation()
                    }
                },
            )
        try {
            controller.calculate(request)
            val first = controller.state.value.routes.single()
            assertTrue(controller.state.value.loading)
            controller.select(first)
            second.complete(Unit)
            val state = withTimeout(3000) { controller.state.first { it.routes.size == 2 } }
            assertTrue(state.loading)
            assertNotEquals(first.id, state.routes.first().id) // A closer result is sorted first.
            assertEquals(first.id, state.selected!!.id) // The user's choice stays on screen.
            controller.cancel()
            assertFalse(controller.state.value.loading)
            assertEquals(2, controller.state.value.routes.size)
            assertEquals(first.id, controller.state.value.selected!!.id)
            assertTrue(controller.state.value.notice!!.contains("restent disponibles"))
            assertEquals(3, calls)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun retryUsesTheExactOriginalRequestAfterANetworkError() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val calls = mutableListOf<String>()
        val controller =
            RouteController(
                scope,
                RouteService {
                    calls += it
                    if (calls.size == 1) throw IOException("offline")
                    fixture
                },
            )
        try {
            controller.calculate(request)
            assertTrue(controller.state.value.canRetry)
            assertTrue(controller.state.value.routes.isEmpty())
            assertNotNull(controller.state.value.error)
            controller.retry()
            withTimeout(3000) { controller.state.first { !it.loading && it.routes.isNotEmpty() } }
            assertEquals(calls[0], calls[1])
            assertEquals(1, controller.state.value.routes.size)
            assertNull(controller.state.value.error)
            assertNull(controller.state.value.notice)
            controller.invalidate()
            val count = calls.size
            controller.retry()
            assertEquals(count, calls.size)
            assertFalse(controller.state.value.canRetry)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aLateCancelledResponseCannotReplaceASavedRoute() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val release = CompletableDeferred<Unit>()
        val returned = CompletableDeferred<Unit>()
        val controller =
            RouteController(
                scope,
                RouteService {
                    withContext(NonCancellable) { release.await() }
                    returned.complete(Unit)
                    fixture
                },
            )
        try {
            controller.calculate(request)
            assertTrue(controller.state.value.loading)
            val saved =
                RouteMath.parseRoute(fixture, request, 10).copy(id = "saved", name = "Mon parcours")
            controller.showSaved(saved)
            release.complete(Unit)
            withTimeout(3000) { returned.await() }
            yield()
            assertEquals(listOf(saved), controller.state.value.routes)
            assertEquals(saved, controller.state.value.selected)
            assertFalse(controller.state.value.loading)
            assertFalse(controller.state.value.canRetry)
            assertNull(controller.state.value.error)
        } finally {
            release.complete(Unit)
            scope.cancel()
        }
    }

    @Test
    fun temporaryServiceRefusalKeepsTheFirstMeasuredLoop() = runBlocking {
        val snapshots = mutableListOf<List<RunningRoute>>()
        var calls = 0
        val service = RouteService {
            if (++calls == 1) fixture else throw MapServiceUnavailable("Service occupé")
        }
        val routes = service.compute(request, onRoutes = { snapshots += it })
        assertEquals(2, calls)
        assertEquals(1, routes.size)
        assertEquals(2589.6, routes.single().distanceM, .01)
        assertTrue(routes.single().notes.any { it.contains("interrompue") })
        assertFalse(snapshots.first().single().notes.any { it.contains("interrompue") })
        assertEquals(routes, snapshots.last())
    }

    @Test
    fun timeoutHasAnActionableMessageAndNeverInventsARoute() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller =
            RouteController(scope, RouteService { throw SocketTimeoutException("timeout") })
        try {
            controller.calculate(request)
            assertFalse(controller.state.value.loading)
            assertTrue(controller.state.value.routes.isEmpty())
            assertTrue(controller.state.value.canRetry)
            assertTrue(controller.state.value.error!!.contains("pas répondu à temps"))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aPartialProviderOutageExposesRetryAndKeepsTheMeasuredRoute() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var calls = 0
        val controller =
            RouteController(
                scope,
                RouteService {
                    if (++calls == 1) fixture
                    else throw MapServiceUnavailable("Service indisponible")
                },
            )
        try {
            controller.calculate(request)
            assertFalse(controller.state.value.loading)
            assertEquals(2589.6, controller.state.value.selected!!.distanceM, .01)
            assertTrue(controller.state.value.canRetry)
            assertTrue(controller.state.value.notice!!.contains("Recherche incomplète"))
            assertNull(controller.state.value.error)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun realLongRouteRemainsReachableAfterRejectedAndInterruptedOrientations() = runBlocking {
        val rejected =
            javaClass
                .getResourceAsStream("/brouter-public-long-rejected.json")!!
                .bufferedReader()
                .readText()
        val accepted =
            javaClass
                .getResourceAsStream("/brouter-public-long-loop.json")!!
                .bufferedReader()
                .readText()
        val calls = mutableListOf<String>()
        val notices = mutableListOf<String>()
        val service = RouteService {
            calls += it
            when (calls.size) {
                1,
                3,
                4 -> rejected
                2 -> throw MapCandidateInterrupted("operation killed by thread-priority-watchdog")
                5 -> accepted
                else -> error("The fixed orientation budget was exceeded")
            }
        }
        val routes =
            service.compute(
                RouteRequest(origin, RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE),
                onNotice = { notices += it },
            )
        assertEquals(5, calls.distinct().size)
        assertEquals(210354.0, routes.single().distanceM, .01)
        assertEquals(200000.0, routes.single().requestedDistanceM!!, .01)
        assertTrue(notices.last().contains("conservés"))
        assertTrue(RouteMath.valid(routes.single()))
    }

    @Test
    fun fiveInterruptedOrientationsFinishWithoutInventingARouteOrRetryingForever() = runBlocking {
        var calls = 0
        val service = RouteService {
            calls++
            throw MapCandidateInterrupted("Tentative interrompue")
        }
        assertThrows(IllegalStateException::class.java) { runBlocking { service.compute(request) } }
        assertEquals(5, calls)
    }

    @Test
    fun aRateLimitDuringDistanceRefinementKeepsTheFirstRouteAndStopsFurtherCalls() = runBlocking {
        var calls = 0
        val notices = mutableListOf<String>()
        val service = RouteService {
            if (++calls == 1) fixture else throw MapServiceUnavailable("Trop de demandes")
        }
        val routes = service.compute(request.copy(distanceM = 5000.0), onNotice = { notices += it })
        assertEquals(2, calls)
        assertEquals(2589.6, routes.single().distanceM, .01)
        assertEquals(5000.0, routes.single().requestedDistanceM!!, .01)
        assertTrue(routes.single().notes.any { it.contains("interrompue") })
        assertTrue(notices.last().contains("Recherche incomplète"))
    }

    @Test fun aWalkTrailItinerarySendsTheSupportedImportanceConstraint() = runBlocking {
        val calls = mutableListOf<String>()
        val service = RouteService { url ->
            calls += url
            fixture
        }
        val start = GeoPoint(44.660355, 6.651146)
        val end = GeoPoint(44.670282, 6.774186)
        val trail = RouteRequest(
            start, mode = RunMode.TRAIL, travel = TravelMode.WALK, shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("b", "Ceillac", end)),
        )
        runCatching { service.compute(trail) }
        val routingCalls = calls.filterNot { "altimetrie" in it }
        assertEquals(2, routingCalls.size)
        assertFalse(java.net.URLDecoder.decode(routingCalls.first(), "UTF-8").contains("constraints="))
        assertEquals(RouteMath.routeUrl(listOf(start, end), RunMode.TRAIL, TravelMode.WALK), routingCalls[1])
        assertTrue(java.net.URLDecoder.decode(routingCalls[1], "UTF-8").contains(""""key":"importance","operator":"=","value":6"""))
        calls.clear()
        runCatching { service.compute(trail.copy(mode = RunMode.ROAD, travel = TravelMode.RUN)) }
        val road = java.net.URLDecoder.decode(calls.first(), "UTF-8")
        assertFalse(road.contains("importance"))
        assertTrue(road.contains("sentier"))
    }

    @Test
    fun anElevationOutageKeepsTheMeasuredGeometryAndStopsFurtherCalls() = runBlocking {
        val calls = mutableListOf<String>()
        val service = RouteService {
            calls += it
            if (calls.size == 1) fixture else throw MapServiceUnavailable("Altitude indisponible")
        }
        val routes = service.compute(request.copy(mode = RunMode.HILLS))
        assertEquals(2, calls.size)
        assertTrue(calls.last().contains("altimetrie"))
        assertEquals(2589.6, routes.single().distanceM, .01)
        assertNull(routes.single().ascentM)
        assertTrue(routes.single().notes.any { it.contains("Dénivelé indisponible") })
    }
}

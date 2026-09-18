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
                assertTrue(
                    controller.state.value.routes.isEmpty()
                ) // A genuinely different request starts fresh.
                assertNull(controller.state.value.selected)
                controller.cancel()
                assertEquals(17, calls)
            } finally {
                scope.cancel()
            }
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

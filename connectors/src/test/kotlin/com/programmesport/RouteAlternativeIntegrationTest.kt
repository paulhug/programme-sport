package com.programmesport

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Recorded public geometry through the production transport; no Internet or synthetic routes. */
class RouteAlternativeIntegrationTest {
    private val a = GeoPoint(50.635855, 3.072115)
    private val b = GeoPoint(49.893625, 2.292993)
    private fun request() = RouteRequest(a, travel = TravelMode.BIKE,
        shape = RouteShape.POINT_TO_POINT, waypoints = listOf(RouteWaypoint("amiens", "Amiens", b)))
    private fun proof(name: String) = javaClass.getResource("/$name")!!.readText()
    private val banned get() = proof("proof-20261025-lille-amiens-trekking.json")
    private val clean get() = proof("proof-20261026-lille-amiens-trekking-alt1.json")

    @Test fun acceptedAlternativeIsSelectableAndPublishedWithItsEntireGeometry() = runBlocking {
        var calls = 0
        val service = RouteService(get = { throw java.io.IOException("No elevation fixture") }, variantGet = {
            if (++calls == 1) banned else clean
        })
        var published = emptyList<RunningRoute>()
        val routes = service.compute(request(), onRoutes = { published = it })
        assertEquals(2, calls)
        assertEquals(1, routes.size)
        assertFalse(routes.single().notes.any { it.startsWith("Aucune géométrie utilisable") })
        assertTrue(routes.single().notes.any { it.startsWith("Calcul initial : Aucune géométrie utilisable") })
        assertEquals(routes, published)
        val expected = BicycleRoutes.parse(clean, request(), 0)
        assertEquals(expected.points.map { it.copy(elevation = null) }, routes.single().points)
        assertEquals(expected.distanceM, routes.single().distanceM, 0.01)
        assertTrue(routes.single().notes.any { "84 m" in it && "pas réécrits" in it })
    }

    @Test fun stillForbiddenAlternativesKeepBothBanLengthsInFailure() = runBlocking {
        var calls = 0
        val service = RouteService {
            calls++
            if ("fastbike" in it) proof("proof-20261025-lille-amiens-road.json") else banned
        }
        val outcome = service.variants(request(), listOf(a,b), 1, 0)
        assertEquals(4, calls)
        assertNull(outcome.display)
        assertTrue(outcome.kept.isEmpty())
        assertTrue(outcome.discarded.any { "84 m" in it.reasonFr && "11 m" in it.reasonFr })
        val failure = runCatching { service.compute(request()) }.exceptionOrNull()
        assertTrue(failure?.message.orEmpty(), failure?.message.orEmpty().contains("84 m"))
        assertTrue(failure?.message.orEmpty(), failure?.message.orEmpty().contains("11 m"))
    }

    @Test fun hostileAlternativeStopsAllLaterLegSearches() = runBlocking {
        for (error in listOf(java.io.IOException("offline"), MapRequestRejected("limited",429), MapServiceUnavailable("outage",503))) {
            var calls = 0
            val budget = RouteAlternativeSearch.Budget()
            val service = RouteService { if (++calls == 1) banned else throw error }
            val outcome = service.variants(request(), listOf(a,b), 1, 0, budget)
            assertNull(outcome.display)
            assertTrue(outcome.discarded.any { "84 m" in it.reasonFr })
            assertTrue(budget.stopped)
            assertNull(service.variants(request(), listOf(a,b), 1, 0, budget).display)
            assertEquals(2, calls)
        }
    }

    @Test fun interruptedPrimaryProbeNeverRestartsAsAnAlternative() = runBlocking {
        val pont = GeoPoint(50.638075, 3.050895)
        val req = RouteRequest(pont, mode = RunMode.TRAIL, travel = TravelMode.WALK,
            shape = RouteShape.POINT_TO_POINT, waypoints = listOf(RouteWaypoint("end", "End", a)))
        var calls = 0
        val service = RouteService {
            if (++calls == 1) proof("proof-20261025-lille-foot-ban.json")
            else throw MapRequestRejected("limited", 429)
        }
        val budget = RouteAlternativeSearch.Budget()
        val outcome = service.variants(req, listOf(pont,a), 1, 0, budget)
        assertNull(outcome.display)
        assertEquals(RouteVariantSearch.Stop.INTERRUPTED, outcome.stop)
        assertEquals(2, calls)
        assertTrue(budget.stopped)
    }

    /**
     * A hostile answer closes the alternative search for the whole compute, but it never refuses
     * another leg's own primary request: the partial itinerary keeps the leg it can compute, and no
     * follow-up request is sent after the hostile answer. A refused geometry is never published,
     * and the reason stays the refusal, not an interruption.
     */
    @Test fun aHostileLegClosesTheAlternativeSearchWithoutRefusingTheNextLegPrimaryRequest() = runBlocking {
        val before = GeoPoint(50.638075, 3.050895)
        val urls = mutableListOf<String>()
        val service = RouteService(
            get = { url ->
                val decoded = java.net.URLDecoder.decode(url, "UTF-8")
                urls += decoded
                if ("lonlats=${before.lon},${before.lat}" in decoded)
                    throw java.io.IOException("SYNTHETIC first leg unavailable")
                banned
            },
        )
        val itinerary = RouteRequest(
            before, travel = TravelMode.BIKE, shape = RouteShape.ORDERED,
            waypoints = listOf(RouteWaypoint("lille", "Lille", a), RouteWaypoint("amiens", "Amiens", b)),
        )
        var publishedSegments: List<RouteSegmentResult> = emptyList()
        val failure = runCatching {
            service.compute(itinerary, onSegments = { publishedSegments = it })
        }.exceptionOrNull()
        // The second leg attempted its own primary request: the first leg's unavailable answer
        // did not refuse it.
        assertTrue(urls.any { "lonlats=${a.lon},${a.lat}" in it })
        // The hostile answer closed the alternative search: no follow-up request was sent.
        assertTrue(urls.none { "alternativeidx=1" in it || "nogos=" in it })
        assertEquals(RouteSegmentStatus.FAILED, publishedSegments[0].status)
        // The refused geometry of the second leg is not published either.
        assertEquals(RouteSegmentStatus.FAILED, publishedSegments[1].status)
        assertTrue(failure?.message.orEmpty().contains("84 m"))
    }

    @Test fun threeAdditionalRequestsAreSharedAcrossLegs() = runBlocking {
        var calls = 0
        val service = RouteService { calls++; banned }
        val budget = RouteAlternativeSearch.Budget()
        repeat(2) { assertNull(service.variants(request(), listOf(a,b), 1, 0, budget).display) }
        assertEquals(5, calls) // two primaries, only three additional calls in total
        assertEquals(0, budget.left)
    }

    @Test fun sharedTwentySecondDeadlineCannotRestartForAnotherLeg() = runBlocking {
        var now = 0L
        val budget = RouteAlternativeSearch.Budget(nanoTime = { now })
        var calls = 0
        val service = RouteService {
            calls++
            if (calls == 2) now = 20_000_000_000L
            banned
        }
        assertNull(service.variants(request(), listOf(a,b), 1, 0, budget).display)
        assertEquals(2, calls)
        assertNull(service.variants(request(), listOf(a,b), 1, 0, budget).display)
        assertEquals(3, calls)
        assertEquals(0L, budget.remainingMs())
    }

    @Test fun cancellationDuringAlternativePublishesNothing() = runBlocking {
        var calls = 0
        val entered = CompletableDeferred<Unit>()
        val service = RouteService { if (++calls == 1) banned else { entered.complete(Unit); awaitCancellation() } }
        val work = async { service.variants(request(), listOf(a,b), 1, 0) }
        withTimeout(2000) { entered.await() }
        work.cancelAndJoin()
        assertTrue(work.isCancelled)
        assertEquals(2, calls)
    }

    @Test fun consentRemainsRequiredBeforeAnyPrimaryOrAlternative() = runBlocking {
        var calls = 0
        val service = RouteService { calls++; banned }
        val failure = runCatching { service.compute(request(), onlineAllowed = false) }.exceptionOrNull()
        assertEquals(RouteFailureCode.CONSENTEMENT_ABSENT, (failure as RouteFailure).code)
        assertEquals(0, calls)
    }

    @Test fun loopStopsAfterHostileAlternativeAndRetainsTheFootBan() = runBlocking {
        var calls = 0
        val service = RouteService {
            when (++calls) {
                1 -> throw MapRequestRejected("IGN absent",404)
                2 -> proof("proof-20261025-lille-foot-ban.json")
                else -> throw MapRequestRejected("limited",429)
            }
        }
        val failure = runCatching { service.compute(RouteRequest(GeoPoint(50.638075,3.050895),
            distanceM=12000.0, travel=TravelMode.RUN, shape=RouteShape.GENERATED_LOOP)) }.exceptionOrNull()
        assertTrue(failure?.message.orEmpty().contains("8 m sont annoncés interdits"))
        assertEquals(3, calls)
    }

    @Test fun bridgeRefusalCanOnlyBeReplacedByACompletelyValidatedLoop() = runBlocking {
        val pont = GeoPoint(50.638075, 3.050895)
        val req = RouteRequest(pont, distanceM = 12000.0, travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP)
        // Service entry used by itinerary transport; loop parser still checks the whole geometry.
        var calls = 0
        val service = RouteService {
            calls++
            when {
                "geopf.fr" in it -> throw MapRequestRejected("IGN absent",404)
                "alternativeidx=1" in it -> proof("proof-20261026-pont-alt1.json")
                "nogos=" in it -> proof("proof-20261026-pont-nogo.json")
                else -> proof("proof-20261025-lille-foot-ban.json")
            }
        }
        val outcome = service.variants(req, RouteMath.waypoints(pont,12000.0,0,0), 1, 0)
        val route = outcome.display!!.route
        assertEquals(4, calls)
        assertEquals(13187.0, route.distanceM,1.0)
        assertTrue(route.closed)
        assertTrue(route.notes.any { "8 m" in it })
        assertTrue(route.notes.any { "5 m" in it })
        val trail = service.variants(req.copy(mode=RunMode.TRAIL), RouteMath.waypoints(pont,12000.0,0,0), 1, 0)
        assertNull(trail.display)
    }
}

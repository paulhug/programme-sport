package com.programmesport

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Vrai adaptateur réseau du planificateur, réponses synthétiques, aucun appel Internet. */
class RouteVariantTransportTest {
    private val a = GeoPoint(44.660, 6.650)
    private val b = GeoPoint(44.672, 6.662)
    private fun request() = RouteRequest(a, mode = RunMode.TRAIL, travel = TravelMode.WALK,
        shape = RouteShape.POINT_TO_POINT, waypoints = listOf(RouteWaypoint("b", "Arrivée", b)))
    private val middle = GeoPoint(44.666,6.656)
    private fun body(mid: GeoPoint = middle, nature: String = "chemin") : String {
        val distance = RouteMath.distance(a,mid) + RouteMath.distance(mid,b)
        return """{"profile":"pedestrian","distance":$distance,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[[${a.lon},${a.lat}],[${mid.lon},${mid.lat}],[${b.lon},${b.lat}]]},"portions":[{"steps":[{"distance":$distance,"attributes":{"nature":"$nature"}}]}]}"""
    }
    @Test fun twoIdenticalRepliesKeepOneRealGeometryAndNeverAThirdProbe() = runBlocking {
        val urls = mutableListOf<String>()
        val service = RouteService { urls += it; body() }
        val outcome = service.variants(request(), listOf(a,b), 1, 1000)
        assertEquals(2, urls.size)
        assertNotEquals(urls[0], urls[1])
        assertEquals(RouteVariantSearch.Verdict.IDENTICAL, outcome.verdict)
        assertEquals(listOf(a,middle,b), outcome.display!!.route.points)
        assertFalse(outcome.mountainTrailTitleAllowed)
    }
    @Test fun refusalStopsImmediatelyAndRetainsAnAlreadyReceivedGeometry() = runBlocking {
        var calls = 0
        val service = RouteService { if (++calls == 1) body() else throw MapRequestRejected("Fixture HTTP 400",400) }
        val outcome = service.variants(request(), listOf(a,b), 1, 1000)
        assertEquals(2,calls)
        assertEquals(RouteVariantSearch.Stop.UNSUPPORTED_CONSTRAINT, outcome.stop)
        assertNotNull(outcome.display)
        assertEquals(listOf(a,middle,b), outcome.display!!.route.points)
    }
    @Test fun cancellationDoesNotSendTheNextProbeOrPublishAnInventedRoute() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        var calls = 0
        val service = RouteService { calls++; entered.complete(Unit); awaitCancellation() }
        val work = async { service.variants(request(), listOf(a,b), 1, 1000) }
        withTimeout(2000) { entered.await() }
        work.cancelAndJoin()
        assertTrue(work.isCancelled)
        assertEquals(1,calls)
    }
    @Test fun existingServicePublishesBothReceivedVariantsWithoutInventingRelief() = runBlocking {
        var probes = 0
        val service = RouteService(get = { throw java.io.IOException("Profil synthétique indisponible") }, variantGet = {
            probes++
            if (probes == 1) body(nature = "Route à 1 chaussée")
            else body(GeoPoint(44.666,6.655), "sentier")
        })
        var published = emptyList<RunningRoute>()
        val result = service.compute(request(), onRoutes = { published = it })
        assertEquals(2, probes)
        assertEquals(2, result.size)
        assertEquals(result, published)
        assertTrue(result.all { it.points.first() == a && it.points.last() == b })
        assertEquals(setOf(middle, GeoPoint(44.666,6.655)), result.map { it.points[1] }.toSet())
        assertTrue(result.all { it.ascentM == null && it.elevationProfile.isEmpty() })
        assertTrue(result.all { it.notes.any { note -> note.contains("sonde") || note.contains("géométr") } })
    }

    @Test fun manyLegsUseOnlyOneProbeAndAnInvalidPlanSendsNothing() = runBlocking {
        var calls = 0
        val service = RouteService { calls++; body() }
        service.variants(request(),listOf(a,b),5,1000)
        assertEquals(1,calls)
        val refused = service.variants(request(),listOf(a,b),17,1000)
        assertEquals(1,calls)
        assertEquals(RouteVariantSearch.Verdict.REFUSED,refused.verdict)
    }
}

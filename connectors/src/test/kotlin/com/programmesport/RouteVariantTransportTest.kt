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
        val reopened = service.compute(request())
        assertEquals("cached single leg keeps both actual alternatives", result, reopened)
        assertEquals("no repeated route or relief request", 2, probes)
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

    @Test fun aTrailLoopDoesNotPublishACarriagewayAndOtherLoopsStillDo() = runBlocking {
        val origin = GeoPoint(44.66, 6.65)
        val p1 = GeoPoint(44.665, 6.655)
        val p2 = GeoPoint(44.663, 6.658)
        val length = RouteMath.distance(origin, p1) + RouteMath.distance(p1, p2) + RouteMath.distance(p2, origin)
        fun loop(nature: String): String {
            val coords = listOf(origin, p1, p2, origin).joinToString(",") { "[${it.lon},${it.lat}]" }
            return """{"profile":"pedestrian","distance":$length,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[$coords]},"portions":[{"steps":[{"distance":$length,"attributes":{"nature":"$nature"}}]}]}"""
        }
        val trail = RouteRequest(origin, mode = RunMode.TRAIL, travel = TravelMode.WALK, shape = RouteShape.GENERATED_LOOP, distanceM = length)
        var trailPublished = 0
        val refused = runCatching {
            RouteService { loop("Route à 1 chaussée") }.compute(trail) { trailPublished += it.size }
        }
        assertTrue(refused.isFailure)
        assertTrue(refused.exceptionOrNull()!!.message!!.contains("route carrossable"))
        assertTrue(refused.exceptionOrNull()!!.message!!.contains("tracé vérifié"))
        assertEquals(0, trailPublished)

        val kept = RouteService { loop("sentier") }.compute(trail)
        assertEquals(1, kept.size)
        assertTrue(kept.single().points.first() == origin && kept.single().points.last() == origin)
        val chemin = RouteService { loop("chemin") }.compute(trail)
        assertEquals(1, chemin.size)
        val gravel = RouteService { loop("Route empierrée") }.compute(trail)
        assertEquals(1, gravel.size)

        val easy = trail.copy(mode = RunMode.EASY, travel = TravelMode.RUN)
        val easyRoutes = RouteService { loop("Route à 1 chaussée") }.compute(easy)
        assertEquals(1, easyRoutes.size)
        assertFalse(easyRoutes.single().notes.any { it.contains("n'est pas présenté comme un parcours de trail") })

        val walk = trail.copy(mode = RunMode.EASY, travel = TravelMode.WALK)
        assertEquals(1, RouteService { loop("Route à 1 chaussée") }.compute(walk).size)
    }

    @Test fun aClosedLoopUsesTheExistingHikingProfileWhenIgnItineraryIsAbsent() = runBlocking {
        val origin = GeoPoint(44.66, 6.65)
        val p1 = GeoPoint(44.665, 6.655)
        val p2 = GeoPoint(44.663, 6.658)
        val metres = RouteMath.distance(origin, p1) + RouteMath.distance(p1, p2) + RouteMath.distance(p2, origin)
        val coords = listOf(origin, p1, p2, origin).joinToString(",") { "[${it.lon},${it.lat}]" }
        val d1 = RouteMath.distance(origin, p1)
        val d2 = RouteMath.distance(p1, p2)
        val d3 = RouteMath.distance(p2, origin)
        val hiking = """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"creator":"BRouter-1.7.11-beta","name":"brouter_hiking-beta_0","track-length":"$metres","messages":[["Longitude","Latitude","Elevation","Distance","WayTags","NodeTags"],["${origin.lon}","${origin.lat}","1000","$d1","highway=path foot=designated","foot=yes"],["${p1.lon}","${p1.lat}","1010","$d2","highway=path foot=designated","foot=yes"],["${p2.lon}","${p2.lat}","1005","$d3","highway=path foot=designated","foot=yes"]]},"geometry":{"type":"LineString","coordinates":[$coords]}}]}"""
        val urls = mutableListOf<String>()
        val request = RouteRequest(origin, mode = RunMode.EASY, travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP, distanceM = metres)
        val routes = RouteService { url ->
            urls += url
            when {
                "data.geopf.fr/navigation/itineraire" in url -> throw MapRequestRejected("IGN absent", 404)
                "brouter.de" in url && "profile=hiking-beta" in url -> hiking
                else -> error("adresse inattendue")
            }
        }.compute(request)
        assertEquals(1, routes.size)
        assertTrue(routes.single().closed)
        assertEquals(origin.lat, routes.single().points.first().lat, 0.0)
        assertEquals(origin.lat, routes.single().points.last().lat, 0.0)
        assertTrue(routes.single().source.contains("OpenStreetMap"))
        assertTrue(routes.single().notes.any { "404" in it && "boucle" in it })
        assertTrue(urls.any { "data.geopf.fr/navigation/itineraire" in it })
        assertTrue(urls.any { "brouter.de" in it && "hiking-beta" in it })
        assertEquals(urls.count { "brouter.de" in it }, urls.count { "navigation/itineraire" in it })
    }
}

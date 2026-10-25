package com.programmesport

import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Corps enregistrés le 25 octobre 2026, identifiant ProgrammeSport/0.5.0, sans clé.
 * Les tests ne rouvrent pas le réseau. Aucune géométrie de ce fichier n'est inventée.
 */
class LongRouteProofTest {
    private val citadelle = GeoPoint(50.641191, 3.043524)
    private val pont = GeoPoint(50.638075, 3.050895)
    private val flandres = GeoPoint(50.635855, 3.072115)
    private val douai = GeoPoint(50.370265, 3.078166)
    private val arras = GeoPoint(50.288515, 2.771389)
    private val guillestre = GeoPoint(44.660287, 6.651105)
    private val ceillac = GeoPoint(44.668255, 6.778101)
    private val amiens = GeoPoint(49.893625, 2.292993)

    private fun text(name: String) = javaClass.getResourceAsStream("/$name")!!.bufferedReader().readText()

    private fun loop(target: Double) =
        RouteRequest(citadelle, distanceM = target, travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP)

    @Test fun lilleRunLoopsStayClosedInsideTenPercent() {
        val twelve = RouteMath.parseRoute(text("proof-20261025-lille-loop-12.json"), loop(12000.0), 1)
        val twentyEight = RouteMath.parseRoute(text("proof-20261025-lille-loop-28.json"), loop(28000.0), 1)
        for ((route, target) in listOf(twelve to 12000.0, twentyEight to 28000.0)) {
            assertTrue(route.closed)
            assertEquals(0.0, RouteMath.distance(route.points.first(), route.points.last()), 0.05)
            assertTrue(abs(route.distanceM - target) / target <= 0.10)
            assertTrue(route.points.size > 400)
            assertTrue(route.notes.any { "voirie routière" in it })
            assertTrue(route.notes.any { "escaliers" in it })
            assertNull(route.ascentM)
            val gpx = RouteMath.gpx(route)
            assertFalse(gpx.contains("<time>"))
            assertFalse(gpx.contains("<ele>"))
            assertEquals(route.points.size, Regex("<trkpt ").findAll(gpx).count())
        }
        assertEquals(11883.0, twelve.distanceM, 1.0)
        assertEquals(28826.0, twentyEight.distanceM, 1.0)
        assertTrue(twelve.notes.any { "proposed" in it })
        assertTrue(twelve.notes.any { "access=private" in it })
        assertTrue(twelve.trailShare != null && twelve.trailShare!! < 0.5)
    }

    @Test fun aFootBanNamesTheMetresAndPublishesNothing() {
        val request = RouteRequest(pont, distanceM = 12000.0, travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP)
        val error = runCatching { RouteMath.parseRoute(text("proof-20261025-lille-foot-ban.json"), request, 1) }.exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("8 m"))
        assertTrue(error?.message.orEmpty().contains("interdit"))
        assertTrue(error?.message.orEmpty().contains("pas présenté"))
    }

    @Test fun theSameLilleLoopIsARunAndNotATrail() {
        val route = RouteMath.parseRoute(text("proof-20261025-lille-loop-12.json"), loop(12000.0), 1)
        assertFalse(RouteVariantSearch.carriageTrailRefused(loop(12000.0), route))
        val trail = loop(12000.0).copy(mode = RunMode.TRAIL)
        assertTrue(RouteVariantSearch.carriageTrailRefused(trail, route))
        assertEquals(
            RouteNetworkRank.Relevance.CARRIAGE_LEADING,
            RouteNetworkRank.read(route, TravelMode.RUN, RunMode.TRAIL).relevance,
        )
    }

    @Test fun queyrasWalkAndBikeAreDifferentGeometries() {
        val walkRequest = RouteRequest(
            guillestre,
            travel = TravelMode.WALK,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("ceillac", "Ceillac", ceillac)),
        )
        val trailRequest = walkRequest.copy(travel = TravelMode.RUN, mode = RunMode.TRAIL)
        val bikeRequest = walkRequest.copy(travel = TravelMode.BIKE)
        val walk = BicycleRoutes.parseHiking(text("proof-20261025-queyras-walk.json"), walkRequest, 1)
        val trail = BicycleRoutes.parseHiking(text("proof-20261025-queyras-walk.json"), trailRequest, 1)
        val bike = BicycleRoutes.parse(text("proof-20261025-queyras-bike.json"), bikeRequest, 1)
        assertEquals(13714.0, walk.distanceM, 1.0)
        assertEquals(13714.0, trail.distanceM, 1.0)
        assertEquals(12960.0, bike.distanceM, 1.0)
        assertFalse(walk.closed)
        assertTrue(walk.notes.any { "route empierrée" in it })
        assertFalse(walk.notes.any { "majorité de chemins" in it })
        assertTrue(trail.notes.any { "majorité de chemins" in it })
        assertTrue(trail.trailShare != null && trail.trailShare!! < 0.5)
        assertFalse(RouteVariantSearch.carriageTrailRefused(trailRequest, trail))
        assertEquals(RouteNetworkRank.Relevance.GRAVEL_LEADING, RouteNetworkRank.read(trail, TravelMode.RUN, RunMode.TRAIL).relevance)
        assertTrue(bike.notes.any { "profil de routage" in it })
        assertTrue(bike.points.any { it.elevation != null })
        assertTrue(walk.points.all { it.elevation == null })
        val points = listOf(guillestre, ceillac)
        val ignTrail = RouteMath.routeUrl(points, RunMode.TRAIL, TravelMode.WALK)
        val ignRoad = RouteMath.routeUrl(points, RunMode.ROAD, TravelMode.RUN)
        assertTrue(ignTrail.contains("importance"))
        assertTrue(ignRoad.contains("sentier"))
        assertEquals(BicycleRoutes.hikingUrl(points), BicycleRoutes.hikingUrl(points))
        assertFalse(BicycleRoutes.hikingUrl(points).contains("sentier"))
    }

    @Test fun queyrasReliefIsTheIgnSampleNotTheRoutingProfile() = runBlocking {
        val request = RouteRequest(
            guillestre,
            travel = TravelMode.WALK,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("ceillac", "Ceillac", ceillac)),
        )
        val urls = mutableListOf<String>()
        val route = RouteService { url ->
            urls += url
            when {
                "navigation/itineraire" in url -> throw MapRequestRejected("IGN absent", 404)
                "hiking-beta" in url -> text("proof-20261025-queyras-walk.json")
                "altimetrie" in url -> text("proof-20261025-queyras-alti.json")
                else -> error(url)
            }
        }.compute(request).single()
        assertEquals(13714.0, route.distanceM, 1.0)
        assertEquals(180, route.elevationProfile.size)
        assertEquals(RouteMath.ascent(route.elevationProfile)!!, route.ascentM!!, 0.001)
        assertTrue(route.ascentM!! in 900.0..1100.0)
        assertTrue(route.notes.any { "relief IGN" in it })
        assertTrue(route.notes.any { "404" in it })
        assertEquals(1, urls.count { "navigation/itineraire" in it })
        assertEquals(1, urls.count { "hiking-beta" in it })
        assertEquals(1, urls.count { "altimetrie" in it })
        val gpx = RouteMath.gpx(route)
        assertFalse(gpx.contains("<time>"))
        assertFalse(gpx.contains("<ele>"))
        assertEquals(route.points.size, Regex("<trkpt ").findAll(gpx).count())
    }

    @Test fun twoBikeStagesJoinWithoutAMadeUpLinkAndAMovedStopDoesNotRefetchTheFirst() = runBlocking {
        val first = text("proof-20261025-lille-douai-bike.json")
        val second = text("proof-20261025-douai-arras-bike.json")
        val request = RouteRequest(
            flandres,
            travel = TravelMode.BIKE,
            shape = RouteShape.ORDERED,
            waypoints = listOf(RouteWaypoint("douai", "Douai", douai), RouteWaypoint("arras", "Arras", arras)),
        )
        val parsedFirst = BicycleRoutes.parse(first, request.copy(shape = RouteShape.POINT_TO_POINT, waypoints = listOf(RouteWaypoint("a", "Arrivée", douai))), 1)
        val gpxOne = RouteMath.gpx(parsedFirst)
        assertFalse(gpxOne.contains("<time>"))
        assertTrue(gpxOne.contains("<ele>"))
        assertEquals(parsedFirst.points.size, Regex("<trkpt ").findAll(gpxOne).count())
        val urls = mutableListOf<String>()
        val service = RouteService { url ->
            urls += url
            when {
                "altimetrie" in url -> throw java.io.IOException("relief non sondé pour ces étapes")
                "3.072115" in url && "3.078166" in url -> first
                "3.078166" in url && "2.771389" in url -> second
                else -> throw java.io.IOException("étape modifiée non sondée")
            }
        }
        val joined = service.compute(request).single()
        assertEquals(36154.0 + 28921.0, joined.distanceM, 1.0)
        assertEquals(2, joined.segments.size)
        assertFalse(joined.notes.any { "séparent" in it })
        assertNull(joined.ascentM)
        assertTrue(joined.points.all { it.elevation == null })
        assertTrue(joined.notes.any { "pas publiée comme relief" in it })
        val gpx = RouteMath.gpx(joined)
        assertFalse(gpx.contains("<time>"))
        assertFalse(gpx.contains("<ele>"))
        assertEquals(2, Regex("<trkseg>").findAll(gpx).count())
        assertEquals(joined.points.size, Regex("<trkpt ").findAll(gpx).count())
        assertNull(RouteFreshness.publishable(joined, RouteFreshness.Request(
            flandres,
            listOf(RouteWaypoint("douai", "Douai", douai), RouteWaypoint("arras", "Lens", GeoPoint(50.431, 2.831))),
            RouteShape.ORDERED,
            TravelMode.BIKE,
        )))
        val before = urls.size
        val segments = mutableListOf<List<RouteSegmentResult>>()
        val moved = request.copy(waypoints = listOf(request.waypoints[0], RouteWaypoint("arras", "Arras", GeoPoint(50.431, 2.831))))
        val failed = runCatching { service.compute(moved, onSegments = { segments += it }) }.exceptionOrNull()
        assertTrue(failed?.message.orEmpty().contains("non validés"))
        assertTrue(urls.drop(before).none { "3.072115" in it })
        assertTrue(urls.drop(before).any { "2.831" in it })
        assertTrue(segments.last()[0].reused)
        assertEquals(RouteSegmentStatus.FAILED, segments.last()[1].status)
    }

    @Test fun aHundredKilometreRideIsRefusedWhenAnyBicycleTagForbidsIt() {
        val trekking = RouteRequest(
            flandres,
            travel = TravelMode.BIKE,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("amiens", "Amiens", amiens)),
        )
        val road = trekking.copy(mode = RunMode.ROAD)
        val trekkingError = runCatching { BicycleRoutes.parse(text("proof-20261025-lille-amiens-trekking.json"), trekking, 1) }.exceptionOrNull()
        val roadError = runCatching { BicycleRoutes.parse(text("proof-20261025-lille-amiens-road.json"), road, 1) }.exceptionOrNull()
        assertTrue(trekkingError?.message.orEmpty().contains("84 m"))
        assertTrue(roadError?.message.orEmpty().contains("11 m"))
        assertTrue(trekkingError?.message.orEmpty().contains("pas présenté"))
        assertTrue(roadError?.message.orEmpty().contains("pas présenté"))
    }
}

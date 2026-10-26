package com.programmesport

import java.io.File
import java.net.URLDecoder
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Corps enregistrés le 26 octobre 2026, identifiant ProgrammeSport/0.5.0, sans clé.
 * Les tests ne rouvrent pas le réseau. Un mètre interdit reste un mètre interdit.
 */
class RouteAlternativeSearchTest {
    private val flandres = GeoPoint(50.635855, 3.072115)
    private val amiens = GeoPoint(49.893625, 2.292993)
    private val pont = GeoPoint(50.638075, 3.050895)
    private val paris = GeoPoint(48.8674, 2.3637)

    private fun proof(name: String): String {
        val file = listOf(File("connectors/src/test/resources/$name"), File("../connectors/src/test/resources/$name"))
            .firstOrNull { it.isFile } ?: error(name)
        return file.readText()
    }

    private fun decode(url: String) = URLDecoder.decode(url, "UTF-8")

    private fun bike() = RouteRequest(
        flandres,
        travel = TravelMode.BIKE,
        shape = RouteShape.POINT_TO_POINT,
        waypoints = listOf(RouteWaypoint("amiens", "Amiens", amiens)),
    )

    private fun footLoop() = RouteRequest(pont, distanceM = 12000.0, travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP)

    @Test fun recordedBansKeepTheirMetresAndCleanBodiesAreNotBans() {
        val bike = bike()
        val foot = footLoop()
        val trekking = BicycleRoutes.accessBan(proof("proof-20261025-lille-amiens-trekking.json"), bike)
        val road = BicycleRoutes.accessBan(proof("proof-20261025-lille-amiens-road.json"), bike.copy(mode = RunMode.ROAD))
        val bridge = BicycleRoutes.accessBan(proof("proof-20261025-lille-foot-ban.json"), foot)
        val five = BicycleRoutes.accessBan(proof("proof-20261026-pont-alt1.json"), foot)
        assertEquals(84, trekking!!.metres)
        assertEquals(11, road!!.metres)
        assertEquals(8, bridge!!.metres)
        assertEquals(5, five!!.metres)
        assertEquals("trekking", trekking.profile)
        assertEquals("fastbike-verylowtraffic", road.profile)
        assertEquals("hiking-beta", bridge.profile)
        assertEquals(84.0, trekking.segments.sumOf { it.metres }, 0.1)
        assertEquals(11.0, road.segments.sumOf { it.metres }, 0.1)
        assertEquals(8.0, bridge.segments.sumOf { it.metres }, 0.1)
        assertEquals(2.920172, trekking.segments.single().longitude, 0.000001)
        assertEquals(50.546072, trekking.segments.single().latitude, 0.000001)
        assertEquals(60, RouteAlternativeSearch.nogoRadiusM(84.0))
        assertEquals(25, RouteAlternativeSearch.nogoRadiusM(11.0))
        assertEquals(25, RouteAlternativeSearch.nogoRadiusM(8.0))
        assertNull(BicycleRoutes.accessBan(proof("proof-20261026-lille-amiens-trekking-alt1.json"), bike))
        assertNull(BicycleRoutes.accessBan(proof("proof-20261026-lille-amiens-trekking-nogo84.json"), bike))
        assertNull(BicycleRoutes.accessBan(proof("proof-20261026-pont-nogo.json"), foot))
        assertNull(BicycleRoutes.accessBan(proof("proof-20261025-paris-bike.json"), RouteRequest(paris, travel = TravelMode.BIKE, shape = RouteShape.POINT_TO_POINT, waypoints = listOf(RouteWaypoint("b", "B", GeoPoint(48.8720, 2.3700))))))
    }

    @Test fun lilleAmiensKeepsTheServiceAlternativeAndDoesNotCallFurther() {
        val request = bike()
        val points = listOf(flandres, amiens)
        val primary = proof("proof-20261025-lille-amiens-trekking.json")
        val opened = RouteAlternativeSearch.open(request, points, primary, BicycleRoutes.url(points, request.mode), 1)
        val session = (opened as RouteAlternativeSearch.Open.Begin).session
        assertEquals(
            listOf(
                RouteAlternativeSearch.Kind.SERVICE_ALTERNATIVE,
                RouteAlternativeSearch.Kind.OTHER_PROFILE,
                RouteAlternativeSearch.Kind.JUSTIFIED_NOGO,
            ),
            session.pending.map { it.kind },
        )
        val urls = session.pending.map { decode(it.url) }
        assertTrue(urls[0].contains("profile=trekking"))
        assertTrue(urls[0].contains("alternativeidx=1"))
        assertFalse(urls[0].contains("nogos="))
        assertTrue(urls[1].contains("profile=fastbike-verylowtraffic"))
        assertTrue(urls[1].contains("alternativeidx=0"))
        assertTrue(urls[2].contains("nogos=2.920172,50.546072,60"))
        assertTrue(urls.none { it.contains("alternativeidx=2") || it.contains("profile=mtb") || it.contains("profile=shortest") })
        val step = RouteAlternativeSearch.receive(
            session,
            session.pending[0],
            RouteAlternativeSearch.Reply(200, proof("proof-20261026-lille-amiens-trekking-alt1.json"), false),
            2,
        )
        val published = (step as RouteAlternativeSearch.Step.Publish).route
        assertEquals(123789.0, published.distanceM, 1.0)
        assertEquals(3226, published.points.size)
        assertTrue(abs(RouteMath.distance(published.points.first(), flandres)) < 30)
        assertTrue(abs(RouteMath.distance(published.points.last(), amiens)) < 30)
        assertEquals(TravelMode.BIKE, published.travel)
        assertTrue(published.notes.any { "84 m" in it && "pas réécrits" in it })
        assertTrue(published.notes.any { "alternativeidx 1" in it && "inventée" in it })
        assertFalse(published.notes.any { "11 m" in it })
    }

    @Test fun whenTheServiceAlternativeIsStillForbiddenTheVerifiedNogoIsKept() {
        val request = bike()
        val points = listOf(flandres, amiens)
        val opened = RouteAlternativeSearch.open(request, points, proof("proof-20261025-lille-amiens-trekking.json"), BicycleRoutes.url(points, request.mode), 1)
        var step: RouteAlternativeSearch.Step = RouteAlternativeSearch.first((opened as RouteAlternativeSearch.Open.Begin).session)
        val bodies = mapOf(
            RouteAlternativeSearch.Kind.SERVICE_ALTERNATIVE to proof("proof-20261025-lille-amiens-trekking.json"),
            RouteAlternativeSearch.Kind.OTHER_PROFILE to proof("proof-20261025-lille-amiens-road.json"),
            RouteAlternativeSearch.Kind.JUSTIFIED_NOGO to proof("proof-20261026-lille-amiens-trekking-nogo84.json"),
        )
        var asks = 0
        while (step is RouteAlternativeSearch.Step.Ask) {
            val ask = step
            asks += 1
            step = RouteAlternativeSearch.receive(ask.session, ask.followUp, RouteAlternativeSearch.Reply(200, bodies.getValue(ask.followUp.kind), false), 2)
        }
        assertEquals(3, asks)
        val published = (step as RouteAlternativeSearch.Step.Publish).route
        assertEquals(121388.0, published.distanceM, 1.0)
        assertTrue(published.notes.any { "84 m" in it && "pas réécrits" in it })
        assertTrue(published.notes.any { "11 m" in it })
        assertTrue(published.notes.any { "nogo 60 m" in it })
        assertFalse(published.distanceM == 119508.0)
    }

    @Test fun elevenMetresAndEightyFourMetresStayRefusedWhenNothingCleanExists() {
        val request = bike()
        val points = listOf(flandres, amiens)
        val opened = RouteAlternativeSearch.open(request, points, proof("proof-20261025-lille-amiens-trekking.json"), BicycleRoutes.url(points, request.mode), 1)
        var step: RouteAlternativeSearch.Step = RouteAlternativeSearch.first((opened as RouteAlternativeSearch.Open.Begin).session)
        val banned = mapOf(
            RouteAlternativeSearch.Kind.SERVICE_ALTERNATIVE to proof("proof-20261025-lille-amiens-trekking.json"),
            RouteAlternativeSearch.Kind.OTHER_PROFILE to proof("proof-20261025-lille-amiens-road.json"),
            RouteAlternativeSearch.Kind.JUSTIFIED_NOGO to proof("proof-20261025-lille-amiens-trekking.json"),
        )
        while (step is RouteAlternativeSearch.Step.Ask) {
            val ask = step
            step = RouteAlternativeSearch.receive(ask.session, ask.followUp, RouteAlternativeSearch.Reply(200, banned.getValue(ask.followUp.kind), false), 2)
        }
        val exhausted = step as RouteAlternativeSearch.Step.Exhausted
        val message = RouteAlternativeSearch.message(exhausted.session)
        assertTrue(message.contains("84 m"))
        assertTrue(message.contains("11 m"))
        assertTrue(message.contains("ne sont pas autorisés"))
        assertTrue(message.contains("inventé"))
        assertFalse(message.contains("retenue"))
    }

    @Test fun theBridgeKeepsFiveAndEightMetresForbiddenAndCanKeepTheNogoLoop() {
        val request = footLoop()
        val points = RouteMath.waypoints(pont, 12000.0, 0, 0)
        val opened = RouteAlternativeSearch.open(request, points, proof("proof-20261025-lille-foot-ban.json"), BicycleRoutes.hikingUrl(points), 1)
        val session = (opened as RouteAlternativeSearch.Open.Begin).session
        assertEquals(
            listOf(RouteAlternativeSearch.Kind.SERVICE_ALTERNATIVE, RouteAlternativeSearch.Kind.JUSTIFIED_NOGO),
            session.pending.map { it.kind },
        )
        assertTrue(session.pending.none { decode(it.url).contains("fastbike") || decode(it.url).contains("trekking") })
        assertTrue(decode(session.pending[1].url).contains("nogos=3.052959,50.643140,25"))
        val stillBanned = RouteAlternativeSearch.receive(
            session,
            session.pending[0],
            RouteAlternativeSearch.Reply(200, proof("proof-20261026-pont-alt1.json"), false),
            2,
        ) as RouteAlternativeSearch.Step.Ask
        assertTrue(stillBanned.session.tried.single().contains("5 m"))
        val published = RouteAlternativeSearch.receive(
            stillBanned.session,
            stillBanned.followUp,
            RouteAlternativeSearch.Reply(200, proof("proof-20261026-pont-nogo.json"), false),
            2,
        ) as RouteAlternativeSearch.Step.Publish
        assertEquals(13187.0, published.route.distanceM, 1.0)
        assertTrue(published.route.closed)
        assertEquals(0.0, RouteMath.distance(published.route.points.first(), published.route.points.last()), 0.05)
        assertTrue(published.route.notes.any { "8 m" in it && "pas réécrits" in it })
        assertTrue(published.route.notes.any { "5 m" in it })
        assertTrue(published.route.notes.any { "nogo 25 m" in it })
        assertEquals(TravelMode.RUN, published.route.travel)
    }

    @Test fun aCleanPrimaryIsNotASearchAndATimeoutStops() {
        val request = RouteRequest(
            paris,
            travel = TravelMode.BIKE,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("b", "B", GeoPoint(48.8720, 2.3700))),
        )
        val points = listOf(request.origin, request.waypoints.single().point)
        assertTrue(RouteAlternativeSearch.open(request, points, proof("proof-20261025-paris-bike.json"), BicycleRoutes.url(points, request.mode), 1) is RouteAlternativeSearch.Open.NotApplicable)
        val banned = RouteAlternativeSearch.open(bike(), listOf(flandres, amiens), proof("proof-20261025-lille-amiens-trekking.json"), "already", 1) as RouteAlternativeSearch.Open.Begin
        val ask = RouteAlternativeSearch.first(banned.session) as RouteAlternativeSearch.Step.Ask
        val stopped = RouteAlternativeSearch.receive(ask.session, ask.followUp, RouteAlternativeSearch.Reply(null, null, true), 2)
        val exhausted = stopped as RouteAlternativeSearch.Step.Exhausted
        assertTrue(exhausted.session.pending.isEmpty())
        assertTrue(RouteAlternativeSearch.message(exhausted.session).contains("84 m"))
        assertTrue(RouteAlternativeSearch.message(exhausted.session).contains("s'arrête"))
    }

    @Test fun prohibitionsApplyToBothWaysAndNodesIncludingUseSidepath() {
        for (tag in listOf("no", "private", "dismount", "use_sidepath")) {
            assertTrue(tag, BicycleRoutes.bicycleBanned(mapOf("bicycle" to tag), emptyMap()))
            assertTrue(tag, BicycleRoutes.bicycleBanned(emptyMap(), mapOf("bicycle" to tag)))
        }
        assertFalse(BicycleRoutes.footAllowed(mapOf("foot" to "no", "access" to "yes")))
        assertFalse(BicycleRoutes.footAllowed(mapOf("foot" to "private")))
    }

    @Test fun parisAlternativeIsADifferentCalculatedRide() {
        val request = RouteRequest(
            paris,
            travel = TravelMode.BIKE,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("b", "B", GeoPoint(48.8720, 2.3700))),
        )
        val first = BicycleRoutes.parse(proof("proof-20261025-paris-bike.json"), request, 1)
        val second = BicycleRoutes.parse(proof("proof-20261026-paris-bike-alt1.json"), request, 1)
        assertEquals(897.0, first.distanceM, 1.0)
        assertEquals(921.0, second.distanceM, 1.0)
        assertTrue(proof("proof-20261026-paris-bike-alt1.json").contains("brouter_trekking_1"))
        assertFalse(RouteVariantSearch.sameTrace(first, second))
    }
}

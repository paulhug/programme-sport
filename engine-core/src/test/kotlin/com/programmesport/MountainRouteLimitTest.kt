package com.programmesport

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Corps IGN Géoplateforme archivés le 12/10/2026 (Licence Ouverte 2.0) et géométries synthétiques.
 * Aucun appel réseau. Une classe de voie n'est pas une praticabilité.
 */
class MountainRouteLimitTest {
    private val guillestre = GeoPoint(44.660355, 6.651146)
    private val ceillac = GeoPoint(44.670282, 6.774186)

    private fun text(name: String) =
        javaClass.getResourceAsStream("/$name")!!.bufferedReader().readText()

    private fun trailRequest(origin: GeoPoint = guillestre, dest: GeoPoint = ceillac) = RouteRequest(
        origin,
        mode = RunMode.TRAIL,
        travel = TravelMode.WALK,
        shape = RouteShape.POINT_TO_POINT,
        waypoints = listOf(RouteWaypoint("b", "Arrivée", dest)),
    )

    private fun interpret(
        request: RouteRequest,
        plan: RouteVariantSearch.Plan,
        replies: List<RouteVariantSearch.Raw>,
    ) = RouteVariantSearch.interpret(request, plan, replies, 0, RouteVariantSearch.Stop.COMPLETE)

    @Test fun archivedGuillestreCeillacShowsTheFootGeometryAndNotTheRoadAlone() {
        val request = trailRequest()
        val plan = RouteVariantSearch.plan(request, listOf(guillestre, ceillac))
        assertTrue(plan.pair)
        val shortName = "ign-guillestre-ceillac-shortest-2026-10-12.json"
        val footName = "ign-guillestre-ceillac-importance6-2026-10-12.json"
        val both = interpret(
            request,
            plan,
            listOf(
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, 200, text(shortName), 100),
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.IMPORTANCE_6, 200, text(footName), 100),
            ),
        )
        assertEquals(RouteVariantSearch.Verdict.RANKED, both.verdict)
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, both.rank!!.case)
        assertEquals("importance 6", both.order.first())
        assertFalse(both.substitutes)
        val shown = both.display!!
        assertEquals(12976.8, shown.route.distanceM, 0.1)
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, shown.reading.relevance)
        assertEquals(7027.0, shown.reading.shares.sentierM, 1.0)
        assertEquals(1836.5, shown.reading.shares.cheminM, 1.0)
        assertEquals(2844.3, shown.reading.shares.carriageM, 1.0)
        assertEquals(1269.3, shown.reading.shares.gravelM, 1.0)
        assertEquals(0.0, shown.reading.shares.restrictedM, 0.0)
        assertTrue(shown.reading.sentierLeads)
        assertTrue(both.mountainTrailTitleAllowed)
        assertTrue(shown.route.notes.any { it.contains("pas une appréciation de sécurité") })
        val road = both.kept.first { it.probe == RouteVariantSearch.Kind.ORDINARY }
        assertEquals(12558.1, road.route.distanceM, 0.1)
        assertEquals(11656.3, road.reading.shares.carriageM, 1.0)
        assertEquals(185.4, road.reading.shares.sentierM, 1.0)
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, road.reading.relevance)
        assertFalse(road.route.points == shown.route.points)

        val alone = interpret(
            request,
            plan,
            listOf(
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, 200, text(shortName), 100),
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.IMPORTANCE_6, 404, """{"message":"No path found"}""", 100),
            ),
        )
        assertEquals(RouteVariantSearch.Verdict.SINGLE, alone.verdict)
        assertNull(alone.display)
        assertTrue(alone.order.isEmpty())
        assertEquals(1, alone.kept.size)
        assertEquals(12558.1, alone.kept.single().route.distanceM, 0.1)
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, alone.kept.single().reading.relevance)
        assertTrue(alone.linesFr.any { it == RouteVariantSearch.CARRIAGE_TRAIL_LIMIT })
        assertFalse(alone.substitutes)
        assertFalse(alone.linesFr.any { it.contains("vol d'oiseau") })
    }

    @Test fun longTrekAndOtherModesDoNotInheritTheTrailRefusal() {
        val request = trailRequest()
        val points = listOf(guillestre, ceillac)
        val longPlan = RouteVariantSearch.plan(request, points, legCount = 6)
        assertFalse(longPlan.pair)
        assertEquals(1, longPlan.probes.size)
        assertEquals(RouteVariantSearch.Kind.MODE_DEFAULT, longPlan.probes.single().kind)
        val longUrl = URLDecoder.decode(longPlan.probes.single().url, "UTF-8")
        assertTrue(longUrl.contains(""""key":"importance","operator":"=","value":6"""))
        assertTrue(longPlan.boundFr.contains("4"))
        val footName = "ign-guillestre-ceillac-importance6-2026-10-12.json"
        val shortName = "ign-guillestre-ceillac-shortest-2026-10-12.json"
        val foot = interpret(
            request,
            longPlan,
            listOf(RouteVariantSearch.Raw(RouteVariantSearch.Kind.MODE_DEFAULT, 200, text(footName), 100)),
        )
        assertNotNull(foot.display)
        assertEquals(12976.8, foot.display!!.route.distanceM, 0.1)
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, foot.display.reading.relevance)
        val road = interpret(
            request,
            longPlan,
            listOf(RouteVariantSearch.Raw(RouteVariantSearch.Kind.MODE_DEFAULT, 200, text(shortName), 100)),
        )
        assertNull(road.display)
        assertTrue(road.linesFr.any { it == RouteVariantSearch.CARRIAGE_TRAIL_LIMIT })
        assertEquals(1, road.kept.size)

        val roadRoute = road.kept.single().route
        assertTrue(RouteVariantSearch.carriageTrailRefused(request, roadRoute))
        assertFalse(RouteVariantSearch.carriageTrailRefused(request.copy(travel = TravelMode.BIKE), roadRoute))
        assertFalse(RouteVariantSearch.carriageTrailRefused(request.copy(mode = RunMode.EASY), roadRoute))
        assertFalse(RouteVariantSearch.carriageTrailRefused(request.copy(mode = RunMode.EASY, travel = TravelMode.RUN), roadRoute))
        assertFalse(RouteVariantSearch.carriageTrailRefused(request.copy(mode = RunMode.ROAD, travel = TravelMode.RUN), roadRoute))
        assertFalse(RouteVariantSearch.carriageTrailRefused(request.copy(mode = RunMode.HILLS, travel = TravelMode.RUN), roadRoute))

        val easy = request.copy(mode = RunMode.EASY, travel = TravelMode.RUN)
        val easyPlan = RouteVariantSearch.plan(easy, points)
        assertFalse(easyPlan.pair)
        assertFalse(URLDecoder.decode(easyPlan.probes.single().url, "UTF-8").contains("constraints="))
        val easyShown = interpret(
            easy,
            easyPlan,
            listOf(RouteVariantSearch.Raw(RouteVariantSearch.Kind.MODE_DEFAULT, 200, text(shortName), 100)),
        )
        assertNotNull(easyShown.display)
        assertEquals(12558.1, easyShown.display!!.route.distanceM, 0.1)

        val walk = request.copy(mode = RunMode.EASY, travel = TravelMode.WALK)
        val walkPlan = RouteVariantSearch.plan(walk, points)
        assertTrue(walkPlan.pair)
        val walkShown = interpret(
            walk,
            walkPlan,
            listOf(
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, 200, text(shortName), 100),
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.IMPORTANCE_6, 404, "No path found", 100),
            ),
        )
        assertNotNull(walkShown.display)
        assertEquals(12558.1, walkShown.display!!.route.distanceM, 0.1)

        val origin = GeoPoint(44.660, 6.650)
        val arrival = GeoPoint(44.672, 6.662)
        val local = trailRequest(origin, arrival)
        val localPlan = RouteVariantSearch.plan(local, listOf(origin, arrival))
        val chemin = interpret(local, localPlan, listOf(
            RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, 200, body(listOf(origin, GeoPoint(44.666, 6.656), arrival), "chemin"), 100),
            RouteVariantSearch.Raw(RouteVariantSearch.Kind.IMPORTANCE_6, 404, "No path found", 100),
        ))
        assertNotNull(chemin.display)
        assertEquals(RouteNetworkRank.Relevance.CHEMIN_LEADING, chemin.display!!.reading.relevance)
        val gravel = interpret(local, localPlan, listOf(
            RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, 200, body(listOf(origin, GeoPoint(44.666, 6.656), arrival), "Route empierrée"), 100),
            RouteVariantSearch.Raw(RouteVariantSearch.Kind.IMPORTANCE_6, 404, "No path found", 100),
        ))
        assertNotNull(gravel.display)
        assertEquals(RouteNetworkRank.Relevance.GRAVEL_LEADING, gravel.display!!.reading.relevance)
        val unknown = interpret(local, localPlan, listOf(
            RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, 200, body(listOf(origin, GeoPoint(44.666, 6.656), arrival), ""), 100),
            RouteVariantSearch.Raw(RouteVariantSearch.Kind.IMPORTANCE_6, 404, "No path found", 100),
        ))
        assertNotNull(unknown.display)
        assertEquals(RouteNetworkRank.Relevance.NATURE_UNKNOWN, unknown.display!!.reading.relevance)
    }

    @Test fun anOverlongFootVariantIsNotDrawnInPlaceOfTheRoad() {
        val origin = GeoPoint(44.660, 6.650)
        val arrival = GeoPoint(44.672, 6.662)
        val request = trailRequest(origin, arrival)
        val plan = RouteVariantSearch.plan(request, listOf(origin, arrival))
        val road = body(listOf(origin, GeoPoint(44.666, 6.656), arrival), "Route à 1 chaussée")
        val far = body(
            listOf(
                origin,
                GeoPoint(44.665, 6.648),
                GeoPoint(44.670, 6.645),
                GeoPoint(44.674, 6.652),
                GeoPoint(44.672, 6.658),
                arrival,
            ),
            "sentier",
        )
        val outcome = interpret(
            request,
            plan,
            listOf(
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, 200, road, 100),
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.IMPORTANCE_6, 200, far, 100),
            ),
        )
        assertEquals(RouteNetworkRank.Case.DETOUR_TOO_LONG, outcome.rank!!.case)
        assertEquals(2, outcome.kept.size)
        assertNull(outcome.display)
        assertTrue(outcome.order.isEmpty())
        assertFalse(outcome.substitutes)
        assertTrue(outcome.linesFr.any { it.contains("détour") })
        assertTrue(outcome.linesFr.any { it == RouteVariantSearch.CARRIAGE_TRAIL_LIMIT })
        assertFalse(outcome.kept.any { it.route.points.size < 2 })
    }

    @Test fun montDauphinArchiveStaysTheOnlyGeometryAndIsNotACarriageRefusal() {
        val body = text("ign-guillestre-montdauphin-aller-retour.json")
        val montDauphin = GeoPoint(44.6676, 6.6265)
        val request = RouteRequest(
            guillestre,
            mode = RunMode.TRAIL,
            travel = TravelMode.WALK,
            shape = RouteShape.OUT_AND_BACK,
            waypoints = listOf(RouteWaypoint("mtd", "Mont-Dauphin", montDauphin)),
        )
        val route = RouteMath.parseRoute(body, request, 0)
        val reading = RouteNetworkRank.read(route, TravelMode.WALK, RunMode.TRAIL)
        assertEquals(8434.3, reading.shares.distanceM, 0.1)
        assertEquals(3693.4, reading.shares.sentierM, 1.0)
        assertEquals(2932.2, reading.shares.carriageM, 1.0)
        assertEquals(1542.4, reading.shares.cheminM, 1.0)
        assertEquals(266.2, reading.shares.gravelM, 1.0)
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, reading.relevance)
        assertTrue(reading.sentierLeads)
        assertFalse(RouteVariantSearch.carriageTrailRefused(request, route))
        val plan = RouteVariantSearch.plan(request, RouteItinerary.points(request))
        assertTrue(plan.pair)
        assertFalse(plan.probes[1].url.contains("chemin_rural"))
        val outcome = interpret(
            request,
            plan,
            listOf(
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, 404, "No path found", 100),
                RouteVariantSearch.Raw(RouteVariantSearch.Kind.IMPORTANCE_6, 200, body, 100),
            ),
        )
        assertEquals(1, outcome.kept.size)
        assertNotNull(outcome.display)
        assertEquals(8434.3, outcome.display!!.route.distanceM, 0.1)
        assertEquals("importance 6", outcome.order.single())
        assertTrue(outcome.display.route.notes.any { it.contains("voirie routière") })
        assertFalse(outcome.substitutes)
    }

    /** Corps mimant une réponse piétonne. Ce n'est pas une réponse IGN. */
    private fun body(points: List<GeoPoint>, nature: String): String {
        val length = points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
        val coords = points.joinToString(",") { "[${it.lon},${it.lat}]" }
        return """{"profile":"pedestrian","distance":$length,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[$coords]},"portions":[{"steps":[{"distance":$length,"attributes":{"nature":"$nature","acces_pieton":"","position_par_rapport_au_sol":"0","nature_de_la_restriction":""}}]}]}"""
    }
}

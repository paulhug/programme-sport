package com.programmesport

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Jeu synthétique : les mètres et les coordonnées sont posés par le test, pas mesurés chez un fournisseur.
 * Les réponses IGN enregistrées sont dans le module osm-topology-lab.
 */
class RouteVariantSearchTest {
    private val origin = GeoPoint(44.660, 6.650)
    private val arrival = GeoPoint(44.672, 6.662)

    @Test fun hikeOpensOrdinaryThenImportanceAndNothingElse() {
        val points = listOf(origin, arrival)
        val plan = RouteVariantSearch.plan(request(), points)
        assertTrue(plan.pair)
        assertEquals(2, plan.probes.size)
        assertEquals(RouteVariantSearch.Kind.ORDINARY, plan.probes[0].kind)
        assertEquals(RouteVariantSearch.Kind.IMPORTANCE_6, plan.probes[1].kind)
        val ordinary = decode(plan.probes[0].url)
        val preferred = decode(plan.probes[1].url)
        assertFalse(ordinary.contains("constraints="))
        assertTrue(preferred.contains("\"constraintType\":\"prefer\""))
        assertTrue(preferred.contains("\"key\":\"importance\""))
        assertTrue(preferred.contains("\"value\":6"))
        listOf(ordinary, preferred).forEach { url ->
            assertFalse(url.contains("\"key\":\"nature\""))
            assertFalse(url.contains("chemin_rural"))
            assertFalse(url.contains("itineraire_vert"))
            assertFalse(url.contains("route_a_1"))
            assertTrue(url.contains("${origin.lon},${origin.lat}"))
            assertTrue(url.contains("${arrival.lon},${arrival.lat}"))
        }
        assertEquals(RouteVariantSearch.Next.Ask(plan.probes[0]), RouteVariantSearch.next(plan, emptyList(), 0, false))
    }

    @Test fun otherModesLoopsAndLongTreksStayOnOneRequest() {
        val points = listOf(origin, arrival)
        val road = RouteVariantSearch.plan(request(mode = RunMode.ROAD, travel = TravelMode.RUN), points)
        assertFalse(road.pair)
        assertEquals(1, road.probes.size)
        assertTrue(decode(road.probes.single().url).contains("\"constraintType\":\"banned\""))
        val easy = RouteVariantSearch.plan(request(mode = RunMode.EASY, travel = TravelMode.RUN), points)
        assertFalse(decode(easy.probes.single().url).contains("constraints="))
        val hills = RouteVariantSearch.plan(request(mode = RunMode.HILLS, travel = TravelMode.RUN), points)
        assertFalse(hills.pair)
        assertEquals(1, hills.probes.size)
        assertFalse(decode(hills.probes.single().url).contains("constraints="))
        assertFalse(decode(hills.probes.single().url).contains("importance"))
        val walkingHills = RouteVariantSearch.plan(request(mode = RunMode.HILLS, travel = TravelMode.WALK), points)
        assertFalse(walkingHills.pair)
        assertEquals(1, walkingHills.probes.size)
        assertFalse(decode(walkingHills.probes.single().url).contains("constraints="))
        assertFalse(decode(walkingHills.probes.single().url).contains("importance"))
        val bike = RouteVariantSearch.plan(request(mode = RunMode.ROAD, travel = TravelMode.BIKE), points)
        assertTrue(bike.probes.single().url.contains("brouter.de"))
        assertFalse(bike.probes.single().url.contains("importance"))
        val loop = RouteVariantSearch.plan(
            request().copy(shape = RouteShape.GENERATED_LOOP, waypoints = emptyList(), distanceM = 5000.0),
            listOf(origin, GeoPoint(44.666, 6.656), origin),
        )
        assertFalse(loop.pair)
        assertEquals(1, loop.probes.size)
        assertEquals(
            RouteMath.routeUrl(listOf(origin, GeoPoint(44.666, 6.656), origin), RunMode.TRAIL, TravelMode.WALK),
            loop.probes.single().url,
        )
        val venue = RouteVariantSearch.plan(request().copy(venue = arrival), points)
        assertFalse(venue.pair)
        val longTrek = RouteVariantSearch.plan(request(), points, legCount = 6)
        assertFalse(longTrek.pair)
        assertEquals(1, longTrek.probes.size)
        assertTrue(longTrek.boundFr.contains("4"))
        val stages = listOf(origin, GeoPoint(44.664, 6.654), GeoPoint(44.668, 6.658), arrival)
        val ordered = RouteVariantSearch.plan(
            request().copy(shape = RouteShape.ORDERED, waypoints = listOf(
                RouteWaypoint("m", "milieu", stages[1]),
                RouteWaypoint("n", "suite", stages[2]),
                RouteWaypoint("b", "arrivée", arrival),
            )),
            stages,
        )
        assertTrue(ordered.pair)
        assertTrue(decode(ordered.probes[0].url).contains("${stages[1].lon},${stages[1].lat}|${stages[2].lon},${stages[2].lat}"))
        val back = RouteVariantSearch.plan(
            request().copy(shape = RouteShape.OUT_AND_BACK),
            listOf(origin, arrival, origin),
        )
        assertTrue(back.pair)
        assertTrue(decode(back.probes[0].url).contains("${arrival.lon},${arrival.lat}"))
        val refused = RouteVariantSearch.plan(request(), listOf(origin))
        assertTrue(refused.probes.isEmpty())
        assertEquals(RouteVariantSearch.Stop.NO_PLAN, (RouteVariantSearch.next(refused, emptyList(), 0, false) as RouteVariantSearch.Next.Halt).stop)
    }

    @Test fun stopsWhenTheConstraintIsRefusedTheClockEndsOrTheCallDrops() {
        val plan = RouteVariantSearch.plan(request(), listOf(origin, arrival))
        val ordinary = raw(plan, 0, 200, roadBody())
        assertEquals(plan.probes[1], (RouteVariantSearch.next(plan, listOf(ordinary), 1_000, false) as RouteVariantSearch.Next.Ask).probe)
        val refused = raw(plan, 1, 400, """{"message":"constraintType is not available"}""")
        assertEquals(
            RouteVariantSearch.Stop.UNSUPPORTED_CONSTRAINT,
            (RouteVariantSearch.next(plan, listOf(ordinary, refused), 2_000, false) as RouteVariantSearch.Next.Halt).stop,
        )
        val slow = ordinary.copy(elapsedMs = RouteVariantSearch.ATTEMPT_TIMEOUT_MS + 1)
        assertEquals(RouteVariantSearch.Stop.INTERRUPTED, (RouteVariantSearch.next(plan, listOf(slow), 1_000, false) as RouteVariantSearch.Next.Halt).stop)
        assertEquals(RouteVariantSearch.Stop.BUDGET, (RouteVariantSearch.next(plan, listOf(ordinary), RouteVariantSearch.BUDGET_MS, false) as RouteVariantSearch.Next.Halt).stop)
        assertEquals(RouteVariantSearch.Stop.CANCELLED, (RouteVariantSearch.next(plan, emptyList(), 0, true) as RouteVariantSearch.Next.Halt).stop)
        val dropped = RouteVariantSearch.Raw(RouteVariantSearch.Kind.ORDINARY, null, null, 500, interrupted = true)
        assertEquals(RouteVariantSearch.Stop.INTERRUPTED, (RouteVariantSearch.next(plan, listOf(dropped), 500, false) as RouteVariantSearch.Next.Halt).stop)
        val missing = RouteVariantSearch.interpret(request(), plan, listOf(dropped), 0, RouteVariantSearch.Stop.INTERRUPTED)
        assertEquals(RouteVariantSearch.Verdict.NONE, missing.verdict)
        assertNull(missing.display)
        assertTrue(missing.kept.isEmpty())
        assertTrue(missing.linesFr.any { it.contains("vol d'oiseau") })
        assertFalse(missing.substitutes)
    }

    @Test fun differentTracesAreRankedDuplicatesStayOneAndARoadIsNotAMountainTrail() {
        val plan = RouteVariantSearch.plan(request(), listOf(origin, arrival))
        val road = roadBody()
        val trail = body(listOf(origin, GeoPoint(44.668, 6.648), arrival), "sentier")
        val ranked = read(plan, raw(plan, 0, 200, road), raw(plan, 1, 200, trail))
        assertEquals(RouteVariantSearch.Verdict.RANKED, ranked.verdict)
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.rank!!.case)
        assertEquals("importance 6", ranked.order.first())
        assertTrue(ranked.mountainTrailTitleAllowed)
        assertTrue(ranked.display!!.route.points.size > 2)
        assertFalse(ranked.display.route.points == listOf(origin, arrival))
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, ranked.display.reading.relevance)
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, ranked.kept.first { it.probe == RouteVariantSearch.Kind.ORDINARY }.reading.relevance)
        assertFalse(ranked.kept.first { it.probe == RouteVariantSearch.Kind.ORDINARY }.reading.sentierLeads)
        assertFalse(ranked.kept.first { it.label == "demande ordinaire" }.route.notes.any { it.contains("Préférence demandée") })
        assertTrue(ranked.display.route.notes.any { it.contains("Préférence demandée") })
        assertTrue(ranked.display.route.notes.any { it.contains("ne porte pas d'altitude") })
        assertNull(ranked.display.route.ascentM)
        assertFalse(ranked.substitutes)
        assertTrue(ranked.linesFr.any { it.contains("pas un sentier continu") })

        val same = read(plan, raw(plan, 0, 200, road), raw(plan, 1, 200, road))
        assertEquals(RouteVariantSearch.Verdict.IDENTICAL, same.verdict)
        assertEquals(RouteNetworkRank.Case.IDENTICAL, same.rank!!.case)
        assertTrue(same.order.isEmpty())
        assertNull(same.display)
        assertEquals(2, same.kept.size)
        assertFalse(same.mountainTrailTitleAllowed)
        assertTrue(same.linesFr.any { it.contains("route carrossable") && it.contains("tracé vérifié") })
        assertTrue(same.linesFr.any { it.contains("même tracé") || it.contains("n'a pas produit une autre géométrie") || it.contains("n'a pas créé") })

        val nudged = body(listOf(origin, RouteMath.destination(GeoPoint(44.666, 6.656), 8.0, 40.0), arrival), "Route à 1 chaussée")
        val base = body(listOf(origin, GeoPoint(44.666, 6.656), arrival), "Route à 1 chaussée")
        val duplicate = read(plan, raw(plan, 0, 200, base), raw(plan, 1, 200, nudged))
        assertTrue(RouteVariantSearch.sameTrace(duplicate.kept[0].route, duplicate.kept[1].route))
        assertFalse(RouteNetworkRank.sameGeometry(duplicate.kept[0].route, duplicate.kept[1].route))
        assertEquals(RouteVariantSearch.Verdict.IDENTICAL, duplicate.verdict)
        assertTrue(duplicate.order.isEmpty())
        assertNull(duplicate.display)
    }

    @Test fun oneGeometryNoGeometryAndARejectedBodyDoNotInventAPath() {
        val plan = RouteVariantSearch.plan(request(), listOf(origin, arrival))
        val alone = read(plan, raw(plan, 0, 200, roadBody()), raw(plan, 1, 404, """{"message":"No path found"}"""))
        assertEquals(RouteVariantSearch.Verdict.SINGLE, alone.verdict)
        assertEquals(RouteVariantSearch.Stop.COMPLETE, alone.stop)
        assertFalse(alone.mountainTrailTitleAllowed)
        assertTrue(alone.linesFr.any { it.contains("Une seule géométrie") })
        assertNull(alone.display)
        assertTrue(alone.order.isEmpty())
        assertEquals(roadBodyPoints(), alone.kept.single().route.points.size)
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, alone.kept.single().reading.relevance)
        assertTrue(alone.linesFr.any { it.contains("tracé vérifié") })
        assertFalse(alone.substitutes)

        val none = read(plan, raw(plan, 0, 404, "No path found"), raw(plan, 1, 404, "No path found"))
        assertEquals(RouteVariantSearch.Verdict.NONE, none.verdict)
        assertNull(none.display)
        assertTrue(none.kept.isEmpty())

        val broken = raw(plan, 0, 200, body(listOf(origin, RouteMath.destination(origin, 3_000.0, 0.0)), "sentier"))
        val gap = RouteVariantSearch.interpret(request(), plan, listOf(broken), 0, RouteVariantSearch.Stop.INTERRUPTED)
        assertTrue(gap.kept.isEmpty())
        assertTrue(gap.discarded.single().reasonFr.contains("discontinu") || gap.discarded.single().reasonFr.contains("Tracé"))
        assertNull(gap.display)

        val elsewhere = body(listOf(origin, GeoPoint(44.690, 6.680)), "sentier")
        val mismatch = RouteVariantSearch.interpret(
            request(),
            plan,
            listOf(raw(plan, 0, 200, elsewhere)),
            0,
            RouteVariantSearch.Stop.BUDGET,
        )
        assertTrue(mismatch.kept.isEmpty())
        assertEquals(RouteVariantSearch.Stop.BUDGET, mismatch.stop)
        assertTrue(mismatch.linesFr.any { it.contains("budget") })
    }

    @Test fun reliefBreaksRestrictionsAndAnUnrelatedPairStayHonest() {
        val plan = RouteVariantSearch.plan(request(), listOf(origin, arrival))
        val points = listOf(origin, GeoPoint(44.666, 6.656), arrival)
        val partial = body(points, "sentier", z = listOf(1400.0, null, 1500.0))
        val heights = read(plan, raw(plan, 0, 200, partial))
        assertEquals(1400.0, heights.display!!.route.points[0].elevation!!, 0.0)
        assertNull(heights.display.route.points[1].elevation)
        assertEquals(1500.0, heights.display.route.points[2].elevation!!, 0.0)
        assertNull(heights.display.route.ascentM)
        assertTrue(heights.display.route.elevationProfile.isEmpty())
        assertTrue(heights.display.route.notes.any { it.contains("ne sont pas interpolées") })
        assertTrue(heights.display.route.notes.any { it.contains("dénivelé reste inconnu") })

        val bridge = body(points, "sentier", position = "-1")
        val raised = read(plan, raw(plan, 0, 200, bridge))
        assertTrue(raised.mountainTrailTitleAllowed)
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, raised.display!!.reading.relevance)
        assertTrue(raised.display.route.notes.any { it.contains("pas ne sont pas au niveau du sol") })

        val blocked = body(points, "sentier", restriction = "accès interdit")
        val refused = read(plan, raw(plan, 0, 200, blocked))
        assertTrue(refused.kept.isEmpty())
        assertTrue(refused.discarded.single().reasonFr.contains("restriction"))

        val unknown = body(points, "")
        val blank = read(plan, raw(plan, 0, 200, unknown))
        assertEquals(RouteNetworkRank.Relevance.NATURE_UNKNOWN, blank.display!!.reading.relevance)
        assertFalse(blank.mountainTrailTitleAllowed)

        val chemin = body(listOf(origin, GeoPoint(44.669, 6.650), arrival), "chemin")
        val notSentier = read(plan, raw(plan, 0, 200, roadBody()), raw(plan, 1, 200, chemin))
        assertFalse(notSentier.mountainTrailTitleAllowed)
        assertEquals(RouteNetworkRank.Case.CHEMIN_NOT_SENTIER, notSentier.rank!!.case)

        val aside = RouteMath.destination(arrival, 120.0, 90.0)
        val other = body(listOf(origin, GeoPoint(44.666, 6.656), aside), "sentier")
        val unrelated = read(plan, raw(plan, 0, 200, roadBody()), raw(plan, 1, 200, other))
        assertEquals(RouteVariantSearch.Verdict.NOT_ALTERNATIVES, unrelated.verdict)
        assertNull(unrelated.display)
        assertFalse(unrelated.mountainTrailTitleAllowed)
        assertEquals(2, unrelated.kept.size)
    }

    private fun request(
        mode: RunMode = RunMode.TRAIL,
        travel: TravelMode = TravelMode.WALK,
    ) = RouteRequest(
        origin,
        mode = mode,
        travel = travel,
        shape = RouteShape.POINT_TO_POINT,
        waypoints = listOf(RouteWaypoint("b", "arrivée", arrival)),
    )

    private fun roadBody() = body(listOf(origin, GeoPoint(44.666, 6.656), arrival), "Route à 1 chaussée")

    private fun roadBodyPoints() = 3

    private fun read(plan: RouteVariantSearch.Plan, vararg replies: RouteVariantSearch.Raw) =
        RouteVariantSearch.interpret(request(), plan, replies.toList(), 0, RouteVariantSearch.Stop.COMPLETE)

    private fun raw(plan: RouteVariantSearch.Plan, index: Int, status: Int, body: String) =
        RouteVariantSearch.Raw(plan.probes[index].kind, status, body, 100)

    private fun decode(url: String) = URLDecoder.decode(url, "UTF-8")

    /** Corps mimant une réponse piétonne. Ce n'est pas une réponse IGN. */
    private fun body(
        points: List<GeoPoint>,
        nature: String,
        access: String = "",
        z: List<Double?>? = null,
        position: String = "0",
        restriction: String = "",
    ): String {
        val length = points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
        val coords = points.mapIndexed { index, point ->
            val height = z?.getOrNull(index)
            if (height == null) "[${point.lon},${point.lat}]" else "[${point.lon},${point.lat},$height]"
        }.joinToString(",")
        return """{"profile":"pedestrian","distance":$length,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[$coords]},"portions":[{"steps":[{"distance":$length,"attributes":{"nature":"$nature","acces_pieton":"$access","position_par_rapport_au_sol":"$position","nature_de_la_restriction":"$restriction"}}]}]}"""
    }
}


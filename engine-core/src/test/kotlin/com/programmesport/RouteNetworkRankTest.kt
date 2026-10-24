package com.programmesport

import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteNetworkRankTest {
    private val a = GeoPoint(44.660355, 6.651146)
    private val b = GeoPoint(44.6676, 6.6265)

    private fun route(id: String, metres: Double, terrain: List<RouteTerrain>, points: List<GeoPoint> = listOf(a, b), mode: RunMode = RunMode.TRAIL) =
        RunningRoute(id, id, points.first(), points, metres, null, null, mode = mode, computedAt = 0, travel = TravelMode.WALK, terrain = terrain)

    @Test fun ceillacOneWayDoesNotCountGravelAsTrail() {
        val text = javaClass.getResourceAsStream("/ign-ceillac-oneway-public.json")!!.bufferedReader().readText()
        val root = Codec.json.parseToJsonElement(text).jsonObject
        val coords = root["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        fun point(v: kotlinx.serialization.json.JsonElement) = GeoPoint(v.jsonArray[1].jsonPrimitive.double, v.jsonArray[0].jsonPrimitive.double)
        val request = RouteRequest(point(coords.first()), mode = RunMode.TRAIL, travel = TravelMode.WALK, shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("end", "arrivée", point(coords.last()))))
        val route = RouteMath.parseRoute(text, request, 0)
        val s = RouteNetworkRank.shares(route)
        // Avant : route empierrée (954 m) entrait dans trailShare → environ 62 %. Après : sentier + chemin seulement.
        assertEquals(2103.8 + 1530.4, s.footM, 1.0)
        assertEquals(2103.8, s.sentierM, 1.0)
        assertEquals(1530.4, s.cheminM, 1.0)
        assertEquals(2817.8, s.carriageM, 1.0)
        assertEquals(954.5, s.gravelM, 1.0)
        assertEquals(s.footShare!!, route.trailShare!!, 1e-9)
        assertTrue("la part à pied passe sous 50 % une fois la route empierrée retirée", route.trailShare!! < 0.50)
        assertTrue(route.trailShare!! > 0.48)
        assertTrue(route.notes.any { it.contains("route empierrée") })
        assertTrue(route.notes.any { it.contains("majorité de chemins souhaitée") })
        assertTrue(route.notes.any { it.contains("Préférence demandée") })
        val old = (s.footM + s.gravelM) / (s.footM + s.carriageM + s.gravelM)
        println("CEILLAC aller simple : part à pied ${"%.3f".format(route.trailShare)} (avant, avec route empierrée ${"%.3f".format(old)}), voirie ${s.carriageM} m")
        val one = RouteNetworkRank.rank(listOf(RouteNetworkRank.Named("aller simple", route)), TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Case.ONLY_ONE, one.case)
        assertEquals(RouteNetworkRank.Relevance.PATHS_BEFORE_CARRIAGE, one.relevance)
        assertFalse(one.sentierLeads)
        assertFalse(one.substitutes)
        assertTrue(one.linesFr.any { it.contains("dépassent la voirie") })
        assertFalse(RouteVariantSearch.carriageTrailRefused(
            RouteRequest(a, mode = RunMode.TRAIL, travel = TravelMode.WALK, shape = RouteShape.POINT_TO_POINT,
                waypoints = listOf(RouteWaypoint("end", "arrivée", b))),
            route,
        ))
    }

    @Test fun publicLoopTrailShareStaysTheShortSentierOnly() {
        val text = javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val swapped = text.replace("\"Sentier\"", "\"Route empierrée\"")
        val origin = GeoPoint(48.8674, 2.3637)
        val request = RouteRequest(origin, distanceM = 2500.0, paceSecondsPerKm = 360, mode = RunMode.TRAIL)
        val route = RouteMath.parseRoute(swapped, request, 0)
        assertEquals("une route empierrée ne compte plus comme sentier", 0.0, route.trailShare!!, 1e-9)
    }

    @Test fun trailPreferenceAsksForSupportedImportanceNotNature() {
        val url = java.net.URLDecoder.decode(RouteMath.routeUrl(listOf(a, b, a), RunMode.TRAIL, TravelMode.WALK), "UTF-8")
        assertTrue(url.contains(""""constraintType":"prefer","key":"importance","operator":"=","value":6"""))
        assertFalse(url.contains(""""key":"nature""""))
        assertFalse(url.contains("chemin_rural"))
        assertFalse(url.contains("banned"))
        val easy = RouteMath.routeUrl(listOf(a, b, a), RunMode.EASY, TravelMode.RUN)
        assertFalse(java.net.URLDecoder.decode(easy, "UTF-8").contains("constraints="))
        val road = java.net.URLDecoder.decode(RouteMath.routeUrl(listOf(a, b), RunMode.ROAD, TravelMode.RUN), "UTF-8")
        assertTrue(road.contains(""""constraintType":"banned","key":"nature","operator":"=","value":"sentier""""))
        assertTrue(road.contains("escalier"))
        assertTrue(RouteMath.footConstraints(RunMode.EASY, TravelMode.WALK).single().contains("importance"))
        assertTrue(RouteMath.footConstraints(RunMode.HILLS, TravelMode.RUN).isEmpty())
        assertTrue(RouteMath.footConstraints(RunMode.TRAIL, TravelMode.BIKE).isEmpty())
    }

    @Test fun footVariantIsPresentedFirstOnlyInsideTheDetourCap() {
        val road = route("route", 2000.0, listOf(RouteTerrain("route_à_1_chaussée", 2000.0)), listOf(a, b))
        val foot = route("sentier", 2400.0, listOf(RouteTerrain("sentier", 2400.0)), listOf(a, GeoPoint(44.664, 6.64), b))
        val ok = RouteNetworkRank.rank(listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("sentier", foot)), TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ok.case)
        assertEquals(listOf("sentier", "route"), ok.order)
        assertFalse(ok.substitutes)
        val long = route("sentier long", 4000.0, listOf(RouteTerrain("sentier", 4000.0)), listOf(a, GeoPoint(44.67, 6.70), b))
        val detour = RouteNetworkRank.rank(listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("sentier long", long)), TravelMode.RUN, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Case.DETOUR_TOO_LONG, detour.case)
        assertEquals("route", detour.order.first())
    }

    @Test fun unknownRestrictedAndRoadModeAreNotPromoted() {
        val road = route("route", 2000.0, listOf(RouteTerrain("route_à_1_chaussée", 2000.0)))
        val hidden = route("accès absent", 2100.0, listOf(RouteTerrain("Nature non renseignée", 2100.0)), listOf(a, GeoPoint(44.661, 6.63), b))
        val unknown = RouteNetworkRank.rank(listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("accès absent", hidden)), TravelMode.WALK, RunMode.EASY)
        assertEquals(RouteNetworkRank.Case.FOOT_SHARE_UNKNOWN, unknown.case)
        val closed = route("privé", 2100.0, listOf(RouteTerrain("sentier", 2100.0, "Privé")), listOf(a, GeoPoint(44.662, 6.63), b))
        val restricted = RouteNetworkRank.rank(listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("privé", closed)), TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Case.FOOT_RESTRICTED, restricted.case)
        assertEquals("route", restricted.order.first())
        val roadMode = RouteNetworkRank.rank(listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("sentier", route("sentier", 2100.0, listOf(RouteTerrain("sentier", 2100.0)), listOf(a, GeoPoint(44.663, 6.63), b)))), TravelMode.RUN, RunMode.ROAD)
        assertEquals(RouteNetworkRank.Case.ROAD_MODE_KEEPS_CARRIAGEWAY, roadMode.case)
        assertEquals("route", roadMode.order.first())
    }

    @Test fun identicalGeometriesStayIdentical() {
        val p = listOf(a, b, a)
        val one = route("facile", 1000.0, listOf(RouteTerrain("sentier", 600.0), RouteTerrain("route_à_1_chaussée", 400.0)), p)
        val two = route("trail", 1000.0, listOf(RouteTerrain("sentier", 600.0), RouteTerrain("route_à_1_chaussée", 400.0)), p)
        val r = RouteNetworkRank.rank(listOf(RouteNetworkRank.Named("facile", one), RouteNetworkRank.Named("trail", two)), TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Case.IDENTICAL, r.case)
        assertTrue(r.linesFr.any { it.contains("Tracés identiques") })
    }

    @Test fun blankNatureClassIsUnknownAndCarriagewayKeepsAccents() {
        assertEquals(RouteNetworkRank.WayClass.UNKNOWN, RouteNetworkRank.wayClass("Nature non renseignée"))
        assertEquals(RouteNetworkRank.WayClass.CARRIAGE, RouteNetworkRank.wayClass("Route à 1 chaussée"))
        assertEquals(RouteNetworkRank.WayClass.GRAVEL, RouteNetworkRank.wayClass("Route empierrée"))
        assertEquals(RouteNetworkRank.WayClass.FOOT, RouteNetworkRank.wayClass("path"))
        assertEquals(RouteNetworkRank.WayClass.FOOT, RouteNetworkRank.wayClass("Sentier"))
        assertEquals(RouteNetworkRank.WayClass.FOOT, RouteNetworkRank.wayClass("Chemin"))
        assertEquals(RouteNetworkRank.Ground.SENTIER, RouteNetworkRank.ground("Sentier"))
        assertEquals(RouteNetworkRank.Ground.CHEMIN, RouteNetworkRank.ground("Chemin"))
        assertEquals(RouteNetworkRank.Ground.FOOT_UNSPECIFIED, RouteNetworkRank.ground("path"))
        assertEquals(RouteNetworkRank.Ground.CARRIAGE, RouteNetworkRank.ground("Route à 1 chaussée"))
        assertEquals(RouteNetworkRank.Ground.UNKNOWN, RouteNetworkRank.ground("Nature non renseignée"))
        assertEquals(RouteNetworkRank.WayClass.CARRIAGE, RouteNetworkRank.wayClass("residential"))
        assertFalse(RouteNetworkRank.restricted(null))
        assertFalse(RouteNetworkRank.restricted("Libre"))
        assertTrue(RouteNetworkRank.restricted("Restreint aux ayants droit"))
        assertNull(RouteNetworkRank.shares(route("vide", 100.0, emptyList())).footShare)
    }

    /** Jeu synthétique : les mètres sont posés, pas mesurés sur une carte. */
    @Test fun syntheticSentierOutranksAnEqualFootShareOfChemin() {
        val chemin = route("chemin", 2000.0, listOf(RouteTerrain("chemin", 2000.0)))
        val sentier = route("sentier", 2300.0, listOf(RouteTerrain("sentier", 2300.0)), listOf(a, GeoPoint(44.664, 6.64), b))
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("chemin", chemin), RouteNetworkRank.Named("sentier", sentier)),
            TravelMode.WALK, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertEquals(listOf("sentier", "chemin"), ranked.order)
        assertTrue(ranked.sentierLeads)
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, ranked.relevance)
        assertFalse(ranked.substitutes)
        assertTrue(ranked.linesFr.any { it.contains("n'est pas compté comme sentier") })
    }

    /** Jeu synthétique. */
    @Test fun syntheticCheminIsNotTitledAsASentier() {
        val road = route("route", 2000.0, listOf(RouteTerrain("route_à_1_chaussée", 2000.0)))
        val chemin = route("chemin", 2400.0, listOf(RouteTerrain("chemin", 2400.0)), listOf(a, GeoPoint(44.664, 6.64), b))
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("chemin", chemin)),
            TravelMode.WALK, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.CHEMIN_NOT_SENTIER, ranked.case)
        assertEquals("chemin", ranked.order.first())
        assertFalse(ranked.sentierLeads)
        assertEquals(RouteNetworkRank.Relevance.CHEMIN_LEADING, ranked.relevance)
        assertTrue(ranked.linesFr.any { it.contains("n'est pas un sentier") })
    }

    /** Jeu synthétique : un peu de sentier ne transforme pas une route en sentier de montagne. */
    @Test fun syntheticCarriageStillLeadingIsNotAMountainTrail() {
        val road = route("route", 2000.0, listOf(RouteTerrain("route_à_1_chaussée", 2000.0)))
        val mixed = route("mixte", 2300.0, listOf(RouteTerrain("route_à_1_chaussée", 1800.0), RouteTerrain("sentier", 500.0)), listOf(a, GeoPoint(44.664, 6.64), b))
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("mixte", mixed)),
            TravelMode.RUN, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.NOT_A_MOUNTAIN_TRAIL, ranked.case)
        assertEquals("mixte", ranked.order.first())
        assertFalse(ranked.sentierLeads)
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, ranked.relevance)
        val alone = RouteNetworkRank.read(road, TravelMode.WALK, RunMode.EASY)
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, alone.relevance)
        assertFalse(alone.sentierLeads)
        val stairs = route("escalier", 1000.0, listOf(RouteTerrain("escalier", 800.0), RouteTerrain("sentier", 200.0)))
        assertEquals(RouteNetworkRank.Relevance.STEPS_LEADING, RouteNetworkRank.read(stairs, TravelMode.WALK, RunMode.TRAIL).relevance)
        val unspecified = route("osm", 1000.0, listOf(RouteTerrain("path", 1000.0)))
        val osm = RouteNetworkRank.read(unspecified, TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Relevance.UNSPECIFIED_FOOT_LEADING, osm.relevance)
        assertFalse(osm.sentierLeads)
        val blank = RouteNetworkRank.read(route("vide", 1000.0, listOf(RouteTerrain("Nature non renseignée", 1000.0))), TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Relevance.NATURE_UNKNOWN, blank.relevance)
    }

    /** Un sentier trop long ne doit pas cacher un sentier qui tient dans le plafond. */
    @Test fun anOutOfCapSentierDoesNotHideAnInCapPath() {
        val road = route("route", 2000.0, listOf(RouteTerrain("route_à_1_chaussée", 2000.0)))
        val near = route("sentier proche", 2500.0, listOf(RouteTerrain("sentier", 2500.0)), listOf(a, GeoPoint(44.664, 6.64), b))
        val far = route("sentier loin", 6000.0, listOf(RouteTerrain("sentier", 6000.0)), listOf(a, GeoPoint(44.68, 6.72), b))
        val ranked = RouteNetworkRank.rank(
            listOf(
                RouteNetworkRank.Named("route", road),
                RouteNetworkRank.Named("sentier loin", far),
                RouteNetworkRank.Named("sentier proche", near),
            ),
            TravelMode.WALK, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertEquals("sentier proche", ranked.order.first())
        assertFalse(ranked.order.first() == "route")
        assertFalse(ranked.substitutes)
    }

    /** La plus courte sans nature ne bloque pas un sentier reçu et qualifié, dans le plafond. */
    @Test fun anUnknownShortestDoesNotHideAQualifiedSentierInsideTheCap() {
        val hidden = route("inconnue", 2000.0, listOf(RouteTerrain("Nature non renseignée", 2000.0)))
        val sentier = route("sentier", 2400.0, listOf(RouteTerrain("sentier", 2400.0)), listOf(a, GeoPoint(44.664, 6.64), b))
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("inconnue", hidden), RouteNetworkRank.Named("sentier", sentier)),
            TravelMode.WALK, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertEquals("sentier", ranked.order.first())
        assertTrue(ranked.linesFr.any { it.contains("n'est pas présentée comme une route sûre") })
        val far = route("sentier loin", 5000.0, listOf(RouteTerrain("sentier", 5000.0)), listOf(a, GeoPoint(44.68, 6.72), b))
        val tooLong = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("inconnue", hidden), RouteNetworkRank.Named("sentier loin", far)),
            TravelMode.RUN, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.DETOUR_TOO_LONG, tooLong.case)
        assertEquals("inconnue", tooLong.order.first())
    }

    /**
     * Jeu synthétique. Les deux parts bougent de moins de 10 %, mais la route cesse d'être la nature la plus longue
     * et la voirie ne s'allonge pas. La variante à pied déjà reçue passe devant.
     */
    @Test fun aCarriageLeadYieldsWhenTheReceivedVariantLeavesTheRoadInsideTheCap() {
        val road = route(
            "route",
            10_000.0,
            listOf(RouteTerrain("route_à_1_chaussée", 5_200.0), RouteTerrain("sentier", 4_800.0)),
        )
        val foot = route(
            "sentier",
            10_900.0,
            listOf(RouteTerrain("sentier", 5_800.0), RouteTerrain("route_à_1_chaussée", 5_100.0)),
            listOf(a, GeoPoint(44.664, 6.64), b),
        )
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("sentier", foot)),
            TravelMode.WALK, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertEquals("sentier", ranked.order.first())
        assertTrue(ranked.sentierLeads)
        assertFalse(ranked.substitutes)
        assertTrue(ranked.linesFr.any { it.contains("sans voirie supplémentaire") })

        val withMoreRoad = route(
            "route allongée",
            12_000.0,
            listOf(RouteTerrain("sentier", 6_500.0), RouteTerrain("route_à_1_chaussée", 5_500.0)),
            listOf(a, GeoPoint(44.665, 6.645), b),
        )
        val kept = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("route allongée", withMoreRoad)),
            TravelMode.WALK, RunMode.EASY,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_GAIN_TOO_SMALL, kept.case)
        assertEquals("route", kept.order.first())

        val far = route(
            "sentier loin",
            15_000.0,
            listOf(
                RouteTerrain("sentier", 7_000.0),
                RouteTerrain("route_à_1_chaussée", 5_100.0),
                RouteTerrain("piste cyclable", 2_900.0),
            ),
            listOf(a, GeoPoint(44.68, 6.72), b),
        )
        val detour = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("sentier loin", far)),
            TravelMode.RUN, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.DETOUR_TOO_LONG, detour.case)
        assertEquals("route", detour.order.first())
        assertTrue(detour.linesFr.any { it.contains("quitte la voirie") })
    }

    /** Les côtes décrivent la voirie reçue et ne réordonnent pas pour fabriquer un sentier. */
    @Test fun hillsDoNotPromoteASentierAheadOfTheShorterRoad() {
        assertEquals(RouteNetworkRank.Practice.HILL, RouteNetworkRank.practice(TravelMode.RUN, RunMode.HILLS))
        assertEquals(RouteNetworkRank.Practice.HILL, RouteNetworkRank.practice(TravelMode.WALK, RunMode.HILLS))
        val road = route("route", 2_000.0, listOf(RouteTerrain("route_à_1_chaussée", 2_000.0)), mode = RunMode.HILLS)
        val sentier = route(
            "sentier",
            2_400.0,
            listOf(RouteTerrain("sentier", 2_400.0)),
            listOf(a, GeoPoint(44.664, 6.64), b),
            mode = RunMode.HILLS,
        )
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("sentier", sentier)),
            TravelMode.RUN, RunMode.HILLS,
        )
        assertEquals(RouteNetworkRank.Case.SHARES_ONLY, ranked.case)
        assertEquals("route", ranked.order.first())
        assertFalse(ranked.sentierLeads)
        val reading = RouteNetworkRank.read(road, TravelMode.RUN, RunMode.HILLS)
        assertEquals(RouteNetworkRank.Relevance.NOT_THIS_QUESTION, reading.relevance)
        assertFalse(reading.sentierLeads)
        assertTrue(reading.linesFr.any { it.contains("Mode côtes") })
        assertTrue(reading.linesFr.any { it.contains("ne la retire pas") })
        val walkingHills = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("route", road), RouteNetworkRank.Named("sentier", sentier)),
            TravelMode.WALK, RunMode.HILLS,
        )
        assertEquals(RouteNetworkRank.Case.SHARES_ONLY, walkingHills.case)
        assertEquals("route", walkingHills.order.first())
        assertFalse(walkingHills.sentierLeads)
    }
}


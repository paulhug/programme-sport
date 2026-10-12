package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Réponses IGN Géoplateforme `bdtopo-pgr`, profil piéton, Licence Ouverte 2.0, lues le 12/10/2026.
 * SHA `15d8b15`. Le plus court sans contrainte est comparé à `prefer importance=6`.
 * Aucune géométrie n'est fabriquée. Aucun appel réseau.
 */
class IgnFootPreferenceTest {
    private fun text(name: String) =
        javaClass.getResourceAsStream("/$name")!!.bufferedReader().readText()

    private fun parse(name: String, origin: GeoPoint, dest: GeoPoint, mode: RunMode, travel: TravelMode) =
        RouteMath.parseRoute(
            text(name),
            RouteRequest(
                origin, mode = mode, travel = travel, shape = RouteShape.POINT_TO_POINT,
                waypoints = listOf(RouteWaypoint("b", "Arrivée", dest)),
            ),
            0,
        )

    @Test fun ceillacImportance6LeavesTheCarriagewayWithoutLeavingTheValley() {
        val origin = GeoPoint(44.670282, 6.774186)
        val dest = GeoPoint(44.61673, 6.813112)
        val short = parse("ign-ceillac-oneway-public.json", origin, dest, RunMode.EASY, TravelMode.RUN)
        val pref = parse("ign-ceillac-oneway-importance6-2026-10-12.json", origin, dest, RunMode.TRAIL, TravelMode.WALK)
        val url = RouteMath.routeUrl(listOf(origin, dest), RunMode.TRAIL, TravelMode.WALK)
        assertEquals(text("ign-ceillac-oneway-importance6-2026-10-12.json.url").trim(), url)
        assertTrue(java.net.URLDecoder.decode(url, "UTF-8").contains(""""key":"importance","operator":"=","value":6"""))
        assertFalse(RouteNetworkRank.sameGeometry(short, pref))
        val a = RouteNetworkRank.shares(short)
        val b = RouteNetworkRank.shares(pref)
        assertEquals(7406.4, a.distanceM, 0.1)
        assertEquals(7607.5, b.distanceM, 0.1)
        assertEquals(2817.8, a.carriageM, 1.0)
        assertEquals(1146.6, b.carriageM, 1.0)
        assertTrue(b.footM > a.footM + 1500)
        assertEquals(0.0, b.restrictedM, 0.0)
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("plus court", short), RouteNetworkRank.Named("importance 6", pref)),
            TravelMode.WALK, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertEquals("importance 6", ranked.order.first())
        assertFalse(ranked.substitutes)
        assertTrue(pref.notes.any { it.contains("importance 6") && it.contains("pas une appréciation de sécurité") })
    }

    @Test fun guillestreToCeillacGainsTrailForAShortDetour() {
        val origin = GeoPoint(44.660355, 6.651146)
        val dest = GeoPoint(44.670282, 6.774186)
        val short = parse("ign-guillestre-ceillac-shortest-2026-10-12.json", origin, dest, RunMode.EASY, TravelMode.RUN)
        val pref = parse("ign-guillestre-ceillac-importance6-2026-10-12.json", origin, dest, RunMode.TRAIL, TravelMode.WALK)
        assertEquals(text("ign-guillestre-ceillac-shortest-2026-10-12.json.url").trim(), RouteMath.routeUrl(listOf(origin, dest), RunMode.EASY, TravelMode.RUN))
        assertEquals(text("ign-guillestre-ceillac-importance6-2026-10-12.json.url").trim(), RouteMath.routeUrl(listOf(origin, dest), RunMode.TRAIL, TravelMode.WALK))
        val a = RouteNetworkRank.shares(short)
        val b = RouteNetworkRank.shares(pref)
        assertEquals(12558.1, a.distanceM, 0.1)
        assertEquals(12976.8, b.distanceM, 0.1)
        assertTrue(a.carriageM > 11000)
        assertTrue(b.carriageM < 3000)
        assertTrue(b.footM > 8000)
        assertEquals(0.0, b.restrictedM, 0.0)
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("plus court", short), RouteNetworkRank.Named("importance 6", pref)),
            TravelMode.WALK, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertFalse(ranked.substitutes)
    }

    @Test fun guillestreLoopHasNoOtherGeometryUnderTheSupportedPreference() {
        val guil = GeoPoint(44.660355, 6.651146)
        val mtd = GeoPoint(44.6676, 6.6265)
        val trailUrl = RouteMath.routeUrl(listOf(guil, mtd, guil), RunMode.TRAIL, TravelMode.WALK)
        assertEquals(text("ign-guillestre-montdauphin-importance6-2026-10-12.url").trim(), trailUrl)
        val recorded = text("ign-guillestre-montdauphin-aller-retour.json")
        assertTrue(recorded.contains("8434.3"))
        assertFalse(trailUrl.contains("route_a_1_chaussee"))
        assertFalse(trailUrl.contains("chemin_rural"))
        assertFalse(trailUrl.contains("nature=sentier"))
    }

    @Test fun roadRunAndBikeDoNotReceiveTheFootPreference() {
        val a = GeoPoint(44.66, 6.65)
        val b = GeoPoint(44.67, 6.66)
        val road = java.net.URLDecoder.decode(RouteMath.routeUrl(listOf(a, b), RunMode.ROAD, TravelMode.RUN), "UTF-8")
        assertTrue(road.contains(""""value":"sentier""""))
        assertFalse(road.contains("importance"))
        val easy = java.net.URLDecoder.decode(RouteMath.routeUrl(listOf(a, b), RunMode.EASY, TravelMode.RUN), "UTF-8")
        assertFalse(easy.contains("constraints="))
        val bike = RouteMath.routeUrl(listOf(a, b), RunMode.TRAIL, TravelMode.BIKE)
        assertTrue(bike.contains("brouter.de"))
        assertFalse(bike.contains("importance"))
        assertTrue(RouteMath.footConstraints(RunMode.TRAIL, TravelMode.BIKE).isEmpty())
    }
}

package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Trek transfrontalier simulé : Strasbourg → Kehl → Forêt-Noire, et une traversée maritime Italie → Albanie. */
class TrekToolTest {
    private val places = mapOf("Strasbourg" to GeoPoint(48.573, 7.752), "Kehl" to GeoPoint(48.573, 7.811),
        "Freudenstadt" to GeoPoint(48.463, 8.411), "Bari" to GeoPoint(41.117, 16.872), "Durrës" to GeoPoint(41.313, 19.446))
    private val asked = mutableListOf<RouteRequest>()
    private fun straightLegs(blockSea: Boolean): suspend (RouteRequest) -> RunningRoute? = { r ->
        asked += r
        val stops = listOf(r.origin) + r.waypoints.map { it.point }
        if (blockSea && stops.any { it.lon in 17.5..19.2 }) null else {
            val pts = stops.zipWithNext().flatMap { (a, b) -> List(40) { i -> GeoPoint(a.lat + (b.lat - a.lat) * i / 40, a.lon + (b.lon - a.lon) * i / 40, 200.0 + i) } } + stops.last()
            RunningRoute("leg-${asked.size}", "Étape", r.origin, pts, TrekPlanning.cumulative(pts).last(), null, null, mode = r.mode, computedAt = 0, travel = r.travel)
        }
    }
    private fun tool(blockSea: Boolean = false) = TrekTool(leg = straightLegs(blockSea), geocode = { q -> places[q]?.let { q to it } },
        osmNear = { _, _ -> OsmPlaces.Parse(emptyList(), 0, "", "") })

    @Test fun crossBorderTrekIsComputedStageByStageThroughTheVia() = runBlocking {
        val out = tool().run(buildJsonObject { put("depart", "Strasbourg"); put("arrivee", "Freudenstadt")
            put("via", buildJsonArray { add("Kehl") }); put("jours", 3); put("pratique", "randonnee") })
        assertEquals(3, out.routes.size); assertEquals(listOf(1, 2, 3), out.routes.map { it.stage })
        assertEquals(3, asked.size) // une requête par étape, jamais un calcul géant
        assertTrue(asked.flatMap { it.waypoints }.any { it.point == places["Kehl"] })
        assertTrue(out.routes.all { it.distanceM > 0 && it.points.size >= 2 && it.points.size <= RouteProposal.MAX_POINTS })
        assertTrue(out.routes.all { it.warningsFr.any { w -> w.contains("tente et duvet") } })
        assertFalse(out.text, Regex("""48[.,]5""").containsMatchIn(out.text))
    }

    @Test fun seaCrossingIsSaidAndNoStraightSegmentIsInvented() = runBlocking {
        val out = tool(blockSea = true).run(buildJsonObject { put("depart", "Bari"); put("arrivee", "Durrës"); put("pratique", "velo") })
        assertTrue(out.text, out.text.contains("ferry"))
        assertTrue(out.routes.filter { it.distanceM == 0.0 }.all { it.points.isEmpty() })
    }

    @Test fun sixtyDaysAreAllowedAndLongStagesAreSplitUnder150Km() = runBlocking {
        val out = tool().run(buildJsonObject { put("depart", "Strasbourg"); put("arrivee", "Bari"); put("pratique", "velo"); put("jours", 2) })
        assertTrue(out.text, out.text.contains("au moins"))
        assertTrue(asked.all { r -> RouteMath.distance(r.origin, r.waypoints.last().point) < 160_000 })
        assertEquals("Indique un nombre de jours entre 1 et 60.", tool().run(buildJsonObject { put("depart", "Strasbourg"); put("arrivee", "Kehl"); put("jours", 61) }).text)
    }

    @Test fun aLongJourneyIsPreparedTenStagesAtATimeAndCanContinue() = runBlocking {
        val args = buildJsonObject { put("depart", "Strasbourg"); put("arrivee", "Bari"); put("pratique", "velo"); put("jours", 30) }
        val first = tool().run(args)
        assertEquals((1..10).toList(), first.routes.map { it.stage }); assertEquals(10, asked.size)
        assertTrue(first.text, first.text.contains("a_partir_etape=11"))
        asked.clear()
        val next = tool().run(buildJsonObject { args.forEach { (k, v) -> put(k, v) }; put("a_partir_etape", 11) })
        assertEquals((11..20).toList(), next.routes.map { it.stage }); assertEquals(10, asked.size)
        assertTrue(first.routes.last().id.substringBefore("#") == next.routes.first().id.substringBefore("#"))
        val last = tool().run(buildJsonObject { args.forEach { (k, v) -> put(k, v) }; put("a_partir_etape", 21) })
        assertEquals(30, last.routes.last().stage); assertFalse(last.text.contains("a_partir_etape="))
        assertEquals(places["Bari"], last.routes.last().points.last())
    }

    @Test fun tenStagesTakeAboutThreeLegDurationsAndTwoOsmSearches() = runBlocking {
        var osm = 0; var inFlight = 0; var peak = 0
        val slow = TrekTool(leg = { r -> inFlight++; peak = maxOf(peak, inFlight); kotlinx.coroutines.delay(300); inFlight--; straightLegs(false)(r) },
            geocode = { q -> places[q]?.let { q to it } }, osmNear = { _, _ -> osm++; OsmPlaces.Parse(emptyList(), 0, "", "") })
        val started = System.nanoTime()
        val out = slow.run(buildJsonObject { put("depart", "Strasbourg"); put("arrivee", "Freudenstadt"); put("jours", 10); put("pratique", "randonnee") })
        val ms = (System.nanoTime() - started) / 1_000_000
        assertEquals(10, out.routes.size)
        assertEquals(TrekTool.PARALLEL_LEGS, peak)
        assertTrue("10 étapes en ${ms} ms (série : 3 000 ms)", ms < 2_000)
        assertTrue("recherches OSM : $osm (avant : 30)", osm <= 4)
    }
}

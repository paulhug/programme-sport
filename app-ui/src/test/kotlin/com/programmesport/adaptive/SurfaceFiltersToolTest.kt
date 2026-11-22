package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.osmdata.RouteSurfaceReading
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Filtres « ouvert_maintenant » (trouver_lieux) et « sans_bitume » / « eclaire » (calculer_itineraire). Réponses simulées. */
class SurfaceFiltersToolTest {
    // ---- trouver_lieux · ouvert_maintenant
    private val home = GeoPoint(48.85, 2.35)
    private val paris = ZoneId.of("Europe/Paris")
    private val friday10 = ZonedDateTime.of(2026, 11, 20, 10, 0, 0, 0, paris)
    private fun lodge(name: String, lat: Double, hours: String?) = OsmPlaces.Place(name, "LODGING", lat, 2.35, "osm", "", "", hours)
    private fun places(vararg p: OsmPlaces.Place) = OsmPlaces.Parse(p.toList(), 0, OsmPlaces.LICENCE, "")
    private fun tool(parse: OsmPlaces.Parse) = PlacesTool(locate = { home }, osmNear = { _, _ -> parse }, now = { friday10 })

    @Test fun onlyPlacesReadAsOpenAreKeptAndTheOthersAreCounted() = runBlocking {
        val out = tool(places(lodge("Ouvert", 48.851, "Mo-Su 08:00-19:00"), lodge("Fermé", 48.852, "Mo-Su 12:00-19:00"),
            lodge("Sans horaires", 48.853, null), lodge("Illisible", 48.854, "sur rendez-vous")))
            .run(buildJsonObject { put("categorie", "hebergement"); put("rayon_km", 5); put("ouvert_maintenant", true) })
        assertTrue(out.text, out.text.contains("Ouvert")); assertTrue(out.text, out.text.contains("ouvert maintenant d'après ses horaires"))
        assertFalse(out.text, out.text.contains("Fermé")); assertFalse(out.text, out.text.contains("Sans horaires")); assertFalse(out.text, out.text.contains("Illisible"))
        assertTrue(out.text, out.text.contains("2 autre(s) lieu(x) sans horaires lisibles ont été écartés"))
        assertEquals(1, out.routes.size)
    }

    @Test fun nobodyOpenSaysSoWithoutInventingAnOpening() = runBlocking {
        val out = tool(places(lodge("Fermé", 48.852, "Mo-Su 12:00-19:00"), lodge("Sans horaires", 48.853, null)))
            .run(buildJsonObject { put("categorie", "hebergement"); put("ouvert_maintenant", true) })
        assertTrue(out.text, out.text.contains("Aucun lieu") && out.text.contains("ouvert maintenant"))
        assertTrue(out.text, out.text.contains("1 fermé(s), 1 sans horaires lisibles")); assertTrue(out.routes.isEmpty())
    }

    @Test fun withoutTheFilterNothingChanges() = runBlocking {
        val out = tool(places(lodge("Fermé", 48.852, "Mo-Su 12:00-19:00"), lodge("Sans horaires", 48.853, null)))
            .run(buildJsonObject { put("categorie", "hebergement") })
        assertTrue(out.text.contains("Fermé") && out.text.contains("Sans horaires")); assertFalse(out.text.contains("ouvert maintenant"))
        val spec = PlacesTool().spec.parameters["properties"]!!.jsonObject["ouvert_maintenant"]!!.jsonObject
        assertEquals("boolean", spec["type"]!!.jsonPrimitive.content)
    }

    // ---- calculer_itineraire · sans_bitume / eclaire
    private val start = GeoPoint(44.66, 6.65)
    private fun ring(bearing: Double, radius: Double) = listOf(start, RouteMath.destination(start, radius, bearing - 15),
        RouteMath.destination(start, radius * 1.2, bearing), RouteMath.destination(start, radius, bearing + 15), start)
    private val scales = listOf(1.05, 1.03, 1.0, 1.02, 0.965)
    private fun loopAt(i: Int) = ring(i * 72.0, 600.0 * scales[i])
    private fun ign(points: List<GeoPoint>): String {
        val length = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
        val coords = points.joinToString(",") { "[${it.lon},${it.lat}]" }
        return """{"profile":"pedestrian","distance":$length,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[$coords]},"portions":[{"steps":[{"distance":$length,"attributes":{"name":{"nom_1_gauche":"Chemin"}}}]}]}"""
    }
    private val km = loopAt(2).zipWithNext().sumOf { RouteMath.distance(it.first, it.second) } / 1000

    private fun run(surfaces: (List<GeoPoint>) -> RouteSurfaceReading?, vararg extra: Pair<String, JsonElement>): ToolOutput {
        var calls = 0
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = RouteController(scope, RouteService { ign(loopAt(calls++ % 5)) })
            val tool = RouteTool(controller, geocode = { "Chez moi" to start }, timeoutMs = 10_000, surfaceOf = surfaces)
            return runBlocking { tool.run(buildJsonObject { put("depart", "Chez moi"); put("distance_km", JsonPrimitive(km)); put("pratique", "course"); extra.forEach { (k, v) -> put(k, v) } }) }
        } finally { scope.cancel() }
    }
    // La part sans bitume dépend de la longueur du tracé (propre à chaque variante), donc de façon stable pour un test.
    private fun share(points: List<GeoPoint>) = if (points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) } > 0) {
        val farthest = points.maxOf { RouteMath.distance(start, it) }
        (farthest / 1000.0 * 10).coerceIn(0.0, 0.95)
    } else 0.0

    @Test fun withoutTheFiltersNoSurfaceIsMeasuredOrShown() {
        var asked = false
        val out = run({ asked = true; null })
        assertFalse(asked); assertFalse(out.text, out.text.contains("sans bitume") || out.text.contains("éclairé") || out.text.contains("Revêtement"))
    }

    @Test fun unpavedProposalsAreRankedByTheirMeasuredShareAndShowIt() {
        val out = run({ pts -> RouteSurfaceReading(share(pts), null, 0.9, 0.9) }, "sans_bitume" to JsonPrimitive(true))
        val lines = out.text.lines().filter { it.matches(Regex("^\\d\\. .*")) }
        val shares = lines.map { Regex("(\\d{1,3}) % sans bitume").find(it)!!.groupValues[1].toInt() }
        assertTrue(out.text, shares.isNotEmpty()); assertEquals(shares.sortedDescending(), shares)
        assertTrue(out.text, out.text.contains("base locale OpenStreetMap"))
        assertEquals("la proposition structurée suit le même ordre", shares.size, out.routes.size)
    }

    @Test fun litAndUnpavedCanBeCombinedAndAFragileSurfaceIsSaidSo() {
        val out = run({ RouteSurfaceReading(0.78, 0.62, 0.9, 0.5) }, "sans_bitume" to JsonPrimitive(true), "eclaire" to JsonPrimitive(true))
        assertTrue(out.text, out.text.contains("78 % sans bitume (surface connue sur 50 % du tracé) · 62 % éclairé"))
        val weak = run({ RouteSurfaceReading(0.9, null, 0.3, 0.1) }, "sans_bitume" to JsonPrimitive(true), "eclaire" to JsonPrimitive(true))
        assertFalse(weak.text, weak.text.contains("90 % sans bitume"))
        assertTrue(weak.text, weak.text.contains("revêtement mal connu sur ce tracé · éclairage inconnu sur ce tracé"))
    }

    @Test fun withoutADownloadedRegionTheAnswerSaysNotEvaluated() {
        val out = run({ null }, "sans_bitume" to JsonPrimitive(true))
        assertTrue(out.text, out.text.contains("non évalués, aucune région téléchargée") && out.text.contains("revêtement non évalué"))
        assertFalse(out.text, Regex("\\d % sans bitume").containsMatchIn(out.text))
        val props = RouteTool(RouteController(CoroutineScope(Job()), RouteService { "" })).spec.parameters["properties"]!!.jsonObject
        assertEquals("boolean", props["sans_bitume"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("boolean", props["eclaire"]!!.jsonObject["type"]!!.jsonPrimitive.content)
    }
}

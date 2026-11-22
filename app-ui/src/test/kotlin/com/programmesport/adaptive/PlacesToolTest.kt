package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class PlacesToolTest {
    private val home = GeoPoint(48.85, 2.35)
    private fun overpass(vararg p: Triple<String, Double, Double>) = OsmPlaces.parse(buildJsonObject {
        put("elements", buildJsonArray { p.forEachIndexed { i, (n, la, lo) -> add(buildJsonObject {
            put("type", "way"); put("id", i); put("center", buildJsonObject { put("lat", la); put("lon", lo) })
            put("tags", buildJsonObject { put("name", n); put("leisure", "track"); put("sport", "athletics") }) }) } })
    }.toString(), "2026-11-19")

    @Test fun listsTracksByDistanceWithoutCoordinatesForTheModel() = runBlocking {
        var asked: OsmPlaces.Category? = null
        val tool = PlacesTool(locate = { home }, osmNear = { c, _ -> asked = c
            overpass(Triple("Stade Loin", 48.89, 2.35), Triple("Piste Charléty", 48.835, 2.346), Triple("Hors rayon", 48.99, 2.35)) })
        val out = tool.run(buildJsonObject { put("categorie", "piste"); put("autour_de", "chez moi"); put("rayon_km", 5) })
        assertEquals(OsmPlaces.Category.TRACK, asked)
        assertTrue(out.text, out.text.indexOf("Piste Charléty") < out.text.indexOf("Stade Loin"))
        assertFalse(out.text.contains("Hors rayon"))
        assertFalse(out.text, Regex("""48[.,]8""").containsMatchIn(out.text))
        assertEquals(2, out.routes.size); assertEquals(1, out.routes.first().points.size)
    }

    @Test fun noPositionAndFailedSearchAreSaidPlainly() = runBlocking {
        assertTrue(PlacesTool().run(buildJsonObject { put("categorie", "parc") }).text.contains("Position du téléphone indisponible"))
        val failed = PlacesTool(locate = { home }, osmNear = { _, _ -> OsmPlaces.Parse(emptyList(), 0, "", "", failed = true) })
            .run(buildJsonObject { put("categorie", "parc") })
        assertTrue(failed.text.startsWith(OsmPlaces.FAILURE_FR) && failed.text.contains("AUCUN lieu")); assertTrue(failed.routes.isEmpty())
    }
}

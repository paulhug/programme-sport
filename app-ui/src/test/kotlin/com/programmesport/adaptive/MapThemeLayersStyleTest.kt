package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Calques de points et de chemins sur le fond vectoriel (audit des tuiles réelles du 19/11, Europe, États-Unis, Canada,
 * Australie) : les points d'eau, toilettes et refuges n'existent qu'au niveau de tuile 14. Contrats purs du style.
 */
class MapThemeLayersStyleTest {
    private fun style(layers: List<MapLayer>, themes: Set<MapTheme>) =
        Codec.json.parseToJsonElement(routeMapStyle(layers, null, emptyList(), null, null, emptyList(), null, false, themes = themes)).jsonObject

    private fun evaluate(value: JsonElement, properties: Map<String, String>): Any? {
        if (value !is JsonArray) return value.jsonPrimitive.content
        val args = value.drop(1)
        return when (value[0].jsonPrimitive.content) {
            "get" -> properties[args[0].jsonPrimitive.content]
            "literal" -> args[0].jsonArray.map { it.jsonPrimitive.content }
            "in" -> evaluate(args[0], properties) in (evaluate(args[1], properties) as List<*>)
            "any" -> args.any { evaluate(it, properties) == true }
            "all" -> args.all { evaluate(it, properties) == true }
            "!" -> evaluate(args[0], properties) != true
            "==" -> evaluate(args[0], properties) == evaluate(args[1], properties)
            else -> error("Filtre inattendu : $value")
        }
    }

    @Test fun pointLayersReadTheZoom14TilesFromZoom13OnEveryBase() {
        for (base in listOf(MapLayer.IGN, MapLayer.OSM, MapLayer.PHOTO)) {
            val doc = style(listOf(base), setOf(MapTheme.WATER, MapTheme.HUTS, MapTheme.TOILETS))
            val sources = doc.getValue("sources").jsonObject
            val main = sources.getValue(com.programmesport.map.VectorBasemapSource.SOURCE_ID).jsonObject
            val dense = sources.getValue("${com.programmesport.map.VectorBasemapSource.SOURCE_ID}-dense-poi").jsonObject
            // Mêmes tuiles que le fond (aucun nouvel hôte), déclarées en 256 px : la carte charge le niveau 14 dès le zoom 13.
            assertEquals(main.getValue("tiles"), dense.getValue("tiles"))
            assertEquals(256, dense.getValue("tileSize").jsonPrimitive.int)
            assertEquals(14, dense.getValue("maxzoom").jsonPrimitive.int)
            val layers = doc.getValue("layers").jsonArray.map { it.jsonObject }
            for (id in listOf("theme-water", "theme-huts", "theme-toilets")) {
                val layer = layers.single { it.getValue("id").jsonPrimitive.content == id }
                assertEquals(id, "${com.programmesport.map.VectorBasemapSource.SOURCE_ID}-dense-poi", layer.getValue("source").jsonPrimitive.content)
                assertEquals(id, "poi", layer.getValue("source-layer").jsonPrimitive.content)
                assertEquals(id, 13, layer.getValue("minzoom").jsonPrimitive.int)
            }
        }
    }

    @Test fun pointFiltersMatchTheClassesFoundInRealTiles() {
        val layers = style(listOf(MapLayer.IGN), setOf(MapTheme.WATER, MapTheme.HUTS, MapTheme.TOILETS)).getValue("layers").jsonArray.map { it.jsonObject }
        fun matches(id: String, cls: String, sub: String) = evaluate(layers.single { it.getValue("id").jsonPrimitive.content == id }.getValue("filter"),
            mapOf("class" to cls, "subclass" to sub)) == true
        assertTrue(matches("theme-water", "drinking_water", "drinking_water"))
        assertTrue(matches("theme-toilets", "toilets", "toilets"))
        assertTrue(matches("theme-huts", "lodging", "alpine_hut"))
        assertTrue(matches("theme-huts", "shelter", "shelter"))
        assertFalse(matches("theme-huts", "lodging", "hotel"))
        assertFalse(matches("theme-water", "toilets", "toilets"))
    }

    @Test fun runningPathsKeepEveryTrailButNotPlatformsOrCorridors() {
        val layers = style(listOf(MapLayer.IGN), setOf(MapTheme.RUN)).getValue("layers").jsonArray.map { it.jsonObject }
        val filter = layers.single { it.getValue("id").jsonPrimitive.content == "theme-run" }.getValue("filter")
        for ((cls, sub) in listOf("path" to "path", "path" to "footway", "path" to "pedestrian", "path" to "steps", "path" to "cycleway",
            "path" to "bridleway", "track" to ""))
            assertTrue("$cls/$sub", evaluate(filter, mapOf("class" to cls, "subclass" to sub)) == true)
        for (sub in listOf("platform", "corridor")) assertFalse(sub, evaluate(filter, mapOf("class" to "path", "subclass" to sub)) == true)
        assertFalse(evaluate(filter, mapOf("class" to "secondary", "subclass" to "")) == true)
    }

    @Test fun noDenseSourceWithoutPointLayers() {
        val sources = style(listOf(MapLayer.IGN), setOf(MapTheme.RUN, MapTheme.PEAKS)).getValue("sources").jsonObject
        assertFalse(sources.containsKey("${com.programmesport.map.VectorBasemapSource.SOURCE_ID}-dense-poi"))
    }

    @Test fun athleticsTracksReadTheRingAndTheStadiumPointFromDenseTiles() {
        val layers = style(listOf(MapLayer.OSM), setOf(MapTheme.TRACKS)).getValue("layers").jsonArray.map { it.jsonObject }
        fun l(id: String) = layers.single { it.getValue("id").jsonPrimitive.content == id }
        assertEquals("landuse", l("theme-tracks-fill").getValue("source-layer").jsonPrimitive.content)
        assertTrue(evaluate(l("theme-tracks").getValue("filter"), mapOf("class" to "track")) == true)
        assertFalse(evaluate(l("theme-tracks").getValue("filter"), mapOf("class" to "pitch")) == true)
        assertTrue(evaluate(l("theme-tracks-points").getValue("filter"), mapOf("class" to "athletics", "subclass" to "athletics")) == true)
        assertTrue(evaluate(l("theme-tracks-points").getValue("filter"), mapOf("class" to "pitch", "subclass" to "athletics")) == true)
        assertEquals(13, l("theme-tracks-points").getValue("minzoom").jsonPrimitive.int)
        assertEquals(MapTheme.TRACKS, mapThemeOfLayer("theme-tracks-fill"))
    }
}

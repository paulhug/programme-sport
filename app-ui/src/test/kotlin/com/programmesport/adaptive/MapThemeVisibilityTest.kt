package com.programmesport.adaptive

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Recette 19/11 : basculer un calque ne réinstalle pas le style ; tous sont construits, seuls les actifs sont visibles. */
class MapThemeVisibilityTest {
    private fun layers(themes: Set<MapTheme>) = Json.parseToJsonElement(
        routeMapStyle(listOf(MapLayer.IGN), null, emptyList(), null, null, emptyList(), null, false, themes = themes, allThemes = true)
    ).jsonObject.getValue("layers").jsonArray.map { it.jsonObject }

    private fun visibility(layer: kotlinx.serialization.json.JsonObject) =
        layer["layout"]?.jsonObject?.get("visibility")?.jsonPrimitive?.content ?: "visible"

    @Test fun everyThemeIsBuiltAndOnlyActiveOnesAreVisible() {
        val all = layers(setOf(MapTheme.WATER, MapTheme.HIKING))
        val byTheme = all.groupBy { mapThemeOfLayer(it.getValue("id").jsonPrimitive.content) }
        for (theme in listOf(MapTheme.WATER, MapTheme.HIKING, MapTheme.CYCLE, MapTheme.SKI, MapTheme.TOILETS, MapTheme.CAMPING))
            assertTrue("$theme construit", byTheme[theme].orEmpty().isNotEmpty())
        byTheme.forEach { (theme, ls) -> if (theme != null) ls.forEach {
            assertEquals("${it["id"]}", if (theme in setOf(MapTheme.WATER, MapTheme.HIKING)) "visible" else "none", visibility(it))
        } }
    }

    @Test fun theSameStructureServesEveryThemeSelection() {
        val ids = { t: Set<MapTheme> -> layers(t).map { it.getValue("id").jsonPrimitive.content } }
        assertEquals(ids(emptySet()), ids(MapTheme.entries.toSet()))
    }

    @Test fun backgroundAndRouteLayersBelongToNoTheme() {
        assertNull(mapThemeOfLayer("tiles-IGN"))
        assertNull(mapThemeOfLayer("route"))
        assertEquals(MapTheme.RUN, mapThemeOfLayer("theme-run-names"))
    }
}

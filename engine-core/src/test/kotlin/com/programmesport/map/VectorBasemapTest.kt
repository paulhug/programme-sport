package com.programmesport.map

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class VectorBasemapTest {
    @Test fun onlyKnownTilesAndTheThreeSourceVerifiedFontFamiliesCanReachTheNetwork() {
        val tile = VectorBasemapSource.resource("https://tiles.openfreemap.org/planet/latest/14/16383/0.pbf")!!
        assertEquals(VectorBasemapSource.Kind.TILE, tile.kind)
        assertEquals(2L * 1024 * 1024, tile.maxBytes)
        val glyph = VectorBasemapSource.resource("https://tiles.openfreemap.org/fonts/Noto%20Sans%20Regular/65280-65535.pbf")!!
        assertEquals(VectorBasemapSource.Kind.GLYPH, glyph.kind)
        assertEquals(1024L * 1024, glyph.maxBytes)
        for (font in VectorBasemapSource.FONTS) {
            assertEquals(VectorBasemapSource.Kind.GLYPH,
                VectorBasemapSource.resource("https://tiles.openfreemap.org/fonts/${font.replace(" ", "%20")}/0-255.pbf")!!.kind)
        }
        listOf(
            "http://tiles.openfreemap.org/planet/latest/0/0/0.pbf",
            "https://tiles.openfreemap.org.attacker.test/planet/latest/0/0/0.pbf",
            "https://tiles.openfreemap.org@attacker.test/planet/latest/0/0/0.pbf",
            "https://owner@tiles.openfreemap.org/planet/latest/0/0/0.pbf",
            "https://tiles.openfreemap.org:444/planet/latest/0/0/0.pbf",
            "https://tiles.openfreemap.org/planet/latest/15/0/0.pbf",
            "https://tiles.openfreemap.org/planet/latest/1/2/0.pbf",
            "https://tiles.openfreemap.org/planet/latest/1/0/2.pbf",
            "https://tiles.openfreemap.org/planet/latest/1/99999999999999999999/0.pbf",
            "https://tiles.openfreemap.org/planet/latest/01/0/0.pbf",
            "https://tiles.openfreemap.org/planet/latest/1/0/0.pbf?tracking=1",
            "https://tiles.openfreemap.org/planet/latest/1/0/0.pbf#fragment",
            "https://tiles.openfreemap.org/planet/latest/../0/0/0.pbf",
            "https://tiles.openfreemap.org/planet/latest/0/0/%30.pbf",
            "https://tiles.openfreemap.org/styles/liberty",
            "https://tiles.openfreemap.org/planet",
            "https://tiles.openfreemap.org/sprites/ofm.json",
            "https://tiles.openfreemap.org/fonts/Unknown/0-255.pbf",
            "https://tiles.openfreemap.org/fonts/Noto%20Sans%20Semibold/0-255.pbf",
            "https://tiles.openfreemap.org/fonts/Noto%20Sans%20Regular,Noto%20Sans%20Bold/0-255.pbf",
            "https://tiles.openfreemap.org/fonts/Noto%20Sans%20Regular/1-256.pbf",
            "https://tiles.openfreemap.org/fonts/Noto%20Sans%20Regular/0-65535.pbf",
            "https://tiles.openfreemap.org/fonts/Noto%20Sans%20Regular/65536-65791.pbf",
        ).forEach { assertNull(it, VectorBasemapSource.resource(it)) }
    }

    @Test fun bothThemesKeepAttributionPathsAndLabelsWithoutRemoteStyleOrSprites() {
        for (dark in listOf(false, true)) {
            val style = Json.parseToJsonElement(VectorBasemapStyle.json(dark)).jsonObject
            assertEquals(8, style.getValue("version").jsonPrimitive.int)
            assertFalse(style.containsKey("sprite"))
            val source = style.getValue("sources").jsonObject.getValue(VectorBasemapSource.SOURCE_ID).jsonObject
            assertEquals("vector", source.getValue("type").jsonPrimitive.content)
            assertFalse(source.containsKey("url"))
            assertEquals(VectorBasemapSource.TILES, source.getValue("tiles").jsonArray.single().jsonPrimitive.content)
            assertEquals(14, source.getValue("maxzoom").jsonPrimitive.int)
            val attribution = source.getValue("attribution").jsonPrimitive.content
            assertTrue(attribution.contains("openmaptiles.org")); assertTrue(attribution.contains("openstreetmap.org/copyright"))
            val layers = style.getValue("layers").jsonArray.map { it.jsonObject }
            assertEquals(layers.size, layers.map { it.getValue("id").jsonPrimitive.content }.distinct().size)
            assertTrue(layers.all { it.getValue("id").jsonPrimitive.content.startsWith("basemap-") })
            assertTrue(layers.any { it["id"]?.jsonPrimitive?.content == "basemap-paths" && "line-dasharray" in it.getValue("paint").jsonObject })
            val text = layers.filter { it["type"]?.jsonPrimitive?.content == "symbol" }
            assertTrue(text.isNotEmpty())
            text.forEach { assertTrue(it.getValue("layout").jsonObject.getValue("text-font").jsonArray.single().jsonPrimitive.content in VectorBasemapSource.FONTS) }
        }
        val light = VectorBasemapStyle.fragments(false).layers.first().jsonObject.getValue("paint")
        val dark = VectorBasemapStyle.fragments(true).layers.first().jsonObject.getValue("paint")
        assertNotEquals(light, dark)
    }

    @Test fun ownerRewritingCoversTilesAndGlyphsWithoutChangingPrivateOverlaySources() {
        val requests = mutableListOf<String>()
        val f = VectorBasemapStyle.fragments(false) { requests += it; "$it?owner=SYNTHETIC" }
        assertEquals(listOf(VectorBasemapSource.TILES, VectorBasemapSource.GLYPHS), requests)
        assertTrue(f.glyphs.endsWith("?owner=SYNTHETIC"))
        assertEquals(setOf(VectorBasemapSource.SOURCE_ID), f.sources.keys)
        assertFalse(f.layers.toString().contains("route-line"))
    }
}

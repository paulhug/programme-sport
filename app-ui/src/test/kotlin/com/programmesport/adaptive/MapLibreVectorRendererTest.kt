package com.programmesport.adaptive

import com.programmesport.Codec
import com.programmesport.map.VectorBasemapSource
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Style document contracts only, never a replacement for native pixels or device timings. */
class MapLibreVectorRendererTest {
    private fun style(layers:List<MapLayer>,local:Boolean=false,regional:Boolean=false,dark:Boolean=false,
        resource:(String)->String={it})=Codec.json.parseToJsonElement(routeMapStyle(layers,null,emptyList(),
            null,null,emptyList(),null,local,regionalMode=regional,tileResource=resource,dark=dark)).jsonObject

    @Test fun defaultSelectorProducesOwnedVectorResourcesBelowIgnAndPrivateOverlays() {
        val rewritten=mutableListOf<String>()
        val document=style(listOf(MapLayer.IGN,MapLayer.OSM),resource={rewritten+=it;"$it?__ps_map_view=SYNTHETIC"})
        val sources=document.getValue("sources").jsonObject
        val vector=sources.getValue(VectorBasemapSource.SOURCE_ID).jsonObject
        assertEquals("vector",vector.getValue("type").jsonPrimitive.content)
        assertEquals(14,vector.getValue("maxzoom").jsonPrimitive.int)
        assertFalse(sources.containsKey("tiles-OSM"))
        assertEquals("raster",sources.getValue("tiles-IGN").jsonObject.getValue("type").jsonPrimitive.content)
        assertTrue(rewritten.contains(VectorBasemapSource.TILES))
        assertTrue(rewritten.contains(VectorBasemapSource.GLYPHS))
        assertTrue(document.getValue("glyphs").jsonPrimitive.content.contains("__ps_map_view=SYNTHETIC"))
        val ids=document.getValue("layers").jsonArray.map {it.jsonObject.getValue("id").jsonPrimitive.content}
        assertTrue(ids.indexOf("basemap-roads")<ids.indexOf("tiles-IGN"))
        assertTrue(ids.indexOf("tiles-IGN")<ids.indexOf("route-line"))
        assertTrue(ids.indexOf("route-line")<ids.indexOf("live-position-dot"))
        assertFalse(document.containsKey("sprite"))
    }
    @Test fun localAndRegionalModesCannotIntroduceOnlineVectorOrGlyphResources() {
        for(document in listOf(style(listOf(MapLayer.OSM),local=true),style(listOf(MapLayer.OSM),regional=true))) {
            assertFalse(document.getValue("sources").jsonObject.containsKey(VectorBasemapSource.SOURCE_ID))
            assertFalse(document.containsKey("glyphs"))
            assertFalse(document.toString().contains(VectorBasemapSource.HOST))
        }
    }
    @Test fun vectorPaletteChangesWithTheThemeAndIgnRemainsOptional() {
        val light=style(listOf(MapLayer.OSM));val dark=style(listOf(MapLayer.OSM),dark=true)
        fun ground(doc:JsonObject)=doc.getValue("layers").jsonArray.first {
            it.jsonObject["id"]?.jsonPrimitive?.content=="basemap-ground"
        }.jsonObject.getValue("paint")
        assertNotEquals(ground(light),ground(dark))
        val ignOnly=style(listOf(MapLayer.IGN))
        assertFalse(ignOnly.getValue("sources").jsonObject.containsKey(VectorBasemapSource.SOURCE_ID))
        assertFalse(ignOnly.containsKey("glyphs"))
    }
    @Test fun photoKeepsRealPlaceLabelsAboveTheImageAndBelowThePrivateRoute() {
        val rewritten = mutableListOf<String>()
        val document = style(listOf(MapLayer.PHOTO), resource = { rewritten += it; "$it?__ps_map_view=SYNTHETIC" })
        assertTrue(document.getValue("sources").jsonObject.containsKey(VectorBasemapSource.SOURCE_ID))
        assertTrue(rewritten.contains(VectorBasemapSource.TILES))
        assertTrue(rewritten.contains(VectorBasemapSource.GLYPHS))
        val layers = document.getValue("layers").jsonArray.map { it.jsonObject }
        fun index(id: String) = layers.indexOfFirst { it["id"]?.jsonPrimitive?.content == id }
        assertTrue(index("basemap-place-labels") > index("tiles-PHOTO"))
        assertTrue(index("basemap-place-labels") < index("route-line"))
        assertFalse(layers.first { it["id"]?.jsonPrimitive?.content == "basemap-place-labels" }.containsKey("maxzoom"))
        assertFalse("photo must remain visible", layers.any { it["type"]?.jsonPrimitive?.content == "fill" && it["source"]?.jsonPrimitive?.content == VectorBasemapSource.SOURCE_ID })
    }
    @Test fun rasterOverlaysDoNotCoverThePlaceNames() {
        val layers = style(listOf(MapLayer.OSM, MapLayer.IGN, MapLayer.RELIEF)).getValue("layers").jsonArray.map { it.jsonObject }
        val names = layers.indexOfFirst { it["id"]?.jsonPrimitive?.content == "basemap-place-labels" }
        assertTrue(names > layers.indexOfLast { it["type"]?.jsonPrimitive?.content == "raster" })
    }

}

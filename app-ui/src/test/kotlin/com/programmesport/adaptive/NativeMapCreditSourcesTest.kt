package com.programmesport.adaptive

import com.programmesport.map.VectorBasemapSource
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Actual product JSON and credit binding. SDK module qualification pending; no GL assertion. */
class NativeMapCreditSourcesTest {
    @Test fun nativePhotoCreditsEveryActualVectorNameAndQualifiedBuildingSource() {
        val style=Json.parseToJsonElement(routeMapStyle(listOf(MapLayer.PHOTO),null,emptyList(),null,null,emptyList(),null,false)).jsonObject
        val source=style.getValue("sources").jsonObject.getValue(VectorBasemapSource.SOURCE_ID).jsonObject
        assertTrue(source.getValue("attribution").jsonPrimitive.content.contains("OpenStreetMap"))
        assertTrue(style.getValue("layers").jsonArray.any {it.jsonObject["type"]==JsonPrimitive("symbol") &&
            it.jsonObject["source"]==JsonPrimitive(VectorBasemapSource.SOURCE_ID)})
        assertTrue(style.getValue("layers").jsonArray.any {it.jsonObject["type"]==JsonPrimitive("fill-extrusion") &&
            it.jsonObject["source"]==JsonPrimitive(VectorBasemapSource.SOURCE_ID)})
        val credit=NativeMapCredits.text(MapLayer.PHOTO,true)
        listOf("IGN","OpenFreeMap","OpenMapTiles","OpenStreetMap").forEach {assertTrue(credit,credit.contains(it))}
    }
    @Test fun rasterFallbackCreditsItsActualOpenStreetMapTilesWithoutClaimingRemoteVectorSources() {
        assertTrue(MapLayer.OSM.url(0,0,0).startsWith("https://tile.openstreetmap.org/"))
        val osm=NativeMapCredits.text(MapLayer.OSM,false)
        assertTrue(osm.contains("OpenStreetMap"));assertFalse(osm.contains("OpenFreeMap"));assertFalse(osm.contains("OpenMapTiles"))
        assertEquals("https://www.openstreetmap.org/copyright",NativeMapCredits.primaryUrl(MapLayer.OSM,false))
        assertEquals("Crédits OpenStreetMap ↗",NativeMapCredits.primaryLabel(MapLayer.OSM,false))
        assertEquals("https://openfreemap.org/",NativeMapCredits.primaryUrl(MapLayer.OSM,true))
        val photo=NativeMapCredits.text(MapLayer.PHOTO,false)
        assertTrue(photo.contains("IGN"));assertFalse(photo.contains("OpenStreetMap"))
    }
    @Test fun localRegionalAndOverlayCreditsDoNotDependOnPriorOnlineOrPerspectiveStyle() {
        val region="© contributeurs OpenStreetMap · ODbL · Région synthétique"
        for(native in listOf(false,true))for(layer in listOf(MapLayer.IGN,MapLayer.OSM,MapLayer.PHOTO)) {
            assertEquals(region,NativeMapCredits.text(layer,native,regional=true,regionalAttribution=region))
            assertEquals("IGN · Licence Ouverte 2.0",NativeMapCredits.text(layer,native,local=true))
        }
        val overlays=NativeMapCredits.text(MapLayer.OSM,true,ignOverlay=true,winter=true)
        assertTrue(overlays.contains("IGN"));assertTrue(overlays.contains("Petzl"))
        assertFalse(NativeMapCredits.text(MapLayer.PHOTO,true).contains("Petzl"))
        assertTrue(NativeMapCredits.text(MapLayer.IGN,true,regional=true,regionalAttribution=" ").contains("OpenStreetMap"))
    }
}

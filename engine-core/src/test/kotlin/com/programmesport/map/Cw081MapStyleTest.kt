package com.programmesport.map

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class Cw081MapStyleTest {
    @Test fun footwaysHaveTheirOwnThinMutedLineWhileTrailsKeepTheirAdoptedOrangeDash() {
        for (dark in listOf(false,true)) {
            val layers=VectorBasemapStyle.fragments(dark).layers.map {it.jsonObject}.associateBy {it.getValue("id").jsonPrimitive.content}
            fun paint(id:String)=layers.getValue("basemap-$id").getValue("paint").jsonObject
            val foot=paint("footways")
            assertEquals(VectorBasemapStyle.palette(dark).road,foot.getValue("line-color").jsonPrimitive.content)
            assertFalse(foot.containsKey("line-dasharray"))
            assertEquals(.5,foot.getValue("line-opacity").jsonPrimitive.double,0.0)
            val width=foot.getValue("line-width").jsonArray
            assertEquals(15,width[5].jsonPrimitive.int)
            assertEquals(.6,width[6].jsonPrimitive.double,0.0)
            assertEquals(17,width[7].jsonPrimitive.int)
            assertEquals(1.0,width[8].jsonPrimitive.double,0.0)
            for(id in listOf("paths","tracks")) {
                assertEquals(VectorBasemapStyle.palette(dark).path,paint(id).getValue("line-color").jsonPrimitive.content)
                assertEquals(listOf(4.0,2.0),paint(id).getValue("line-dasharray").jsonArray.map {it.jsonPrimitive.double})
                assertEquals(1.6,paint(id).getValue("line-width").jsonArray[6].jsonPrimitive.double,0.0)
            }
            val filter=layers.getValue("basemap-footways").getValue("filter").toString()
            assertTrue(filter.contains("class") && filter.contains("subclass") && filter.contains("footway"))
            assertFalse(filter.contains("sidewalk") || filter.contains("crossing")) // Absent OMT tag must not become a no-op promise.
        }
    }
    @Test fun clearanceUsesOnlyExistingGeometryAndReservesPlacementWithoutHidingTheMarker() {
        val layers=MapLabelClearance.layers("route","measured-real","live-position").map {it.jsonObject}
        assertEquals(listOf("route","measured-real","live-position"),layers.map {it.getValue("source").jsonPrimitive.content})
        assertEquals(3,layers.size)
        for((index,layer) in layers.withIndex()) {
            assertEquals("symbol",layer.getValue("type").jsonPrimitive.content)
            val layout=layer.getValue("layout").jsonObject
            assertEquals(MapLabelClearance.ICON_ID,layout.getValue("icon-image").jsonPrimitive.content)
            assertTrue(layout.getValue("icon-allow-overlap").jsonPrimitive.boolean)
            assertFalse(layout.getValue("icon-ignore-placement").jsonPrimitive.boolean)
            assertFalse(layer.containsKey("filter"));assertFalse(layer.containsKey("paint"))
            if(index<2) {assertEquals("line",layout.getValue("symbol-placement").jsonPrimitive.content);assertEquals(12,layout.getValue("symbol-spacing").jsonPrimitive.int)}
            else assertEquals(28.0,layout.getValue("icon-size").jsonPrimitive.double*MapLabelClearance.ICON_SIDE_PIXELS,0.0)
        }
    }
    @Test fun regionalOpenMapTilesInheritsTheFootwaySplitWithoutRemoteTextOrRoadReclassification() {
        val card=com.programmesport.regional.RegionalAtlas.Card("cw081-test","Synthetic",0.0,0.0,1.0,1.0,
            "ODbL-1.0","Synthetic attribution","2026-11-04","Synthetic")
        val metadata=com.programmesport.regional.RegionalAtlas.metadata(card,com.programmesport.regional.RegionalStyleProfile.Schema.OPENMAPTILES)
        for(dark in listOf(false,true)) {
            val f=com.programmesport.regional.RegionalMapStyle.fragments("/tmp/synthetic.pmtiles",metadata,card.attribution,dark)
            val layers=f.layers.map {it.jsonObject}.associateBy {it.getValue("id").jsonPrimitive.content}
            assertTrue(layers.containsKey("regional-footways"))
            assertEquals(VectorBasemapStyle.palette(dark).road,layers.getValue("regional-footways").getValue("paint").jsonObject.getValue("line-color").jsonPrimitive.content)
            assertEquals(VectorBasemapStyle.palette(dark).path,layers.getValue("regional-paths").getValue("paint").jsonObject.getValue("line-color").jsonPrimitive.content)
            assertTrue(layers.values.none {it.getValue("type").jsonPrimitive.content=="symbol"})
            assertFalse(f.sources.toString().contains("https://"))
        }
    }

}

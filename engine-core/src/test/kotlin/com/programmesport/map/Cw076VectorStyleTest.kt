package com.programmesport.map

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** The adopted document's actual style contract; no claim about native pixels. */
class Cw076VectorStyleTest {
    private fun layers(dark:Boolean)=VectorBasemapStyle.fragments(dark).layers.map {it.jsonObject}.associateBy {it.getValue("id").jsonPrimitive.content}
    private fun paint(l:Map<String,JsonObject>,id:String)=l.getValue("basemap-$id").getValue("paint").jsonObject
    private fun colour(l:Map<String,JsonObject>,id:String,key:String)=paint(l,id).getValue(key).jsonPrimitive.content
    @Test fun bothThemesUseEveryAdoptedSurfaceAndTypographyColourWithoutInventingTerrain() {
        for(dark in listOf(false,true)) {
            val l=layers(dark)
            val expected=if(dark) listOf("#1E211F","#25332A","#27302A","#34312C","#3A4246","#28485A","#3D6B82","#2C2E2C","#242725")
                else listOf("#F0EEE5","#CDDCC8","#DCE5D3","#DAD3C7","#F4F7F8","#8DBDCF","#79AFC5","#E3DED3","#E9E5DB")
            assertEquals(expected,listOf(colour(l,"ground","background-color"),colour(l,"vegetation","fill-color"),colour(l,"grass","fill-color"),
                colour(l,"rock","fill-color"),colour(l,"snow","fill-color"),colour(l,"water","fill-color"),colour(l,"streams","line-color"),
                colour(l,"buildings","fill-color"),colour(l,"urban","fill-color")))
            assertEquals(14,l.getValue("basemap-buildings").getValue("minzoom").jsonPrimitive.int)
            assertEquals(.6,paint(l,"buildings").getValue("fill-opacity").jsonPrimitive.double,0.0)
            assertEquals(1.0,paint(l,"streams").getValue("line-width").jsonPrimitive.double,0.0)
            assertEquals(3.0,paint(l,"rivers").getValue("line-width").jsonPrimitive.double,0.0)
            for((id,font) in listOf("place-labels" to VectorBasemapSource.FONT_BOLD,"peak-labels" to VectorBasemapSource.FONT_ITALIC,
                "water-labels" to VectorBasemapSource.FONT_ITALIC,"path-labels" to VectorBasemapSource.FONT)) {
                assertEquals(font,l.getValue("basemap-$id").getValue("layout").jsonObject.getValue("text-font").jsonArray.single().jsonPrimitive.content)
                assertEquals(1.5,paint(l,id).getValue("text-halo-width").jsonPrimitive.double,0.0)
                assertEquals(expected.first(),colour(l,id,"text-halo-color"))
            }
            assertEquals(if(dark)"#7FC3B8" else "#237E73",colour(l,"water-labels","text-color"))
            assertEquals(if(dark)"#E7A07A" else "#9A5434",colour(l,"path-labels","text-color"))
            assertEquals(if(dark)"#D8D2C6" else "#5C5346",colour(l,"peak-labels","text-color"))
            assertTrue(l.values.none {it["type"]?.jsonPrimitive?.content=="hillshade" || it["source-layer"]?.jsonPrimitive?.content=="contour"})
            assertFalse(VectorBasemapStyle.json(dark).contains("raster-dem"))
        }
    }
    @Test fun trailsAndCyclingStayAboveRoadsWithExactWidthsAndNoEarlyStreetNames() {
        for(dark in listOf(false,true)) {
            val l=layers(dark);val order=l.keys.toList()
            for((id,width) in listOf("secondary-roads" to 3.0,"roads" to 4.0,"motorways" to 5.0,"paths" to 1.6,"tracks" to 1.6,"cycleways" to 1.6,"rail" to 1.0)) {
                val e=paint(l,id).getValue("line-width").jsonArray
                val at15=(3 until e.size step 2).first {e[it].jsonPrimitive.int==15}
                assertEquals(width,e[at15+1].jsonPrimitive.double,0.0)
            }
            for(id in listOf("paths","tracks","cycleways")) {
                assertTrue(order.indexOf("basemap-$id")>order.indexOf("basemap-secondary-roads"))
                assertEquals(12,l.getValue("basemap-$id").getValue("minzoom").jsonPrimitive.int)
                assertEquals(listOf(4.0,2.0),paint(l,id).getValue("line-dasharray").jsonArray.map {it.jsonPrimitive.double})
            }
            assertEquals(if(dark)"#E08B5E" else "#C06D45",colour(l,"paths","line-color"))
            assertEquals(if(dark)"#5FA2E0" else "#267BC4",colour(l,"cycleways","line-color"))
            assertEquals(15,l.getValue("basemap-road-labels").getValue("minzoom").jsonPrimitive.int)
            assertEquals("line",l.getValue("basemap-path-labels").getValue("layout").jsonObject.getValue("symbol-placement").jsonPrimitive.content)
            val casing=l.filterKeys {it.endsWith("casing")}.values
            if(dark)assertTrue(casing.isEmpty()) else assertTrue(casing.all {it.getValue("minzoom").jsonPrimitive.int==11})
            val poi=l.getValue("basemap-outdoor-labels").getValue("filter").toString()
            assertTrue(poi.contains("alpine_hut") && poi.contains("drinking_water"));assertFalse(poi.contains("restaurant") || poi.contains("shop"))
        }
    }
}

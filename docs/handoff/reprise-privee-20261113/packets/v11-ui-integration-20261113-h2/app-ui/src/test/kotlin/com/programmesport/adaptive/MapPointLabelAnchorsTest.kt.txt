package com.programmesport.adaptive

import com.programmesport.Codec
import com.programmesport.map.VectorBasemapStyle
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Style contract only. Native placement/extrusion pixels still require the admitted AVD recipe. */
class MapPointLabelAnchorsTest {
    @Test fun actualOsmAndPhotoPointNamesCanTryOtherAnchorsWithoutChangingFontSourceOrLineLabels() {
        for(dark in listOf(false,true))for(layer in listOf(MapLayer.OSM,MapLayer.PHOTO)) {
            val doc=Codec.json.parseToJsonElement(routeMapStyle(listOf(layer),null,emptyList(),null,null,
                emptyList(),null,false,dark=dark)).jsonObject
            val layers=doc.getValue("layers").jsonArray.map {it.jsonObject}.associateBy {it.getValue("id").jsonPrimitive.content}
            for(id in listOf("place","peak","water","outdoor")) {
                val point=layers.getValue("basemap-$id-labels")
                val layout=point.getValue("layout").jsonObject
                assertEquals(8,layout.getValue("text-variable-anchor").jsonArray.distinct().size)
                assertEquals("auto",layout.getValue("text-justify").jsonPrimitive.content)
                assertEquals(.8,layout.getValue("text-radial-offset").jsonPrimitive.double,0.0)
                assertFalse(layout.getValue("text-allow-overlap").jsonPrimitive.boolean)
                assertTrue(layout.getValue("text-field").toString().contains("name"))
                assertTrue(layout.getValue("text-font").jsonArray.single().jsonPrimitive.content.contains("Noto"))
            }
            for(id in listOf("river","path","road")) {
                val layout=layers.getValue("basemap-$id-labels").getValue("layout").jsonObject
                assertEquals("line",layout.getValue("symbol-placement").jsonPrimitive.content)
                assertFalse(layout.containsKey("text-variable-anchor"))
            }
            assertTrue(layers.containsKey("position-label-clearance"))
        }
    }
    @Test fun footwayThinPaleTreatmentAndAllRealSourceLayersStayIntact() {
        for(dark in listOf(false,true)) {
            val fragments=VectorBasemapStyle.fragments(dark)
            val layers=fragments.layers.map {it.jsonObject}
            val foot=layers.single {it.getValue("id").jsonPrimitive.content=="basemap-footways"}
            val paint=foot.getValue("paint").jsonObject
            assertEquals(.5,paint.getValue("line-opacity").jsonPrimitive.double,0.0)
            val widths=paint.getValue("line-width").jsonArray
            assertEquals(listOf(.09,.6,1.0),(4 until widths.size step 2).map {widths[it].jsonPrimitive.double})
            assertTrue(layers.indexOf(foot)<layers.indexOfFirst {it.getValue("id").jsonPrimitive.content=="basemap-secondary-roads"})
            assertEquals("transportation",foot.getValue("source-layer").jsonPrimitive.content)
        }
    }
}

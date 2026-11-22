package com.programmesport.map
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** CW081 amendment: background footways yield to streets, while hiking paths/tracks keep priority. */
class FootwayLayerOrderTest {
    @Test fun footwaysStayBelowAllStreetsAndCasingsWhileTrailsStayAboveThemInBothThemes() {
        for(dark in listOf(false,true)) {
            val ids=VectorBasemapStyle.fragments(dark).layers.map {it.jsonObject.getValue("id").jsonPrimitive.content}
            val foot=ids.indexOf("basemap-footways")
            assertTrue("A separate muted footway layer is required",foot>=0)
            val roads=listOf("basemap-secondary-roads","basemap-roads","basemap-motorways")+
                ids.filter {it.endsWith("casing")}
            for(road in roads) {
                assertTrue("Footways must remain below $road in dark=$dark",foot<ids.indexOf(road))
                for(trail in listOf("basemap-paths","basemap-tracks"))
                    assertTrue("$trail must retain hiking priority above $road",ids.indexOf(trail)>ids.indexOf(road))
            }
        }
    }
}

package com.programmesport.adaptive

import com.programmesport.Codec
import com.programmesport.GeoPoint
import com.programmesport.outing.MeasuredTrace
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class MeasuredTraceMapStyleTest {
    @Test fun theActualMapStyleHasSeparateMeasuredSegmentsAndKeepsThePlannedSource() {
        val a = listOf(GeoPoint(45.0, 6.0), GeoPoint(45.001, 6.0))
        val b = listOf(GeoPoint(46.0, 7.0), GeoPoint(46.001, 7.0))
        val style = Codec.json.parseToJsonElement(routeMapStyle(emptyList(), null, emptyList(), null, null,
            emptyList(), null, false, measured = listOf(a, b))).jsonObject
        val sources = style.getValue("sources").jsonObject
        assertTrue(sources.containsKey("route"))
        val features = sources.getValue(MeasuredTrace.MAP_SOURCE).jsonObject.getValue("data").jsonObject.getValue("features").jsonArray
        assertEquals(2, features.size)
        features.forEach { f ->
            val geometry = f.jsonObject.getValue("geometry").jsonObject
            assertEquals("LineString", geometry.getValue("type").jsonPrimitive.content)
            assertEquals(2, geometry.getValue("coordinates").jsonArray.size)
        }
        assertEquals("measured", style.getValue("layers").jsonArray.single { it.jsonObject["id"]?.jsonPrimitive?.content == "measured-line" }
            .jsonObject.getValue("source").jsonPrimitive.content)
    }

    @Test fun anIsolatedAnchorIsAPointAndNeverAOnePointLine() {
        val style = Codec.json.parseToJsonElement(routeMapStyle(emptyList(), null, emptyList(), null, null,
            emptyList(), null, false, measuredAnchors = listOf(GeoPoint(45.0, 6.0)))).jsonObject
        val sources = style.getValue("sources").jsonObject
        fun features(key: String) = sources.getValue(key).jsonObject.getValue("data").jsonObject.getValue("features").jsonArray
        assertTrue(features(MeasuredTrace.MAP_SOURCE).isEmpty())
        assertEquals("Point", features(MeasuredTrace.ANCHOR_SOURCE).single().jsonObject.getValue("geometry")
            .jsonObject.getValue("type").jsonPrimitive.content)
    }
}

package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.outing.MeasuredTrace
import java.util.concurrent.CancellationException
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class NativeMapMeasuredEncoderTest {
    private val points = (0 until 20_000).map {GeoPoint(45.0+it*.00000001,6.0)}
    private val segments = listOf(points.take(10_000),points.drop(10_000))

    @Test fun styleChangesAndAnchorOnlyUpdatesReuseCompleteTraceWithoutChangingAnySourcePoint() {
        val encoder = NativeMapMeasuredEncoder()
        var visits = 0
        val json = encoder.trace(segments) {visits++}
        val firstWork = visits
        assertEquals(MeasuredTrace.geoJson(segments),json)
        val publisher = NativeMapSourcePublication()
        val writes = mutableListOf<String>()
        val style = Any()
        publisher.publish(style,mapOf(MeasuredTrace.MAP_SOURCE to json)) {id,_->writes+=id}
        repeat(12) { index ->
            val anchors = encoder.anchors(listOf(GeoPoint(46.0+index*.0001,6.5))) {}
            publisher.publish(style,mapOf(MeasuredTrace.ANCHOR_SOURCE to anchors)) {id,_->writes+=id}
            assertSame(json,encoder.trace(segments) {visits++})
        }
        assertEquals("Only one cancellation check per unchanged trace, no vertex traversal",firstWork+12,visits)
        assertEquals(1,writes.count {it==MeasuredTrace.MAP_SOURCE})
        publisher.publish(Any(),mapOf(MeasuredTrace.MAP_SOURCE to encoder.trace(segments) {visits++})) {id,_->writes+=id}
        assertEquals(2,writes.count {it==MeasuredTrace.MAP_SOURCE})
        val features = Json.parseToJsonElement(json).jsonObject.getValue("features").jsonArray
        assertEquals(2,features.size)
        assertEquals(20_000,features.sumOf {it.jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray.size})
    }

    @Test fun cancelledOldGeometryNeverCachesAPartialTraceAndEmptyNewRecordingClearsOldSources() {
        val encoder = NativeMapMeasuredEncoder()
        var visited = 0
        assertTrue(runCatching {encoder.trace(segments) {
            visited++
            if(visited==100)throw CancellationException("superseded synthetic outing")
        }}.exceptionOrNull() is CancellationException)
        val complete = encoder.trace(segments) {}
        assertEquals(MeasuredTrace.geoJson(segments),complete)
        val style = Any()
        val publisher = NativeMapSourcePublication()
        publisher.publish(style,mapOf(MeasuredTrace.MAP_SOURCE to complete)) {_,_->}
        var published: String? = null
        publisher.publish(style,mapOf(MeasuredTrace.MAP_SOURCE to encoder.trace(emptyList()) {})) {_,json->published=json}
        assertEquals(MeasuredTrace.geoJson(emptyList()),published)
        assertTrue(Json.parseToJsonElement(published!!).jsonObject.getValue("features").jsonArray.isEmpty())
        assertEquals(20_000,points.size)
    }
}

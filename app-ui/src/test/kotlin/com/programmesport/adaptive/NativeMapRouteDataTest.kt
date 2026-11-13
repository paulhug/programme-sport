package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import java.util.concurrent.CancellationException
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Deterministic work counters and exact GeoJSON, never a handset/GPU timing claim. */
class NativeMapRouteDataTest {
    private val points = (0 until 20_000).map { GeoPoint(45.0+it*.00000001,6.0) }
    private fun route() = RunningRoute("same-id","Synthétique",points.first(),points,220.0,null,null,
        mode=RunMode.EASY,computedAt=1)
    private fun read(route: RunningRoute) = NativeMapRouteData.read(route,emptyList(),false,route.origin,null,emptyList())
    private fun count(json: String): Int = Json.parseToJsonElement(json).jsonObject.getValue("features").jsonArray
        .sumOf {it.jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray.size}

    @Test fun incrementalEncodingMatchesPreviousJsonTreeByteForByteWithoutFlatteningSourceSegments() {
        val segments = listOf(listOf(GeoPoint(-0.0,1e-8),GeoPoint(45.123456789,179.999999)),
            emptyList(),listOf(GeoPoint(0.0,0.0)),listOf(GeoPoint(-45.0,-179.9),GeoPoint(-44.999,179.9)))
        val previous = JsonObject(mapOf("type" to JsonPrimitive("FeatureCollection"),
            "features" to JsonArray(segments.filter {it.size>1}.map {segment ->
                JsonObject(mapOf("type" to JsonPrimitive("Feature"),"properties" to JsonObject(emptyMap()),
                    "geometry" to JsonObject(mapOf("type" to JsonPrimitive("LineString"),"coordinates" to JsonArray(
                        segment.map {JsonArray(listOf(JsonPrimitive(it.lon),JsonPrimitive(it.lat)))})))))
            }))).toString()
        assertEquals(previous,mapRouteSegmentsJson(segments))
        assertEquals(2,Json.parseToJsonElement(previous).jsonObject.getValue("features").jsonArray.size)
    }

    @Test fun denseRecompositionsAndMetadataChangesReuseEveryRouteVertexAndAvoidNativeWrites() {
        val source = route()
        val encoder = NativeMapRouteEncoder()
        val publication = NativeMapSourcePublication()
        val style = Any()
        var baselineVisits = 0
        var cachedVisits = 0
        var writes = 0
        var prepared: Map<String,String> = emptyMap()
        repeat(12) { tick ->
            val snapshot = source.copy(name="Même parcours, lecture $tick",computedAt=100L+tick)
            // Former route/style dependency recomputed the same complete route for metadata changes.
            val baseline = mapRouteSegmentsJson(read(snapshot).route) {baselineVisits++}
            prepared = encoder.prepare(read(snapshot)) {cachedVisits++}
            assertEquals(baseline,prepared.getValue("route"))
            publication.publish(style,prepared) {_,_->writes++}
        }
        assertEquals(20_000,count(prepared.getValue("route")))
        assertEquals(5,writes)
        assertTrue("The same synthetic vertices are visited once, not for each metadata tick",cachedVisits < baselineVisits/5)
        publication.publish(Any(),prepared) {_,_->writes++}
        assertEquals("New actual Style needs all sources even with identical geometry",10,writes)
    }

    @Test fun sameRouteIdWithCorrectedInteriorGeometryPublishesNewVerticesAndKeepsSourceGaps() {
        val encoder = NativeMapRouteEncoder()
        val publication = NativeMapSourcePublication()
        val style = Any()
        val original = route().copy(segments=listOf(points.take(10_000),points.drop(10_000)))
        val before = encoder.prepare(read(original))
        publication.publish(style,before) {_,_->}
        val correction = points.toMutableList().also {it[5_000]=GeoPoint(45.123456,6.654321)}
        val edited = original.copy(points=correction,segments=listOf(correction.take(10_000),correction.drop(10_000)))
        val after = encoder.prepare(read(edited))
        val changed = mutableListOf<String>()
        publication.publish(style,after) {id,_->changed+=id}
        assertEquals(listOf("route"),changed)
        val features = Json.parseToJsonElement(after.getValue("route")).jsonObject.getValue("features").jsonArray
        assertEquals(2,features.size)
        assertEquals(20_000,count(after.getValue("route")))
        val actual = features[0].jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray[5_000].jsonArray
        assertEquals(6.654321,actual[0].jsonPrimitive.double,0.0)
        assertEquals(45.123456,actual[1].jsonPrimitive.double,0.0)
    }

    @Test fun cancelledPreparationCannotCacheAPartialRouteOrSuppressTheFollowingCompletePublication() {
        val encoder = NativeMapRouteEncoder()
        var visits = 0
        val cancelled = runCatching {encoder.prepare(read(route())) {
            visits++
            if(visits==1_000)throw CancellationException("synthetic superseded route")
        }}.exceptionOrNull()
        assertTrue(cancelled is CancellationException)
        var retried = 0
        val complete = encoder.prepare(read(route())) {retried++}
        assertTrue(retried>=20_000)
        assertEquals(20_000,count(complete.getValue("route")))
    }
}

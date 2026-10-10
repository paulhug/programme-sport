package com.programmesport

import java.io.File
import java.util.zip.ZipFile
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class OsmTopologyEvidenceTest {
    private fun way(id:Int,nodes:List<Int>,lon:List<Double>,tags:Map<String,String> = mapOf("highway" to "path"))=buildJsonObject {
        put("type","way");put("id",id);put("nodes",JsonArray(nodes.map(::JsonPrimitive)))
        put("geometry",JsonArray(lon.map {buildJsonObject {put("lat",44.66);put("lon",it)}}))
        put("tags",JsonObject(tags.mapValues {JsonPrimitive(it.value)}))
    }
    private fun network(vararg ways:JsonObject)=OsmTopologyEvidence.parse(buildJsonObject {put("elements",JsonArray(ways.toList()))}.toString())

    @Test fun topologyNeedsSharedNodeIdentityAndCoordinatesAndRespectsExplicitDirection() {
        val n=network(way(1,listOf(10,11),listOf(6.77,6.78)),way(2,listOf(11,12),listOf(6.78,6.79)))
        assertTrue(n.assess(listOf(OsmWayRef(1),OsmWayRef(2)),TravelMode.WALK).topologyProven)
        assertTrue(n.assess(listOf(OsmWayRef(2,true),OsmWayRef(1,true)),TravelMode.WALK).topologyProven)
        assertFalse(n.assess(listOf(OsmWayRef(1),OsmWayRef(2,true)),TravelMode.WALK).topologyProven)
        assertFalse(n.assess(listOf(OsmWayRef(1),OsmWayRef(99)),TravelMode.WALK).topologyProven)
        val parallel=network(way(1,listOf(10,11),listOf(6.77,6.78)),way(2,listOf(20,21),listOf(6.78,6.79)))
        assertEquals(OsmTopologyProblem.UNPROVEN_JUNCTION,parallel.assess(listOf(OsmWayRef(1),OsmWayRef(2)),TravelMode.WALK).issues.single().problem)
        val conflict=network(way(1,listOf(10,11),listOf(6.77,6.78)),way(2,listOf(11,12),listOf(6.780001,6.79)))
        assertTrue(conflict.assess(listOf(OsmWayRef(1)),TravelMode.WALK).issues.any {it.problem==OsmTopologyProblem.CONFLICTING_NODE_GEOMETRY})
    }
    @Test fun accessDoesNotCertifyActivityDifficultyOrExposureAndConditionalIsUnresolved() {
        val tags=mapOf("highway" to "path","access" to "private","foot" to "yes","bicycle" to "no","sac_scale" to "alpine_hiking","trail_visibility" to "no")
        val n=network(way(1,listOf(10,11),listOf(6.77,6.78),tags))
        val walk=n.assess(listOf(OsmWayRef(1)),TravelMode.WALK).ways.single()
        assertEquals(OsmAccessState.ALLOWED_BY_TAG,walk.access.state);assertTrue(walk.recognisedSacScale)
        assertTrue(walk.unknown.containsAll(listOf("activity_suitability","exposure","current_conditions")))
        assertEquals(OsmAccessState.RESTRICTED_BY_TAG,n.assess(listOf(OsmWayRef(1)),TravelMode.BIKE).ways.single().access.state)
        val conditional=network(way(1,listOf(10,11),listOf(6.77,6.78),tags+mapOf("access:conditional" to "no @ (winter)")))
        assertEquals(OsmAccessState.CONDITIONAL_UNRESOLVED,conditional.assess(listOf(OsmWayRef(1)),TravelMode.WALK).ways.single().access.state)
    }
    @Test fun publicWitnessUsesExactArchivedWaysAndKeepsSafetyUnknown() {
        val raw=ZipFile(File("../docs/evidence/galaxy-recipe-lot2/public-terrain/public-responses.zip")).use {z->z.getInputStream(z.getEntry("osm-network.json")).bufferedReader().use {it.readText()}}
        val report=Json.parseToJsonElement(File("../docs/evidence/galaxy-recipe-lot3/terrain-evidence.json").readText()).jsonObject
        val network=OsmTopologyEvidence.parse(raw)
        assertEquals(report["input_osm_sha256"]!!.jsonPrimitive.content,network.sourceSha256)
        val refs=report["connected_public_witness"]!!.jsonObject["refs"]!!.jsonArray.map {row ->
            val a=row.jsonArray;OsmWayRef(a[0].jsonPrimitive.long,a[1].jsonPrimitive.boolean)
        }
        val result=network.assess(refs,TravelMode.WALK)
        assertTrue(result.topologyProven);assertEquals(2,result.ways.size)
        assertTrue(result.ways.all {"activity_suitability" in it.unknown})
        assertTrue(result.ways.sumOf {it.lengthM!!} > 0)
        assertFalse(result.toString().contains("44.66"))
    }
}

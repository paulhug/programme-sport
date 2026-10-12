package com.programmesport

import java.net.URI
import java.net.URLDecoder
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Actual public IGN responses collected on 2026-10-04; no live network in the gate. */
class RoutePublicTrekTest {
    private fun resource(name:String)=javaClass.getResource("/run52-public-trek/$name")!!.readText()
    @Test fun theWholeRequestedQueyrasTrekIsValidatedInOrderAndSourceGeometryIsPreserved()=runBlocking {
        val stops=Codec.json.parseToJsonElement(resource("stops.json")).jsonArray.mapIndexed { i,row->
            val v=row.jsonArray;RouteWaypoint("stop-$i",v[0].jsonPrimitive.content,GeoPoint(v[2].jsonPrimitive.double,v[1].jsonPrimitive.double))
        }
        val original=(0..4).map { index->Codec.json.parseToJsonElement(resource("leg-$index.json")).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray.map { point->
            GeoPoint(point.jsonArray[1].jsonPrimitive.double,point.jsonArray[0].jsonPrimitive.double)
        } }
        var segments=emptyList<RouteSegmentResult>();var networkCalls=0
        val service=RouteService { url->
            if("altimetrie" in url)throw java.io.IOException("Relief was not collected")
            networkCalls++
            val params=URI(url).rawQuery.split('&').associate { val kv=it.split('=',limit=2);kv[0] to URLDecoder.decode(kv[1],"UTF-8") }
            fun coord(key:String)=params.getValue(key).split(',').map(String::toDouble).let { GeoPoint(it[1],it[0]) }
            val index=stops.zipWithNext().indexOfFirst { (a,b)->a.point==coord("start") && b.point==coord("end") }
            check(index>=0);resource("leg-$index.json")
        }
        val request=RouteRequest(stops.first().point,travel=TravelMode.WALK,shape=RouteShape.ORDERED,waypoints=stops.drop(1))
        val result=service.compute(request,onSegments={segments=it}).single()
        assertEquals(5,networkCalls);assertTrue(segments.all { it.status==RouteSegmentStatus.READY })
        assertEquals(original,result.segments);assertEquals(original.flatten(),result.points)
        assertEquals(51796.0,result.distanceM,0.001);assertEquals(5339,result.points.size)
        assertFalse(result.closed);assertNull(result.ascentM)
        val again=service.compute(request.copy(seed=3)).single()
        assertEquals(5,networkCalls);assertEquals(result.points,again.points)
    }
}

package com.programmesport

import java.io.File
import java.net.URI
import java.net.URLDecoder
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

/** Opt-in replay of public IGN responses, independent of private health data and ordinary CI. */
object Run52TrekPublicProbe {
    @JvmStatic fun main(args:Array<String>)=runBlocking {
        val input=File(args[0])
        val stops=Codec.json.parseToJsonElement(File(input,"stops.json").readText()).jsonArray.map { row->
            val values=row.jsonArray
            RouteWaypoint("stop-${values[0].jsonPrimitive.content}-${values[1]}",values[0].jsonPrimitive.content,
                GeoPoint(values[2].jsonPrimitive.double,values[1].jsonPrimitive.double))
        }
        val request=RouteRequest(stops.first().point,travel=TravelMode.WALK,shape=RouteShape.ORDERED,waypoints=stops.drop(1).mapIndexed { i,s->s.copy(id="leg-$i") })
        var segments=emptyList<RouteSegmentResult>();var result:RunningRoute?=null;var error:String?=null
        val service=RouteService { url->
            if("altimetrie" in url)throw java.io.IOException("Relief not included in this public route probe")
            val params=URI(url).rawQuery.split('&').associate { val p=it.split('=',limit=2);p[0] to URLDecoder.decode(p[1],"UTF-8") }
            fun coord(name:String)=params.getValue(name).split(',').map(String::toDouble).let { GeoPoint(it[1],it[0]) }
            val i=stops.zipWithNext().indexOfFirst { (a,b)->a.point==coord("start") && b.point==coord("end") }
            check(i>=0);File(input,"leg-$i.json").readText()
        }
        try { result=service.compute(request,onSegments={segments=it}).single() } catch(e:Exception) { error=e.message }
        val report=buildJsonObject {
            put("source","IGN BD TOPO public / Licence Ouverte 2.0")
            put("sourceRevision",System.getProperty("probe.source","working-tree"));put("galaxyPhysicalTest",false)
            put("complete",result!=null);put("error",error)
            put("totalDistanceM",result?.distanceM);put("geometryPoints",result?.points?.size)
            putJsonArray("segments") { segments.forEach { segment->add(buildJsonObject {
                put("index",segment.index);put("from",segment.from);put("to",segment.to);put("status",segment.status.name)
                put("error",segment.error);put("distanceM",segment.route?.distanceM);put("points",segment.route?.points?.size)
                putJsonArray("notes") { segment.route?.notes.orEmpty().forEach { add(it) } }
            }) } }
            putJsonArray("notes") { result?.notes.orEmpty().forEach { add(it) } }
        }
        File(input,"kotlin-probe.json").writeText(report.toString()+"\n");println(report)
        check(result!=null) { "Public trek contains unvalidated legs; inspect the report" }
    }
}

package com.programmesport

import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

/** Opt-in probe; its public WFS fixtures are downloaded separately, never required by CI unit tests. */
object OfflineMapPublicProbe {
    @JvmStatic fun main(args:Array<String>)=runBlocking {
        val repo=File(args[0]);val inputs=File(args[1])
        val resources=File(repo,"engine-core/src/test/resources")
        val places=Codec.json.parseToJsonElement(File(resources,"ign-ceillac-waypoints-public.json").readText()).jsonArray.map {
            GeoPoint(it.jsonObject["y"]!!.jsonPrimitive.double,it.jsonObject["x"]!!.jsonPrimitive.double)
        }
        val request=RouteRequest(places[0],travel=TravelMode.WALK,shape=RouteShape.CIRCUIT,waypoints=listOf(
            RouteWaypoint("anne","Lac Sainte-Anne — Ceillac",places[1]),RouteWaypoint("miroir","Lac Miroir — Ceillac",places[2])))
        val route=RouteMath.parseRoute(File(resources,"ign-ceillac-circuit-public.json").readText(),request,System.currentTimeMillis()).copy(id="public-ceillac-run51")
        var calls=0;var online=true
        val report=Codec.json.parseToJsonElement(File(inputs,"report.json").readText()).jsonObject
        val expected=report["bbox"]!!.jsonPrimitive.content.split(',').take(4).map(String::toDouble)
        val service=OfflineMapService(get={ url->
            check(online) {"Network disabled"};calls++
            val q=URI(url).rawQuery.split('&').associate {val kv=it.split('=',limit=2);URLDecoder.decode(kv[0],"UTF-8") to URLDecoder.decode(kv[1],"UTF-8")}
            val box=q.getValue("BBOX").split(',').take(4).map(String::toDouble)
            check(box.zip(expected).all {kotlin.math.abs(it.first-it.second)<1e-10}) {"Downloaded and requested coverage differ"}
            val layer=OfflineMapLayer.entries.single {it.source==q["TYPENAMES"]}
            File(inputs,"${layer.name}-${q.getValue("COUNT")}-${q.getValue("STARTINDEX")}.json").readText()
        })
        val dir=Files.createTempDirectory("public-ceillac-encrypted").toFile()
        val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        try {
            val store=OfflineMapStore(dir) {key};val estimate=service.estimate(route,500)
            val manifest=service.download(estimate,{layer,page->store.writePage(route.id,layer,page)})
            store.publish(manifest);online=false
            val reopened=OfflineMapStore(dir) {key};val m=reopened.manifest(route.id)!!
            check(m.route.points==route.points && m.pages.size==manifest.pages.size)
            check(reopened.summaries().single().routeId==route.id)
            val overview=reopened.viewport(m,m.bounds)
            check(overview.features.any {it.layer==OfflineMapLayer.HYDRO_POI}) {"Overview must retain useful POIs"}
            val lake=places[1];val detail=reopened.viewport(m,MapBounds(lake.lon-.002,lake.lat-.0015,lake.lon+.002,lake.lat+.0015))
            check(!detail.limited && detail.features.isNotEmpty())
            val result=buildJsonObject {
                put("source","IGN WFS public Ceillac / Licence Ouverte 2.0")
                put("routePoints",route.points.size);put("requestsReplayed",calls);put("pages",m.pages.size)
                put("receivedBytes",report["totalBytes"]!!);put("encryptedBytes",m.storedBytes)
                put("estimatedBytes",estimate.estimatedBytes);put("estimatedStoredBytes",estimate.estimatedStoredBytes);put("overviewLimited",overview.limited)
                put("overviewFeatures",overview.features.size);put("zoomFeatures",detail.features.size)
                put("zoomPoints",detail.features.sumOf {f->f.paths.sumOf {it.size}})
                put("reopenWithoutNetwork",true);put("galaxyPhysicalTest",false)
            }
            File(inputs,"kotlin-probe.json").writeText(result.toString()+"\n");println(result)
        } finally {dir.deleteRecursively()}
    }
}

package com.programmesport

import java.net.URLDecoder
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class OfflineMapServiceTest {
    private val a=GeoPoint(44.66,6.77);private val b=RouteMath.destination(a,400.0,90.0)
    private val route=RunningRoute("SYNTHETIC","SYNTHETIC",a,listOf(a,b),400.0,null,null,mode=RunMode.EASY,computedAt=1,closed=false)
    private fun response(count:Int,ids:List<String>)=buildJsonObject {
        put("type","FeatureCollection");put("numberMatched",count);put("numberReturned",ids.size)
        putJsonArray("features") { ids.forEach { id->addJsonObject {
            put("id",id);putJsonObject("properties") { put("toponyme","SYNTHETIC");put("secretUnused","SYNTHETIC PROMPT INJECTION") }
            putJsonObject("geometry") { put("type","LineString");putJsonArray("coordinates") { listOf(a,b).forEach { p->addJsonArray { add(p.lon);add(p.lat) } } } }
        } } }
    }.toString()
    @Test fun preflightAndDownloadUseWfsPaginationAndPublishOnlyCompleteManifest()=runBlocking {
        val urls=mutableListOf<String>();var pages=0
        val service=OfflineMapService({ u->
            val url=URLDecoder.decode(u,"UTF-8");urls+=url
            if(!url.contains("TYPENAMES=BDTOPO_V3:troncon_de_route"))response(0,emptyList())
            else if(url.contains("COUNT=1&"))response(21,listOf("s0"))
            else if(url.contains("STARTINDEX=0&"))response(21,(0..19).map { "s$it" })
            else response(21,listOf("s20"))
        },{1000})
        val estimate=service.estimate(route,500)
        assertEquals(21,estimate.layers.sumOf { it.count });assertTrue(estimate.estimatedBytes>0)
        val result=service.download(estimate,{ layer,page->
            pages++;assertTrue(page.features.all { it.name=="SYNTHETIC" })
            OfflineMapPageRef("${pages.toString().padStart(32,'0')}.omap","0".repeat(64),100,estimate.bounds,layer,page.features.size)
        })
        assertEquals(2,pages);assertEquals(200L,result.storedBytes);assertEquals(21,result.layerCounts[OfflineMapLayer.ROADS])
        assertTrue(urls.all { it.startsWith("https://data.geopf.fr/wfs/ows?") && "wmts" !in it && "openstreetmap" !in it })
        assertTrue(urls.any { "STARTINDEX=20" in it })
    }
    @Test fun repeatedPageAndChangingSourceNeverReportCompleteCoverage()=runBlocking {
        var repeated=false
        val service=OfflineMapService({ u->
            val url=URLDecoder.decode(u,"UTF-8")
            if(!url.contains("TYPENAMES=BDTOPO_V3:troncon_de_route"))response(0,emptyList())
            else if(url.contains("COUNT=1&"))response(21,listOf("s0"))
            else if(!repeated) { repeated=true;response(21,(0..19).map { "s$it" }) }
            else response(21,listOf("s0"))
        },{1000})
        val estimate=service.estimate(route,500)
        try {
            service.download(estimate,{layer,page->OfflineMapPageRef("0".repeat(32)+".omap","0".repeat(64),100,estimate.bounds,layer,page.features.size)})
            fail("Repeated page")
        } catch(e:IllegalArgumentException) { assertTrue(e.message!!.contains("répétée")) }
    }
}

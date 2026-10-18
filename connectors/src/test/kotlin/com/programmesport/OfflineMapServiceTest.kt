package com.programmesport

import java.net.URLDecoder
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.*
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
    @Test fun sectionDownloadRetainsClippedFragmentsAcrossSectionsAndRefusesChangedLastSection()=runBlocking {
        val r=route.copy(points=listOf(a,GeoPoint(a.lat,a.lon+.2)),distanceM=16000.0)
        val boxes=OfflineMapGeometry.corridor(r,500);var changed=false
        val service=OfflineMapService({u->
            val url=URLDecoder.decode(u,"UTF-8")
            if(!url.contains("TYPENAMES=BDTOPO_V3:troncon_de_route"))response(0,emptyList())
            else {
                val box=url.substringAfter("BBOX=").substringBefore(",urn:").split(',').map(String::toDouble)
                val west=box[0];val east=box[2]
                val text=response(if(changed && west==boxes.last().west)2 else 1,listOf("same-source"))
                text.replace("${b.lon}","${r.points.last().lon}")
            }
        },{1000})
        val estimate=service.estimate(r,500);assertTrue(estimate.sections.size>1)
        val pages=mutableListOf<OfflineMapPage>()
        suspend fun write(layer:OfflineMapLayer,page:OfflineMapPage):OfflineMapPageRef {
            pages+=page
            return OfflineMapPageRef(pages.size.toString().padStart(32,'0')+".omap","0".repeat(64),100,OfflineMapGeometry.bounds(page.features.flatMap {it.paths.flatten()}),layer,page.features.size)
        }
        val m=service.download(estimate,::write)
        assertEquals(2,m.schema);assertEquals(boxes,m.coverageAreas);assertEquals(boxes.size,pages.size)
        assertTrue(pages.last().features.single().paths.flatten().any {it.lon>b.lon})
        changed=true
        try {service.download(estimate,::write);fail("Changed section must not publish")}catch(_:IllegalArgumentException){}
    }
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
        val service=OfflineMapService({ u->
            val url=URLDecoder.decode(u,"UTF-8")
            if(!url.contains("TYPENAMES=BDTOPO_V3:troncon_de_route"))response(0,emptyList())
            else if(url.contains("COUNT=1&"))response(21,listOf("s0"))
            else if(url.contains("STARTINDEX=0&"))response(21,(0..19).map { "s$it" })
            else response(21,listOf("s0"))
        },{1000})
        val estimate=service.estimate(route,500)
        try {
            service.download(estimate,{layer,page->OfflineMapPageRef("0".repeat(32)+".omap","0".repeat(64),100,estimate.bounds,layer,page.features.size)})
            fail("Repeated page")
        } catch(e:IllegalArgumentException) { assertTrue(e.message!!.contains("répétée")) }
    }
    @Test fun cancellationAfterOnePageAndRetryRestartPaginationWithoutACompletePartialManifest()=runBlocking {
        val downloads=mutableListOf<Int>();var reads=0;var block=true
        val secondPage=CompletableDeferred<Unit>()
        val service=OfflineMapService({ u->
            val url=URLDecoder.decode(u,"UTF-8")
            if(!url.contains("TYPENAMES=BDTOPO_V3:troncon_de_route"))response(0,emptyList())
            else if(url.contains("STARTINDEX=0&")) { reads++;response(21,(0..19).map { "s$it" }) }
            else { if(block) { secondPage.complete(Unit);awaitCancellation() };response(21,listOf("s20")) }
        },{1000})
        val estimate=service.estimate(route,500);var complete:OfflineMapManifest?=null
        suspend fun write(layer:OfflineMapLayer,page:OfflineMapPage):OfflineMapPageRef {
            downloads+=page.features.size
            return OfflineMapPageRef("0".repeat(32)+".omap","0".repeat(64),100,estimate.bounds,layer,page.features.size)
        }
        val first=launch { complete=service.download(estimate,::write) }
        secondPage.await();first.cancelAndJoin();assertNull(complete);assertEquals(listOf(20),downloads)
        block=false;complete=service.download(estimate,::write)
        assertEquals(listOf(20,20,1),downloads);assertEquals(3,reads) // estimation, cancelled attempt, retry
        assertEquals(21,complete!!.layerCounts[OfflineMapLayer.ROADS])
    }
    @Test fun expiredEstimateAndMissingFinalPageCannotPublishCoverage()=runBlocking {
        var now=1000L;var calls=0;var partial=false
        val service=OfflineMapService({ u->
            calls++;val url=URLDecoder.decode(u,"UTF-8")
            if(!url.contains("TYPENAMES=BDTOPO_V3:troncon_de_route"))response(0,emptyList())
            else if(url.contains("STARTINDEX=0&"))response(21,(0..19).map { "s$it" })
            else response(21,emptyList())
        },{now})
        val estimate=service.estimate(route,500);val before=calls;now+=3_600_001
        suspend fun write(layer:OfflineMapLayer,page:OfflineMapPage)=OfflineMapPageRef("0".repeat(32)+".omap","0".repeat(64),100,estimate.bounds,layer,page.features.size)
        try { service.download(estimate,::write);fail("Expired estimate") } catch(_:IllegalArgumentException) {}
        assertEquals(before,calls);now=1000
        try { service.download(estimate,::write);partial=true } catch(_:IllegalArgumentException) {}
        assertFalse(partial)
    }
}

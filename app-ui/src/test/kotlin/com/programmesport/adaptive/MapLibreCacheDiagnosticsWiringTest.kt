package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.maplibre.android.http.HttpResponder

class MapLibreCacheDiagnosticsWiringTest {
    private val url="https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"
    private val body=byteArrayOf(0x1a,2,8,1)
    @Before @After fun clean() {GuardedMapResources.revokeAll();SeenTiles.clear()}
    private fun request(request:GuardedTileRequest,url:String):Int {
        val done=CountDownLatch(1);val code=AtomicInteger()
        try {
            request.executeRequest(object:HttpResponder {
                override fun onResponse(c:Int,e:String,m:String,p:String,x:String,r:String,l:String,b:ByteArray) {code.set(c);done.countDown()}
                override fun handleFailure(t:Int,m:String) {done.countDown()}
            },0,url,"","","",false)
            assertTrue(done.await(5,TimeUnit.SECONDS));return code.get()
        } finally {request.cancelRequest()}
    }
    @Test fun writeMemoryAndDiskCountersDescribeThreeDifferentRealRequests() {
        val root=Files.createTempDirectory("SYNTHETIC-cache-events-").toFile();val calls=AtomicInteger()
        val before=MapCacheDiagnostics.snapshot()
        fun configured()=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();MapTileResponse(200,body,cacheControl="max-age=60")})
            .usingContentCache(MapLibreRasterContentCache(root,nowMillis={1000L}))
        try {
            GuardedMapResources.openView().use {view->view.setOnline(true);assertEquals(200,request(configured(),view.tileUrl(url)))}
            GuardedMapResources.openView().use {view->assertEquals(200,request(configured(),view.tileUrl(url)))}
            SeenTiles.clear()
            GuardedMapResources.openView().use {view->assertEquals(200,request(configured(),view.tileUrl(url)))}
            val delta=MapCacheDiagnostics.delta(before,MapCacheDiagnostics.snapshot())
            assertEquals(1,calls.get());assertEquals(3L,delta.getValue("SDK_BRIDGE_EXECUTE"))
            for(key in listOf("MEMORY_HIT","DISK_HIT","CACHE_MISS","DISK_KEEP_REQUESTED","DISK_KEEP_ACCEPTED"))assertEquals(key,1L,delta.getValue(key))
            for(key in listOf("BUNDLED_HIT","DISK_KEEP_REFUSED","DISK_KEEP_EXCEPTION","DISK_CACHE_UNAVAILABLE"))assertEquals(key,0L,delta.getValue(key))
        } finally {root.deleteRecursively()}
    }
    @Test fun aProviderNoStoreResponseIsARealRefusedWriteRatherThanADiskHit() {
        val root=Files.createTempDirectory("SYNTHETIC-cache-refusal-").toFile();val before=MapCacheDiagnostics.snapshot()
        try {GuardedMapResources.openView().use {view->view.setOnline(true)
            val guarded=GuardedTileRequest(fetch={_,_,_->MapTileResponse(200,body,cacheControl="no-store")})
                .usingContentCache(MapLibreRasterContentCache(root,nowMillis={1000L}))
            assertEquals(200,request(guarded,view.tileUrl(url)))
        }
        val delta=MapCacheDiagnostics.delta(before,MapCacheDiagnostics.snapshot())
        assertEquals(1L,delta.getValue("DISK_KEEP_REQUESTED"));assertEquals(1L,delta.getValue("DISK_KEEP_REFUSED"))
        assertEquals(0L,delta.getValue("DISK_KEEP_ACCEPTED"));assertEquals(0L,delta.getValue("DISK_HIT"))
        assertEquals(0,root.listFiles()!!.size)
        } finally {root.deleteRecursively()}
    }
    @Test fun aRealBundledGlyphIsNotReportedAsSessionMemoryOrDiskContent() {
        val assets=File("src/main/assets").takeIf {it.isDirectory} ?: File("app-ui/src/main/assets")
        val glyph="https://tiles.openfreemap.org/fonts/Noto%20Sans%20Regular/0-255.pbf"
        val before=MapCacheDiagnostics.snapshot();val memoryBefore=MapLibreRasterCaching.snapshot().sessionMemoryHits
        GuardedMapResources.openView().use {view->
            val guarded=GuardedTileRequest(fetch={_,_,_->error("No glyph transport")})
                .usingBundledGlyphs(BundledMapGlyphs {File(assets,it).inputStream()})
            assertEquals(200,request(guarded,view.tileUrl(glyph)))
        }
        val delta=MapCacheDiagnostics.delta(before,MapCacheDiagnostics.snapshot())
        assertEquals(1L,delta.getValue("BUNDLED_HIT"))
        for(key in listOf("MEMORY_HIT","DISK_HIT","CACHE_MISS","DISK_KEEP_REQUESTED"))assertEquals(key,0L,delta.getValue(key))
        assertEquals(memoryBefore,MapLibreRasterCaching.snapshot().sessionMemoryHits)
    }
}

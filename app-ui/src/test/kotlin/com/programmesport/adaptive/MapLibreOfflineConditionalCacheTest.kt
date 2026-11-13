package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpResponder

class MapLibreOfflineConditionalCacheTest {
    private val url="https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"
    private val body=byteArrayOf(0x1a,2,8,1)

    private fun request(resource:String,cache:MapLibreRasterContentCache,etag:String,modified:String,
        fetch:suspend(String,String,String)->MapTileResponse):Pair<Int?,ByteArray?> {
        val done=CountDownLatch(1);val code=AtomicReference<Int?>();val bytes=AtomicReference<ByteArray?>()
        val request=GuardedTileRequest(fetch=fetch).usingContentCache(cache)
        try {
            request.executeRequest(object:HttpResponder {
                override fun onResponse(c:Int,e:String,m:String,p:String,x:String,r:String,l:String,b:ByteArray) {code.set(c);bytes.set(b);done.countDown()}
                override fun handleFailure(type:Int,message:String) {done.countDown()}
            },0,resource,"",etag,modified,false)
            assertTrue("Synthetic request completed",done.await(5,TimeUnit.SECONDS))
            return code.get() to bytes.get()
        } finally {request.cancelRequest()}
    }

    @Test fun freshDiskContentSurvivesNewOwnersOnlineAndOfflineWithEitherOrBothValidators() {
        for(online in listOf(false,true)) for((etag,modified) in listOf("SYNTHETIC-etag" to "","" to "SYNTHETIC-modified","SYNTHETIC-etag" to "SYNTHETIC-modified")) {
            val root=Files.createTempDirectory("SYNTHETIC-conditional-").toFile();val calls=AtomicInteger();var previous=""
            GuardedMapResources.revokeAll();SeenTiles.clear()
            try {
                GuardedMapResources.openView().use {first->first.setOnline(true);previous=first.tileUrl(url)
                    assertEquals(200,request(previous,MapLibreRasterContentCache(root,nowMillis={1000L}),"","") {_,_,_->calls.incrementAndGet();MapTileResponse(200,body,cacheControl="max-age=60, must-revalidate")}.first)
                }
                assertEquals("A genuine downloaded body survives owner disposal",1,root.listFiles()!!.size)
                SeenTiles.clear()
                val diskBefore=MapLibreRasterCaching.snapshot().contentDiskHits
                GuardedMapResources.openView().use {second->second.setOnline(online)
                    assertNotEquals(previous,second.tileUrl(url))
                    val result=request(second.tileUrl(url),MapLibreRasterContentCache(root,nowMillis={1000L}),etag,modified) {_,_,_->calls.incrementAndGet();error("No HTTP for fresh private content")}
                    assertEquals(200,result.first);assertArrayEquals(body,result.second)
                }
                assertEquals(1,calls.get())
                assertEquals(diskBefore+1,MapLibreRasterCaching.snapshot().contentDiskHits)
            } finally {GuardedMapResources.revokeAll();SeenTiles.clear();root.deleteRecursively()}
        }
    }

    @Test fun expiredOnlineValidatorsStillReachTheTransportAndPreserveNotModified() {
        val root=Files.createTempDirectory("SYNTHETIC-revalidate-").toFile();val calls=AtomicInteger()
        GuardedMapResources.revokeAll();SeenTiles.clear()
        try {
            val cache=MapLibreRasterContentCache(root,nowMillis={1000L});assertTrue(cache.keep(url,MapTileResponse(200,body,cacheControl="max-age=60")))
            GuardedMapResources.openView().use {view->view.setOnline(true)
                val result=request(view.tileUrl(url),MapLibreRasterContentCache(root,nowMillis={61_001L}),"SYNTHETIC-etag","SYNTHETIC-modified") {u,e,m->
                    calls.incrementAndGet();assertEquals(url,u);assertEquals("SYNTHETIC-etag",e);assertEquals("SYNTHETIC-modified",m);MapTileResponse(304,ByteArray(0))
                }
                assertEquals(304,result.first);assertEquals(1,calls.get())
            }
        } finally {GuardedMapResources.revokeAll();SeenTiles.clear();root.deleteRecursively()}
    }

    @Test fun expiredMustRevalidateAndNoStoreContentNeverBecomeOfflineFallbacks() {
        for(policy in listOf("max-age=1, must-revalidate","max-age=60, no-store")) {
            val root=Files.createTempDirectory("SYNTHETIC-expired-").toFile();val calls=AtomicInteger()
            GuardedMapResources.revokeAll();SeenTiles.clear()
            try {
                MapLibreRasterContentCache(root,nowMillis={1000L}).keep(url,MapTileResponse(200,body,cacheControl=policy))
                GuardedMapResources.openView().use {view->view.setOnline(false)
                    val result=request(view.tileUrl(url),MapLibreRasterContentCache(root,nowMillis={3000L}),"SYNTHETIC-etag","") {_,_,_->calls.incrementAndGet();error("No offline HTTP")}
                    assertNull(result.first);assertNull(result.second);assertEquals(0,calls.get())
                }
            } finally {GuardedMapResources.revokeAll();SeenTiles.clear();root.deleteRecursively()}
        }
    }
}

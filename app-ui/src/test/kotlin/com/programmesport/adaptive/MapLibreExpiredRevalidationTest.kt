package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.maplibre.android.http.HttpResponder

class MapLibreExpiredRevalidationTest {
    private val url="https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"
    private val body=byteArrayOf(0x1a,2,8,1)
    private val newer=byteArrayOf(0x1a,2,8,2)
    @Before @After fun clean() {GuardedMapResources.revokeAll();SeenTiles.clear()}
    private class Reply:HttpResponder {
        val done=CountDownLatch(1);val code=AtomicInteger();val failures=AtomicInteger();val body=AtomicReference<ByteArray?>()
        var etag="";var policy=""
        override fun onResponse(c:Int,e:String,m:String,p:String,x:String,r:String,l:String,b:ByteArray) {etag=e;policy=p;body.set(b);code.set(c);done.countDown()}
        override fun handleFailure(t:Int,m:String) {failures.incrementAndGet();done.countDown()}
        fun await() {assertTrue(done.await(5,TimeUnit.SECONDS))}
    }
    private fun fixture(block:(File,MapLibreRasterContentCache)->Unit) {
        val root=Files.createTempDirectory("SYNTHETIC-expired-revalidation-").toFile()
        try {
            assertTrue(MapLibreRasterContentCache(root,nowMillis={1000L}).keep(url,
                MapTileResponse(200,body,etag="SYNTHETIC-old",lastModified="SYNTHETIC-modified",cacheControl="max-age=1, must-revalidate")))
            block(root,MapLibreRasterContentCache(root,nowMillis={3000L}))
        } finally {root.deleteRecursively()}
    }
    private fun request(cache:MapLibreRasterContentCache,online:Boolean=true,
        fetch:suspend(String,String,String)->MapTileResponse):Reply {
        GuardedMapResources.openView().use {view->view.setOnline(online)
            val request=GuardedTileRequest(fetch=fetch).usingContentCache(cache)
            try {return Reply().also {request.executeRequest(it,0,view.tileUrl(url),"","","",false);it.await()}}
            finally {request.cancelRequest()}
        }
    }
    @Test fun aNewOnlineOwnerRevalidatesWithPersistedValidatorsAndAnOfflineOwnerReusesTheConfirmedBody()=fixture {root,cache->
        val calls=AtomicInteger();val sentEtag=AtomicReference<String>();val sentModified=AtomicReference<String>()
        assertNull(cache.read(url))
        val reply=request(cache) {u,e,m->
            calls.incrementAndGet();sentEtag.set(e);sentModified.set(m)
            if(e=="SYNTHETIC-old")MapTileResponse(304,ByteArray(0),etag="SYNTHETIC-confirmed",cacheControl="max-age=60, must-revalidate")
            else MapTileResponse(200,body,etag="SYNTHETIC-confirmed",cacheControl="max-age=60, must-revalidate")
        }
        assertEquals("Persisted validator must prevent an unconditional redownload","SYNTHETIC-old",sentEtag.get());assertEquals("SYNTHETIC-modified",sentModified.get());assertEquals(200,reply.code.get());assertArrayEquals(body,reply.body.get());assertEquals("SYNTHETIC-confirmed",reply.etag)
        assertArrayEquals(body,cache.read(url)!!.body)
        SeenTiles.clear();val hits=MapLibreRasterCaching.snapshot().contentDiskHits
        val offline=request(MapLibreRasterContentCache(root,nowMillis={3000L}),false) {_,_,_->calls.incrementAndGet();error("No offline transport")}
        assertEquals(200,offline.code.get());assertArrayEquals(body,offline.body.get());assertEquals(1,calls.get())
        assertEquals(hits+1,MapLibreRasterCaching.snapshot().contentDiskHits)
    }
    @Test fun aBare304UpdatesValidatorsButNeverRestartsTheExpiredDeadline()=fixture {_,cache->
        val sent=AtomicReference<String>()
        val first=request(cache) {_,e,_->sent.set(e);MapTileResponse(304,ByteArray(0),etag="SYNTHETIC-confirmed")}
        assertEquals(200,first.code.get());assertEquals("SYNTHETIC-old",sent.get());assertArrayEquals(body,first.body.get());assertTrue(first.policy.contains("max-age=0"))
        assertNull(cache.read(url));val retained=requireNotNull(cache.lookup(url,true));assertFalse(retained.fresh)
        assertEquals("SYNTHETIC-confirmed",retained.response.etag)
        val second=request(cache) {_,e,_->sent.set(e);MapTileResponse(304,ByteArray(0))}
        assertEquals(200,second.code.get());assertEquals("SYNTHETIC-confirmed",sent.get());assertNull(cache.read(url))
        val offline=request(cache,false) {_,_,_->error("No expired offline transport")}
        assertEquals(0,offline.code.get());assertEquals(1,offline.failures.get())
    }
    @Test fun aNoStore304ServesTheValidatedBodyOnceAndRetiresItsPrivateCopy()=fixture {root,cache->
        val reply=request(cache) {_,_,_->MapTileResponse(304,ByteArray(0),cacheControl="no-store")}
        assertEquals(200,reply.code.get());assertArrayEquals(body,reply.body.get());assertEquals("no-store",reply.policy)
        assertNull(cache.read(url));assertEquals(0,root.listFiles()!!.size)
        val offline=request(cache,false) {_,_,_->error("No offline transport")};assertEquals(0,offline.code.get())
    }
    @Test fun aLate304CannotOverwriteANewerResponseFromAnotherCacheInstance()=fixture {root,cache->
        val reply=request(cache) {_,_,_->
            assertTrue(MapLibreRasterContentCache(root,nowMillis={3000L}).keep(url,
                MapTileResponse(200,newer,etag="SYNTHETIC-newer",cacheControl="max-age=120")))
            MapTileResponse(304,ByteArray(0),cacheControl="max-age=60")
        }
        assertEquals(200,reply.code.get());assertArrayEquals(body,reply.body.get())
        assertArrayEquals(newer,cache.read(url)!!.body);assertEquals("SYNTHETIC-newer",cache.read(url)!!.etag)
    }
    @Test fun aLateNoStore304CannotDeleteANewerResponseFromAnotherCacheInstance()=fixture {root,cache->
        val reply=request(cache) {_,_,_->
            assertTrue(MapLibreRasterContentCache(root,nowMillis={3000L}).keep(url,
                MapTileResponse(200,newer,etag="SYNTHETIC-newer",cacheControl="max-age=120")))
            MapTileResponse(304,ByteArray(0),cacheControl="no-store")
        }
        assertEquals(200,reply.code.get());assertArrayEquals(newer,cache.read(url)!!.body)
    }
    @Test fun aLate304DoesNotReplaceTheNewerOwnersSessionMemory() {
        for(policy in listOf("max-age=60","no-store"))fixture {root,cache->
            val reply=request(cache) {_,_,_->
                val latest=request(MapLibreRasterContentCache(root,nowMillis={3000L})) {_,_,_->
                    MapTileResponse(200,newer,etag="SYNTHETIC-newer",cacheControl="max-age=120")
                }
                assertEquals(200,latest.code.get())
                MapTileResponse(304,ByteArray(0),cacheControl=policy)
            }
            assertEquals(200,reply.code.get())
            val hits=MapLibreRasterCaching.snapshot().sessionMemoryHits
            val offline=request(cache,false) {_,_,_->error("No offline transport")}
            assertEquals(200,offline.code.get());assertArrayEquals(newer,offline.body.get())
            assertEquals(hits+1,MapLibreRasterCaching.snapshot().sessionMemoryHits)
        }
    }
    @Test fun aPurgedGenerationCannotBeRestoredByAValidatedResponse()=fixture {root,cache->runBlocking {
        val ticket=cache.ticket();val record=requireNotNull(cache.lookup(url,true))
        assertTrue(cache.purge())
        assertFalse(cache.keepRevalidatedFrom(ticket,url,record,
            MapTileResponse(200,body,cacheControl="max-age=60",httpStatus=304,downloadedBytes=0),true) {true})
        assertEquals(0,root.listFiles()!!.size)
    }}
    @Test fun closingTheOwnerDuringValidationCannotPublishOrRewriteItsStoredBody()=fixture {root,cache->
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val owner=GuardedMapResources.openView();owner.setOnline(true)
        val request=GuardedTileRequest(fetch={_,_,_->
            entered.countDown();withContext(NonCancellable) {check(release.await(5,TimeUnit.SECONDS))}
            MapTileResponse(304,ByteArray(0),etag="SYNTHETIC-late",cacheControl="max-age=60")
        }).usingContentCache(cache)
        val reply=Reply()
        try {
            request.executeRequest(reply,0,owner.tileUrl(url),"","","",false)
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            val running=request.javaClass.getDeclaredField("job").also {it.isAccessible=true}.get(request) as Job
            owner.close();reply.await();release.countDown();runBlocking {withTimeout(5000) {running.join()}}
            assertEquals(0,reply.code.get());assertEquals(1,reply.failures.get());assertNull(cache.read(url))
            assertEquals("SYNTHETIC-old",cache.lookup(url,true)!!.response.etag);assertEquals(1,root.listFiles()!!.size)
        } finally {release.countDown();request.cancelRequest();owner.close()}
    }
}

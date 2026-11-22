package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.http.HttpResponder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual GuardedTileRequest and existing file writer, no socket/JNI/physical-map claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapLibreDiskAdmissionTest {
    private val url=MapLayer.OSM.url(8505,5831,14)
    private val image=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aY1cAAAAASUVORK5CYII=")
    private fun fixture(block:(File)->Unit) {
        val root=Files.createTempDirectory("SYNTHETIC-raster-admission-").toFile()
        check(root.parentFile.canonicalFile==File(System.getProperty("java.io.tmpdir")).canonicalFile)
        GuardedMapResources.revokeAll();SeenTiles.clear();MapLoadCenter.resetForTest()
        try {block(root)} finally {GuardedMapResources.revokeAll();SeenTiles.clear();root.deleteRecursively()}
    }
    private class Reply:HttpResponder {
        val done=CountDownLatch(1);val status=AtomicInteger();val failures=AtomicInteger()
        val body=AtomicReference<ByteArray?>()
        override fun onResponse(code:Int,e:String,m:String,c:String,x:String,retry:String,rate:String,bytes:ByteArray) {
            status.set(code);body.set(bytes);done.countDown()
        }
        override fun handleFailure(type:Int,message:String) {failures.incrementAndGet();done.countDown()}
        fun await()=assertTrue(done.await(5,TimeUnit.SECONDS))
    }

    @Test fun aNewOfflineOwnerReadsDiskAfterSessionMemoryIsGoneWithoutOpeningHttp()=fixture {root->
        val dir=File(root,"cache")
        val oldOwner=GuardedMapResources.openView()
        val oldUrl=oldOwner.tileUrl(url)
        oldOwner.close()
        assertTrue(MapLibreRasterContentCache(dir,nowMillis={1000L}).keep(url,
            MapTileResponse(200,image,cacheControl="max-age=60")))
        SeenTiles.clear()
        val calls=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("NO_NETWORK_EXPECTED")})
            .usingContentCache(MapLibreRasterContentCache(dir,nowMillis={1000L}))
        GuardedMapResources.openView().use {current->
            assertNotEquals(oldUrl,current.tileUrl(url))
            val beforeHttp=NativeTileDiagnostics.snapshot()
            val beforeDisk=MapLibreRasterCaching.snapshot().contentDiskHits
            val reply=Reply()
            try {
                request.executeRequest(reply,0,current.tileUrl(url),"","","",false);reply.await()
                assertEquals(0,calls.get());assertEquals(200,reply.status.get());assertEquals(0,reply.failures.get())
                assertArrayEquals(image,reply.body.get())
                assertEquals(beforeHttp,NativeTileDiagnostics.snapshot())
                assertEquals(beforeDisk+1,MapLibreRasterCaching.snapshot().contentDiskHits)
            } finally {request.cancelRequest()}
        }
    }

    @Test fun aClosedDiskOwnerCannotBorrowANewViewsConsentAndAnExpiredMissCannotOpenHttp()=fixture {root->
        var now=1000L
        val cache=MapLibreRasterContentCache(File(root,"cache"),nowMillis={now})
        assertTrue(cache.keep(url,MapTileResponse(200,image,cacheControl="max-age=1")))
        val old=GuardedMapResources.openView();val retired=old.tileUrl(url);old.close()
        val calls=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("NO_NETWORK_EXPECTED")}).usingContentCache(cache)
        GuardedMapResources.openView().use {peer->
            peer.setOnline(true)
            val stale=Reply()
            request.executeRequest(stale,0,retired,"","","",false);stale.await()
            assertEquals(0,stale.status.get());assertEquals(1,stale.failures.get())
            now=2000L
            GuardedMapResources.openView().use {offline->
                val missing=Reply()
                request.executeRequest(missing,0,offline.tileUrl(url),"","","",false);missing.await()
                assertEquals(0,missing.status.get());assertEquals(1,missing.failures.get())
            }
            assertEquals(0,calls.get())
        }
        request.cancelRequest()
    }

    @Test fun aRevokedOldReplyCannotOverwriteTheNewOwnersCachedBody()=fixture {root->runBlocking {
        val cache=MapLibreRasterContentCache(File(root,"cache"),nowMillis={1000L})
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val oldJob=CompletableDeferred<Job>();val calls=AtomicInteger()
        val old=GuardedMapResources.openView().also {it.setOnline(true)}
        val oldReply=Reply()
        val request=GuardedTileRequest(fetch={_,_,_->
            if(calls.incrementAndGet()==1) {
                oldJob.complete(currentCoroutineContext()[Job]!!);entered.complete(Unit)
                withContext(NonCancellable) {release.await()}
                MapTileResponse(200,image,etag="retired",cacheControl="max-age=60")
            } else MapTileResponse(200,image,etag="current",cacheControl="max-age=60")
        }).usingContentCache(cache)
        try {
            request.executeRequest(oldReply,0,old.tileUrl(url),"","","",false)
            withTimeout(5000) {entered.await()}
            old.close();oldReply.await()
            assertEquals(1,oldReply.failures.get());assertEquals(0,oldReply.status.get())
            GuardedMapResources.openView().use {current->
                current.setOnline(true)
                val reply=Reply()
                request.executeRequest(reply,0,current.tileUrl(url),"","","",false);reply.await()
                assertEquals(200,reply.status.get())
                release.complete(Unit);withTimeout(5000) {oldJob.await().join()}
                assertEquals("current",cache.read(url)?.etag)
                assertEquals(2,calls.get())
            }
        } finally {release.complete(Unit);request.cancelRequest();old.close()}
    }}

    @Test fun closingAnOfflineReadRetiresItsResponderBeforeTheBlockedFileReadFinishes()=fixture {root->
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val block=java.util.concurrent.atomic.AtomicBoolean(false)
        val cache=MapLibreRasterContentCache(File(root,"cache"),nowMillis={
            if(block.get()) {entered.countDown();check(release.await(5,TimeUnit.SECONDS))}
            1000L
        })
        assertTrue(cache.keep(url,MapTileResponse(200,image,cacheControl="max-age=60")))
        block.set(true)
        val owner=GuardedMapResources.openView()
        val calls=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("NO_NETWORK_EXPECTED")}).usingContentCache(cache)
        val reply=Reply()
        try {
            request.executeRequest(reply,0,owner.tileUrl(url),"","","",false)
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            owner.close()
            reply.await()
            assertEquals(1,reply.failures.get());assertEquals(0,reply.status.get())
            assertEquals(0,calls.get())
        } finally {release.countDown();request.cancelRequest();owner.close()}
    }

}

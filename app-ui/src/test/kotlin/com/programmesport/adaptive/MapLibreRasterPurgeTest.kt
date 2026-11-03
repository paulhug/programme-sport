package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.MapTileResponse
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.http.HttpResponder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real private bridge purge. No native SDK clear is simulated as successful. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapLibreRasterPurgeTest {
    private val url=MapLayer.OSM.url(8505,5831,14)
    private val image=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aY1cAAAAASUVORK5CYII=")
    private fun fixture(block:(File)->Unit) {
        val root=Files.createTempDirectory("SYNTHETIC-raster-purge-").toFile()
        check(root.parentFile.canonicalFile==File(System.getProperty("java.io.tmpdir")).canonicalFile)
        check(!Files.isSymbolicLink(root.toPath()))
        GuardedMapResources.revokeAll();SeenTiles.clear()
        try {block(root)} finally {GuardedMapResources.revokeAll();SeenTiles.clear();root.deleteRecursively()}
    }
    private fun response()=MapTileResponse(200,image,cacheControl="max-age=60",ageSeconds=0)
    private class Reply:HttpResponder {
        val done=CountDownLatch(1);val successes=AtomicInteger();val failures=AtomicInteger()
        override fun onResponse(code:Int,e:String,m:String,c:String,x:String,r:String,rate:String,body:ByteArray) {
            successes.incrementAndGet();done.countDown()
        }
        override fun handleFailure(type:Int,message:String) {failures.incrementAndGet();done.countDown()}
        fun await()=assertTrue(done.await(5,TimeUnit.SECONDS))
    }

    @Test fun purgeRemovesTheFilesAndAPrePurgeTicketCannotRecreateThem()=fixture {root->runBlocking {
        val dir=File(root,"cache")
        val cache=MapLibreRasterContentCache(dir,nowMillis={1000L})
        val old=cache.ticket()
        assertTrue(cache.keepFrom(old,url,response()))
        assertNotNull(cache.read(url))
        assertTrue(cache.purge())
        assertNull(cache.read(url))
        assertFalse(cache.keepFrom(old,url,response()))
        assertNull(MapLibreRasterContentCache(dir,nowMillis={1000L}).read(url))
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }}

    @Test fun purgeWaitsForTheWriterLockThenDeletesItsCompletedWrite()=fixture {root->runBlocking {
        val dir=File(root,"cache")
        val cache=MapLibreRasterContentCache(dir,nowMillis={1000L})
        val old=cache.ticket()
        val writing=CountDownLatch(1);val release=CountDownLatch(1);val checks=AtomicInteger()
        val writer=async(Dispatchers.IO) {
            cache.keepFrom(old,url,response()) {
                if(checks.incrementAndGet()==2) {writing.countDown();check(release.await(5,TimeUnit.SECONDS))}
                true
            }
        }
        try {
            assertTrue(writing.await(5,TimeUnit.SECONDS))
            val purge=async(Dispatchers.IO) {cache.purge()}
            withTimeout(5000) {while(cache.ticket()===old)yield()}
            assertFalse(purge.isCompleted)
            release.countDown()
            withTimeout(5000) {writer.await();assertTrue(purge.await())}
            assertNull(cache.read(url))
            assertFalse(cache.keepFrom(old,url,response()))
            assertTrue(dir.listFiles().orEmpty().isEmpty())
        } finally {release.countDown();writer.cancelAndJoin()}
    }}

    @Test fun purgeAdmissionHoldCannotStartARequestForANewOnlineView()=fixture {
        assertFalse(GuardedMapResources.cachePurge.value)
        val hold=GuardedMapResources.beginCachePurge()
        assertTrue(GuardedMapResources.cachePurge.value)
        val calls=AtomicInteger();val reply=Reply()
        val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("NO_NETWORK_EXPECTED")})
        try {
            GuardedMapResources.openView().use {owner->
                owner.setOnline(true)
                request.executeRequest(reply,0,owner.tileUrl(url),"","","",false);reply.await()
                assertEquals(0,calls.get());assertEquals(0,reply.successes.get());assertEquals(1,reply.failures.get())
            }
        } finally {request.cancelRequest();hold.close()}
        assertFalse(GuardedMapResources.cachePurge.value)
    }

    @Test fun ownedPurgeRetiresTheResponseAndDoesNotClaimASimulatedSdkClear()=fixture {root->runBlocking {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val context=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getCacheDir()=File(root,"app-cache").apply {mkdirs()}
        }
        val cache=MapLibreRasterCaching.contentCache(context)
        assertTrue(cache.keep(url,response()))
        SeenTiles.keep(url,response())
        val other=MapLayer.OSM.url(8506,5831,14)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>();val job=CompletableDeferred<Job>()
        val calls=AtomicInteger();val reply=Reply()
        val owner=GuardedMapResources.openView().also {it.setOnline(true)}
        val request=GuardedTileRequest(fetch={_,_,_->
            calls.incrementAndGet();job.complete(currentCoroutineContext()[Job]!!);entered.complete(Unit)
            withContext(NonCancellable) {release.await()}
            response()
        }).usingContentCache(cache)
        try {
            request.executeRequest(reply,0,owner.tileUrl(other),"","","",false)
            withTimeout(5000) {entered.await()}
            val result=MapLibreRasterCaching.purge(context)
            assertTrue(result.contentCleared)
            assertEquals(MapLibreSdkPurge.UNAVAILABLE_RUNTIME,result.sdk)
            reply.await()
            assertEquals(1,reply.failures.get());assertEquals(0,reply.successes.get())
            release.complete(Unit);withTimeout(5000) {job.await().join()}
            assertEquals(1,calls.get())
            assertNull(SeenTiles.read(url))
            assertNull(cache.read(url));assertNull(cache.read(other))
            assertTrue(File(context.cacheDir,"maplibre-authorized-raster-v1").listFiles().orEmpty().isEmpty())
        } finally {release.complete(Unit);request.cancelRequest();owner.close()}
    }}
}

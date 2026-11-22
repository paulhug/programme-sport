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

class MapLibreStalePolicyIntegrationTest {
    private val url="https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"
    private val body=byteArrayOf(0x1a,2,8,1)
    @Before @After fun clean() {GuardedMapResources.revokeAll();SeenTiles.clear()}
    private class Reply:HttpResponder {
        val done=CountDownLatch(1);val responses=AtomicInteger();val failures=AtomicInteger()
        override fun onResponse(c:Int,e:String,m:String,p:String,x:String,r:String,l:String,b:ByteArray) {responses.incrementAndGet();done.countDown()}
        override fun handleFailure(t:Int,m:String) {failures.incrementAndGet();done.countDown()}
        fun await() {assertTrue(done.await(5,TimeUnit.SECONDS))}
    }
    private fun fixture(policy:String="max-age=1, stale-if-error=60",block:(File,MapLibreRasterContentCache)->Unit) {
        val root=Files.createTempDirectory("SYNTHETIC-stale-policy-").toFile()
        try {
            assertTrue(MapLibreRasterContentCache(root,nowMillis={1000L}).keep(url,MapTileResponse(200,body,cacheControl=policy)))
            block(root,MapLibreRasterContentCache(root,nowMillis={3000L}))
        } finally {root.deleteRecursively()}
    }
    @Test fun anUnknownOsStateCannotAuthorizeStaleEvenWhenNetworkIsUnavailable()=fixture {root,cache->
        for(explicitUnknown in listOf(false,true)) {
            val original=root.listFiles()!!.single().readBytes();val calls=AtomicInteger()
            GuardedMapResources.openView().use {view->
                val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("No transport")})
                    .usingContentCache(cache).usingNetworkAvailability {false}
                if(explicitUnknown)request.usingOfflineAvailability {false}
                try {val reply=Reply();request.executeRequest(reply,0,view.tileUrl(url),"","","",false);reply.await()
                    assertEquals(0,reply.responses.get());assertEquals(1,reply.failures.get());assertEquals(0,calls.get())
                    assertArrayEquals(original,root.listFiles()!!.single().readBytes())
                } finally {request.cancelRequest()}
            }
        }
    }
    @Test fun mustRevalidateCannotBeOverriddenByAStaleIfErrorWindowAndConfirmedOffline()=
        fixture("max-age=1, must-revalidate, stale-if-error=60") {root,cache->
            val original=root.listFiles()!!.single().readBytes();val calls=AtomicInteger()
            GuardedMapResources.openView().use {view->
                val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("No transport")})
                    .usingContentCache(cache).usingNetworkAvailability {false}.usingOfflineAvailability {true}
                try {val reply=Reply();request.executeRequest(reply,0,view.tileUrl(url),"","","",false);reply.await()
                    assertEquals(0,reply.responses.get());assertEquals(1,reply.failures.get());assertEquals(0,calls.get())
                    assertArrayEquals(original,root.listFiles()!!.single().readBytes())
                } finally {request.cancelRequest()}
            }
        }
    @Test fun revocationWhileObservingOfflineCannotPublishOrRewriteTheStoredBody()=fixture {root,cache->
        val original=root.listFiles()!!.single().readBytes();val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val before=MapCacheDiagnostics.snapshot();val view=GuardedMapResources.openView()
        val request=GuardedTileRequest(fetch={_,_,_->error("No transport")}).usingContentCache(cache)
            .usingNetworkAvailability {false}.usingOfflineAvailability {entered.countDown();check(release.await(5,TimeUnit.SECONDS));true}
        try {
            val reply=Reply();request.executeRequest(reply,0,view.tileUrl(url),"","","",false)
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            val job=request.javaClass.getDeclaredField("job").also {it.isAccessible=true}.get(request) as Job
            view.close();reply.await();release.countDown();runBlocking {withTimeout(5000) {job.join()}}
            assertEquals(0,reply.responses.get());assertEquals(1,reply.failures.get())
            assertArrayEquals(original,root.listFiles()!!.single().readBytes());assertNull(SeenTiles.read(url))
            assertEquals(0L,MapCacheDiagnostics.delta(before,MapCacheDiagnostics.snapshot()).getValue("DELIVERY_POLICY_OBSERVED"))
        } finally {release.countDown();request.cancelRequest();view.close()}
    }
    @Test fun purgingTheGenerationDuringTheFinalOfflineProbeCannotRestoreOrDeliverTheBody()=fixture {root,cache->
        val probes=AtomicInteger();val before=MapCacheDiagnostics.snapshot()
        GuardedMapResources.openView().use {view->
            val request=GuardedTileRequest(fetch={_,_,_->error("No transport")}).usingContentCache(cache)
                .usingNetworkAvailability {false}.usingOfflineAvailability {
                    if(probes.incrementAndGet()==2)runBlocking {assertTrue(cache.purge())};true
                }
            try {
                val reply=Reply();request.executeRequest(reply,0,view.tileUrl(url),"","","",false);reply.await()
                assertEquals(0,reply.responses.get());assertEquals(1,reply.failures.get());assertEquals(2,probes.get())
                assertEquals(0,root.listFiles()!!.size);assertNull(SeenTiles.read(url))
                assertEquals(0L,MapCacheDiagnostics.delta(before,MapCacheDiagnostics.snapshot()).getValue("DELIVERY_POLICY_OBSERVED"))
            } finally {request.cancelRequest()}
        }
    }
}

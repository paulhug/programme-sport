package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpResponder

class MapLibreNetworkAvailabilityTest {
    private val url="https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"
    private val body=byteArrayOf(0x1a,2,8,1)
    private class Reply:HttpResponder {
        val done=CountDownLatch(1);val code=AtomicInteger();val failures=AtomicInteger()
        override fun onResponse(c:Int,e:String,m:String,p:String,x:String,r:String,l:String,b:ByteArray) {code.set(c);done.countDown()}
        override fun handleFailure(t:Int,m:String) {failures.incrementAndGet();done.countDown()}
        fun await() {assertTrue(done.await(5,TimeUnit.SECONDS))}
    }
    @Test fun aFreshLocalHitDoesNotRequireTheAndroidNetworkCallbackOrExecuteTransport() {
        val root=Files.createTempDirectory("SYNTHETIC-availability-cache-").toFile()
        GuardedMapResources.revokeAll();SeenTiles.clear()
        val checks=AtomicInteger();val calls=AtomicInteger()
        try {
            val cache=MapLibreRasterContentCache(root,nowMillis={1000L});assertTrue(cache.keep(url,MapTileResponse(200,body,cacheControl="max-age=60")))
            GuardedMapResources.openView().use {view->view.setOnline(true)
                val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("No transport")})
                    .usingContentCache(cache).usingNetworkAvailability {checks.incrementAndGet();false}
                try {val reply=Reply();request.executeRequest(reply,0,view.tileUrl(url),"","","",false);reply.await();assertEquals(200,reply.code.get())}
                finally {request.cancelRequest()}
            }
            assertEquals(0,checks.get());assertEquals(0,calls.get())
        } finally {GuardedMapResources.revokeAll();SeenTiles.clear();root.deleteRecursively()}
    }
    @Test fun anOnlinePreferenceCannotExecuteTransportWhenAndroidHasNoNetwork() {
        GuardedMapResources.revokeAll();SeenTiles.clear()
        val checks=AtomicInteger();val calls=AtomicInteger()
        try {GuardedMapResources.openView().use {view->view.setOnline(true)
            val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("No transport")})
                .usingNetworkAvailability {checks.incrementAndGet();false}
            try {val reply=Reply();request.executeRequest(reply,0,view.tileUrl(url),"","","",false);reply.await();assertEquals(0,reply.code.get());assertEquals(1,reply.failures.get())}
            finally {request.cancelRequest()}
        };assertEquals(1,checks.get());assertEquals(0,calls.get())}
        finally {GuardedMapResources.revokeAll();SeenTiles.clear()}
    }
    @Test fun revocationWhileCheckingAndroidAvailabilityCannotStartANewTransport() {
        GuardedMapResources.revokeAll();SeenTiles.clear()
        val entered=CountDownLatch(1);val release=CountDownLatch(1);val calls=AtomicInteger()
        val view=GuardedMapResources.openView();view.setOnline(true)
        val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();error("No transport")})
            .usingNetworkAvailability {entered.countDown();check(release.await(5,TimeUnit.SECONDS));true}
        try {
            val reply=Reply();request.executeRequest(reply,0,view.tileUrl(url),"","","",false)
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            val running=request.javaClass.getDeclaredField("job").also {it.isAccessible=true}.get(request) as kotlinx.coroutines.Job
            view.close();reply.await();release.countDown()
            kotlinx.coroutines.runBlocking {kotlinx.coroutines.withTimeout(5000) {running.join()}}
            assertEquals(0,reply.code.get());assertEquals(1,reply.failures.get());assertEquals(0,calls.get())
        } finally {release.countDown();request.cancelRequest();view.close();GuardedMapResources.revokeAll();SeenTiles.clear()}
    }
}

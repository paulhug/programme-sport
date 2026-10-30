package com.programmesport.adaptive

import android.graphics.Bitmap
import com.programmesport.MapTileResponse
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.http.HttpResponder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorRasterReliabilityTest {
    private lateinit var owner: GuardedMapResources.View
    private val requests = mutableListOf<GuardedTileRequest>()
    private fun png(): ByteArray = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).let { bitmap ->
        try { bitmap.eraseColor(android.graphics.Color.RED); ByteArrayOutputStream().use {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)); it.toByteArray()
        } } finally { bitmap.recycle() }
    }
    @Before fun setup() { MapLoadCenter.resetForTest(); owner = GuardedMapResources.openView(); owner.setOnline(true) }
    @After fun cleanup() { requests.forEach { it.cancelRequest() }; owner.close(); MapLoadCenter.resetForTest() }
    private fun request(x: Int, fetch: suspend (String, String, String) -> MapTileResponse): MapTileResponse? = request(x,"",fetch)
    private fun request(x: Int, etag: String, fetch: suspend (String, String, String) -> MapTileResponse): MapTileResponse? {
        val done = CountDownLatch(1)
        var delivered: MapTileResponse? = null
        val request = GuardedTileRequest(fetch = fetch).also { requests += it }
        request.executeRequest(object : HttpResponder {
            override fun onResponse(c: Int, e: String, m: String, cache: String, expires: String, retry: String, limit: String, body: ByteArray) {
                delivered = MapTileResponse(c, body, e, m, cache, expires, retry, limit); done.countDown()
            }
            override fun handleFailure(type: Int, message: String) { assertFalse(message.contains("https://")); done.countDown() }
        }, 0, owner.tileUrl(MapLayer.IGN.url(x, 7100, 14)), "", etag, "", false)
        assertTrue(done.await(10, TimeUnit.SECONDS))
        return delivered
    }
    @Test fun noStoreAndNoCacheResponsesAreNeverServedAsFreshMemoryTiles() {
        for ((index, policy) in listOf("no-store", "no-cache", "max-age=0").withIndex()) {
            val calls = AtomicInteger(); val image = png()
            val fetch: suspend (String, String, String) -> MapTileResponse = { _, _, _ ->
                calls.incrementAndGet(); MapTileResponse(200, image, cacheControl = policy)
            }
            assertNotNull(request(12001 + index, fetch)); assertNotNull(request(12001 + index, fetch))
            assertEquals(policy, 2, calls.get())
        }
    }
    @Test fun aFreshMemoryHitRetainsHttpValidatorsAndPolicy() {
        val calls = AtomicInteger(); val image = png()
        val fetch: suspend (String, String, String) -> MapTileResponse = { _, _, _ ->
            calls.incrementAndGet(); MapTileResponse(200, image, etag = "SYNTHETIC", cacheControl = "max-age=60")
        }
        assertNotNull(request(12010, fetch))
        val second = request(12010, fetch)!!
        assertEquals(1, calls.get()); assertEquals("SYNTHETIC", second.etag)
        assertEquals("max-age=60", second.cacheControl)
    }
    @Test fun oldCancelledBodyCannotReportUnreadableTileInANewAttempt() = runBlocking {
        val continuation = CompletableDeferred<Continuation<MapTileResponse>>()
        val oldJob = CompletableDeferred<Job>()
        val request = GuardedTileRequest(fetch = { _, _, _ ->
            oldJob.complete(currentCoroutineContext()[Job]!!)
            suspendCoroutine { continuation.complete(it) }
        }).also { requests += it }
        request.executeRequest(object : HttpResponder {
            override fun onResponse(c: Int, e: String, m: String, cache: String, x: String, r: String, l: String, b: ByteArray) { fail("Retired request delivered") }
            override fun handleFailure(t: Int, m: String) { fail("Retired request answered") }
        }, 0, owner.tileUrl(MapLayer.IGN.url(12020, 7100, 14)), "", "", "", false)
        val resume = withTimeout(5000) { continuation.await() }
        request.cancelRequest(); MapLoadCenter.retry()
        val newAttempt = MapLoadCenter.state.value
        resume.resume(MapTileResponse(200, byteArrayOf(1, 2, 3)))
        withTimeout(5000) { oldJob.await().join() }
        assertEquals(newAttempt, MapLoadCenter.state.value)
    }
    @Test fun notModifiedIsRevalidationAndNeverEvidenceOfReceivedImageBytes() {
        MapLoadCenter.noteStatus(304)
        assertEquals(0, MapLoadCenter.state.value.received)
    }
    @Test fun readableImageBoundsAloneDoNotQualifyATruncatedPng() {
        val bytes = png()
        assertTrue(SafeTileImages.acceptable(bytes))
        assertFalse(SafeTileImages.acceptable(bytes.copyOf(33))) // PNG signature + IHDR, no pixels or IEND.
    }
    @Test fun timeoutAndServerRefusalsKeepTheirStatusInsteadOfAGenericFailure() {
        for (status in listOf(408, 429, 503)) {
            assertEquals(status, request(12030 + status % 10) { _, _, _ ->
                MapTileResponse(status, ByteArray(0), retryAfter = "120")
            }?.status)
        }
    }
    @Test fun aConditionalNoStoreResponseCannotLeaveAnOlderFreshMemoryCopy() {
        val calls=AtomicInteger();val image=png()
        val fetch:suspend (String,String,String)->MapTileResponse={_,_,_->
            val n=calls.incrementAndGet();MapTileResponse(200,image,etag="SYNTHETIC-$n",cacheControl=if(n==1)"max-age=60" else "no-store")
        }
        request(12040,fetch)
        request(12040,"SYNTHETIC-1",fetch)
        request(12040,fetch)
        assertEquals("Conditional policy must retire the secondary copy",3,calls.get())
    }
    @Test fun a304NoStoreRevalidationCannotLeaveASecondaryRepresentationFresh() {
        val calls=AtomicInteger();val image=png()
        val fetch:suspend (String,String,String)->MapTileResponse={_,etag,_->
            calls.incrementAndGet()
            if(etag.isEmpty())MapTileResponse(200,image,etag="SYNTHETIC",cacheControl="max-age=60")
            else MapTileResponse(304,ByteArray(0),cacheControl="no-store")
        }
        request(12041,fetch)
        assertEquals(304,request(12041,"SYNTHETIC",fetch)!!.status)
        request(12041,fetch)
        assertEquals(3,calls.get())
    }
}

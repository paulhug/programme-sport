package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.map.VectorBasemapSource
import java.io.ByteArrayInputStream
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.http.HttpResponder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real bundled upstream PBF bytes, Android asset reader and guarded coroutine; no network/JNI/GPU. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class BundledMapGlyphsTest {
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private fun url(font:String="Regular",range:String="0-255")=
        "https://tiles.openfreemap.org/fonts/Noto%20Sans%20$font/$range.pbf"
    private val asset="map-glyphs/openfreemap-v1/Noto Sans Regular/0-255.pbf"
    private fun realBody()=context.assets.open(asset).use {it.readBytes()}

    @Test fun allThirtyRealBlocksOpenWithExactBytesAndNoTransfer() {
        val glyphs=BundledMapGlyphs {context.assets.open(it)}
        for(font in listOf("Regular","Bold","Italic"))
            for(first in listOf(0,256,512,768,7680,8192,8448,11264,42752,43776)) {
                val range="$first-${first+255}"
                val original=context.assets.open("map-glyphs/openfreemap-v1/Noto Sans $font/$range.pbf").use {it.readBytes()}
                val response=requireNotNull(glyphs.read(url(font,range)))
                assertArrayEquals(original,response.body)
                assertTrue(response.body.isNotEmpty());assertTrue(response.body.size<=BundledMapGlyphs.MAX_BYTES)
                assertEquals(0,response.downloadedBytes)
                assertTrue(MapResourcePayload.cacheable(url(font,range),response.body))
            }
    }

    @Test fun foreignHostsTraversalStylesAndUnbundledBlocksNeverOpenAnAsset() {
        val opened=AtomicInteger()
        val glyphs=BundledMapGlyphs {opened.incrementAndGet();error("Unexpected asset read")}
        for(candidate in listOf(url().replace("https:","http:"),url().replace("tiles.openfreemap.org","other.invalid"),
            url()+"?token=1",url().replace("Noto%20Sans%20Regular","Noto%20Sans%20Regular%2F.."),
            url().replace("Noto%20Sans%20Regular","Space%20Grotesk"),url(range="1024-1279"),
            VectorBasemapSource.TILES.replace("{z}","0").replace("{x}","0").replace("{y}","0"))) {
            assertNull(glyphs.read(candidate))
        }
        assertEquals(0,opened.get())
    }

    @Test fun damagedOrOversizedBundledBytesAreRefusedNotServedAsGlyphs() {
        val damaged=realBody().also {it[it.lastIndex]=(it.last().toInt() xor 1).toByte()}
        assertThrows(IOException::class.java) {BundledMapGlyphs {ByteArrayInputStream(damaged)}.read(url())}
        assertThrows(IOException::class.java) {
            BundledMapGlyphs {ByteArrayInputStream(ByteArray(BundledMapGlyphs.MAX_BYTES+1))}.read(url())
        }
    }

    @Test fun ownedOfflineRequestReturnsRealGlyphsWithoutInvokingFetch() {
        val fetches=AtomicInteger();val finished=CountDownLatch(1);val body=AtomicReference<ByteArray>()
        val failures=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->fetches.incrementAndGet();error("Offline fetch forbidden")})
            .usingBundledGlyphs(BundledMapGlyphs {context.assets.open(it)})
        val owner=GuardedMapResources.openView() // Online remains false throughout.
        MapLoadCenter.resetForTest();MapLoadCenter.noteStatus(403)
        try {
            request.executeRequest(responder(body,failures,finished),0,owner.tileUrl(url()),"","","",false)
            assertTrue(finished.await(5,TimeUnit.SECONDS))
            assertEquals(0,failures.get());assertEquals(0,fetches.get());assertArrayEquals(realBody(),body.get())
            assertEquals(0,MapLoadCenter.state.value.received)
            assertEquals(MapTileBlock.REFUS_CLIENT,MapLoadCenter.state.value.block)
            assertEquals("403",MapLoadCenter.state.value.reason)
        } finally {owner.close();request.cancelRequest();MapLoadCenter.resetForTest()}
    }

    @Test fun closingOwnerDuringLocalReadRetiresResponderAndCannotPublishAStaleBody() {
        val started=CountDownLatch(1);val release=CountDownLatch(1);val readEnded=CountDownLatch(1)
        val responseBody=AtomicReference<ByteArray>();val failures=AtomicInteger();val finished=CountDownLatch(1)
        val fetches=AtomicInteger();val real=realBody()
        val store=BundledMapGlyphs {
            object:ByteArrayInputStream(real) {
                override fun read(buffer:ByteArray,offset:Int,length:Int):Int {
                    started.countDown();check(release.await(5,TimeUnit.SECONDS))
                    return super.read(buffer,offset,length)
                }
                override fun close() {try {super.close()} finally {readEnded.countDown()}}
            }
        }
        val request=GuardedTileRequest(fetch={_,_,_->fetches.incrementAndGet();error("Fetch forbidden")}).usingBundledGlyphs(store)
        val owner=GuardedMapResources.openView()
        try {
            request.executeRequest(responder(responseBody,failures,finished),0,owner.tileUrl(url()),"","","",false)
            assertTrue(started.await(5,TimeUnit.SECONDS))
            // Read-only observation of the real request job: await its retirement, not a delay
            // that could inspect responseBody before a late callback has even had a chance to run.
            val pending=request.javaClass.getDeclaredField("job").apply {isAccessible=true}.get(request) as Job
            owner.close();release.countDown()
            runBlocking {withTimeout(5_000) {pending.join()}}
            assertTrue(readEnded.await(5,TimeUnit.SECONDS));assertTrue(finished.await(5,TimeUnit.SECONDS))
            assertNull(responseBody.get());assertEquals(1,failures.get());assertEquals(0,fetches.get())
            assertEquals(0,GuardedMapResources.activeRequests)
        } finally {release.countDown();owner.close();request.cancelRequest()}
    }

    private fun responder(body:AtomicReference<ByteArray>,failures:AtomicInteger,finished:CountDownLatch)=object:HttpResponder {
        override fun onResponse(code:Int,etag:String,lastModified:String,cacheControl:String,expires:String,retryAfter:String,rateLimit:String,bytes:ByteArray) {
            body.set(bytes);finished.countDown()
        }
        override fun handleFailure(type:Int,message:String) {failures.incrementAndGet();finished.countDown()}
    }
}

package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.maplibre.android.http.HttpResponder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** Synthetic protobuf envelopes only: no remote resources, SDK pixels or physical performance. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapLibreVectorContentCacheTest {
    private val tile="https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"
    private val glyph="https://tiles.openfreemap.org/fonts/Noto%20Sans%20Regular/0-255.pbf"
    private val tileBody=byteArrayOf(0x1a,2,8,1)
    private val glyphBody=byteArrayOf(0x0a,2,8,1)
    private fun gzip(bytes:ByteArray)=ByteArrayOutputStream().also {out->GZIPOutputStream(out).use {it.write(bytes)}}.toByteArray()

    @Test fun newInstancesReadStableTileAndGlyphContentWithoutNetworkOrOwnerIdentifiers() {
        val root=Files.createTempDirectory("SYNTHETIC-vector-cache-").toFile()
        try {
            val first=MapLibreRasterContentCache(root,nowMillis={1000L})
            for((url,body) in listOf(tile to tileBody,glyph to glyphBody)) {
                assertTrue(first.keep(url,MapTileResponse(200,body,cacheControl="max-age=60")))
                val reopened=MapLibreRasterContentCache(root,nowMillis={1000L})
                assertArrayEquals(body,reopened.read(url)!!.body)
                assertEquals(0,reopened.read(url)!!.downloadedBytes)
            }
            assertEquals(2,root.listFiles()!!.size)
            root.listFiles()!!.forEach {
                assertTrue(it.name.matches(Regex("[0-9a-f]{64}\\.tile")))
                assertFalse(it.readBytes().toString(Charsets.ISO_8859_1).contains("__ps_map_view"))
                assertFalse(it.readBytes().toString(Charsets.ISO_8859_1).contains("openfreemap"))
            }
        } finally {root.deleteRecursively()}
    }
    @Test fun twoDifferentViewOwnersUseNewCacheInstancesWithNetworkDisabledOnReopen() {
        val root=Files.createTempDirectory("SYNTHETIC-vector-owners-").toFile()
        val calls=AtomicInteger()
        GuardedMapResources.revokeAll();SeenTiles.clear();MapLoadCenter.resetForTest()
        fun request(resource:String,cache:MapLibreRasterContentCache):ByteArray {
            val done=CountDownLatch(1);val body=AtomicReference<ByteArray?>();val failure=AtomicReference<String?>()
            val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();MapTileResponse(200,tileBody,cacheControl="max-age=60")}).usingContentCache(cache)
            try {
                request.executeRequest(object:HttpResponder {
                    override fun onResponse(code:Int,e:String,m:String,c:String,x:String,retry:String,rate:String,bytes:ByteArray) {body.set(bytes);done.countDown()}
                    override fun handleFailure(type:Int,message:String) {failure.set(message);done.countDown()}
                },0,resource,"","","",false)
                assertTrue(done.await(5,TimeUnit.SECONDS));assertNull(failure.get())
                return requireNotNull(body.get())
            } finally {request.cancelRequest()}
        }
        try {
            var previous=""
            GuardedMapResources.openView().use {first->
                first.setOnline(true);previous=first.tileUrl(tile)
                assertArrayEquals(tileBody,request(previous,MapLibreRasterContentCache(root,nowMillis={1000L})))
                first.setOnline(false)
                first.setOnline(true)
                val renewed=first.tileUrl(tile)
                assertNotEquals("A new consent must replace the refused SDK identity",previous,renewed)
                SeenTiles.clear()
                assertArrayEquals(tileBody,request(renewed,MapLibreRasterContentCache(root,nowMillis={1000L})))
                assertEquals("A fresh canonical disk entry survives the SDK identity change",1,calls.get())
            }
            SeenTiles.clear()
            GuardedMapResources.openView().use {second->
                second.setOnline(false)
                assertNotEquals(previous,second.tileUrl(tile))
                assertArrayEquals(tileBody,request(second.tileUrl(tile),MapLibreRasterContentCache(root,nowMillis={1000L})))
            }
            assertEquals(1,calls.get())
        } finally {GuardedMapResources.revokeAll();SeenTiles.clear();MapLoadCenter.resetForTest();root.deleteRecursively()}
    }
    @Test fun gzipIsDecodedOnceAndExpansionCannotExceedTheResourceBound() {
        assertArrayEquals(tileBody,MapResourcePayload.decoded(tile,gzip(tileBody)))
        assertArrayEquals(glyphBody,MapResourcePayload.decoded(glyph,gzip(glyphBody)))
        for(bytes in listOf(gzip(ByteArray(2*1024*1024+1)),gzip(gzip(tileBody)))) {
            try {MapResourcePayload.decoded(tile,bytes);fail("Expected bounded decode rejection")} catch(_:java.io.IOException) {}
        }
        try {MapResourcePayload.decoded(glyph,gzip(ByteArray(1024*1024+1)));fail("Expected glyph bound")} catch(_:java.io.IOException) {}
    }
    @Test fun representationsCannotCrossKindsOrAdmitMalformedEnvelopes() {
        assertTrue(MapResourcePayload.cacheable(tile,tileBody))
        assertTrue(MapResourcePayload.cacheable(glyph,glyphBody))
        assertFalse(MapResourcePayload.cacheable(tile,glyphBody))
        assertFalse(MapResourcePayload.cacheable(glyph,tileBody))
        assertFalse(MapResourcePayload.cacheable(tile,"<html>error</html>".toByteArray()))
        assertFalse(MapResourcePayload.cacheable(tile,byteArrayOf(0x1a,127,1)))
        assertFalse(MapResourcePayload.cacheable(tile,gzip(tileBody)))
        assertNull(MapResourcePayload.limit("https://synthetic.invalid/planet/latest/4/8/5.pbf"))
    }
}

package com.programmesport

import java.io.*
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class MapResourceAuditTest {
    private val tileUrl = "https://tile.openstreetmap.org/4/8/5.png"

    private open class Response(
        private val code: Int = 200,
        private val body: ByteArray = byteArrayOf(1, 2),
    ) : HttpURLConnection(URL("https://tile.openstreetmap.org/4/8/5.png")) {
        val disconnected = CountDownLatch(1)

        override fun connect() = Unit

        override fun disconnect() {
            disconnected.countDown()
        }

        override fun usingProxy() = false

        override fun getResponseCode() = code

        override fun getContentLengthLong() = -1L

        override fun getInputStream(): InputStream = ByteArrayInputStream(body)
    }

    private class Blocked(private val bodyPhase: Boolean) : Response() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)

        private fun block() {
            started.countDown()
            check(release.await(8, TimeUnit.SECONDS))
        }

        override fun getResponseCode(): Int {
            if (!bodyPhase) block()
            return 200
        }

        override fun getInputStream(): InputStream =
            object : InputStream() {
                override fun read(): Int {
                    block()
                    return -1
                }
            }
    }

    @Test
    fun tileHostAndRedirectCannotBroadenNetworkAccess() {
        var opened = false
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                MapTileHttp {
                        opened = true
                        Response()
                    }
                    .bytes("https://example.com/tile")
            }
        }
        assertFalse(opened)
        val redirect = Response(302)
        assertThrows(IOException::class.java) {
            runBlocking { MapTileHttp { redirect }.bytes(tileUrl) }
        }
        assertFalse(redirect.instanceFollowRedirects)
        assertEquals(0, redirect.disconnected.count)
    }

    @Test
    fun unknownLengthOversizeTileIsRejectedAndClosed() {
        val response = Response(body = ByteArray(MapTileHttp.MAX_BYTES + 1))
        assertThrows(IOException::class.java) {
            runBlocking { MapTileHttp { response }.bytes(tileUrl) }
        }
        assertEquals(0, response.disconnected.count)
    }

    @Test
    fun notModifiedRequiresAnExistingCacheAndIsNotATimeout(): Unit = runBlocking {
        assertNull(MapTileHttp { Response(304) }.bytes(tileUrl, 1000))
        assertThrows(IOException::class.java) {
            runBlocking { MapTileHttp { Response(304) }.bytes(tileUrl) }
        }
    }

    @Test fun nativeResponseKeepsConditionalValidatorsAndServerCachePolicy()=runBlocking {
        val response=object:Response(304) {
            override fun getHeaderField(name:String)=mapOf("ETag" to "fixture-etag","Cache-Control" to "no-cache", "Last-Modified" to "Wed, 01 Oct 2025 08:00:00 GMT")[name]
        }
        val read=MapTileHttp {response}.response(tileUrl,etag="fixture-etag",modified="Wed, 01 Oct 2025 08:00:00 GMT")
        assertEquals(304,read.status);assertTrue(read.body.isEmpty());assertEquals("no-cache",read.cacheControl)
        assertEquals("fixture-etag",response.getRequestProperty("If-None-Match"))
        assertEquals("Wed, 01 Oct 2025 08:00:00 GMT",response.getRequestProperty("If-Modified-Since"))
        assertFalse(read.toString().contains(tileUrl));assertEquals(0,response.disconnected.count)
    }
    @Test fun rateLimitIsNotTurnedIntoAnImageOrATransportFailure()=runBlocking {
        val response=object:Response(429) {
            override fun getHeaderField(name:String)=if(name=="Retry-After")"120" else null
            override fun getInputStream():InputStream=error("error body must not be read")
        }
        val read=MapTileHttp {response}.response(tileUrl)
        assertEquals(429,read.status);assertEquals("120",read.retryAfter);assertTrue(read.body.isEmpty())
        assertEquals(0,response.disconnected.count)
    }

    @Test
    fun tileDeadlineCoversHeadersAndSlowBody() {
        for (phase in listOf(false, true)) {
            val pending = Blocked(phase)
            try {
                assertThrows(SocketTimeoutException::class.java) {
                    runBlocking {
                        withTimeout(2500) { MapTileHttp(100) { pending }.bytes(tileUrl) }
                    }
                }
                assertTrue(pending.disconnected.await(2, TimeUnit.SECONDS))
            } finally {
                pending.release.countDown()
            }
        }
    }

    @Test
    fun cancellationReturnsBeforeAnUncooperativeTileSocket() = runBlocking {
        val pending = Blocked(true)
        val job = launch(Dispatchers.Default) { MapTileHttp { pending }.bytes(tileUrl) }
        try {
            assertTrue(pending.started.await(2, TimeUnit.SECONDS))
            withTimeout(1000) { job.cancelAndJoin() }
            assertTrue(pending.disconnected.await(2, TimeUnit.SECONDS))
            assertArrayEquals(byteArrayOf(1, 2), MapTileHttp { Response() }.bytes(tileUrl))
        } finally {
            pending.release.countDown()
            job.cancelAndJoin()
        }
    }

    @Test
    fun repeatedNavigationCannotGrowTheCachePastEitherLimit() {
        val folder = Files.createTempDirectory("map-audit-").toFile()
        try {
            val cache = MapDiskCache(folder, 5000, 7)
            repeat(200) {
                assertTrue(cache.write(File(folder, "tile-$it"), ByteArray(800)))
                assertTrue(folder.listFiles()!!.sumOf { it.length() } <= 5000)
                assertTrue(folder.listFiles()!!.size <= 7)
            }
            assertTrue(folder.listFiles()!!.none { it.name.endsWith(".tmp") })
            assertFalse(cache.write(File(folder, "too-big"), ByteArray(5001)))
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun replacingAFullCacheEntryKeepsItsNeighboursWhenTheBytesStillFit() {
        val folder = Files.createTempDirectory("map-audit-replace-").toFile()
        try {
            val cache = MapDiskCache(folder, 10000, 3)
            assertTrue(cache.write(File(folder, "a"), ByteArray(10)))
            assertTrue(cache.write(File(folder, "b"), ByteArray(10)))
            assertTrue(cache.write(File(folder, "c"), ByteArray(10)))
            assertTrue(cache.write(File(folder, "a"), ByteArray(12)))
            assertEquals(setOf("a", "b", "c"), folder.listFiles()!!.map { it.name }.toSet())
            assertEquals(12, File(folder, "a").length())
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun replacingAnEntryThatExceedsTheByteBudgetEvictsTheOldestNeighbour() {
        val folder = Files.createTempDirectory("map-audit-replace-over-").toFile()
        try {
            val cache = MapDiskCache(folder, 30, 3)
            assertTrue(cache.write(File(folder, "a"), ByteArray(10)))
            assertTrue(cache.write(File(folder, "b"), ByteArray(10)))
            assertTrue(cache.write(File(folder, "c"), ByteArray(10)))
            File(folder, "a").setLastModified(1_000)
            File(folder, "b").setLastModified(2_000)
            File(folder, "c").setLastModified(3_000)
            assertTrue(cache.write(File(folder, "c"), ByteArray(20)))
            assertEquals(setOf("b", "c"), folder.listFiles()!!.map { it.name }.toSet())
            assertEquals(20, File(folder, "c").length())
            assertTrue(folder.listFiles()!!.sumOf { it.length() } <= 30)
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun anAbandonedTemporaryFileDoesNotEvictANeighbour() {
        val folder = Files.createTempDirectory("map-audit-tmp-").toFile()
        try {
            val cache = MapDiskCache(folder, 10000, 3)
            assertTrue(cache.write(File(folder, "a"), ByteArray(10)))
            assertTrue(cache.write(File(folder, "b"), ByteArray(10)))
            assertTrue(cache.write(File(folder, "c"), ByteArray(10)))
            val orphan = File(folder, "cache-orphan.tmp")
            orphan.writeBytes(ByteArray(10))
            orphan.setLastModified(9_000)
            File(folder, "a").setLastModified(1_000)
            File(folder, "b").setLastModified(2_000)
            File(folder, "c").setLastModified(3_000)
            assertTrue(cache.write(File(folder, "a"), ByteArray(12)))
            assertEquals(setOf("a", "b", "c"), folder.listFiles()!!.map { it.name }.toSet())
            assertEquals(12, File(folder, "a").length())
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun cacheEntryCountIsBoundedEvenForTinyResponses() {
        val folder = Files.createTempDirectory("map-audit-count-").toFile()
        try {
            repeat(30) {
                assertTrue(
                    MapDiskCache(folder, 10000, 3).write(File(folder, "tiny-$it"), byteArrayOf(1))
                )
            }
            assertTrue(folder.listFiles()!!.size <= 3)
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun aCacheWriteFailureDoesNotDiscardAValidComputedRoute() = runBlocking {
        val unusableFolder = File.createTempFile("map-audit-full-", ".tmp")
        try {
            val response = Response(body = "valid route".toByteArray())
            assertEquals(
                "valid route",
                MapHttp(unusableFolder) { response }.text("https://brouter.de/brouter"),
            )
        } finally {
            unusableFolder.delete()
        }
    }
}

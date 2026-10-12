package com.programmesport

import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class MapHttpTest {
    private open class Response(val status: Int, val body: String) :
        HttpURLConnection(URL("https://brouter.de/brouter")) {
        var closed = false

        override fun connect() = Unit

        override fun disconnect() {
            closed = true
        }

        override fun usingProxy() = false

        override fun getResponseCode() = status

        override fun getErrorStream() = ByteArrayInputStream(body.toByteArray())

        override fun getInputStream() = ByteArrayInputStream(body.toByteArray())
    }

    @Test
    fun watchdogResponseSkipsOnlyThisCandidateAndIsNeverCached() {
        val cache = Files.createTempDirectory("sport-map-test-").toFile()
        val response =
            Response(400, "operation killed by thread-priority-watchdog after 1 seconds\n")
        try {
            val error =
                assertThrows(MapCandidateInterrupted::class.java) {
                    runBlocking {
                        MapHttp(cache) { response }
                            .text("https://brouter.de/brouter?profile=trekking")
                    }
                }
            assertTrue(error.message!!.contains("cette tentative"))
            assertTrue(response.closed)
            assertTrue(cache.listFiles()!!.isEmpty())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun invalidWaypointDoesNotBecomeAServiceOutage() {
        val cache = Files.createTempDirectory("sport-map-test-").toFile()
        val response = Response(400, "point 2 not found")
        try {
            assertThrows(IllegalStateException::class.java) {
                runBlocking {
                    MapHttp(cache) { response }.text("https://brouter.de/brouter?profile=trekking")
                }
            }
            assertTrue(response.closed)
            assertTrue(cache.listFiles()!!.isEmpty())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun fragmentedErrorBodyStillIdentifiesTheWatchdog() = runBlocking {
        val cache = Files.createTempDirectory("sport-map-test-").toFile()
        val response =
            object : Response(400, "operation killed by thread-priority-watchdog") {
                override fun getErrorStream() =
                    object : ByteArrayInputStream(body.toByteArray()) {
                        override fun read(bytes: ByteArray, off: Int, len: Int) =
                            super.read(bytes, off, minOf(3, len))
                    }
            }
        try {
            assertThrows(MapCandidateInterrupted::class.java) {
                runBlocking { MapHttp(cache) { response }.text("https://brouter.de/brouter") }
            }
            assertTrue(cache.listFiles()!!.isEmpty())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun rateLimitStillStopsTheWholeSearchInsteadOfTryingFiveTimes() = runBlocking {
        val cache = Files.createTempDirectory("sport-map-test-").toFile()
        val calls = AtomicInteger()
        val http =
            MapHttp(cache) {
                calls.incrementAndGet()
                Response(429, "slow down")
            }
        try {
            assertThrows(MapServiceUnavailable::class.java) {
                runBlocking {
                    RouteService { http.text(it) }
                        .compute(
                            RouteRequest(
                                GeoPoint(48.8674, 2.3637),
                                distanceM = 200000.0,
                                travel = TravelMode.BIKE,
                            )
                        )
                }
            }
            assertEquals(1, calls.get())
            assertTrue(cache.listFiles()!!.isEmpty())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test fun offlineExtractNeverUsesOrWritesAnUnencryptedResponseCache() = runBlocking {
        val cache=Files.createTempDirectory("sport-map-private-").toFile()
        try {
            val http=MapHttp(cache) { Response(200,"SYNTHETIC PRIVATE MAP EXTRACT") }
            assertEquals("SYNTHETIC PRIVATE MAP EXTRACT",http.text("https://data.geopf.fr/wfs/ows?test",cacheResponse=false))
            assertTrue(cache.listFiles()!!.isEmpty())
        } finally {cache.deleteRecursively()}
    }

    private class PendingResponse : Response(200, "late old result") {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val disconnected = CountDownLatch(1)

        override fun getResponseCode(): Int {
            started.countDown()
            check(release.await(8, TimeUnit.SECONDS))
            return status
        }

        override fun disconnect() {
            super.disconnect()
            disconnected.countDown()
            // Simulate a platform where disconnect does not immediately unblock the read.
        }
    }

    @Test
    fun cancelReleasesTheGateWithoutWaitingForTheOldSocketAndNeverCachesItsResponse() =
        runBlocking {
            val cache = Files.createTempDirectory("sport-map-test-").toFile()
            val pending = PendingResponse()
            val calls = AtomicInteger()
            val http =
                MapHttp(cache) {
                    if (calls.incrementAndGet() == 1) pending else Response(200, "new result")
                }
            val old = launch(Dispatchers.Default) { http.text("https://brouter.de/brouter?old") }
            try {
                assertTrue(pending.started.await(3, TimeUnit.SECONDS))
                withTimeout(1500) { old.cancelAndJoin() }
                assertTrue(pending.disconnected.await(2, TimeUnit.SECONDS))
                assertEquals(
                    "new result",
                    withTimeout(3500) { http.text("https://brouter.de/brouter?new") },
                )
                assertEquals(1, cache.listFiles()!!.size)
                assertEquals("new result", cache.listFiles()!!.single().readText())
            } finally {
                pending.release.countDown()
                old.cancelAndJoin()
                cache.deleteRecursively()
            }
        }

    @Test
    fun totalRequestDeadlineReportsATimeoutAndLeavesNoPartialCache() = runBlocking {
        val cache = Files.createTempDirectory("sport-map-test-").toFile()
        val pending = PendingResponse()
        try {
            assertThrows(java.net.SocketTimeoutException::class.java) {
                runBlocking {
                    withTimeout(2500) {
                        MapHttp(cache, callTimeoutMillis = 100) { pending }
                            .text("https://brouter.de/brouter")
                    }
                }
            }
            assertTrue(pending.disconnected.await(2, TimeUnit.SECONDS))
            assertTrue(cache.listFiles()!!.isEmpty())
        } finally {
            pending.release.countDown()
            cache.deleteRecursively()
        }
    }
}

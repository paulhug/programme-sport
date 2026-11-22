package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpResponder

/** Host callback contract, real cache + request code, no socket/JNI/physical claim. */
class MapLibreStaleCallbackBoundaryTest {
    private enum class Change {NONE, EXPIRE_WINDOW, NETWORK_UNKNOWN}
    private val url = "https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"
    private val body = byteArrayOf(0x1a, 2, 8, 1)

    @Test fun staleWindowExpiringWhilePublicationWaitsCannotBeServed() = queued(Change.EXPIRE_WINDOW)
    @Test fun connectionBecomingUnknownWhilePublicationWaitsCannotAuthorizeStale() = queued(Change.NETWORK_UNKNOWN)
    @Test fun anUnchangedAdmissibleStaleBodyIsDeliveredWithZeroFreshnessAndNoRewrite() = queued(Change.NONE)

    private fun queued(change: Change) {
        GuardedMapResources.revokeAll(); SeenTiles.clear()
        val root = Files.createTempDirectory("SYNTHETIC-stale-callback-").toFile()
        val now = AtomicLong(1000L)
        val disconnected = AtomicBoolean(true)
        val cache = MapLibreRasterContentCache(root, nowMillis = now::get)
        assertTrue(cache.keep(url, MapTileResponse(200, body, cacheControl="max-age=1, stale-if-error=1")))
        val record = root.listFiles()!!.single { it.name.endsWith(".tile") }
        val original = record.readBytes()
        now.set(3000L) // exactly one stale second: admissible, but not fresh
        val probeEntered = CountDownLatch(1)
        val releaseProbe = CountDownLatch(1)
        val holderEntered = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val replied = CountDownLatch(1)
        val worker = AtomicReference<Thread>()
        val probes = AtomicInteger()
        val replies = AtomicInteger()
        val failures = AtomicInteger()
        val policy = AtomicReference<String>()
        val owner = GuardedMapResources.openView()
        val request = GuardedTileRequest(fetch={_,_,_->error("No offline network request")}, visibleLoad=false)
            .usingContentCache(cache).usingNetworkAvailability { false }.usingOfflineAvailability {
                if (probes.incrementAndGet() == 1) {
                    worker.set(Thread.currentThread()); probeEntered.countDown()
                    check(releaseProbe.await(5, TimeUnit.SECONDS))
                }
                disconnected.get()
            }
        val gate = request.javaClass.getDeclaredField("gate").also { it.isAccessible=true }.get(request)
        val holder = Thread {
            synchronized(gate) { holderEntered.countDown(); check(releaseHolder.await(5, TimeUnit.SECONDS)) }
        }
        try {
            request.executeRequest(object: HttpResponder {
                override fun onResponse(c:Int,e:String,m:String,p:String,x:String,r:String,l:String,b:ByteArray) {
                    assertEquals(200,c); assertArrayEquals(body,b); policy.set(p); replies.incrementAndGet(); replied.countDown()
                }
                override fun handleFailure(t:Int,m:String) { failures.incrementAndGet(); replied.countDown() }
            },0L,owner.tileUrl(url),"","","",false)
            assertTrue(probeEntered.await(5, TimeUnit.SECONDS))
            holder.start(); assertTrue(holderEntered.await(5, TimeUnit.SECONDS)); releaseProbe.countDown()
            // Establish the actual monitor queue, not a timed guess or a longer timeout.
            val bean = ManagementFactory.getThreadMXBean()
            val until = System.nanoTime()+5_000_000_000L
            var queued = false
            while (System.nanoTime()<until) {
                val blocked = bean.getThreadInfo(worker.get().id)
                if (blocked?.threadState==Thread.State.BLOCKED && blocked.lockOwnerId==holder.id) { queued=true;break }
                Thread.yield()
            }
            assertTrue("Inconclusive: request never queued on its publication gate", queued)
            when(change) {
                Change.EXPIRE_WINDOW -> now.set(3001L) // ceil(1001ms)=2, beyond stale-if-error=1
                Change.NETWORK_UNKNOWN -> disconnected.set(false) // separate positive-disconnection predicate
                Change.NONE -> Unit
            }
            releaseHolder.countDown(); assertTrue(replied.await(5,TimeUnit.SECONDS))
            if(change==Change.NONE) {
                assertEquals(1,replies.get()); assertEquals(0,failures.get())
                assertTrue(policy.get(),policy.get().split(',').map { it.trim() }.contains("max-age=0"))
            } else { assertEquals(0,replies.get()); assertEquals(1,failures.get()) }
            assertArrayEquals("Stale reuse must not renew or rewrite the stored deadline",original,record.readBytes())
            assertNull("Stale content must not be promoted into fresh session memory",SeenTiles.read(url))
        } finally {
            releaseProbe.countDown(); releaseHolder.countDown(); holder.join(2000L)
            request.cancelRequest(); owner.close(); SeenTiles.clear(); root.deleteRecursively()
        }
    }
}

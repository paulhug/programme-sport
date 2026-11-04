package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantLock
import org.junit.Assert.*
import org.junit.Test

class MapLibreCacheAdmissionTimeTest {
    @Test fun waitingForTheWriteLockNeverRestartsTheAdmittedDeadline() {
        val root=Files.createTempDirectory("SYNTHETIC-cache-admission-").toFile()
        val clock=AtomicLong(1000L);val cache=MapLibreRasterContentCache(root,nowMillis=clock::get)
        val body=byteArrayOf(0x1a,2,8,1);val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val failure=AtomicReference<Throwable?>()
        val lock=cache.javaClass.getDeclaredField("cacheLock").also {it.isAccessible=true}.get(cache) as ReentrantLock
        val holder=Thread {try {cache.keep("https://tiles.openfreemap.org/planet/latest/4/8/6.pbf",MapTileResponse(200,body,cacheControl="max-age=60")) {
            entered.countDown();check(release.await(5,TimeUnit.SECONDS));true
        }} catch(t:Throwable) {failure.set(t)}}
        val target=Thread {try {cache.keep("https://tiles.openfreemap.org/planet/latest/4/8/5.pbf",MapTileResponse(200,body,cacheControl="max-age=2"))}
            catch(t:Throwable) {failure.set(t)}}
        try {
            holder.start();assertTrue(entered.await(5,TimeUnit.SECONDS));target.start()
            val until=System.nanoTime()+5_000_000_000L
            while(!lock.hasQueuedThread(target) && System.nanoTime()<until)Thread.yield()
            assertTrue("Target actually queued behind the first cache writer",lock.hasQueuedThread(target))
            clock.set(3100L);release.countDown();holder.join(5000);target.join(5000)
            assertFalse(holder.isAlive);assertFalse(target.isAlive);assertNull(failure.get())
            assertNull("An expired admitted response must not gain a new lifetime after the lock queue",cache.read("https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"))
        } finally {release.countDown();holder.join(5000);target.join(5000);root.deleteRecursively()}
    }
}

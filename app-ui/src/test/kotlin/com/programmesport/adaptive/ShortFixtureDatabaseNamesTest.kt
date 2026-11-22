package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ShortFixtureDatabaseNamesTest {
    @Test fun anExistingDatabaseIsNeverReusedAndConcurrentAllocationsAreExclusive() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val existing = context.getDatabasePath("f1.db")
        existing.parentFile!!.mkdirs()
        val sentinel = "SYNTHETIC preexisting database bytes".toByteArray()
        existing.writeBytes(sentinel)
        val workers = Executors.newFixedThreadPool(4)
        val start = CountDownLatch(1)
        val allocated = mutableListOf<String>()
        try {
            val futures = List(4) {
                workers.submit(Callable {
                    check(start.await(10, TimeUnit.SECONDS))
                    ShortFixtureDatabaseNames.next(context)
                })
            }
            start.countDown()
            allocated += futures.map { it.get(10, TimeUnit.SECONDS) }
            assertEquals(4, allocated.toSet().size)
            assertTrue(allocated.all { it != existing.name })
            assertArrayEquals(sentinel, existing.readBytes())
            allocated.forEach { name ->
                val file = context.getDatabasePath(name)
                assertTrue(name, file.isFile)
                assertEquals(name, 0L, file.length())
            }
        } finally {
            workers.shutdownNow()
            allocated.forEach(context::deleteDatabase)
            context.deleteDatabase(existing.name)
        }
    }
}

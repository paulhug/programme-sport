package com.programmesport.adaptive

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class NativeMapLoadWitnessTest {
    @Test fun concurrentAcceptedRowsAreCountedOnceAndObsoleteAttemptsDoNotPolluteSaturatingTotals() {
        MapLoadCenter.resetForTest()
        val witness = NativeMapLoadWitness.begin()
        val pool = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        try {
            val jobs = (1..8).map {
                pool.submit {
                    start.await()
                    repeat(1000) { MapLoadCenter.observe(TileObservation(TileProvider.OSM, 200, 200, 1, 2, 1)) }
                }
            }
            start.countDown()
            jobs.forEach { it.get(30, TimeUnit.SECONDS) }
            assertEquals(8000L, witness.snapshot().count)
            assertEquals(8000, MapLoadCenter.state.value.completed)
            assertEquals(8000L, witness.snapshot().queueMs)
            assertEquals(16000L, witness.snapshot().networkMs)
            MapLoadCenter.retry()
            MapLoadCenter.observe(TileObservation(TileProvider.OSM, 200, 200, 1, 2, 1), attempt = 0)
            assertEquals(8000L, witness.snapshot().count)
            MapLoadCenter.observe(TileObservation(TileProvider.OSM, 200, 200, 1, Long.MAX_VALUE, Long.MAX_VALUE))
            assertEquals(Long.MAX_VALUE, witness.snapshot().queueMs)
            assertEquals(Long.MAX_VALUE, witness.snapshot().networkMs)
            assertTrue(witness.snapshot().saturated)
        } finally { pool.shutdownNow(); witness.close(); MapLoadCenter.resetForTest() }
        val before = witness.snapshot()
        MapLoadCenter.observe(TileObservation(TileProvider.OSM, 200, 200, 1, 2, 1))
        assertEquals(before, witness.snapshot())
    }
}

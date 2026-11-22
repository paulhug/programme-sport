package com.programmesport

import com.programmesport.outing.*
import java.lang.management.ManagementFactory
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class OutdoorRecordingMetricsTest {
    private val start = Instant.parse("2027-06-21T10:00:00Z")

    private fun assertMatchesTrace(recorder: ActivityRecorder) {
        val full = recorder.summary()
        val live = recorder.metrics()
        assertEquals(full.id, live.id)
        assertEquals(full.kind, live.kind)
        assertEquals(full.phase, live.phase)
        assertEquals(full.distanceM, live.distanceM, 0.0)
        assertEquals(full.movingMs, live.movingMs)
        assertEquals(full.elapsedMs, live.elapsedMs)
        assertEquals(full.averageSpeedMps, live.averageSpeedMps)
        assertEquals(full.instantSpeedMps, live.instantSpeedMps)
        assertEquals(full.paceSecondsPerKm, live.paceSecondsPerKm)
        assertEquals(full.ascentM, live.ascentM)
        assertEquals(full.descentM, live.descentM)
        assertEquals(full.elevationPartial, live.elevationPartial)
        val accepted = full.samples.filter { it.use == SampleUse.ACCEPTED || it.use == SampleUse.STILL }
        assertEquals(accepted.size, live.acceptedSamples)
        assertEquals(full.samples.size - accepted.size, live.rejectedSamples)
        assertEquals(full.samples.any { it.use == SampleUse.GAP }, live.hasGap)
        assertEquals(accepted.lastOrNull()?.timeMs, live.lastMeasureAt)
        assertEquals(full.samples.size, recorder.sampleCount)
    }

    @Test fun liveMetricsMatchRawPrefixesAndRemainImmutableAcrossPauseResumeAndRestore() {
        val recorder = ActivityRecorder("synthetic-metrics", OutdoorKind.WALK)
        recorder.start(start)
        fun fix(seconds: Long, lat: Double = 45.0, accuracy: Double? = 4.0, elevation: Double? = 100.0) {
            recorder.accept(lat, 6.0, start.plusSeconds(seconds), accuracy, elevation)
            assertMatchesTrace(recorder)
        }
        fix(0)
        val firstMetrics = recorder.metrics()
        val firstSummary = recorder.summary()
        fix(1) // duplicate
        fix(10, 45.0001)
        fix(11, 45.0002, accuracy = 80.0)
        fix(12, Double.NaN)
        fix(50, 45.0002) // gap
        fix(51, 45.0002) // anchor
        recorder.pause(start.plusSeconds(60))
        fix(61, 45.001) // paused raw sample
        recorder.resume(start.plusSeconds(70))
        fix(71, 45.001, elevation = null)
        fix(75, 45.0011)
        recorder.stop(start.plusSeconds(80))
        assertMatchesTrace(recorder)
        assertEquals(1, firstMetrics.acceptedSamples)
        assertEquals(0, firstMetrics.rejectedSamples)
        assertFalse(firstMetrics.hasGap)
        assertEquals(start.toEpochMilli(), firstMetrics.lastMeasureAt)
        assertEquals(1, firstSummary.samples.size)

        val summary = recorder.summary()
        val restored = ActivityRecorder(summary.id, summary.kind)
        restored.restore(summary.samples, RecorderPhase.PAUSED)
        assertMatchesTrace(restored)
        restored.resume(start.plusSeconds(90))
        restored.accept(45.002, 6.0, start.plusSeconds(91), 4.0, 102.0)
        assertMatchesTrace(restored)
        assertEquals(summary.samples.size + 1, restored.sampleCount)
    }

    @Test fun longTraceLiveReadingAvoidsTheRawTraceCopyAndRepeatedScan() {
        val recorder = ActivityRecorder("synthetic-long-metrics", OutdoorKind.WALK)
        recorder.start(start)
        repeat(30_000) { index ->
            recorder.accept(45.0 + index * 0.00003, 6.0, start.plusSeconds(index * 2L), 4.0, 100.0)
        }
        assertMatchesTrace(recorder)
        var sink = 0L
        fun fullReading() {
            val full = recorder.summary()
            sink += full.samples.count { it.use == SampleUse.ACCEPTED || it.use == SampleUse.STILL }
            sink += full.samples.lastOrNull { it.use == SampleUse.ACCEPTED || it.use == SampleUse.STILL }?.timeMs ?: 0L
            if (full.samples.any { it.use == SampleUse.GAP }) sink++
        }
        fun scalarReading() {
            val metrics = recorder.metrics()
            sink += metrics.acceptedSamples
            sink += metrics.lastMeasureAt ?: 0L
            if (metrics.hasGap) sink++
        }
        repeat(20) { fullReading() }
        repeat(10_000) { scalarReading() }
        val bean = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean
        val allocations = bean?.takeIf { it.isThreadAllocatedMemorySupported }?.also {
            if (!it.isThreadAllocatedMemoryEnabled) it.isThreadAllocatedMemoryEnabled = true
        }
        val thread = Thread.currentThread().id
        fun allocated() = allocations?.getThreadAllocatedBytes(thread)
        val fullBefore = allocated()
        val fullStart = System.nanoTime()
        repeat(100) { fullReading() }
        val fullNs = System.nanoTime() - fullStart
        val fullBytes = fullBefore?.let { allocated()!! - it }
        val scalarBefore = allocated()
        val scalarStart = System.nanoTime()
        repeat(100) { scalarReading() }
        val scalarNs = System.nanoTime() - scalarStart
        val scalarBytes = scalarBefore?.let { allocated()!! - it }
        assertTrue(sink > 0L)
        println("OUTDOOR_LIVE_METRICS samples=30000 readings=100 fullNs=$fullNs scalarNs=$scalarNs fullAllocatedBytes=$fullBytes scalarAllocatedBytes=$scalarBytes hostOnly=true")
        if (fullBytes != null && scalarBytes != null) {
            assertTrue("Live scalar reads must avoid whole-trace allocations: full=$fullBytes scalar=$scalarBytes", scalarBytes < fullBytes / 10)
        }
    }

    @Test fun gpsAltitudeNoiseIsNotCountedAsClimbButARealClimbIs() {
        fun walk(elevations: List<Double>): RecordingSummary {
            val r = ActivityRecorder("synthetic-climb", OutdoorKind.WALK); r.start(start)
            elevations.forEachIndexed { i, e -> r.accept(45.0 + i * 0.00002, 6.0, start.plusSeconds(i * 2L), 4.0, e) }
            return r.summary()
        }
        // Plat avec ±3 m de bruit GPS (la montre de référence mesurait 11 m là où l'appli en annonçait 100).
        val flat = walk(List(200) { i -> 100.0 + listOf(0.0, 3.0, -2.0, 2.5, -3.0)[i % 5] })
        assertEquals(0.0, flat.ascentM!!, 0.001)
        // Vraie montée régulière de 20 m.
        val climb = walk(List(41) { i -> 100.0 + i * 0.5 })
        assertEquals(20.0, climb.ascentM!!, 5.0)
    }
}

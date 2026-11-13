package com.programmesport.adaptive

import com.programmesport.outing.*
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Synthetic in-memory journal; no claim about native storage durability or GPS hardware. */
class OutdoorRecordingLiveMetricsTest {
    private class Journal : OutingPersistence {
        private val records = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { records.getOrPut(id) { mutableListOf() }.add(line) }
        override fun lines(id: String): List<String> = records[id]?.toList().orEmpty()
        override fun ids(): List<String> = records.keys.toList()
        override fun delete(id: String): Boolean = records.remove(id) != null
    }

    @Test fun livePresentationMatchesCanonicalTraceAfterRejectionsGapPauseAndRecoveredResume() = runBlocking {
        var time = Instant.parse("2027-06-21T10:00:00Z")
        val store = OutingStore(Journal())
        var runtime = OutdoorRecordingRuntime(store) { time }
        runtime.start(OutdoorKind.WALK, "Synthetic live metrics", null, null, true, true)
        val id = runtime.state.value.metadata!!.id
        suspend fun fix(seconds: Long, lat: Double, accuracy: Double = 4.0) {
            time = time.plusSeconds(seconds)
            runtime.accept(lat, 6.0, time, accuracy, 100.0)
            val saved = store.loadRecording(id)!!
            val accepted = saved.samples.filter { it.use == SampleUse.ACCEPTED || it.use == SampleUse.STILL }
            val live = runtime.state.value
            assertEquals(OutdoorRecordingPhase.RECORDING, live.phase)
            assertEquals(accepted.size, live.samples)
            assertEquals(saved.samples.size - accepted.size, live.rejected)
            assertEquals(accepted.lastOrNull()?.timeMs, live.lastMeasureAt)
            assertEquals(saved.distanceM, live.report!!.distanceM, 0.0)
            assertEquals(saved.movingMs, live.report!!.movingMs)
            if (saved.samples.any { it.use == SampleUse.GAP }) assertTrue(live.incomplete)
        }
        fix(0, 45.0)
        fix(1, 45.0) // duplicate
        fix(9, 45.0001)
        fix(1, 45.0002, 80.0) // refused accuracy
        fix(40, 45.0002) // gap
        fix(1, 45.0002) // new anchor
        time = time.plusSeconds(5)
        runtime.pause()
        time = time.plusSeconds(10)
        runtime.resume(true, true)
        fix(1, 45.001)
        runtime = OutdoorRecordingRuntime(store) { time }
        runtime.refresh()
        time = time.plusSeconds(60)
        runtime.resume(true, true)
        fix(1, 45.002)
        assertEquals(id, runtime.state.value.metadata!!.id)
        assertTrue(runtime.state.value.incomplete)
    }
}

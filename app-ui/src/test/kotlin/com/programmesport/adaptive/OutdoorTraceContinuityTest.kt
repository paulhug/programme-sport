package com.programmesport.adaptive

import com.programmesport.outing.*
import org.junit.Assert.*
import org.junit.Test

/** Synthetic journal, real reader used by the adventure notebook. No GPS acquisition. */
class OutdoorTraceContinuityTest {
    private class Memory : OutingPersistence {
        val data = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { data.getOrPut(id) { mutableListOf() }.add(line) }
        override fun lines(id: String) = data[id]?.toList().orEmpty()
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
        override fun importAbsent(id: String, lines: List<String>) { check(id !in data); data[id] = lines.toMutableList() }
    }
    @Test fun notebookNeverJoinsPausesRejectedSamplesOrIsolatedPoints() {
        val memory = Memory(); val store = OutingStore(memory)
        val id = "SYNTHETIC-gaps"
        store.create(OutingMetadata(id, OutdoorKind.WALK, "Fixture", 1000, null, null))
        val uses = listOf(SampleUse.ACCEPTED, SampleUse.STILL, SampleUse.ACCEPTED,
            SampleUse.ACCEPTED, SampleUse.GAP, SampleUse.ACCEPTED, SampleUse.JUMP,
            SampleUse.ACCEPTED, SampleUse.ACCEPTED)
        uses.forEachIndexed { i, use ->
            // OutingStore derives afterSamples from journal order, never from a caller-supplied index.
            if (i == 2) {
                store.appendMark(id, OutingMark(OutingMarkKind.PAUSE, 2500))
                store.appendMark(id, OutingMark(OutingMarkKind.RESUME, 2900))
            }
            store.appendJournal(id, GpsSample(45.0 + i * .001, 6.0, 1000L + i * 1000, 4.0, null, use))
        }
        val before = memory.lines(id)
        val lines = traceLines(store, id)
        assertEquals(listOf(2, 2, 2), lines.map { it.size })
        assertEquals(listOf(45.0, 45.002, 45.007), lines.map { it.first().lat })
        assertEquals(listOf(45.001, 45.003, 45.008), lines.map { it.last().lat })
        // GPX retains the isolated point as a fourth segment; the notebook draws no line for it.
        assertEquals(4, Regex("<trkseg>").findAll(RecordedGpx.write(store.readJournal(id), store.readMarks(id))).count())
        assertEquals(before, memory.lines(id))
    }
    @Test fun absentOrUnreadableJournalNeverInventsATrace() {
        val memory = Memory(); val store = OutingStore(memory)
        assertTrue(traceLines(store, "absent").isEmpty())
        memory.append("broken", "not a journal record")
        assertTrue(traceLines(store, "broken").isEmpty())
    }
}

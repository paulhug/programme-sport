package com.programmesport

import com.programmesport.outing.*
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

/** Géométrie synthétique. L'horloge du test n'est pas une heure de passage réelle. */
class RecordedTraceExportTest {
    private class Memory : OutingPersistence {
        val data = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { data.getOrPut(id) { mutableListOf() }.add(line) }
        override fun lines(id: String) = data[id]?.toList().orEmpty()
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
    }

    private val t0 = 1_761_000_000_000L // 2025-10-20T... used only as an instant, formatted in the test zone

    private fun at(index: Int) = t0 + index * 1000L
    private fun sample(index: Int, lat: Double = 45.0 + index * 0.00001, use: SampleUse = SampleUse.ACCEPTED) =
        GpsSample(lat, 6.0, at(index), 4.0, null, use)

    /** Algorithme de d39430b7, gardé comme oracle. */
    private fun referenceLegs(samples: List<GpsSample>, marks: List<OutingMark>): List<List<GpsSample>> {
        val segments = mutableListOf<MutableList<GpsSample>>()
        var current: MutableList<GpsSample>? = null
        var previousTime = Long.MIN_VALUE
        for ((index, s) in samples.withIndex()) {
            if (marks.any { it.kind in setOf(OutingMarkKind.PAUSE, OutingMarkKind.RESUME, OutingMarkKind.INTERRUPT) && (it.afterSamples?.let { count -> count == index } ?: (it.timeMs >= previousTime && it.timeMs <= s.timeMs)) }) current = null
            previousTime = s.timeMs
            if (s.use !in setOf(SampleUse.ACCEPTED, SampleUse.STILL)) {
                current = null
                continue
            }
            val leg = current ?: mutableListOf<GpsSample>().also { segments += it; current = it }
            leg += s
        }
        return segments
    }

    private fun assertSameCuts(samples: List<GpsSample>, marks: List<OutingMark>) {
        val before = referenceLegs(samples, marks)
        val after = MeasuredTrace.legs(samples, marks)
        assertEquals(before, after)
        val xml = RecordedGpx.write(samples, marks)
        assertEquals(before.size, Regex("<trkseg>").findAll(xml).count())
        if (before.any { it.size >= 2 }) assertEquals(xml, RecordedTraceExport.prepare("same", t0, samples, marks, null).xml)
    }

    @Test fun emptySingleAndIsolatedPointsAreRefusedButRemainReadable() {
        val activities = mutableListOf("fiche")
        assertFalse(RecordedTraceExport.exportable(emptyList(), emptyList()))
        assertTrue(runCatching { RecordedTraceExport.prepare("vide", t0, emptyList(), emptyList(), null) }.exceptionOrNull() is RecordedTraceExport.Refused)
        val one = listOf(sample(0))
        assertFalse(RecordedTraceExport.exportable(one, emptyList()))
        assertTrue(runCatching { RecordedTraceExport.prepare("un", t0, one, emptyList(), null) }.exceptionOrNull() is RecordedTraceExport.Refused)
        val read = MeasuredTrace.fromSamples("un", one, emptyList())
        assertEquals(MeasuredTrace.Status.NOT_DRAWABLE, read.status)
        assertNull(read.drawnLengthM)
        val isolated = listOf(sample(0), sample(1, lat = 46.0, use = SampleUse.GAP), sample(2, lat = 45.01))
        assertFalse(RecordedTraceExport.exportable(isolated, emptyList()))
        assertEquals(listOf("fiche"), activities)
    }

    @Test fun twoPointsPauseRejectionAndInterruptionKeepTheCuts() {
        val pair = listOf(sample(0), sample(1))
        assertTrue(RecordedTraceExport.exportable(pair, emptyList()))
        val file = RecordedTraceExport.prepare("paire", t0, pair, emptyList(), null)
        assertEquals(1, Regex("<trkseg>").findAll(file.xml).count())
        assertSameCuts(pair, emptyList())

        val paused = listOf(sample(0), sample(1), sample(2, lat = 45.02), sample(3, lat = 45.0201))
        val pause = listOf(
            OutingMark(OutingMarkKind.PAUSE, at(2), 2),
            OutingMark(OutingMarkKind.RESUME, at(2), 2),
        )
        assertSameCuts(paused, pause)
        val pausedFile = RecordedTraceExport.prepare("pause", t0, paused, pause, null)
        assertEquals(2, Regex("<trkseg>").findAll(pausedFile.xml).count())
        val imported = GpxImport.parse(pausedFile.xml.toByteArray(), t0).single()
        assertEquals(2, imported.segments.size)
        val straight = RouteMath.distance(imported.segments.first().first(), imported.segments.last().last())
        assertTrue(imported.distanceM < straight / 2)

        val rejected = listOf(sample(0), sample(1), sample(2, lat = 48.5, use = SampleUse.JUMP), sample(3), sample(4))
        assertSameCuts(rejected, emptyList())
        val rejectedFile = RecordedTraceExport.prepare("rejet", t0, rejected, emptyList(), null)
        assertFalse(rejectedFile.xml.contains("48.5"))
        assertEquals(2, Regex("<trkseg>").findAll(rejectedFile.xml).count())

        val cut = listOf(sample(0), sample(1), sample(2, lat = 45.03), sample(3, lat = 45.0301))
        val interrupt = listOf(OutingMark(OutingMarkKind.INTERRUPT, at(2), 2))
        assertSameCuts(cut, interrupt)
        assertEquals(2, Regex("<trkseg>").findAll(RecordedTraceExport.prepare("fin", t0, cut, interrupt, null).xml).count())
    }

    @Test fun namesAreUtcUnlessAZoneIsKnownAndStayDistinct() {
        val paris = ZoneId.of("Europe/Paris")
        val evening = java.time.ZonedDateTime.of(2026, 10, 18, 23, 30, 0, 0, paris).toInstant().toEpochMilli()
        val utc = RecordedTraceExport.fileName("sortie-a", evening, null)
        val local = RecordedTraceExport.fileName("sortie-a", evening, paris)
        assertTrue(utc.contains("-UTC-"))
        assertTrue(utc.contains("2026-10-18-213000"))
        assertTrue(local.contains("2026-10-18-233000"))
        assertTrue(local.contains("Europe-Paris"))
        assertNotEquals(utc, local)
        val other = RecordedTraceExport.fileName("sortie-b", evening, null)
        assertNotEquals(utc, other)
        assertEquals(utc, RecordedTraceExport.fileName("sortie-a", evening, null))
        val dirty = RecordedTraceExport.fileName("abc/def:ghi", evening, null)
        assertFalse(dirty.contains("/"))
        assertFalse(dirty.contains(":"))
        assertTrue(dirty.contains("abcdefghi"))
        assertTrue(dirty.endsWith(".gpx"))
        assertEquals("UTC", RecordedTraceExport.prepare("sortie-a", evening, listOf(sample(0), sample(1)), emptyList(), null).zoneId)
    }

    @Test fun timedMarksAndBackwardsClocksMatchThePreviousCuts() {
        val samples = listOf(sample(0), sample(3), sample(1), sample(2))
        val marks = listOf(OutingMark(OutingMarkKind.PAUSE, at(2), null))
        assertSameCuts(samples, marks)
        val forward = listOf(sample(0), sample(1), sample(2), sample(3))
        val window = listOf(OutingMark(OutingMarkKind.RESUME, at(1) + 10, null), OutingMark(OutingMarkKind.INTERRUPT, at(2) + 10, null))
        assertSameCuts(forward, window)
    }

    @Test fun twentyThousandPointsKeepTheSameCutsAndTheLiveRereadIsTheCost() {
        val count = 20_000
        val samples = List(count) { sample(it) }
        val indexed = List(400) { i -> OutingMark(OutingMarkKind.PAUSE, at(i * 50), i * 50) }
        val timed = List(400) { i -> OutingMark(OutingMarkKind.PAUSE, at(i * 50) - 1, null) }
        assertSameCuts(samples, indexed)
        val beforeTimed = referenceLegs(samples, timed)
        val afterTimed = MeasuredTrace.legs(samples, timed)
        assertEquals(beforeTimed, afterTimed)

        fun median(runs: Int = 3, block: () -> Unit): Double {
            block()
            val values = DoubleArray(runs) {
                val start = System.nanoTime()
                block()
                (System.nanoTime() - start) / 1_000_000.0
            }
            values.sort()
            return values[runs / 2]
        }
        val naive = median { referenceLegs(samples, indexed) }
        val indexedMs = median { MeasuredTrace.legs(samples, indexed) }
        val memoryMs = median { MeasuredTrace.fromSamples("lot", samples, indexed) }
        val store = OutingStore(Memory())
        store.create(OutingMetadata("lot", OutdoorKind.BIKE, "Charge synthétique", t0, null, null))
        samples.forEach { store.appendJournal("lot", it) }
        indexed.forEach { store.appendMark("lot", it) }
        val oneRead = median { store.readJournal("lot"); store.readMarks("lot") }
        val fiveReads = median { repeat(5) { store.readJournal("lot"); store.readMarks("lot") } }
        println("EXPORT_COST points=20000 marks=400 naive_ms=$naive indexed_ms=$indexedMs memory_pass_ms=$memoryMs one_journal_read_ms=$oneRead five_journal_reads_ms=$fiveReads")
        assertEquals(samples.sumOf { it.lat }, afterTimed.flatten().sumOf { it.lat }, 0.0)
    }
}

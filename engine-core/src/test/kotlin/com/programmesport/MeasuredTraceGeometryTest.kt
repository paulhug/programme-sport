package com.programmesport

import com.programmesport.outing.*
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasuredTraceGeometryTest {
    private fun sample(index: Int, use: SampleUse = SampleUse.ACCEPTED) =
        GpsSample(45.0 + index * 0.0001, 6.0, 1000L * index, 4.0, null, use)

    @Test fun pausesAndGapsProduceTheSameCutsForCanvasGeoJsonAndRecordedGpx() {
        val samples = listOf(sample(0), sample(1), sample(10), sample(11), sample(12, SampleUse.GAP), sample(20), sample(21))
        val marks = listOf(OutingMark(OutingMarkKind.PAUSE, 1500, 2), OutingMark(OutingMarkKind.RESUME, 9000, 2))
        val reading = MeasuredTrace.fromSamples("synthetic", samples, marks)
        assertEquals(3, reading.segments.size)
        assertEquals(1, reading.excluded)
        assertEquals(3, Regex("<trkseg>").findAll(RecordedGpx.write(samples, marks)).count())
        val json = Json.parseToJsonElement(MeasuredTrace.geoJson(reading.segments)).jsonObject["features"]!!.jsonArray
        assertEquals(3, json.size)
        assertEquals(listOf(MeasuredTrace.Pen.MOVE, MeasuredTrace.Pen.LINE, MeasuredTrace.Pen.MOVE, MeasuredTrace.Pen.LINE,
            MeasuredTrace.Pen.MOVE, MeasuredTrace.Pen.LINE), MeasuredTrace.strokes(reading.segments).map { it.pen })
        assertTrue(reading.drawnLengthM!! < 100)
    }

    @Test fun isolatedPositionsHaveAnchorsButNoInventedLineOrLength() {
        val reading = MeasuredTrace.fromSamples("synthetic", listOf(sample(0), sample(1, SampleUse.GAP), sample(10)), emptyList())
        assertEquals(MeasuredTrace.Status.NOT_DRAWABLE, reading.status)
        assertEquals(2, reading.anchors.size)
        assertNull(reading.drawnLengthM)
        assertTrue(reading.segments.isEmpty())
        assertFalse(MeasuredTrace.anchorJson(reading.anchors).contains("LineString"))
    }

    @Test fun drawingAndReadingDoNotChangeTheSampleTimesOrConflateAvailabilityAndAnEmptyTrace() {
        val samples = listOf(sample(0), sample(1))
        val before = samples.toList()
        val reading = MeasuredTrace.fromSamples("synthetic", samples, emptyList())
        assertEquals(before, samples)
        assertEquals(0L, reading.firstTimeMs)
        assertEquals(1000L, reading.lastTimeMs)
        assertEquals(MeasuredTrace.Status.UNAVAILABLE, MeasuredTrace.unavailable("absent").status)
        assertEquals(MeasuredTrace.Status.UNREADABLE, MeasuredTrace.unreadable("illisible").status)
        assertEquals(MeasuredTrace.Status.NOT_DRAWABLE, MeasuredTrace.fromSamples("vide", emptyList(), emptyList()).status)
    }
}

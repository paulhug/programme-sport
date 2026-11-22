package com.programmesport

import com.programmesport.outing.*
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Géométrie synthétique nommée comme telle. Les coupures viennent du journal, pas d'un second GPS. */
class MeasuredTraceTest {
    private class Memory : OutingPersistence {
        val data = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { data.getOrPut(id) { mutableListOf() }.add(line) }
        override fun lines(id: String) = data[id]?.toList().orEmpty()
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
        override fun importAbsent(id: String, lines: List<String>) {
            check(data[id] == null)
            data[id] = lines.toMutableList()
        }
    }

    private val t = 1_800_000_000_000L
    private fun at(seconds: Int) = Instant.ofEpochMilli(t + seconds * 1000L)
    private fun store(): Pair<OutingStore, Memory> {
        val memory = Memory()
        return OutingStore(memory) to memory
    }
    private fun walk(store: OutingStore): OutdoorUse.Session {
        store.create(OutingMetadata("real", OutdoorKind.WALK, "Marche réelle", t, 15_000.0, "planned"))
        return OutdoorUse.Session("real", OutdoorKind.WALK, 15_000.0, store).also { it.start(at(0)) }
    }
    private fun point(session: OutdoorUse.Session, seconds: Int, lat: Double, accuracy: Double? = 4.0) =
        session.accept(lat, 6.0, at(seconds), accuracy, null)

    private fun features(json: String) =
        Json.parseToJsonElement(json).jsonObject.getValue("features").jsonArray

    @Test fun pauseGapAndInterruptionStayOpenAndMatchTheRecordedGpxCuts() {
        val (store, memory) = store()
        val session = walk(store)
        point(session, 0, 45.0)
        point(session, 10, 45.0001)
        session.pause(at(11))
        session.resume(at(100))
        point(session, 101, 45.01)
        point(session, 111, 45.0101)
        session.stop(at(112))
        val before = memory.lines("real").size
        val reading = MeasuredTrace.read(store, "real")
        assertEquals(before, memory.lines("real").size)
        assertEquals(MeasuredTrace.Status.DRAWN, reading.status)
        assertEquals("real", reading.outingId)
        assertEquals(2, reading.segments.size)
        assertEquals(2, reading.segments[0].size)
        assertEquals(2, reading.segments[1].size)
        val xml = RecordedGpx.write(store.readJournal("real"), store.readMarks("real"))
        assertEquals(reading.segments.size, Regex("<trkseg>").findAll(xml).count())
        val straight = RouteMath.distance(reading.segments.first().first(), reading.segments.last().last())
        assertTrue(reading.drawnLengthM!! < straight / 2)
        assertTrue(reading.drawnLengthM in 20.0..30.0)
    }

    @Test fun aGpsGapDoesNotBecomeALineAndRejectedPointsStayOut() {
        val (store, _) = store()
        val session = walk(store)
        point(session, 0, 45.0)
        point(session, 10, 45.0001)
        assertEquals(SampleUse.GAP, point(session, 60, 45.01).use)
        point(session, 70, 45.02)
        point(session, 80, 45.0201)
        assertEquals(SampleUse.JUMP, point(session, 82, 46.0).use)
        assertEquals(SampleUse.LOW_ACCURACY, point(session, 90, 45.0202, 100.0).use)
        point(session, 100, 45.0203)
        point(session, 110, 45.0204)
        session.stop(at(111))
        val reading = MeasuredTrace.read(store, "real")
        assertEquals(3, reading.segments.size)
        assertEquals(3, reading.excluded)
        val bridge = RouteMath.distance(reading.segments[0].last(), reading.segments[1].first())
        assertTrue(bridge > reading.drawnLengthM!! / 2)
        val json = features(MeasuredTrace.geoJson(reading.segments))
        assertEquals(3, json.size)
        json.forEach { feature ->
            assertEquals("LineString", feature.jsonObject.getValue("geometry").jsonObject.getValue("type").jsonPrimitive.content)
            assertEquals(2, feature.jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray.size)
        }
        val strokes = MeasuredTrace.strokes(reading.segments)
        assertEquals(listOf(MeasuredTrace.Pen.MOVE, MeasuredTrace.Pen.LINE, MeasuredTrace.Pen.MOVE, MeasuredTrace.Pen.LINE, MeasuredTrace.Pen.MOVE, MeasuredTrace.Pen.LINE), strokes.map { it.pen })
        assertEquals(reading.segments[1].first().lat, strokes[2].lat, 0.0)
        assertNotEquals(reading.segments[0].last().lat, strokes[2].lat, 0.0)
    }

    @Test fun emptyAndSinglePointAreNotDrawableAndHaveNoInventedLength() {
        val (emptyStore, _) = store()
        emptyStore.create(OutingMetadata("empty", OutdoorKind.RUN, "Vide", t, null, null))
        emptyStore.appendMark("empty", OutingMark(OutingMarkKind.START, t))
        emptyStore.appendMark("empty", OutingMark(OutingMarkKind.STOP, t + 1000))
        val none = MeasuredTrace.read(emptyStore, "empty")
        assertEquals(MeasuredTrace.Status.NOT_DRAWABLE, none.status)
        assertNull(none.drawnLengthM)
        assertTrue(none.segments.isEmpty())
        assertEquals("Trace non dessinable : aucune position retenue.", none.noticeFr)
        assertEquals(0, features(MeasuredTrace.geoJson(none.segments)).size)

        val (oneStore, _) = store()
        oneStore.create(OutingMetadata("one", OutdoorKind.RUN, "Un point", t, null, null))
        oneStore.appendMark("one", OutingMark(OutingMarkKind.START, t))
        oneStore.appendJournal("one", GpsSample(45.0, 6.0, t, 4.0, null, SampleUse.ACCEPTED))
        oneStore.appendMark("one", OutingMark(OutingMarkKind.STOP, t + 1000))
        val one = MeasuredTrace.read(oneStore, "one")
        assertEquals(MeasuredTrace.Status.NOT_DRAWABLE, one.status)
        assertNull(one.drawnLengthM)
        assertEquals(1, one.anchors.size)
        assertEquals("Trace non dessinable : une seule position retenue.", one.noticeFr)
        val anchor = features(MeasuredTrace.anchorJson(one.anchors)).single()
        assertEquals("Point", anchor.jsonObject.getValue("geometry").jsonObject.getValue("type").jsonPrimitive.content)
        assertEquals(0, features(MeasuredTrace.geoJson(one.segments)).size)
    }

    @Test fun invalidSamplesAndAManualInterruptionDoNotBridgeTheHole() {
        val (store, _) = store()
        store.create(OutingMetadata("cut", OutdoorKind.TRAIL, "Coupure", t, null, null))
        store.appendMark("cut", OutingMark(OutingMarkKind.START, t))
        store.appendJournal("cut", GpsSample(45.0, 6.0, t, 4.0, 1000.0, SampleUse.ACCEPTED))
        store.appendJournal("cut", GpsSample(45.0001, 6.0, t + 10_000, 4.0, 1001.0, SampleUse.ACCEPTED))
        store.appendJournal("cut", GpsSample(91.0, 6.0, t + 11_000, 4.0, null, SampleUse.INVALID))
        store.appendMark("cut", OutingMark(OutingMarkKind.INTERRUPT, t + 12_000))
        store.appendJournal("cut", GpsSample(45.01, 6.0, t + 20_000, 4.0, null, SampleUse.ACCEPTED))
        store.appendJournal("cut", GpsSample(45.0101, 6.0, t + 30_000, 4.0, null, SampleUse.STILL))
        store.appendMark("cut", OutingMark(OutingMarkKind.STOP, t + 31_000))
        val reading = MeasuredTrace.read(store, "cut")
        assertEquals(2, reading.segments.size)
        assertEquals(1, reading.excluded)
        assertEquals(1000.0, reading.segments[0][0].elevation!!, 0.0)
        val xml = RecordedGpx.write(store.readJournal("cut"), store.readMarks("cut"))
        assertEquals(2, Regex("<trkseg>").findAll(xml).count())
        assertFalse(xml.contains("91.00000000"))
    }

    @Test fun removedJournalKeepsTheTraceAndAMissingArchiveDoesNotInventAnActivity() {
        val (store, _) = store()
        val session = walk(store)
        point(session, 0, 45.0)
        point(session, 10, 45.0001)
        session.stop(at(11))
        val activities = mutableListOf("outdoor:real")
        activities.removeAt(0)
        val kept = MeasuredTrace.read(store, "real")
        assertEquals(MeasuredTrace.Status.DRAWN, kept.status)
        assertTrue(activities.isEmpty())
        assertEquals(1, store.ids().size)

        val (elsewhere, _) = store()
        val before = elsewhere.ids().size
        val missing = MeasuredTrace.read(elsewhere, "real")
        assertEquals(MeasuredTrace.Status.UNAVAILABLE, missing.status)
        assertEquals("trace indisponible sur cet appareil", missing.noticeFr)
        assertNull(missing.drawnLengthM)
        assertEquals(before, elsewhere.ids().size)
    }

    @Test fun restoringATraceReopensTheSameGeometryAndDoesNotCreateASecondOuting() {
        val (source, _) = store()
        val session = walk(source)
        point(session, 0, 45.0)
        point(session, 10, 45.0001)
        session.pause(at(11))
        session.resume(at(40))
        point(session, 41, 45.001)
        point(session, 51, 45.0011)
        session.stop(at(52))
        val original = MeasuredTrace.read(source, "real")
        val (dest, _) = store()
        val activities = mutableListOf("fiche-existante")
        assertTrue(dest.restorePortable("real", source.portableFrames("real")))
        assertFalse(dest.restorePortable("real", source.portableFrames("real")))
        val restored = MeasuredTrace.read(dest, "real")
        assertEquals(original.segments, restored.segments)
        assertEquals(original.drawnLengthM!!, restored.drawnLengthM!!, 0.001)
        assertEquals(listOf("fiche-existante"), activities)
        assertEquals(listOf("real"), dest.ids())
    }

    @Test fun aCorruptJournalIsUnreadableAndLeftUntouched() {
        val (store, memory) = store()
        store.create(OutingMetadata("bad", OutdoorKind.BIKE, "Illisible", t, null, null))
        memory.append("bad", "{")
        val before = memory.lines("bad")
        val reading = MeasuredTrace.read(store, "bad")
        assertEquals(MeasuredTrace.Status.UNREADABLE, reading.status)
        assertEquals(before, memory.lines("bad"))
        assertTrue(reading.segments.isEmpty())
        assertNull(reading.drawnLengthM)
    }

    @Test fun epochTimesDoNotMoveWhenTheZoneChanges() {
        val paris = java.time.ZonedDateTime.of(2026, 10, 18, 23, 30, 0, 0, ZoneId.of("Europe/Paris"))
        val start = paris.toInstant().toEpochMilli()
        val (store, _) = store()
        store.create(OutingMetadata("night", OutdoorKind.WALK, "Nuit", start, null, null))
        store.appendMark("night", OutingMark(OutingMarkKind.START, start))
        store.appendJournal("night", GpsSample(45.0, 6.0, start, 4.0, null, SampleUse.ACCEPTED))
        store.appendJournal("night", GpsSample(45.0001, 6.0, start + 10_000, 4.0, null, SampleUse.ACCEPTED))
        store.appendMark("night", OutingMark(OutingMarkKind.STOP, start + 11_000))
        val reading = MeasuredTrace.read(store, "night")
        val first = requireNotNull(reading.firstTimeMs)
        assertEquals(start, first)
        assertEquals(18, paris.dayOfMonth)
        assertEquals(21, paris.toInstant().atZone(ZoneOffset.UTC).hour)
        assertEquals(18, Instant.ofEpochMilli(first).atZone(ZoneId.of("Europe/Paris")).dayOfMonth)
        assertEquals(first, Instant.ofEpochMilli(first).atZone(ZoneOffset.UTC).toInstant().toEpochMilli())
    }

    @Test fun mapLibreAndFallbackReceiveTheSameBreaks() {
        val a = GeoPoint(45.0, 6.0)
        val b = GeoPoint(45.0001, 6.0)
        val c = GeoPoint(45.02, 6.02)
        val d = GeoPoint(45.0201, 6.02)
        val segments = listOf(listOf(a, b), listOf(c, d))
        val lines = features(MeasuredTrace.geoJson(segments))
        val strokes = MeasuredTrace.strokes(segments)
        assertEquals(2, lines.size)
        lines.forEachIndexed { index, feature ->
            val coordinates = feature.jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray
            val segment = segments[index]
            assertEquals(segment.size, coordinates.size)
            segment.forEachIndexed { i, point ->
                assertEquals(point.lon, coordinates[i].jsonArray[0].jsonPrimitive.double, 0.0)
                assertEquals(point.lat, coordinates[i].jsonArray[1].jsonPrimitive.double, 0.0)
                val stroke = strokes[index * 2 + i]
                assertEquals(if (i == 0) MeasuredTrace.Pen.MOVE else MeasuredTrace.Pen.LINE, stroke.pen)
                assertEquals(point.lat, stroke.lat, 0.0)
                assertEquals(point.lon, stroke.lon, 0.0)
            }
        }
        assertFalse(lines[0].jsonObject.toString().contains("45.02"))
    }
    @Test fun cancellableEncodersKeepTheExactLegacyGeoJsonBytesAndAllSegmentCuts() {
        fun legacyFeature(kind: String, coordinates: JsonArray) = JsonObject(mapOf(
            "type" to JsonPrimitive("Feature"),
            "properties" to JsonObject(mapOf("layer" to JsonPrimitive(MeasuredTrace.MAP_SOURCE))),
            "geometry" to JsonObject(mapOf("type" to JsonPrimitive(kind),"coordinates" to coordinates))))
        fun legacyCollection(features: List<JsonObject>) = JsonObject(mapOf(
            "type" to JsonPrimitive("FeatureCollection"),"features" to JsonArray(features))).toString()
        val first=listOf(GeoPoint(-0.0,1.23456789e-7),GeoPoint(45.0000000001,-122.123456789))
        val second=listOf(GeoPoint(48.123456789,2.3),GeoPoint(48.2,2.300000001))
        val segments=listOf(emptyList(),first,listOf(GeoPoint(46.0,6.0)),second)
        val expected=legacyCollection(listOf(first,second).map { segment -> legacyFeature("LineString",
            JsonArray(segment.map { JsonArray(listOf(JsonPrimitive(it.lon),JsonPrimitive(it.lat))) })) })
        assertEquals(expected,MeasuredTrace.geoJson(segments))
        var checks=0
        assertEquals(expected,MeasuredTrace.geoJson(segments) { checks++ })
        assertTrue(checks>=segments.size+segments.sumOf { it.size })
        val anchors=first+GeoPoint(Double.NaN,5.0)+second
        val expectedAnchors=legacyCollection(anchors.filter { it.valid() }.map {
            legacyFeature("Point",JsonArray(listOf(JsonPrimitive(it.lon),JsonPrimitive(it.lat)))) })
        assertEquals(expectedAnchors,MeasuredTrace.anchorJson(anchors))
        assertEquals(expectedAnchors,MeasuredTrace.anchorJson(anchors) {})
        assertEquals(legacyCollection(emptyList()),MeasuredTrace.geoJson(emptyList()))
        assertEquals(legacyCollection(emptyList()),MeasuredTrace.anchorJson(emptyList()))
    }

    @Test fun aCancelledDenseTraceStopsInsideEncodingWithoutReturningAPartialOrChangingTheSource() {
        val dense=List(20000) { GeoPoint(45.0+it*0.000001,6.0+it*0.000001) }
        val before=dense.toList()
        for(anchor in listOf(false,true)) {
            val stop=java.util.concurrent.CancellationException("Synthetic renderer cancellation")
            var checks=0
            val thrown=assertThrows(java.util.concurrent.CancellationException::class.java) {
                val checkpoint={ if(++checks==123) throw stop }
                if(anchor) MeasuredTrace.anchorJson(dense,checkpoint) else MeasuredTrace.geoJson(listOf(dense),checkpoint)
            }
            assertSame(stop,thrown)
            assertEquals(123,checks)
            assertTrue(checks<dense.size)
            assertEquals(before,dense)
        }
    }

}

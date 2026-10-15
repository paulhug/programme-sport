package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthCoverageStoreTest {
    @Test fun confirmedMetadataCanBeReadWithCorruptRawChunksAndOnlyActualStartDatesArePresent() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            val sourceTime = Instant.parse("2024-03-12T10:00:00Z")
            val samsung = EpisodeFixtures.record(1, "ExerciseType").copy(time = MeasureTime(sourceTime.toString(), sourceTime.plusSeconds(86400 * 12).toString()), importedAt = "2026-10-07T00:00:00Z")
            val hc = EpisodeFixtures.record(2, "HeartRateRecord").copy(key = RecordKey("health_connect", "HeartRateRecord", "HC-test"), time = MeasureTime("2024-03-14T10:00:00Z"))
            val run = EpisodeFixtures.put(data, listOf(samsung, hc))
            data.confirm(run.id, true)
            EpisodeFixtures.put(data, listOf(EpisodeFixtures.record(3).copy(time = MeasureTime("2024-03-20T10:00:00Z")))) // unconfirmed
            db.helper.writableDatabase.execSQL("UPDATE chunks SET body=X'00'")
            val result = data.coverageWindow(LocalDate.parse("2024-03-01"), LocalDate.parse("2024-03-31"), ZoneOffset.UTC)
            assertFalse(result.limited)
            val direct = result.channels.single { it.source == HealthImportSource.SAMSUNG_DIRECT }
            assertEquals(1, direct.records)
            assertEquals(listOf(LocalDate.parse("2024-03-12")), direct.days.map { it.day })
            assertEquals(sourceTime, direct.archiveFrom)
            assertEquals(sourceTime.plusSeconds(86400 * 12), direct.archiveUntil)
            assertEquals(direct.archiveFrom!! to direct.archiveUntil!!, data.sourceBounds(HealthImportSource.SAMSUNG_DIRECT))
            assertTrue(data.sourceBounds(HealthImportSource.HEALTH_CONNECT)!!.second.isBefore(direct.archiveUntil))
            assertEquals(1, result.channels.single { it.source == HealthImportSource.HEALTH_CONNECT }.records)
        } finally { db.helper.close() }
    }

    @Test fun producerCoverageUsesCurrentIndexedProvenanceWithoutReadingRawPagesOrInventingAnUnknownProducer() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            val applications = listOf("com.sec.android.app.shealth", "com.strava", null)
            val hc = applications.mapIndexed { index, application ->
                EpisodeFixtures.record(index, "HeartRateRecord").copy(key=RecordKey("health_connect", "HeartRateRecord", "HC-$index"),
                    time=MeasureTime("2024-03-${12+index}T10:00:00Z"),provenance=EpisodeFixtures.record(index).provenance.copy(application=application))
            }
            val direct = EpisodeFixtures.record(20).copy(time=MeasureTime("2024-03-12T10:00:00Z"),provenance=hc.first().provenance)
            val run = EpisodeFixtures.put(data, hc + direct)
            data.confirm(run.id, true)
            db.helper.writableDatabase.execSQL("UPDATE chunks SET body=X'00'")
            val result = data.coverageWindow(LocalDate.parse("2024-03-01"), LocalDate.parse("2024-03-31"), ZoneOffset.UTC)
            val channel = result.channels.single { it.source == HealthImportSource.HEALTH_CONNECT }
            assertTrue(channel.producerCoverageComplete)
            assertEquals(3, channel.records)
            assertEquals(applications.toSet(), channel.producers.map { it.application }.toSet())
            assertTrue(channel.producers.all { it.records == 1 })
            assertEquals(LocalDate.parse("2024-03-14"), channel.producers.single { it.application == null }.days.single().day)
            assertNull(data.indexCoveragePage(Instant.parse("2024-03-01T00:00:00Z"),Instant.parse("2024-04-01T00:00:00Z"))) // warm, no corrupt JSON decode
            assertEquals(1, result.channels.single { it.source == HealthImportSource.SAMSUNG_DIRECT }.records)
        } finally { db.helper.close() }
    }

    @Test fun producerConflictsStayArchivedAndTheCurrentRevisionCacheRebuildsWithoutChangingSources() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            val raw = EpisodeFixtures.record(1, "HeartRateRecord").copy(key=RecordKey("health_connect","HeartRateRecord","HC-changing"),
                time=MeasureTime("2024-03-12T10:00:00Z"),provenance=EpisodeFixtures.record(1).provenance.copy(application="com.sec.android.app.shealth"))
            data.confirm(EpisodeFixtures.put(data,listOf(raw)).id,true)
            val changedProducer = raw.copy(provenance=raw.provenance.copy(application="com.strava",modifiedAt=EpisodeFixtures.t.plusSeconds(60).toString()))
            val conflict = EpisodeFixtures.put(data,listOf(changedProducer))
            assertEquals(1,data.confirm(conflict.id,true).conflicts) // source identity cannot be replaced by a newer timestamp
            assertEquals(changedProducer,data.pendingPage(conflict.id,0).upserts.single())
            val updated = raw.copy(fields=buildJsonObject { put("HEART_RATE",buildJsonObject { put("unit","bpm");put("value",125) }) },
                provenance=raw.provenance.copy(modifiedAt=EpisodeFixtures.t.plusSeconds(120).toString()))
            val run = EpisodeFixtures.put(data,listOf(updated));assertEquals(1,data.confirm(run.id,true).updates)
            val bytes = ArchiveCodec.encode(data.pendingPage(run.id,0))
            val from = LocalDate.parse("2024-03-01");val through = LocalDate.parse("2024-03-31")
            val currentProducer=data.coverageWindow(from,through,ZoneOffset.UTC).channels.single { it.source == HealthImportSource.HEALTH_CONNECT }
            assertEquals("com.sec.android.app.shealth",currentProducer.producers.single().application)
            assertEquals(1,currentProducer.records)
            db.helper.writableDatabase.execSQL("UPDATE coverage_producers SET rule='SYNTHETIC-OLD-RULE'")
            assertFalse(data.coverageWindow(from,through,ZoneOffset.UTC).channels.single { it.source == HealthImportSource.HEALTH_CONNECT }.producerCoverageComplete)
            assertNotNull(data.indexCoveragePage(from.atStartOfDay(ZoneOffset.UTC).toInstant(),through.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()))
            assertTrue(data.coverageWindow(from,through,ZoneOffset.UTC).channels.single { it.source == HealthImportSource.HEALTH_CONNECT }.producerCoverageComplete)
            assertArrayEquals(bytes,ArchiveCodec.encode(data.pendingPage(run.id,0)))
            assertEquals(updated,data.current(from.atStartOfDay(ZoneOffset.UTC).toInstant(),through.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()).records.single().raw)
        } finally { db.helper.close() }
    }

    @Test fun unreadableEarlierPageDoesNotBlockLaterProducerMetadataAndOnlyFailedDerivedRowsAreRetried() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            fun raw(index:Int, day:Int, application:String) = EpisodeFixtures.record(index,"HeartRateRecord").copy(
                key=RecordKey("health_connect","HeartRateRecord","HC-page-$index"),
                time=MeasureTime("2024-03-${day.toString().padStart(2,'0')}T10:00:00Z"),
                provenance=EpisodeFixtures.record(index).provenance.copy(application=application))
            val first=raw(40,12,"com.sec.android.app.shealth")
            val second=raw(41,14,"com.strava")
            val firstRun=EpisodeFixtures.put(data,listOf(first));data.confirm(firstRun.id,true)
            val secondRun=EpisodeFixtures.put(data,listOf(second));data.confirm(secondRun.id,true)
            val secondBytes=ArchiveCodec.encode(data.pendingPage(secondRun.id,0))
            val sql=db.helper.writableDatabase
            val pageId=sql.query("SELECT id FROM pages WHERE runId=?",arrayOf(firstRun.id)).use { c->assertTrue(c.moveToFirst());c.getString(0) }
            val originalChunks=sql.query("SELECT n,body FROM chunks WHERE pageId=? ORDER BY n",arrayOf(pageId)).use { c->
                buildList { while(c.moveToNext())add(c.getInt(0) to c.getBlob(1)) }
            }
            sql.execSQL("UPDATE coverage_producers SET rule='SYNTHETIC-OLD-RULE'")
            sql.execSQL("UPDATE chunks SET body=X'00' WHERE pageId=?",arrayOf(pageId))
            val from=LocalDate.parse("2024-03-01");val through=LocalDate.parse("2024-03-31")
            val begin=from.atStartOfDay(ZoneOffset.UTC).toInstant();val until=through.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()
            assertNull(data.indexCoveragePage(begin,until,byteBudget=1)) // a budget cannot silently overshoot
            assertNotNull(data.indexCoveragePage(begin,until)) // corrupt first page is marked, not repeatedly selected
            assertNotNull(data.indexCoveragePage(begin,until)) // valid second page still progresses
            assertNull(data.indexCoveragePage(begin,until))
            val partial=data.coverageWindow(from,through,ZoneOffset.UTC).channels.single { it.source==HealthImportSource.HEALTH_CONNECT }
            assertEquals(2,partial.records)
            assertEquals(listOf(from.withDayOfMonth(12),from.withDayOfMonth(14)),partial.days.map { it.day })
            assertEquals("com.strava",partial.producers.single().application)
            assertEquals(1,partial.producerRecordsUnclassified)
            assertEquals(1,partial.producerRecordsUnreadable)
            assertFalse(partial.producerCoverageComplete)
            assertArrayEquals(secondBytes,ArchiveCodec.encode(data.pendingPage(secondRun.id,0)))
            data.retryCoverageProblems(begin,until)
            assertNotNull(data.indexCoveragePage(begin,until)) // repeat failure remains bounded to one page
            assertNull(data.indexCoveragePage(begin,until)) // warm second page is untouched
            originalChunks.forEach { (n,body)->sql.execSQL("UPDATE chunks SET body=? WHERE pageId=? AND n=?",arrayOf<Any?>(body,pageId,n)) }
            data.retryCoverageProblems(begin,until)
            assertNotNull(data.indexCoveragePage(begin,until))
            assertNull(data.indexCoveragePage(begin,until))
            val recovered=data.coverageWindow(from,through,ZoneOffset.UTC).channels.single { it.source==HealthImportSource.HEALTH_CONNECT }
            assertTrue(recovered.producerCoverageComplete)
            assertEquals(0,recovered.producerRecordsUnreadable)
            assertEquals(0,recovered.producerRecordsUnclassified)
            assertEquals(setOf("com.sec.android.app.shealth","com.strava"),recovered.producers.map { it.application }.toSet())
            assertEquals(listOf(first,second).associateBy { it.key },data.current(begin,until).records.map { it.raw }.associateBy { it.key })
            assertArrayEquals(secondBytes,ArchiveCodec.encode(data.pendingPage(secondRun.id,0)))
        } finally { db.helper.close() }
    }

    @Test fun aBoundReachedCannotMasqueradeAsAnEmptyDayOrFullTotal() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            data.confirm(EpisodeFixtures.put(data, (1..3).map { EpisodeFixtures.record(it) }).id, true)
            val result = data.coverageWindow(LocalDate.parse("2026-10-01"), LocalDate.parse("2026-10-31"), ZoneOffset.UTC, limit = 2)
            assertTrue(result.limited)
        } finally { db.helper.close() }
    }

    @Test fun dstAndStartBoundariesAreCalendarDatesOfTheChosenZone() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            val records = listOf("2026-02-28T23:30:00Z", "2026-03-28T23:30:00Z", "2026-03-29T01:30:00Z", "2026-03-31T22:30:00Z")
                .mapIndexed { i, at -> EpisodeFixtures.record(i).copy(time = MeasureTime(at)) }
            data.confirm(EpisodeFixtures.put(data, records).id, true)
            val result = data.coverageWindow(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-03-31"), ZoneId.of("Europe/Paris"))
            val channel = result.channels.single { it.source == HealthImportSource.SAMSUNG_DIRECT }
            assertEquals(3, channel.records)
            assertEquals(listOf(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-03-29")), channel.days.map { it.day })
            assertEquals(2, channel.days.last().records)
        } finally { db.helper.close() }
    }
}

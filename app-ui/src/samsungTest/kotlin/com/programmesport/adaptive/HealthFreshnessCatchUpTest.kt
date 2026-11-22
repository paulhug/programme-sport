package com.programmesport.adaptive

import com.programmesport.experience.health.HealthSync
import com.programmesport.experience.health.SourceReadKind
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.SamsungFixtures
import com.programmesport.healtharchive.samsung.SamsungPage
import com.programmesport.healtharchive.samsung.SyntheticSamsungTransport
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * SYNTHÉTIQUE. Le 15 octobre, l’archive confirmée s’arrête au 5. La lecture demandée couvre
 * ce trou. Une mesure source du 10 est conservée telle quelle ; une source vide n’en crée pas ;
 * un aperçu non confirmé ne modifie pas l’archive. Ce n’est pas une validation Galaxy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthFreshnessCatchUpTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.parse("2026-10-15")
    private val october5 = LocalDate.parse("2026-10-05")
    private val anchor = Instant.parse("2026-10-05T07:12:00Z")

    private fun day(text: String) = LocalDate.parse(text).atStartOfDay(zone).toInstant()

    private fun choice(from: LocalDate = HealthSync.catchUpFrom(today, anchor, october5, zone), families: List<String> = listOf("RECORD:HEART_RATE", "TOTAL:STEPS_TOTAL")) =
        SamsungImportChoice(from.toString(), HealthSync.catchUpUntil(today).toString(), zone.id, families)

    /** Le lecteur d’agrégats et de changements n’est pas rejoué ici : leurs fenêtres sont déjà dans les tâches. */
    private fun recordChoice() = choice(families = listOf("RECORD:HEART_RATE"))

    private fun seedOctober5(data: HealthDataStore) {
        val at = day("2026-10-05").plusSeconds(6 * 3600)
        val record = EpisodeFixtures.record(1).copy(time = MeasureTime(at.toString(), at.plusSeconds(60).toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(record)).id, true)
    }

    @Test fun requestedWindowIncludesTheGapAndNotOnlyTheLastThreeDays() {
        val from = HealthSync.catchUpFrom(today, anchor, october5, zone)
        assertEquals(october5, from)
        val plans = choice(from).tasks(anchor).map { SamsungReadPlan.decode(it.spec) }
        assertTrue(plans.any { it.kind == "RECORD:HEART_RATE" && it.from == "2026-10-05" && it.until == "2026-10-16" })
        assertTrue(plans.any { it.kind == "TOTAL:STEPS_TOTAL" && it.from == "2026-10-05" && it.until == "2026-10-16" })
        assertTrue(plans.any { it.kind == "CHANGES:HEART_RATE" && it.from == "2026-10-04" })
        assertTrue(plans.none { it.from == "2026-10-13" })
    }

    @Test fun sourceMeasurementOnOctober10IsKeptAndOctober15IsNotInvented() = runBlocking {
        val db = SyntheticHealthDatabase()
        try {
            seedOctober5(db.data)
            assertTrue(HealthReading2027.readStatus(db.data, today, zone).none { it.kind == SourceReadKind.SOURCE_EMPTY })
            val transport = SyntheticSamsungTransport()
            val measured = Instant.parse("2026-10-10T07:00:00Z")
            transport.records = { SamsungPage(listOf(SamsungFixtures.point("TEST-OCT10", measured)), null) }
            val importer = SamsungDataImport(db.data, transport)
            val run = importer.collect(importer.begin(recordChoice()).id)
            assertEquals(0, db.data.current(day("2026-10-10"), day("2026-10-11")).records.size)
            assertEquals(listOf(SourceReadKind.REVIEW), HealthReading2027.readStatus(db.data, today, zone).map { it.kind })
            assertTrue(run.records > 0)
            assertEquals(1, importer.confirm(run.id).newRecords)
            assertEquals(1, db.data.current(day("2026-10-10"), day("2026-10-11")).records.size)
            assertEquals(0, db.data.current(day("2026-10-15"), day("2026-10-16")).records.size)
            assertEquals(1, db.data.current(day("2026-10-05"), day("2026-10-06")).records.size)
            val last = db.data.sourceBounds(HealthImportSource.SAMSUNG_DIRECT)!!.second.atZone(zone).toLocalDate()
            assertEquals(LocalDate.parse("2026-10-10"), last)
            assertEquals(listOf(SourceReadKind.SOURCE_EMPTY), HealthReading2027.readStatus(db.data, today, zone).map { it.kind })
        } finally { db.helper.close() }
    }

    @Test fun sourceWithNothingAfterOctober5StaysThereAndSaysTheReadWasEmpty() = runBlocking {
        val db = SyntheticHealthDatabase()
        try {
            seedOctober5(db.data)
            val importer = SamsungDataImport(db.data, SyntheticSamsungTransport())
            val run = importer.collect(importer.begin(recordChoice()).id)
            assertEquals(0, run.records)
            assertFalse(run.partial)
            assertTrue(HealthSync.automaticConfirmationAllowed(run.partial))
            assertEquals(0, importer.confirm(run.id).newRecords)
            assertEquals(0, db.data.current(day("2026-10-06"), day("2026-10-16")).records.size)
            assertEquals(LocalDate.parse("2026-10-05"), db.data.sourceBounds(HealthImportSource.SAMSUNG_DIRECT)!!.second.atZone(zone).toLocalDate())
            val status = HealthReading2027.readStatus(db.data, today, zone)
            assertEquals("Samsung Health", status.single().sourceFr)
            assertEquals(SourceReadKind.SOURCE_EMPTY, status.single().kind)
        } finally { db.helper.close() }
    }

    @Test fun samsungThroughOctober15DoesNotFreezeOnAnOlderHealthConnectRecord() = runBlocking {
        val db = SyntheticHealthDatabase()
        try {
            val samsungAt = day("2026-10-15").plusSeconds(7 * 3600)
            val hcAt = day("2026-10-05").plusSeconds(8 * 3600)
            val samsung = EpisodeFixtures.record(1).copy(time = MeasureTime(samsungAt.toString(), samsungAt.plusSeconds(60).toString()))
            val hc = EpisodeFixtures.record(2, "HeartRateRecord").copy(
                key = RecordKey("health_connect", "HeartRateRecord", "HC-OCT5"),
                time = MeasureTime(hcAt.toString(), hcAt.plusSeconds(60).toString()))
            db.data.confirm(EpisodeFixtures.put(db.data, listOf(samsung, hc)).id, true)
            val samsungLast = db.data.sourceBounds(HealthImportSource.SAMSUNG_DIRECT)!!.second
            val hcLast = db.data.sourceBounds(HealthImportSource.HEALTH_CONNECT)!!.second
            assertTrue(samsungLast.isAfter(hcLast))
            assertEquals(samsungLast, db.data.bounds()!!.second)
            assertEquals(LocalDate.parse("2026-10-15"), samsungLast.atZone(zone).toLocalDate())
            assertEquals(LocalDate.parse("2026-10-05"), hcLast.atZone(zone).toLocalDate())
        } finally { db.helper.close() }
    }

    @Test fun healthConnectReadsTheGapAndAPendingRunIsNotConfirmed() = runBlocking {
        val from = HealthSync.catchUpFrom(today, anchor, october5, zone)
        val until = HealthSync.catchUpUntil(today)
        val changesFrom = HealthSync.automaticChangesFrom(LocalDate.parse("2026-03-01"), null, from)
        val choice = HealthConnectImportChoice(from.toString(), until.toString(), zone.id, listOf("DistanceRecord"), true, changesFrom.toString())
        val emptyDb = SyntheticHealthDatabase()
        try {
            val seen = mutableListOf<Pair<Instant, Instant>>()
            val empty = scripted(emptyList()) { a, b -> seen += a to b }
            val importer = HealthConnectDataImport(emptyDb.data, empty)
            val run = importer.collect(importer.begin(choice).id)
            assertEquals(from.atStartOfDay(zone).toInstant(), seen.single().first)
            assertEquals(until.atStartOfDay(zone).toInstant(), seen.single().second)
            assertEquals(0, importer.confirm(run.id).newRecords)
            assertEquals(0, emptyDb.data.current(day("2026-10-05"), day("2026-10-16")).records.size)
        } finally { emptyDb.helper.close() }

        val dataDb = SyntheticHealthDatabase()
        try {
            val measured = Instant.parse("2026-10-10T07:00:00Z")
            val record = RawHealthRecord(
                RecordKey("health_connect", "DistanceRecord", "TEST-OCT10"),
                MeasureTime(measured.toString(), measured.plusSeconds(1800).toString()),
                Provenance("TEST-TECHNOGYM", deviceType = 12, recordingMethod = 1, clientRecordId = "TEST-ORIGIN", clientRecordVersion = 1,
                    modifiedAt = measured.toString(), sdkVersion = "SYNTHETIC"),
                measured.toString(),
                buildJsonObject { putJsonObject("distance") { put("value", 5000); put("unit", "m") } })
            val importer = HealthConnectDataImport(dataDb.data, scripted(listOf(record)) { _, _ -> })
            val pending = importer.begin(choice)
            assertThrows(IllegalStateException::class.java) { runBlocking { importer.begin(choice) } }
            assertEquals(HealthImportStatus.READING, dataDb.data.run(pending.id)!!.status)
            assertEquals(0, dataDb.data.current(day("2026-10-10"), day("2026-10-11")).records.size)
            importer.collect(pending.id)
            assertEquals(0, dataDb.data.current(day("2026-10-10"), day("2026-10-11")).records.size)
            assertEquals(1, importer.confirm(pending.id).newRecords)
            assertEquals(1, dataDb.data.current(day("2026-10-10"), day("2026-10-11")).records.size)
            assertEquals(0, dataDb.data.current(day("2026-10-15"), day("2026-10-16")).records.size)
        } finally { dataDb.helper.close() }
    }

    private fun scripted(records: List<RawHealthRecord>, snapshot: (Instant, Instant) -> Unit) = object : HealthConnectArchiveTransport {
        override suspend fun allowed(type: String) = true
        override suspend fun reserve(type: String) = "TEST-RESERVED"
        override suspend fun snapshot(type: String, from: Instant, until: Instant, cursor: ArchiveCursor): ArchiveBatch {
            snapshot(from, until)
            return ArchiveBatch(cursor, cursor.copy(page = cursor.page + 1, complete = true), records)
        }
        override suspend fun changes(type: String, token: String) =
            HealthConnectSourceChanges(emptyList(), "TEST-TOKEN", false, false)
    }
}

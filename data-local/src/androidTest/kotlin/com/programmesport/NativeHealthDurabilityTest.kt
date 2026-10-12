package com.programmesport

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.healtharchive.*
import java.io.*
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeHealthDurabilityTest {
    private lateinit var h: NativeDurabilityHarness
    private val from = Instant.parse("2020-01-01T00:00:00Z")
    private val until = Instant.parse("2027-01-01T00:00:00Z")
    @Before fun setup() { HealthDataFiles.close(); h = NativeDurabilityHarness(); h.close(); h = NativeDurabilityHarness() }
    @After fun cleanup() { HealthDataFiles.close(); h.close() }
    private fun open() = HealthDataFiles.open(h.context)
    private fun reopen(): HealthDataStore { HealthDataFiles.close(); return open() }
    private fun raw(index: Int, type: String = "WeightRecord") = RawHealthRecord(
        RecordKey("health_connect", type, "SYNTHETIC-native-$index"),
        MeasureTime(Instant.parse("2025-01-01T00:00:00Z").plusSeconds(index*86400L).toString(),
            if(type=="SleepSessionRecord")Instant.parse("2025-01-01T08:00:00Z").plusSeconds(index*86400L).toString() else null, 0, if(type=="SleepSessionRecord")0 else null),
        Provenance("synthetic.native.source", clientRecordVersion=1, sdkVersion="fixture"),
        "2026-10-09T00:00:00Z", buildJsonObject {
            put("marker", "SYNTHETIC_PRIVATE_MARKER")
            if(type=="WeightRecord") putJsonObject("weight") { put("value", 70.123456789+index/100.0); put("unit", "kg") }
            if(type=="RestingHeartRateRecord") putJsonObject("beatsPerMinute") {put("value",55.123456789);put("unit","bpm")}
            if(type=="SleepSessionRecord") put("title", "SYNTHETIC_PRIVATE_MARKER")
        })
    private fun put(data: HealthDataStore, records: List<RawHealthRecord>, deleted: List<RawDeletion> = emptyList()) {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC-native-durability") }
        val run = data.begin(spec, listOf(HealthImportTask("fixture", spec)))
        val cursor = ArchiveCursor("fixture", run.id, null)
        data.append(run.id, "fixture", ArchiveBatch(cursor, cursor.copy(page=1, complete=true), records, deleted, mode=ImportMode.ORDERED_CHANGES, requestContext=spec))
        data.confirm(run.id, true)
    }

    @Test fun rawHistoryCorrectionsIdentitySleepAndIndexesSurviveNativeReopen() {
        var data = open(); val records = (0..199).map {raw(it,if(it==0)"RestingHeartRateRecord" else "WeightRecord")} + raw(200,"SleepSessionRecord")
        h.measure("health_import_201_records") { put(data, records) }
        val initial = data.current(from, until).records
        assertEquals(201, initial.size)
        val weight = initial.first { it.raw.key==records.first().key }
        val correction = HealthCorrection.exclude(HealthEpisodes.points(weight).first())
        data.correct(correction)
        val identity = HealthCorrection(kind=HealthCorrectionKind.DISTINCT_EVENTS, anchors=records.take(2).map { HealthEpisodes.stableId(it.key) })
        data.correct(identity)
        val session = data.fineReadSession()
        data.current(from, until, detailWindow=true, fineReadSession=session)
        HealthDataFiles.close()
        assertThrows(IllegalStateException::class.java) { data.current(from, until, detailWindow=true, fineReadSession=session) }
        h.measure("health_native_reopen_201_records", 3) { data = reopen(); assertEquals(initial, data.current(from, until).records) }
        assertEquals(listOf(correction, identity), data.corrections().history)
        assertEquals(identity, data.corrections().identity(identity.anchors[0], identity.anchors[1]))
        data.prepareDashboardIndex()
        val sleep = data.current(from, until, types=setOf("SleepSessionRecord")).records.single()
        assertEquals(records.last(), sleep.raw)
        assertNotEquals(sleep.raw.time.start, sleep.raw.importedAt)
        assertNull(sleep.raw.fields["stages"])
        while(data.indexBrowsePage()) { /* fixture has one source page; rebuild the actual SQL projection */ }
        val compact=data.overviewRecords(from,until,types=setOf("SleepSessionRecord")).records.single()
        val summary=HealthSleepSummaries.source(compact)
        assertEquals(HealthSleepSummaries.derive(sleep.raw),summary)
        assertEquals(SleepPhaseReadState.ABSENT,summary.state)
        assertNull(summary.coveredSeconds)
        assertEquals(0,java.math.BigDecimal("28800").compareTo(java.math.BigDecimal(summary.windowSeconds)))
        data=reopen()
        assertEquals(summary,HealthSleepSummaries.source(data.overviewRecords(from,until,types=setOf("SleepSessionRecord")).records.single()))
        val revision = records[0].copy(provenance=records[0].provenance.copy(clientRecordVersion=2, modifiedAt="2026-10-10T00:00:00Z"), importedAt="2026-10-11T00:00:00Z", fields=JsonObject(records[0].fields+("revision" to JsonPrimitive(2))))
        put(data, listOf(revision), listOf(RawDeletion(records[1].key, "2026-10-12T00:00:00Z", "2026-10-10T00:00:00Z")))
        data = reopen(); val expected = data.current(from, until).records
        assertEquals(200, expected.size); assertEquals(2, data.history(records[0].key).size)
        assertFalse(expected.any { it.raw.key==records[1].key })
        put(data, records.take(2)) // stale upsert cannot defeat newer version or source tombstone
        assertEquals(expected, reopen().current(from, until).records)
        h.assertEncrypted(File(h.context.noBackupFilesDir, "health-data-v1.db")); h.assertNoPlaintextFiles()
    }

    @Test fun pendingImportCursorSurvivesReopenWithoutPromotingUnconfirmedFacts() {
        val data = open(); val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC-pending") }
        val run = data.begin(spec, listOf(HealthImportTask("fixture", spec)))
        val cursor = ArchiveCursor("fixture", run.id, null)
        val batch = ArchiveBatch(cursor, cursor.copy(page=1, complete=true), listOf(raw(1)), mode=ImportMode.ORDERED_CHANGES, requestContext=spec)
        data.append(run.id, "fixture", batch)
        val fresh = reopen(); assertTrue(fresh.current(from, until).records.isEmpty())
        assertEquals(batch, fresh.pendingPage(run.id, 0))
        fresh.confirm(run.id, true)
        assertEquals(listOf(raw(1)), reopen().current(from, until).records.map { it.raw })
    }

    @Test fun portableRestoreIsAtomicAgainstCancellationTamperAndRetryThenSurvivesReopen() {
        var data = open(); put(data, listOf(raw(1), raw(2)))
        val expected = data.current(from, until).records
        val password = "SYNTHETIC native portable passphrase".toCharArray()
        val spool = File(h.context.noBackupFilesDir, "native-portable-spool")
        val encrypted = ByteArrayOutputStream()
        try {
            HealthPortableStore.export(data, encrypted, spool, password)
            assertFalse(spool.exists()); data.clear(true); data = reopen()
            var cancelledAfterInsert = false
            assertThrows(java.util.concurrent.CancellationException::class.java) {
                HealthPortableStore.restore(data, ByteArrayInputStream(encrypted.toByteArray()), password, true) {
                    val rows=data.portableTransaction(true) { db -> db.query("SELECT count(*) FROM revisions").use {it.moveToFirst();it.getInt(0)} }
                    if(rows>0) { cancelledAfterInsert=true;throw java.util.concurrent.CancellationException("SYNTHETIC interruption after native writes") }
                }
            }
            assertTrue(cancelledAfterInsert)
            data = reopen(); assertTrue(data.current(from, until).records.isEmpty()); assertNull(HealthPortableStore.lastRestore(data))
            for (bad in listOf(encrypted.toByteArray().copyOf(encrypted.size()/2), encrypted.toByteArray().also { it[it.lastIndex]=(it.last().toInt() xor 1).toByte() })) {
                assertThrows(Exception::class.java) { HealthPortableStore.restore(data, ByteArrayInputStream(bad), password, true) }
                assertTrue(reopen().current(from, until).records.isEmpty()); data = open()
            }
            assertThrows(Exception::class.java) { HealthPortableStore.restore(data, ByteArrayInputStream(encrypted.toByteArray()), "SYNTHETIC wrong secret".toCharArray(), true) }
            h.measure("health_encrypted_portable_restore") { HealthPortableStore.restore(data, ByteArrayInputStream(encrypted.toByteArray()), password, true) }
            data = reopen(); assertEquals(expected, data.current(from, until).records)
            assertEquals(0, HealthPortableStore.restore(data, ByteArrayInputStream(encrypted.toByteArray()), password, true).addedRevisions)
            data.clear(true); assertTrue(reopen().current(from, until).records.isEmpty())
            HealthDataFiles.purge(h.context); assertFalse(File(h.context.noBackupFilesDir, "health-data-v1.db").exists())
            assertFalse(h.keystore().containsAlias("programme-sport-health-data-wrap-v1"))
            assertTrue(open().current(from, until).records.isEmpty()); h.assertNoPlaintextFiles()
        } finally { password.fill('\u0000'); spool.delete() }
    }

    @Test fun portableCorrectionsTombstonesAndNewerLocalHeadsSurviveNativeMergeAndReopen() {
        var data=open()
        val records=listOf(raw(1,"RestingHeartRateRecord"),raw(2),raw(3,"SleepSessionRecord"))
        put(data,records)
        val fact=data.current(from,until).records.first {it.raw.key==records.first().key}
        val exclusion=HealthCorrection.exclude(HealthEpisodes.points(fact).single())
        val identity=HealthCorrection(kind=HealthCorrectionKind.DISTINCT_EVENTS,anchors=records.take(2).map {HealthEpisodes.stableId(it.key)})
        data.correct(exclusion);data.correct(identity)
        put(data,emptyList(),listOf(RawDeletion(records[1].key,"2026-10-12T00:00:00Z","2026-10-10T00:00:00Z")))
        val commands=data.corrections().history
        val password="SYNTHETIC native portable merge passphrase".toCharArray()
        val spool=File(h.context.noBackupFilesDir,"native-portable-merge-spool")
        val encrypted=ByteArrayOutputStream()
        try {
            HealthPortableStore.export(data,encrypted,spool,password)
            assertFalse(spool.exists())
            data.clear(true);data=reopen()
            val newer=records.last().copy(provenance=records.last().provenance.copy(clientRecordVersion=2,modifiedAt="2026-10-13T00:00:00Z"),importedAt="2026-10-14T00:00:00Z")
            put(data,listOf(newer))
            val report=HealthPortableStore.restore(data,ByteArrayInputStream(encrypted.toByteArray()),password,true)
            assertEquals(1,report.retainedLocalHeads)
            data=reopen()
            val restored=data.current(from,until).records
            assertEquals(2,restored.size)
            assertEquals(records.first(),restored.single {it.raw.key==records.first().key}.raw)
            assertEquals(newer,restored.single {it.raw.key==newer.key}.raw)
            assertFalse(restored.any {it.raw.key==records[1].key})
            assertEquals(commands,data.corrections().history)
            assertEquals(identity,data.corrections().identity(identity.anchors[0],identity.anchors[1]))
            assertTrue(data.history(newer.key).any {it.raw==records.last()})
            h.assertEncrypted(File(h.context.noBackupFilesDir,"health-data-v1.db"));h.assertNoPlaintextFiles()
        } finally {password.fill('\u0000');spool.delete()}
    }

    @Test fun missingKeyAndCorruptArchivePreserveFilesAndNeverPublishAnInstance() {
        put(open(), listOf(raw(1))); HealthDataFiles.close()
        val file = File(h.context.noBackupFilesDir, "health-data-v1.db"); val bytes = file.readBytes()
        val envelope = File(h.context.noBackupFilesDir, "health-data-key-v1.bin"); val wrapped = envelope.readBytes()
        envelope.delete(); assertThrows(Exception::class.java) { open() }; assertFalse(envelope.exists()); assertArrayEquals(bytes,file.readBytes())
        envelope.writeBytes(wrapped)
        for(broken in listOf(byteArrayOf(),bytes.copyOf(12))) {
            file.writeBytes(broken); assertThrows(Exception::class.java) { open() }; assertArrayEquals(broken,file.readBytes())
        }
        file.writeBytes(bytes); assertEquals(1, open().current(from, until).records.size)
        HealthDataFiles.close(); h.keystore().deleteEntry("programme-sport-health-data-wrap-v1")
        assertThrows(Exception::class.java) { open() }; assertArrayEquals(bytes,file.readBytes())
        assertFalse(h.keystore().containsAlias("programme-sport-health-data-wrap-v1"))
    }

    @Test fun closeDuringCorrectionWaitsForTheTransactionAndInvalidatesReadResources() = runBlocking<Unit> {
        val source=raw(1,"RestingHeartRateRecord")
        val data=open();put(data,listOf(source))
        val session=data.fineReadSession()
        val fact=data.current(from,until,detailWindow=true,fineReadSession=session).records.single()
        val correction=HealthCorrection.exclude(HealthEpisodes.points(fact).single())
        val written=java.util.concurrent.CountDownLatch(1)
        val release=java.util.concurrent.CountDownLatch(1)
        val closeRequested=java.util.concurrent.CountDownLatch(1)
        val writer=async(Dispatchers.IO) {
            data.portableTransaction(true) {
                data.correct(correction)
                written.countDown()
                check(release.await(120,java.util.concurrent.TimeUnit.SECONDS))
            }
        }
        val closer=async(Dispatchers.IO) {
            check(written.await(120,java.util.concurrent.TimeUnit.SECONDS))
            closeRequested.countDown()
            HealthDataFiles.close()
        }
        try {
            withContext(Dispatchers.IO) {check(closeRequested.await(120,java.util.concurrent.TimeUnit.SECONDS))}
            delay(100)
            assertFalse("Close must not release an active native transaction",closer.isCompleted)
        } finally {release.countDown()}
        writer.await();closer.await()
        assertThrows(IllegalStateException::class.java) {data.current(from,until,detailWindow=true,fineReadSession=session)}
        val restored=open()
        assertEquals(listOf(correction),restored.corrections().history)
        assertEquals(source,restored.current(from,until).records.single().raw)
        h.assertNoPlaintextFiles()
    }
}

package com.programmesport.adaptive

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.EncryptedBackup
import com.programmesport.healtharchive.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Campaign A–E for portable health backup/restore reliability on Framework SQLite.
 * Not SQLCipher JNI, not a Samsung device proof.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class BackupRestoreReliabilityCampaignTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val from = Instant.parse("2020-01-01T00:00:00Z")
    private val until = Instant.parse("2027-01-01T00:00:00Z")
    // Source and target remain distinct inside the method's already private sandbox.
    private val databaseIds = java.util.concurrent.atomic.AtomicInteger()

    private fun helper(name: String = "h-${databaseIds.incrementAndGet()}.db") =
        FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                    override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
                    override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
                    override fun onUpgrade(db: SupportSQLiteDatabase, old: Int, next: Int) =
                        HealthDataStore.upgradeSchema(db, old, next)
                }).build()
        )

    private fun put(data: HealthDataStore, records: List<RawHealthRecord>, deletions: List<RawDeletion> = emptyList()) {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC campaign") }
        val run = data.begin(spec, listOf(HealthImportTask("fixture", spec)))
        val cursor = ArchiveCursor("fixture", run.id, null)
        data.append(
            run.id,
            "fixture",
            ArchiveBatch(
                cursor,
                cursor.copy(page = 1, complete = true),
                records,
                deletions,
                mode = if (deletions.isEmpty()) ImportMode.SNAPSHOT else ImportMode.ORDERED_CHANGES,
                requestContext = spec,
            ),
        )
        data.confirm(run.id, true)
    }

    private fun snapshot(db: SupportSQLiteDatabase): Map<String, Long> =
        listOf("revisions", "heads", "links", "pages", "imports").associateWith { table ->
            db.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); it.getLong(0) }
        }

    private fun seenTablePresent(db: SupportSQLiteDatabase): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE name='portable_restore_seen'").use { it.moveToFirst() }

    @Test
    fun multiYearRoundTripPreservesRevisionsDeletionsCorrectionsAndDstOffsets() {
        val source = helper(); val target = helper()
        val password = "SYNTHETIC campaign recovery phrase".toCharArray()
        val spool = File(context.noBackupFilesDir, "SYNTHETIC-${UUID.randomUUID()}.parts")
        try {
            val data = HealthDataStore(source.writableDatabase)
            val weight = HealthMixedArchiveFixture.initial.first { it.key.type == "WeightRecord" }
            val dst = HealthMixedArchiveFixture.initial.first { it.key.externalId.contains("dst-") }
            val sleep = HealthMixedArchiveFixture.initial.first { it.key.type == "SleepSessionRecord" }
            val secondary = HealthMixedArchiveFixture.initial.first { it.provenance.deviceId?.endsWith("-1") == true }
            put(data, listOf(weight, dst, sleep, secondary))
            val revised = HealthMixedArchiveFixture.revision
            put(data, listOf(revised), listOf(RawDeletion(secondary.key, "2026-10-10T00:00:00Z", "2026-10-10T00:00:00Z")))
            val records = data.current(from, until).records
            val point = HealthEpisodes.points(records.first { it.raw.key == dst.key }).first()
            data.correct(HealthCorrection.exclude(point))
            data.setting("auto_choice", "SYNTHETIC-SHOULD-NOT-TRAVEL")
            data.setting("hc_auto_choice", "SYNTHETIC-SHOULD-NOT-TRAVEL")
            val corrections = data.corrections().history
            val histories = records.map { it.raw.key }.distinct().associateWith { data.history(it).map { r -> r.raw }.toSet() }

            val output = ByteArrayOutputStream()
            val inventory = HealthPortableStore.export(data, output, spool, password)
            assertFalse(spool.exists())
            assertTrue(inventory.revisions >= 5)
            assertEquals(1, inventory.deleted)
            assertTrue(inventory.corrections >= 1)

            val restored = HealthDataStore(target.writableDatabase)
            HealthPortableStore.restore(restored, ByteArrayInputStream(output.toByteArray()), password, true)
            assertEquals(records, restored.current(from, until).records)
            assertEquals(corrections, restored.corrections().history)
            histories.forEach { (key, expected) -> assertEquals(expected, restored.history(key).map { it.raw }.toSet()) }
            val dstRestored = restored.current(from, until).records.single { it.raw.key == dst.key }.raw
            assertEquals(dst.time.startOffsetSeconds, dstRestored.time.startOffsetSeconds)
            assertEquals(dst.time.endOffsetSeconds, dstRestored.time.endOffsetSeconds)
            assertNull(restored.setting("auto_choice"))
            assertNull(restored.setting("hc_auto_choice"))
            assertFalse(seenTablePresent(target.writableDatabase))

            val again = HealthPortableStore.restore(restored, ByteArrayInputStream(output.toByteArray()), password, true)
            assertEquals(0, again.addedRevisions)
            assertEquals(0, again.addedCorrections)
            assertEquals(records, restored.current(from, until).records)
        } finally {
            password.fill('\u0000'); source.close(); target.close(); spool.delete()
        }
    }

    @Test
    fun transactionalRefusalsPreservePriorLocalDataAndDoNotMaskPrimaryCause() {
        val source = helper(); var target = helper("t.db")
        val password = "SYNTHETIC campaign recovery phrase".toCharArray()
        val spool = File(context.noBackupFilesDir, "SYNTHETIC-${UUID.randomUUID()}.parts")
        try {
            val exported = HealthDataStore(source.writableDatabase).also { data ->
                put(data, listOf(HealthMixedArchiveFixture.initial.first { it.key.type == "WeightRecord" }))
            }
            val bytes = ByteArrayOutputStream().also {
                HealthPortableStore.export(exported, it, spool, password)
            }.toByteArray()

            var local = HealthDataStore(target.writableDatabase)
            val keeper = HealthMixedArchiveFixture.initial.first { it.key.type == "StepsRecord" }
            put(local, listOf(keeper))
            val beforeRecords = local.current(from, until).records
            val beforeCounts = snapshot(target.writableDatabase)

            val wrong = assertThrows(IllegalArgumentException::class.java) {
                HealthPortableStore.restore(local, ByteArrayInputStream(bytes), "SYNTHETIC wrong password!!".toCharArray(), true)
            }
            assertEquals(EncryptedBackup.FAILURE, wrong.message)
            assertEquals(beforeRecords, local.current(from, until).records)
            assertEquals(beforeCounts, snapshot(target.writableDatabase))
            assertFalse(seenTablePresent(target.writableDatabase))
            assertNull(HealthPortableStore.lastRestore(local))

            val truncated = assertThrows(Exception::class.java) {
                HealthPortableStore.restore(local, ByteArrayInputStream(bytes.copyOf(bytes.size - 1)), password, true)
            }
            assertTrue(truncated.message == null || !truncated.message!!.contains("success", ignoreCase = true))
            assertEquals(beforeRecords, local.current(from, until).records)
            assertEquals(beforeCounts, snapshot(target.writableDatabase))

            val corrupt = bytes.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            assertThrows(Exception::class.java) {
                HealthPortableStore.restore(local, ByteArrayInputStream(corrupt), password, true)
            }
            assertEquals(beforeRecords, local.current(from, until).records)
            assertEquals(beforeCounts, snapshot(target.writableDatabase))

            var cancelledAfterInsert = false
            assertThrows(CancellationException::class.java) {
                HealthPortableStore.restore(local, ByteArrayInputStream(bytes), password, true) {
                    val rows = target.writableDatabase.query("SELECT COUNT(*) FROM revisions").use {
                        it.moveToFirst(); it.getInt(0)
                    }
                    if (rows > beforeCounts.getValue("revisions")) {
                        cancelledAfterInsert = true
                        throw CancellationException("SYNTHETIC mid-restore cancel")
                    }
                }
            }
            assertTrue(cancelledAfterInsert)
            target.close(); target = helper("t.db")
            local = HealthDataStore(target.writableDatabase)
            assertEquals(beforeRecords.map { it.raw }.toSet(), local.current(from, until).records.map { it.raw }.toSet())
            assertFalse(seenTablePresent(target.writableDatabase))
            assertNull(HealthPortableStore.lastRestore(local))

            HealthPortableStore.restore(local, ByteArrayInputStream(bytes), password, true)
            assertTrue(local.current(from, until).records.any { it.raw.key.type == "WeightRecord" })
            assertTrue(local.current(from, until).records.any { it.raw.key == keeper.key })
            assertNotNull(HealthPortableStore.lastRestore(local))
            assertFalse(seenTablePresent(target.writableDatabase))
        } finally {
            password.fill('\u0000'); source.close(); target.close(); spool.delete()
            context.deleteDatabase("t.db")
        }
    }

    @Test
    fun localNewerHeadAndPersonalDecisionWinWhileConsentStaysLocal() {
        val source = helper(); val localHelper = helper()
        val password = "SYNTHETIC campaign recovery phrase".toCharArray()
        val spool = File(context.noBackupFilesDir, "SYNTHETIC-${UUID.randomUUID()}.parts")
        try {
            val backupStore = HealthDataStore(source.writableDatabase)
            val weight = HealthMixedArchiveFixture.initial.first { it.key.type == "WeightRecord" }
            val dst = HealthMixedArchiveFixture.initial.first { it.key.externalId.contains("dst-") }
            put(backupStore, listOf(weight, dst))
            val archivePoint = HealthEpisodes.points(
                backupStore.current(from, until).records.first { it.raw.key == dst.key }
            ).first()
            val archiveCorrection = HealthCorrection.exclude(archivePoint).copy(
                id = "archive-corr-0000000000000000000000000001",
                at = "2026-01-01T00:00:00Z",
            )
            backupStore.correct(archiveCorrection)
            backupStore.setting("auto_choice", "SYNTHETIC-ARCHIVE-MUST-NOT-TRAVEL")
            val archive = ByteArrayOutputStream().also {
                HealthPortableStore.export(backupStore, it, spool, password)
            }.toByteArray()

            val local = HealthDataStore(localHelper.writableDatabase)
            val newer = weight.copy(
                fields = weight.fields,
                provenance = weight.provenance.copy(clientRecordVersion = 9, modifiedAt = "2026-10-20T00:00:00Z"),
                importedAt = "2026-10-20T00:00:00Z",
            )
            put(local, listOf(newer, dst))
            val localPoint = HealthEpisodes.points(
                local.current(from, until).records.first { it.raw.key == dst.key }
            ).first()
            val localCorrection = HealthCorrection.exclude(localPoint).copy(
                id = "local-corr-000000000000000000000000000001",
                at = "2026-10-15T00:00:00Z",
            )
            local.correct(localCorrection)
            local.setting("hc_auto_choice", "SYNTHETIC-local-consent")
            local.setting("auto_choice", "SYNTHETIC-local-auto")
            val beforeCorrections = local.corrections().history
            val beforeConsent = local.setting("hc_auto_choice")
            val beforeAuto = local.setting("auto_choice")
            val beforeHeads = snapshot(localHelper.writableDatabase)

            val report = HealthPortableStore.restore(local, ByteArrayInputStream(archive), password, true)
            // Discriminating: local newer head must be retained (no vacuous || alreadyKnown >= 0).
            assertTrue("retainedLocalHeads must be >= 1, was ${report.retainedLocalHeads}", report.retainedLocalHeads >= 1)
            assertEquals(newer, local.current(from, until).records.single { it.raw.key == weight.key }.raw)
            val afterCorrections = local.corrections().history
            assertTrue(afterCorrections.any { it == localCorrection })
            assertTrue(afterCorrections.any { it == archiveCorrection })
            assertEquals(beforeConsent, local.setting("hc_auto_choice"))
            assertEquals(beforeAuto, local.setting("auto_choice"))
            assertEquals("SYNTHETIC-local-consent", local.setting("hc_auto_choice"))
            assertEquals("SYNTHETIC-local-auto", local.setting("auto_choice"))
            assertEquals(2, local.history(weight.key).size)
            assertNotNull(HealthPortableStore.lastRestore(local))
            assertTrue(beforeHeads.getValue("heads") <= snapshot(localHelper.writableDatabase).getValue("heads"))
            assertTrue(beforeCorrections.all { it in afterCorrections })
        } finally {
            password.fill('\u0000'); source.close(); localHelper.close(); spool.delete()
        }
    }

    @Test
    fun conflictingCorrectionIdRefusesWholeRestoreAndLeavesLocalIntact() {
        val source = helper(); val localHelper = helper()
        val password = "SYNTHETIC campaign recovery phrase".toCharArray()
        val spool = File(context.noBackupFilesDir, "SYNTHETIC-${UUID.randomUUID()}.parts")
        try {
            val sharedId = "conflict-corr-00000000000000000000000001"
            val backupStore = HealthDataStore(source.writableDatabase)
            val dst = HealthMixedArchiveFixture.initial.first { it.key.externalId.contains("dst-") }
            put(backupStore, listOf(dst))
            val archivePoint = HealthEpisodes.points(
                backupStore.current(from, until).records.first { it.raw.key == dst.key }
            ).first()
            backupStore.correct(HealthCorrection.exclude(archivePoint).copy(id = sharedId, at = "2025-01-01T00:00:00Z"))
            val archive = ByteArrayOutputStream().also {
                HealthPortableStore.export(backupStore, it, spool, password)
            }.toByteArray()

            val local = HealthDataStore(localHelper.writableDatabase)
            put(local, listOf(dst))
            val localPoint = HealthEpisodes.points(
                local.current(from, until).records.first { it.raw.key == dst.key }
            ).first()
            // Same id, different personal decision timestamp → content inequality.
            val localCorrection = HealthCorrection.exclude(localPoint).copy(id = sharedId, at = "2026-06-01T00:00:00Z")
            local.correct(localCorrection)
            local.setting("hc_auto_choice", "SYNTHETIC-keep-local")
            val beforeRecords = local.current(from, until).records
            val beforeCounts = snapshot(localHelper.writableDatabase)
            val beforeCorrections = local.corrections().history

            val error = assertThrows(IllegalArgumentException::class.java) {
                HealthPortableStore.restore(local, ByteArrayInputStream(archive), password, true)
            }
            assertEquals("HEALTH_CORRECTION_ID_CONFLICT", error.message)
            assertEquals(beforeRecords, local.current(from, until).records)
            assertEquals(beforeCounts, snapshot(localHelper.writableDatabase))
            assertEquals(beforeCorrections, local.corrections().history)
            assertEquals("SYNTHETIC-keep-local", local.setting("hc_auto_choice"))
            assertNull(HealthPortableStore.lastRestore(local))
            assertFalse(seenTablePresent(localHelper.writableDatabase))
        } finally {
            password.fill('\u0000'); source.close(); localHelper.close(); spool.delete()
        }
    }

    private fun putMany(data: HealthDataStore, records: List<RawHealthRecord>) {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC volume campaign") }
        var run = data.begin(spec, listOf(HealthImportTask("fixture", spec)))
        val pages = records.chunked(250).ifEmpty { listOf(emptyList()) }
        pages.forEachIndexed { i, chunk ->
            val before = run.tasks.single().cursor ?: ArchiveCursor("fixture", run.id, null)
            val end = i == pages.lastIndex
            run = data.append(
                run.id,
                "fixture",
                ArchiveBatch(
                    before,
                    before.copy(page = before.page + 1, token = if (end) null else "vol-${i + 1}", complete = end),
                    chunk,
                    mode = ImportMode.SNAPSHOT,
                    requestContext = spec,
                ),
            )
        }
        data.confirm(run.id, true)
    }

    private fun volumeRecord(n: Int): RawHealthRecord {
        val t = Instant.parse("2020-01-01T00:00:00Z").plusSeconds(n.toLong() * 3_600)
        return RawHealthRecord(
            RecordKey("health_connect", "WeightRecord", "SYNTHETIC-vol-$n"),
            MeasureTime(t.toString()),
            Provenance("test.synthetic", deviceId = "SYNTHETIC-VOL", sdkVersion = "SYNTHETIC", modifiedAt = t.toString()),
            t.toString(),
            buildJsonObject {
                put("weight", buildJsonObject {
                    put("value", 70.0 + (n % 17) * 0.1)
                    put("unit", "kg")
                })
            },
        )
    }

    /** Host volume ≥10k: full restitution sample, cancel leaves 0 partial, heap sampled without chrono threshold. */
    @Test
    fun tenThousandHostRecordsRestoreCompletelyCancelLeavesNothingAndSamplesHeap() {
        val source = helper(); val targetHelper = helper("vt.db")
        val password = "SYNTHETIC ten thousand phrase".toCharArray()
        val spool = File(context.noBackupFilesDir, "SYNTHETIC-vol-${UUID.randomUUID()}.parts")
        val archive = File(context.noBackupFilesDir, "SYNTHETIC-vol-${UUID.randomUUID()}.pshealth")
        fun heap() = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        val peak = java.util.concurrent.atomic.AtomicLong()
        val sampler = java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
        try {
            val records = (0 until 10_000).map(::volumeRecord)
            putMany(HealthDataStore(source.writableDatabase), records)
            val before = heap(); peak.set(before)
            sampler.scheduleAtFixedRate(
                { peak.accumulateAndGet(heap(), ::maxOf) },
                0, 10, java.util.concurrent.TimeUnit.MILLISECONDS,
            )
            archive.outputStream().use { out ->
                val inventory = HealthPortableStore.export(HealthDataStore(source.writableDatabase), out, spool, password)
                assertEquals(10_000, inventory.revisions)
                assertEquals(10_000, inventory.heads)
            }
            assertFalse(spool.exists())

            var target = HealthDataStore(targetHelper.writableDatabase)
            var checks = 0
            assertThrows(CancellationException::class.java) {
                archive.inputStream().use { input ->
                    HealthPortableStore.restore(target, input, password, true) {
                        if (++checks == 3) throw CancellationException("SYNTHETIC volume cancel")
                    }
                }
            }
            targetHelper.close()
            val reopenedTarget = helper("vt.db")
            target = HealthDataStore(reopenedTarget.writableDatabase)
            assertEquals(0, reopenedTarget.writableDatabase.query("SELECT COUNT(*) FROM revisions").use {
                it.moveToFirst(); it.getInt(0)
            })
            assertNull(HealthPortableStore.lastRestore(target))
            assertFalse(seenTablePresent(reopenedTarget.writableDatabase))

            val report = archive.inputStream().use { HealthPortableStore.restore(target, it, password, true) }
            assertEquals(10_000, report.addedRevisions)
            assertEquals(10_000, report.addedHeads)
            listOf(0, 4_999, 9_999).forEach { n ->
                assertEquals(records[n], target.history(records[n].key).single().raw)
            }
            assertEquals(10_000, target.current(from, until).records.size)
            assertNotNull(HealthPortableStore.lastRestore(target))
            // Memory is observed, not gated by a wall-clock threshold.
            assertTrue(peak.get() >= before)
            reopenedTarget.close()
        } finally {
            sampler.shutdownNow()
            password.fill('\u0000')
            source.close()
            runCatching { targetHelper.close() }
            spool.delete(); archive.delete()
            context.deleteDatabase("vt.db")
        }
    }
}

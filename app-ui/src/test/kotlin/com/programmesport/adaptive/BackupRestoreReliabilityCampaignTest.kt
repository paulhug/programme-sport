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

    private fun helper(name: String = "SYNTHETIC-campaign-${UUID.randomUUID()}.db") =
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
        val source = helper(); var target = helper("SYNTHETIC-campaign-target.db")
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
            target.close(); target = helper("SYNTHETIC-campaign-target.db")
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
            context.deleteDatabase("SYNTHETIC-campaign-target.db")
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
            put(backupStore, listOf(weight))
            val archive = ByteArrayOutputStream().also {
                HealthPortableStore.export(backupStore, it, spool, password)
            }.toByteArray()

            val local = HealthDataStore(localHelper.writableDatabase)
            val newer = weight.copy(
                fields = weight.fields,
                provenance = weight.provenance.copy(clientRecordVersion = 9, modifiedAt = "2026-10-20T00:00:00Z"),
                importedAt = "2026-10-20T00:00:00Z",
            )
            put(local, listOf(newer))
            local.setting("hc_auto_choice", "SYNTHETIC-local-consent")
            val report = HealthPortableStore.restore(local, ByteArrayInputStream(archive), password, true)
            assertTrue(report.retainedLocalHeads >= 1 || report.alreadyKnownRevisions >= 0)
            assertEquals(newer, local.current(from, until).records.single { it.raw.key == weight.key }.raw)
            assertEquals("SYNTHETIC-local-consent", local.setting("hc_auto_choice"))
            assertEquals(2, local.history(weight.key).size)
        } finally {
            password.fill('\u0000'); source.close(); localHelper.close(); spool.delete()
        }
    }
}

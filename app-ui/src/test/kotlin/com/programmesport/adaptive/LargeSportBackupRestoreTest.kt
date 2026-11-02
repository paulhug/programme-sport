package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.File
import java.util.UUID
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real Room transaction / generated sport JSON. No health archive format involved. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class LargeSportBackupRestoreTest {
    private fun encryptFixture(plain: File, target: File, password: CharArray) {
        val salt = ByteArray(16) { it.toByte() }; val nonce = ByteArray(12) { (it + 20).toByte() }
        val header = ByteBuffer.allocate(45).put("PSBACKUP".toByteArray()).put(1.toByte())
            .putInt(600_000).putInt(plain.length().toInt()).put(salt).put(nonce).array()
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); updateAAD(header)
            }
            target.outputStream().use { output ->
                output.write(header)
                CipherOutputStream(output, cipher).use { encrypted -> plain.inputStream().use { it.copyTo(encrypted, 8192) } }
            }
        } finally { key.fill(0); spec.clearPassword() }
    }

    @Test fun restoresOver50MiBAndPreservesHistoryTombstoneAndIdempotence() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "synthetic-large-sport-${UUID.randomUUID()}.db"
        val directory = File(context.cacheDir, "synthetic-large-${UUID.randomUUID()}").apply { mkdirs() }
        var db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        val fixture = File(directory, "synthetic.json")
        val encrypted = File(directory, "synthetic.psbackup")
        val password = CharArray(24) { ('a'.code + it % 20).toChar() }
        try {
            val payload = Codec.json.encodeToString(RawActivityObservation("ride",
                Activity("ride", "bike", 1_450_000_000_000L, "UTC", duration = 3600, sources = emptyList(), notes = "s".repeat(128 * 1024)),
                receivedAt = 1_450_000_000_000L))
            fun entry(index: Int) = Entry("large-$index", "ride", "raw_activity", 1_450_000_000_000L,
                1_450_000_000_000L + index, "UTC", if (index == 410) "{}" else payload,
                if (index > 0) "large-${index - 1}" else null, deleted = index == 410)
            fixture.bufferedWriter().use { output ->
                output.write("{\"entries\":[")
                repeat(411) { index ->
                    if (index > 0) output.write(",")
                    output.write(Codec.json.encodeToString(entry(index)))
                }
                output.write("],\"at\":1,\"schema\":${Versions.DB}}")
            }
            assertTrue(fixture.length() > InputLimits.BACKUP_BYTES)
            encryptFixture(fixture, encrypted, password)
            // Reproduce the former URI path's refusal on the same actual v1 file.
            encrypted.inputStream().use { input ->
                val refused = assertThrows(IllegalArgumentException::class.java) {
                    InputLimits.read(input, EncryptedBackup.MAX_BYTES)
                }
                assertEquals("Contenu trop volumineux", refused.message)
            }
            encrypted.inputStream().use { source -> BackupImportFile.capture(source, directory).use { capture ->
                assertTrue(capture.encrypted)
                val prepared = capture.inspect(password, directory)
                (prepared.entries as StagedEntries).use {
                    val repo = Repository(db)
                    repo.restore(prepared)
                    db.close(); db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
                    Repository(db).restore(prepared)
                    db.openHelper.readableDatabase.query("SELECT id,payload,supersedes,deleted FROM journal ORDER BY recorded,id").use { cursor ->
                        var count = 0
                        while (cursor.moveToNext()) {
                            val expected = entry(count++)
                            assertEquals(expected.id, cursor.getString(0))
                            assertEquals(expected.payload, cursor.getString(1))
                            assertEquals(expected.supersedes, cursor.getString(2))
                            assertEquals(if (expected.deleted) 1 else 0, cursor.getInt(3))
                        }
                        assertEquals(411, count)
                    }
                    db.openHelper.readableDatabase.query("SELECT event FROM heads WHERE `key`='raw_activity:ride'").use { cursor ->
                        assertTrue(cursor.moveToFirst()); assertEquals("large-410", cursor.getString(0))
                    }
                }
            } }
            assertEquals(setOf(fixture.name, encrypted.name), directory.list()!!.toSet())
        } finally { password.fill('\u0000'); db.close(); context.deleteDatabase(name); directory.deleteRecursively() }
    }

    @Test fun failureDuringCanonicalInsertRollsBackEverything() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "synthetic-rollback-${UUID.randomUUID()}.db"
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        val dir = File(context.cacheDir, "synthetic-rollback-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val repo = Repository(db)
            fun activity(id: String) = Activity(id, "walk", 1_450_000_000_000L, "UTC", duration = 60, sources = emptyList())
            repo.put("activity", "keeper", Codec.json.encodeToString(activity("keeper")))
            val before = repo.backup()
            val incoming = Backup(Versions.DB, 1, listOf(Entry("synthetic-fail", "fail", "activity", 1_450_000_000_000L,
                1_450_000_000_000L, "UTC", Codec.json.encodeToString(activity("fail")))))
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER synthetic_failure BEFORE INSERT ON journal WHEN NEW.id='synthetic-fail' BEGIN SELECT RAISE(ABORT,'synthetic insert failure'); END")
            val staged = StreamingBackup.inspect(Codec.json.encodeToString(incoming).byteInputStream(), dir)
            (staged.entries as StagedEntries).use {
                try { repo.restore(staged); fail("Expected rollback") } catch (expected: android.database.sqlite.SQLiteException) { }
            }
            assertEquals(before.entries, repo.backup().entries)
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM heads").use { cursor -> assertTrue(cursor.moveToFirst()); assertEquals(1, cursor.getInt(0)) }
            assertEquals(0, dir.list()!!.size)
        } finally { db.close(); context.deleteDatabase(name); dir.deleteRecursively() }
    }
    @Test fun cancellationAfterFirstInsertRollsBackAndDisposesLocalStage() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "synthetic-cancel-${UUID.randomUUID()}.db"
        val active = AtomicReference<Job?>()
        val inserts = AtomicInteger()
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name)
            .setQueryCallback({ sql, _ ->
                if (active.get() != null && sql.startsWith("INSERT", ignoreCase = true) &&
                    sql.contains("`journal`")) {
                    if (inserts.incrementAndGet() == 2) active.get()!!.cancel()
                }
            }, java.util.concurrent.Executor { it.run() }).build()
        try {
            val repo = Repository(db)
            fun activity(id: String) = Activity(id, "walk", 1_450_000_000_000L, "UTC", duration = 60, sources = emptyList())
            repo.put("activity", "keeper", Codec.json.encodeToString(activity("keeper")))
            val before = repo.backup()
            val incoming = Backup(Versions.DB, 1, (1..2).map { index -> Entry("cancel-$index", "cancel-$index", "activity",
                1_450_000_000_000L, 1_450_000_000_000L + index, "UTC", Codec.json.encodeToString(activity("cancel-$index"))) })
            val job = launch(start = CoroutineStart.LAZY) { repo.restore(incoming) }
            active.set(job); job.start(); job.join(); active.set(null)
            assertTrue("Cancellation must happen during canonical inserts", inserts.get() >= 2)
            assertTrue(job.isCancelled)
            assertEquals(before.entries, repo.backup().entries)
            val stagingFiles = File(context.cacheDir, "sport-backup-import").listFiles().orEmpty()
                .filter { it.name.startsWith("sport-restore-") }
            assertTrue(stagingFiles.isEmpty())
        } finally { db.close(); context.deleteDatabase(name) }
    }

}

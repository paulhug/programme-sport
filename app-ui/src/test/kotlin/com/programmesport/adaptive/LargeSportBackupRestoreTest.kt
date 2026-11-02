package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import java.io.File
import java.util.UUID
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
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

    /** The native 416-event fixture, through real v1 authentication and Room reopen.
     * This is host storage evidence only: no SQLCipher, Keystore or process-death claim.
     */
    @Test fun authenticated416EventArchiveOver50MiBReopensWithExactHistoryAndHeldPath() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val suffix = UUID.randomUUID().toString()
        val sourceName = "SYNTHETIC-large-source-$suffix.db"
        val targetName = "SYNTHETIC-large-target-$suffix.db"
        val directory = File(context.cacheDir, "SYNTHETIC-large-roundtrip-$suffix").apply { check(mkdirs()) }
        val clock = Clock.fixed(Instant.ofEpochMilli(1_800_000_000_000L), ZoneOffset.UTC)
        val archivedAt = 1_450_000_000_000L
        val revisions = 411
        val password = CharArray(24) { ('a'.code + it % 20).toChar() }
        var source: LocalDatabase? = null
        var target: LocalDatabase? = null
        val started = System.nanoTime()
        fun phase(value: String) = println("SYNTHETIC_LARGE_RESTORE phase=$value elapsedMs=${(System.nanoTime() - started) / 1_000_000}")
        fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        fun File.sha256(): String {
            val digest = MessageDigest.getInstance("SHA-256")
            inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
        try {
            phase("canonical-small-fixture")
            source = open(sourceName)
            val sourceRepo = Repository(checkNotNull(source), clock)
            // Keep the historical JSON byte-for-byte, without adding current optional fields.
            val legacyJson = """{"id":"SYNTHETIC-legacy-goal","name":"SYNTHETIC ancien objectif","quality":null,"metric":"free","target":null,"unit":"","priority":1.0,"deadline":null,"status":"ACTIVE","created":1450000000000,"modified":1450000000000}"""
            sourceRepo.put("goal", "SYNTHETIC-legacy-goal", legacyJson, archivedAt)
            val oldActivity = Activity("SYNTHETIC-old-walk", "walk", archivedAt, "UTC", duration = 90, sources = emptyList())
            sourceRepo.put("activity", oldActivity.id, Codec.json.encodeToString(oldActivity), archivedAt)
            sourceRepo.put("activity", oldActivity.id, Codec.json.encodeToString(oldActivity.copy(notes = "SYNTHETIC corrected note")), archivedAt)
            val pack = ContentPack.load()
            val shown = CheminProjector.project(AmbitionUnderstanding.understand(
                "Je veux tenir un dead hang de 60 secondes en pronation."), sourceRepo.ambitionFacts(pack))
            val review = sourceRepo.prepareAmbition(shown, 0, pack)
            val gateway = AssistantGateway(clock)
            val receipt = sourceRepo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
            val original = sourceRepo.readAmbitionPath(receipt.entity, pack)
            val small = sourceRepo.backup()
            assertEquals(5, small.entries.size)
            assertEquals(2, small.entries.count { it.kind == "goal" && it.entity == receipt.entity })
            assertNotNull(original.goal.heldPath)
            val sortedSmall = small.entries.sortedWith(compareBy<Entry> { it.recorded }.thenBy { it.id })

            val payload = Codec.json.encodeToString(RawActivityObservation("SYNTHETIC-heavy-history",
                Activity("SYNTHETIC-heavy-history", "bike", archivedAt, "UTC", duration = 3600,
                    sources = emptyList(), notes = "s".repeat(128 * 1024)), receivedAt = archivedAt))
            fun heavy(index: Int) = Entry("SYNTHETIC-heavy-$index", "SYNTHETIC-heavy-history", "raw_activity",
                archivedAt, archivedAt + index, "UTC", if (index == revisions - 1) "{}" else payload,
                if (index == 0) null else "SYNTHETIC-heavy-${index - 1}", deleted = index == revisions - 1)
            val plain = File(directory, "SYNTHETIC.json")
            val encrypted = File(directory, "SYNTHETIC.psbackup")
            phase("stream-real-v1-archive")
            plain.bufferedWriter().use { output ->
                output.write("{\"schema\":${Versions.DB},\"at\":${clock.millis()},\"entries\":[")
                repeat(revisions) { index -> if (index > 0) output.write(","); output.write(Codec.json.encodeToString(heavy(index))) }
                small.entries.forEach { output.write(","); output.write(Codec.json.encodeToString(it)) }
                output.write("]}")
            }
            assertTrue("The actual JSON must exceed 50 MiB", plain.length() > 50L * 1024 * 1024)
            encryptFixture(plain, encrypted, password)
            assertEquals(plain.length() + 61, encrypted.length())
            val plainSha = plain.sha256()
            val encryptedSha = encrypted.sha256()
            println("SYNTHETIC_LARGE_RESTORE plainBytes=${plain.length()} encryptedBytes=${encrypted.length()} events=416 expectedHeads=4 plainSha256=$plainSha encryptedSha256=$encryptedSha")
            source.close(); source = null
            target = open(targetName)
            var repo = Repository(checkNotNull(target), clock)
            // Restore into a nonempty journal, as in the original native fixture.
            repo.restore(small)
            encrypted.inputStream().use { input -> BackupImportFile.capture(input, directory).use { captured ->
                assertTrue(captured.encrypted)
                phase("authenticate-and-stage")
                val prepared = captured.inspect(password, directory)
                (prepared.entries as StagedEntries).use {
                    assertEquals(416, prepared.entries.size)
                    phase("canonical-large-restore")
                    repo.restore(prepared)
                    phase("close-and-second-room")
                    target!!.close(); target = open(targetName)
                    repo = Repository(checkNotNull(target), clock)
                    phase("idempotent-retry-after-reopen")
                    repo.restore(prepared)
                    phase("exact-journal-and-projection")
                    val expectedDigest = MessageDigest.getInstance("SHA-256")
                    val actualDigest = MessageDigest.getInstance("SHA-256")
                    target!!.openHelper.readableDatabase.query(
                        "SELECT id,entity,kind,at,recorded,zone,payload,supersedes,deleted,source,sourceId,schema FROM journal ORDER BY recorded,id"
                    ).use { cursor ->
                        var count = 0
                        while (cursor.moveToNext()) {
                            val actual = Entry(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3),
                                cursor.getLong(4), cursor.getString(5), cursor.getString(6), cursor.getString(7), cursor.getInt(8) != 0,
                                cursor.getString(9), cursor.getString(10), cursor.getInt(11))
                            val expected = if (count < revisions) heavy(count) else sortedSmall[count - revisions]
                            assertEquals("Exact revision metadata at $count", expected.copy(payload = ""), actual.copy(payload = ""))
                            expectedDigest.update(Codec.json.encodeToString(expected).toByteArray(Charsets.UTF_8))
                            expectedDigest.update('\n'.code.toByte())
                            actualDigest.update(Codec.json.encodeToString(actual).toByteArray(Charsets.UTF_8))
                            actualDigest.update('\n'.code.toByte())
                            count++
                        }
                        assertEquals(416, count)
                    }
                    val expectedJournalSha = expectedDigest.digest().joinToString("") { "%02x".format(it) }
                    val actualJournalSha = actualDigest.digest().joinToString("") { "%02x".format(it) }
                    assertEquals("Every payload and revision is byte-exact after reopen/retry", expectedJournalSha, actualJournalSha)
                    println("SYNTHETIC_LARGE_RESTORE journalSha256=$actualJournalSha")
                    val readable = target!!.openHelper.readableDatabase
                    readable.query("SELECT event FROM heads WHERE `key`='raw_activity:SYNTHETIC-heavy-history'").use {
                        assertTrue(it.moveToFirst()); assertEquals("SYNTHETIC-heavy-${revisions - 1}", it.getString(0))
                    }
                    readable.query("SELECT COUNT(*) FROM heads").use { assertTrue(it.moveToFirst()); assertEquals(4, it.getInt(0)) }
                    val restored = repo.readAmbitionPath(receipt.entity, pack)
                    assertEquals(original.current, restored.current)
                    assertEquals(original.before, restored.before)
                    assertEquals(original.goal, restored.goal)
                    assertEquals(original.history, restored.history)
                    assertEquals(legacyJson, repo.currentKinds(setOf("goal")).single { it.entity == "SYNTHETIC-legacy-goal" }.payload)
                    assertEquals(oldActivity.copy(notes = "SYNTHETIC corrected note"), Codec.json.decodeFromString<Activity>(
                        repo.currentKinds(setOf("activity")).single().payload))
                    assertFalse("The tombstoned raw activity must remain deleted", repo.currentKinds(setOf("raw_activity")).any { it.entity == "SYNTHETIC-heavy-history" })
                }
            } }
            assertEquals(setOf(plain.name, encrypted.name), directory.list()!!.toSet())
            assertEquals(plainSha, plain.sha256())
            assertEquals(encryptedSha, encrypted.sha256())
            phase("passed-and-staging-clean")
        } finally {
            password.fill('\u0000'); source?.close(); target?.close()
            context.deleteDatabase(sourceName); context.deleteDatabase(targetName); directory.deleteRecursively()
        }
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

package com.programmesport.adaptive

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android JCA + SQLCipher + existing Keystore factory, exclusively in the D20 disposable install.
 * Generated history uses the same v1 wire producer as LargeSportBackupRestoreTest, never a new format.
 * No global reset, purge policy, user journal, application key or Health archive is changed here.
 */
@RunWith(AndroidJUnit4::class)
class NativeAmbitionBackupRoundTripDeviceTest {
    private val now = 1_800_000_000_000L
    private val archivedAt = 1_450_000_000_000L
    private val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
    private val revisions = 411

    @Test fun encryptedOver50MiBRetainsDurablePathAndRejectsBrokenArchivesWithoutPartialWrites() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SportApplication
        check(InstrumentationRegistry.getArguments().getString("nativePlatformFixture") == "true") { "EXPLICIT_DISPOSABLE_INSTALL_REQUIRED" }
        check(app.packageName == "com.programmesport.adaptive.debug")
        val marker = File(app.noBackupFilesDir, "native-durability-disposable")
        check(marker.takeIf(File::exists)?.readText() == "fixture-only" || !app.getDatabasePath(EncryptedDatabase.NAME).exists()) {
            "EXISTING_USER_DATABASE_REFUSED"
        }
        marker.writeText("fixture-only")
        val nonce = UUID.randomUUID().toString()
        val sourceName = "SYNTHETIC-native-backup-source-$nonce.db"
        val targetName = "SYNTHETIC-native-backup-target-$nonce.db"
        val dir = File(app.cacheDir, "SYNTHETIC-native-backup-$nonce").apply { check(mkdirs()) }
        val metricsFile = File(app.filesDir, "native-ambition-backup-roundtrip.json")
        val metrics = JSONObject().put("synthetic", true).put("complete", false)
            .put("sdk", android.os.Build.VERSION.SDK_INT).put("heapMaxBytes", Runtime.getRuntime().maxMemory())
        fun phase(value: String) {
            metrics.put("phase", value)
            val output = android.util.AtomicFile(metricsFile)
            val stream = output.startWrite()
            try { stream.write(metrics.toString().toByteArray()); output.finishWrite(stream) }
            catch (failure: Throwable) { output.failWrite(stream); throw failure }
        }
        fun open(name: String) = Room.databaseBuilder(app, LocalDatabase::class.java, name)
            .openHelperFactory(EncryptedDatabase.factory(app)).build()
        var source: LocalDatabase? = null
        var target: LocalDatabase? = null
        val password = CharArray(24) { ('a'.code + it % 20).toChar() }
        try {
            phase("canonical-small-fixture")
            source = open(sourceName)
            val sourceRepo = Repository(checkNotNull(source), clock)
            // Old Goal JSON deliberately has no configuration or held path and omits optional defaults.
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
            assertEquals(2, small.entries.count { it.kind == "goal" && it.entity == receipt.entity })
            assertNotNull(original.goal.heldPath)
            assertTrue(Journal.validate(small.entries).isEmpty())
            assertTrue(Journal.heldPathReferenceIssues(small.entries).isEmpty())

            val payload = Codec.json.encodeToString(RawActivityObservation("SYNTHETIC-heavy-history",
                Activity("SYNTHETIC-heavy-history", "bike", archivedAt, "UTC", duration = 3600,
                    sources = emptyList(), notes = "s".repeat(128 * 1024)), receivedAt = archivedAt))
            fun heavy(index: Int) = Entry("SYNTHETIC-heavy-$index", "SYNTHETIC-heavy-history", "raw_activity",
                archivedAt, archivedAt + index, "UTC", if (index == revisions - 1) "{}" else payload,
                if (index == 0) null else "SYNTHETIC-heavy-${index - 1}", deleted = index == revisions - 1)
            val plain = File(dir, "SYNTHETIC.json")
            val encrypted = File(dir, "SYNTHETIC.psbackup")
            phase("stream-generated-real-v1-archive")
            plain.bufferedWriter().use { output ->
                output.write("{\"schema\":${Versions.DB},\"at\":$now,\"entries\":[")
                repeat(revisions) { index -> if (index > 0) output.write(","); output.write(Codec.json.encodeToString(heavy(index))) }
                small.entries.forEach { output.write(","); output.write(Codec.json.encodeToString(it)) }
                output.write("]}")
            }
            assertTrue(plain.length() > InputLimits.BACKUP_BYTES)
            encryptFixture(plain, encrypted, password)
            metrics.put("plainBytes", plain.length()).put("encryptedBytes", encrypted.length())
                .put("historyEvents", revisions + small.entries.size).put("expectedHeads", 4)
            source.close(); source = null
            target = open(targetName)
            var repo = Repository(checkNotNull(target), clock)
            repo.restore(small)
            val before = repo.backup().entries
            val expectedFiles = setOf(plain.name, encrypted.name)
            suspend fun rejected(input: InputStream) {
                var refused = false
                try {
                    input.use { stream -> BackupImportFile.capture(stream, dir).use { captured ->
                        val prepared = captured.inspect(password, dir)
                        (prepared.entries as StagedEntries).use { repo.restore(prepared) }
                    } }
                } catch (_: IllegalArgumentException) { refused = true }
                assertTrue("BROKEN_ARCHIVE_MUST_BE_REJECTED", refused)
                assertEquals(before, repo.backup().entries)
                assertEquals(expectedFiles, dir.list()!!.toSet())
            }
            phase("truncated-archive-no-publication")
            rejected(LimitedInput(encrypted.inputStream(), encrypted.length() - 7))
            metrics.put("truncatedUnchanged", true)
            phase("authentication-tag-corruption-no-publication")
            RandomAccessFile(encrypted, "rw").use { file ->
                file.seek(file.length() - 1); val tail = file.readByte()
                file.seek(file.length() - 1); file.writeByte(tail.toInt() xor 1)
                try { rejected(encrypted.inputStream()) }
                finally { file.seek(file.length() - 1); file.writeByte(tail.toInt()) }
            }
            metrics.put("corruptedUnchanged", true)
            phase("canonical-insert-rollback")
            encrypted.inputStream().use { stream -> BackupImportFile.capture(stream, dir).use { captured ->
                assertTrue(captured.encrypted)
                val prepared = captured.inspect(password, dir)
                (prepared.entries as StagedEntries).use {
                    assertEquals(revisions + small.entries.size, prepared.entries.size)
                    // Deliberate failure after 205 incoming history rows: prove rollback, not just preflight rejection.
                    target!!.openHelper.writableDatabase.execSQL("CREATE TRIGGER synthetic_native_backup_failure BEFORE INSERT ON journal WHEN NEW.id='SYNTHETIC-heavy-205' BEGIN SELECT RAISE(ABORT,'SYNTHETIC_BACKUP_ROLLBACK'); END")
                    val failure = try { repo.restore(prepared); null } catch (error: Exception) { error }
                    assertNotNull(failure)
                    assertTrue(generateSequence<Throwable>(failure) { it.cause }.any { it.message?.contains("SYNTHETIC_BACKUP_ROLLBACK") == true })
                    assertEquals(before, repo.backup().entries)
                    target!!.openHelper.writableDatabase.execSQL("DROP TRIGGER synthetic_native_backup_failure")
                    metrics.put("transactionRollbackUnchanged", true)
                    phase("authenticated-large-restore")
                    repo.restore(prepared)
                    phase("encrypted-database-reopen-and-idempotence")
                    target!!.close(); target = open(targetName); repo = Repository(target!!, clock)
                    repo.restore(prepared)
                    val readable = target!!.openHelper.readableDatabase
                    readable.query("PRAGMA cipher_version").use { cursor ->
                        assertTrue(cursor.moveToFirst()); assertFalse(cursor.getString(0).isNullOrBlank())
                        metrics.put("sqlcipherVersion", cursor.getString(0))
                    }
                    readable.query("PRAGMA cipher_integrity_check").use { assertFalse(it.moveToFirst()) }
                    val restored = repo.readAmbitionPath(receipt.entity, pack)
                    assertEquals(original.current, restored.current)
                    assertEquals(original.before, restored.before)
                    assertEquals(original.goal, restored.goal)
                    assertEquals(original.history, restored.history)
                    assertEquals(legacyJson, repo.currentKinds(setOf("goal")).single { it.entity == "SYNTHETIC-legacy-goal" }.payload)
                    assertEquals(oldActivity.copy(notes = "SYNTHETIC corrected note"), Codec.json.decodeFromString<Activity>(
                        repo.currentKinds(setOf("activity")).single().payload))
                    val sortedSmall = small.entries.sortedWith(compareBy<Entry> { it.recorded }.thenBy { it.id })
                    readable.query("SELECT id,entity,kind,at,recorded,zone,payload,supersedes,deleted,source,sourceId,schema FROM journal ORDER BY recorded,id").use { cursor ->
                        var count = 0
                        while (cursor.moveToNext()) {
                            val actual = Entry(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3),
                                cursor.getLong(4), cursor.getString(5), cursor.getString(6), cursor.getString(7), cursor.getInt(8) != 0,
                                cursor.getString(9), cursor.getString(10), cursor.getInt(11))
                            val expected = if (count < revisions) heavy(count) else sortedSmall[count - revisions]
                            assertEquals(expected, actual); count++
                        }
                        assertEquals(revisions + small.entries.size, count)
                    }
                    readable.query("SELECT event FROM heads WHERE `key`='raw_activity:SYNTHETIC-heavy-history'").use {
                        assertTrue(it.moveToFirst()); assertEquals("SYNTHETIC-heavy-${revisions - 1}", it.getString(0))
                    }
                    readable.query("SELECT COUNT(*) FROM heads").use { assertTrue(it.moveToFirst()); assertEquals(4, it.getInt(0)) }
                    metrics.put("exactEventsAndReferences", true).put("reopenAndRetryExact", true)
                }
            } }
            assertEquals(expectedFiles, dir.list()!!.toSet())
            metrics.put("stagingClean", true).put("complete", true)
            phase("passed")
        } finally {
            password.fill('\u0000'); source?.close(); target?.close()
            app.deleteDatabase(sourceName); app.deleteDatabase(targetName); dir.deleteRecursively()
        }
    }

    /** Existing synthetic v1 producer copied from LargeSportBackupRestoreTest, constant-memory IO. */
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
    private class LimitedInput(input: InputStream, private var remaining: Long) : FilterInputStream(input) {
        override fun read(): Int { if (remaining <= 0) return -1; return super.read().also { if (it >= 0) remaining-- } }
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
            if (remaining <= 0) return -1
            return super.read(bytes, offset, minOf(length.toLong(), remaining).toInt()).also { if (it > 0) remaining -= it }
        }
    }
}

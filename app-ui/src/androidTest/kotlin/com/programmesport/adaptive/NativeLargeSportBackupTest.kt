package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import android.os.Process
import android.os.SystemClock
import android.util.AtomicFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/** Production authentication/staging/Room SQLCipher. D20 synthetic subdirectory only; no Activity recreation. */
@RunWith(AndroidJUnit4::class)
class NativeLargeSportBackupTest {
    private var actualMethod = ""
    @get:Rule val selection = TestRule { base, description -> actualMethod = description.methodName; base }

    @Test fun authenticated416EventsOver50MiBRestoreThroughNativeCipher() = runBlocking { execute() }
    @Test fun authenticated416EventsSurviveActualHostProcessDeath() = runBlocking { execute() }

    @Serializable private data class Expected(val small: Backup, val goalId: String, val projection: List<String>)

    /** Same production factory and filenames; the test owns only this filesystem root, never an alias. */
    private class CipherFixtureContext(base: Context, private val root: File) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getNoBackupFilesDir(): File = File(root, "no-backup").apply { check(mkdirs() || isDirectory) }
        override fun getDatabasePath(name: String): File {
            check(name == EncryptedDatabase.NAME || name == EncryptedDatabase.LEGACY) { "FIXED_FIXTURE_DATABASE_ONLY" }
            return File(File(root, "databases").apply { check(mkdirs() || isDirectory) }, name)
        }
    }

    private suspend fun execute() {
        val args = InstrumentationRegistry.getArguments()
        val run = args.getString("nativeLargeBackupRun").orEmpty()
        val phase = checkNotNull(NativeLargeBackupPolicy.admit(javaClass.name, actualMethod,
            args.getString("durabilityPhase"), args.getString("nativeD20LargeBackupFixture") == "true", run)) {
            "D20_LARGE_BACKUP_EXACT_METHOD_OPT_IN_AND_RUN_REQUIRED"
        }
        // No directory creation, cleanup, reset, repository or key access occurs before the complete guard.
        requireNativeD20Fixture()
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val source = args.getString("nativeSourceSha").orEmpty() // independently checked above against both compiled actors
        val root = File(app.noBackupFilesDir, "SYNTHETIC-large-backup-$run")
        val receipt = File(app.filesDir, "native-large-backup-$run-receipt.json")
        val target = CipherFixtureContext(app, File(root, "target"))
        val password = CharArray(24) { ('a'.code + it % 20).toChar() }
        var database: LocalDatabase? = null
        val started = SystemClock.elapsedRealtime()
        try {
            if (phase == NativeLargeBackupPolicy.Phase.READ) {
                check(root.isDirectory) { "COMMITTED_LARGE_BACKUP_ROOT_REQUIRED" }
                val ready = JSONObject(readBounded(File(root, "ready.json"), 8192))
                check(ready.getString("source") == source && ready.getString("run") == run &&
                    ready.getString("method") == NativeLargeBackupPolicy.PROCESS && ready.getBoolean("synthetic"))
                val oldPid = ready.getInt("pid")
                val oldStart = ready.getLong("process_start_elapsed_ms")
                check(Process.myPid() != oldPid && Process.getStartElapsedRealtime() > oldStart &&
                    Process.getStartElapsedRealtime() >= ready.getLong("checkpoint_elapsed_ms")) {
                    "ACTUAL_HOST_PROCESS_DEATH_REQUIRED_NOT_ACTIVITY_RECREATION"
                }
                val encrypted = File(root, "SYNTHETIC.psbackup")
                val expectedFile = File(root, "expected.json")
                check(encrypted.length() == ready.getLong("encrypted_bytes") &&
                    LargeSportArchive416.sha256(encrypted) == ready.getString("encrypted_sha256") &&
                    LargeSportArchive416.sha256(expectedFile) == ready.getString("expected_sha256"))
                val expected = Codec.json.decodeFromString<Expected>(readBounded(expectedFile, 1024 * 1024))
                val pack = ContentPack.load()
                database = LocalDatabase.open(target)
                assertCipher(database, target)
                var repo = Repository(database, LargeSportArchive416.clock)
                check(verify(database, repo, expected, pack) == ready.getString("journal_sha256"))
                authenticate(encrypted, root, password) { prepared -> repo.restore(prepared) }
                database.close()
                database = LocalDatabase.open(target)
                assertCipher(database, target)
                repo = Repository(database, LargeSportArchive416.clock)
                val digest = verify(database, repo, expected, pack)
                check(digest == ready.getString("journal_sha256"))
                database.close(); database = null
                check(root.deleteRecursively()) { "SYNTHETIC_LARGE_BACKUP_CLEANUP_FAILED" }
                writeAtomic(receipt, ready.put("complete", true).put("process_death_confirmed", true)
                    .put("writer_pid", oldPid).put("writer_process_start_elapsed_ms", oldStart)
                    .put("reader_pid", Process.myPid()).put("reader_process_start_elapsed_ms", Process.getStartElapsedRealtime())
                    .put("reader_elapsed_ms", SystemClock.elapsedRealtime() - started)
                    .put("synthetic_files_removed", true).toString())
                return
            }

            check(!root.exists()) { "EXISTING_LARGE_BACKUP_RUN_REFUSED_USE_A_NEW_RUN_ID" }
            check(root.mkdirs())
            val pack = ContentPack.load()
            val sourceContext = CipherFixtureContext(app, File(root, "source"))
            database = LocalDatabase.open(sourceContext)
            assertCipher(database, sourceContext)
            val fixture = LargeSportArchive416.seed(Repository(database, LargeSportArchive416.clock), pack)
            val expected = Expected(fixture.small, fixture.goalId, LargeSportArchive416.projection(fixture.original))
            val plain = File(root, "SYNTHETIC.json")
            val encrypted = File(root, "SYNTHETIC.psbackup")
            val expectedFile = File(root, "expected.json")
            LargeSportArchive416.writePlain(fixture.small, plain)
            LargeSportArchive416.encrypt(plain, encrypted, password)
            writeAtomic(expectedFile, Codec.json.encodeToString(expected))
            val plainSha = LargeSportArchive416.sha256(plain)
            val encryptedSha = LargeSportArchive416.sha256(encrypted)
            database.close(); database = null

            database = LocalDatabase.open(target)
            assertCipher(database, target)
            var repo = Repository(database, LargeSportArchive416.clock)
            repo.restore(fixture.small) // real nonempty target, exactly as the existing 416-event host fixture
            authenticate(encrypted, root, password) { prepared -> repo.restore(prepared) }
            database.close()
            database = LocalDatabase.open(target) // independent production Room/SQLCipher connection
            assertCipher(database, target)
            repo = Repository(database, LargeSportArchive416.clock)
            authenticate(encrypted, root, password) { prepared -> repo.restore(prepared) }
            val digest = verify(database, repo, expected, pack)
            check(LargeSportArchive416.sha256(plain) == plainSha && LargeSportArchive416.sha256(encrypted) == encryptedSha)
            check(root.listFiles().orEmpty().none { it.name.startsWith("sport-restore-") }) { "PRIVATE_STAGING_NOT_REMOVED" }
            val evidence = JSONObject().put("synthetic", true).put("source", source).put("run", run)
                .put("method", actualMethod).put("pid", Process.myPid())
                .put("process_start_elapsed_ms", Process.getStartElapsedRealtime())
                .put("checkpoint_elapsed_ms", SystemClock.elapsedRealtime()).put("committed_rows", LargeSportArchive416.eventCount)
                .put("heads", 4).put("plain_bytes", plain.length()).put("encrypted_bytes", encrypted.length())
                .put("plain_sha256", plainSha).put("encrypted_sha256", encryptedSha)
                .put("expected_sha256", LargeSportArchive416.sha256(expectedFile)).put("journal_sha256", digest)
                .put("native_sqlcipher_verified", true).put("two_connections_reopened", true)
                .put("auth_staging_restore_retry_verified", true).put("elapsed_ms", SystemClock.elapsedRealtime() - started)
            if (phase == NativeLargeBackupPolicy.Phase.WRITE) {
                writeAtomic(File(root, "ready.json"), evidence.put("complete", false).toString())
                awaitCancellation() // host must observe writer PID alive, force-stop D20 and prove it absent
            }
            database.close(); database = null
            check(root.deleteRecursively()) { "SYNTHETIC_LARGE_BACKUP_CLEANUP_FAILED" }
            writeAtomic(receipt, evidence.put("complete", true).put("process_death_confirmed", false)
                .put("synthetic_files_removed", true).toString())
        } finally {
            password.fill('\u0000')
            database?.close()
            // Failure evidence is retained only inside this synthetic root. No @After reset on guard refusal.
        }
    }

    private suspend fun authenticate(encrypted: File, root: File, password: CharArray, action: suspend (Backup) -> Unit) {
        encrypted.inputStream().use { input -> BackupImportFile.capture(input, root).use { captured ->
            check(captured.encrypted)
            val prepared = captured.inspect(password, root)
            (prepared.entries as StagedEntries).use {
                check(prepared.entries.size == LargeSportArchive416.eventCount)
                action(prepared)
            }
        } }
    }

    private suspend fun verify(db: LocalDatabase, repo: Repository, expected: Expected, pack: Pack): String {
        val digest = LargeSportArchive416.verifyJournal(db, expected.small)
        check(LargeSportArchive416.projection(repo.readAmbitionPath(expected.goalId, pack)) == expected.projection)
        check(repo.currentKinds(setOf("goal")).single { it.entity == "SYNTHETIC-legacy-goal" }.payload == LargeSportArchive416.legacyJson)
        check(repo.currentKinds(setOf("raw_activity")).none { it.entity == "SYNTHETIC-heavy-history" })
        return digest
    }

    private fun assertCipher(db: LocalDatabase, context: Context) {
        val actual = db.openHelper.writableDatabase
        actual.query("PRAGMA cipher_version").use { check(it.moveToFirst() && it.getString(0).startsWith("4.")) }
        actual.query("PRAGMA cipher_integrity_check").use { check(!it.moveToFirst()) }
        actual.query("PRAGMA integrity_check").use { check(it.moveToFirst() && it.getString(0) == "ok") }
        check(actual.version == 18)
        val header = ByteArray(16)
        context.getDatabasePath(EncryptedDatabase.NAME).inputStream().use { check(it.read(header) == header.size) }
        check(!header.contentEquals("SQLite format 3\u0000".toByteArray()))
    }

    private fun readBounded(file: File, max: Long): String {
        check(file.isFile && file.length() in 1..max) { "BOUNDED_SYNTHETIC_CHECKPOINT_REQUIRED" }
        return file.readText(Charsets.UTF_8)
    }

    private fun writeAtomic(file: File, text: String) {
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try { output.write(text.toByteArray(Charsets.UTF_8)); atomic.finishWrite(output) }
        catch (error: Throwable) { atomic.failWrite(output); throw error }
    }
}

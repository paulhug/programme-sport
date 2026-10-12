package com.programmesport

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*

/** Disposable library-test UID, real production factories. Never point this at an installed user app. */
internal class NativeDurabilityHarness : AutoCloseable {
    val base: Context = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == "com.programmesport.datalocal.test") { "DISPOSABLE_TEST_UID_REQUIRED" }
    }
    val context = FixtureContext(base)
    private val references = mutableListOf<LocalDatabase>()
    var generation = 0
        private set

    @Synchronized fun open(): LocalDatabase = LocalDatabase.open(context).also { references += it; generation++ }
    fun reopen(): LocalDatabase { closeDatabases(); return open() }
    @Synchronized fun closeDatabases() { references.forEach { it.close() }; references.clear() }
    fun journal() = context.getDatabasePath(EncryptedDatabase.NAME)
    fun keyEnvelope() = File(context.noBackupFilesDir, DatabaseKeyStore.FILE)
    fun keystore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    fun assertEncrypted(file: File = journal()) {
        assertTrue(file.length() > 16)
        assertFalse(file.inputStream().use { it.readNBytes(16) }.contentEquals("SQLite format 3\u0000".toByteArray()))
        assertFalse(String(file.readBytes(), Charsets.ISO_8859_1).contains("SYNTHETIC_PRIVATE_MARKER"))
    }
    fun assertNoPlaintextFiles() {
        context.fixtureRoot.walkTopDown().filter { it.isFile }.forEach {
            assertFalse("Sensitive fixture in ${it.name}", String(it.readBytes(), Charsets.ISO_8859_1).contains("SYNTHETIC_PRIVATE_MARKER"))
        }
        assertFalse(context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
    }
    fun measure(name: String, iterations: Int = 1, block: () -> Unit) {
        val samples = (1..iterations).map { val start = SystemClock.elapsedRealtimeNanos(); block(); (SystemClock.elapsedRealtimeNanos()-start)/1_000_000.0 }.sorted()
        // Deliberately no identifiers, payload, key, coordinates or wall-clock dates.
        NativeDurabilityMetrics.add(name,samples)
        android.util.Log.i("NativeDurability", "operation=$name api=${Build.VERSION.SDK_INT} abi=${Build.SUPPORTED_ABIS.first()} samples=${samples.size} median_ms=${samples[samples.size/2]}")
    }
    override fun close() {
        closeDatabases()
        check(!context.fixtureRoot.exists() || context.fixtureRoot.deleteRecursively()) { "FIXTURE_CLEANUP_FAILED" }
        keystore().deleteEntry(DatabaseKeyStore.ALIAS)
        keystore().deleteEntry("programme-sport-health-data-wrap-v1")
        keystore().deleteEntry("programme-sport-offline-maps-v1")
    }

    /** Same production filenames/AAD/key architecture; only filesystem root is isolated. */
    class FixtureContext(base: Context) : ContextWrapper(base) {
        val fixtureRoot = File(base.noBackupFilesDir, "native-durability-fixture").apply { mkdirs() }
        override fun getApplicationContext(): Context = this
        override fun getNoBackupFilesDir() = File(fixtureRoot, "no-backup").apply { mkdirs() }
        override fun getDatabasePath(name: String) = if(File(name).isAbsolute) File(name)
            else File(File(fixtureRoot, "databases").apply { mkdirs() }, name)
        override fun deleteDatabase(name: String): Boolean {
            val file = getDatabasePath(name)
            return listOf("", "-wal", "-shm", "-journal").all { suffix -> File(file.path+suffix).let { !it.exists() || it.delete() } }
        }
    }
}

internal object NativeDurabilityMetrics {
    private val values=org.json.JSONArray()
    @Synchronized fun add(name: String,samples: List<Double>) {
        require(name.matches(Regex("[a-z0-9_]+")))
        values.put(org.json.JSONObject().put("operation",name).put("samples_ms",org.json.JSONArray(samples)).put("median_ms",samples[samples.size/2]))
    }
    @Synchronized fun snapshot() = org.json.JSONArray(values.toString())
}

internal suspend fun Repository.seedNativeTurn(id: String = "native-turn", thread: String = "native-thread") = run {
    val turn = AssistantTurn(id, thread, 1000, "SYNTHETIC_PRIVATE_MARKER question", "SYNTHETIC_PRIVATE_MARKER answer", "fixture")
    commitAssistantTurn(beginAssistantCommit(thread), turn)
    turn
}

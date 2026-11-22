package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.CloudBudgetLedger
import com.programmesport.CloudBudgetState
import java.io.File
import java.nio.file.Files
import java.security.GeneralSecurityException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/**
 * Real Android AtomicFile, software AES/GCM and production budget ledger/store, in a fresh SYNTHETIC directory.
 * Public fixture key only: no AndroidKeyStore, app budget, provider, account, transport, settings or repository.
 * This does not qualify hardware Keystore, process death or a remote provider's accounting.
 */
@RunWith(AndroidJUnit4::class)
class NativeCloudBudgetDeviceTest {
    companion object {
        const val SUITE = "com.programmesport.adaptive.NativeCloudBudgetDeviceTest"
        const val METHOD = "syntheticAtomicBudgetCasReservationsCapReopenAndTamperAreFailClosed"
        const val OPT_IN = "nativeD20CloudBudgetFixture"
        const val OPT_IN_VALUE = "synthetic-cas-reserve-cap-reopen-tamper-v1"
        private const val PREFIX = "SYNTHETIC-native-cloud-budget-"
        private const val BASENAME = "SYNTHETIC-cloud-budget-v1"
    }

    private var selectedClass = ""
    private var selectedMethod = ""
    @get:Rule val exactSelection = TestRule { body, description ->
        selectedClass = description.className
        selectedMethod = description.methodName
        body
    }

    @Test fun syntheticAtomicBudgetCasReservationsCapReopenAndTamperAreFailClosed() {
        val args = InstrumentationRegistry.getArguments()
        check(selectedClass == SUITE && selectedMethod == METHOD && args.getString("class") == "$SUITE#$METHOD" &&
            args.getString(OPT_IN) == OPT_IN_VALUE) { "D20_CLOUD_BUDGET_EXACT_SELECTION_AND_OPT_IN_REQUIRED" }
        // Installed source, app/test pair, signature, UID and marker, with no Debug fallback or fixture initialization.
        requireNativeD20Fixture()

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext
        val parent = target.noBackupFilesDir.canonicalFile
        check(parent.isDirectory) { "ADMITTED_NO_BACKUP_DIRECTORY_REQUIRED" }
        // There is deliberately no @After: refusal above cannot create or clean any fixture.
        val root = Files.createTempDirectory(parent.toPath(), PREFIX).toFile().canonicalFile
        check(root.parentFile == parent && root.name.startsWith(PREFIX)) { "SYNTHETIC_FIXTURE_PATH_REQUIRED" }
        var failure: Throwable? = null
        try {
            check(root.listFiles()?.isEmpty() == true) { "FRESH_SYNTHETIC_DIRECTORY_REQUIRED" }
            val context = object : ContextWrapper(target) {
                override fun getNoBackupFilesDir(): File = root
                override fun getApplicationContext(): Context = this
            }
            // Public bytes 00..1f, explicitly injected; the store's production budgetKey callback is never selected.
            val publicFixtureKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
            fun store() = EncryptedCloudBudgetStore(context, name = BASENAME, key = { publicFixtureKey })
            val firstStore = store()
            val secondStore = store()
            val clock = Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"), ZoneOffset.UTC)
            val firstLedger = CloudBudgetLedger(firstStore, clock)
            val secondLedger = CloudBudgetLedger(secondStore, clock)
            val base = File(root, BASENAME)

            assertEquals(CloudBudgetState(), firstStore.read())
            assertEquals(firstStore.read(), secondStore.read())
            assertFalse(firstStore.compareAndSet("SYNTHETIC-wrong-revision",
                CloudBudgetState(revision = "SYNTHETIC-uncommitted", ceilingMicros = 9_000_000)))
            assertFalse("A rejected initial CAS must not create the budget file", base.exists())

            firstLedger.setCeiling(5_000_000)
            val ceiling = secondStore.read()
            assertEquals(5_000_000L, ceiling.ceilingMicros)
            assertEquals("2026-11", ceiling.period)
            assertTrue(ceiling.reservations.isEmpty())
            val freshCas = ceiling.copy(revision = "SYNTHETIC-reviewed-cas")
            assertTrue(secondStore.compareAndSet(ceiling.revision, freshCas))
            assertEquals("A true CAS must already be readable by the other instance", freshCas, firstStore.read())

            val firstReservation = firstLedger.reserve(4_000_000)
            val held = secondLedger.snapshot()
            assertEquals(4_000_000L, held.reservations.getValue(firstReservation).maximumMicros)
            assertEquals("2026-11", held.reservations.getValue(firstReservation).period)
            assertEquals(firstLedger.snapshot(), held)
            val beforeRejection = base.readBytes()
            assertTrue(beforeRejection.size in 28..512 * 1024)
            assertFalse(beforeRejection.toString(Charsets.UTF_8).contains("ceilingMicros"))
            assertFalse(secondStore.compareAndSet(freshCas.revision,
                freshCas.copy(revision = "SYNTHETIC-stale-cas-must-not-win")))
            assertThrows(IllegalArgumentException::class.java) { secondLedger.reserve(2_000_000) }
            assertEquals(held, firstLedger.snapshot())
            assertArrayEquals("Rejected stale CAS/over-cap reservation must not rewrite ciphertext", beforeRejection, base.readBytes())

            val lastHeadroom = secondLedger.reserve(1_000_000)
            val full = firstLedger.snapshot()
            assertEquals(setOf(firstReservation, lastHeadroom), full.reservations.keys)
            assertEquals(5_000_000L, full.reservations.values.sumOf { it.maximumMicros })
            assertThrows(IllegalArgumentException::class.java) { firstLedger.reserve(1) }
            assertEquals(full, CloudBudgetLedger(store(), clock).snapshot())
            assertFalse(File(root, "$BASENAME.bak").exists())
            assertFalse(File(root, "$BASENAME.new").exists())

            // Real on-disk tag alteration: neither an existing instance nor a fresh ledger may reset it to an empty budget.
            val changed = base.readBytes()
            changed[changed.lastIndex] = (changed.last().toInt() xor 1).toByte()
            base.writeBytes(changed)
            assertThrows(GeneralSecurityException::class.java) { firstStore.read() }
            assertThrows(GeneralSecurityException::class.java) { CloudBudgetLedger(store(), clock).snapshot() }
            assertThrows(GeneralSecurityException::class.java) { secondLedger.reserve(1) }
            assertArrayEquals("A refused read/reservation must not repair corrupted ciphertext", changed, base.readBytes())
            beforeRejection.fill(0)
            changed.fill(0)
        } catch (error: Throwable) {
            failure = error
            throw error
        } finally {
            // Only this admitted fresh root and AtomicFile's three exact names can be removed; never recursive app cleanup.
            try {
                check(root.parentFile?.canonicalFile == parent && root.name.startsWith(PREFIX))
                for (name in listOf(BASENAME, "$BASENAME.new", "$BASENAME.bak")) {
                    val file = File(root, name)
                    if (file.exists()) check(file.isFile && file.delete()) { "SYNTHETIC_BUDGET_FILE_CLEANUP_FAILED" }
                }
                check(root.listFiles()?.isEmpty() == true && root.delete()) { "SYNTHETIC_BUDGET_DIRECTORY_CLEANUP_FAILED" }
            } catch (cleanup: Throwable) {
                if (failure != null) failure.addSuppressed(cleanup) else throw cleanup
            }
        }
        instrumentation.sendStatus(0, Bundle().apply {
            putString("native_cloud_budget_contract", OPT_IN_VALUE)
            putBoolean("synthetic_files_removed", true)
            putBoolean("software_fixture_key_only", true)
            putBoolean("app_budget_or_provider_accessed", false)
            putBoolean("keystore_or_process_death_qualified", false)
        })
    }
}

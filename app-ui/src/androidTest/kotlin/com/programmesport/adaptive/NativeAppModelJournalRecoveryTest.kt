package com.programmesport.adaptive

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/**
 * Real D20 Application/VM/private encrypted owner. Standalone disposable D20 data case:
 * refuses any pre-existing journal or recovery archive, and never resets on refusal/failure.
 * Direct VM confirmation is deliberately NOT a system/biometric-authentication qualification.
 */
@RunWith(AndroidJUnit4::class)
class NativeAppModelJournalRecoveryTest {
    companion object {
        const val SUITE = "com.programmesport.adaptive.NativeAppModelJournalRecoveryTest"
        const val METHOD = "syntheticPrivateJournalVmPreviewRestoreReopenReturnAndPurge"
        const val OPT_IN = "nativeD20AppModelJournalRecoveryFixture"
        const val OPT_IN_VALUE = "synthetic-empty-journal-recovery-and-purge-v1"
    }

    private var selectedClass = ""
    private var selectedMethod = ""
    @get:Rule val exactSelection = TestRule { body, description ->
        selectedClass = description.className
        selectedMethod = description.methodName
        body
    }

    @Test fun syntheticPrivateJournalVmPreviewRestoreReopenReturnAndPurge() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        check(selectedClass == SUITE && selectedMethod == METHOD && args.getString("class") == "$SUITE#$METHOD" &&
            args.getString(OPT_IN) == OPT_IN_VALUE) { "D20_APP_MODEL_RECOVERY_EXACT_SELECTION_AND_OPT_IN_REQUIRED" }
        val run = args.getString("nativeAppModelRecoveryRun").orEmpty()
        check(run.isNotEmpty() && UUID.fromString(run).toString() == run) { "CANONICAL_SYNTHETIC_RUN_ID_REQUIRED" }
        // Installed source, app/test pair, signature, UID and marker before any repository/key access.
        requireNativeD20Fixture()
        val app = instrumentation.targetContext.applicationContext as SportApplication
        check(app.javaClass == SportApplication::class.java) { "PRODUCTION_SPORT_APPLICATION_REQUIRED" }
        val receipt = File(app.filesDir, "native-appmodel-journal-recovery-$run.json")
        check(!receipt.exists()) { "EXISTING_RECOVERY_RUN_REFUSED" }
        val repo = app.repo
        check(repo.backup().entries.isEmpty() && repo.automaticJournalBackups().isEmpty()) {
            "EMPTY_DISPOSABLE_D20_JOURNAL_AND_RECOVERY_REQUIRED_NO_RESET_PERFORMED"
        }

        val idA = "SYNTHETIC-native-vm-recovery-$run-A"
        val idB = "SYNTHETIC-native-vm-recovery-$run-B"
        val owned = setOf(idA, idB)
        fun activity(id: String, at: Long) = Activity(id, "walk", at, "UTC", duration = 120,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC native recovery", at = at)))
        repo.put("activity", idA, Codec.json.encodeToString(activity(idA, 1_700_000_000_000L)), 1_700_000_000_000L)
        val a = repo.backup()
        repo.put("activity", idB, Codec.json.encodeToString(activity(idB, 1_700_000_000_001L)), 1_700_000_000_001L)
        val b = repo.backup()
        check(a.entries.size == 1 && b.entries.size == 2)
        repo.restore(a)
        val pointB = repo.automaticJournalBackups().single()
        repo.restore(b)
        val pointA = repo.automaticJournalBackups().single { it.id != pointB.id }

        val models = ViewModelStore()
        lateinit var vm: AppModel
        instrumentation.runOnMainSync {
            vm = ViewModelProvider(models, ViewModelProvider.AndroidViewModelFactory.getInstance(app))[AppModel::class.java]
        }
        suspend fun ready() {
            withTimeout(30_000) { while (vm.busy.value || !vm.state.value.loaded) delay(20) }
            instrumentation.waitForIdleSync()
        }
        suspend fun action(block: () -> Unit) {
            ready()
            instrumentation.runOnMainSync { check(!vm.busy.value); block() }
            ready()
        }
        suspend fun exact(expected: List<Entry>) {
            val current = repo.backup().entries
            check(current.all { it.kind == "activity" && it.entity in owned }) { "FOREIGN_D20_DATA_REFUSED" }
            assertEquals(expected, current)
        }
        fun closed(entries: List<Entry>) {
            assertTrue("Discarded authenticated preview must reject reads",
                runCatching { entries[0] }.exceptionOrNull() is IllegalStateException)
        }
        try {
            ready()
            exact(b.entries)
            val epoch = vm.dataEpoch.value
            action { vm.loadJournalRecovery() }
            assertNull(vm.journalRecoveryError.value)
            assertTrue(requireNotNull(vm.journalRecoveryPoints.value).any { it.id == pointA.id })
            exact(b.entries)
            assertEquals(epoch, vm.dataEpoch.value)

            action { vm.inspectJournalRecovery(pointA.id) }
            val firstPreview = requireNotNull(vm.prepared.value)
            assertEquals(a.entries, firstPreview.entries.toList())
            action { vm.inspectJournalRecovery(pointA.id) }
            closed(firstPreview.entries)
            val confirmedPreview = requireNotNull(vm.prepared.value)
            assertEquals(a.entries, confirmedPreview.entries.toList())
            exact(b.entries)
            assertEquals(epoch, vm.dataEpoch.value)
            val priorIds = repo.automaticJournalBackups().map { it.id }.toSet()

            // This is an explicit test-only VM confirmation, not the protected system-auth UI.
            action { vm.restore() }
            exact(a.entries)
            assertNull(vm.prepared.value)
            closed(confirmedPreview.entries)
            assertEquals(epoch + 1, vm.dataEpoch.value)
            val priorB = repo.automaticJournalBackups().single { it.id !in priorIds }
            assertEquals(2, priorB.entryCount)
            LocalDatabase.open(app).let { second ->
                try {
                    second.openHelper.readableDatabase.query("PRAGMA cipher_version").use {
                        assertTrue(it.moveToFirst() && it.getString(0).startsWith("4."))
                    }
                    assertEquals(a.entries, Repository(second).backup().entries)
                    assertTrue(Repository(second).automaticJournalBackups().any { it.id == priorB.id })
                } finally { second.close() }
            }

            action { vm.loadJournalRecovery() }
            action { vm.inspectJournalRecovery(priorB.id) }
            assertEquals(b.entries, requireNotNull(vm.prepared.value).entries.toList())
            exact(a.entries)
            action { vm.restore() }
            exact(b.entries)
            assertEquals(epoch + 2, vm.dataEpoch.value)

            action { vm.loadJournalRecovery() }
            action { vm.inspectJournalRecovery(pointA.id) }
            val purgedPreview = requireNotNull(vm.prepared.value)
            assertEquals(a.entries, purgedPreview.entries.toList())
            exact(b.entries) // No purge unless the current journal still belongs exclusively to this run.
            action { vm.reset() }
            assertTrue(repo.backup().entries.isEmpty())
            assertTrue(repo.automaticJournalBackups().isEmpty())
            assertNull(vm.prepared.value)
            closed(purgedPreview.entries)
            val afterPurge = vm.dataEpoch.value
            action { vm.loadJournalRecovery() }
            assertTrue(requireNotNull(vm.journalRecoveryPoints.value).isEmpty())
            action { vm.inspectJournalRecovery(pointA.id) }
            assertNotNull(vm.journalRecoveryError.value)
            assertNull(vm.prepared.value)
            action { vm.restore() }
            assertTrue(repo.backup().entries.isEmpty())
            assertEquals(afterPurge, vm.dataEpoch.value)
            receipt.writeText(JSONObject().put("synthetic", true).put("source", args.getString("nativeSourceSha"))
                .put("run", run).put("application", app.javaClass.name).put("private_production_owner", true)
                .put("consultation_and_preview_no_mutation", true).put("vm_restore_and_previous_state", true)
                .put("independent_sqlcipher_reopen", true).put("purge_invalidates_preview", true)
                .put("direct_vm_confirmation", true).put("system_authentication_verified", false)
                .put("biometric_ui_verified", false).toString())
        } finally {
            // No @After/reset on refusal or failure; leave synthetic failure evidence for inspection.
            instrumentation.runOnMainSync { models.clear() }
        }
    }
}

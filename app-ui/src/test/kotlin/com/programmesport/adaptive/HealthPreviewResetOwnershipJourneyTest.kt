package com.programmesport.adaptive

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real dialog/scope disposal, VM reset admission and Room; only provider cleanup and hardware keys are fixtures. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1000dp", application = OutdoorResetAdmissionApplication::class,
    shadows = [ShadowResetHealthArchivePurge::class, ShadowResetOfflineMapPurge::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthPreviewResetOwnershipJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val owner = RestoreBackupOwnerRule()

    @Test fun aClosedRefreshingDialogCannotKeepItsExistingPreviewAfterAnAdmittedResetAndCancelledJobCompletion() {
        val activity = compose.activity
        val app = activity.application as OutdoorResetAdmissionApplication
        WorkManagerTestInitHelper.initializeTestWorkManager(app,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        TestHealthGateway.reset()
        val access = HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.WEIGHT))
        TestHealthGateway.respond = { access }
        val model = ViewModelProvider(activity)[AppModel::class.java]
        val db = app.fixtureJournalDatabase
        val entered = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val oldJob = AtomicReference<Job?>()
        val armed = AtomicBoolean(false)
        var showHealth by mutableStateOf(true)
        var mounts = 0
        var disposals = 0
        val auth = ProtectedActionAuthentication(activity) { fail("The existing admitted VM reset boundary is used, not authentication") }
        val at = 1_789_560_000_000L
        val record = HealthImport.observation(HealthCategory.WEIGHT, "record/reset-pending", "weight", 80.0,
            "kg", at, "UTC", "SYNTHETIC provider", at)
        fun resetFromDataScreen() {
            compose.onNodeWithText("Réinitialiser toutes les données locales").performScrollTo().assertIsDisplayed().performClick()
        }
        try {
            owner.attach(db)
            // Same encrypted store already referenced by model.health; replace its Android key supplier only.
            val delegate = SportApplication::class.java.getDeclaredField("healthStore\$delegate")
                .apply { isAccessible = true }.get(app) as Lazy<*>
            val store = delegate.value as EncryptedHealthSyncStore
            val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            EncryptedHealthSyncStore::class.java.getDeclaredField("cipher").apply { isAccessible = true }
                .set(store, HealthSyncCipher { key })
            compose.repositoryFixture {
                model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), Settings()), at)
                val checkpoint = store.load()
                store.save(checkpoint.revision, HealthSyncState(records = listOf(record),
                    selected = setOf(HealthCategory.WEIGHT), window = HealthWindow(at - 1, at + 1, "UTC"), checkedAt = at + 1))
                model.health.refresh()
            }
            assertEquals(listOf(record), requireNotNull(model.health.state.value.review).records)
            compose.setContent { MaterialTheme {
                val state by model.state.collectAsState()
                val epoch by model.dataEpoch.collectAsState()
                key(epoch) {
                    if (showHealth) {
                        DisposableEffect(Unit) { mounts++; onDispose { disposals++ } }
                        HealthConnectScreen(model.health, report = model::reportScreenFailure, dismiss = { showHealth = false })
                    } else DataManagementScreen(model, state, auth, back = { showHealth = true },
                        openBackup = {}, openCsvExport = {}, openRestore = {}, openReset = { model.reset() }, openHealthBackup = {})
                }
            } }
            compose.awaitOrDump("the actual Health dialog already contains its recorded preview", 20_000) {
                model.state.value.loaded && !model.busy.value && !model.health.state.value.busy &&
                    model.health.state.value.review?.records == listOf(record)
            }
            compose.waitForIdle()
            val preview = requireNotNull(model.health.state.value.review)
            val before = compose.repositoryFixture { model.repo.backup().entries }
            TestHealthGateway.respond = {
                if (armed.compareAndSet(true, false)) {
                    oldJob.set(requireNotNull(currentCoroutineContext()[Job]))
                    entered.complete(Unit)
                    try { awaitCancellation() }
                    finally {
                        cancelled.complete(Unit)
                        // Cancellation has happened; retain cleanup without ever returning a successful access result.
                        withContext(NonCancellable) { release.await() }
                    }
                }
                access
            }
            armed.set(true)
            compose.onNodeWithText("Actualiser les autorisations").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("the real dialog refresh is suspended with its existing preview", 15_000) {
                entered.isCompleted && model.health.state.value.busy
            }
            assertSame(preview, model.health.state.value.review)
            compose.onNodeWithText("Fermer").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithText("Gestion des données").assertExists()
            compose.awaitOrDump("dialog disposal cancelled its actual refresh but provider cleanup is still retained", 15_000) {
                cancelled.isCompleted && oldJob.get()?.isCancelled == true && oldJob.get()?.isCompleted == false && disposals == 1
            }
            assertEquals(1, mounts)
            assertTrue(model.health.state.value.busy)

            // A refused reset must leave the still-current preview and canonical history alone.
            compose.repositoryFixture { app.outdoorRecording.start(OutdoorKind.WALK, "SYNTHETIC reset refusal", null, null, true, true) }
            val epochBefore = model.dataEpoch.value
            resetFromDataScreen()
            compose.awaitOrDump("the actual active-recording reset is refused", 20_000) {
                !model.busy.value && model.message.value == "Termine ou abandonne l'enregistrement de sortie avant de réinitialiser les données."
            }
            assertEquals(epochBefore, model.dataEpoch.value)
            assertSame(preview, model.health.state.value.review)
            assertEquals(before, compose.repositoryFixture { model.repo.backup().entries })
            compose.repositoryFixture { app.outdoorRecording.finish() }

            resetFromDataScreen()
            compose.awaitOrDump("the real reset is admitted and erases the canonical journal", 20_000) {
                !model.busy.value && model.dataEpoch.value == epochBefore + 1
            }
            assertTrue(compose.repositoryFixture { model.repo.current() }.isEmpty())
            assertSame(model, ViewModelProvider(activity)[AppModel::class.java])
            assertTrue(model.health.state.value.busy)
            assertFalse(requireNotNull(oldJob.get()).isCompleted)
            release.complete(Unit)
            compose.awaitOrDump("the cancelled old refresh finishes fully, not just its UI disposal", 15_000) { oldJob.get()?.isCompleted == true }
            compose.waitForIdle()
            assertFalse(model.health.state.value.busy)
            assertNull("An admitted erasure must clear the already-present RAM preview even when discard ran during cancellation cleanup", model.health.state.value.review)
            assertTrue(compose.repositoryFixture { model.repo.current() }.isEmpty())
        } finally {
            release.complete(Unit)
            try {
                oldJob.get()?.cancel()
                compose.awaitOrDump("synthetic provider cleanup completes") { oldJob.get()?.isCompleted != false }
            } finally {
                try {
                    runBlocking {
                        if (app.outdoorRecording.state.value.phase in setOf(OutdoorRecordingPhase.RECORDING, OutdoorRecordingPhase.PAUSED, OutdoorRecordingPhase.INTERRUPTED))
                            app.outdoorRecording.finish()
                    }
                } finally {
                    try { compose.runOnIdle { activity.viewModelStore.clear() } }
                    finally { try { db.close() } finally { TestHealthGateway.reset() } }
                }
            }
        }
    }
}

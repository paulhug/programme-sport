package com.programmesport.adaptive

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.OutingPersistence
import com.programmesport.outing.OutingStore
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/** Real encrypted draft store with software key; only the recording port is a memory fixture. */
class AmbitionResetApplication : TestSportApplication() {
    private val draftKey by lazy { KeyGenerator.getInstance("AES").apply { init(256) }.generateKey() }
    internal val draftStore by lazy { EncryptedAmbitionDraftStore(this) { draftKey } }
    internal var draftFactoryCalls = 0
    internal val draftLoadsFinished = java.util.concurrent.atomic.AtomicInteger()
    internal override fun createAmbitionDraftPersistence(): AmbitionDraftPersistence {
        draftFactoryCalls++
        return object : AmbitionDraftPersistence {
            override fun load(): AmbitionDraft? = draftStore.load().also { draftLoadsFinished.incrementAndGet() }
            override fun save(draft: AmbitionDraft) = draftStore.save(draft)
            override fun clear() = draftStore.clear()
        }
    }
    internal fun reopenedDraftStore() = EncryptedAmbitionDraftStore(this) { draftKey }
    override fun createOutingStore() = OutingStore(object : OutingPersistence {
        private val data = linkedMapOf<String, List<String>>()
        override fun append(id: String, line: String) { data[id] = data[id].orEmpty() + line }
        override fun lines(id: String) = data[id].orEmpty()
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
    })
}

/** Actual admitted VM reset boundary reached through Gestion des données; no authentication claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1000dp", application = AmbitionResetApplication::class,
    shadows = [ShadowResetHealthArchivePurge::class, ShadowResetOfflineMapPurge::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionDraftResetOwnershipTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val owner = RestoreBackupOwnerRule()

    @Test fun aRefusedResetKeepsTheDraftButAnAdmittedResetErasesItInTheSameVmAndOnDisk() {
        val activity = compose.activity
        val app = activity.application as AmbitionResetApplication
        val vm = ViewModelProvider(activity)[AppModel::class.java]
        val atelier = vm.ambitionAtelier
        val phrase = "Courir un marathon en 3 h 30 l’an prochain"
        val auth = ProtectedActionAuthentication(activity) { fail("Authentication is outside this admitted reset boundary") }
        fun reset() = compose.onNodeWithText("Réinitialiser toutes les données locales").performScrollTo().performClick()
        try {
            owner.attach(app.fixtureJournalDatabase)
            compose.setContent { MaterialTheme {
                val state by vm.state.collectAsState()
                DataManagementScreen(vm, state, auth, back = {}, openBackup = {}, openCsvExport = {},
                    openRestore = {}, openReset = { vm.reset() }, openHealthBackup = {})
            } }
            compose.awaitOrDump("actual VM ready") { vm.state.value.loaded && !vm.busy.value }
            compose.runOnIdle { atelier.edit(phrase) }
            compose.awaitOrDump("the actual encrypted draft save has finished") {
                ReflectionHelpers.getField<Job?>(atelier, "persistence")?.isCompleted == true
            }
            assertEquals(phrase, atelier.presentation.value.phrase)
            assertEquals(phrase, compose.repositoryFixture { app.draftStore.load()?.phrase })
            val before = compose.repositoryFixture { vm.repo.backup().entries }
            compose.repositoryFixture { app.outdoorRecording.start(OutdoorKind.WALK, "SYNTHETIC reset refusal", null, null, true, true) }
            val epoch = vm.dataEpoch.value
            reset()
            compose.awaitOrDump("active recording refuses the real reset") {
                !vm.busy.value && vm.message.value == "Termine ou abandonne l'enregistrement de sortie avant de réinitialiser les données."
            }
            assertEquals(epoch, vm.dataEpoch.value)
            assertEquals(phrase, atelier.presentation.value.phrase)
            assertEquals(phrase, compose.repositoryFixture { app.draftStore.load()?.phrase })
            assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries })
            compose.repositoryFixture { app.outdoorRecording.finish() }
            reset()
            compose.awaitOrDump("reset commits and changes the form epoch") { !vm.busy.value && vm.dataEpoch.value == epoch + 1 }
            assertSame(vm, ViewModelProvider(activity)[AppModel::class.java])
            assertTrue(compose.repositoryFixture { vm.repo.current() }.isEmpty())
            assertEquals("An admitted reset must erase the existing atelier presentation", "", atelier.presentation.value.phrase)
            assertNull("An admitted reset must erase the durable encrypted draft", compose.repositoryFixture { app.draftStore.load() })
            assertNull(atelier.action.value)
            assertNull(atelier.adoptedGoalId.value)
            assertNull(atelier.configuration.value)
            val reopenedStore = app.reopenedDraftStore()
            assertNotSame(app.draftStore, reopenedStore)
            assertNull("A new encrypted store instance must not recover the erased phrase", compose.repositoryFixture { reopenedStore.load() })
            val next = "Courir 10 km après la réinitialisation"
            compose.runOnIdle { atelier.edit(next) }
            compose.awaitOrDump("the same controller can durably save a new explicit draft after reset") {
                ReflectionHelpers.getField<Job?>(atelier, "persistence")?.isCompleted == true
            }
            assertEquals(next, atelier.presentation.value.phrase)
            assertEquals(next, compose.repositoryFixture { app.draftStore.load()?.phrase })
            assertTrue(compose.repositoryFixture { vm.repo.current() }.isEmpty())
        } finally {
            try {
                runBlocking {
                    if (app.outdoorRecording.state.value.phase in setOf(OutdoorRecordingPhase.RECORDING, OutdoorRecordingPhase.PAUSED, OutdoorRecordingPhase.INTERRUPTED)) app.outdoorRecording.finish()
                }
            } finally {
                compose.runOnIdle { activity.viewModelStore.clear() }
            }
        }
    }

    @Test fun anAdmittedResetAlsoErasesTheEncryptedDraftBeforeTheAtelierWasEverOpened() {
        val activity = compose.activity
        val app = activity.application as AmbitionResetApplication
        val vm = ViewModelProvider(activity)[AppModel::class.java]
        val phrase = "SYNTHETIC private ambition before first opening"
        val auth = ProtectedActionAuthentication(activity) { fail("Authentication is outside this admitted reset boundary") }
        try {
            owner.attach(app.fixtureJournalDatabase)
            compose.repositoryFixture { app.draftStore.save(AmbitionDraft(phrase, "UNDERSTOOD", false)) }
            assertEquals(phrase, compose.repositoryFixture { app.reopenedDraftStore().load()?.phrase })
            assertEquals(0, app.draftFactoryCalls)
            assertEquals(0, app.draftLoadsFinished.get())
            compose.setContent { MaterialTheme {
                val state by vm.state.collectAsState()
                DataManagementScreen(vm, state, auth, back = {}, openBackup = {}, openCsvExport = {},
                    openRestore = {}, openReset = { vm.reset() }, openHealthBackup = {})
            } }
            compose.awaitOrDump("actual VM ready without opening the atelier") { vm.state.value.loaded && !vm.busy.value }
            val epoch = vm.dataEpoch.value
            compose.onNodeWithText("Réinitialiser toutes les données locales").performScrollTo().performClick()
            compose.awaitOrDump("admitted reset changes the form epoch") { !vm.busy.value && vm.dataEpoch.value == epoch + 1 }
            assertTrue(compose.repositoryFixture { vm.repo.current() }.isEmpty())
            assertEquals("Reset must not load a private draft merely to erase it", 0, app.draftLoadsFinished.get())
            assertNull("Even an unopened atelier's durable draft must be erased", compose.repositoryFixture { app.reopenedDraftStore().load() })
            lateinit var atelier: AmbitionAtelierController
            compose.runOnIdle { atelier = vm.ambitionAtelier }
            compose.awaitOrDump("the first real atelier load completes against the erased store") { app.draftLoadsFinished.get() == 1 }
            compose.waitForIdle()
            assertEquals("", atelier.presentation.value.phrase)
            assertNull(atelier.action.value)
            assertNull(atelier.configuration.value)
            assertSame(vm, ViewModelProvider(activity)[AppModel::class.java])
        } finally { compose.runOnIdle { activity.viewModelStore.clear() } }
    }

}

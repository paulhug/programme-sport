package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class EquipmentReferenceReceiptJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val restoration = StateRestorationTester(compose)
    private val pack = ContentPack.load()
    @After fun dispose() { compose.runOnIdle { models.clear() } }
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 30_000, predicate)
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun saveAction() = compose.onNodeWithText("Enregistrer").performScrollTo().captureApplicationClick()
    private fun model(initial: Equipment, canonical: Equipment?): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>()); models.put("equipment", vm)
        if (canonical != null) compose.repositoryFixture { vm.repo.saveEquipment(null, canonical) }
        restoration.setContent {
            val state by vm.state.collectAsState()
            var open by rememberSaveable { mutableStateOf(true) }
            MaterialTheme {
                if (!state.loaded) Text("CURRENT-EQUIPMENT-INVENTORY-LOADING")
                else if (open) EquipmentFormWithReceipt(initial, canonical, state.equipment.singleOrNull { it.id == initial.id },
                    dismiss = { open = false }) { expected, value, failed, accepted ->
                    vm.saveEquipment(expected, value, onError = failed, onSaved = accepted)
                } else Text("CURRENT-EQUIPMENT-EDITOR-CLOSED")
            }
        }
        // The production StateFlow starts while subscribed. Render its real collector
        // before waiting, and never open the source-bound form on the empty loading state.
        ready("canonical inventory loaded") { vm.state.value.loaded && vm.state.value.equipment.singleOrNull { it.id == initial.id } == canonical }
        return vm
    }
    @Test fun firstCatalogueReferenceRequiresExplicitTareAndVerificationThenDoubleSaveAndRotationCreateOneCanonicalHead() {
        val seed = pack.equipment.first { it.kind == LoadKind.BAR_TOTAL }.copy(confirmed = false)
        val vm = model(seed, null)
        field("Poids de la barre seule (kg)", "15")
        compose.onNodeWithTag("choice-Saisie des charges").performScrollTo().performClick()
        compose.onNodeWithText("Liste de charges précises").performClick()
        field("Totaux disponibles, barre comprise, séparés par ;", "15 ; 35,125 ; 47,375")
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff().performClick()
        assertTrue(vm.state.value.equipment.isEmpty())
        val mutex = ReflectionHelpers.getField<Mutex>(vm.repo, "mutex"); val owner = Any(); var held = false
        try {
            compose.repositoryFixture { mutex.lock(owner); held = true }
            val old = saveAction()
            compose.runOnIdle { old(); old() }
            ready("actual first write queued") { vm.busy.value }
            restoration.emulateSavedInstanceStateRestore()
            mutex.unlock(owner); held = false
            ready("actual receipt closes current rotated editor") {
                compose.onAllNodesWithText("CURRENT-EQUIPMENT-EDITOR-CLOSED").fetchSemanticsNodes().isNotEmpty()
            }
            val saved = vm.state.value.equipment.single()
            assertEquals(seed.copy(tare = 15.0, values = listOf(15.0, 35.125, 47.375), minKg = null, maxKg = null, confirmed = true), saved)
            assertEquals(1, compose.repositoryFixture { vm.repo.backup().entries.count { it.kind == "equipment" && it.entity == seed.id } })
            compose.runOnIdle { old() }
            assertEquals(1, vm.state.value.equipment.size)
            assertTrue(vm.state.value.goals.isEmpty()); assertTrue(vm.state.value.activities.isEmpty()); assertTrue(vm.state.value.tests.isEmpty())
            assertTrue(vm.state.value.sessions.isEmpty())
        } finally { if (held) mutex.unlock(owner) }
    }
    @Test fun anOldPairSaveCannotOverwriteTheMachineDefinitionAcceptedByExplicitReloadAndFreshSaveUsesTheNewRawSource() {
        val source = pack.equipment.first { it.kind == LoadKind.PAIR }.copy(name = "SYNTHETIC référence", values = listOf(10.125, 20.375),
            tare = null, minKg = null, maxKg = null, confirmed = true, source = "import")
        val vm = model(source, source)
        field("Masses disponibles par main, séparées par ;", "11,125 ; 22,375")
        val old = saveAction()
        val fresh = source.copy(kind = LoadKind.MACHINE, values = listOf(30.125, 50.375))
        compose.repositoryFixture { vm.repo.saveEquipment(source, fresh) }
        ready("concurrent definition received") { vm.state.value.equipment.singleOrNull() == fresh }
        ready("source conflict shown") { compose.onAllNodesWithTag("journal-form-source-changed").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Garder mon brouillon").performClick()
        compose.onNodeWithText("Masses disponibles par main, séparées par ;").performScrollTo().assertTextContains("11,125 ; 22,375")
        val stale = saveAction(); compose.runOnIdle { stale() }
        compose.onNodeWithTag("journal-form-source-changed").assertExists()
        assertEquals(fresh, vm.state.value.equipment.single())
        compose.onNodeWithText("Recharger la version actuelle").performClick()
        compose.onNodeWithText("Charges affichées disponibles, séparées par ;").performScrollTo().assertTextContains("30,125 ; 50,375")
        val afterReload = compose.repositoryFixture { vm.repo.current() }
        compose.runOnIdle { old() }
        assertEquals(afterReload, compose.repositoryFixture { vm.repo.current() })
        assertEquals(fresh, vm.state.value.equipment.single())
        field("Charges affichées disponibles, séparées par ;", "35,125 ; 55,375")
        val current = saveAction(); compose.runOnIdle { current() }
        ready("current exact machine definition committed") { !vm.busy.value && vm.state.value.equipment.singleOrNull()?.values == listOf(35.125, 55.375) }
        val saved = vm.state.value.equipment.single()
        assertEquals(fresh.copy(values = listOf(35.125, 55.375)), saved)
        assertTrue(saved.confirmed) // Same-definition explicit list edit keeps the acquired R3 contract.
        assertFalse(saved.allows(Load(LoadKind.PAIR, 35.125, saved.id)))
        assertTrue(saved.allows(Load(LoadKind.MACHINE, 35.125, saved.id)))
        assertTrue(vm.state.value.activities.isEmpty()); assertTrue(vm.state.value.sessions.isEmpty()); assertTrue(vm.state.value.tests.isEmpty())
    }
}

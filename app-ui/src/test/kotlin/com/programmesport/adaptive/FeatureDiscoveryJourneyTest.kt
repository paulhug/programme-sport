package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeatureDiscoveryJourneyTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = createAndroidComposeRule<MainActivity>()

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("nav-training").fetchSemanticsNodes().isNotEmpty() &&
                vm.state.value.loaded && vm.state.value.emptyExceptTodayEditorial
        }
        return vm
    }

    private fun click(text: String) {
        compose.awaitOrDump("action $text") {compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
        val node = compose.onAllNodesWithText(text).onLast()
        if (text == "Enregistrer") node.performScrollTo().assertIsDisplayed().performClick()
        else node.performScrollTo().performClick()
    }
    private fun field(text: String, value: String) {
        compose.awaitOrDump("champ $text") {compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText(text).let {node ->
        if(!node.isDisplayed())node.performScrollTo()
        node.performScrollTo().assertIsDisplayed().performTextReplacement(value)
        }
    }

    private fun capture(name: String) {
        val file = File("build/screenshots/023-$name-api${android.os.Build.VERSION.SDK_INT}.png")
        file.parentFile!!.mkdirs()
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }
        val bitmap = if (dialog != null) compose.runOnIdle {
            val view = dialog.window!!.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(android.graphics.Canvas(it)) }
        } else compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun AllTenRunningTestsAreReachableFromHomeWithoutAnExerciseSearch() {
        val vm = ready()
        capture("accueil-clair")
        compose.repositoryFixture { vm.repo.put("settings", "settings", Codec.json.encodeToString(Settings(theme = "dark"))) }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.settings.theme == "dark" }
        compose.waitForIdle()
        capture("accueil-sombre")
        compose.openProductDestination("tests")
        try {
            compose.waitUntil(15000) { compose.onAllNodesWithText("Rechercher un test").fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("Rechercher un test never appeared after shortcut-tests click.\n" + compose.onRoot().printToString(), e)
        }
        val tests = vm.pack.tests.filter { it.guided?.mode?.isRun == true }
        assertEquals(10, tests.size)
        assertEquals(setOf("cooper_720", "run_5k", "run_10k", "run_15k", "run_21k", "run_30k", "run_42k", "leger_20m",
            "run_half_marathon_21097p5", "run_marathon_42195"), tests.map { it.id }.toSet())
        // Official distances coexist with the exact legacy 21 km and 42 km protocols.
        for ((id, metres) in mapOf("run_21k" to 21000.0, "run_42k" to 42000.0,
            "run_half_marathon_21097p5" to 21097.5, "run_marathon_42195" to 42195.0)) {
            assertEquals(id, metres, requireNotNull(tests.single { it.id == id }.guided?.distanceM), 0.0)
        }
        for (test in tests) {
            field("Rechercher un test", test.name)
            click("Préparer : ${test.name}")
            compose.onNodeWithText(test.instruction).assertExists()
            if (test.id == "run_5k") capture("course-5km")
            click("Tous les tests")
        }
        assertTrue(vm.state.value.tests.isEmpty())
        assertNull(vm.state.value.liveBenchmark)
    }

    @Test
    fun BodyShortcutSelectsTheBackWithoutInventingAPainRecord() {
        val vm = ready()
        compose.openProductDestination("body")
        try {
            compose.waitUntil(15000) { compose.onAllNodesWithTag("body-view-back").fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("body-view-back never appeared after shortcut-body click.\n" + compose.onRoot().printToString(), e)
        }
        compose.onNodeWithTag("body-view-back").performScrollTo().performClick()
        compose.onNodeWithTag("body-back-dos-central").performScrollTo().performClick()
        compose.assertTagShowsText("body-selection", "Sélection : Dos · Central")
        compose.onNodeWithTag("body-map").performScrollTo()
        capture("carte-corporelle")
        click("Signaler sur cette zone")
        compose.onNodeWithTag("body-selection").performScrollTo().assertTextContains("Sélection : Dos · Central")
        assertTrue(vm.state.value.pain.isEmpty())
        compose.onNodeWithText("Fermer").performClick()
        assertTrue(vm.state.value.pain.isEmpty())
    }

    @Test
    fun CourseSearchInBuilderNeverPresentsASquatAsTheResult() {
        val vm = ready()
        compose.onNodeWithTag("find-feature").performClick()
        field("Que cherches-tu ?", "composer")
        compose.awaitOrDump("fonction composer canonique") {compose.onAllNodesWithTag("global-search-hit-feature-builder").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        field("Chercher un exercice", "course")
        // The gesture-of-the-day card on Today may still name a squat. The builder dialog must not.
        compose.onNode(hasText("Squat au poids du corps") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        compose.onNodeWithText("Choisir dans les résultats").assertExists()
        capture("recherche-course")
        click("Course et tests")
        field("Rechercher un test", "cooper")
        val cooper = vm.pack.tests.single { searchText(it.name).contains("cooper") }
        click("Préparer : ${cooper.name}")
        compose.onNodeWithText(cooper.instruction).assertExists()
        assertNull(vm.state.value.live)
    }

    @Test
    fun WeightSearchConvertsAnExplicitPairListToBoundsAndSurvivesBackupRestore() {
        val vm = ready()
        val pair = vm.pack.equipment.first { it.kind == LoadKind.PAIR }
            .copy(confirmed = true, values = listOf(2.0, 50.0))
        compose.repositoryFixture { vm.repo.put("equipment", pair.id, Codec.json.encodeToString(pair)) }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.equipment.any { it.id == pair.id } }
        compose.onNodeWithTag("find-feature").performClick()
        field("Que cherches-tu ?", "poids")
        compose.awaitOrDump("fonction matériel canonique") {compose.onAllNodesWithTag("global-search-hit-feature-equipment").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search-hit-feature-equipment").performScrollTo().performClick()
        compose.awaitOrDump("matériel confirmé ${pair.name}") { compose.onAllNodes(confirmedEquipment(pair.name)).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(confirmedEquipment(pair.name)).onLast().performScrollTo().performClick()
        compose.onNodeWithText("Masses disponibles par main, séparées par ;").assertTextContains("2 ; 50")
        compose.onNodeWithTag("choice-Saisie des charges").performScrollTo().performClick()
        compose.onNode(hasText("Minimum et maximum") and hasClickAction() and !hasSetTextAction()).performClick()
        field("Charge minimale (kg)", "2")
        field("Charge maximale (kg)", "50")
        capture("charges-halteres")
        // Switching to a range asks for a new on-site verification (EquipmentFormDraft.recheck): confirm it explicitly.
        compose.onNodeWithTag("equipment-verify").performScrollTo().performClick()
        click("Enregistrer")
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.equipment.any { it.id == pair.id && it.hasRange } }
        val saved = vm.state.value.equipment.single { it.id == pair.id }
        assertTrue(saved.values.isEmpty())
        assertTrue(saved.allows(Load(LoadKind.PAIR, 22.5, pair.id)))
        assertFalse(saved.allows(Load(LoadKind.PAIR, 51.0, pair.id)))
        val database=(compose.activity.application as TestSportApplication).fixtureJournalDatabase
        compose.repositoryFixture {
            val backup = vm.repo.backup()
            vm.repo.reset()
            restoreOwner.attach(database)
            val receipt=vm.repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(database,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),vm.repo.automaticJournalBackups())
            assertEquals(backup.entries,vm.repo.backup().entries)
        }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.equipment.singleOrNull { it.id == pair.id } == saved }
        assertTrue(vm.state.value.activities.isEmpty())
    }
}

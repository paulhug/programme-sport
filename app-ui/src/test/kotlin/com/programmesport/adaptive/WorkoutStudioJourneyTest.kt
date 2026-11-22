package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutStudioJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun waitFor(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)
    private fun click(text: String) {
        waitFor(text) { !vm().busy.value && compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onAllNodesWithText(text).onLast()
        if (!node.isDisplayed()) node.performScrollTo()
        // Le défilement laisse passer l'enregistrement différé du brouillon (600 ms) : attendre qu'il se termine.
        waitFor("$text disponible après défilement") { !vm().busy.value && runCatching { node.assertIsEnabled() }.isSuccess }
        node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }
    private fun field(label: String, value: String) {
        waitFor("$label disponible") { compose.onAllNodesWithText(label).fetchSemanticsNodes().size == 1 }
        val node = compose.onNodeWithText(label)
        if (!node.isDisplayed()) node.performScrollTo()
        waitFor("$label visible") { node.isDisplayed() }
        node.performScrollTo().assertIsDisplayed().performTextReplacement(value)
    }
    private fun openStudio() {
        compose.onNodeWithTag("find-feature").performClick()
        field("Que cherches-tu ?", "composer")
        waitFor("Studio accessible") { compose.onAllNodesWithTag("global-search-hit-feature-builder").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        waitFor("Éditeur Studio ouvert") { compose.onAllNodesWithText("Nom de la séance").fetchSemanticsNodes().size == 1 }
    }
    private fun tap(tag: String) {
        waitFor(tag) { !vm().busy.value && compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onNodeWithTag(tag)
        if (!node.isDisplayed()) node.performScrollTo()
        waitFor("$tag visible après défilement") { node.isDisplayed() }
        node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }

    @Test fun createSaveCloseReopenEditStartAndKeepOnlyThePerformedWork() {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        waitFor("Journal chargé") { vm().state.value.loaded && vm().state.value.emptyExceptTodayEditorial }
        openStudio()
        field("Nom de la séance", "Ma force durable")
        click("Ajouter cet exercice")
        click("Enregistrer mon modèle")
        waitFor("Modèle enregistré") { !vm().busy.value && vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size == 1 }
        val saved = vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single()
        compose.onNodeWithText("Fermer").performClick()
        waitFor("Studio fermé") { compose.onAllNodesWithTag("studio").fetchSemanticsNodes().isEmpty() }
        compose.activityRule.scenario.recreate()
        waitFor("Journal chargé après recréation") { vm().state.value.loaded && !vm().busy.value }
        openStudio()
        assertTrue(compose.onAllNodesWithText("Ma force durable", substring = true).fetchSemanticsNodes().isNotEmpty())
        click("Modifier la dose")
        field("Répétitions", "6")
        click("Enregistrer cet exercice")
        click("Mettre à jour mon modèle")
        waitFor("Dose conservée") { vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single().steps.single().reps == 6 }
        assertEquals(saved.id, vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single().id)
        click("Vérifier la séance complète")
        tap("training-start")
        waitFor("Séance active") { vm().state.value.live != null }
        val id = vm().state.value.live!!.id
        assertEquals("Ma force durable", vm().state.value.live!!.plan.name)
        assertEquals(6, vm().state.value.live!!.plan.steps.single { it.id == saved.steps.single().id }.reps)
        val warmupSets = vm().state.value.live!!.plan.steps.takeWhile { it.id != saved.steps.single().id }.sumOf { it.sets }
        repeat(warmupSets) { index ->
            tap("training-validate")
            waitFor("Échauffement réellement écrit") { vm().state.value.live?.actual?.size == index + 1 }
            tap("training-ready")
            waitFor("Étape suivante prête") { vm().state.value.live?.stage in setOf(Stage.WARMUP, Stage.WORK, Stage.COOLDOWN) }
        }
        assertEquals(saved.steps.single().id, vm().state.value.live!!.current)
        tap("training-validate")
        waitFor("Série personnelle réellement écrite") { vm().state.value.live?.actual?.size == warmupSets + 1 }
        assertEquals(6, vm().state.value.live!!.actual.single { it.step == saved.steps.single().id }.reps)
        tap("training-tools")
        tap("training-finish-tool")
        tap("training-finish-confirm")
        waitFor("Bilan consultable") { compose.onAllNodesWithTag("training-recap").fetchSemanticsNodes().isNotEmpty() }
        val journal = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
        assertNull(journal.live)
        assertEquals(id, journal.sessions.single().id)
        assertEquals(warmupSets + 1, journal.sessions.single().actual.size)
        assertEquals(warmupSets + 1, journal.activities.single().sets.size)
        assertEquals(6, journal.activities.single().sets.single { it.step == saved.steps.single().id }.reps)
        assertEquals(1, journal.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size)
    }
}

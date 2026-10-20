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
    private fun vm() = ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun waitFor(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)
    private fun click(text: String) {
        waitFor(text) { !vm().busy.value && compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onAllNodesWithText(text).onLast()
        if (!node.isDisplayed()) node.performScrollTo()
        node.assertIsDisplayed().assertIsEnabled().performClick()
    }
    private fun field(label: String, value: String) {
        val node = compose.onNodeWithText(label)
        if (!node.isDisplayed()) node.performScrollTo()
        node.assertIsDisplayed().performTextReplacement(value)
    }
    private fun openStudio() {
        compose.onNodeWithTag("find-feature").performClick()
        field("Que cherchez-vous ?", "composer")
        waitFor("Studio accessible") { compose.onAllNodesWithTag("global-search-hit-feature-builder").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
    }
    private fun tap(tag: String) {
        waitFor(tag) { !vm().busy.value && compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onNodeWithTag(tag)
        if (!node.isDisplayed()) node.performScrollTo()
        node.assertIsDisplayed().assertIsEnabled().performClick()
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
        waitFor("Studio fermé") { compose.onAllNodesWithText("Studio · Mes modèles").fetchSemanticsNodes().isEmpty() }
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
        tap("training-validate")
        waitFor("Résultat réellement écrit") { vm().state.value.live?.actual?.size == 1 }
        tap("training-tools")
        tap("training-finish-tool")
        tap("training-finish-confirm")
        waitFor("Bilan consultable") { compose.onAllNodesWithTag("training-recap").fetchSemanticsNodes().isNotEmpty() }
        val journal = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
        assertNull(journal.live)
        assertEquals(id, journal.sessions.single().id)
        assertEquals(1, journal.sessions.single().actual.size)
        assertEquals(1, journal.activities.single().sets.size)
        assertEquals(1, journal.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size)
    }
}

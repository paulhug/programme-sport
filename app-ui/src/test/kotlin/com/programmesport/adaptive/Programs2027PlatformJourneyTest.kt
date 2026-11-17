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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class Programs2027PlatformJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun startingFromAProgramOpensTheRealLiveRuntimeInsteadOfItsParentHub() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(20_000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.loaded && vm.state.value.emptyExceptTodayEditorial }
        compose.openProductDestination("programs")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("program-adaptive").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("program-adaptive").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Voir la séance complète").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Voir la séance complète").performScrollTo().performClick()
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("training-live").fetchSemanticsNodes().isNotEmpty() && vm.state.value.live != null }
        assertTrue(vm.state.value.live!!.actual.isEmpty())
        assertTrue(vm.state.value.activities.isEmpty())
    }
    @Test fun catalogSeedsTheRealGoalAndRequestsTheExactBenchmarkWithAContextualReturn() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(20_000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.loaded && vm.state.value.emptyExceptTodayEditorial }
        val protocol = vm.pack.tests.first { it.guided?.mode == BenchmarkMode.FIXED_REPS }
        val guide = requireNotNull(protocol.guided)
        compose.openProductDestination("programs")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        compose.openCatalogEntry(protocol.id)
        compose.onNodeWithTag("program-aim-${protocol.id}").performScrollTo().performClick()
        compose.onNodeWithText("Objectif par exercice").assertExists()
        compose.onNodeWithText("Fenêtre chronométrée · secondes · facultatif").performScrollTo().assertTextContains(guide.capSeconds.toString())
        assertTrue(vm.state.value.goals.isEmpty())
        compose.onNodeWithText("Nom de l’objectif").performScrollTo().performTextReplacement("SYNTHETIC-seeded-goal")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(20_000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.goals.any { it.name == "SYNTHETIC-seeded-goal" } }
        val goal = vm.state.value.goals.single()
        assertEquals(guide.exercise, goal.exerciseTarget!!.exercise)
        assertEquals(GoalMeasure.REPS, goal.exerciseTarget!!.measure)
        assertEquals(guide.capSeconds, goal.exerciseTarget!!.windowSeconds)
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("program-catalog-open-${protocol.id}").fetchSemanticsNodes().isNotEmpty() &&
            compose.onAllNodesWithText("Objectif par exercice").fetchSemanticsNodes().isEmpty() }
        compose.awaitOrDump("la confirmation de sauvegarde libère les commandes du catalogue", 15_000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.message.value == null && !vm.busy.value
        }
        compose.openCatalogEntry(protocol.id)
        compose.onNodeWithTag("program-test-${protocol.id}").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("le protocole demandé s'ouvre dans le vrai BenchmarkHub", 20_000) {
            compose.onAllNodesWithText(protocol.instruction).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Tous les tests").assertExists()
        compose.onNodeWithText(protocol.instruction).assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("program-test-${protocol.id}").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("program-test-${protocol.id}").assertExists()
        compose.onNodeWithTag("program-${goal.id}").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Ta trajectoire").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("SYNTHETIC-seeded-goal", substring = true).assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("program-${goal.id}").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("program-${goal.id}").assertExists()
        assertTrue(vm.state.value.tests.isEmpty())
    }
}

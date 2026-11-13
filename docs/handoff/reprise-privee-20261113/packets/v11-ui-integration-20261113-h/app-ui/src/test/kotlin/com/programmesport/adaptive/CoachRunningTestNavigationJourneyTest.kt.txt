package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.viewModelScope
import com.programmesport.*
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual Coach/course controls, no replacement navigation implementation. SDK written, not run locally. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class CoachRunningTestNavigationJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun choose(label: String, value: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNode(hasText(value) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
    }
    @Test fun selectedProtocolReturnsThroughTheActualCoachAndAnOldPreparationCannotOpenAnotherProtocol() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val state = CompositeAxesFixture.state()
        val protocols = RunningGoals.protocols(vm.pack)
        val first = protocols.first(); val chosen = protocols.last()
        assertNotEquals(first.id, chosen.id)
        val prepared = mutableListOf<String>()
        val restoration = StateRestorationTester(compose)
        try {
            restoration.setContent { MaterialTheme {
                CoachScreen(vm, state, {}, {}, {}, {}, {}, {}, onPrepareTest = { prepared += it })
            } }
            choose("Vue du Coach", "Tous mes objectifs")
            compose.onNodeWithTag("coach-running-goals").performScrollTo().performClick()
            choose("Épreuve", chosen.name)
            val obsolete = requireNotNull(compose.onNodeWithTag("running-goal-prepare-test").performScrollTo()
                .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            choose("Épreuve", first.name)
            compose.runOnIdle { obsolete(); obsolete() }
            assertTrue(prepared.isEmpty())
            choose("Épreuve", chosen.name)
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("running-goals-v2").assertExists()
            compose.onNodeWithTag("choice-Épreuve").performScrollTo().assertTextContains(chosen.name)
            val current = requireNotNull(compose.onNodeWithTag("running-goal-prepare-test").performScrollTo()
                .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            compose.runOnIdle { current(); current() }
            assertEquals(listOf(chosen.id), prepared)
            // Opening the external protocol does not replace this return destination with trajectory.
            compose.onNodeWithTag("running-goals-v2").assertExists()
            compose.onAllNodesWithText("Retour").onLast().performScrollTo().performClick()
            compose.onNodeWithTag("choice-Vue du Coach").assertTextContains("Tous mes objectifs")
            compose.onNodeWithTag("coach-running-goals").performScrollTo().performClick()
            assertEquals(listOf(CompositeAxesFixture.goal), state.goals)
            assertEquals(listOf(CompositeAxesFixture.parent), state.goalPrograms)
        } finally { vm.viewModelScope.cancel() }
    }
    @Test fun aHostWithoutATestDestinationKeepsCreationButDoesNotAdvertiseAPreparationThatOnlyCloses() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        try {
            compose.setContent { MaterialTheme { RunningGoalsScreen(vm, Snapshot(emptyList(), true), {}, prepare = null) } }
            compose.onNodeWithText("Définir un objectif").performScrollTo().assertHasClickAction()
            compose.onNodeWithText("Créer un objectif sur une distance libre").performScrollTo().assertHasClickAction()
            compose.onNodeWithTag("running-goal-prepare-test").assertDoesNotExist()
            compose.onNodeWithText("Préparer le test").assertDoesNotExist()
        } finally { vm.viewModelScope.cancel() }
    }
}

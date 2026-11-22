package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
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
class GoalExistingSourceReturnJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val original = Goal("known-parent", "Repère du programme", null, "weight", 75.0, "kg", 1.0,
        null, GoalStatus.ACTIVE, 10, 20, lowerIsBetter = true)

    @Test fun retainedIdSurvivesDeletedCanonicalSourceAndRotationWithoutBecomingCreation() {
        val restoration = StateRestorationTester(compose)
        val canonical = mutableStateOf<Goal?>(original)
        var writes = 0
        restoration.setContent { MaterialTheme {
            // Same contract as the Coach/running hosts: both live source arguments become null on deletion.
            GoalFormWithSource(canonical.value, canonical.value, pack, {}, ownerIdentity = original.id) { _, _ -> writes++ }
        } }
        compose.onNodeWithText("Nom").performScrollTo().performTextReplacement("Brouillon avant suppression")
        compose.runOnIdle { canonical.value = null }
        compose.onNodeWithTag("goal-keep-draft").performClick()
        restoration.emulateSavedInstanceStateRestore()
        // The restored editor may remember the explicit "keep my draft" answer; it must never lose the draft.
        if (compose.onAllNodesWithTag("goal-keep-draft").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Brouillon avant suppression")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        compose.onNodeWithText("Cet objectif n’est plus enregistré").assertExists()
        compose.runOnIdle { assertEquals(0, writes) }
    }

    @Test fun anUnknownExistingIdCannotOpenANewObjectiveWhenNoRamSourceExists() {
        var closes = 0
        var writes = 0
        compose.setContent { MaterialTheme {
            GoalFormWithSource(null, null, pack, { closes++ }, ownerIdentity = "deleted-parent") { _, _ -> writes++ }
        } }
        compose.onNodeWithText("Cet objectif n’est plus enregistré").assertExists()
        compose.onNodeWithText("Nouvel objectif").assertDoesNotExist()
        compose.onNodeWithText("Enregistrer l’objectif").assertDoesNotExist()
        compose.onNodeWithTag("goal-reload-source").performClick()
        compose.runOnIdle { assertEquals(1, closes); assertEquals(0, writes) }
    }

    @Test fun aRunningDraftIsStillTheSameChosenProtocolAfterRotationAndRejectsChangedFacts() {
        val restoration = StateRestorationTester(compose)
        val protocol = RunningGoals.protocols(pack).single { it.id == "run_42k" }
        val canonical = mutableStateOf(original.copy(metric = protocol.metric, quality = "run", unit = "s",
            target = 12_600.0, lowerIsBetter = true))
        var writes = 0
        restoration.setContent { MaterialTheme { RunningGoalForm(canonical.value, protocol, {}) { writes++ } } }
        compose.onNodeWithText("Temps visé · facultatif").performScrollTo().performTextReplacement("3:15:00")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Temps visé · facultatif").performScrollTo().assertTextContains("3:15:00")
        compose.runOnIdle { canonical.value = canonical.value.copy(target = 12_000.0) }
        compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        compose.onNodeWithTag("goal-source-changed").assertExists()
        compose.runOnIdle { assertEquals(0, writes) }
        compose.onNodeWithTag("goal-reload-source").performClick()
        compose.onNodeWithText("Temps visé · facultatif").performScrollTo().assertTextContains("3:20:00")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, writes) }
    }
}

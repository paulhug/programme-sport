package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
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
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoalEditorReceiptJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val goal = Goal("existing-goal", "SYNTHETIC source", null, "weight", 75.0, "kg", 1.0, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true)
    private fun field(value: String) = compose.onNodeWithText("Nom").performScrollTo().performTextReplacement(value)
    private fun save() = compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()

    @Test fun anAcknowledgementAfterRotationClosesOnlyTheCurrentCompositionAndOnlyOnce() {
        val restoration = StateRestorationTester(compose)
        var generation by mutableIntStateOf(0)
        var done: (() -> Unit)? = null
        var attempts = 0
        val closes = mutableListOf<Int>()
        restoration.setContent { MaterialTheme {
            val currentGeneration = generation
            GoalFormWithReceipt(goal, goal, emptyList(), ContentPack.load(), { closes += currentGeneration }) { _, _, _, _, accepted ->
                attempts++; done = accepted
            }
        } }
        field("SYNTHETIC edited")
        save()
        compose.onNodeWithTag("goal-editor-submitting").assertExists()
        compose.runOnIdle { generation = 1 }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("goal-editor-submitting").assertExists()
        compose.runOnIdle { assertEquals(1, attempts); done!!.invoke() }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(listOf(1), closes); done!!.invoke() }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(listOf(1), closes); assertEquals(1, attempts) }
    }
    @Test fun errorThenRotationKeepsTheDraftAndOldCallbacksCannotCloseTheExplicitRetry() {
        val restoration = StateRestorationTester(compose)
        val failures = mutableListOf<(String) -> Unit>()
        val completions = mutableListOf<() -> Unit>()
        val payloads = mutableListOf<Goal>()
        var closes = 0
        restoration.setContent { MaterialTheme {
            GoalFormWithReceipt(goal, goal, emptyList(), ContentPack.load(), { closes++ }) { source, _, value, failed, accepted ->
                assertEquals(goal, source); payloads += value; failures += failed; completions += accepted
            }
        } }
        field("SYNTHETIC private draft")
        save()
        compose.runOnIdle { failures.first().invoke("SYNTHETIC indisponible") }
        compose.onNodeWithTag("goal-save-refused").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("goal-save-refused").assertExists()
        compose.onNodeWithText("Continuer la saisie").performClick()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("SYNTHETIC private draft")
        save()
        compose.runOnIdle { completions.first().invoke(); failures.first().invoke("Erreur tardive") }
        compose.onNodeWithTag("goal-editor-submitting").assertExists()
        compose.runOnIdle { assertEquals(0, closes); completions.last().invoke() }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(1, closes)
            assertEquals(2, payloads.size)
            assertTrue(payloads.all { it.id == goal.id && it.name == "SYNTHETIC private draft" })
        }
    }
    @Test fun submittedPersonalValuesAndTheirRawSourceNeverEnterTheActivitySaveableRegistry() {
        val activityRegistry = SaveableStateRegistry(null) { true }
        var done: (() -> Unit)? = null
        compose.setContent { CompositionLocalProvider(LocalSaveableStateRegistry provides activityRegistry) { MaterialTheme {
            GoalFormWithReceipt(goal, goal, emptyList(), ContentPack.load(), {}) { _, _, _, _, accepted -> done = accepted }
        } } }
        field("SYNTHETIC private submitted text")
        save()
        compose.onNodeWithTag("goal-editor-submitting").assertExists()
        compose.runOnIdle {
            val saved = activityRegistry.performSave().values.flatten()
            assertTrue(saved.isNotEmpty())
            assertTrue(saved.all { it is String && it.startsWith("goal-form-receipt:") })
            assertFalse(saved.toString().contains(goal.name))
            assertFalse(saved.toString().contains("SYNTHETIC private submitted text"))
            assertNotNull(done)
        }
    }
    @Test fun dataReplacementClearsPrivateDraftAndAnOldAcknowledgementCannotCloseTheNewSameIdSource() {
        var current by mutableStateOf(goal)
        var memory: CentralNavigationMemory? = null
        var done: (() -> Unit)? = null
        val sources = mutableListOf<Goal?>()
        var closes = 0
        compose.setContent { MaterialTheme {
            val holder: CentralNavigationMemory = androidx.lifecycle.viewmodel.compose.viewModel()
            SideEffect { memory = holder }
            GoalFormWithReceipt(current, current, emptyList(), ContentPack.load(), { closes++ }) { source, _, _, _, accepted ->
                sources += source; done = accepted
            }
        } }
        field("SYNTHETIC old private draft")
        save()
        compose.onNodeWithTag("goal-editor-submitting").assertExists()
        val oldDone = requireNotNull(done)
        val replacement = goal.copy(name = "SYNTHETIC canonical replacement", target = 74.0)
        compose.runOnIdle { current = replacement; memory!!.ensureEpoch(1) }
        compose.onNodeWithTag("goal-editor-submitting").assertDoesNotExist()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains(replacement.name)
        compose.onNodeWithText("Cible chiffrée · facultatif").performScrollTo().assertTextContains("74")
        compose.runOnIdle { oldDone() }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(0, closes) }
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains(replacement.name)
        save()
        compose.runOnIdle { assertEquals(replacement, sources.last()); done!!.invoke() }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, closes) }
    }

    @Test fun acknowledgementWhileTheOldHostIsPausedSurvivesRestorationAndClosesOnlyTheResumedHost() {
        val restoration = StateRestorationTester(compose)
        val lifecycleOwner = object : androidx.lifecycle.LifecycleOwner {
            val registry = androidx.lifecycle.LifecycleRegistry.createUnsafe(this)
            override val lifecycle: androidx.lifecycle.Lifecycle get() = registry
        }.also { it.registry.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
        var generation by mutableIntStateOf(0)
        var done: (() -> Unit)? = null
        val closes = mutableListOf<Int>()
        restoration.setContent { CompositionLocalProvider(androidx.lifecycle.compose.LocalLifecycleOwner provides lifecycleOwner) { MaterialTheme {
            val currentGeneration = generation
            GoalFormWithReceipt(goal, goal, emptyList(), ContentPack.load(), { closes += currentGeneration }) { _, _, _, _, accepted -> done = accepted }
        } } }
        field("SYNTHETIC draft saved while paused")
        save()
        compose.runOnIdle { lifecycleOwner.registry.currentState = androidx.lifecycle.Lifecycle.State.STARTED }
        compose.runOnIdle { done!!.invoke() }
        compose.waitForIdle()
        compose.runOnIdle { assertTrue(closes.isEmpty()); generation = 1 }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("goal-editor-submitting").assertExists()
        compose.runOnIdle { assertTrue(closes.isEmpty()); lifecycleOwner.registry.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(listOf(1), closes) }
    }

}

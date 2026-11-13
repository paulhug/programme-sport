package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.*
import com.programmesport.experience.training.PlanPreviews
import java.time.ZoneOffset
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
class CoachSessionReturnJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())
    private fun session(id: String, reps: Int, explanation: String) = TrajectorySession(
        Plan(id, "SYNTHETIC séance $id", "strength", listOf(Step("main-$id", "pushup", Block.MAIN, 2,
            reps = reps, load = Load(LoadKind.BODYWEIGHT), rest = 60, instruction = "", purpose = ""))),
        ProgrammingPriority.MEDIUM, "modérée", "Proposition actuelle", 10, emptyList(), setOf("push"), listOf(explanation))
    private val first = session("first", 5, "SYNTHETIC explication première")
    private val second = session("second", 8, "SYNTHETIC explication choisie")

    @Test fun explanationsFollowTheExactSessionAfterRealPreviewRotationAndListReorderAtLargeText() {
        val restoration = StateRestorationTester(compose)
        var sessions by mutableStateOf(listOf(first, second))
        var preview by mutableStateOf<Plan?>(null)
        var starts = 0
        restoration.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.8f)) { MaterialTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    CoachSessionChoices2027(sessions, pack, input, false, false, preview = { preview = it }, defer = {}, prefer = {})
                }
                preview?.let { plan -> Dialog({ preview = null }, DialogProperties(usePlatformDefaultWidth = false)) {
                    Surface(Modifier.fillMaxSize()) {
                        TrainingPreview2027(PlanPreviews.of(plan, pack.exercises.associateBy { it.id }, ZoneOffset.UTC),
                            false, null, { starts++ }, { preview = null }, {}, startAllowed = false)
                    }
                } }
            } }
        }
        compose.onNodeWithTag("coach-session-why-second").performScrollTo().performClick()
        compose.onNodeWithText("• SYNTHETIC explication choisie").performScrollTo().assertExists()
        compose.onNodeWithTag("coach-session-preview-second").performScrollTo().performClick()
        compose.onNodeWithTag("training-preview").assertExists()
        assertEquals(second.plan, preview)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-preview-close").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { sessions = listOf(second, first) }
        compose.onNodeWithTag("coach-session-why-second").performScrollTo().assertTextContains("Fermer les explications")
        compose.onNodeWithTag("coach-session-why-first").performScrollTo().assertTextContains("Pourquoi cette séance ?")
        compose.onNodeWithText("• SYNTHETIC explication choisie").performScrollTo().assertExists()
        compose.onNodeWithText("• SYNTHETIC explication première").assertDoesNotExist()
        assertEquals(0, starts)
    }
    @Test fun reusingAPlanIdentityWithANewPrescriptionCannotTransferTheChosenExplanation() {
        var sessions by mutableStateOf(listOf(second))
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CoachSessionChoices2027(sessions, pack, input, false, false, preview = {}, defer = {}, prefer = {})
            }
        } }
        compose.onNodeWithTag("coach-session-why-second").performScrollTo().performClick()
        val changed = second.copy(plan = second.plan.copy(steps = second.plan.steps.map { it.copy(reps = 12) }),
            reasons = listOf("SYNTHETIC nouvelle prescription"))
        compose.runOnIdle { sessions = listOf(changed) }
        compose.onNodeWithTag("coach-session-choice-changed").performScrollTo().assertExists()
        compose.onNodeWithTag("coach-session-why-second").performScrollTo().assertTextContains("Pourquoi cette séance ?")
        compose.onNodeWithText("• SYNTHETIC nouvelle prescription").assertDoesNotExist()
        compose.onNodeWithText("• SYNTHETIC explication choisie").assertDoesNotExist()
        compose.onNodeWithTag("coach-session-why-second").performClick()
        compose.onNodeWithText("• SYNTHETIC nouvelle prescription").performScrollTo().assertExists()
    }
    @Test fun theSelectedPrescriptionAndReasonsStayOutOfTheAndroidSavedStateRegistry() {
        val activityRegistry = SaveableStateRegistry(null) { true }
        compose.setContent { CompositionLocalProvider(LocalSaveableStateRegistry provides activityRegistry) { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CoachSessionChoices2027(listOf(second), pack, input, false, false, preview = {}, defer = {}, prefer = {})
            }
        } } }
        compose.onNodeWithTag("coach-session-why-second").performScrollTo().performClick()
        compose.runOnIdle {
            val values = activityRegistry.performSave().values.flatten()
            // Scroll position is a presentation number; the choice itself leaves only its opaque RAM owner token.
            assertTrue(values.any { it is String && it.startsWith("coach-session-choice:") })
            assertFalse(values.any { it is Plan || it is CoachSessionChoice || it is TrajectorySession })
            assertFalse(values.toString().contains("SYNTHETIC"))
        }
    }
}

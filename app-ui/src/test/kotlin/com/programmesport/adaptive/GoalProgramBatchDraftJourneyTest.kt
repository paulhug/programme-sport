package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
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
class GoalProgramBatchDraftJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun batchChoicesAndDiscardQuestionSurviveRotationWithoutPartialApplication() {
        val restoration = StateRestorationTester(compose)
        val memory = VolatileUiStateMemory()
        val program = GoalProgram("p", "Programme", created = 10, modified = 20)
        val first = Goal("first", "Premier", null, "weight", 75.0, "kg", 0.5, null, GoalStatus.ACTIVE, 10, 20,
            baseline = 80.0, baselineAt = 11, lowerIsBetter = true, programId = program.id, inheritProgramPriority = true)
        val second = first.copy(id = "second", name = "Second", priority = 1.0)
        var closes = 0
        val reviews = mutableListOf<List<Goal>>()
        restoration.setContent { MaterialTheme { VolatileUiStateHost(memory) {
            GoalBatchDialog(program, listOf(first, second), setOf(first.id), { closes++ }, reviewOnly = true) { reviews += it }
        } } }
        compose.onNodeWithTag("choice-Priorité").performScrollTo().performClick()
        compose.onNode(hasText("HAUTE") and hasClickAction()).performClick()
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Abandonner la modification groupée ?").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Abandonner la modification groupée ?").assertExists()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithTag("choice-Priorité").performScrollTo().assertTextContains("HAUTE")
        compose.runOnIdle { assertTrue(reviews.isEmpty()); assertEquals(0, closes) }
        compose.onNodeWithText("Relire les changements de 1 objectif(s)").performScrollTo().performClick()
        compose.runOnIdle {
            val changes = reviews.single()
            val changed = changes.single { it.id == first.id }
            assertEquals(first.copy(priority = 1.5, inheritProgramPriority = false, modified = changed.modified), changed)
            assertEquals(second, changes.single { it.id == second.id })
            assertEquals(0, closes)
        }
    }
}

package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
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
class FormCurrentDraftExitJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun changeThenClose(fieldLabel: String, value: String) {
        val close = compose.onAllNodesWithText("Fermer").onFirst().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        val field = compose.onNodeWithText(fieldLabel).performScrollTo().fetchSemanticsNode().config[SemanticsActions.SetText].action!!
        compose.runOnIdle { assertTrue(field(AnnotatedString(value))); assertTrue(close()) }
        compose.onNodeWithText("Abandonner les modifications ?").assertExists()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText(fieldLabel).performScrollTo().assertTextContains(value)
    }
    @Test fun anAlreadyRenderedCloseCannotDiscardAGoalFieldEventBeforeTheNextFrame() {
        val original = Goal("goal", "SYNTHETIC goal", null, "weight", 75.0, "kg", 1.0, null,
            GoalStatus.ACTIVE, 10, 20, lowerIsBetter = true)
        var closes = 0
        compose.setContent { MaterialTheme { GoalForm(original, ContentPack.load(), { closes++ }) { fail("No save requested") } } }
        changeThenClose("Nom", "SYNTHETIC changed")
        assertEquals(0, closes)
    }
    @Test fun anAlreadyRenderedCloseCannotDiscardEquipmentChargesBeforeTheNextFrame() {
        val original = Equipment("machine", "SYNTHETIC machine", LoadKind.MACHINE, values = listOf(50.125, 60.375))
        var closes = 0
        compose.setContent { MaterialTheme { EquipmentForm(original, { closes++ }) { fail("No save requested") } } }
        changeThenClose("Charges affichées disponibles, séparées par ;", "55,125 ; 65,375")
        assertEquals(0, closes)
    }
}

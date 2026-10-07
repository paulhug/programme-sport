package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.EffortScale
import com.programmesport.TempoInput
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class EffortFieldsV2Test {
    @get:Rule val compose = createComposeRule()

    @Test fun editingOneTempoPhasePreservesAllOthersIncludingRapidEffortAndFourthPhase() {
        var value by mutableStateOf("2 / 1 / X / 0")
        compose.setContent { MaterialTheme { Column { TempoFields("pushup", value, { value = it }) } } }
        compose.onNodeWithTag("tempo-phase-3").performClick().assertIsSelected()
        compose.onNodeWithText("Pause après l’effort · secondes").performTextReplacement("0,5")
        compose.runOnIdle {
            assertEquals("2 / 1 / X / 0,5", value)
            assertTrue(TempoInput.valid(value))
        }
        compose.onNodeWithTag("tempo-phase-2").performClick().assertIsSelected()
        compose.onNodeWithText("Effort · secondes").assertTextContains("X")
        compose.onNodeWithTag("tempo-phase-0").performClick().assertIsSelected()
        compose.onNodeWithText("Retour contrôlé · secondes").assertTextContains("2")
        compose.runOnIdle { assertEquals("2 / 1 / X / 0,5", value) }
    }

    @Test fun displayedDerivedEffortIsNotWrittenWithoutAnExplicitChoice() {
        var rpe by mutableStateOf("")
        val writes = mutableListOf<String>()
        compose.setContent { MaterialTheme { Column {
            SetEffortFields("3", {}, rpe, { rpe = it; writes += it }, true)
        } } }
        compose.onNodeWithText(EffortScale.derivedLabel(3)).assertExists()
        compose.runOnIdle { assertEquals("", rpe); assertTrue(writes.isEmpty()) }
        compose.onNodeWithText("Saisir un effort ressenti différent").performClick()
        compose.runOnIdle { assertEquals(listOf("7"), writes); assertEquals("7", rpe) }
    }
}

package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class TrainingSpaceTabsTextTest {
    @get:Rule val compose = createComposeRule()

    @Test fun exerciseSubtabReadsFichesWithoutRenamingItsDestinationOrOtherSpaces() {
        var world by mutableStateOf(Universe.TRAINING)
        var selectedKey: String? = null
        compose.setContent {
            MaterialTheme {
                Column {
                    Text("Exercices")
                    SpaceTabs(world,
                        listOf("sessions" to "Séances", "programs" to "Ambitions", "exercises" to "Exercices"),
                        "sessions", { selectedKey = it })
                }
            }
        }
        compose.onNodeWithText("Fiches").assertExists()
        compose.onAllNodesWithText("Exercices").assertCountEquals(1)
        compose.onAllNodes(hasText("Exercices") and hasAnyAncestor(hasTestTag("space-tabs")), useUnmergedTree = true)
            .assertCountEquals(0)
        compose.onNodeWithTag("space-tab-exercises").performClick()
        compose.runOnIdle { assertEquals("exercises", selectedKey) }
        compose.runOnIdle { world = Universe.HEALTH }
        compose.onAllNodesWithText("Fiches").assertCountEquals(0)
        compose.onNode(hasText("Exercices") and hasAnyAncestor(hasTestTag("space-tabs")), useUnmergedTree = true)
            .assertExists()
    }
}

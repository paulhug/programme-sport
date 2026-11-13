package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantStopActionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pendingReplyHasANamedImmediateStopWithoutConsumingTheNextDraft() {
        val draft = mutableStateOf("SYNTHETIC next question")
        val generating = mutableStateOf(true)
        var stops = 0
        var sends = 0
        // Remain at the first composed frame: the 20-second transcript fallback
        // cannot supply a name/action for this immediate composer command.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MaterialTheme {
                Composer(draft.value, { draft.value = it }, generating.value,
                    onSend = { sends++ }, onStop = { stops++; generating.value = false })
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("assistant-send").assertDoesNotExist()
        compose.onNodeWithTag("assistant-stop")
            .assertIsDisplayed()
            .assert(hasContentDescription("Arrêter l'attente"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHasClickAction().performClick()
        // Immediate accessibility was checked on the frozen first frame above.
        // Let the stop callback's state change finish recomposition before inspecting its UI.
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag("assistant-stop").assertDoesNotExist()
        compose.onNodeWithTag("assistant-input").assertTextContains("SYNTHETIC next question")
        compose.onNodeWithContentDescription("Envoyer le message").assertIsEnabled()
        compose.runOnIdle {
            assertEquals(1, stops)
            assertEquals(0, sends)
            assertEquals("SYNTHETIC next question", draft.value)
        }
    }
}

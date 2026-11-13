package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import com.programmesport.*
import kotlinx.serialization.encodeToString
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
class ProgramComposerCurrentDraftJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun theActualProgramSubmissionIncludesTextEventsDeliveredAfterTheSaveWasRendered() {
        val goal = Goal("source", "SYNTHETIC source", null, "weight", 75.0, "kg", 1.0, null, GoalStatus.ACTIVE, 10, 20)
        val state = Snapshot(listOf(Entry("event", goal.id, "goal", 20, 20, "UTC", Codec.json.encodeToString(goal))), true)
        var packet: ProgramComposerContinuity.Submission? = null
        compose.setContent { MaterialTheme {
            GoalProgramComposer(state, ContentPack.load(), {}, submit = { value, _, _ -> packet = value }) { _, _, _ -> fail("Legacy save") }
        } }
        compose.onNodeWithText("Titre du programme").performScrollTo().performTextReplacement("SYNTHETIC initial")
        compose.onNodeWithText("Rattacher · ${goal.name}").performScrollTo().performClick()
        val save = compose.onNodeWithText("Créer le programme et ses objectifs").performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        val title = compose.onNodeWithText("Titre du programme").performScrollTo().fetchSemanticsNode().config[SemanticsActions.SetText].action!!
        val description = compose.onNodeWithText("Description facultative").performScrollTo().fetchSemanticsNode().config[SemanticsActions.SetText].action!!
        compose.runOnIdle {
            assertTrue(title(AnnotatedString("SYNTHETIC current")))
            assertTrue(description(AnnotatedString("SYNTHETIC current description")))
            assertTrue(save())
        }
        assertNotNull(packet)
        assertEquals("SYNTHETIC current", packet!!.program.title)
        assertEquals("SYNTHETIC current description", packet!!.program.description)
        assertEquals(listOf(goal.id), packet!!.program.goalOrder)
        assertEquals(goal, packet!!.expected[goal.id])
        assertEquals(goal, packet!!.goals.single().copy(programId = goal.programId, modified = goal.modified))
        assertEquals(packet!!.program.id, packet!!.goals.single().programId)
    }
}

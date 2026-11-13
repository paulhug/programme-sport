package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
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
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class ProgramComposerOrderRevisionJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun anOldMoveCannotResurrectARemovedSourceAndAnOldConfirmCannotAdoptAnUnreviewedOrder() {
        val first = Goal("first", "Première source", null, "weight", 75.0, "kg", 0.5, null, GoalStatus.ACTIVE, 10, 20)
        val second = first.copy(id = "second", name = "Seconde source")
        val state = Snapshot(listOf(first, second).map { Entry("head-${it.id}", it.id, "goal", 20, 20, "UTC", Codec.json.encodeToString(it)) }, true)
        val restoration = StateRestorationTester(compose)
        var packet: ProgramComposerContinuity.Submission? = null
        restoration.setContent { MaterialTheme {
            GoalProgramComposer(state, ContentPack.load(), {}, submit = { submitted, _, _ -> packet = submitted }) {
                _, _, _ -> fail("Legacy save must not be used")
            }
        } }
        compose.onNodeWithText("Titre du programme").performScrollTo().performTextReplacement("Un programme relu")
        listOf(first, second).forEach { compose.onNodeWithText("Rattacher · ${it.name}").performScrollTo().performClick() }
        val oldMove = requireNotNull(compose.onNodeWithContentDescription("Monter · ${second.name}")
            .performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val oldEdit = requireNotNull(compose.onNodeWithContentDescription("Modifier · ${first.name}")
            .performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val oldSave = requireNotNull(compose.onNodeWithText("Créer le programme et ses objectifs")
            .performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.onNodeWithContentDescription("Retirer · ${first.name}").performScrollTo().performClick()
        compose.runOnIdle { oldMove(); oldEdit(); oldSave() }
        assertNull(packet)
        compose.onNodeWithText("1. ${second.name}").performScrollTo().assertExists()
        compose.onNodeWithText("2. ${first.name}").assertDoesNotExist()
        compose.onNodeWithText("Mettre à jour le brouillon").assertDoesNotExist()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("1. ${second.name}").performScrollTo().assertExists()
        compose.onNodeWithText("Créer le programme et ses objectifs").performScrollTo().performClick()
        assertNotNull(packet)
        assertEquals(listOf(second.id), packet!!.program.goalOrder)
        assertEquals(listOf(second.id), packet!!.goals.map { it.id })
        assertEquals(mapOf(second.id to second), packet!!.expected)
        assertEquals(listOf(first, second), state.goals)
    }
    @Test fun aCapturedCloseReadsTheLatestProgrammeMetadataBeforeOfferingDiscardAndPreservesItOnRotation() {
        val restoration = StateRestorationTester(compose)
        val fields = VolatileUiStateMemory()
        val source = GoalProgram("parent", "Source", created = 10, modified = 20)
        var closes = 0
        restoration.setContent { MaterialTheme { VolatileUiStateHost(fields) {
            GoalProgramForm(source, { closes++ }, reviewOnly = true) { _, _, _ -> fail("No review requested") }
        } } }
        val oldClose = requireNotNull(compose.onNodeWithText("Fermer").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val field = requireNotNull(compose.onNodeWithText("Titre").performScrollTo().fetchSemanticsNode().config[SemanticsActions.SetText].action)
        compose.runOnIdle { field(AnnotatedString("Saisie avant la prochaine image")); oldClose() }
        assertEquals(0, closes)
        compose.onNodeWithText("Abandonner les modifications ?").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Abandonner les modifications ?").assertExists()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText("Titre").performScrollTo().assertTextContains("Saisie avant la prochaine image")
        assertEquals(0, closes)
        assertEquals("Source", source.title)
    }
}

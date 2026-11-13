package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.GoalProgram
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
class CompositeProgramAxesJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun boundedSummaryExpandsAllSixRealAxesAndReturnsOneCanonicalAmbitionAfterRotation() {
        val restoration = StateRestorationTester(compose)
        val goal = CompositeAxesFixture.goal
        val state = CompositeAxesFixture.state()
        val reading = CompositeAxesFixture.read(state)
        var opened: String? = null
        restoration.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CompositeProgramAxesContent(goal, reading, null, onOpenAmbition = { opened = goal.id })
            }
        } }
        compose.onNodeWithTag("composite-program-axis-count").assertTextEquals("6 axes · une seule ambition conservée")
        compose.onNodeWithTag("composite-program-axis-2").assertExists()
        compose.onNodeWithTag("composite-program-axis-3").assertDoesNotExist()
        compose.onNodeWithTag("composite-program-all-axes").performScrollTo().performClick()
        reading.axes.forEachIndexed { index, axis ->
            compose.onNodeWithTag("composite-program-axis-$index").performScrollTo().assertExists()
            compose.onNodeWithText(axis.labelFr).assertExists()
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("composite-program-axis-5").performScrollTo().assertExists()
        compose.onNodeWithText("Départ déclaré : 84 kg").performScrollTo().assertExists()
        compose.onNodeWithText("Cible exprimée : 78 kg puis 72 kg").performScrollTo().assertExists()
        compose.onAllNodesWithText("Mesure : aucun repère disponible pour cet axe").assertCountEquals(5)
        compose.onNodeWithText("Mesure : aucun repère chiffré rattaché à cet axe").performScrollTo().assertExists()
        assertNull(opened)
        compose.onNodeWithTag("composite-program-open-ambition").performScrollTo().performClick()
        assertEquals(goal.id, opened)
        assertEquals(listOf(goal), state.goals)
        assertEquals(1, state.goalPrograms.size)
    }
    @Test fun aNewCurrentPhraseCannotKeepAxesTargetsOrMeasurementLabelsFromThePreviousReading() {
        var goal by mutableStateOf(CompositeAxesFixture.goal)
        var reading by mutableStateOf(CompositeAxesFixture.read())
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) { CompositeProgramAxesContent(goal, reading, null) }
        } }
        compose.onNodeWithTag("composite-program-all-axes").performScrollTo().performClick()
        compose.onNodeWithText("Cible exprimée : 140 kg").performScrollTo().assertExists()
        val fresh = goal.copy(name = "Je veux faire 20 tractions (actuellement 4) et faire 40 pompes (actuellement 15)")
        val parent: GoalProgram = CompositeAxesFixture.parent
        compose.runOnIdle {
            goal = fresh
            reading = CompositeAxesFixture.read(CompositeAxesFixture.state(fresh, parent))
        }
        compose.onNodeWithTag("composite-program-axis-count").assertTextEquals("2 axes · une seule ambition conservée")
        compose.onNodeWithText("Cible exprimée : 140 kg").assertDoesNotExist()
        compose.onNodeWithText("Départ déclaré : 84 kg").assertDoesNotExist()
        compose.onNodeWithText("Cible exprimée : 20 répétitions").performScrollTo().assertExists()
        compose.onNodeWithText("Cible exprimée : 40 répétitions").performScrollTo().assertExists()
        assertEquals(fresh, reading.context.sourceGoal)
        assertEquals(2, reading.axes.size)
    }
    @Test fun aLatePacketForThePreviousPhraseCannotShowItsOldAxesUnderTheCurrentPhrase() {
        val previous = CompositeAxesFixture.read()
        val current = CompositeAxesFixture.goal.copy(name = "Je veux faire 20 tractions (actuellement 4)")
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) { CompositeProgramAxesContent(current, previous, null) }
        } }
        compose.onNodeWithText(current.name).assertExists()
        compose.onNodeWithTag("composite-program-axis-count").assertDoesNotExist()
        compose.onNodeWithText("Cible exprimée : 140 kg").assertDoesNotExist()
        compose.onNodeWithText("Lecture des cibles et des repères…").assertExists()
        assertEquals(CompositeAxesFixture.goal, previous.context.sourceGoal)
    }

    @Test
    @Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", fontScale = 2f)
    fun twoAxesDoNotPermanentlyClipTheirTargetsOrRecordedSourcesInLargeText() {
        val goal = CompositeAxesFixture.goal.copy(name = "Je veux faire 20 tractions et faire 40 pompes")
        val raw = CompositeAxesFixture.read(CompositeAxesFixture.state(goal))
        assertEquals(2, raw.axes.size)
        val longFact = "Repère enregistré : " + "description synthétique de la source et de sa comparaison. ".repeat(12)
        val reading = raw.copy(axes = raw.axes.mapIndexed { index, axis ->
            axis.copy(measuredFr = "$index · $longFact")
        })
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) { CompositeProgramAxesContent(goal, reading, null) }
        } }
        compose.onNodeWithTag("composite-program-all-axes").assertDoesNotExist()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("0 · $longFact").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertTrue(layouts.isNotEmpty())
        assertFalse("No hidden expansion exists for two axes: their source text must not be ellipsized", layouts.single().hasVisualOverflow)
    }

}

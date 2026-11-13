package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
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
class CoachAnalysisSelectionJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun choose(label: String, text: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNode(hasText(text) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
    }
    @Test fun sixActualAxesRemainDistinctAfterImeAndRotationAndARemovedChoiceNeverBecomesAnotherGoal() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("SYNTHETIC-coach-choice", vm) }
        val composite = CompositeAxesFixture.goal
        val base = CompositeAxesFixture.state()
        val other = Goal("other", "SYNTHETIC autre objectif", null, "weight", 70.0, "kg", 1.0, null,
            GoalStatus.ACTIVE, 10, 20, lowerIsBetter = true)
        val row = Entry("other-head", other.id, "goal", 20, 20, "UTC", Codec.json.encodeToString(other))
        var state by mutableStateOf(Snapshot(base.entries + row, true))
        val restoration = StateRestorationTester(compose)
        try {
            restoration.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) { MaterialTheme {
                    CoachScreen(vm, state, {}, {}, {}, {}, {}, {}, clockMillis = { CompositeAxesFixture.now })
                } }
            }
            choose("Vue du Coach", "Tous mes objectifs")
            compose.onNodeWithText("Rechercher un objectif").performScrollTo().performTextReplacement("développé")
            compose.onNodeWithText("Rechercher un objectif").performImeAction()
            compose.onNodeWithText("Rechercher un objectif").assertIsNotFocused()
            choose("Vue du Coach", "Analyse et progression")
            choose("Objectif analysé", composite.name)
            compose.awaitOrDump("real composite reading") { compose.onAllNodesWithTag("composite-program-axis-count").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("composite-program-all-axes").performScrollTo().performClick()
            restoration.emulateSavedInstanceStateRestore()
            compose.awaitOrDump("composite reading recomputed after restoration") {
                compose.onAllNodesWithTag("composite-program-axis-count").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("composite-program-axis-count").performScrollTo()
                .assertTextEquals("6 axes · une seule ambition conservée")
            compose.onNodeWithTag("composite-program-axis-5").performScrollTo().assertExists()
            compose.onNodeWithText("Départ déclaré : 84 kg").performScrollTo().assertExists()
            compose.onNodeWithText("Cible exprimée : 78 kg puis 72 kg").performScrollTo().assertExists()
            compose.onAllNodesWithText("Mesure : aucun repère disponible pour cet axe").assertCountEquals(5)
            compose.onNodeWithText("Mesure : aucun repère chiffré rattaché à cet axe").assertExists()
            assertEquals(composite.id, coachAnalysisGoal(composite.id, state.goals)?.id)
            val measuredAt = CompositeAxesFixture.now - 1000
            val result = SetResult("SYNTHETIC-real-set", "bench-step", "bench", Block.MAIN, 1, measuredAt,
                Load(LoadKind.BAR_TOTAL, 50.0, "bar20", 20.0), reps = 5, techniqueOk = true)
            val actual = Activity("SYNTHETIC-real-activity", "strength", measuredAt, "Pacific/Auckland", sources = emptyList(), sets = listOf(result))
            val measured = Snapshot(base.entries + row + Entry("actual-head", actual.id, "activity", measuredAt, measuredAt,
                actual.zone, Codec.json.encodeToString(actual)), true)
            val reading = CompositeProgramAxesBinding.read(composite, measured.goalPrograms, measured, vm.pack,
                CompositeAxesFixture.now, java.time.ZoneOffset.UTC)
            val lift = reading.axes.single { it.goal.kind == com.programmesport.programme.ProgramSheet.Kind.LIFT }
            compose.runOnIdle { state = measured }
            compose.awaitOrDump("recorded set remains an explicitly qualified estimate") {
                compose.onAllNodesWithText(lift.measuredFr).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(lift.measuredFr).performScrollTo().assertTextEquals(lift.measuredFr)
            assertTrue(lift.measuredFr.contains("Repère estimé"))
            assertTrue(lift.measuredFr.contains("comparaison non confirmée"))
            assertTrue(lift.measuredFr.contains("kg au total"))
            compose.onNodeWithText("Cible exprimée : 140 kg").performScrollTo().assertExists()
            assertEquals(50.0, state.activities.single().sets.single().load.kg!!, 0.0)
            assertEquals(5, state.activities.single().sets.single().reps)
            assertNull(state.activities.single().sets.single().rir)
            compose.onAllNodesWithText(result.id, substring = true).assertCountEquals(0)
            compose.runOnIdle { state = Snapshot(listOf(row), true) }
            compose.onNodeWithTag("coach-analysis-unavailable").performScrollTo().assertExists()
            compose.onNodeWithText("Repère actuel", substring = true).assertDoesNotExist()
            assertNull(coachAnalysisGoal(composite.id, state.goals))
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("coach-analysis-unavailable").performScrollTo().assertExists()
            choose("Objectif analysé", other.name)
            compose.onNodeWithTag("coach-analysis-unavailable").assertDoesNotExist()
            assertEquals(listOf(other), state.goals)
        } finally { compose.runOnIdle { models.clear() } }
    }
}

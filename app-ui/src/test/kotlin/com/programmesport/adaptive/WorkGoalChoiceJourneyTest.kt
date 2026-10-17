package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** User action -> targeted ID -> committed state -> Coach; synthetic database only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class, qualifiers = "fr-rFR-w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class WorkGoalChoiceJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun choosingAndArchivingSecondGoalLeavesFirstGoalAndCoachIntactAfterRecreation() {
        var vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis() - 86400000
        val run = Goal("a-run21", "21 km synthétique", "run", "run_21k_seconds", null, "s", 1.0,
            null, GoalStatus.ACTIVE, now, now)
        val pull = run.copy(id = "z-pull", name = "Tractions synthétiques", quality = "pull", metric = "pullup_max", unit = "répétitions")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("goal", run.id, Codec.json.encodeToString(run), now)
            vm.repo.put("goal", pull.id, Codec.json.encodeToString(pull), now)
        }
        compose.awaitOrDump("both synthetic goals loaded") { vm.state.value.goals.size == 2 }
        compose.openProductDestination("progress")
        val tag = "progress-line-goal:${pull.id}"
        compose.awaitOrDump("second goal visible") { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.awaitOrDump("selected goal detail") { compose.onAllNodesWithTag("progress-goal-manage").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("progress-goal-manage").performScrollTo().performClick()
        compose.awaitOrDump("archive action") { compose.onAllNodesWithTag("goal-action-archive").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("goal-action-archive").performScrollTo().performClick()
        compose.awaitOrDump("second goal archived durably") { vm.state.value.goals.find { it.id == pull.id }?.status == GoalStatus.ARCHIVED }
        compose.activityRule.scenario.recreate()
        vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("goals reloaded") { vm.state.value.loaded && vm.state.value.goals.size == 2 }
        assertEquals(run, vm.state.value.goals.first { it.id == run.id })
        assertEquals(GoalStatus.ARCHIVED, vm.state.value.goals.first { it.id == pull.id }.status)
        assertEquals(listOf(run.id), Coach.focusedGoals(vm.state.value.input(vm.pack)).map { it.id })
        assertTrue(vm.state.value.activities.isEmpty())
    }
    @Test fun selectingOnlyTractionsMustNotLeaveRoadmapBoundToFirstRunningGoal() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis() - 86400000
        val run = Goal("a-run21", "21 km synthétique", "run", "run_21k_seconds", null, "s", 1.0,
            null, GoalStatus.ACTIVE, now, now)
        val pull = run.copy(id = "z-pull", name = "Tractions synthétiques", quality = "pull", metric = "pullup_max", unit = "répétitions")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("goal", run.id, Codec.json.encodeToString(run), now)
            vm.repo.put("goal", pull.id, Codec.json.encodeToString(pull), now)
        }
        compose.awaitOrDump("two goals loaded") { vm.state.value.goals.size == 2 }
        compose.openProductDestination("coach")
        compose.awaitOrDump("running focus chip") {
            compose.onAllNodesWithText("Course · 21 km synthétique").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Course · 21 km synthétique").performScrollTo().performClick()
        compose.awaitOrDump("only pullup selected and persisted") {
            vm.state.value.settings.coachGoalIds == setOf(pull.id)
        }
        assertEquals(listOf(pull.id), Coach.focusedGoals(vm.state.value.input(vm.pack)).map { it.id })
        // The current source binds this button to activeGoals.first(), ignoring the focused set.
        compose.onNodeWithText("Feuille de route adaptative : Tractions synthétiques").assertExists().performScrollTo().performClick()
        assertEquals(run, vm.state.value.goals.first { it.id == run.id })
        assertTrue(vm.state.value.activities.isEmpty())
    }

}

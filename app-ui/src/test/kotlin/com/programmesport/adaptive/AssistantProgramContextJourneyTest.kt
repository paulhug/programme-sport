package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real programme detail→Assistant→rotation→return; no local model, network or Health SDK. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantProgramContextJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, test: () -> Boolean) = compose.awaitOrDump(label, 30000, test)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }; node.performClick()
    }
    private fun fixture(): Pair<AppModel, GoalProgram> {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val exact = GoalProgram("exact-program", "Programme choisi", created = now, modified = now)
        val other = GoalProgram("other-program", "NE PAS CHOISIR", created = now - 1000, modified = now - 1000)
        val child = Goal("exact-child", "Repère choisi", "aerobic", "exercise_run_distance", 10000.0, "m", 1.0,
            null, GoalStatus.ACTIVE, now, now, programId = exact.id)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = false)))
            vm.repo.put("goal_program", exact.id, Codec.json.encodeToString(exact))
            vm.repo.put("goal_program", other.id, Codec.json.encodeToString(other))
            vm.repo.put("goal", child.id, Codec.json.encodeToString(child))
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false; vm.cloudPreferences.forced = "ENGINE" }
        ready("programmes loaded") { vm.state.value.goalPrograms.size == 2 }
        compose.openProductDestination("goal-projects")
        ready("goal-program-${exact.id}") { has("goal-program-${exact.id}") }; compose.onNodeWithTag("goal-program-${exact.id}").performScrollTo().performTouchInput { click(androidx.compose.ui.geometry.Offset(width / 2f, 24f)) }; tap("program-ask-assistant")
        ready("exact program context") { has("assistant-input") && compose.onAllNodesWithText("Programme choisi").fetchSemanticsNodes().isNotEmpty() }
        return vm to exact
    }
    @Test fun programIdentityAndUnsentQuestionSurviveRotationAndReturnToTheSameDetail() {
        val (vm, exact) = fixture()
        val initial = vm.assistantDraft
        assertTrue(initial.contains("ce programme"))
        compose.activityRule.scenario.recreate()
        ready("context restored") { has("assistant-input") && compose.onAllNodesWithText("Programme choisi").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(initial, vm.assistantDraft)
        tap("assistant-send")
        ready("canonical contextual turn") { vm.assistantPending.value == null && vm.assistantTurns.value > 0 }
        compose.repositoryFixture {
            val turn = vm.repo.conversation(vm.assistantConversation.value).last()
            assertEquals(AssistantContextSelection("program", exact.id), turn.selectedContext)
            assertTrue(turn.engineFacts.any { it.contains("Repère choisi") })
            assertFalse(turn.answer.contains("NE PAS CHOISIR"))
            assertFalse(turn.actions.any { it.kind == AssistantActions.OPEN_GOAL })
        }
        tap("assistant-origin-back")
        ready("same program detail") { has("program-ask-assistant") && compose.onAllNodesWithText("Programme choisi").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun deletedProgramDoesNotSelectTheOtherProgramOrItsFirstGoalAtSendOrReturn() {
        val (vm, exact) = fixture()
        compose.repositoryFixture { vm.repo.deleteGoalProgram(exact.id) }
        ready("deleted source visible") { vm.state.value.goalPrograms.none { it.id == exact.id } }
        tap("assistant-send")
        ready("unavailable context answered locally") { vm.assistantPending.value == null && vm.assistantTurns.value > 0 }
        compose.repositoryFixture {
            val turn = vm.repo.conversation(vm.assistantConversation.value).last()
            assertEquals(AssistantContextSelection("program", exact.id), turn.selectedContext)
            assertTrue(turn.actions.isEmpty())
            assertFalse(turn.answer.contains("NE PAS CHOISIR")); assertFalse(turn.answer.contains("Repère choisi"))
        }
        tap("assistant-origin-back")
        ready("missing parent stays missing") { has("program-parent-unavailable") }
        assertFalse(has("program-ask-assistant"))
    }
}

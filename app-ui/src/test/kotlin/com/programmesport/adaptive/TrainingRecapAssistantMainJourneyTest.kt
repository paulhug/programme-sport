package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.copilot.CopilotReadings
import com.programmesport.experience.copilot.SelfNode
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real Main/Room recap → canonical correction → Assistant context → return, with no training write from navigation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingRecapAssistantMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 60_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }
    private fun selection(vm: AppModel): AssistantContextSelection? {
        val before = vm.assistantTurns.value
        tap("assistant-send")
        compose.awaitOrDump("question de bilan traitée", 60_000) { vm.assistantPending.value == null && vm.assistantTurns.value > before }
        return compose.repositoryFixture { vm.repo.conversation(vm.assistantConversation.value).last().selectedContext }
    }
    private fun backToRecap() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        await("training-recap")
    }

    @Test fun correctedSetAndWarmupAskAboutTheirExactSourcesAfterRecreationAndReturnWithoutChangingTheWorkout() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val warm = Step("SYNTHETIC-warm", "wall_pushup", Block.WARMUP, 1, reps = 5, rest = 0, instruction = "", purpose = "")
        val work = warm.copy(id = "SYNTHETIC-work", block = Block.MAIN, sets = 2, reps = 8, rest = 60)
        val plan = Plan("SYNTHETIC-recap-plan", "Bilan source synthétique", "strength", listOf(warm, work))
        val clock = vm.activeSession.runtime.clock.now()
        val source = SessionReducer.start("SYNTHETIC-recap-session", plan, clock.wall, clock)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.start(source, Decision("SYNTHETIC-recap-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { vm.activeSession.startFromVisibleUi(source.id) }
        // A started session may already fill the screen (no navigation bar): open Training only if it is not shown.
        compose.waitForIdle()
        if (!has("training-live") && !has("live-session-bar")) compose.openProductDestination("training")
        compose.awaitOrDump("guidage ouvert", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        tap("training-validate")
        compose.awaitOrDump("échauffement validé", 30_000) { vm.state.value.live?.actual?.size == 1 && !vm.busy.value }
        tap("training-ready")
        tap("training-effort-mode-rpe")
        tap("training-rpe-7")
        tap("training-validate")
        compose.awaitOrDump("travail validé", 30_000) { vm.state.value.live?.actual?.size == 2 && !vm.busy.value }
        tap("training-finish")
        tap("training-finish-confirm")
        await("training-recap")
        val performed = vm.state.value.sessions.single { it.id == source.id }.actual.last()
        val oldAsk = compose.onNodeWithTag("training-recap-ask").capturedClick()
        tap("training-correct-${performed.id}")
        tap("training-correct-rpe-8")
        tap("training-correct-save")
        compose.awaitOrDump("correction canonique du ressenti", 30_000) {
            vm.state.value.sessions.single { it.id == source.id }.actual.last().rpe == 8.0 && !vm.busy.value
        }
        compose.runOnUiThread { oldAsk() }
        compose.waitForIdle()
        assertFalse(has("assistant-input"))
        val rotationAsk = compose.onNodeWithTag("training-recap-ask").capturedClick()
        compose.activityRule.scenario.recreate()
        await("training-recap")
        compose.runOnUiThread { rotationAsk() }
        compose.waitForIdle()
        assertFalse(has("assistant-input"))
        val corrected = compose.repositoryFixture { Snapshot(vm.repo.current(), true).sessions.single { it.id == source.id } }
        val before = compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind in setOf("session", "activity", "benchmark", "test", "raw_activity") } }
        tap("session-comparison-toggle-WARMUP")
        tap("session-comparison-ask-${warm.id}")
        await("assistant-selected-context")
        assertEquals(AssistantContextSelection("session", source.id, reading = "step:${warm.id}"), selection(vm))
        backToRecap()
        tap("training-recap-explain-set-${performed.id}")
        await("assistant-selected-context")
        assertEquals(CopilotReadings.selection(SelfNode.SetRecord(source.id, performed.id), reading = "set-load"), selection(vm))
        backToRecap()
        assertEquals(corrected, compose.repositoryFixture { Snapshot(vm.repo.current(), true).sessions.single { it.id == source.id } })
        assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind in setOf("session", "activity", "benchmark", "test", "raw_activity") } })
        assertEquals(performed.copy(rpe = 8.0), corrected.actual.last())
        assertEquals(listOf(warm.id, work.id), corrected.actual.map { it.step })
        assertEquals(Stage.ABORTED, corrected.stage)
    }
}

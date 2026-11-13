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

/** Actual Assistant → clarification → shared live review → atomic edit, without a fabricated finish. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantLiveBudgetJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 60_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    @Test fun remainingTimeIsChosenExplicitlyAndOnlyFutureWorkChangesAfterConfirmation() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val foundation = vm.pack.templates.single { it.id == "foundation" }
        val warm = foundation.steps.first { it.block == Block.WARMUP }
        val current = foundation.steps.single { it.exercise == "wall_pushup" }
        val future = foundation.steps.single { it.exercise == "squat" }.copy(sets = 4)
        val cool = foundation.steps.last { it.block == Block.COOLDOWN }
        val plan = foundation.copy(steps = listOf(warm, current, future, cool))
        val clock = vm.activeSession.runtime.clock.now()
        val performed = SetResult("SYNTHETIC-budget-actual", current.id, current.exercise, current.block, 1,
            clock.wall, current.load, reps = 5, rpe = 8.0)
        val original = SessionReducer.start("SYNTHETIC-assistant-budget", plan, clock.wall, clock).copy(
            current = current.id, stage = Stage.WORK, done = setOf(warm.id), actual = listOf(performed))
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.start(original, Decision("SYNTHETIC-budget-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { vm.activeSession.startFromVisibleUi(original.id) }
        compose.awaitOrDump("séance canonique disponible", 30_000) { vm.state.value.sessions.any { it.id == original.id } }
        compose.awaitOrDump("séance ouverte avant demande", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        await("training-live")
        compose.openProductDestination("assistant")
        await("assistant-input")
        compose.onNodeWithTag("assistant-input").performTextReplacement("Raccourcis ma séance à 6 minutes")
        val turnsBefore = vm.assistantTurns.value
        tap("assistant-send")
        compose.awaitOrDump("clarification total ou restant", 60_000) {
            vm.assistantPending.value == null && vm.assistantTurns.value > turnsBefore &&
                compose.onAllNodesWithText("Encore 6 min").fetchSemanticsNodes().isNotEmpty()
        }
        fun sports() = compose.repositoryFixture { vm.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "decision", "goal", "test", "observation", "pain", "equipment")
        } }
        val before = sports()
        compose.onNodeWithText("Encore 6 min").performScrollTo().performClick()
        await("assistant-action-review")
        tap("assistant-action-review")
        await("live-budget-sheet")
        compose.onNodeWithTag("live-budget-remaining").assertIsSelected()
        assertFalse(has("live-budget-review"))
        assertEquals(before, sports())
        tap("live-budget-calculate")
        tap("live-budget-review")
        await("live-budget-apply")
        assertEquals(before, sports())
        tap("live-budget-apply")
        compose.awaitOrDump("réduction future enregistrée", 30_000) {
            vm.state.value.sessions.singleOrNull { it.id == original.id }?.retired?.contains(future.id) == true
        }
        compose.awaitOrDump("confirmation fermée après sa propre écriture", 30_000) { !has("live-budget-sheet") }
        assertFalse(vm.message.value?.contains("La séance a changé") == true)
        val reopened = compose.repositoryFixture { Snapshot(vm.repo.current(), true) }
        val changed = reopened.sessions.single()
        assertEquals(original.id, changed.id)
        assertEquals(original.actual, changed.actual)
        assertEquals(original.current, changed.current)
        assertEquals(original.stage, changed.stage)
        assertEquals(original.done, changed.done)
        assertNull(changed.finished)
        assertTrue(reopened.activities.isEmpty())
        assertEquals(current, changed.plan.steps.single { it.id == current.id })
        assertEquals(warm, changed.plan.steps.single { it.id == warm.id })
        assertEquals(cool, changed.plan.steps.single { it.id == cool.id })
        assertEquals(future, changed.plan.steps.single { it.id == future.id })
        val added = changed.plan.steps.single { step -> original.plan.steps.none { it.id == step.id } }
        assertEquals(future.exercise, added.exercise)
        assertEquals(future.load, added.load)
        assertEquals(future.rest, added.rest)
        assertTrue(added.sets < future.sets || added.reps!! < future.reps!!)
        assertEquals(1, changed.actions.size - original.actions.size)
        val requested = compose.repositoryFixture { vm.repo.conversation(vm.assistantConversation.value).last() }
        assertEquals(original.id, requested.selectedContext!!.id)
        assertTrue(requested.userText.contains("il me reste 6 minutes"))
    }
}

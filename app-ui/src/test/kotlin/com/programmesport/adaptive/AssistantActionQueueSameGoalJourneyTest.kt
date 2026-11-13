package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.*
import java.time.format.DateTimeFormatter
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Reproduces the former source-binding stop after a legitimate deadline receipt in real Main. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantActionQueueSameGoalJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    // The canonical P4 source is intentionally internal to data-local. Inspect it only in
    // this fixture: keep the full-Goal equality instead of weakening it to an entity id.
    private fun sourceGoal(draft: ActionDraft): Goal? = ActionDraft::class.java.getDeclaredField("goal")
        .apply { isAccessible = true }.get(draft) as Goal?
    private fun ready(label: String, test: () -> Boolean) = compose.awaitOrDump(label, 30000, test)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }; node.performClick()
    }
    private fun review(label: String) {
        ready(label) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(label).performScrollTo().performClick()
        ready("P4 prepared") { has("action-card-prepared") }
    }
    @Test fun twoActionsOnTheSameGoalHaveFreshPreviewsAndSeparateConfirmationsWithoutAnExtraRereadButton() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val zone = ZoneId.of("Europe/Paris")
        val now = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        val deadline = today.plusDays(90).atStartOfDay(zone).toInstant().toEpochMilli()
        val goal = Goal("same-goal-queue", "Distance régulière", "aerobic", "exercise_run_distance", 10000.0, "m",
            1.0, now + 60 * 86400000L, GoalStatus.ACTIVE, now - 86400000L, now - 86400000L,
            exerciseTarget = ExerciseGoalSpec("run", GoalMeasure.DISTANCE))
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, localAssistantEnabled = false)))
            vm.repo.put("goal", goal.id, Codec.json.encodeToString(goal))
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false; vm.cloudPreferences.forced = "ENGINE" }
        ready("goal loaded") { vm.state.value.goals.singleOrNull() == goal }
        compose.openProductDestination("assistant")
        ready("composer") { has("assistant-input") }
        val date = today.plusDays(90).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
        compose.onNodeWithTag("assistant-input").performTextReplacement(
            "Prolonge mon objectif Distance régulière au $date puis modifie ma cible Distance régulière à 12 km")
        tap("assistant-send")
        ready("compound source") { compose.onAllNodesWithText("Voir les actions séparées").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Voir les actions séparées").performScrollTo().performClick()
        tap("assistant-queue-prepare")
        review("Vérifier la modification")
        assertEquals("extend_goal_deadline", vm.actionDraft.value!!.capability)
        assertEquals(goal, vm.state.value.goals.single())
        tap("action-confirm")
        ready("deadline receipt") { vm.actionReceipt.value?.capability == "extend_goal_deadline" }
        val first = requireNotNull(vm.actionReceipt.value)
        tap("action-close")
        ready("next action awaiting its usual gesture") { compose.onAllNodesWithText("Préparer l’action 2").fetchSemanticsNodes().isNotEmpty() }
        val afterDeadline = vm.state.value.goals.single()
        assertEquals(deadline, afterDeadline.deadline); assertEquals(goal.target, afterDeadline.target)
        tap("assistant-queue-prepare")
        review("Vérifier la nouvelle cible")
        assertEquals("adjust_goal_target", vm.actionDraft.value!!.capability)
        assertEquals(afterDeadline, sourceGoal(requireNotNull(vm.actionDraft.value)))
        assertEquals(afterDeadline, vm.state.value.goals.single())
        tap("action-confirm")
        ready("second receipt") { vm.actionReceipt.value?.capability == "adjust_goal_target" }
        val second = requireNotNull(vm.actionReceipt.value)
        assertNotEquals(first.revision, second.revision)
        tap("action-close")
        ready("both independently confirmed") { compose.onAllNodesWithText("Les 2 actions ont chacune un reçu vérifié.").fetchSemanticsNodes().isNotEmpty() }
        compose.repositoryFixture {
            val snapshot = Snapshot(vm.repo.current(), true)
            assertEquals(12000.0, snapshot.goals.single().target!!, 0.0)
            assertEquals(deadline, snapshot.goals.single().deadline)
            assertTrue(snapshot.activities.isEmpty()); assertTrue(snapshot.sessions.isEmpty())
            val turns = vm.repo.conversation(vm.assistantConversation.value)
            assertEquals(3, turns.size); assertEquals(2, turns.count { it.confirmed })
            assertEquals(1, turns.count { it.confirmed && it.receipt.endsWith(first.revision) })
            assertEquals(1, turns.count { it.confirmed && it.receipt.endsWith(second.revision) })
        }
    }
}

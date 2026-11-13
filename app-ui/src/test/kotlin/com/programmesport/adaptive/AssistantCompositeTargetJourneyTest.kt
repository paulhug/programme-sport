package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.programme.ProgramSheet
import java.time.*
import java.time.format.DateTimeFormatter
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual chat → full P4 → cancellation/thread switch → confirmation → canonical undo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantCompositeTargetJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 30_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }
    @Test fun compositeReviewCannotWriteAfterDismissOrConversationSwitchAndKeepsEveryOtherTarget() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val zone = ZoneId.of("Europe/Paris")
        val now = System.currentTimeMillis()
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
            "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; " +
            "améliorer mon cardio ; échéance le ${date.plusMonths(6).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))}"
        val original = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null,
            "", 1.0, null, GoalStatus.ACTIVE, now - 1000, now - 1000,
            ambitionConfiguration = AmbitionProtocols.configure(phrase, vm.pack, emptyList()))
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, localAssistantEnabled = false)))
            vm.repo.put("goal", original.id, Codec.json.encodeToString(original))
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false }
        compose.awaitOrDump("canonical composite loaded") { vm.state.value.goals.any { it == original } }
        compose.openProductDestination("assistant")
        await("assistant-input")
        compose.onNodeWithTag("assistant-input").performTextReplacement("Modifie ma cible développé couché à 150 kg pour ${original.id}")
        tap("assistant-send")
        await("assistant-action-review")
        val owner = vm.assistantConversation.value
        val oldReview = requireNotNull(compose.onNodeWithTag("assistant-action-review").fetchSemanticsNode()
            .config[SemanticsActions.OnClick].action)
        fun current() = compose.repositoryFixture { Snapshot(vm.repo.current(), true).goals.single() }
        tap("assistant-action-review")
        await("action-card-prepared")
        assertEquals(original, current())
        val abandoned = requireNotNull(vm.actionDraft.value)
        assertEquals("adjust_composite_target", abandoned.capability)
        tap("action-dismiss")
        compose.runOnIdle { vm.confirmCapabilityAction(abandoned) }
        compose.awaitOrDump("cancelled review discarded") { vm.actionDraft.value == null }
        assertEquals(original, current())
        compose.runOnIdle { vm.newAssistantConversation(); oldReview() }
        compose.waitForIdle()
        assertNull(vm.actionDraft.value)
        assertEquals(original, current())
        compose.runOnIdle { vm.openAssistantConversation(owner) }
        await("assistant-action-review")
        tap("assistant-action-review")
        await("action-card-prepared")
        tap("action-confirm")
        compose.awaitOrDump("composite receipt") { vm.actionReceipt.value?.capability == "adjust_composite_target" }
        val changed = current()
        val before = ProgramSheet.parse(original.name, date, vm.pack.exercises)
        val after = ProgramSheet.parse(changed.name, date, vm.pack.exercises)
        assertEquals(6, after.goals.size)
        assertEquals(listOf(150.0), after.goals.single { it.exercise == "bench" }.targets)
        assertEquals(before.goals.drop(1), after.goals.drop(1))
        assertEquals(180, after.goals.single { it.exercise == "pushup" }.windowSeconds)
        assertNotNull(changed.heldPath)
        tap("action-undo")
        compose.awaitOrDump("composite canonical undo") { vm.state.value.goals.singleOrNull() == original }
        assertEquals(original, current())
        compose.repositoryFixture { assertFalse(vm.repo.conversation(owner).single().confirmed) }
    }
}

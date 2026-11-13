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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantProposalCorrectionJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 30_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }
    @Test fun correctingTheActualChatProposalRetiresItsOldButtonAndRequiresFreshCancelableP4() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val zone = ZoneId.of("Europe/Paris")
        val now = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
            "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; " +
            "échéance le ${today.plusMonths(6).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))}"
        val original = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null, "", 1.0,
            null, GoalStatus.ACTIVE, now - 1000, now - 1000, ambitionConfiguration = AmbitionProtocols.configure(phrase, vm.pack, emptyList()))
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, localAssistantEnabled = false)))
            vm.repo.put("goal", original.id, Codec.json.encodeToString(original))
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false }
        compose.awaitOrDump("composite loaded") { vm.state.value.goals.any { it == original } }
        compose.openProductDestination("assistant")
        await("assistant-input")
        compose.onNodeWithTag("assistant-input").performTextReplacement("Modifie ma cible développé couché à 150 kg pour ${original.id}")
        tap("assistant-send")
        await("assistant-action-review")
        val old = requireNotNull(compose.onNodeWithTag("assistant-action-review").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val first = compose.repositoryFixture { vm.repo.conversation(vm.assistantConversation.value).single() }
        compose.runOnIdle { org.robolectric.shadows.ShadowSystemClock.advanceBy(Duration.ofMillis(1)) }
        compose.onNodeWithTag("assistant-input").performTextReplacement("Non, plutôt 160 kg")
        val storageLock = Repository::class.java.getDeclaredField("mutex").apply { isAccessible = true }.get(vm.repo) as Mutex
        runBlocking { storageLock.lock() }
        try {
            tap("assistant-send")
            compose.runOnIdle { old() }
            assertNotNull(vm.assistantPending.value)
            assertNull(vm.actionDraft.value)
        } finally { storageLock.unlock() }
        compose.awaitOrDump("old review retired and correction proposed") {
            vm.assistantPending.value == null && compose.onAllNodesWithTag("assistant-action-review").fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithText("Non, plutôt 160 kg").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { old() }
        compose.waitForIdle()
        assertNull(vm.actionDraft.value)
        compose.repositoryFixture {
            assertEquals(original, Snapshot(vm.repo.current(), true).goals.single())
            val turns = vm.repo.conversation(vm.assistantConversation.value)
            assertEquals(2, turns.size)
            assertTrue(turns.single { it.id == first.id }.actions.none { it.kind == AssistantActions.REVIEW })
            assertTrue(turns.none { it.confirmed })
        }
        tap("assistant-action-review")
        await("action-card-prepared")
        val cancelled = requireNotNull(vm.actionDraft.value)
        assertTrue(cancelled.after.contains("160 kg"))
        tap("action-dismiss")
        compose.runOnIdle { vm.confirmCapabilityAction(cancelled) }
        compose.repositoryFixture { assertEquals(original, Snapshot(vm.repo.current(), true).goals.single()) }
        tap("assistant-action-review")
        await("action-card-prepared")
        tap("action-confirm")
        compose.awaitOrDump("revised target receipt") { vm.actionReceipt.value?.capability == "adjust_composite_target" }
        compose.repositoryFixture {
            val after = Snapshot(vm.repo.current(), true).goals.single()
            val beforeSheet = ProgramSheet.parse(original.name, today, vm.pack.exercises)
            val afterSheet = ProgramSheet.parse(after.name, today, vm.pack.exercises)
            assertEquals(6, afterSheet.goals.size)
            assertEquals(listOf(160.0), afterSheet.goals.single { it.exercise == "bench" }.targets)
            assertEquals(beforeSheet.goals.drop(1), afterSheet.goals.drop(1))
            assertEquals(180, afterSheet.goals.single { it.exercise == "pushup" }.windowSeconds)
            val turns = vm.repo.conversation(vm.assistantConversation.value)
            assertFalse(turns.single { it.id == first.id }.confirmed)
            assertTrue(turns.single { it.id != first.id }.confirmed)
        }
    }
}

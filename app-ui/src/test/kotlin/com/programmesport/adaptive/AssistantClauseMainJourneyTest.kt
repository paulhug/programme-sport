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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantClauseMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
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
    @Test fun namedRenameWithoutAttachedContextThenPronounUsesTheSameCanonicalProgrammeAndTwoActualConfirmations() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val parent = GoalProgram("exact-id", "Cap hiver", created = now - 1000, modified = now - 1000)
        val other = parent.copy(id = "other", title = "Autre cap")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = false)))
            listOf(parent, other).forEach { vm.repo.put("goal_program", it.id, Codec.json.encodeToString(it)) }
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false; vm.cloudPreferences.forced = "ENGINE" }
        ready("programmes loaded") { vm.state.value.goalPrograms.size == 2 }
        compose.openProductDestination("assistant")
        ready("composer") { has("assistant-input") }
        compose.onNodeWithTag("assistant-input").performTextReplacement("Explique comment mettre Autre cap en pause ; ne mets pas Autre cap en pause ; renomme le programme Cap hiver «Cap printemps» puis mets ce programme en pause")
        tap("assistant-send")
        ready("compound proposal") { compose.onAllNodesWithText("Voir les actions séparées").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Voir les actions séparées").performScrollTo().performClick()
        tap("assistant-queue-prepare")
        review("Vérifier les métadonnées du programme")
        assertEquals("edit_program_metadata", vm.actionDraft.value!!.capability)
        assertEquals(parent, vm.state.value.goalPrograms.single { it.id == parent.id })
        tap("action-confirm")
        ready("rename receipt") { vm.actionReceipt.value?.capability == "edit_program_metadata" }
        val first = requireNotNull(vm.actionReceipt.value)
        tap("action-close")
        ready("pronoun requires new explicit preparation") { compose.onAllNodesWithText("Préparer l’action 2").fetchSemanticsNodes().isNotEmpty() }
        assertEquals("Cap printemps", vm.state.value.goalPrograms.single { it.id == parent.id }.title)
        assertEquals(GoalProgramStatus.ACTIVE, vm.state.value.goalPrograms.single { it.id == parent.id }.status)
        tap("assistant-queue-prepare")
        review("Vérifier la pause du programme")
        assertEquals(parent.id, vm.actionDraft.value!!.entity)
        assertEquals("pause_program", vm.actionDraft.value!!.capability)
        tap("action-confirm")
        ready("pause receipt") { vm.actionReceipt.value?.capability == "pause_program" }
        val second = requireNotNull(vm.actionReceipt.value)
        assertEquals(first.entity, second.entity); assertNotEquals(first.revision, second.revision)
        tap("action-close")
        ready("two exact receipts") { compose.onAllNodesWithText("Les 2 actions ont chacune un reçu vérifié.").fetchSemanticsNodes().isNotEmpty() }
        compose.repositoryFixture {
            val snapshot = Snapshot(vm.repo.current(), true)
            assertEquals("Cap printemps", snapshot.goalPrograms.single { it.id == parent.id }.title)
            assertEquals(GoalProgramStatus.PAUSED, snapshot.goalPrograms.single { it.id == parent.id }.status)
            assertEquals(other, snapshot.goalPrograms.single { it.id == other.id })
            assertTrue(snapshot.activities.isEmpty()); assertTrue(snapshot.sessions.isEmpty())
            val turns = vm.repo.conversation(vm.assistantConversation.value)
            assertEquals(3, turns.size); assertEquals(2, turns.count { it.confirmed })
            val child = turns.single { it.confirmed && it.receipt.endsWith(second.revision) }
            assertEquals("Mets ce programme en pause.", child.userText)
            assertEquals(AssistantContextSelection("program", parent.id), child.selectedContext)
        }
    }
}

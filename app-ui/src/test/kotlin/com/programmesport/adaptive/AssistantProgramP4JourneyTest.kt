package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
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
class AssistantProgramP4JourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, test: () -> Boolean) = compose.awaitOrDump(label, 30000, test)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }; node.performClick()
    }
    private fun send(text: String) { compose.onNodeWithTag("assistant-input").performTextReplacement(text); tap("assistant-send") }
    private fun review(label: String) {
        ready(label) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(label).performScrollTo().performClick()
        ready("real P4 prepared") { has("action-card-prepared") }
    }
    private data class Fixture(val vm: AppModel, val parent: GoalProgram, val goals: List<Goal>, val activity: Activity)
    private fun fixture(): Fixture {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val parent = GoalProgram("program-real-p4", "Cap sportif", defaultPriority = 1.0, created = now - 1000, modified = now - 1000)
        val goals = listOf(GoalStatus.ACTIVE, GoalStatus.PAUSED, GoalStatus.COMPLETE).mapIndexed { i, status ->
            Goal("program-child-$i", "Distance $i", "aerobic", "exercise_run_distance", 10000.0, "m", 1.0,
                null, status, now - 1000, now - 1000, programId = parent.id)
        }
        val activity = Activity("unrelated-planned", "run", now + 86400000L, "UTC", duration = 1200, sources = emptyList(), state = ActivityState.PLANNED)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = false, assistantHealthAccess = false)))
            vm.repo.put("goal_program", parent.id, Codec.json.encodeToString(parent))
            goals.forEach { vm.repo.put("goal", it.id, Codec.json.encodeToString(it)) }
            vm.repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false; vm.cloudPreferences.forced = "ENGINE" }
        ready("programme loaded") { vm.state.value.goalPrograms.singleOrNull() == parent }
        compose.openProductDestination("goal-projects")
        ready("goal-program-${parent.id}") { has("goal-program-${parent.id}") }; compose.onNodeWithTag("goal-program-${parent.id}").performScrollTo().performTouchInput { click(androidx.compose.ui.geometry.Offset(width / 2f, 24f)) }; tap("program-ask-assistant")
        ready("exact programme context") { has("assistant-input") }
        return Fixture(vm, parent, goals, activity)
    }
    @Test fun freePauseThenExplicitNamedResumeUseTwoRealReceiptsAndNeverReactivateChildGoalsOrCreateSessions() {
        val f = fixture()
        send("Mets ce programme en pause")
        review("Vérifier la pause du programme")
        assertEquals("pause_program", f.vm.actionDraft.value!!.capability)
        assertEquals(f.parent, f.vm.state.value.goalPrograms.single())
        tap("action-confirm")
        ready("pause receipt") { f.vm.actionReceipt.value?.capability == "pause_program" }
        val first = requireNotNull(f.vm.actionReceipt.value)
        tap("action-close")
        assertEquals(GoalProgramStatus.PAUSED, f.vm.state.value.goalPrograms.single().status)
        send("Reprends le programme Cap sportif")
        review("Vérifier la reprise du programme")
        assertEquals("resume_program", f.vm.actionDraft.value!!.capability)
        assertEquals(GoalProgramStatus.PAUSED, f.vm.state.value.goalPrograms.single().status)
        tap("action-confirm")
        ready("resume receipt") { f.vm.actionReceipt.value?.capability == "resume_program" }
        val second = requireNotNull(f.vm.actionReceipt.value)
        assertNotEquals(first.revision, second.revision)
        compose.repositoryFixture {
            val saved = Snapshot(f.vm.repo.current(), true)
            assertEquals(GoalProgramStatus.ACTIVE, saved.goalPrograms.single().status)
            assertEquals(f.goals.associateBy { it.id }, saved.goals.associateBy { it.id })
            assertEquals(listOf(f.activity), saved.activities); assertTrue(saved.sessions.isEmpty())
            val turns = f.vm.repo.conversation(f.vm.assistantConversation.value)
            assertEquals(2, turns.count { it.confirmed })
            assertTrue(turns.any { it.receipt.endsWith(first.revision) }); assertTrue(turns.any { it.receipt.endsWith(second.revision) })
        }
    }
    @Test fun aChangedParentAndOldConfirmationCannotRenameItOrWriteInTheNextConversation() {
        val f = fixture()
        send("Renomme ce programme «Nouveau cap»")
        review("Vérifier les métadonnées du programme")
        assertEquals("edit_program_metadata", f.vm.actionDraft.value!!.capability)
        val oldConfirm = compose.onNodeWithTag("action-confirm").capturedClick()
        val changed = f.parent.copy(description = "Correction concurrente", modified = f.parent.modified + 1)
        compose.repositoryFixture { f.vm.repo.put("goal_program", changed.id, Codec.json.encodeToString(changed)) }
        ready("stale P4 removed") { f.vm.actionDraft.value == null }
        compose.runOnIdle { oldConfirm() }
        compose.runOnIdle { f.vm.newAssistantConversation(); oldConfirm() }
        compose.waitForIdle()
        compose.repositoryFixture {
            assertEquals(changed, Snapshot(f.vm.repo.current(), true).goalPrograms.single())
            assertTrue(f.vm.repo.conversation(f.vm.assistantConversation.value).isEmpty())
            assertEquals(f.goals.associateBy { it.id }, Snapshot(f.vm.repo.current(), true).goals.associateBy { it.id })
            assertEquals(listOf(f.activity), Snapshot(f.vm.repo.current(), true).activities)
            assertTrue(Snapshot(f.vm.repo.current(), true).sessions.isEmpty())
        }
    }
}

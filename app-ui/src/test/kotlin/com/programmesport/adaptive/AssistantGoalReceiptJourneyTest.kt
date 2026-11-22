package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
class AssistantGoalReceiptJourneyTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var vm: AppModel
    private lateinit var turn: AssistantTurn
    private lateinit var older: Goal
    private val destinations = mutableListOf<AssistantNavigation>()
    private var screenGeneration by mutableIntStateOf(0)

    private fun openReview() {
        vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val now = System.currentTimeMillis()
        older = RunningGoals.timedGoal(vm.pack, RunningGoalRequest(5000.0, 3000.0), now - 10000,
            "SYNTHETIC-existing-5k")
        turn = AssistantTurn("SYNTHETIC-new-10k", "SYNTHETIC-goal-receipt", now,
            "Prépare-moi un plan pour courir 10 km en 50 minutes.", "Proposition à confirmer", "moteur",
            actions = listOf(AssistantActions.review("Enregistrer l'objectif")))
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("goal", older.id, Codec.json.encodeToString(older), older.created)
            vm.repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn), turn.at)
        }
        compose.runOnIdle { vm.openAssistantConversation(turn.conversation) }
        compose.setContent { MaterialTheme {
            val state by vm.state.collectAsState()
            key(screenGeneration) { AssistantScreen(vm, state, {}, navigate = { destinations += it }) }
        } }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("assistant-action-review").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("assistant-action-review").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("Tout enregistrer").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Tout enregistrer").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("10 km").assertExists()
        assertTrue(destinations.isEmpty())
    }

    private fun confirm() = compose.onNodeWithText("Tout enregistrer").performClick()

    @Test fun theConfirmedGoalOpensOnlyAfterCommitAndUsesTheCanonicalReceipt() {
        openReview()
        val mutex = Repository::class.java.getDeclaredField("mutex").apply { isAccessible = true }.get(vm.repo) as Mutex
        compose.waitUntil(15000) { mutex.tryLock() }
        try {
            confirm()
            compose.waitForIdle()
            compose.runOnIdle {
                assertTrue("An existing 5 km target must not open while the 10 km confirmation is waiting to commit", destinations.isEmpty())
            }
        } finally { mutex.unlock() }
        compose.waitUntil(15000) {
            pumpDueMainTask()
            destinations.isNotEmpty()
        }
        val stored = compose.repositoryFixture { vm.repo.conversation(turn.conversation).single() }
        val goalId = stored.actions.single { it.kind == AssistantActions.OPEN_GOAL }.target
        assertTrue(stored.confirmed)
        assertNotEquals(older.id, goalId)
        assertEquals(listOf(AssistantNavigation("goal", goalId)), destinations)
        compose.runOnIdle { screenGeneration++ }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-action-open_goal").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-action-open_goal").performClick()
        assertEquals(listOf(AssistantNavigation("goal", goalId), AssistantNavigation("goal", goalId)), destinations)
    }

    @Test fun aRefusedConfirmationNeverOpensAnotherGoalWithTheSameTargetTime() {
        openReview()
        compose.repositoryFixture {
            vm.repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn.copy(confirmed = true)), turn.at + 1)
        }
        confirm()
        compose.waitUntil(15000) {
            pumpDueMainTask()
            vm.message.value != null
        }
        compose.runOnIdle { assertTrue("A rejected write cannot navigate to an unrelated existing goal", destinations.isEmpty()) }
        val goals = compose.repositoryFixture { Snapshot(vm.repo.current(), true).goals }
        assertEquals(listOf(older.id), goals.map { it.id })
    }

    @Test fun aCompletedConfirmationDoesNotPullAnotherConversationBackToItsGoal() {
        openReview()
        val mutex = Repository::class.java.getDeclaredField("mutex").apply { isAccessible = true }.get(vm.repo) as Mutex
        compose.waitUntil(15000) { mutex.tryLock() }
        try {
            confirm()
            compose.runOnIdle { vm.openAssistantConversation("SYNTHETIC-other-conversation") }
        } finally { mutex.unlock() }
        compose.waitUntil(15000) {
            pumpDueMainTask()
            vm.state.value.goals.size == 2
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals("SYNTHETIC-other-conversation", vm.assistantConversation.value)
            assertTrue(destinations.isEmpty())
        }
        assertTrue(compose.repositoryFixture { vm.repo.conversation(turn.conversation).single().confirmed })
    }
}

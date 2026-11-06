package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class AssistantActionConversationOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aQueuedReceiptActionCannotOpenThePreviousConversationsActivity() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("SYNTHETIC-action-owner", vm) }
        val first = "SYNTHETIC-first-thread"
        val second = "SYNTHETIC-second-thread"
        fun turn(thread: String, target: String) = AssistantTurn("SYNTHETIC-$thread", thread, 1,
            "SYNTHETIC question", "SYNTHETIC saved receipt $thread", "moteur", actions = listOf(
                AssistantAction(AssistantActions.OPEN_ACTIVITY, "Voir la séance", target)))
        val navigations = mutableListOf<AssistantNavigation>()
        val state = Snapshot(emptyList(), true)
        try {
            compose.repositoryFixture {
                vm.repo.reset()
                listOf(turn(first, "SYNTHETIC-first-activity"), turn(second, "SYNTHETIC-second-activity")).forEach {
                    vm.repo.put("assistant_turn", it.id, Codec.json.encodeToString(it), it.at)
                }
            }
            compose.runOnIdle { vm.openAssistantConversation(first) }
            compose.setContent { MaterialTheme { AssistantScreen(vm, state, {}, navigate = { navigations += it }) } }
            compose.awaitOrDump("first receipt action") {
                compose.onAllNodesWithTag("assistant-action-open_activity").fetchSemanticsNodes().isNotEmpty()
            }
            val oldAction = requireNotNull(compose.onNodeWithTag("assistant-action-open_activity")
                .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            // Deliver the captured real action after the VM switches ownership, before a new frame.
            compose.mainClock.autoAdvance = false
            compose.runOnIdle {
                vm.openAssistantConversation(second)
                oldAction()
                assertTrue("The old receipt must not navigate in the new conversation: $navigations", navigations.isEmpty())
            }
            compose.mainClock.autoAdvance = true
            compose.awaitOrDump("second receipt is loaded") {
                compose.onAllNodesWithText("SYNTHETIC saved receipt $second").fetchSemanticsNodes().isNotEmpty() &&
                    vm.assistantConversation.value == second
            }
            compose.onNodeWithTag("assistant-action-open_activity").performClick()
            compose.runOnIdle {
                assertEquals(listOf(AssistantNavigation("activity", "SYNTHETIC-second-activity")), navigations)
            }
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnIdle { models.clear() }
        }
    }
}

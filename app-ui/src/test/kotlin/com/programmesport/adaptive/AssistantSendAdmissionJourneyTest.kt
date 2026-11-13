package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real screen actions, VM admission and Room queue. No model or provider generation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class AssistantSendAdmissionJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun state() = Snapshot(listOf(Entry("SYNTHETIC-settings", "SYNTHETIC-settings", "settings", 1, 1, "UTC",
        Codec.json.encodeToString(Settings(localAssistantEnabled = false, assistantHealthAccess = false)))), true)
    private fun selected() = AssistantContextSelection("period", from = 0L, until = 86_400_000L)
    private fun queue(vm: AppModel) = Repository::class.java.getDeclaredField("mutex").apply { isAccessible = true }.get(vm.repo) as Mutex
    private fun click(tag: String) = requireNotNull(compose.onNodeWithTag(tag).assertHasClickAction()
        .fetchSemanticsNode().config[SemanticsActions.OnClick].action)

    @Test fun anAlreadyQueuedSendCannotConsumeTheNextDraftOrContextWhileAnOldReplyIsRetried() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("SYNTHETIC-admission", vm) }
        val state = state()
        val oldQuestion = "SYNTHETIC stopped request"
        val nextDraft = "SYNTHETIC next draft"
        compose.repositoryFixture { vm.repo.reset() }
        compose.runOnIdle { vm.cloudPreferences.enabled = false }
        val queue = queue(vm)
        val showAssistant = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { MaterialTheme {
            if (showAssistant.value) {
                AssistantScreen(vm, state, {}, initialPrompt = nextDraft, initialContext = selected(), contextRequestId = 1L)
            } else {
                androidx.compose.material3.Text("SYNTHETIC request preparation")
            }
        } }
        try {
            // Create a genuine retryable failure by stopping the real request while storage is unavailable.
            runBlocking { queue.lock() }
            try {
                compose.runOnIdle { vm.sendToAssistant(oldQuestion, state, vm.assistantConversation.value) }
                compose.awaitOrDump("real request reached its repository read") {
                    vm.assistantPending.value == oldQuestion && vm.assistantRoutingNote.value != null
                }
                compose.runOnIdle { vm.stopAssistant() }
            } finally { queue.unlock() }
            compose.awaitOrDump("real stopped request retained for retry") {
                vm.assistantPending.value == null && vm.assistantFailed.value == oldQuestion
            }
            compose.runOnIdle { showAssistant.value = true }
            compose.awaitOrDump("new draft and selected context are rendered") {
                compose.onAllNodesWithTag("assistant-selected-context").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("assistant-input").assertTextContains(nextDraft)
            val queuedSend = click("assistant-send")
            val retryOld = click("assistant-retry")
            runBlocking { queue.lock() }
            try {
                compose.runOnIdle {
                    // Two actual actions delivered before recomposition, as queued accessibility actions may be.
                    retryOld()
                    assertEquals(oldQuestion, vm.assistantPending.value)
                    assertNull(vm.assistantPendingContext.value)
                    assertEquals("Retry must not consume the prepared next draft", nextDraft, vm.assistantDraft)
                    queuedSend()
                    assertEquals("Rejected send must leave the next draft untouched", nextDraft, vm.assistantDraft)
                    assertEquals(oldQuestion, vm.assistantPending.value)
                }
                compose.onNodeWithTag("assistant-selected-context").assertExists()
                compose.onNodeWithTag("assistant-input").assertTextContains(nextDraft)
            } finally {
                compose.runOnIdle { vm.stopAssistant() }
                queue.unlock()
            }
            compose.awaitOrDump("retried request cancelled without a reply") { vm.assistantPending.value == null }
            val turns = compose.repositoryFixture { vm.repo.conversation(vm.assistantConversation.value) }
            assertTrue("Neither blocked request may claim a committed answer", turns.isEmpty())
        } finally { compose.runOnIdle { models.clear() } }
    }

    @Test fun anOldRepliesQueuedStopCannotCancelANewRequestWithTheSameQuestion() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("SYNTHETIC-stop-owner", vm) }
        val state = state()
        val question = "SYNTHETIC same question sent twice"
        compose.repositoryFixture { vm.repo.reset() }
        compose.runOnIdle { vm.cloudPreferences.enabled = false }
        compose.setContent { MaterialTheme { AssistantScreen(vm, state, {}) } }
        val queue = queue(vm)
        runBlocking { queue.lock() }
        try {
            compose.runOnIdle { assertTrue(vm.sendToAssistant(question, state, vm.assistantConversation.value)) }
            compose.awaitOrDump("first request exposes its real stop action") {
                compose.onAllNodesWithTag("assistant-stop").fetchSemanticsNodes().isNotEmpty()
            }
            val voluntaryDraft = "SYNTHETIC voluntary next draft while a response is pending"
            compose.onNodeWithTag("assistant-input").performTextReplacement(voluntaryDraft)
            val queuedStop = click("assistant-stop")
            // Keep the actual Modifier attached until its queued action is delivered. In
            // particular, do not render the temporary pending=null state between requests.
            compose.mainClock.autoAdvance = false
            compose.runOnIdle { vm.stopAssistant() }
            compose.waitUntil(10_000) { vm.assistantPending.value == null }
            compose.runOnIdle {
                assertTrue(vm.sendToAssistant(question, state, vm.assistantConversation.value))
                queuedStop()
            }
            // Drain Main cancellation/finally work without rendering another frame. This
            // observes public request state rather than cancelling or inspecting its Job.
            compose.waitForIdle()
            compose.runOnIdle {
                assertEquals("An action owned by the first reply must leave the second request running",
                    question, vm.assistantPending.value)
                assertNull(vm.assistantFailed.value)
                assertEquals("Stopping an old reply must preserve voluntary text", voluntaryDraft, vm.assistantDraft)
            }
            // Positive control: render B, then its own current button must still stop B.
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            compose.onNodeWithTag("assistant-stop").performClick()
            compose.awaitOrDump("current request accepts its own stop") { vm.assistantPending.value == null }
            assertEquals(question, vm.assistantFailed.value)
            assertEquals("The current Stop also preserves the next draft", voluntaryDraft, vm.assistantDraft)
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnIdle { vm.stopAssistant() }
            queue.unlock()
            compose.runOnIdle { models.clear() }
        }
        compose.repositoryFixture { assertTrue(vm.repo.conversation(vm.assistantConversation.value).isEmpty()) }
    }

    @Test fun anOldThreadsQueuedSendCannotEraseTheNewThreadsDraft() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("SYNTHETIC-thread-admission", vm) }
        compose.repositoryFixture { vm.repo.reset() }
        compose.runOnIdle { vm.cloudPreferences.enabled = false }
        val old = vm.assistantConversation.value
        val next = "SYNTHETIC-new-thread"
        val nextDraft = "SYNTHETIC draft in new thread"
        try {
            compose.setContent { MaterialTheme {
                AssistantScreen(vm, state(), {}, initialPrompt = "SYNTHETIC old draft", initialContext = selected(), contextRequestId = 1L)
            } }
            compose.awaitOrDump("old thread send is available") {
                compose.onAllNodesWithTag("assistant-selected-context").fetchSemanticsNodes().isNotEmpty()
            }
            val queuedSend = click("assistant-send")
            val type = requireNotNull(compose.onNodeWithTag("assistant-input").fetchSemanticsNode()
                .config[SemanticsActions.SetText].action)
            compose.runOnIdle {
                vm.openAssistantConversation(next)
                type(AnnotatedString("SYNTHETIC obsolete dictation from the old thread"))
                assertEquals("The old editor must not fill another thread", "", vm.assistantDraft)
            }
            compose.waitForIdle()
            val currentType = requireNotNull(compose.onNodeWithTag("assistant-input").fetchSemanticsNode()
                .config[SemanticsActions.SetText].action)
            compose.runOnIdle {
                currentType(AnnotatedString(nextDraft))
                assertEquals("The real current input callback must update the new draft first", nextDraft, vm.assistantDraft)
                queuedSend()
                assertEquals(next, vm.assistantConversation.value)
                assertEquals("Old owner must not consume another thread's input", nextDraft, vm.assistantDraft)
                assertNull(vm.assistantPending.value)
            }
            compose.onNodeWithTag("assistant-input").assertTextContains(nextDraft)
            compose.repositoryFixture {
                assertTrue(vm.repo.conversation(old).isEmpty())
                assertTrue(vm.repo.conversation(next).isEmpty())
            }
        } finally { compose.runOnIdle { models.clear() } }
    }
}

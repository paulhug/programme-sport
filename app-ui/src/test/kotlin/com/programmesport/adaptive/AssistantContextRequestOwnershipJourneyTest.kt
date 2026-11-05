package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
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
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class AssistantContextRequestOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anOldSendCannotPairTheNewPromptWithThePreviousContextInTheSameThread() {
        val vm=AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models=ViewModelStore().apply {put("context-request-owner",vm)}
        val gate=ReflectionHelpers.getField<Mutex>(vm.repo,"mutex")
        val owner=Any()
        val state=Snapshot(listOf(Entry("SYNTHETIC-settings","SYNTHETIC-settings","settings",1,1,"UTC",
            Codec.json.encodeToString(Settings(localAssistantEnabled=false,assistantHealthAccess=false)))),true)
        val first=AssistantContextSelection("period",from=0L,until=86_400_000L)
        val second=AssistantContextSelection("period",from=86_400_000L,until=172_800_000L)
        var request by mutableLongStateOf(1L)
        val conversation=vm.assistantConversation.value
        var oldSend:(()->Boolean)?=null
        var appliedPrompt=""
        var boundaryDelivered=false
        var renderedRequestAtDelivery=0L
        var renderedPromptAtDelivery=""
        var pendingAtDelivery:String?=null
        var contextAtDelivery:AssistantContextSelection?=null
        var draftAtDelivery=""
        try {
            compose.repositoryFixture {vm.repo.reset()}
            compose.runOnIdle {vm.cloudPreferences.enabled=false}
            compose.setContent {MaterialTheme {
                val renderedRequest=request
                val promptAtComposition=vm.assistantDraft
                AssistantScreen(vm,state,{},initialPrompt=if(renderedRequest==1L) "SYNTHETIC first prompt" else "SYNTHETIC second prompt",
                    initialContext=if(renderedRequest==1L) first else second,contextRequestId=renderedRequest)
                SideEffect {appliedPrompt=promptAtComposition}
                // Runs after the child's R2 effect applies P2/C2, without allowing a frame for R3.
                LaunchedEffect(renderedRequest) {
                    if(renderedRequest==2L) {
                        renderedRequestAtDelivery=renderedRequest
                        renderedPromptAtDelivery=promptAtComposition
                        check(appliedPrompt=="SYNTHETIC first prompt") {"R3 must not replace the callback before boundary delivery"}
                        check(vm.assistantDraft=="SYNTHETIC second prompt") {"The actual child effect must apply P2 before delivery"}
                        requireNotNull(oldSend).invoke()
                        pendingAtDelivery=vm.assistantPending.value
                        contextAtDelivery=vm.assistantPendingContext.value
                        draftAtDelivery=vm.assistantDraft
                        boundaryDelivered=true
                    }
                }
            }}
            compose.awaitOrDump("first context request is applied") {
                vm.assistantDraft=="SYNTHETIC first prompt" && compose.onAllNodesWithTag("assistant-selected-context").fetchSemanticsNodes().isNotEmpty()
            }
            oldSend=requireNotNull(compose.onNodeWithTag("assistant-send").assertHasClickAction()
                .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            compose.repositoryFixture {gate.lock(owner)}
            compose.mainClock.autoAdvance=false
            compose.runOnUiThread {
                request=2L
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            }
            compose.mainClock.advanceTimeByFrame()
            compose.runOnUiThread {
                assertTrue("R2 effect delivery must complete before another composition frame",boundaryDelivered)
                assertEquals(2L,renderedRequestAtDelivery)
                assertEquals("The R2 composition still rendered P1 before its child effect", "SYNTHETIC first prompt",renderedPromptAtDelivery)
                assertEquals(conversation,vm.assistantConversation.value)
                assertNull("Boundary send admitted prompt=$pendingAtDelivery context=$contextAtDelivery",pendingAtDelivery)
                assertEquals("Old rendered context must not consume P2", "SYNTHETIC second prompt",draftAtDelivery)
            }
            compose.mainClock.autoAdvance=true
            compose.waitForIdle()
            compose.onNodeWithTag("assistant-selected-context").assertExists()
            compose.onNodeWithTag("assistant-input").assertTextContains("SYNTHETIC second prompt")
            val currentSend=requireNotNull(compose.onNodeWithTag("assistant-send").fetchSemanticsNode()
                .config[SemanticsActions.OnClick].action)
            compose.runOnIdle {
                currentSend()
                assertEquals("SYNTHETIC second prompt",vm.assistantPending.value)
                assertEquals(second,vm.assistantPendingContext.value)
                vm.stopAssistant()
            }
            gate.unlock(owner)
            compose.awaitOrDump("the admitted positive control was stopped without a reply") {vm.assistantPending.value==null}
            assertTrue(compose.repositoryFixture {vm.repo.conversation(conversation).isEmpty()})
        } finally {
            compose.mainClock.autoAdvance=true
            compose.runOnIdle {vm.stopAssistant()}
            if(gate.holdsLock(owner))gate.unlock(owner)
            compose.runOnIdle {models.clear()}
        }
    }
}

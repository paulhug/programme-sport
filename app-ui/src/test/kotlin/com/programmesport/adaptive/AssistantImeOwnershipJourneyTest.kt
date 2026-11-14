package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.platform.LocalContext
import android.view.Window
import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real Compose editor/semantics callbacks and VM draft. No speech SDK, microphone, native model or network transport. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class AssistantImeOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun state() = Snapshot(listOf(Entry("SYNTHETIC-ime-settings", "SYNTHETIC-ime-settings", "settings", 1, 1, "UTC",
        Codec.json.encodeToString(Settings.serializer(), Settings(localAssistantEnabled = false, assistantHealthAccess = false)))), true)
    private fun model(): AppModel = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>()).also { vm ->
        compose.repositoryFixture { vm.repo.reset() }
        compose.runOnIdle { vm.cloudPreferences.enabled = false }
    }
    private fun edit() = requireNotNull(compose.onNodeWithTag("assistant-input").fetchSemanticsNode().config[SemanticsActions.SetText].action)
    private fun send() = compose.onNodeWithTag("assistant-send").captureApplicationClick()  // old application callback (CapturedApplicationClick)
    private fun noTurn(vm: AppModel) {
        assertNull(vm.assistantPending.value)
        compose.repositoryFixture { assertTrue(vm.repo.conversation(vm.assistantConversation.value).isEmpty()) }
    }

    @Test fun queuedKeyboardResultAndSendCannotCrossAnExplicitContextRequestBeforeTheNextFrame() {
        val vm = model()
        val models = ViewModelStore().apply { put("SYNTHETIC-context-ime", vm) }
        var request by mutableLongStateOf(1)
        var prompt by mutableStateOf("SYNTHETIC old draft")
        var context by mutableStateOf<AssistantContextSelection?>(AssistantContextSelection("period", from = 0, until = 1000))
        compose.setContent { CompositionLocalProvider(LocalAssistantContextRequest provides { request }) { MaterialTheme {
            AssistantScreen(vm, state(), {}, prompt, context, request)
        } } }
        try {
            compose.awaitOrDump("first editor with source", 20_000) {
                compose.onAllNodesWithTag("assistant-selected-context").fetchSemanticsNodes().isNotEmpty()
            }
            val staleEdit = edit()
            val staleSend = send()
            val staleNew = compose.onAllNodesWithTag("assistant-new").onFirst().captureApplicationClick()
            val conversation = vm.assistantConversation.value
            compose.runOnIdle {
                request = 2; context = null; prompt = "SYNTHETIC chosen new context prompt"
                staleNew()
                assertEquals(conversation, vm.assistantConversation.value)
                staleEdit(AnnotatedString("Ouvre la sauvegarde"))
                staleSend()
                assertEquals("SYNTHETIC old draft", vm.assistantDraft)
                assertNull(vm.assistantPending.value)
            }
            compose.awaitOrDump("new explicit prompt rendered", 20_000) { vm.assistantDraft == prompt }
            val current = edit()
            compose.runOnIdle {
                current(AnnotatedString("SYNTHETIC voluntary text"))
                current(AnnotatedString("SYNTHETIC voluntary text plus current dictation"))
                staleEdit(AnnotatedString("SYNTHETIC obsolete private transcript"))
                assertEquals("SYNTHETIC voluntary text plus current dictation", vm.assistantDraft)
            }
            noTurn(vm)
        } finally { compose.runOnIdle { models.clear() } }
    }

    @Test fun pauseResumeAndLockRetireOldCallbacksWhileKeepingVoluntaryText() {
        val vm = model()
        val models = ViewModelStore().apply { put("SYNTHETIC-lifecycle-ime", vm) }
        val owner = object : LifecycleOwner { val registry = LifecycleRegistry.createUnsafe(this); override val lifecycle = registry }
        owner.registry.currentState = Lifecycle.State.RESUMED
        var unlocked by mutableStateOf(true)
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner,
            LocalAssistantInputEnabled provides { unlocked }) { MaterialTheme { AssistantScreen(vm, state(), {}) } } }
        try {
            compose.onNodeWithTag("assistant-input").performTextReplacement("SYNTHETIC keep this voluntary draft")
            val old = edit()
            val oldSend = send()
            compose.runOnIdle {
                owner.registry.currentState = Lifecycle.State.STARTED
                old(AnnotatedString("SYNTHETIC paused result")); oldSend()
                assertEquals("SYNTHETIC keep this voluntary draft", vm.assistantDraft)
                owner.registry.currentState = Lifecycle.State.RESUMED
            }
            compose.waitForIdle()
            compose.runOnIdle { old(AnnotatedString("SYNTHETIC late result after resume")) }
            assertEquals("SYNTHETIC keep this voluntary draft", vm.assistantDraft)
            val fresh = edit()
            compose.runOnIdle {
                unlocked = false
                fresh(AnnotatedString("SYNTHETIC result while locked"))
                assertEquals("SYNTHETIC keep this voluntary draft", vm.assistantDraft)
            }
            compose.runOnIdle { unlocked = true }
            compose.waitForIdle()
            compose.onNodeWithTag("assistant-input").performTextReplacement("SYNTHETIC current unlocked draft")
            compose.runOnIdle { fresh(AnnotatedString("SYNTHETIC old lock result")) }
            assertEquals("SYNTHETIC current unlocked draft", vm.assistantDraft)
            noTurn(vm)
        } finally { compose.runOnIdle { models.clear() } }
    }

    @Test fun navigationAndSavedStateRecreationCannotResurrectAnOldPrivateTranscript() {
        val vm = model()
        val models = ViewModelStore().apply { put("SYNTHETIC-restore-ime", vm) }
        var active by mutableStateOf(true)
        var window: Window? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent { CompositionLocalProvider(LocalAssistantSurfaceActive provides { active }) { MaterialTheme {
            val context = LocalContext.current
            SideEffect { window = context.healthActivity()?.window }
            AssistantScreen(vm, state(), {})
        } } }
        try {
            compose.onNodeWithTag("assistant-input").performTextReplacement("Mon poids est une question privée synthétique")
            compose.runOnIdle { assertTrue(requireNotNull(window).attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0) }
            val old = edit()
            val oldSend = send()
            compose.runOnIdle {
                active = false
                old(AnnotatedString("SYNTHETIC arrived after navigation")); oldSend()
                assertEquals("Mon poids est une question privée synthétique", vm.assistantDraft)
            }
            compose.runOnIdle { active = true }
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle { old(AnnotatedString("SYNTHETIC restored obsolete result")); oldSend() }
            assertEquals("Mon poids est une question privée synthétique", vm.assistantDraft)
            compose.onNodeWithTag("assistant-input").performTextReplacement("SYNTHETIC current restored text")
            assertEquals("SYNTHETIC current restored text", vm.assistantDraft)
            noTurn(vm)
        } finally { compose.runOnIdle { models.clear() } }
    }

    @Test fun policyAndRestoreEpochsRejectLateImeResultsButNeverAutomaticallySendAnExecutablePhrase() {
        val vm = model()
        val models = ViewModelStore().apply { put("SYNTHETIC-policy-ime", vm) }
        compose.setContent { MaterialTheme { AssistantScreen(vm, state(), {}) } }
        try {
            compose.onNodeWithTag("assistant-input").performTextReplacement("SYNTHETIC voluntary draft")
            val old = edit()
            compose.runOnIdle {
                vm.cloudPreferences.healthConsent = !vm.cloudPreferences.healthConsent
                old(AnnotatedString("SYNTHETIC result from the former consent epoch"))
                assertEquals("SYNTHETIC voluntary draft", vm.assistantDraft)
            }
            compose.waitForIdle()
            val previousDataset = edit()
            compose.runOnIdle {
                vm.dataEpoch.value++
                previousDataset(AnnotatedString("SYNTHETIC result from replaced journal"))
                assertEquals("SYNTHETIC voluntary draft", vm.assistantDraft)
            }
            compose.waitForIdle()
            val current = edit()
            compose.runOnIdle { current(AnnotatedString("Ouvre la sauvegarde")) }
            assertEquals("Ouvre la sauvegarde", vm.assistantDraft)
            noTurn(vm)
            compose.onNodeWithTag("assistant-send").performClick()
            compose.awaitOrDump("explicitly sent deterministic intention", 30_000) {
                vm.assistantPending.value == null && vm.assistantTurns.value > 0 &&
                    compose.onAllNodesWithTag("assistant-action-review").fetchSemanticsNodes().isNotEmpty()
            }
            val turn = compose.repositoryFixture { vm.repo.conversation(vm.assistantConversation.value).single() }
            assertEquals("Ouvre le flux manuel de sauvegarde et restauration.", turn.userText)  // manual handoffs keep only the intention (AssistantManualHandoffs.canonicalText)
            assertEquals(AssistantEngine.DETERMINISTIC, turn.engineReport.engine)
            assertFalse(turn.confirmed)
        } finally { compose.runOnIdle { models.clear() } }
    }
}

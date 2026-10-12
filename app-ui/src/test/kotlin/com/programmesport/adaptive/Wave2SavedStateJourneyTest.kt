package com.programmesport.adaptive

import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Saved-state reconstruction on the actual hosts; not OS process death or a physical Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class Wave2SavedStateJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun assistantDraftStaysInViewModelAndNeverEntersSavedState() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val store = ViewModelStore().apply { put("model", vm) }
        compose.repositoryFixture { vm.repo.reset() }
        val registry = SaveableStateRegistry(emptyMap()) { true }
        var visible by mutableStateOf(true)
        try {
            compose.setContent { CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                MaterialTheme { if (visible) AssistantScreen(vm, Snapshot(emptyList(), true), {}) }
            } }
            compose.runOnIdle { vm.assistantDraft = "SYNTHETIC_SECRET_DRAFT_no_Bundle" }
            compose.waitForIdle()
            compose.runOnIdle {
                assertFalse(registry.performSave().toString().contains("SYNTHETIC_SECRET_DRAFT"))
                visible = false
            }
            compose.runOnIdle { visible = true }
            compose.runOnIdle { assertEquals("SYNTHETIC_SECRET_DRAFT_no_Bundle", vm.assistantDraft) }
            compose.runOnIdle { vm.newAssistantConversation(); assertEquals("", vm.assistantDraft) }
        } finally { compose.runOnIdle { visible = false; store.clear() } }
    }

    @Test fun liveDraftAndMonotonicSessionSurviveSavedStateWithoutAValidationOrDuplicateOwner() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 7)
        val vm = AppModel(app); val store = ViewModelStore().apply { put("model", vm) }
        compose.repositoryFixture { vm.repo.reset() }
        val now = vm.activeSession.runtime.clock.now()
        val plan = vm.pack.templates.first()
        val main = plan.steps.first { it.block == Block.MAIN && it.reps != null }
        val session = SessionReducer.start("SYNTHETIC-save-live", plan, now.wall, now).copy(current = main.id, stage = Stage.WORK,
            done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet())
        compose.repositoryFixture { vm.repo.start(session, Decision("SYNTHETIC-decision", now.wall, plan.id, emptyList())) }
        val restore = StateRestorationTester(compose)
        var visible by mutableStateOf(true)
        try {
            restore.setContent { MaterialTheme {
                val state by vm.state.collectAsState()
                if (visible) state.live?.let { TrainingLiveHost(vm, state, it, false, {}, {}, {}, {}) }
            } }
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("training-reps-plus").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("training-reps-plus").performScrollTo().performClick()
            val before = compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).fetchSemanticsNode().config[
                androidx.compose.ui.semantics.SemanticsProperties.Text].toString()
            val owners = vm.activeSession.runtime.resourceCounts()["owners"]
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertExists()
            assertEquals(before, compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).fetchSemanticsNode().config[
                androidx.compose.ui.semantics.SemanticsProperties.Text].toString())
            compose.runOnIdle {
                assertEquals(owners, vm.activeSession.runtime.resourceCounts()["owners"])
                assertTrue(vm.state.value.live!!.actual.isEmpty())
                assertEquals(session.timing, vm.state.value.live!!.timing)
            }
        } finally { compose.runOnIdle { visible = false; store.clear() } }
    }
}

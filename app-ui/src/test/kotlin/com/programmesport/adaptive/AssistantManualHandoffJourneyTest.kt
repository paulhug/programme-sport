package com.programmesport.adaptive

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real Main, owner backup picker/consent screens. No selected file, personal import or export. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantManualHandoffJourneyTest {
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()
    @Before fun before() = releaseDeviceLock()
    @After fun after() = releaseDeviceLock()
    private val personal = setOf("goal", "activity", "session", "test", "benchmark", "observation", "pain", "route", "decision")
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 30_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag); val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }; node.performClick()
    }
    private fun click(tag: String) = requireNotNull(compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    private fun seed(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = false, assistantHealthAccess = false)))
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false }
        compose.awaitOrDump("manual handoff shell loaded") { vm.state.value.loaded }
        compose.openProductDestination("assistant")
        await("assistant-input")
        return vm
    }
    private fun propose(prompt: String) {
        compose.onNodeWithTag("assistant-input").performTextReplacement(prompt)
        tap("assistant-send")
        await("assistant-action-review")
    }
    private fun picker(): org.robolectric.shadows.ShadowActivity.IntentForResult {
        var request: org.robolectric.shadows.ShadowActivity.IntentForResult? = null
        compose.awaitOrDump("real owner SAF picker") {
            shadowOf(compose.activity).nextStartedActivityForResult?.let { request = it; true } ?: false
        }
        return requireNotNull(request)
    }

    @Test fun backupRequestOpensTheExistingChoiceAndOldCanceledPickerCannotConsumeTheNextOperation() {
        val vm = seed()
        propose("Je veux sauvegarder mes données")
        assertNull(vm.unifiedBackupHandoff.state.value)
        tap("assistant-action-review")
        await("unified-backup-create")
        assertNull(vm.unifiedBackupHandoff.state.value) // navigation prepares no ciphertext and launches no picker
        compose.onNodeWithTag("unified-backup-restore").assertExists()
        compose.repositoryFixture { assertTrue(vm.repo.currentKinds(personal).isEmpty()) }
        tap("unified-backup-restore") // explicit owner gesture; import itself is never confirmed
        val first = picker()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, first.intent.action)
        val oldOperation = requireNotNull(vm.unifiedBackupHandoff.state.value).operation
        compose.runOnUiThread { compose.activity.activityResultRegistry.dispatchResult(first.requestCode, Activity.RESULT_CANCELED, null) }
        compose.awaitOrDump("cancelled owner picker cleared") { vm.unifiedBackupHandoff.state.value == null }
        tap("unified-backup-restore")
        val second = picker()
        val newOperation = requireNotNull(vm.unifiedBackupHandoff.state.value).operation
        assertNotEquals(oldOperation, newOperation)
        compose.runOnUiThread { compose.activity.activityResultRegistry.dispatchResult(first.requestCode, Activity.RESULT_OK,
            Intent().setData(Uri.parse("content://SYNTHETIC.old/ignored.psbackup"))) }
        assertEquals(newOperation, vm.unifiedBackupHandoff.state.value?.operation)
        assertEquals(UnifiedBackupHandoff.Step.RESTORE_CHOOSING, vm.unifiedBackupHandoff.state.value?.step)
        compose.runOnUiThread { compose.activity.activityResultRegistry.dispatchResult(second.requestCode, Activity.RESULT_CANCELED, null) }
        compose.awaitOrDump("next cancellation clears only its owner") { vm.unifiedBackupHandoff.state.value == null }
        compose.repositoryFixture { assertTrue(vm.repo.currentKinds(personal).isEmpty()) }
    }

    @Test fun ambiguousHealthAuthorizationOpensManualAssistantConsentAndDoesNotEnableEitherSwitchBeforeTheGesture() {
        val vm = seed()
        compose.onNodeWithTag("assistant-input").performTextReplacement("Autorise Santé")
        tap("assistant-send")
        compose.awaitOrDump("manual consent distinction") { compose.onAllNodesWithText("Accès Santé de l’Assistant").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(vm.state.value.settings.assistantHealthAccess)
        compose.onNodeWithText("Accès Santé de l’Assistant").performScrollTo().performClick()
        await("assistant-action-review")
        tap("assistant-action-review")
        await("assistant-settings-health-access")
        compose.onNodeWithTag("assistant-settings-health-access").assertIsOff()
        compose.onNodeWithTag("assistant-settings-local-ai").assertIsOff()
        compose.repositoryFixture {
            val settings = Snapshot(vm.repo.current(), true).settings
            assertFalse(settings.assistantHealthAccess); assertFalse(settings.localAssistantEnabled)
            assertTrue(vm.repo.currentKinds(personal).isEmpty())
        }
        compose.onNodeWithTag("assistant-settings-health-access").performScrollTo().performClick()
        compose.awaitOrDump("explicit existing switch writes its own setting") { vm.state.value.settings.assistantHealthAccess }
        assertFalse(vm.state.value.settings.localAssistantEnabled)
        compose.repositoryFixture { assertTrue(vm.repo.currentKinds(personal).isEmpty()) }
    }

    @Test fun oldNavigationCannotCrossLifecycleAppLockOrConversationBeforeOpeningAnyConsentScreen() {
        val vm = seed()
        propose("Active l’IA locale")
        val old = click("assistant-action-review")
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.runOnUiThread { old() }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        await("assistant-input")
        compose.runOnIdle { old() }
        assertFalse(has("assistant-settings-local-ai"))
        val beforeLock = click("assistant-action-review")
        val lock = ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
        compose.runOnIdle { lock.success(requireNotNull(lock.begin(LockAction.ENABLE))) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Programme Sport verrouillé").assertExists()
        compose.runOnUiThread { beforeLock() }
        compose.runOnIdle { lock.success(requireNotNull(lock.begin(LockAction.UNLOCK))) }
        await("assistant-input")
        compose.runOnIdle { beforeLock() }
        assertFalse(has("assistant-settings-local-ai"))
        val beforeSwitch = click("assistant-action-review")
        compose.runOnIdle { vm.newAssistantConversation(); beforeSwitch() }
        compose.waitForIdle()
        assertFalse(has("assistant-settings-local-ai"))
        assertNull(vm.assistantPending.value)
        compose.repositoryFixture {
            assertFalse(Snapshot(vm.repo.current(), true).settings.localAssistantEnabled)
            assertTrue(vm.repo.currentKinds(personal).isEmpty())
        }
    }
}

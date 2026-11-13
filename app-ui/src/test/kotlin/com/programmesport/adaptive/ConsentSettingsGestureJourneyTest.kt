package com.programmesport.adaptive

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual Assistant controls + canonical Room/settings/preferences. No key, model generation or cloud call. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class ConsentSettingsGestureJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val vm by lazy {AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())}
    private val models=ViewModelStore()
    private val restore by lazy {StateRestorationTester(compose)}
    private fun show() {
        models.put("SYNTHETIC-consent-settings",vm)
        vm.cloudPreferences.enabled=false;vm.cloudPreferences.healthConsent=false
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="UTC",localAssistantEnabled=false,assistantHealthAccess=false)))
        }
        restore.setContent {
            val state by vm.state.collectAsState()
            MaterialTheme {AssistantSettingsScreen(vm,state,{}, {})}
        }
        compose.awaitOrDump("canonical consent controls") {vm.state.value.loaded && vm.state.value.consentSettingsHead()!=null}
    }
    private fun oldClick(tag:String):()->Boolean = requireNotNull(compose.onNodeWithTag(tag).performScrollTo()
        .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    @After fun cleanup() {compose.mainClock.autoAdvance=true;compose.runOnIdle {models.clear()}}

    @Test fun oldLocalHealthGrantCannotCrossAWithdrawnThenReopenedCanonicalHead() {
        show();val old=oldClick("assistant-settings-health-access")
        compose.mainClock.autoAdvance=false
        compose.repositoryFixture {
            vm.repo.updateSettings {it.copy(assistantHealthAccess=true)}
            vm.repo.updateSettings {it.copy(assistantHealthAccess=false,theme="dark")}
        }
        compose.runOnUiThread {old()}
        compose.mainClock.autoAdvance=true
        compose.awaitOrDump("stale grant finished without reauthorizing") {!vm.busy.value && vm.state.value.settings.theme=="dark"}
        assertFalse(compose.repositoryFixture {Snapshot(vm.repo.current(),true).settings.assistantHealthAccess})
        compose.onNodeWithTag("assistant-settings-health-access").performScrollTo().performClick()
        compose.awaitOrDump("fresh explicit local grant") {vm.state.value.settings.assistantHealthAccess && !vm.busy.value}
    }
    @Test fun oldCloudHealthGrantCannotSurvivePolicyAbaAndFreshControlReflectsTheRealPreferences() {
        show();val old=oldClick("assistant-cloud-health")
        compose.runOnIdle {
            vm.cloudPreferences.healthConsent=true;vm.cloudPreferences.healthConsent=false
            old();assertFalse(vm.cloudPreferences.healthConsent)
        }
        compose.onNodeWithTag("assistant-cloud-health").assertIsOff().performClick()
        compose.runOnIdle {assertTrue(vm.cloudPreferences.healthConsent);assertFalse(vm.cloudPreferences.enabled)}
    }
    @Test fun anotherPreferencesOwnerCannotRevokeAndReallowBehindAnOldCloudGesture() {
        show();val old=oldClick("assistant-cloud-health")
        val other=CloudAssistantPreferences(ApplicationProvider.getApplicationContext<TestSportApplication>())
        compose.runOnIdle {
            other.healthConsent=true;other.healthConsent=false
            old();assertFalse(vm.cloudPreferences.healthConsent)
        }
        compose.onNodeWithTag("assistant-cloud-health").assertIsOff().performClick()
        compose.runOnIdle {assertTrue(other.healthConsent)}
    }
    @Test fun pauseWithoutStopRetiresCapturedCloudSwitchButAResumedExplicitGestureWorks() {
        show();val old=oldClick("assistant-cloud-health")
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle {old();assertFalse(vm.cloudPreferences.healthConsent)}
        compose.onNodeWithTag("assistant-cloud-health").performScrollTo().performClick()
        compose.runOnIdle {assertTrue(vm.cloudPreferences.healthConsent)}
    }
    @Test fun compositionRestorationDoesNotSerializeAnOldConsentGesture() {
        show();val old=oldClick("assistant-settings-health-access")
        restore.emulateSavedInstanceStateRestore()
        compose.runOnIdle {old()}
        compose.awaitOrDump("restored old gesture refused") {!vm.busy.value}
        assertFalse(compose.repositoryFixture {Snapshot(vm.repo.current(),true).settings.assistantHealthAccess})
        compose.onNodeWithTag("assistant-settings-health-access").performScrollTo().performClick()
        compose.awaitOrDump("restored fresh gesture") {vm.state.value.settings.assistantHealthAccess && !vm.busy.value}
    }
    @Test fun dataEpochReplacementRetiresOldCloudCallbackEvenWhenConsentRemainsFalse() {
        show();val old=oldClick("assistant-cloud-health")
        compose.runOnIdle {vm.dataEpoch.value++;old();assertFalse(vm.cloudPreferences.healthConsent)}
        compose.onNodeWithTag("assistant-cloud-health").performScrollTo().performClick()
        compose.runOnIdle {assertTrue(vm.cloudPreferences.healthConsent)}
    }
}

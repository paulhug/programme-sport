package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real alerts, receipt-aware form, strict VM/repository and activity record; no inference or provider. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantPlannedRealizationMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, test: () -> Boolean) = compose.awaitOrDump(label, 30000, test)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }; node.performClick()
    }
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun empty(label: String) = compose.onNodeWithText(label).performScrollTo().assert(
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    private fun open(): Pair<AppModel, Activity> {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val source = Activity("assistant-planned", "run", now + 3600000, "UTC", duration = 3600, distanceM = 10000.0, rpe = 8.0,
            sources = listOf(Source(Origin.MANUAL, "Prescription", at = now)), state = ActivityState.PLANNED,
            activeDuration = 3300, effortContinuity = EffortContinuity.CONTINUOUS, notes = "Prévu, pas compte rendu")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = false, assistantHealthAccess = false)))
            vm.repo.put("activity", source.id, Codec.json.encodeToString(source), source.at)
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false; vm.cloudPreferences.forced = "ENGINE" }
        ready("planned source loaded") { vm.state.value.loaded && vm.state.value.activities.singleOrNull() == source }
        compose.openProductDestination("assistant")
        tap("assistant-menu"); tap("assistant-alerts"); tap("assistant-planned-realize:${source.id}")
        ready("realization form") { compose.onAllNodesWithText("Saisir la réalisation").fetchSemanticsNodes().isNotEmpty() }
        return vm to source
    }
    @Test fun prescribedQuantitiesStayBlankAndOnlyEnteredFactsAreSavedBeforeTheActualRecordOpens() {
        val (vm, source) = open()
        empty("Durée en minutes · facultatif"); empty("Distance en kilomètres · facultatif")
        assertEquals(source, vm.state.value.activities.single())
        field("Durée en minutes · facultatif", "15")
        field("Distance en kilomètres · facultatif", "2,5")
        tap("action-Enregistrer")
        ready("canonical realization and exact record") {
            vm.state.value.activities.singleOrNull()?.state == ActivityState.COMPLETED && has("activity-record-details")
        }
        val saved = vm.state.value.activities.single()
        assertEquals(source.id, saved.id); assertEquals(900L, saved.duration); assertEquals(2500.0, saved.distanceM!!, 0.0)
        assertNull(saved.rpe); assertNull(saved.activeDuration); assertTrue(saved.sets.isEmpty()); assertFalse(saved.corrected)
        assertEquals(EffortContinuity.PAR_DEFAULT, saved.effortContinuity)
        assertTrue(vm.state.value.sessions.isEmpty()); assertTrue(vm.state.value.goals.isEmpty())
        assertNotNull(vm.journalUndo.value)
    }
    @Test fun explicitlyReloadingAChangedRawPlanStillCannotDefaultItsPrescriptionIntoARealization() {
        val (vm, source) = open()
        field("Durée en minutes · facultatif", "18")
        val changed = source.copy(duration = 7200, distanceM = 21097.0, at = source.at + 86400000)
        compose.repositoryFixture { vm.repo.saveActivity(source, changed, vm.pack) }
        ready("changed source guarded") { has("journal-form-source-changed") }
        compose.onNodeWithText("Recharger la version actuelle").performClick()
        ready("new raw plan loaded") { !has("journal-form-source-changed") }
        empty("Durée en minutes · facultatif"); empty("Distance en kilomètres · facultatif")
        tap("action-Enregistrer")
        ready("unknown-quantity realization acknowledged") { has("activity-record-details") }
        val saved = vm.state.value.activities.single()
        assertEquals(source.id, saved.id); assertEquals(ActivityState.COMPLETED, saved.state)
        assertNull(saved.duration); assertNull(saved.distanceM); assertNull(saved.rpe); assertNull(saved.activeDuration)
        assertTrue(saved.sets.isEmpty()); assertTrue(vm.state.value.sessions.isEmpty())
    }
    @Test fun pauseKeepsThePrivateDraftButOldSaveCallbacksCannotWriteAfterResumeOrAThreadSwitch() {
        val (vm, source) = open()
        field("Durée en minutes · facultatif", "17")
        val pausedSave = requireNotNull(compose.onNodeWithTag("action-Enregistrer").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        ready("same draft resumed") { compose.onAllNodesWithText("Saisir la réalisation").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Durée en minutes · facultatif").assertTextContains("17")
        compose.runOnIdle { pausedSave() }
        compose.waitForIdle()
        assertEquals(source, vm.state.value.activities.single())
        val previousThreadSave = requireNotNull(compose.onNodeWithTag("action-Enregistrer").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.runOnIdle { vm.newAssistantConversation() }
        ready("new conversation owns its composer") { has("assistant-input") && compose.onAllNodesWithText("Saisir la réalisation").fetchSemanticsNodes().isEmpty() }
        compose.runOnIdle { previousThreadSave() }
        compose.waitForIdle()
        assertEquals(source, vm.state.value.activities.single())
        assertTrue(vm.state.value.sessions.isEmpty()); assertFalse(has("activity-record-details"))
        compose.onNodeWithTag("assistant-input").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }
}

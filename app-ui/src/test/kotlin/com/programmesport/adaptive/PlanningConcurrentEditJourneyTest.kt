package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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
import java.time.LocalDate
import java.time.ZoneId

/** Actual form -> canonical transaction -> receipt -> reread. No MainActivity or fake writer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningConcurrentEditJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models=ViewModelStore()
    @After fun clear() {compose.runOnIdle {models.clear()}}
    private val zone=ZoneId.of("Europe/Paris")
    private val now=LocalDate.of(2026,11,2).atTime(8,0).atZone(zone).toInstant().toEpochMilli()
    private val wednesday=LocalDate.of(2026,11,4).atStartOfDay(zone).toInstant().toEpochMilli()
    private val original=SportEngagement("synthetic-reviewed-course", "SYNTHETIC club", "swim", SportEngagement.Recurrence.RECURRENT,
        dayIso=3,startMinute=18*60+30,minutes=60,zoneId=zone.id)

    private fun model():AppModel {
        val vm=AppModel(ApplicationProvider.getApplicationContext<Application>());models.put("planning",vm)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id)),now)
            vm.repo.saveSportEngagement(original)
        }
        compose.setContent {MaterialTheme {SportPlanningScreen(vm,{},{},nowMillis={now})}}
        settled(vm,"initial course")
        return vm
    }
    private fun settled(vm:AppModel,label:String) {
        compose.awaitOrDump(label,20_000) {
            if(vm.busy.value)return@awaitOrDump false
            val revision=compose.repositoryFixture {vm.repo.sportSnapshot(vm.pack).revision}
            vm.sportState.value?.revision==revision && compose.onAllNodesWithTag("sport-planning-live").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }
    private fun openEdit() {
        compose.onNodeWithTag("planning-row-course-${original.id}-$wednesday").performScrollTo().performClick()
        compose.awaitOrDump("course sheet",10_000) {compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isNotEmpty()}
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-action-edit").performScrollTo().assertIsDisplayed().performClick()
        compose.expandPlanningSheet(compose)
    }
    private fun entries(vm:AppModel)=compose.repositoryFixture {vm.repo.backup().entries}
    private fun course(vm:AppModel)=compose.repositoryFixture {vm.repo.sportSnapshot(vm.pack).engagements.single()}

    @Test fun aConcurrentEditCannotBeOverwrittenAndExplicitRereadCanThenBeSaved() {
        val vm=model();openEdit()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("19:00")
        val external=original.copy(label="SYNTHETIC autre modification",startMinute=20*60,minutes=90)
        compose.repositoryFixture {vm.repo.saveSportEngagement(external)}
        settled(vm,"concurrent source is rendered")
        compose.expandPlanningSheet(compose)
        val beforeRefusal=entries(vm)
        // Try the real submit even though the form still contains the old review.
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm,"stale form refused")
        assertEquals(external,course(vm))
        assertEquals(beforeRefusal,entries(vm))
        compose.onNodeWithTag("planning-form-stale").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("planning-form-time").performScrollTo().assertTextContains("19:00")
        compose.onNodeWithTag("planning-form-reread").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("planning-form-name").performScrollTo().assertTextContains(external.label)
        compose.onNodeWithTag("planning-form-time").performScrollTo().assertTextContains("20:00").performTextReplacement("20:30")
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm,"reviewed replacement committed")
        val expected=external.copy(startMinute=20*60+30)
        assertEquals(expected,course(vm))
        val afterSave=entries(vm)
        assertEquals(beforeRefusal.size+1,afterSave.size)
        assertEquals(beforeRefusal.map {it.id},afterSave.take(beforeRefusal.size).map {it.id})
        assertEquals(beforeRefusal.filter {it.kind!="sport_engagement"},afterSave.filter {it.kind!="sport_engagement"})
        compose.onNodeWithTag("planning-receipt").performScrollTo().assertIsDisplayed()
        openEdit()
        compose.onNodeWithTag("planning-form-name").performScrollTo().assertTextContains(expected.label)
        compose.onNodeWithTag("planning-form-time").performScrollTo().assertTextContains("20:30")
    }

    @Test fun leavingAStaleEditDoesNotCarryItsRefusalIntoANewCourse() {
        val vm=model();openEdit()
        compose.repositoryFixture {vm.repo.saveSportEngagement(original.copy(startMinute=20*60))}
        settled(vm,"stale source read");compose.expandPlanningSheet(compose)
        val before=entries(vm)
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        // The page also reports this error behind the modal. Require the visible copy
        // in the active sheet rather than selecting either window's identical text.
        compose.onNode(hasText("Relis le cours actuel avant d’enregistrer une modification.") and
            hasAnyAncestor(isDialog())).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("planning-form-error").assert(
            SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.LiveRegion,
                androidx.compose.ui.semantics.LiveRegionMode.Polite))
        assertEquals(before, entries(vm))
        compose.onNodeWithTag("planning-form-close").performScrollTo().assertIsDisplayed().performClick()
        // The selected course changed underneath: the page now shows its stale-selection sheet
        // (SportPlanningScreen « planning-selection-stale ») instead of the old course sheet.
        compose.awaitOrDump("underlying stale course selection",10_000) {
            compose.onAllNodesWithTag("planning-selection-stale").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithTag("planning-course-sheet").assertCountEquals(0)
        // Dismiss the real underlying sheet; do not click the page through a modal.
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.Dismiss))
            .onLast().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.Dismiss) {it()}
        compose.awaitOrDump("course sheet dismissed",10_000) {
            compose.onAllNodesWithTag("planning-selection-stale").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("planning-add").performScrollTo().assertIsDisplayed().performClick()
        compose.expandPlanningSheet(compose)
        val newName=compose.onNodeWithTag("planning-form-name").performScrollTo().assertIsDisplayed()
        assertEquals("",newName.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
        compose.onAllNodesWithText("Relis le cours actuel avant d’enregistrer une modification.").assertCountEquals(0)
        compose.onAllNodesWithTag("planning-form-stale").assertCountEquals(0)
        compose.onAllNodesWithTag("planning-form-reread").assertCountEquals(0)
        assertEquals(before,entries(vm))
    }

    @Test fun unchangedReviewWritesOnceAndKeepsItsReceiptAndUndo() {
        val vm=model();openEdit();val before=entries(vm)
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("19:00")
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm,"unchanged review committed")
        assertEquals(original.copy(startMinute=19*60),course(vm))
        val after=entries(vm);assertEquals(before.size+1,after.size)
        assertEquals(before.map {it.id},after.take(before.size).map {it.id})
        compose.onNodeWithTag("planning-receipt").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Annuler la modification").performScrollTo().assertIsDisplayed().performClick()
        settled(vm,"undo remains canonical")
        assertEquals(original,course(vm));assertEquals(before.size+2,entries(vm).size)
        assertEquals(before.filter {it.kind!="sport_engagement"},entries(vm).filter {it.kind!="sport_engagement"})
    }
}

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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex

/** Real form/AppModel/Room with a held actual repository Mutex; no fake writer or copied write closure. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningPendingWriteJourneyTest {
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

    private fun probeSheet(phase:String) {
        fun bounds(tag:String)=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes()
            .take(2).map {it.boundsInRoot.toString()}
        val vertical=androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
        val scroll=compose.onAllNodes(SemanticsMatcher.keyIsDefined(vertical),useUnmergedTree=true)
            .fetchSemanticsNodes().take(8).map {node->
                val range=node.config[vertical]
                org.json.JSONObject().put("bounds",node.boundsInRoot.toString())
                    .put("value",range.value().let {if(it.isFinite())it else org.json.JSONObject.NULL})
                    .put("max",range.maxValue().let {if(it.isFinite())it else org.json.JSONObject.NULL})
            }
        val proof=org.json.JSONObject().put("phase",phase)
            .put("expand",compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.Expand)).fetchSemanticsNodes().size)
            .put("collapse",compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.Collapse)).fetchSemanticsNodes().size)
            .put("nameBounds",org.json.JSONArray(bounds("planning-form-name")))
            .put("submitBounds",org.json.JSONArray(bounds("planning-form-submit")))
            .put("scroll",org.json.JSONArray(scroll)).toString()
        println("PLANNING_PENDING_SHEET "+proof)
        java.io.File.createTempFile("planning-pending-$phase-",".json",
            java.io.File(System.getProperty("java.io.tmpdir"))).writeText(proof)
    }

    @Test fun completingAnOlderSaveCannotDismissTheNewCourseDraftOpenedWhileItWasPending() {
        val vm=model();openEdit()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("19:00")
        val before=entries(vm)
        // Read the real production queue; holding it represents another in-flight repository
        // operation. The real submitted save still executes replaceSportEngagements and Room.
        val queue=Repository::class.java.getDeclaredField("mutex").apply {isAccessible=true}.get(vm.repo) as Mutex
        runBlocking {queue.lock()}
        try {
            compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("actual AppModel save is pending",10_000) {vm.busy.value}
            compose.onNodeWithTag("planning-form-close").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("underlying course sheet remains dismissible",10_000) {
                compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.Dismiss))
                .onLast().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.Dismiss) {it()}
            compose.awaitOrDump("underlying course sheet dismissed during save",10_000) {
                compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("planning-add").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            compose.expandPlanningSheet(compose)
            compose.onNodeWithTag("planning-form-name").performScrollTo().assertIsDisplayed()
                .performTextReplacement("SYNTHETIC nouveau brouillon")
            compose.onNodeWithTag("planning-form-name").assertTextContains("SYNTHETIC nouveau brouillon")
            assertTrue("The first save must still be pending until the real queue is released",vm.busy.value)
        } finally {queue.unlock()}
        settled(vm,"older save actually committed")
        probeSheet("before_expand_recreated_sheet")
        compose.expandPlanningSheet(compose)
        probeSheet("after_expand_recreated_sheet")
        assertEquals(original.copy(startMinute=19*60),course(vm))
        val after=entries(vm)
        assertEquals(before.size+1,after.size)
        assertEquals(before.map {it.id},after.take(before.size).map {it.id})
        assertEquals(before.filter {it.kind!="sport_engagement"},after.filter {it.kind!="sport_engagement"})
        // Do not suppress the completed transaction or its receipt. Only the newer UI owner
        // must survive; there has been no submit of this second course.
        compose.onNodeWithTag("planning-form-name").performScrollTo().assertIsDisplayed()
            .assertTextContains("SYNTHETIC nouveau brouillon")
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed()
    }
    private fun openNewDraftWhileSaveIsPending(vm:AppModel) {
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("actual save queued",10_000) {vm.busy.value}
        compose.onNodeWithTag("planning-form-close").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("course sheet below closed form",10_000) {
            compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.Dismiss))
            .onLast().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.Dismiss) {it()}
        compose.awaitOrDump("course sheet dismissed",10_000) {
            compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("planning-add").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-form-name").performScrollTo().performTextReplacement("SYNTHETIC nouveau brouillon")
        assertTrue(vm.busy.value)
    }

    @Test fun aLateCanonicalRefusalCannotContaminateTheNewCourseDraft() {
        val vm=model();openEdit()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("19:00")
        val queue=Repository::class.java.getDeclaredField("mutex").apply {isAccessible=true}.get(vm.repo) as Mutex
        val db=Repository::class.java.getDeclaredField("db").apply {isAccessible=true}.get(vm.repo) as LocalDatabase
        val other=Repository(db)
        val external=original.copy(startMinute=20*60,label="SYNTHETIC autre appareil")
        var externallyCommitted:List<Entry>?=null
        runBlocking {queue.lock()}
        try {
            openNewDraftWhileSaveIsPending(vm)
            // A separate real repository has its own queue but the SAME Room database.
            externallyCommitted=compose.repositoryFixture {
                other.saveSportEngagement(external)
                other.backup().entries
            }
            assertTrue(vm.busy.value)
        } finally {queue.unlock()}
        settled(vm,"old CAS refusal has completed")
        compose.expandPlanningSheet(compose)
        assertNotNull("The real AppModel must report the canonical refusal",vm.message.value)
        assertEquals(external,course(vm))
        compose.onNodeWithTag("planning-form-name").performScrollTo().assertIsDisplayed()
            .assertTextContains("SYNTHETIC nouveau brouillon")
        compose.onAllNodesWithTag("planning-form-error").assertCountEquals(0)
        compose.onAllNodesWithTag("planning-form-stale").assertCountEquals(0)
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed()
        val after=entries(vm)
        assertEquals("The rejected old save must append nothing",externallyCommitted,after)
        assertEquals(1,after.count {it.kind=="sport_engagement" &&
            Codec.json.decodeFromString<SportEngagement>(it.payload).startMinute==20*60})
        assertEquals(0,after.count {it.kind=="sport_engagement" &&
            Codec.json.decodeFromString<SportEngagement>(it.payload).startMinute==19*60})
    }

    @Test fun theCompletedOlderSaveKeepsItsRealUndoAfterANewDraftWasOpened() {
        val vm=model();openEdit()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("19:00")
        val before=entries(vm)
        val queue=Repository::class.java.getDeclaredField("mutex").apply {isAccessible=true}.get(vm.repo) as Mutex
        runBlocking {queue.lock()}
        try {openNewDraftWhileSaveIsPending(vm)} finally {queue.unlock()}
        settled(vm,"older save and its receipt committed")
        compose.expandPlanningSheet(compose)
        assertEquals(original.copy(startMinute=19*60),course(vm))
        assertEquals(before.size+1,entries(vm).size)
        compose.onNodeWithTag("planning-form-name").performScrollTo().assertIsDisplayed()
            .assertTextContains("SYNTHETIC nouveau brouillon")
        // Explicitly leave the unsubmitted new form; do not click through its modal.
        compose.onNodeWithTag("planning-form-close").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("planning-receipt").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Annuler la modification").performScrollTo().assertIsDisplayed().performClick()
        settled(vm,"actual undo of older committed save")
        assertEquals(original,course(vm))
        val after=entries(vm)
        assertEquals(before.size+2,after.size)
        assertEquals(before.map {it.id},after.take(before.size).map {it.id})
        assertEquals(before.filter {it.kind!="sport_engagement"},after.filter {it.kind!="sport_engagement"})
    }

}

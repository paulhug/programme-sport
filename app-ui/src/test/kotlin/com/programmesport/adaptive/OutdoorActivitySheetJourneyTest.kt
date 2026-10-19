package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1400dp",application=RecordingTestApplication::class)
class OutdoorActivitySheetJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private fun saved():Activity=compose.repositoryFixture {
        app.outdoorRecording.start(OutdoorKind.RUN,"SYNTHETIC sortie",12000.0,"SYNTHETIC-plan",true,true)
        app.outdoorRecording.finish()
        val id=requireNotNull(app.outdoorRecording.state.value.metadata).id
        requireNotNull(app.repo.confirmOutdoor(app.outdoorRecording.publication(id)).activity)
    }
    @Test fun readingTheRealReceiptNeverOpensTheCorrectionFormOrWritesTheJournal() {
        val activity=saved();val before=compose.repositoryFixture {app.repo.current()}
        var corrected=0;var removed=0;var trace:String?=null
        compose.setContent {MaterialTheme {ActivityRecordDetails(activity,onCorrect={corrected++},onRemove={removed++},onOpenTrace={trace=it},dismiss={})}}
        compose.awaitOrDump("fiche canonique et vérification de trace",20000) {compose.onAllNodesWithTag("activity-sheet-trace-open").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("activity-sheet-title").assertTextEquals("Sortie et sources")
        compose.onNodeWithText("Enregistrer",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("activity-sheet-trace-open").performScrollTo().performClick()
        assertEquals(outdoorTraceIdentity(activity),trace)
        compose.onNodeWithTag("activity-sheet-correct").performScrollTo().performClick();assertEquals(1,corrected)
        compose.onNodeWithTag("activity-sheet-remove").performScrollTo().performClick()
        assertEquals(0,removed)
        compose.onNodeWithTag("activity-sheet-remove-cancel").performClick();assertEquals(0,removed)
        assertEquals(before,compose.repositoryFixture {app.repo.current()})
    }
    @Test fun absentTraceIsExplicitAndRemovalRequiresTheExistingConfirmation() {
        val activity=saved();val id=requireNotNull(outdoorTraceIdentity(activity))
        compose.repositoryFixture {app.outdoorRecording.delete(id)}
        var removed=0;var restore=0
        compose.setContent {MaterialTheme {ActivityRecordDetails(activity,onRemove={removed++},onRestoreTrace={restore++},dismiss={})}}
        compose.awaitOrDump("trace absente sans résultat reconstruit",20000) {compose.onAllNodesWithTag("activity-sheet-trace-action").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("activity-sheet-trace-label").assertTextEquals("Trace GPS absente de cet appareil")
        compose.onNodeWithTag("activity-sheet-trace-action").performScrollTo().performClick();assertEquals(1,restore)
        compose.onNodeWithTag("activity-sheet-remove").performScrollTo().performClick();assertEquals(0,removed)
        compose.onNodeWithTag("activity-sheet-remove-confirm").performClick();assertEquals(1,removed)
        assertEquals(1,compose.repositoryFixture {app.repo.current().count { it.kind=="activity" }})
    }
    @Test fun theSharedProgressReaderUsesTheHostsTraceActionWithoutASecondViewModelOrWrite() {
        val activity=saved();var shown by mutableStateOf(true);var opened:String?=null
        val before=compose.repositoryFixture {app.repo.current()}
        val navigation=ActivityRecordNavigation(correct={},remove={_,done->done()},openTrace={a,id,done->
            assertEquals(activity.id,a.id);opened=id;done()
        },restoreTrace={})
        compose.setContent {CompositionLocalProvider(LocalActivityRecordNavigation provides navigation) {
            MaterialTheme {if(shown) ActivityRecordDetails(activity,dismiss={shown=false})}
        }}
        compose.awaitOrDump("action de trace partagée depuis les lecteurs",20000) {compose.onAllNodesWithTag("activity-sheet-trace-open").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("activity-sheet-trace-open").performScrollTo().performClick()
        assertEquals(outdoorTraceIdentity(activity),opened)
        assertFalse(shown)
        assertEquals(before,compose.repositoryFixture {app.repo.current()})
    }

    @Test fun correctionReceivesTheLatestCanonicalRevisionInsteadOfTheOldScreenCopy() {
        val original=saved();var received:Activity?=null
        compose.setContent {MaterialTheme {ActivityRecordDetails(original,onCorrect={received=it},dismiss={})}}
        compose.awaitOrDump("fiche initiale ouverte",20000) {compose.onAllNodesWithTag("activity-sheet-correct").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {app.repo.saveActivity(original.copy(distanceM=42.0,corrected=true))}
        compose.awaitOrDump("nouvelle révision canonique affichée",20000) {compose.onAllNodesWithTag("activity-sheet-corrected").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("activity-sheet-correct").performScrollTo().performClick()
        assertEquals(original.id,received!!.id)
        assertEquals(42.0,received!!.distanceM!!,0.0)
        assertTrue(received!!.corrected)
        assertEquals(1,compose.repositoryFixture {app.repo.current().count {it.kind=="activity"}})
    }

    @Test fun anExternalTombstoneCannotBeCorrectedFromAStaleOpenReader() {
        val original=saved();val traceId=requireNotNull(outdoorTraceIdentity(original));var corrected=0
        compose.setContent {MaterialTheme {ActivityRecordDetails(original,onCorrect={corrected++},onRemove={},dismiss={})}}
        compose.awaitOrDump("fiche initiale consultable",20000) {compose.onAllNodesWithTag("activity-sheet-correct").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {app.repo.deleteWorkout(original.id)}
        compose.awaitOrDump("retrait externe observé sans réapparition",20000) {compose.onAllNodesWithTag("activity-sheet-removed").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("activity-sheet-correct").assertDoesNotExist()
        compose.onNodeWithTag("activity-sheet-remove").assertDoesNotExist()
        assertEquals(0,corrected)
        assertTrue(compose.repositoryFixture {app.repo.current().none {it.kind=="activity"}})
        assertTrue(compose.repositoryFixture {app.outdoorRecording.hasTrace(traceId)})
    }

}

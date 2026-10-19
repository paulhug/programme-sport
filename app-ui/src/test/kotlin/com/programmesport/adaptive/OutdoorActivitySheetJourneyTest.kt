package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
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
}

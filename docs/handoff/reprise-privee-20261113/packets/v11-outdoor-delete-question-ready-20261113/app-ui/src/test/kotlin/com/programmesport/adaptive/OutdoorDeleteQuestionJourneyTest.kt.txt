package com.programmesport.adaptive

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Actual panel/repository/runtime with no map, provider or service started. Retained UI actions are adversarial callbacks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1400dp",application=RecordingTestApplication::class)
class OutdoorDeleteQuestionJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private val runtime get()=app.outdoorRecording
    private fun finished(title:String):String=runBlocking {
        runtime.start(OutdoorKind.RUN,title,null,null,true,true)
        val id=runtime.state.value.metadata!!.id
        runtime.finish()
        id
    }
    private fun openDelete() {
        compose.awaitOrDump("current deletion receipt",20_000) {
            shadowOf(Looper.getMainLooper()).idle()
            val node=compose.onAllNodesWithTag("recording-trace-delete").fetchSemanticsNodes().singleOrNull()
            node?.config?.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled)==false
        }
        compose.onNodeWithTag("recording-trace-delete").performClick()
        compose.onNodeWithTag("recording-confirm").assertIsEnabled()
    }
    private fun confirmAction()=requireNotNull(compose.onNodeWithTag("recording-confirm").fetchSemanticsNode()
        .config[SemanticsActions.OnClick].action)
    private fun cancelAction()=requireNotNull(compose.onNodeWithText("Annuler").fetchSemanticsNode()
        .config[SemanticsActions.OnClick].action)
    private fun assertQuestionAndSource(id:String) {
        compose.onNodeWithText("Supprimer cette sortie ?").assertExists()
        compose.onNodeWithTag("recording-confirm").assertIsEnabled()
        assertEquals(id,runtime.state.value.metadata!!.id)
        assertEquals(OutdoorRecordingPhase.FINISHED,runtime.state.value.phase)
        assertNull(runtime.discardProgress.value)
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test fun oldDeleteConfirmOrCancelCannotConsumeTheNewQuestionForAnotherFinishedOuting() {
        val a=finished("Synthetic A")
        compose.setContent {MaterialTheme {OutdoorRecordingPanel(runtime,null,{})}}
        openDelete();val oldConfirm=confirmAction();val oldCancel=cancelAction()
        compose.onNodeWithText("Annuler").performClick()
        val b=finished("Synthetic B")
        openDelete()
        compose.runOnIdle {oldConfirm()}
        assertQuestionAndSource(b)
        compose.runOnIdle {oldCancel()}
        assertQuestionAndSource(b)
        runBlocking {assertEquals(setOf(a,b),runtime.store.ids().toSet())}
        compose.onNodeWithTag("recording-confirm").performClick()
        compose.awaitOrDump("explicit B deletion",20_000) {runtime.state.value.metadata==null && runtime.discardProgress.value==null}
        runBlocking {assertEquals(listOf(a),runtime.store.ids())}
        assertNull(shadowOf(app).nextStartedService) // already finished; no STOP is inferred from an obsolete question
    }

    @Test fun closingAndReopeningDeleteOnTheSameOutingStillCreatesANewConfirmation() {
        val id=finished("Synthetic same source")
        compose.setContent {MaterialTheme {OutdoorRecordingPanel(runtime,null,{})}}
        openDelete();val oldConfirm=confirmAction();val oldCancel=cancelAction()
        compose.onNodeWithText("Annuler").performClick();openDelete()
        compose.runOnIdle {oldConfirm();oldCancel()}
        assertQuestionAndSource(id)
        runBlocking {assertEquals(listOf(id),runtime.store.ids())}
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(id,runtime.state.value.metadata!!.id)
    }

    @Test fun rotationRestoresNoDeletionAuthorityAndAnOldConfirmCannotConsumeTheFreshQuestion() {
        val id=finished("Synthetic rotation")
        val restoration=StateRestorationTester(compose)
        restoration.setContent {MaterialTheme {OutdoorRecordingPanel(runtime,null,{})}}
        openDelete();val oldConfirm=confirmAction()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("recording-confirm").assertDoesNotExist()
        assertEquals(id,runtime.state.value.metadata!!.id)
        openDelete()
        compose.runOnIdle {oldConfirm()}
        assertQuestionAndSource(id)
        compose.onNodeWithText("Annuler").performClick()
        runBlocking {assertEquals(listOf(id),runtime.store.ids())}
    }
}

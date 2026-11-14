package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Activity
import com.programmesport.outing.OutdoorKind
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
class OutdoorTraceRestoreJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()

    @Test fun profileOpensTheExistingRestorePanelWithoutStartingGpsOrWritingAnActivity() {
        val model=ViewModelProvider(compose.activity)[AppModel::class.java]
        val app=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        compose.repositoryFixture {model.repo.reset()}
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("accueil chargé") {
            model.state.value.loaded && compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
        }
        val before=compose.repositoryFixture {model.repo.current().filter {it.kind=="activity"}}
        val phase=app.outdoorRecording.state.value.phase
        compose.openProductDestination("profile")
        compose.onNodeWithTag("profile-restore-trace").performScrollTo().performClick()
        compose.awaitOrDump("restauration Outdoor accessible") {
            compose.onAllNodesWithTag("recording-trace-restore").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("recording-trace-restore").performScrollTo().assertIsEnabled()
        assertEquals(phase,app.outdoorRecording.state.value.phase)
        assertEquals(before,compose.repositoryFixture {model.repo.current().filter {it.kind=="activity"}})
        var intent=shadowOf(app).nextStartedService
        while(intent!=null) {
            assertFalse(intent.component?.className==OutdoorRecordingService::class.java.name &&
                intent.action in setOf(OutdoorRecordingService.START,OutdoorRecordingService.RESUME))
            intent=shadowOf(app).nextStartedService
        }
    }

    @Test fun restoredReceiptOpensTheExistingCanonicalActivityAndObservesItsRemoval() {
        val model=ViewModelProvider(compose.activity)[AppModel::class.java]
        val app=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        var now=Instant.ofEpochMilli(1_800_000_000_000L)
        val runtime=OutdoorRecordingRuntime(app.outdoorRecording.store){now}
        val password="SYNTHETIC restoration passphrase".toCharArray()
        val activity=try {
            compose.repositoryFixture {
                model.repo.reset()
                runtime.start(OutdoorKind.RUN,"SYNTHETIC restored outing",null,null,true,true)
                runtime.accept(45.0,6.0,now,4.0,null)
                now=now.plusSeconds(10)
                runtime.accept(45.0001,6.0,now,4.0,null)
                runtime.finish()
                val id=runtime.state.value.metadata!!.id
                val saved=model.repo.confirmOutdoor(runtime.publication(id)).activity!!
                val encrypted=runtime.backupTrace(id,password)
                runtime.delete(id)
                runtime.restoreTraceResult(encrypted,password,model.repo)
                saved
            }
        } finally {password.fill('\u0000')}
        var opened:Activity?=null
        compose.activity.setContent {MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutdoorRecordingPanel(runtime,null,{},onOpenActivity={opened=it})
            }
        }}
        compose.awaitOrDump("reçu de restauration reliée") {
            compose.onAllNodesWithTag("recording-restore-activity").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("recording-restore-receipt").performScrollTo()
            .assertTextContains("de nouveau reliée",substring=true)
        compose.onNodeWithTag("recording-restore-activity").performScrollTo().performClick()
        assertEquals(activity,opened)
        compose.repositoryFixture {model.repo.deleteWorkout(activity.id)}
        compose.awaitOrDump("association retirée") {
            compose.onAllNodesWithTag("recording-restore-activity").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("recording-restore-receipt").performScrollTo()
            .assertTextContains("elle n'y revient pas",substring=true)
        assertTrue(compose.repositoryFixture {model.repo.current().none {it.kind=="activity"}})
    }
    @Test
    @Config(qualifiers="fr-rFR-w411dp-h1000dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aTraceBackupWaitingForTheDocumentPickerSurvivesActivityRecreationAndCancelsCleanly() {
        val model=ViewModelProvider(compose.activity)[AppModel::class.java]
        val app=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        var now=Instant.ofEpochMilli(1_800_000_000_000L)
        val source=OutdoorRecordingRuntime(app.outdoorRecording.store){now}
        val id=compose.repositoryFixture {
            model.repo.reset()
            source.start(OutdoorKind.RUN,"SYNTHETIC trace document",null,null,true,true)
            source.accept(45.0,6.0,now,4.0,null)
            now=now.plusSeconds(10)
            source.accept(45.0001,6.0,now,4.0,null)
            source.finish()
            source.state.value.metadata!!.id.also {app.outdoorRecording.inspect(it)}
        }
        // Home records its displayed editorial cards on creation/recreation; those receipts
        // are unrelated to importing a trace. Every other journal fact must stay identical.
        fun facts()=compose.repositoryFixture {model.repo.current().filterNot {it.kind=="editorial_shown"}}
        val before=facts()
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("accueil disponible") {model.state.value.loaded && compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()}
        compose.openProductDestination("profile")
        compose.onNodeWithTag("profile-restore-trace").performScrollTo().performClick()
        compose.awaitOrDump("trace reçue accessible") {compose.onAllNodesWithTag("recording-trace-expand").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-trace-expand").performScrollTo().performClick()
        compose.onNodeWithTag("recording-trace-backup").performScrollTo().performClick()
        compose.onNodeWithTag("recording-confirm").performClick()
        compose.onNodeWithText("Mot de passe").performTextInput("SYNTHETIC trace document password")
        compose.onNodeWithText("Confirmer le mot de passe").performTextInput("SYNTHETIC trace document password")
        compose.onNodeWithText("Choisir le fichier").performClick()
        compose.awaitOrDump("copie chiffrée préparée",30000) {
            model.outdoorTraceBackupBytes.value!=null && !model.outdoorTraceBackupBusy.value && !model.outdoorTraceBackupPicker.value
        }
        val request=requireNotNull(shadowOf(compose.activity).nextStartedActivityForResult)
        assertEquals(android.content.Intent.ACTION_CREATE_DOCUMENT,request.intent.action)
        val encrypted=requireNotNull(model.outdoorTraceBackupBytes.value)
        val original=encrypted.copyOf()
        assertEquals(id,model.outdoorTraceBackupId.value)
        compose.activityRule.scenario.recreate()
        assertSame(model,ViewModelProvider(compose.activity)[AppModel::class.java])
        assertSame(encrypted,model.outdoorTraceBackupBytes.value)
        assertArrayEquals(original,encrypted)
        compose.awaitOrDump("panneau restauré après rotation",30000) {
            compose.onAllNodesWithTag("outdoor-recording-panel").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle {
            assertTrue(compose.activity.activityResultRegistry.dispatchResult(request.requestCode,
                android.app.Activity.RESULT_CANCELED,android.content.Intent()))
        }
        compose.awaitOrDump("annulation réelle du sélecteur") {model.outdoorTraceBackupBytes.value==null}
        compose.onNodeWithTag("recording-message").assertTextContains("Sauvegarde annulée",substring=true)
        assertTrue(encrypted.all {it==0.toByte()})
        assertEquals(before,facts())
        assertNotNull(app.outdoorRecording.store.metadata(id))
    }

}

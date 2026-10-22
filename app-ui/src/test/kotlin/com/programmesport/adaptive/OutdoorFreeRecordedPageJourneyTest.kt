package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.LocationManager
import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorFreeRecordedPageJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private fun serviceIntent():Intent=requireNotNull(shadowOf(app).nextStartedService)
    private fun phase(expected:OutdoorRecordingPhase)=compose.awaitOrDump("phase réelle du service : $expected",20000) {
        shadowOf(Looper.getMainLooper()).idle();app.outdoorRecording.state.value.phase==expected
    }
    @Test fun aFreeDepartureOpensThePageAndKeepsFixedControlsAndTheTerminalJournalAction() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java));gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        val vm=AppModel(app)
        val snapshot=compose.repositoryFixture {Snapshot(app.repo.current(),true)}
        compose.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{})}}
        openOutdoorPlannerForTest(compose)
        compose.onNodeWithTag("recording-start").assertIsDisplayed().performClick()
        compose.onNodeWithTag("outing-start-kind-walk").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-record").performScrollTo().performClick()
        val started=serviceIntent();assertEquals(OutdoorRecordingService.START,started.action)
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=controller.get()
        try {
            service.onStartCommand(started,0,1);phase(OutdoorRecordingPhase.RECORDING)
            compose.awaitOrDump("page de sortie libre après accusé du runtime",20000) {compose.onAllNodesWithTag("outing").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("outing-command-PAUSE").assertIsDisplayed().performClick()
            service.onStartCommand(serviceIntent(),0,2);phase(OutdoorRecordingPhase.PAUSED)
            compose.onNodeWithTag("outing-command-RESUME").assertIsDisplayed().performClick()
            compose.onNodeWithTag("outing-command-cancel").performClick()
            assertNull(shadowOf(app).nextStartedService)
            compose.onNodeWithTag("outing-command-RESUME").performClick()
            compose.onNodeWithTag("outing-command-confirm").performClick()
            service.onStartCommand(serviceIntent(),0,3);phase(OutdoorRecordingPhase.RECORDING)
            compose.onNodeWithTag("outing-command-FINISH").assertIsDisplayed().performClick()
            compose.onNodeWithTag("outing-command-confirm").performClick()
            service.onStartCommand(serviceIntent(),0,4);phase(OutdoorRecordingPhase.FINISHED)
            compose.onNodeWithTag("outing").assertExists()
            compose.onNodeWithTag("recording-after").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("recording-journal-add").performScrollTo().assertExists()
            compose.onNodeWithTag("outing-commands").assertDoesNotExist()
            assertEquals(1,app.outdoorRecording.store.ids().size)
            assertEquals(0,app.outdoorRecording.state.value.samples)
            assertTrue(compose.repositoryFixture {app.repo.current().none {it.kind=="activity"}})
        } finally {controller.destroy()}
    }
    @Test fun theMapEntryOpensTheSameConsentAndCancellationNeverStartsGps() {
        val vm=AppModel(app)
        val snapshot=compose.repositoryFixture {Snapshot(app.repo.current(),true)}
        compose.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{})}}
        compose.onNodeWithTag("outdoor-secondary").assertTextContains("Démarrer une sortie",substring=true).performClick()
        compose.onNodeWithTag("outing-start-title").assertTextEquals("Commencer la sortie")
        compose.onNodeWithTag("outing-start-record").assertIsNotEnabled()
        compose.onNodeWithTag("outing-start-cancel").performScrollTo().performClick()
        assertNull(shadowOf(app).nextStartedService)
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
        assertTrue(compose.repositoryFixture {app.repo.current().none {it.kind=="activity"}})
    }

}

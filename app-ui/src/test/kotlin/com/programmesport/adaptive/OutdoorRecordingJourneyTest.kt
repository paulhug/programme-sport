package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.LocationManager
import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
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
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1400dp",application=RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorRecordingJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private fun waitFor(condition:()->Boolean) = compose.waitUntil(10_000) {shadowOf(Looper.getMainLooper()).idle();condition()}
    @Test fun cancellingTheDistinctConsentNeverStartsARecording() {
        compose.setContent {MaterialTheme {OutdoorRecordingPanel(app.outdoorRecording,null,{})}}
        compose.onNodeWithTag("recording-start").performClick()
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(OutdoorRecordingPhase.EMPTY,app.outdoorRecording.state.value.phase)
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
    }
    @Test fun visibleCommandsStartPauseRestoreTheInterfaceResumeAndFinishTheActualService() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java));gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        var shown by mutableStateOf(true)
        val a=GeoPoint(45.0,6.0)
        val route=RunningRoute("planned-15km","Parcours prévu",a,listOf(a,a.copy(lat=45.01)),15000.0,null,null,mode=RunMode.EASY,computedAt=1)
        compose.setContent {MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {if(shown) OutdoorRecordingPanel(app.outdoorRecording,route,{})}}}
        compose.onNodeWithTag("recording-start").performScrollTo().performClick()
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
        compose.onNodeWithTag("outing-start-record").performScrollTo().performClick()
        fun nextIntent():Intent {return requireNotNull(shadowOf(app).nextStartedService)}
        val started=nextIntent();assertEquals(OutdoorRecordingService.START,started.action)
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=ctrl.get()
        try {
            service.onStartCommand(started,0,1);waitFor {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.RECORDING}
            assertEquals("planned-15km",app.outdoorRecording.state.value.metadata!!.routeId)
            compose.onNodeWithTag("recording-distance").assertTextContains("Recherche du GPS…",substring=true)
            compose.onNodeWithTag("recording-pause").performScrollTo().performClick();service.onStartCommand(nextIntent(),0,2)
            waitFor {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.PAUSED}
            compose.runOnIdle {shown=false};compose.waitForIdle();compose.runOnIdle {shown=true};compose.waitForIdle()
            compose.onNodeWithTag("recording-phase").assertTextContains("En pause",substring=true)
            compose.onNodeWithTag("recording-resume").performScrollTo().performClick();compose.onNodeWithTag("recording-confirm").performClick()
            service.onStartCommand(nextIntent(),0,3);waitFor {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.RECORDING}
            compose.onNodeWithTag("recording-stop").performScrollTo().performClick()
            compose.onNodeWithText("Continuer").assertExists()
            compose.onNodeWithText("Supprimer").assertExists()
            compose.onNodeWithTag("outing-command-cancel").performClick()
            assertEquals(OutdoorRecordingPhase.RECORDING,app.outdoorRecording.state.value.phase)
            assertNull(shadowOf(app).nextStartedService)
            compose.onNodeWithTag("recording-stop").performScrollTo().performClick();compose.onNodeWithTag("recording-confirm").performClick()
            service.onStartCommand(nextIntent(),0,4);waitFor {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.FINISHED}
            compose.onNodeWithTag("recording-trace-expand").performScrollTo().performClick()
            compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-export-refused").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("recording-export").assertDoesNotExist()
            assertEquals(0,app.outdoorRecording.state.value.samples)
            assertEquals(15000.0,app.outdoorRecording.state.value.metadata!!.plannedM!!,.001)
        } finally {ctrl.destroy()}
    }
    @Test fun recordingIsReachableInTheExistingOutdoorPlannerHost() {
        val vm=AppModel(app);val snapshot=runBlocking {Snapshot(vm.repo.current(),true)}
        compose.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{})}}
        openOutdoorPlannerForTest(compose)
        compose.onNodeWithTag("outdoor-recording-panel").assertExists()
        compose.onNodeWithTag("recording-start").performScrollTo().assertIsDisplayed()
    }
}

package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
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
import java.time.Duration

/** Real screen/service commands with a synthetic Android provider; no native/GPU claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1400dp",application=RecordingTestApplication::class)
class OutdoorStopRecapJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private fun waitFor(condition:()->Boolean)=compose.waitUntil(10_000) {shadowOf(Looper.getMainLooper()).idle();condition()}


    @Test fun stopConfirmedOutsideTheMapOpensTheExactMeasuredReportAndRestoresIt() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        val service=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            service.get().onStartCommand(Intent(app,OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.START)
                .putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket())
                .putExtra("consent",true).putExtra("kind","WALK").putExtra("title","Source GPS exacte").putExtra("plannedM",15000.0),0,1)
            waitFor {gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty()}
            fun emit(lat:Double)=gps.simulateLocation(LocationManager.GPS_PROVIDER,Location("gps").apply {
                latitude=lat;longitude=6.0;accuracy=4f;time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()
            })
            emit(45.0);waitFor {app.outdoorRecording.state.value.samples==1}
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
            emit(45.0001);waitFor {app.outdoorRecording.state.value.samples==2}
            val id=app.outdoorRecording.state.value.metadata!!.id
            val vm=AppModel(app);val snapshot=runBlocking {Snapshot(vm.repo.current(),true)}
            val restore=StateRestorationTester(compose)
            var consulted:String?=null
            restore.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{},onConsultTrace={consulted=it})}}
            openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("outing").assertDoesNotExist()
            compose.onNodeWithTag("recording-stop").performScrollTo().performClick()
            assertEquals(OutdoorRecordingPhase.RECORDING,app.outdoorRecording.state.value.phase)
            assertNull(shadowOf(app).nextStartedService)
            compose.onNodeWithTag("recording-confirm").performClick()
            val stop=requireNotNull(shadowOf(app).nextStartedService)
            assertEquals(OutdoorRecordingService.STOP,stop.action)
            assertEquals(id,stop.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            service.get().onStartCommand(stop,0,2)
            waitFor {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.FINISHED}
            compose.onNodeWithTag("outing").assertExists()
            compose.onNodeWithTag("recording-after").assertExists()
            val report=app.outdoorRecording.state.value.report!!
            assertTrue(report.distanceM in 10.0..13.0)
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("outing").assertExists()
            compose.onNodeWithTag("recording-after").assertExists()
            compose.onNodeWithTag("outing-stop").performScrollTo().performClick()
            compose.onNodeWithTag("outing").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-primary").assertTextContains("Voir le bilan").performClick()
            compose.onNodeWithTag("recording-after").assertExists()
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
            compose.onNodeWithTag("recording-open-measured").performScrollTo().performClick()
            compose.runOnIdle {assertEquals(id,consulted)}
            assertEquals(id,app.outdoorRecording.state.value.metadata!!.id)
            assertEquals(report.distanceM,app.outdoorRecording.state.value.report!!.distanceM,0.0)
            assertEquals(2,app.outdoorRecording.state.value.samples)
        } finally {service.destroy()}
    }

    @Test fun restoredReportCannotTurnIntoAnotherOutingAndOldNotificationCannotReopenIt() {
        runBlocking {app.outdoorRecording.start(com.programmesport.outing.OutdoorKind.WALK,"Ancienne",null,null,true,true);app.outdoorRecording.finish()}
        val old=app.outdoorRecording.state.value.metadata!!.id
        val vm=AppModel(app);val snapshot=runBlocking {Snapshot(vm.repo.current(),true)}
        val restore=StateRestorationTester(compose)
        restore.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{},openRecordingId=old,openRecordingRequest=1)}}
        compose.onNodeWithTag("outing").assertExists()
        runBlocking {app.outdoorRecording.start(com.programmesport.outing.OutdoorKind.WALK,"Nouvelle",null,null,true,true)}
        val fresh=app.outdoorRecording.state.value.metadata!!.id
        compose.waitForIdle()
        compose.onNodeWithTag("outing").assertDoesNotExist()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("outing").assertDoesNotExist()
        assertEquals(fresh,app.outdoorRecording.state.value.metadata!!.id)
        assertEquals(OutdoorRecordingPhase.RECORDING,app.outdoorRecording.state.value.phase)
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test fun rotationRestoresNavigationButNeverAStopConfirmation() {
        runBlocking {app.outdoorRecording.start(com.programmesport.outing.OutdoorKind.WALK,"À confirmer",null,null,true,true)}
        val id=app.outdoorRecording.state.value.metadata!!.id
        val vm=AppModel(app);val snapshot=runBlocking {Snapshot(vm.repo.current(),true)}
        val restore=StateRestorationTester(compose)
        restore.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{},openRecordingId=id)}}
        compose.awaitOrDump("page de sortie ouverte",20000) {compose.onAllNodesWithTag("outing").fetchSemanticsNodes().isNotEmpty()}
        // Commandes de la page de sortie (panneau compact) : Terminer ouvre « Terminer la sortie ? »,
        // confirmation « outing-command-confirm » (OutingCommandBar2027), jamais une commande partie seule.
        compose.onNodeWithTag("outing-command-FINISH").performScrollTo().performClick()
        compose.onNodeWithTag("outing-command-confirm").assertExists()
        compose.onNodeWithText("Terminer la sortie ?").assertExists()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("outing").assertExists()
        compose.onNodeWithTag("outing-command-confirm").assertDoesNotExist()
        assertEquals(OutdoorRecordingPhase.RECORDING,app.outdoorRecording.state.value.phase)
        assertEquals(id,app.outdoorRecording.state.value.metadata!!.id)
        assertNull(shadowOf(app).nextStartedService)
    }
}

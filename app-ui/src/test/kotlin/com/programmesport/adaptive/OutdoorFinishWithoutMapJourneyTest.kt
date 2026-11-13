package com.programmesport.adaptive

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.outdoor.*
import com.programmesport.outing.*
import java.time.Duration
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Real UI/command/service/journal, synthetic LocationManager delivery. MapLoadStatus is exercised
 * with its real RAM failure states; no MapView/JNI is created and no physical map failure is claimed.
 * Notification PendingIntent dispatch is checked up to the MainActivity intent, not a full Main launch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h900dp",application=RecordingTestApplication::class)
class OutdoorFinishWithoutMapJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private val runtime get()=app.outdoorRecording
    private fun await(phase:OutdoorRecordingPhase)=compose.awaitOrDump("recording $phase",20_000) {
        shadowOf(Looper.getMainLooper()).idle();runtime.state.value.phase==phase
    }
    private fun packet():Intent=requireNotNull(shadowOf(app).nextStartedService)
    private fun emit(latitude:Double,count:Int) {
        shadowOf(app.getSystemService(LocationManager::class.java)).simulateLocation(LocationManager.GPS_PROVIDER,
            Location("gps").apply {this.latitude=latitude;longitude=6.0;accuracy=5f
                time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()})
        compose.awaitOrDump("journal sample $count",20_000) {shadowOf(Looper.getMainLooper()).idle();runtime.state.value.samples==count}
    }

    @Test fun notificationOpenThenLoadingFailureOfflineAndPermissionLossStillRequireOneFreshConfirmedStop() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true);gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER,false)
        OutdoorRecordingService.command(app,OutdoorRecordingService.START,title="Synthetic no map")
        val initial=packet()
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        controller.get().onStartCommand(initial,0,1);await(OutdoorRecordingPhase.RECORDING)
        val id=runtime.state.value.metadata!!.id
        val opened=mutableListOf<String>();var loading by mutableStateOf(true);var network by mutableStateOf(true)
        val nativeBefore=NativeMapDiagnostics.created.get()
        try {
            val before=compose.repositoryFixture {app.repo.backup().entries}
            emit(45.0,1);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));emit(45.0001,2)
            val measured=compose.repositoryFixture {runtime.store.loadRecording(id)!!.samples}
            val notice=app.getSystemService(NotificationManager::class.java).activeNotifications.single{it.id==OutdoorRecordingService.NOTICE}.notification
            assertFalse(notice.actions.orEmpty().any {it.title.toString()=="Terminer"})
            notice.contentIntent.send()
            val openedIntent=requireNotNull(shadowOf(app).nextStartedActivity)
            assertEquals(OutingNotification.OPEN_ACTION,openedIntent.action)
            assertEquals(id,openedIntent.getStringExtra(OutingNotification.EXTRA_ID))
            assertNull(shadowOf(app).nextStartedService)
            MapLoadCenter.resetForTest()
            MapLoadCenter.firstPaint(false)
            compose.setContent {MaterialTheme {Column {
                val map by MapLoadCenter.state.collectAsState()
                MapLoadStatus(true,loading,!loading,map,networkAvailable=network,retry={})
                OutdoorRecordingAccess2027(runtime,null){opened+=it}
            }}}
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            assertNull(shadowOf(app).nextStartedService)
            compose.runOnIdle {MapLoadCenter.noteStatus(503);loading=false}
            compose.onNodeWithTag("map-loading-state").assertTextEquals("Le service cartographique est indisponible.")
            compose.onNodeWithTag("outing-command-confirm").assertExists()
            compose.onNodeWithTag("outing-command-cancel").performClick()
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            assertNull(shadowOf(app).nextStartedService)
            compose.runOnIdle {MapLoadCenter.network();network=false}
            compose.onNodeWithTag("map-loading-state").assertTextEquals("Hors ligne")
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
            assertFalse(OutdoorRecordingService.permitted(app))
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            val confirm=compose.onNodeWithTag("outing-command-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.runOnIdle {confirm();confirm()}
            val stop=packet()
            assertEquals(OutdoorRecordingService.STOP,stop.action)
            assertEquals(id,stop.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            assertNull("The same confirmation cannot enqueue a second STOP",shadowOf(app).nextStartedService)
            controller.get().onStartCommand(stop,0,2);await(OutdoorRecordingPhase.FINISHED)
            assertEquals(1,compose.repositoryFixture {runtime.store.readMarks(id).count{it.kind==OutingMarkKind.STOP}})
            compose.onNodeWithTag("recording-access-recap").assertIsDisplayed()
            compose.onNodeWithTag("recording-access-recap-open").performClick()
            assertEquals(listOf(id),opened)
            assertEquals(measured,compose.repositoryFixture {runtime.store.loadRecording(id)!!.samples})
            assertEquals(listOf(id),compose.repositoryFixture {runtime.store.ids()})
            assertEquals(before,compose.repositoryFixture {app.repo.backup().entries})
            assertEquals(nativeBefore,NativeMapDiagnostics.created.get())
        } finally {
            MapLoadCenter.resetForTest()
            controller.destroy()
            compose.awaitOrDump("service detached",20_000) {shadowOf(Looper.getMainLooper()).idle();!runtime.serviceAttached}
        }
    }

    @Test fun realCommandAuthorityIsStableAcrossAcceptedGpsButAQuestionDoesNotSurviveRotation() {
        compose.repositoryFixture {runtime.start(OutdoorKind.RUN,"Synthetic authority",null,null,true,true)}
        val id=runtime.state.value.metadata!!.id
        val restore=StateRestorationTester(compose)
        var exposed:((OutingCommand2027)->Unit)?=null
        try {
            restore.setContent {MaterialTheme {
                val command=rememberOutingCommand(runtime,{},{error(it)})
                SideEffect {exposed=command}
                OutingCommandBar2027(OutdoorRecordingPhase2027.RECORDING,command,commandAuthority=command)
            }}
            compose.waitForIdle();val first=requireNotNull(exposed)
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            compose.repositoryFixture {runtime.accept(45.0,6.0,app.recordingNow(),5.0,null)}
            compose.waitForIdle()
            assertSame(first,exposed)
            compose.onNodeWithTag("outing-command-confirm").assertExists()
            val old=compose.onNodeWithTag("outing-command-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            restore.emulateSavedInstanceStateRestore()
            compose.runOnIdle {old()}
            compose.onNodeWithTag("outing-command-confirm").assertDoesNotExist()
            assertNull(shadowOf(app).nextStartedService)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            compose.onNodeWithTag("outing-command-confirm").performClick()
            val stop=packet()
            assertEquals(OutdoorRecordingService.STOP,stop.action)
            assertEquals(id,stop.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            assertEquals(1,compose.repositoryFixture {runtime.store.loadRecording(id)!!.samples.size})
        } finally {
            // Fixture cleanup only: this case stops at the real Android service packet.
            if(runtime.state.value.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED))
                compose.repositoryFixture {runtime.finish()}
        }
    }
}

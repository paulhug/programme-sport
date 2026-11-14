package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** Actual UI -> confirmed command -> foreground service -> runtime/journal, with NO map surface. Not an AVD verdict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h900dp",application=RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorRecordingAccessJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private val runtime get()=app.outdoorRecording
    private fun await(phase:OutdoorRecordingPhase)=compose.awaitOrDump("real recording phase $phase",20_000) {
        shadowOf(Looper.getMainLooper()).idle();runtime.state.value.phase==phase
    }
    private fun packet()=requireNotNull(shadowOf(app).nextStartedService)
    private fun start(title:String):ServiceController<OutdoorRecordingService> {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true);gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER,false)
        OutdoorRecordingService.command(app,OutdoorRecordingService.START,title=title)
        val intent=packet()
        return Robolectric.buildService(OutdoorRecordingService::class.java).create().also {it.get().onStartCommand(intent,0,1);await(OutdoorRecordingPhase.RECORDING)}
    }
    private fun emit(latitude:Double,expected:Int) {
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.simulateLocation(LocationManager.GPS_PROVIDER,Location("gps").apply {
            this.latitude=latitude;longitude=6.0;accuracy=5f
            time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()
        })
        compose.awaitOrDump("real provider sample $expected",20_000) {shadowOf(Looper.getMainLooper()).idle();runtime.state.value.samples==expected}
    }
    private fun detach(controller:ServiceController<OutdoorRecordingService>) {
        controller.destroy()
        compose.awaitOrDump("service owner detaches",20_000) {shadowOf(Looper.getMainLooper()).idle();!runtime.serviceAttached}
    }

    @Test fun mapAbsentPauseResumeCancellationConfirmedFinishAndRestorationReachTheExactMeasuredRecap() {
        val controller=start("SYNTHETIC map absent")
        val restore=StateRestorationTester(compose)
        val opened=mutableListOf<String>()
        val nativeBefore=NativeMapDiagnostics.created.get()
        try {
            val before=compose.repositoryFixture {app.repo.backup().entries}
            val id=runtime.state.value.metadata!!.id
            restore.setContent {MaterialTheme {OutdoorRecordingAccess2027(runtime,null){opened+=it}}}
            emit(45.0,1)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));emit(45.0001,2)
            compose.onNodeWithTag("outing-command-PAUSE").performScrollTo().assertIsDisplayed().performClick()
            val pause=packet()
            assertEquals(id,pause.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            controller.get().onStartCommand(pause,0,2);await(OutdoorRecordingPhase.PAUSED)
            compose.onNodeWithTag("outing-command-RESUME").performClick()
            compose.onNodeWithTag("outing-command-cancel").performClick()
            assertNull(shadowOf(app).nextStartedService)
            assertEquals(OutdoorRecordingPhase.PAUSED,runtime.state.value.phase)
            compose.onNodeWithTag("outing-command-RESUME").performClick()
            compose.onNodeWithTag("outing-command-confirm").performClick()
            val resume=packet()
            assertEquals(id,resume.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            controller.get().onStartCommand(resume,0,3);await(OutdoorRecordingPhase.RECORDING)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));emit(45.0002,3)
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            assertNull(shadowOf(app).nextStartedService)
            compose.onNodeWithTag("outing-command-cancel").performClick()
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            assertNull(shadowOf(app).nextStartedService)
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            compose.onNodeWithTag("outing-command-confirm").performClick()
            val stop=packet()
            assertEquals(OutdoorRecordingService.STOP,stop.action)
            assertEquals(id,stop.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            // A confirmed command belongs to its service packet; the recap/navigation receipt may rotate.
            restore.emulateSavedInstanceStateRestore()
            controller.get().onStartCommand(stop,0,4);await(OutdoorRecordingPhase.FINISHED)
            compose.onNodeWithTag("recording-access-recap").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("recording-access-recap-open").performClick()
            assertEquals(listOf(id),opened)
            assertEquals(3,compose.repositoryFixture {runtime.store.loadRecording(id)!!.samples.size})
            assertEquals(before,compose.repositoryFixture {app.repo.backup().entries})
            assertEquals(nativeBefore,NativeMapDiagnostics.created.get())
        } finally {detach(controller)}
    }

    @Test fun oldConfirmationAndCancellationCannotFinishOrDismissAnotherOutingAndRotationRequiresFreshAuthority() {
        var controller:ServiceController<OutdoorRecordingService>?=start("SYNTHETIC A")
        val restore=StateRestorationTester(compose)
        try {
            restore.setContent {MaterialTheme {OutdoorRecordingPanel(runtime,null,{})}}
            val first=runtime.state.value.metadata!!.id
            compose.onNodeWithTag("recording-stop").performScrollTo().performClick()
            val oldFinish=compose.onNodeWithTag("recording-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            val oldCancel=compose.onNodeWithTag("outing-command-cancel").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.onNodeWithTag("outing-command-cancel").performClick()
            compose.onNodeWithTag("recording-stop").performScrollTo().performClick()
            compose.runOnIdle {oldCancel();oldFinish()}
            compose.onNodeWithTag("recording-confirm").assertExists()
            assertNull(shadowOf(app).nextStartedService)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            OutdoorRecordingService.command(app,OutdoorRecordingService.STOP)
            controller!!.get().onStartCommand(packet(),0,2);await(OutdoorRecordingPhase.FINISHED)
            detach(controller!!);controller=null
            controller=start("SYNTHETIC B")
            val second=runtime.state.value.metadata!!.id
            assertNotEquals(first,second)
            compose.waitForIdle()
            compose.onNodeWithTag("recording-stop").performScrollTo().performClick()
            compose.runOnIdle {oldCancel();oldFinish()}
            compose.onNodeWithTag("recording-confirm").assertExists()
            assertNull(shadowOf(app).nextStartedService)
            assertEquals(second,runtime.state.value.metadata!!.id)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            val preRotationFinish=compose.onNodeWithTag("recording-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            restore.emulateSavedInstanceStateRestore()
            compose.runOnIdle {preRotationFinish()}
            compose.onNodeWithTag("recording-confirm").assertDoesNotExist()
            assertNull(shadowOf(app).nextStartedService)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            compose.onNodeWithTag("recording-stop").performScrollTo().performClick()
            compose.onNodeWithTag("recording-confirm").performClick()
            val finalPacket=packet()
            assertEquals(second,finalPacket.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            controller!!.get().onStartCommand(finalPacket,0,3);await(OutdoorRecordingPhase.FINISHED)
            compose.onNodeWithTag("recording-after").performScrollTo().assertIsDisplayed()
            assertEquals(setOf(first,second),compose.repositoryFixture {runtime.store.ids().toSet()})
        } finally {controller?.let(::detach)}
    }
}

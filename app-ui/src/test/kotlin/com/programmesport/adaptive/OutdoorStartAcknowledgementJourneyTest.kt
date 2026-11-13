package com.programmesport.adaptive

import android.Manifest
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.OutdoorLocationStatus
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Production confirmation, command Intent, runtime admission and receipt effect, with synthetic GPS. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=RecordingTestApplication::class)
class OutdoorStartAcknowledgementJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()

    @Test fun warningAndInterruptionConflatedBeforeCollectionKeepTheConfirmedCallbackAndExactRecording() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS)
        val runtime=app.outdoorRecording
        var version by mutableIntStateOf(1)
        val opened=mutableListOf<Pair<Int,OutdoorRecordingCommandTarget>>()
        compose.setContent {
            val capturedVersion=version
            MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {
                OutdoorRecordingPanel(runtime,null,{},onRecordStarted={opened+=capturedVersion to it})
            }}
        }
        compose.onNodeWithTag("recording-start").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-kind-walk").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-record").performScrollTo().performClick()
        val intent=requireNotNull(shadowOf(app).nextStartedService)
        val requestId=requireNotNull(intent.getStringExtra(OutdoorRecordingService.START_REQUEST))
        val ticket=requireNotNull(intent.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
        assertTrue(opened.isEmpty())
        compose.runOnIdle {version=2}
        compose.waitForIdle()
        compose.runOnIdle {runBlocking {
            val work=OutdoorRecordingWorkScope(ticket,null)
            assertTrue(runtime.attachService("owner",ticket,null,requestId))
            assertTrue(runtime.startFromService("owner",work,OutdoorKind.WALK,"Synthetic A",null,null,true,true,requestId))
            val acquisition=runtime.beginAcquisition("owner",ticket,work.recordingId!!,1_000,true)!!
            runtime.sourceStatus(acquisition,OutdoorLocationStatus.STALE,"Signal GPS en attente")
            assertTrue(runtime.interruptFromService("owner",work,"Signal GPS interrompu"))
        }}
        compose.waitForIdle()
        compose.waitUntil(10_000) {opened.size==1}
        assertEquals(1,opened.single().first)
        assertEquals(ticket,opened.single().second.ticket)
        assertEquals(runtime.state.value.metadata!!.id,opened.single().second.recordingId)
        assertEquals(OutdoorRecordingPhase.INTERRUPTED,runtime.state.value.phase)
        assertEquals(0,runtime.state.value.samples)
        compose.runOnIdle {runtime.failure("Toujours en attente GPS")}
        compose.waitForIdle()
        assertEquals(1,opened.size)
    }
}

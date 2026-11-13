package com.programmesport.adaptive

import android.Manifest
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Real start/consent surface and Android service-command packet; no service/provider is started. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=RecordingTestApplication::class)
class OutdoorStartPreparationJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private fun route(origin:GeoPoint=GeoPoint(45.0,6.0),distance:Double=1000.0)=RunningRoute("same-id","Synthetic selected route",origin,
        listOf(origin,origin.copy(lat=origin.lat+.01)),distance,null,null,mode=RunMode.EASY,computedAt=0,travel=TravelMode.WALK)
    private fun openAndSelectWalk() {
        compose.onNodeWithTag("recording-start").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-kind-walk").performScrollTo().performClick()
    }
    @Test fun aSameIdRouteChangedDuringConsentCannotStartFromTheOldConfirmation() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        var selected by mutableStateOf(route())
        var privateCalls=0
        compose.setContent {MaterialTheme {OutdoorRecordingPanel(app.outdoorRecording,selected,{privateCalls++})}}
        openAndSelectWalk()
        val oldConfirm=compose.onNodeWithTag("outing-start-record").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnIdle {selected=route(GeoPoint(46.0,7.0),2000.0)}
        compose.runOnIdle {oldConfirm()}
        assertNull(shadowOf(app).nextStartedService)
        assertEquals(0,privateCalls)
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
        assertEquals(OutdoorRecordingPhase.EMPTY,app.outdoorRecording.state.value.phase)
    }
    @Test fun aRejectedAssistantPreparationDoesNotRequestLocationOrStartAndAFreshChoiceRequiresFreshConsent() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        var allowed by mutableStateOf(true)
        var selected by mutableStateOf(route())
        var privateCalls=0
        compose.setContent {MaterialTheme {OutdoorRecordingPanel(app.outdoorRecording,selected,{privateCalls++},canStart={allowed})}}
        openAndSelectWalk()
        val stale=compose.onNodeWithTag("outing-start-record").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnIdle {allowed=false}
        compose.runOnIdle {stale()}
        assertNull(shadowOf(app).nextStartedService)
        assertEquals(0,privateCalls)
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
        compose.runOnIdle {selected=route(GeoPoint(46.0,7.0),2000.0);allowed=true}
        // A fresh, explicit record gesture is needed; admitting the source alone does not start it.
        assertNull(shadowOf(app).nextStartedService)
        openAndSelectWalk()
        compose.onNodeWithTag("outing-start-record").performScrollTo().performClick()
        val actual=requireNotNull(shadowOf(app).nextStartedService)
        assertEquals(OutdoorRecordingService.START,actual.action)
        assertEquals(selected.id,actual.getStringExtra("routeId"))
        assertEquals(2000.0,actual.getDoubleExtra("plannedM",-1.0),0.0)
        assertEquals(1,privateCalls)
        assertTrue(app.outdoorRecording.store.ids().isEmpty()) // only Android's packet has been requested
    }
}

package com.programmesport.adaptive

import android.Manifest
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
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

/** Le composant Claude pilote les vraies commandes ; aucun faux échantillon GPS n'est créé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1400dp",application=RecordingTestApplication::class)
class OutdoorStartHostJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private fun open(route:RunningRoute?=null,onFollow:(()->Unit)?=null) {
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
            OutdoorRecordingPanel(app.outdoorRecording,route,{},onFollowOnly=onFollow)
        } } }
        compose.onNodeWithTag("recording-start").performScrollTo().performClick()
    }
    private fun permissions() { shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS) }
    private fun route():RunningRoute {
        val a=GeoPoint(45.0,6.0)
        return RunningRoute("SYNTHETIC-start","SYNTHETIC parcours",a,listOf(a,a.copy(lat=45.01)),1110.0,null,null,
            mode=RunMode.EASY,computedAt=1,travel=TravelMode.WALK)
    }
    @Test fun freeDepartureRequiresAVisibleKindAndCancellationWritesNothing() {
        open()
        compose.onNodeWithTag("outing-start-record").assertIsNotEnabled()
        compose.onNodeWithTag("outing-start-follow").assertDoesNotExist()
        compose.onNodeWithTag("outing-start-kind-run").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-record").assertIsEnabled()
        compose.onNodeWithTag("outing-start-cancel").performScrollTo().performClick()
        assertNull(shadowOf(app).nextStartedService)
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
    }
    @Test fun declaredKindAndPreparedIdentityAreExactlyThoseSentToTheService() {
        permissions();val route=route();open(route)
        compose.onNodeWithTag("outing-start-kind-walk").assertIsSelected()
        compose.onNodeWithTag("outing-start-kind-hike").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-record").performScrollTo().performClick()
        val command=requireNotNull(shadowOf(app).nextStartedService)
        assertEquals(OutdoorRecordingService.START,command.action)
        assertEquals("HIKE",command.getStringExtra("kind"))
        assertEquals(route.id,command.getStringExtra("routeId"))
        assertEquals(route.distanceM,command.getDoubleExtra("plannedM",-1.0),0.0)
        assertTrue(command.getBooleanExtra("consent",false))
        assertTrue(app.outdoorRecording.store.ids().isEmpty()) // Intent n'est pas une sortie réalisée.
    }
    @Test fun followingIsVoluntaryAndNeverStartsARecordingService() {
        var followed=0
        open(route()) { followed++ }
        assertEquals(0,followed)
        compose.onNodeWithTag("outing-start-follow").performScrollTo().performClick()
        assertEquals(1,followed)
        assertNull(shadowOf(app).nextStartedService)
        assertEquals(OutdoorRecordingPhase.EMPTY,app.outdoorRecording.state.value.phase)
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
    }
}

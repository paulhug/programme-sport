package com.programmesport.adaptive

import android.view.WindowManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Opt-in/local window contract with synthetic SDK events, not a native MapView/GPU test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorRenderDiagnosticJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun noFixStillAllowsRendererMeasurementAndClosingErasesTheSession() {
        val probe=OutdoorPositionProbe()
        var clock=100_000_000_000L
        val acquisition=OutdoorLocationAcquisitionProbe({clock}) {
            OutdoorAcquisitionContext(listOf("SYNTHETIC-private-provider-name"),OutdoorLocationPermission.NONE,null)
        }
        probe.renderer.attach();probe.renderer.requested(1);probe.renderer.ready(1)
        val state=OutdoorLocationState(OutdoorLocationStatus.INACTIVE,OutdoorLocationPermission.NONE)
        compose.setContent {MaterialTheme {
            var open by remember {mutableStateOf(false)}
            Button({open=true},Modifier.testTag("open-diagnostic")) {Text("Diagnostic")}
            if(open)OutdoorPositionDiagnostic(state,null,probe,acquisition) {open=false}
        }}
        assertNull(probe.renderer.snapshot(0,NativeTileDiagnostics.snapshot()))
        assertNull(acquisition.snapshot())
        compose.onNodeWithTag("open-diagnostic").performClick()
        compose.runOnIdle {
            probe.renderer.frame(false,android.os.SystemClock.elapsedRealtimeNanos());probe.renderer.frame(true,android.os.SystemClock.elapsedRealtimeNanos())
            clock+=500_000_000L;acquisition.observation(true)
        }
        compose.onNodeWithTag("outdoor-position-measure").performScrollTo().performClick()
        compose.onNodeWithText("Pas de position Android récente utilisable. Aucune mesure inventée.").assertExists()
        compose.onNodeWithText("2 images signalées",substring=true).assertExists()
        compose.onNodeWithText("1 mesures retenues",substring=true).assertExists()
        compose.onNodeWithText("après 500 ms",substring=true).assertExists()
        compose.onNodeWithText("fournisseurs enregistrés OTHER",substring=true).assertExists()
        compose.onNodeWithText("SYNTHETIC-private-provider-name",substring=true).assertDoesNotExist()
        compose.runOnIdle {
            val window=org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!
            assertTrue(window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
        }
        compose.onNodeWithText("Fermer et effacer la mesure").performScrollTo().performClick()
        assertNull(probe.renderer.snapshot(0,NativeTileDiagnostics.snapshot()))
        assertNull(acquisition.snapshot())
        compose.onNodeWithTag("open-diagnostic").performClick()
        compose.onNodeWithTag("outdoor-position-measure").performScrollTo().performClick()
        compose.onNodeWithText("0 images signalées",substring=true).assertExists()
        compose.onNodeWithText("0 mesures retenues",substring=true).assertExists()
    }
}

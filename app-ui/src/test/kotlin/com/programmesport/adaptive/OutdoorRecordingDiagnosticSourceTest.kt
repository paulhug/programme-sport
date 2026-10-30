package com.programmesport.adaptive

import android.location.LocationManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorRecordingDiagnosticSourceTest {
    @get:Rule val compose=createComposeRule()
    @Test fun recordingFixNeverBorrowsTheStoppedConsultationControllersTimings() {
        val acquisition=OutdoorLocationAcquisitionProbe({100_000_000_000L}) {
            OutdoorAcquisitionContext(listOf(LocationManager.GPS_PROVIDER),OutdoorLocationPermission.PRECISE,90_000_000_000L)
        }
        var sourceProbe by mutableStateOf<OutdoorLocationAcquisitionProbe?>(acquisition)
        val probe=OutdoorPositionProbe()
        val state=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,OutdoorLocationPermission.PRECISE,
            OutdoorLocationFix(GeoPoint(45.0,6.0),4.0,android.os.SystemClock.elapsedRealtimeNanos()))
        compose.setContent {MaterialTheme {OutdoorPositionDiagnostic(state,null,probe,sourceProbe) {}}}
        compose.runOnIdle {acquisition.observation(true,OutdoorFixSelectionReason.ACCEPTED,4)}
        compose.onNodeWithTag("outdoor-position-measure").performScrollTo().performClick()
        compose.onNodeWithText("Observation volontaire :",substring=true).assertExists()
        compose.runOnIdle {sourceProbe=null}
        compose.onNodeWithText("Observation volontaire :",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Coordonnées Android acceptées :",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Délais d’acquisition indisponibles pour cette source de position. Aucun temps n’est inféré du fix affiché.")
            .performScrollTo().assertIsDisplayed()
    }
}

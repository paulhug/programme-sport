package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** RV-06 sur appareil : le diagnostic technique reste derrière le mode développeur. */
@RunWith(AndroidJUnit4::class)
class OutdoorPositionDiagnosticInstrumentedTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theDiagnosticStaysHiddenUntilDeveloperModeIsOn() {
        var diagnostics by mutableStateOf(false)
        var located by mutableStateOf(true)
        val point = GeoPoint(44.61, 6.79)
        compose.setContent {
            MaterialTheme {
                Page("Diagnostic") {
                    NativeRouteMap(
                        point, null, null, false,
                        location = OutdoorLocationState(
                            OutdoorLocationStatus.ACTIVE,
                            OutdoorLocationPermission.PRECISE,
                            OutdoorLocationFix(point, 12.0, 1_000_000_000L),
                        ),
                        locationEnabled = located,
                        diagnosticsEnabled = diagnostics,
                    )
                }
            }
        }
        compose.onNodeWithTag("outdoor-position-diagnostic").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-recenter").performScrollTo().assertExists()
        compose.runOnIdle { diagnostics = true }
        compose.onNodeWithTag("outdoor-position-diagnostic").performScrollTo().assertExists()
        compose.runOnIdle { diagnostics = false }
        compose.onNodeWithTag("outdoor-position-diagnostic").assertDoesNotExist()
        compose.runOnIdle { diagnostics = true; located = false }
        compose.onNodeWithTag("outdoor-position-diagnostic").assertDoesNotExist()
    }
}

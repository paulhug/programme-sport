package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import com.programmesport.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** RV-06 : le diagnostic technique ne sort pas du mode développeur. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorPositionDiagnosticGateTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theDiagnosticStaysHiddenUntilDeveloperModeIsOn() {
        var diagnostics by mutableStateOf(false)
        var located by mutableStateOf(true)
        val point = GeoPoint(44.61, 6.79)
        compose.setContent {
            MaterialTheme {
                Page("SYNTHETIC diagnostic") {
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
        val diagnostic = compose.onNodeWithTag("outdoor-position-diagnostic").performScrollTo()
        diagnostic.assertExists()
        val bounds = diagnostic.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom.value - bounds.top.value >= 48f)
        compose.runOnIdle { diagnostics = false }
        compose.onNodeWithTag("outdoor-position-diagnostic").assertDoesNotExist()
        compose.runOnIdle { diagnostics = true; located = false }
        compose.onNodeWithTag("outdoor-position-diagnostic").assertDoesNotExist()
    }
}

package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class, qualifiers = "fr-rFR-w411dp-h1600dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActiveDurationUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun realJournalDetailsSeparateMeasuredEffortFromElapsedTimeAndDenyContinuity() {
        val activity = Activity("synthetic", "run", 1_800_000_000_000L, "UTC", duration = 1800,
            activeDuration = 300, effortContinuity = EffortContinuity.PAUSES_DECLARED, sources = emptyList())
        compose.setContent { MaterialTheme { ActivityRecordDetails(activity, dismiss = {}) } }
        compose.onNodeWithText("Temps écoulé · pauses comprises").assertExists()
        compose.onNodeWithText("Durée active mesurée").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("activity-record-active-duration").assertExists()
        compose.onNodeWithText(ActiveDuration.verdict(activity).reason).assertExists()
        compose.onNodeWithText("Effort continu attesté", substring = true).assertDoesNotExist()
    }
    @Test fun actualMapDetailsKeepUnknownNatureExplicitWithoutInventedAltitude() {
        val route = RunningRoute(id = "synthetic", name = "Fixture", origin = GeoPoint(45.0,6.0),
            points = listOf(GeoPoint(45.0,6.0),GeoPoint(45.001,6.001)), distanceM = 136.0,
            requestedDistanceM = null, durationEstimateSeconds = null, mode = RunMode.TRAIL,
            computedAt = 1000, source = "Fixture synthétique")
        compose.setContent { MaterialTheme { RouteTerrainDetails(route) } }
        compose.onNodeWithTag("route-ground-reading").assertExists()
        RouteNetworkRank.read(route).linesFr.forEach { compose.onNodeWithText(it).assertExists() }
    }
}

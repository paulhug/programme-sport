package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.outdoor.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real outing component and actual matching engine, synthetic fixes; no MapLibre/GPS hardware proof. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorPositionHonesty2027Test {
    @get:Rule val compose = createComposeRule()

    private fun open(gap: Boolean) {
        val a = GeoPoint(45.0, 6.0)
        val first = listOf(a, a.copy(lat = 45.01))
        val parts = if (gap) listOf(first, first.map { it.copy(lat = it.lat + 1.0) }) else listOf(first)
        val route = RunningRoute("synthetic-position", "Parcours synthétique", a, parts.flatten(),
            parts.sumOf { it.zipWithNext { x, y -> RouteMath.distance(x, y) }.sum() }, null, null, mode = RunMode.EASY, computedAt = 1L, segments = parts)
        val fix = OutdoorLocationFix(a.copy(lat = 45.006), 3.0, 1_000_000_000L)
        val progress = OutdoorProgress.calculate(route, fix, 1_000_000_001L, OutdoorLocationPermission.PRECISE)
        assertTrue(progress.reliable)
        val scene = OutdoorOuting.scene(OutdoorInputs(route, tracking = true,
            location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE, fix), progress = progress))
        compose.setContent { MaterialTheme { OutdoorOuting2027(scene, {}, {}, map = { Box(it) }) } }
    }

    @Test fun firstFixShowsLocationWithoutClaimingAnAlreadyRecordedDistance() {
        open(false)
        compose.onNodeWithText("Sur le tracé").performScrollTo().assertExists()
        compose.onNodeWithTag("outing-detail").performScrollTo().assertTextContains("distance parcourue non mesurée", substring = true)
        compose.onNodeWithTag("outing-progress").assertContentDescriptionEquals("Position dans le tracé")
        compose.onAllNodesWithText("Fait").assertCountEquals(0)
    }

    @Test fun disconnectedRemainderIsUnknownInTheRealOutingComponent() {
        open(true)
        compose.onNodeWithTag("outing-headline").assertTextContains("distance restante inconnue", substring = true)
        compose.onAllNodesWithText("Reste 0 m").assertCountEquals(0)
        compose.onNodeWithTag("outing-detail").assertTextContains("distance parcourue non mesurée", substring = true)
    }
}

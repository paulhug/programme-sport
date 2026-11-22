package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.Settings
import com.programmesport.experience.outdoor.OutdoorGuidanceSession
import com.programmesport.outing.OutdoorKind
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The live map bands consume the real runtime; no fabricated scene or GPS provider. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorGuidanceLive2027Test {
    @get:Rule val compose = createComposeRule()

    @Test fun restartingAndSwitchingToAHomonymousRouteWaitForTheirOwnFix() {
        val folder = Files.createTempDirectory("SYNTHETIC-live-guidance").toFile()
        val runtime = OutdoorGuidanceRuntime(folder)
        val route = RunningRoute("first", "Parcours synthétique", GeoPoint(45.0, 6.0),
            listOf(GeoPoint(45.0, 6.0), GeoPoint(45.0054, 6.0), GeoPoint(45.0054, 6.00762)),
            1200.0, null, null, mode = RunMode.EASY, computedAt = 1)
        val settings = mutableStateOf(Settings())
        fun progress() = compose.onNodeWithTag("guidance-progress").fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo].current
        fun waiting() {
            compose.onNodeWithTag("guidance-line").assertTextEquals(OutdoorGuidanceSession.WAITING_FR)
            assertEquals("No progress from the preceding guidance may survive", 0f, progress())
            compose.onNodeWithTag("guidance-distance").assertDoesNotExist()
        }
        fun moveAlong(selected: RunningRoute) {
            val at = System.currentTimeMillis()
            repeat(31) { index ->
                runtime.onFix(selected.origin.lat + index * 0.00006, selected.origin.lon,
                    at - (30 - index) * 5_000L, 5.0)
            }
        }
        try {
            assertTrue(runtime.open(route, OutdoorKind.WALK))
            moveAlong(route)
            compose.setContent {
                MaterialTheme {
                    OutdoorGuidanceMap2027(runtime, settings.value, false, { prefs ->
                        settings.value = settings.value.copy(guidanceVoice = prefs.voice,
                            guidanceVibration = prefs.vibration, guidanceTurns = prefs.turns,
                            guidanceWaypoints = prefs.waypoints)
                    }, Modifier.fillMaxSize()) { mapModifier -> Box(mapModifier) }
                }
            }
            compose.waitForIdle()
            assertTrue("The first real runtime has advanced", progress() > 0f)

            // Both transitions occur in one frame: Compose must not depend on
            // observing the intermediate inactive state to discard the old scene.
            compose.runOnIdle { runtime.close(); assertTrue(runtime.open(route, OutdoorKind.WALK)) }
            compose.waitForIdle()
            assertNull(runtime.state.value.update)
            waiting()

            compose.runOnIdle { moveAlong(route) }
            compose.waitForIdle()
            assertTrue(progress() > 0f)
            val homonym = route.copy(id = "second", origin = GeoPoint(46.0, 7.0),
                points = route.points.map { GeoPoint(it.lat + 1.0, it.lon + 1.0) })
            compose.runOnIdle { runtime.close(); assertTrue(runtime.open(homonym, OutdoorKind.WALK)) }
            compose.waitForIdle()
            waiting()

            compose.onNodeWithTag("guidance-voice").performClick()
            compose.waitForIdle()
            assertFalse(settings.value.guidanceVoice)
            compose.onNodeWithTag("guidance-voice").assertIsOff()
            compose.runOnIdle { moveAlong(homonym); runtime.pauseGuidance() }
            compose.waitForIdle()
            compose.onNodeWithTag("guidance-resume").performClick()
            compose.waitForIdle()
            assertFalse(runtime.state.value.pausedByUser)
            assertTrue(runtime.state.value.active)
            assertEquals(homonym.name, runtime.state.value.routeName)
        } finally {
            runtime.close()
            folder.deleteRecursively()
        }
    }
}

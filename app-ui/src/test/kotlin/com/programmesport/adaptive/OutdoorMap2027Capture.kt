package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/*
 * Captures de revue d'Outdoor v2 (L-CL-22) sur la carte SYNTHÉTIQUE du banc :
 *   CAPTURES_DIR=/chemin ./gradlew :app-ui:testDebugUnitTest --tests '*OutdoorMap2027Capture*'
 * Robolectric, pas un téléphone ; aucune tuile, aucune position réelle.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w900dp-h1000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorMap2027Capture {
    @get:Rule val compose = createComposeRule()

    private data class Shot(val name: String, val size: DpSize, val scale: Float, val dark: Boolean, val state: OutdoorDemoState)

    @Test fun captures() {
        val dir = System.getenv("CAPTURES_DIR")
        assumeTrue("CAPTURES_DIR absent", dir != null)
        val shots = listOf(
            Shot("outdoor2-arrivee-411", DpSize(411.dp, 891.dp), 1f, false, OutdoorDemoState(bearing = 28f)),
            Shot("outdoor2-arrivee-411-sombre", DpSize(411.dp, 891.dp), 1f, true, OutdoorDemoState(bearing = 28f)),
            Shot("outdoor2-gps-faible-avis-411", DpSize(411.dp, 891.dp), 1f, false, OutdoorDemoState(gps = OutdoorGps2027(OutdoorGps2027.Kind.FIX, 140), notice = true)),
            Shot("outdoor2-tracer-411", DpSize(411.dp, 891.dp), 1f, false, OutdoorDemoState(panel = OutdoorDemoPanel.PLAN)),
            Shot("outdoor2-parcours-411", DpSize(411.dp, 891.dp), 1f, false, OutdoorDemoState(panel = OutdoorDemoPanel.ROUTE_PEEK)),
            Shot("outdoor2-arrivee-320-200", DpSize(320.dp, 640.dp), 2f, false, OutdoorDemoState(bearing = 28f)),
            Shot("outdoor2-tracer-320-200", DpSize(320.dp, 640.dp), 2f, false, OutdoorDemoState(panel = OutdoorDemoPanel.PLAN, bearing = 15f)),
            Shot("outdoor2-paysage-800x360", DpSize(800.dp, 360.dp), 1f, false, OutdoorDemoState(panel = OutdoorDemoPanel.PLAN, bearing = 15f)),
        )
        var current by mutableStateOf(shots.first())
        compose.setContent {
            val d = LocalDensity.current
            val s = current
            CompositionLocalProvider(LocalDensity provides Density(d.density, s.scale)) {
                MaterialTheme(colorScheme = sportColors(s.dark), typography = SportTypography, shapes = SportShapes) {
                    Box(Modifier.size(s.size).testTag("shot")) { key(s) { OutdoorMap2027DemoScreen(s.state) } }
                }
            }
        }
        shots.forEach { s ->
            compose.runOnIdle { current = s }
            compose.waitForIdle()
            repeat(5) { compose.mainClock.advanceTimeByFrame() }
            val b = compose.onNodeWithTag("shot").captureToImage().asAndroidBitmap()
            File(dir!!).mkdirs()
            File(dir, "${s.name}.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}

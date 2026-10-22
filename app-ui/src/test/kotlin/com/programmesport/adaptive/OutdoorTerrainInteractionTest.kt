package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.programmesport.EncryptedOutingPersistence
import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.experience.outdoor.OfflineHint
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import com.programmesport.experience.outdoor.Terrain2027
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Gestes remplacés par des boutons, et borne de projection. Pas un téléphone, pas un GPU. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 2f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorTerrainInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun buttonsMoveTheViewAndKeepTheRouteAndTheSelectionAcrossModes() {
        val root = Files.createTempDirectory("terrain-ui").toFile()
        val store = store(root)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                OutdoorUniverseHost(listOf(route("jour-1", 8, 900.0, 30.0)), emptyList(), emptyList(), { OfflineHint.ABSENT }, emptyList(), store, {}, {}, {})
            }
        }
        openTerrain("Col")
        val plan = described("ou-plan-canvas")
        assertTrue(plan.contains("2D") || plan.contains("points reçus"))
        compose.onNodeWithTag("ou-show-3d").performScrollTo().performClick()
        compose.onNodeWithTag("ou-terrain-sources").performScrollTo().performClick()
        val explanation = textOf("ou-terrain-explanation")
        assertEquals(explanation, described("ou-terrain-canvas"))
        assertEquals("Orientation 32 degrés", textOf("ou-yaw"))
        assertEquals("Orientation 32 degrés", described("ou-yaw"))
        assertEquals("Inclinaison 58 degrés", textOf("ou-pitch"))
        assertEquals("Inclinaison 58 degrés", described("ou-pitch"))
        assertEquals("Zoom 100 pour cent", textOf("ou-zoom"))
        assertEquals("Déplacement horizontal 0", textOf("ou-pan-x"))
        assertEquals("Tourner à droite", described("ou-yaw-right"))
        assertEquals("Incliner", described("ou-tilt-up"))
        assertEquals("Zoomer", described("ou-zoom-in"))
        assertEquals("Déplacer à gauche", described("ou-pan-left"))
        compose.onNodeWithTag("ou-yaw-right").performScrollTo().performClick()
        compose.onNodeWithTag("ou-tilt-up").performScrollTo().performClick()
        compose.onNodeWithTag("ou-zoom-in").performScrollTo().performClick()
        compose.onNodeWithTag("ou-pan-left").performScrollTo().performClick()
        assertEquals("Orientation 47 degrés", textOf("ou-yaw"))
        assertEquals("Inclinaison 66 degrés", textOf("ou-pitch"))
        assertEquals("Zoom 125 pour cent", textOf("ou-zoom"))
        assertEquals("Déplacement horizontal -20", textOf("ou-pan-x"))
        compose.onAllNodesWithText("Montée", substring = true)[0].performScrollTo().performClick()
        val marker = textOf("ou-marker")
        assertTrue(marker.startsWith("Repère "))
        assertFalse(marker.contains("aucun"))
        val dayId = store.index().expeditions.single().days.single().id
        compose.onNodeWithTag("ou-part-$dayId").assertExists()
        compose.onNodeWithTag("ou-show-2d").performScrollTo().performClick()
        compose.onNodeWithTag("ou-view-mode").assertTextEquals("Vue en plan")
        compose.onNodeWithTag("ou-plan-canvas").assertExists()
        assertEquals(marker, textOf("ou-marker"))
        compose.onNodeWithTag("ou-part-$dayId").assertExists()
        compose.onNodeWithTag("ou-show-3d").performScrollTo().performClick()
        compose.onNodeWithTag("ou-view-mode").assertTextEquals("Vue en relief")
        assertEquals(marker, textOf("ou-marker"))
        assertEquals("jour-1", store.index().expeditions.single().days.single().routeId)
    }

    @Test fun aLargeRouteKeepsTheMeshWhenTheCameraOrTheSelectionChanges() {
        val root = Files.createTempDirectory("terrain-large").toFile()
        val store = store(root)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                OutdoorUniverseHost(listOf(route("long", 480, 400.0, 0.4)), emptyList(), emptyList(), { OfflineHint.ABSENT }, emptyList(), store, {}, {}, {})
            }
        }
        openTerrain("Longue")
        compose.onNodeWithTag("ou-show-3d").performScrollTo().performClick()
        compose.onNodeWithTag("ou-terrain-canvas").assertExists()
        compose.waitForIdle()
        Terrain2027.resetCallCounts()
        compose.onNodeWithTag("ou-yaw-right").performScrollTo().performClick()
        compose.onNodeWithTag("ou-tilt-up").performScrollTo().performClick()
        compose.onNodeWithTag("ou-zoom-in").performScrollTo().performClick()
        compose.onNodeWithTag("ou-pan-left").performScrollTo().performClick()
        val dayId = store.index().expeditions.single().days.single().id
        compose.onNodeWithTag("ou-part-$dayId").performScrollTo().performClick()
        compose.onNodeWithTag("ou-show-2d").performScrollTo().performClick()
        compose.onNodeWithTag("ou-show-3d").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(0, Terrain2027.buildCount())
        val projections = Terrain2027.projectionCount()
        assertTrue("projections=$projections", projections in 4..8)
        assertEquals("long", store.index().expeditions.single().days.single().routeId)
    }

    private fun openTerrain(name: String) {
        compose.onNodeWithTag("ou-name").performScrollTo().performTextInput(name)
        compose.onNodeWithTag("ou-days").performScrollTo().performTextReplacement("1")
        compose.onNodeWithTag("ou-create").performScrollTo().performClick()
        compose.onNodeWithTag("ou-propose").performScrollTo().performClick()
        compose.onNodeWithTag("ou-terrain-open").performScrollTo().performClick()
    }

    private fun textOf(tag: String) =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }

    private fun described(tag: String) =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()

    private fun store(root: File): OutdoorUniverseStore {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return OutdoorUniverseStore(EncryptedOutingPersistence(File(root, "u")) { key })
    }

    private fun route(id: String, count: Int, base: Double, step: Double): RunningRoute {
        val points = (0 until count).map { index -> GeoPoint(45.0 + index * 0.001, 6.0, base + index * step) }
        val distance = points.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum()
        return RunningRoute(id, id, points.first(), points, distance, null, 3600, ascentM = (count - 1) * step, mode = RunMode.TRAIL, computedAt = 1, travel = TravelMode.WALK, notes = listOf("Durée indicative de marche : base indicative de 4 km/h."))
    }
}

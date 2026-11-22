package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.ContentPack
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Lot C : la carte d'illustration de la fiche, rendue SYNTHÉTIQUEMENT (Robolectric). Une posture nouvelle (face pull, slam
 * ball), une tenue (planche) et un porté (farmer) : libellés selon le rythme, points clés vérifiés de chaque position,
 * nature du dessin. Pas une preuve Galaxy.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h1600dp", application = TestSportApplication::class)
class ExerciseSheetCaptureTest {
    @get:Rule val compose = createComposeRule()
    private val out = File(System.getProperty("capture.out") ?: "build/screenshots/fiches")
    private fun capture(name: String) {
        // La figure se prépare hors du fil principal : elle porte sa description une fois dessinée.
        val illustration = if (current.value?.first == "leg_press") "exercise-explorer" else "exercise-sketch"
        compose.awaitOrDump("figure rendue : $illustration", 20_000) {
            compose.onAllNodes(hasTestTag(illustration) and hasContentDescription("", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
                illustration == "exercise-sketch" && compose.onAllNodesWithTag("exercise-sketch-withdrawn", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle(); out.mkdirs()
        File(out, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private val current = androidx.compose.runtime.mutableStateOf<Pair<String, String>?>(null)
    private val names = ContentPack.load().exercises.associate { it.id to it.fr }
    private fun show(id: String, type: String) {
        if (current.value == null) compose.setContent {
            MaterialTheme(colorScheme = sportColors(androidx.compose.foundation.isSystemInDarkTheme()), typography = SportTypography, shapes = SportShapes) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    current.value?.let { (i, t) ->
                        androidx.compose.runtime.key(i) {
                            if (i in setOf("leg_press", "wall_ball", "sled_push")) {
                                val pack = ContentPack.load()
                                ExerciseDetailScreen(pack.exercises.single { it.id == i }, "Catalogue", pack = pack, onBack = {})
                            } else Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { SketchCard(ExerciseSketches.getValue(i), i, names.getValue(i), exerciseType = t) }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { current.value = id to type }
        val expected = if (id == "leg_press") "exercise-explorer" else "exercise-sketch"
        compose.awaitOrDump("illustration de $id : $expected", 20_000) {
            // A withdrawn illustration says so in its own place (ExerciseIllustration2027.WITHDRAWN_FR).
            compose.onAllNodesWithTag(expected).fetchSemanticsNodes().isNotEmpty() ||
                expected == "exercise-sketch" && compose.onAllNodesWithTag("exercise-sketch-withdrawn").fetchSemanticsNodes().isNotEmpty()
        }
    }
    private fun phase(i: Int) {
        compose.onNodeWithTag("sketch-phase-$i").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("sketch-key-points", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tour(prefix: String) {
        show("face_pull", "strength")
        phase(1)
        compose.assertTagShowsText("sketch-phase-1", "2 · Geste")
        compose.onNodeWithTag("sketch-nature", useUnmergedTree = true).assertTextContains("Schéma de positions clés", substring = true)
        capture("$prefix-face-pull-geste")
        show("slam_ball", "strength")
        phase(2)
        capture("$prefix-slam-ball-lancer")
        show("leg_press", "strength")
        compose.onAllNodesWithTag("exercise-sketch").assertCountEquals(0)
        compose.onNodeWithTag("exercise-explorer-next").performScrollTo().performClick()
        capture("$prefix-presse-geste")
        show("wall_ball", "strength")
        phase(1)
        capture("$prefix-mur-geste")
        show("sled_push", "carry")
        phase(1)
        capture("$prefix-accessoire-geste")
        show("front_plank", "core")
        // La planche n'a pas de contrôles rédigés : aucun point clé n'est inventé pour elle.
        compose.onNodeWithTag("sketch-phase-1").performClick()
        compose.onAllNodesWithTag("sketch-key-points", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag("sketch-phase-1").assertTextContains("2 · Tenir").assertIsSelected()
        compose.onAllNodesWithText("2 · Geste", substring = true).assertCountEquals(0)
        compose.onNodeWithTag("sketch-rhythm", useUnmergedTree = true).assertExists()
        capture("$prefix-planche-tenue")
    }

    @Test fun light() = tour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h1600dp-night") fun dark() = tour("sombre")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h2600dp", fontScale = 2f) fun large() = tour("grand")
}

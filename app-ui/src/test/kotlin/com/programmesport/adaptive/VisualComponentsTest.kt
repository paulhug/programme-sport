package com.programmesport.adaptive

import com.programmesport.visual.IllustrationReview2027

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisualComponentsTest {
    @get:Rule val compose = createComposeRule()

    private fun capture(name: String) {
        val file = File("build/screenshots/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun everyCatalogueExerciseHasAllItsIllustratedPhases() {
        // L-CL-22 : chaque exercice garde toutes ses étapes écrites ; l'image n'apparaît que si le registre de revue
        // l'admet (figure rédigée ou planche), sinon la fiche dit que la démonstration est retirée.
        var id by mutableStateOf("walk")
        val pack = ContentPack.load()
        compose.setContent {
            MaterialTheme {
                Surface {
                    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp)) {
                        Text(
                            pack.exercises.first { it.id == id }.fr,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        key(id) { SketchCard(ExerciseSketches.getValue(id), id, pack.exercises.first { it.id == id }.fr, exerciseType = pack.exercises.first { it.id == id }.type) }
                    }
                }
            }
        }
        org.junit.Assert.assertEquals(pack.exercises.filter { it.illustration.isNotBlank() }.map { it.id }.toSet(), ExerciseSketches.keys)
        for ((key, sketch) in ExerciseSketches) {
            compose.runOnIdle { id = key }
            val kind = ExerciseIllustration2027.kind(key)
            val pictured = kind == IllustrationKind.AUTHORED || kind == IllustrationKind.LEGACY
            val authored = if (kind == IllustrationKind.AUTHORED) IllustrationReview2027.authored(key)?.spec else null
            val phaseCount = authored?.let { it.sequence?.size ?: it.frames.size } ?: sketch.sequence.size
            val authoredLabels = authored?.let {
                com.programmesport.visual.MovementRhythm2027.labelsFr(
                    com.programmesport.visual.MovementRhythm2027.of(key, pack.exercises.first { exercise -> exercise.id == key }.type),
                    phaseCount,
                )
            }
            for (index in 0 until phaseCount) {
                compose.waitUntil(15_000) {
                    compose.onAllNodesWithTag("sketch-phase-$index").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("sketch-phase-$index").performScrollTo().performClick()
                compose
                    .onNodeWithTag("sketch-caption")
                    .assertTextContains(authoredLabels?.get(index) ?: sketch.sequence[index].text, substring = true)
                if (!pictured) {
                    compose.onNodeWithTag("exercise-sketch-withdrawn").assertExists()
                    continue
                }
                if (kind == IllustrationKind.AUTHORED) compose.waitUntil(15_000) {
                    compose.onAllNodes(hasContentDescription("rédigée en angles articulaires", substring = true)).fetchSemanticsNodes().isNotEmpty()
                }
                val file = File("build/screenshots/croquis-$key-${index+1}.png")
                file.parentFile!!.mkdirs()
                file.outputStream().use { output ->
                    compose
                        .onNodeWithTag("exercise-sketch")
                        .captureToImage()
                        .asAndroidBitmap()
                        .compress(Bitmap.CompressFormat.PNG, 100, output)
                }
            }
        }
    }

    @Test
    fun aSavedActualRouteCanBeReadOfflineAndTheMapAcceptsManualSelection() {
        val text =
            javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val route =
            RouteMath.parseRoute(
                text,
                RouteRequest(GeoPoint(48.8674, 2.3637), distanceM = 2500.0),
                0,
            )
        var selected: GeoPoint? = null
        compose.setContent {
            MaterialTheme {
                Surface {
                    Column(Modifier.padding(16.dp)) {
                        Text("Exemple de test · Place de la République, Paris")
                        NativeRouteMap(route.origin, route, null, false, { selected = it })
                    }
                }
            }
        }
        compose.onNodeWithTag("route-map").performScrollTo().assertIsDisplayed()
        capture("08-trace-hors-ligne")
        compose.onNodeWithTag("route-map").performTouchInput { click(center) }
        // The point stays private until the existing confirmation explicitly retains it.
        compose.runOnIdle { org.junit.Assert.assertNull(selected) }
        compose.onNodeWithText("Choisir ce point ?").assertExists()
        compose.onNodeWithText("Confirmer").performClick()
        compose.onNodeWithText("Choisir ce point ?").assertDoesNotExist()
        compose.runOnIdle { org.junit.Assert.assertTrue(selected?.valid() == true) }
    }
}

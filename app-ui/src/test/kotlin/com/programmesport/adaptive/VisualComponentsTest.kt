package com.programmesport.adaptive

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
                        key(id) { SketchCard(ExerciseSketches.getValue(id), id, pack.exercises.first { it.id == id }.fr) }
                    }
                }
            }
        }
        org.junit.Assert.assertEquals(pack.exercises.map { it.id }.toSet(), ExerciseSketches.keys)
        for ((key, sketch) in ExerciseSketches) {
            compose.runOnIdle { id = key }
            val kind = ExerciseIllustration2027.kind(key)
            val pictured = kind == IllustrationKind.AUTHORED || kind == IllustrationKind.LEGACY
            // CV-GUIDES-2 : sans démonstration, un bloc compact — ni image, ni étapes illustrées, ni légende ; les étapes
            // écrites restent dans la fiche.
            if (!pictured) {
                compose.onNodeWithTag("exercise-sketch-withdrawn").assertTextEquals(ExerciseIllustration2027.ABSENT_FR)
                compose.onAllNodesWithTag("exercise-sketch").assertCountEquals(0)
                compose.onAllNodesWithTag("sketch-phase-0").assertCountEquals(0)
                compose.onAllNodesWithTag("sketch-caption").assertCountEquals(0)
                continue
            }
            for ((index, frame) in sketch.sequence.withIndex()) {
                compose.onNodeWithTag("sketch-phase-$index").performScrollTo().performClick()
                compose
                    .onNodeWithTag("sketch-caption")
                    .assertTextContains(frame.text, substring = true)
                // Toutes les figures affichées (fondu compris) sont prêtes : aucune préparation ne court quand on change
                // d'exercice (les exercices sans démonstration, désormais sans clics, s'enchaînent sans délai).
                if (kind == IllustrationKind.AUTHORED) compose.waitUntil(15_000) {
                    compose.onAllNodesWithTag("exercise-sketch").fetchSemanticsNodes().let { nodes ->
                        nodes.isNotEmpty() && nodes.all { n ->
                            n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }
                                ?.any { d -> "rédigée en angles articulaires" in d } == true
                        }
                    }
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
        compose.onNodeWithTag("route-map").assertIsDisplayed()
        capture("08-trace-hors-ligne")
        compose.onNodeWithTag("route-map").performTouchInput { click(center) }
        compose.runOnIdle { org.junit.Assert.assertTrue(selected?.valid() == true) }
    }
}

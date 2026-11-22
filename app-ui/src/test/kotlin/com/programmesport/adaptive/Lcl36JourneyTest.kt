package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import java.io.File
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.ContentPack
import com.programmesport.experience.pedagogy.EssentialGuides
import com.programmesport.visual.IllustrationReview2027
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1600dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Lcl36JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val ids = listOf("arm_circle", "reverse_fly", "side_plank", "cat_cow", "cable_crunch", "lateral_raise", "cossack", "lateral_lunge", "wall_slide")

    private fun receive(dark: Boolean) {
        val pack = ContentPack.load()
        var selected by mutableStateOf<String?>(null)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark)) {
                val id = selected
                if (id == null) Text("Catalogue retrouvé")
                else key(id) { ExerciseDetailScreen(pack.exercises.single { it.id == id }, "Catalogue", pack = pack, onBack = { selected = null }) }
            }
        }
        ids.forEach { id ->
            val exercise = pack.exercises.single { it.id == id }
            val spec = requireNotNull(IllustrationReview2027.authored(id)).spec
            repeat(2) { opening ->
                compose.runOnIdle { selected = id }
                compose.awaitOrDump("$id ouverture $opening") { compose.onAllNodesWithTag("sketch-phase-2").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(exercise.fr).assertExists()
                val steps = if (opening == 0) 0..2 else 1..1
                var firstImage: Bitmap? = null
                steps.forEach { phase ->
                    compose.onNodeWithTag("sketch-phase-$phase").performScrollTo().performClick()
                    compose.onNodeWithTag("sketch-caption").assertTextContains("${phase + 1}/3", substring = true)
                    if (id == "arm_circle") compose.onNodeWithTag("sketch-caption").assertTextContains("Position", substring = true)
                    compose.onNodeWithTag("exercise-sketch").performScrollTo().assertIsDisplayed()
                    compose.awaitOrDump("$id rendu de sa posture") {
                        compose.onAllNodes(hasContentDescription(exercise.fr, substring = true) and hasTestTag("exercise-sketch")).fetchSemanticsNodes().isNotEmpty()
                    }
                    val bitmap = compose.onNodeWithTag("exercise-sketch").captureToImage().asAndroidBitmap()
                    if (phase == 0) firstImage = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                    if (phase == 1 && opening == 0) {
                        assertFalse("$id : le geste doit changer les pixels", bitmap.sameAs(firstImage!!))
                        val output = File("build/lcl36-captures/$id-${if (dark) "dark" else "light"}.png")
                        output.parentFile.mkdirs()
                        output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    }
                }
                compose.onNodeWithTag("sketch-declared-note").performScrollTo().assertTextEquals(sketchInstructions(id,spec.noteFr!!))
                val essential = EssentialGuides.of(id)
                val setup = essential?.setup ?: listOf(exercise.technique.setup)
                val execution = essential?.execution ?: exercise.technique.steps
                setup.forEach { line ->
                    compose.onNode(hasText(line, substring = true) and hasAnyAncestor(hasTestTag("exercise-sheet-setup")))
                        .performScrollTo().assertIsDisplayed()
                }
                execution.forEach { line ->
                    compose.onNode(hasText(line, substring = true) and hasAnyAncestor(hasTestTag("exercise-sheet-steps")))
                        .performScrollTo().assertIsDisplayed()
                }
                compose.onNodeWithTag("return-from-exercise").performClick()
                compose.onNodeWithText("Catalogue retrouvé").performScrollTo().assertIsDisplayed()
                assertFalse(ExplorerGuides.has(id))
            }
        }
    }
    @Test fun nineActualSheetsRenderTheirStepsAndReopenInLightTheme() = receive(false)
    @Test fun nineActualSheetsRenderTheirStepsAndReopenInDarkTheme() = receive(true)
}

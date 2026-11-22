package com.programmesport.adaptive

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Synthetic captures of the actual Studio library, Page spacing and application theme. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutStudioLibraryCaptureTest {
    @get:Rule val compose = createComposeRule()

    @Test fun light() = captureLibrary(false, "light-360-100")
    @Test fun dark() = captureLibrary(true, "dark-360-100")
    @Test @Config(fontScale = 2f) fun lightLarge() = captureLibrary(false, "light-360-200")
    @Test @Config(fontScale = 2f) fun darkLarge() = captureLibrary(true, "dark-360-200")

    private fun captureLibrary(dark: Boolean, prefix: String) {
        val model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val saved = compose.repositoryFixture {
            model.repo.reset()
            model.repo.saveWorkoutTemplate(WorkoutDraft(name = "Ma séance sauvegardée", steps = listOf(
                Step("capture-squat", "squat", Block.MAIN, 2, reps = 8, rest = 60, rir = 4,
                    instruction = "Geste contrôlé", purpose = "Choix synthétique"),
            )))
        }
        compose.setContent {
            val state by model.state.collectAsState()
            val busy by model.busy.collectAsState()
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Surface {
                    Page("") {
                        StudioSection("Mes modèles", "Un modèle garde tes choix, jamais une prescription validée : il est revérifié à chaque utilisation.") {
                            WorkoutStudioLibrary(model, state, busy, null, {}, {})
                        }
                    }
                }
            }
        }
        try {
            compose.awaitOrDump("library loaded") { compose.onAllNodesWithTag("studio-delete-${saved.templateId}").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("studio-delete-${saved.templateId}").performScrollTo().assertIsDisplayed()
            capture("$prefix-commands")
            compose.onNodeWithTag("studio-delete-${saved.templateId}").performClick()
            compose.onNodeWithText("Supprimer le modèle").assertIsDisplayed().assertIsEnabled()
            capture("$prefix-confirmation", dialog = true)
            compose.onNodeWithText("Annuler").performClick()
            val after = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
            assertEquals(saved.templateId, after.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single().id)
            assertTrue(after.activities.isEmpty())
        } finally { compose.runOnIdle { model.viewModelScope.cancel() } }
    }

    private fun capture(name: String, dialog: Boolean = false) {
        compose.waitForIdle()
        val out = File(System.getProperty("capture.out") ?: "build/screenshots/studio-library-controls").apply { mkdirs() }
        val node = if (dialog) compose.onNode(isDialog()) else compose.onAllNodes(isRoot()).onFirst()
        val file = File(out, "$name.png")
        file.outputStream().use { assertTrue(node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)) }
        println("STUDIO_LIBRARY_CAPTURE ${file.absolutePath}")
    }
}

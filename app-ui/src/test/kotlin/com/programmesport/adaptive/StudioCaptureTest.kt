package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Rendus SYNTHÉTIQUES du Studio réel (MainActivity, vrai dépôt, Robolectric) : vide, en cours, complet, modèles, erreur.
 * Les séances et modèles sont des données de banc écrites par le test. Pas une preuve Galaxy ni GPU.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class StudioCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val out = File(System.getProperty("capture.out") ?: "build/screenshots/studio")
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }

    private fun capture(name: String) {
        compose.waitForIdle(); out.mkdirs()
        val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { view.draw(android.graphics.Canvas(bitmap)) }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun complete(): WorkoutDraft {
        val run = WorkoutGuidedPart("phase-course", WorkoutGuidedSport.RUN, 20)
        val swim = WorkoutGuidedPart("phase-piscine", WorkoutGuidedSport.SWIM, 30)
        val a = Step("a", "squat", Block.MAIN, 3, reps = 8, rest = 60, rir = 3, tempo = "2 / 1 / 2", instruction = "Geste contrôlé.", purpose = "Choix personnel.")
        val b = Step("b", "pushup", Block.MAIN, 3, reps = 10, rest = 60, rir = 2, instruction = "Geste contrôlé.", purpose = "Choix personnel.")
        return WorkoutDraft(name = "Force et cardio du jeudi", calibration = false,
            steps = listOf(WorkoutStudio.anchor(run), a, b, WorkoutStudio.anchor(swim)),
            blocks = listOf(WorkoutBlock("bloc", "Haut et bas", listOf("a", "b"), WorkoutBlockMode.SUPERSET, 0, 90)),
            guided = listOf(run, swim))
    }

    private fun open(seed: WorkoutDraft?, models: Int = 0) {
        compose.awaitOrDump("chargé", 20_000) { vm().state.value.loaded }
        val model = vm()
        compose.repositoryFixture {
            model.repo.reset()
            repeat(models) { model.repo.saveWorkoutTemplate(complete().copy(name = listOf("Force du lundi", "Course et gainage", "Piscine du samedi")[it % 3])) }
            if (seed != null) model.repo.saveWorkoutTemplate(seed)
        }
        compose.awaitOrDump("dépôt", 20_000) { vm().state.value.loaded && !vm().busy.value }
        compose.onNodeWithTag("find-feature").performClick()
        compose.onNodeWithText("Que cherches-tu ?").performTextInput("composer")
        compose.awaitOrDump("Studio", 20_000) { compose.onAllNodesWithTag("global-search-hit-feature-builder").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        compose.awaitOrDump("studio", 20_000) { compose.onAllNodesWithTag("studio").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tour(prefix: String) {
        open(complete(), models = 2)
        capture("$prefix-01-seance")
        compose.onNodeWithTag("builder-step-b").performScrollTo()
        capture("$prefix-02-ordre")
        compose.onNodeWithText("Avant de partir").performScrollTo()
        capture("$prefix-03-avant-de-partir")
        compose.onNodeWithTag("studio-tab-COMPOSE").performScrollTo().performClick()
        capture("$prefix-04-ajouter")
        compose.onNodeWithTag("studio-dose").performScrollTo()
        capture("$prefix-05-dose")
        compose.onNodeWithTag("studio-tab-MODELS").performScrollTo().performClick()
        capture("$prefix-06-modeles")
    }

    @Test fun light() = tour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = tour("sombre")
    @Test @Config(fontScale = 2f) fun large() = tour("grand")

    @Test fun emptyThenPartialThenError() {
        open(null)
        capture("vide-01-ajouter")
        compose.onNodeWithTag("studio-tab-SESSION").performScrollTo().performClick()
        capture("vide-02-seance")
        compose.onNodeWithTag("studio-tab-COMPOSE").performScrollTo().performClick()
        compose.onAllNodesWithText("Ajouter cet exercice").onLast().performScrollTo().performClick()
        compose.awaitOrDump("ajouté", 20_000) { compose.onAllNodesWithTag("studio-added").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("studio-added").performScrollTo()
        capture("partiel-01-ajoute")
        compose.onNodeWithText("Répétitions").performScrollTo().performTextReplacement("8")
        compose.onNodeWithText("Ou durée en secondes").performScrollTo().performTextReplacement("30")
        compose.onAllNodesWithText("Ajouter cet exercice").onLast().performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Indique une seule dose", substring = true).onFirst().performScrollTo()
        capture("erreur-01-dose")
        compose.onNodeWithTag("studio-tab-SESSION").performScrollTo().performClick()
        capture("partiel-02-seance")
    }
}

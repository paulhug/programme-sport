package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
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
 * Captures SYNTHÉTIQUES du parcours aquatique dans l'application réelle (MainActivity, vrai dépôt, Robolectric). Les
 * bilans et la séance de piscine sont des données de banc écrites par le test ; aucune personne réelle.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class AquaticCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val out = File(System.getProperty("capture.out") ?: "build/screenshots/aquatic")
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }

    private fun capture(name: String) {
        compose.waitForIdle()
        out.mkdirs()
        // Le parcours vit dans un dialogue : on dessine sa fenêtre (la capture Compose rend celle de l'activité).
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        val view = dialog.window!!.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { view.draw(android.graphics.Canvas(bitmap)) }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun open(seed: Boolean) {
        compose.awaitOrDump("chargé", 20_000) { vm().state.value.loaded }
        val model = vm()
        if (seed) compose.repositoryFixture {
            val at = System.currentTimeMillis() - 3 * 86_400_000L
            val swim = Activity("banc-piscine", "swim", at, "Europe/Paris", duration = 1800, sources = listOf(Source(Origin.MANUAL, "Saisie après la piscine", "banc", at)))
            model.repo.saveActivity(swim)
            model.repo.saveAquaticLesson(AquaticLesson("banc-entree", AquaticSkill.ENTRY, at - 86_400_000L, "Entrer par les marches sans appréhension", activityId = swim.id,
                observations = listOf(AquaticObservation(AquaticSkill.ENTRY, AquaticEvidence.PRACTICED, at, "Entrée par les marches, appui au bord, plus sereine qu'avant."))), null)
            model.repo.saveAquaticLesson(AquaticLesson("banc-dos", AquaticSkill.FLOATING, at - 86_400_000L, "Tenir sur le dos avec une frite", teacherPlanned = true, activityId = swim.id,
                observations = listOf(AquaticObservation(AquaticSkill.FLOATING, AquaticEvidence.TEACHER_OBSERVED, at, "Avec appui de la frite, retour debout guidé.", "Enseignant du banc"))), null)
        }
        compose.onNodeWithTag("find-feature").performClick()
        compose.onNodeWithText("Que cherches-tu ?").performTextInput("composer")
        compose.awaitOrDump("Studio", 20_000) { compose.onAllNodesWithTag("global-search-hit-feature-builder").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        val entry = "Mon parcours aquatique · préparer et faire le bilan"
        compose.awaitOrDump(entry, 20_000) { compose.onAllNodesWithText(entry).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText(entry).onLast().performScrollTo().performClick()
        compose.awaitOrDump("aquatique", 20_000) { compose.onAllNodesWithTag("aq-mode-PREPARE").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tour(prefix: String) {
        open(true)
        compose.onNodeWithTag("aq-intro").performScrollTo()
        capture("$prefix-01-avant")
        compose.onNodeWithTag("aq-skill-FLOATING").performScrollTo().performClick()
        capture("$prefix-02-competences")
        compose.onNodeWithTag("aq-mode-PROGRESS").performScrollTo().performClick()
        capture("$prefix-03-progression")
        compose.onNodeWithTag("aq-skill-OBJECT_TRANSPORT").performScrollTo()
        capture("$prefix-04-carte")
        compose.onAllNodes(hasText("Entrer dans l’eau sereinement · ", substring = true)).onFirst().performScrollTo().performClick()
        compose.awaitOrDump("après", 20_000) { compose.onAllNodesWithText("Renseigner une séance après la piscine").fetchSemanticsNodes().isNotEmpty() }
        capture("$prefix-05-apres")
        compose.onNodeWithText("Constat, confort, aides et difficultés").performScrollTo()
        capture("$prefix-06-observation")
    }

    @Test fun light() = tour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = tour("sombre")
    @Test @Config(fontScale = 2f) fun largeText() = tour("grand")
    @Test fun empty() { open(false); compose.onNodeWithTag("aq-intro").performScrollTo(); capture("vide-01-avant"); compose.onNodeWithTag("aq-mode-PROGRESS").performClick(); capture("vide-02-progression") }
}

package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Visite capturée du parcours Entraînement réel (application, moteur et journal réels, journal vide au départ) :
 * accueil → changer de séance → proposition → aperçu → séance → série → repos → pause → arrêt → bilan → historique.
 * Captures dans `capture.out` (par défaut `build/screenshots/entrainement`) ; ne s'exécute que si `TRAINING_TOUR=1`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class TrainingTourCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val out = File(System.getProperty("capture.out") ?: System.getenv("TRAINING_TOUR_OUT") ?: "build/screenshots/entrainement")
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private var n = 0
    private var tempoShot = false
    /** [focus] : étiquette présente dans la fenêtre à capturer (aperçu, bilan, dialogues), sinon la dernière racine. */
    private fun capture(name: String, focus: String? = null) {
        compose.waitForIdle(); out.mkdirs()
        val file = File(out, "%02d-%s.png".format(++n, name))
        // Robolectric ne recopie pas les fenêtres de dialogue (aperçu, bilan) : on dessine alors la vue du dialogue elle-même.
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf { focus != null && it.isShowing }?.window?.decorView
        val bitmap = if (dialog != null && dialog.width > 0 && compose.onAllNodes(isRoot() and hasAnyDescendant(hasTestTag(focus!!))).fetchSemanticsNodes().isNotEmpty())
            Bitmap.createBitmap(dialog.width, dialog.height, Bitmap.Config.ARGB_8888).also { dialog.draw(android.graphics.Canvas(it)) }
        else compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val tags = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag), useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.TestTag] }.distinct()
        File(out, "%02d-%s.tags.txt".format(n, name)).writeText(tags.joinToString("\n"))
    }
    private fun await(tag: String, ms: Long = 30_000) = compose.awaitOrDump(tag, ms) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun idle() = compose.awaitOrDump("écriture terminée", 20_000) { !vm().busy.value }
    private fun tap(tag: String) { idle(); await(tag); val n = compose.onNodeWithTag(tag); runCatching { n.performScrollTo() }; n.performClick(); compose.waitForIdle() }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun tour(prefix: String) {
        if (System.getenv("TRAINING_TOUR") != "1") return
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
        compose.onNodeWithTag("nav-training").performClick()
        await("training-next-session")
        capture("$prefix-accueil")
        compose.onNodeWithTag("training-home-history").performScrollTo(); capture("$prefix-accueil-bas")
        tap("training-home-choose-session")
        await("switch-tile-strength", 10_000)
        capture("$prefix-changer", "switch-tile-strength")
        tap("switch-tile-strength")
        tap("switch-tile-STRENGTH")
        capture("$prefix-changer-type", "switch-keep")
        compose.onNodeWithTag("switch-keep").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithText("Voir la séance complète").performScrollTo().performClick()
        await("training-preview")
        capture("$prefix-apercu", "training-preview")
        if (has("training-preview-why")) { tap("training-preview-why"); capture("$prefix-apercu-pourquoi", "training-preview") }
        compose.onNodeWithTag("training-start").performClick()
        await("training-live")
        capture("$prefix-seance")
        repeat(3) {
            // L'action affichée peut changer pendant l'écriture précédente : on relit après l'attente, comme une personne.
            if (has("training-validate")) { idle(); if (has("training-validate")) { compose.onNodeWithTag("training-validate").performClick(); compose.waitForIdle(); capture("$prefix-seance-valide-$it") } }
            if (has("training-ready")) { idle(); if (has("training-ready")) { compose.onNodeWithTag("training-ready").performClick(); compose.waitForIdle(); capture("$prefix-seance-suite-$it") } }
            // Métronome du tempo : capturé à l'arrêt (en marche, sa boucle ne laisserait jamais l'interface au repos).
            if (has("training-tempo") && !tempoShot) { tempoShot = true; runCatching { compose.onNodeWithTag("training-tempo").performScrollTo() }; capture("$prefix-seance-tempo") }
        }
        if (has("training-pause")) {
            tap("training-pause"); capture("$prefix-pause"); tap("training-resume")
            // CW-UX27-002 : la reprise immédiate est engagée sur la même séance, sans refus.
            idle()
            org.junit.Assert.assertNull(vm().message.value)
            org.junit.Assert.assertNotEquals(com.programmesport.Stage.PAUSED, vm().state.value.live?.stage)
        }
        tap("training-tools"); capture("$prefix-outils")
        compose.onNodeWithTag("training-finish").performScrollTo().performClick(); compose.waitForIdle()
        capture("$prefix-arret", "training-finish-confirm")
        tap("training-finish-confirm")
        await("training-recap")
        capture("$prefix-bilan", "training-recap")
        compose.onNodeWithTag("training-recap-timeline-toggle").performScrollTo(); capture("$prefix-bilan-bas", "training-recap")
        if (has("training-signature")) { compose.onNodeWithTag("training-signature").performScrollTo(); capture("$prefix-bilan-signature", "training-recap") }
        // Retour à l'accueil : le corps s'allume des séries que l'on vient d'enregistrer.
        compose.onNodeWithText("Fermer").performScrollTo().performClick(); compose.waitForIdle()
        tap("nav-today"); await("living-body"); compose.onNodeWithTag("living-body").performScrollTo(); capture("$prefix-jour-corps")
        if (has("living-body-details")) { compose.onNodeWithTag("living-body").performClick(); compose.waitForIdle(); capture("$prefix-jour-corps-detail") }
    }

    /** Les quatre espaces de la coque 2027, l'Assistant et la bibliothèque, au repos (journal vide). */
    private fun spaces(prefix: String) {
        if (System.getenv("TRAINING_TOUR") != "1") return
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
        compose.waitForIdle(); capture("$prefix-espace-jour")
        tap("nav-health"); compose.waitForIdle(); capture("$prefix-espace-corps")
        tap("nav-map"); compose.waitForIdle(); capture("$prefix-espace-explorer")
        tap("nav-training"); await("training-next-session"); capture("$prefix-espace-entrainer")
        tap("space-tab-programs"); compose.waitForIdle(); capture("$prefix-espace-programmes")
        tap("space-tab-exercises"); compose.waitForIdle(); capture("$prefix-espace-exercices")
        tap("nav-assistant"); compose.waitForIdle(); capture("$prefix-espace-assistant")
        // Appui long sur l'orbe : le menu radial s'ouvre (Robolectric ne dessine pas sa fenêtre : vérifié sans capture).
        tap("nav-today"); compose.onNodeWithTag("dock-orb").performTouchInput { longClick() }; await("orb-radial")
        compose.onNodeWithTag("orb-quick-assistant").performClick(); compose.waitForIdle()
    }

    @Test fun spacesLight() = spaces("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun spacesDark() = spaces("sombre")
    @Test @Config(fontScale = 2f) fun spacesLarge() = spaces("grand")

    @Test fun light() = tour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = tour("sombre")
    @Test @Config(fontScale = 2f) fun large() = tour("grand")
}

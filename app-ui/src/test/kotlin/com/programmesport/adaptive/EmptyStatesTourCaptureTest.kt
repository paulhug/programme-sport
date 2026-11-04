package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Revue des états vides (Claude, 30/10) : ce que voit une personne qui installe l'application, journal vide,
 * univers par univers. Outil de revue, activé seulement à la demande (`EMPTY_TOUR=1`), comme `TRAINING_TOUR`.
 * Les captures vont dans `build/screenshots/empty-*.png`, avec l'arbre sémantique de chaque écran à côté.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EmptyStatesTourCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        compose.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        // Une feuille ou un dialogue ajoute une racine : chacune est capturée (suffixe -r1, -r2 pour les fenêtres ajoutées).
        val roots = compose.onAllNodes(isRoot())
        val count = roots.fetchSemanticsNodes().size
        for (i in 0 until count) {
            val suffix = if (i == 0) "" else "-r$i"
            roots[i].captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, File(dir, "empty-$name$suffix.png").outputStream())
            File(dir, "empty-$name$suffix.txt").writeText(compose.onAllNodes(isRoot(), useUnmergedTree = true)[i].printToString(maxDepth = 40))
        }
    }

    private fun tab(tag: String) {
        compose.waitUntil(15000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
        Thread.sleep(400)
        compose.waitForIdle()
    }

    @Test fun tourOfEveryUniverseWithAnEmptyJournal() {
        assumeTrue(System.getenv("EMPTY_TOUR") == "1")
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { model.repo.reset() }
        compose.waitUntil(20000) { compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() && model.state.value.loaded }
        Thread.sleep(800)
        capture("01-jour")
        tab("space-tab-thread"); capture("02-fil")
        tab("space-tab-story"); capture("03-chapitres")
        tab("nav-training"); capture("04-entrainer-seances")
        tab("space-tab-programs"); capture("05-entrainer-programmes")
        tab("space-tab-exercises"); capture("06-entrainer-exercices")
        tab("nav-map"); capture("07-explorer")
        tab("nav-health"); capture("08-corps")
        tab("space-tab-health"); capture("09-sante")
        tab("space-tab-progress"); capture("10-progres")
        tab("nav-assistant"); capture("11-assistant")
    }

    /** Revue du Studio de séance (Claude, 30/10) : ses trois onglets, journal vide. */
    @Test fun tourOfTheSessionStudio() {
        assumeTrue(System.getenv("EMPTY_TOUR") == "1")
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { model.repo.reset() }
        compose.waitUntil(20000) { compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() && model.state.value.loaded }
        tab("nav-training"); tab("space-tab-exercises")
        compose.waitUntil(15000) { compose.onAllNodesWithText("Composer une séance").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Composer une séance").onFirst().performClick(); compose.waitForIdle(); Thread.sleep(500)
        capture("20-studio-seance")
        tab("studio-tab-COMPOSE"); capture("21-studio-ajouter")
        tab("studio-tab-MODELS"); capture("22-studio-modeles")
    }
}

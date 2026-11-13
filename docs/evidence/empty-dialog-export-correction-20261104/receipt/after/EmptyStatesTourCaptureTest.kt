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
import org.robolectric.shadows.ShadowDialog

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
        val studioMatcher = isRoot() and hasAnyDescendant(hasTestTag("studio"))
        val expectsStudio = name.contains("studio")
        if (expectsStudio) compose.awaitOrDump("Studio Dialog ready before exporting both windows", 10_000) {
            val decor = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView
            compose.onAllNodes(studioMatcher, useUnmergedTree = true).fetchSemanticsNodes().size == 1 &&
                decor != null && decor.isAttachedToWindow && decor.isLaidOut && decor.width > 0 && decor.height > 0
        }
        // Use the same unmerged root ordering for PNG and TXT, retaining Activity and Dialog.
        val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
        fun identities() = roots.fetchSemanticsNodes().map { Triple(it.id, studioMatcher.matches(it), it.boundsInRoot) }
        val expectedRoots = identities()
        check(expectedRoots.isNotEmpty())
        if (expectsStudio) check(expectedRoots.size >= 2 && expectedRoots.count { it.second } == 1)
        val dir = File("build/screenshots").apply { check(isDirectory || mkdirs()) }
        for (i in expectedRoots.indices) {
            check(identities() == expectedRoots) { "Export window ordering changed before capture" }
            val studio = expectedRoots[i].second
            // A Dialog is identified by its subtree, not an id potentially shared by window owners.
            val root = if (studio) compose.onNode(studioMatcher, useUnmergedTree = true) else roots[i]
            val node = root.fetchSemanticsNode()
            check(Triple(node.id, studioMatcher.matches(node), node.boundsInRoot) == expectedRoots[i])
            val before = root.printToString(maxDepth = 40)
            val bounds = node.boundsInRoot
            val dialog = if (studio) requireNotNull(ShadowDialog.getLatestDialog()).also { check(it.isShowing) } else null
            val bitmap = if (studio) {
                lateinit var drawn: Bitmap
                compose.runOnIdle {
                    val window = requireNotNull(dialog)
                    check(ShadowDialog.getLatestDialog() === window && window.isShowing)
                    val decor = requireNotNull(window.window).decorView
                    check(decor.isAttachedToWindow && decor.isLaidOut && decor.width > 0 && decor.height > 0)
                    check(kotlin.math.abs(bounds.width - decor.width) <= 1 && kotlin.math.abs(bounds.height - decor.height) <= 1) {
                        "Studio semantic root does not match the actual Dialog window bounds"
                    }
                    val frame = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
                    try { decor.draw(android.graphics.Canvas(frame)); drawn = frame }
                    catch (failure: Throwable) { frame.recycle(); throw failure }
                }
                drawn
            } else root.captureToImage().asAndroidBitmap()
            try {
                val after = root.printToString(maxDepth = 40)
                check(identities() == expectedRoots && before == after) { "Refusing a mismatched PNG/tree export" }
                if (studio) check(ShadowDialog.getLatestDialog() === dialog && dialog?.isShowing == true)
                val suffix = if (i == 0) "" else "-r$i"
                File(dir, "empty-$name$suffix.png").outputStream().use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                }
                File(dir, "empty-$name$suffix.txt").writeText(after)
            } finally { bitmap.recycle() }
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

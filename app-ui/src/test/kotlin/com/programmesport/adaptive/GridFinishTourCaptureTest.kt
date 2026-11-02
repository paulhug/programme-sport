package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.anatomy.MuscleRole
import java.io.File
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Passe de finition de la grille (Claude, 31/10) : les univers sans porteur, journal de deux ans, à 360 dp,
 * en sombre et en texte 200 %. Outil de revue, activé seulement à la demande (`GRID_TOUR=1`).
 * Captures et arbre sémantique : `build/screenshots/grid/<config>-<écran>.png|.txt`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class GridFinishTourCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun vm() = ViewModelProvider(compose.activity)[AppModel::class.java]
    private val zone = ZoneId.systemDefault()
    private val today = java.time.LocalDate.now(zone)
    private fun at(daysAgo: Long, h: Int) = today.minusDays(daysAgo).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun capture(config: String, name: String) {
        compose.waitForIdle(); Thread.sleep(300); compose.waitForIdle()
        val dir = File("build/screenshots/grid").apply { mkdirs() }
        val root = compose.onAllNodes(isRoot()).onLast()
        root.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, File(dir, "$config-$name.png").outputStream())
        File(dir, "$config-$name.txt").writeText(compose.onAllNodes(isRoot(), useUnmergedTree = true).onLast().printToString(maxDepth = 40))
    }

    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.waitUntil(15_000) { has(tag) }
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle(); Thread.sleep(400); compose.waitForIdle()
    }
    private fun scrollDown() {
        runCatching { compose.onAllNodes(isRoot()).onLast().performTouchInput { swipeUp(startY = bottom * .85f, endY = top + bottom * .15f) } }
        compose.waitForIdle(); Thread.sleep(300)
    }
    private fun back() { compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }

    private fun seed() {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        val ex = model.pack.exercises.first { e -> TodayAnatomy.shared.catalog[e.id]?.muscles?.containsValue(MuscleRole.PRIMARY) == true }
        compose.repositoryFixture {
            for (k in 0..72L) {
                val start = at(k * 10 + 1, 18); val id = "s$k"; val kg = 40.0 + (72 - k) * .5
                val sets = (1..3).map { i -> SetResult("$id-$i", "st", ex.id, Block.MAIN, i, start + i * 240_000L, Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 8) }
                val plan = Plan("p$k", "Force bas du corps", "strength", listOf(Step("st", ex.id, Block.MAIN, 3, 8, rest = 120, instruction = "", purpose = "")))
                model.repo.put("session", id, Codec.json.encodeToString(Session(id, plan, start, null, actual = sets, finished = start + 2_400_000L)))
                model.repo.put("activity", id, Codec.json.encodeToString(Activity(id, "strength", start, zone.id, 2400, sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = start)), sets = sets)))
            }
            for (k in 0..20L) {
                val start = at(k * 7 + 3, 7); val id = "r$k"
                model.repo.put("activity", id, Codec.json.encodeToString(Activity(id, "run", start, zone.id, 1800 + (k % 4) * 300, distanceM = 5000.0 + (k % 4) * 1000,
                    sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = start)))))
            }
        }
        compose.waitUntil(20_000) { model.state.value.loaded && compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tour(config: String) {
        assumeTrue(System.getenv("GRID_TOUR") == "1")
        seed()
        tap("nav-health"); compose.waitUntil(30_000) { has("body-summary") || has("body-empty") }
        capture(config, "01-corps"); scrollDown(); capture(config, "01b-corps-bas")
        tap("space-tab-progress"); capture(config, "02-progres"); scrollDown(); capture(config, "02b-progres-bas")
        tap("nav-today"); tap("space-tab-thread"); capture(config, "03-fil"); scrollDown(); capture(config, "03b-fil-bas")
        tap("space-tab-story"); capture(config, "04-chapitres"); scrollDown(); capture(config, "04b-chapitres-bas")
        tap("nav-training"); tap("space-tab-exercises"); capture(config, "05-exercices")
        val row = SemanticsMatcher("fiche") { it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { null }?.startsWith("exercise-catalogue-") == true }
        compose.waitUntil(10_000) { compose.onAllNodes(row, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(row, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle(); capture(config, "06-fiche-exercice"); back()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Composer une séance").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Composer une séance").onFirst().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        capture(config, "07-studio"); back()
        tap("top-settings"); capture(config, "08-parametres"); scrollDown(); capture(config, "08b-parametres-bas"); scrollDown(); capture(config, "08c-parametres-fin"); back()
        tap("nav-map"); capture(config, "09-explorer")
    }

    @Test fun light() = tour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = tour("sombre")
    @Test @Config(fontScale = 2f) fun large() = tour("grand")
}

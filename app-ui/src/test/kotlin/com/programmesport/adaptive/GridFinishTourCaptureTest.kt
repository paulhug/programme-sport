package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.robolectric.shadows.ShadowDialog
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.anatomy.MuscleRole
import java.io.File
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.json.JSONObject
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
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private var lastDiagnosticScroll: JSONObject? = null
    private val zone = ZoneId.systemDefault()
    private val today = java.time.LocalDate.now(zone)
    private fun at(daysAgo: Long, h: Int) = today.minusDays(daysAgo).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun capture(config: String, name: String, diagnostic: JSONObject? = null) {
        compose.waitForIdle(); Thread.sleep(300); compose.waitForIdle()
        val studio = name == "07-studio"
        if (studio) compose.awaitOrDump("Studio dialog laid out before exporting its actual window", 10_000) {
            val decor = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView
            has("studio") && decor != null && decor.isAttachedToWindow && decor.isLaidOut && decor.width > 0 && decor.height > 0
        }
        val dir = File("build/screenshots/grid").apply { check(isDirectory || mkdirs()) }
        // A background-produced figure can publish between captureToImage's frames.
        // Discard a mismatched sample; never pair its pixels with another tree.
        val captureDeadline = System.nanoTime() + 10_000_000_000L
        repeat(3) { attempt ->
            check(System.nanoTime() < captureDeadline) { "Export root did not settle within the capture window" }
            // Pin one semantic root for both artifacts; merged/unmerged root ordering may differ.
            val roots = compose.onAllNodes(if (studio) isRoot() and hasAnyDescendant(hasTestTag("studio")) else isRoot(), useUnmergedTree = true)
            val id = if (studio) roots.fetchSemanticsNodes().single().id else roots.fetchSemanticsNodes().last().id
            val rootMatcher = if (studio) isRoot() and hasAnyDescendant(hasTestTag("studio"))
                else isRoot() and SemanticsMatcher("pinned export root $id") { it.id == id }
            val root = compose.onNode(rootMatcher, useUnmergedTree = true)
            check(root.fetchSemanticsNode().id == id) { "Export window root changed before capture" }
            val beforeReadStart = if (diagnostic != null) System.nanoTime() else 0L
            val before = root.printToString(maxDepth = 40)
            val beforeReadEnd = if (diagnostic != null) System.nanoTime() else 0L
            val rootBounds = root.fetchSemanticsNode().boundsInRoot
            val studioDialog = if (studio) requireNotNull(ShadowDialog.getLatestDialog()).also { check(it.isShowing) } else null
            val pixelReadStart = if (diagnostic != null) System.nanoTime() else 0L
            val bitmap = if (studio) {
                // captureToImage can expose the Activity behind a Dialog under Robolectric.
                // Draw the real, already-laid-out Dialog decor on Main; never substitute a mock image.
                lateinit var drawn: Bitmap
                compose.runOnIdle {
                    val dialog = requireNotNull(studioDialog)
                    check(ShadowDialog.getLatestDialog() === dialog && dialog.isShowing)
                    val decor = requireNotNull(dialog.window).decorView
                    check(decor.isAttachedToWindow && decor.isLaidOut && decor.width > 0 && decor.height > 0)
                    check(kotlin.math.abs(rootBounds.width - decor.width) <= 1 && kotlin.math.abs(rootBounds.height - decor.height) <= 1) {
                        "Studio semantic root does not match the actual Dialog window bounds"
                    }
                    val frame = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
                    try { decor.draw(android.graphics.Canvas(frame)); drawn = frame }
                    catch (failure: Throwable) { frame.recycle(); throw failure }
                }
                drawn
            } else root.captureToImage().asAndroidBitmap()
            val pixelReadEnd = if (diagnostic != null) System.nanoTime() else 0L
            try {
                val afterReadStart = if (diagnostic != null) System.nanoTime() else 0L
                val after = root.printToString(maxDepth = 40)
                val afterReadEnd = if (diagnostic != null) System.nanoTime() else 0L
                if (studio) check(ShadowDialog.getLatestDialog() === studioDialog && studioDialog?.isShowing == true)
                val afterNode = root.fetchSemanticsNode()
                val stable = before == after && afterNode.id == id && afterNode.boundsInRoot == rootBounds
                diagnostic?.let { context ->
                    val traceDir = File(System.getProperty("java.io.tmpdir"), "grid-exercise-diagnostic")
                    check(traceDir.isDirectory)
                    fun hash(text: String) = java.security.MessageDigest.getInstance("SHA-256")
                        .digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
                    fun observed(tree: String) = JSONObject()
                        .put("preparingPositionsTextPresent", tree.contains("Préparation des positions"))
                        .put("stopAnimationActionTextPresent", tree.contains("Arrêter l’animation"))
                        .put("startAnimationActionTextPresent", tree.contains("Animer les positions"))
                    val stem = "attempt-${attempt + 1}"
                    File(traceDir, "$stem.before.txt").writeText(before)
                    File(traceDir, "$stem.after.txt").writeText(after)
                    File(traceDir, "$stem.json").writeText(JSONObject()
                        .put("context", context).put("attempt", attempt + 1)
                        .put("beforeReadStartNs", beforeReadStart).put("beforeReadEndNs", beforeReadEnd)
                        .put("pixelReadStartNs", pixelReadStart).put("pixelReadEndNs", pixelReadEnd)
                        .put("afterReadStartNs", afterReadStart).put("afterReadEndNs", afterReadEnd)
                        .put("rootIdBefore", id).put("rootIdAfter", afterNode.id)
                        .put("rootBoundsBefore", rootBounds.toString()).put("rootBoundsAfter", afterNode.boundsInRoot.toString())
                        .put("beforeSha256", hash(before)).put("afterSha256", hash(after))
                        .put("beforeObserved", observed(before)).put("afterObserved", observed(after))
                        .put("strictPairStable", stable)
                        .put("pixelArtifactCandidate", if (stable) "$config-$name.png" else "$config-$name-rejected-${attempt + 1}.png")
                        .put("limits", "Active diagnostic adds clock/serialization and file IO; semantic markers are observations, not internal loading/animation state.")
                        .toString())
                }
                if (!stable) {
                    // Preserve rejected evidence separately; it is never the admitted PNG/tree pair.
                    val rejected = "$config-$name-rejected-${attempt + 1}"
                    File(dir, "$rejected.before.txt").writeText(before)
                    File(dir, "$rejected.after.txt").writeText(after)
                    File(dir, "$rejected.bounds.txt").writeText("id=$id afterId=${afterNode.id} before=$rootBounds after=${afterNode.boundsInRoot}")
                    File(dir, "$rejected.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    check(attempt < 2 && System.nanoTime() < captureDeadline) {
                        "Export root changed during capture; refusing a mismatched PNG/tree pair"
                    }
                    compose.waitForIdle()
                    return@repeat
                }
                check(System.nanoTime() < captureDeadline) { "Stable export arrived after the capture window" }
                File(dir, "$config-$name.png").outputStream().use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                }
                File(dir, "$config-$name.txt").writeText(after)
                return
            } finally { bitmap.recycle() }
        }
        error("Export root did not produce a stable PNG/tree pair")
    }

    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.waitUntil(15_000) { has(tag) }
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle(); Thread.sleep(400); compose.waitForIdle()
    }
    private fun scrollDown() {
        val vertical = SemanticsMatcher("vertical content scroller") { node ->
            node.config.contains(SemanticsProperties.VerticalScrollAxisRange) && node.config.contains(SemanticsActions.ScrollBy)
        }
        val nodes = compose.onAllNodes(vertical, useUnmergedTree = true).fetchSemanticsNodes()
            .filter { it.boundsInRoot.width > 1 && it.boundsInRoot.height > 1 }
        val node = nodes.maxByOrNull { it.boundsInRoot.width * it.boundsInRoot.height } ?: return
        val range = node.config[SemanticsProperties.VerticalScrollAxisRange]
        val before = range.value()
        if (before >= range.maxValue()) return // The entire content fits, or its end is already visible.
        val target = compose.onNode(SemanticsMatcher("content scroll root ${node.id}") { it.id == node.id }, useUnmergedTree = true)
        // Coordinates are local to the actual visible content, never the root's bottom dock.
        target.performTouchInput { swipeUp(startY = bottom * .85f, endY = top + bottom * .15f) }
        compose.awaitOrDump("content scroller advanced before lower-viewport export", 10_000) {
            target.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value() > before
        }
        if (System.getenv("GRID_EXERCISE_DIAGNOSTIC") == "1") {
            val current = target.fetchSemanticsNode()
            val afterRange = current.config[SemanticsProperties.VerticalScrollAxisRange]
            lastDiagnosticScroll = JSONObject().put("observedReturnedNs", System.nanoTime())
                .put("action", "fixture swipeUp").put("nodeId", current.id)
                .put("valueBefore", before).put("valueAfter", afterRange.value()).put("maxAfter", afterRange.maxValue())
        }
    }

    private fun writeScrollProbe(config: String, phase: String, node: androidx.compose.ui.semantics.SemanticsNode) {
        val range = node.config[SemanticsProperties.VerticalScrollAxisRange]
        val probe = JSONObject().put("config", config).put("phase", phase).put("nodeId", node.id)
            .put("bounds", node.boundsInRoot.toString()).put("value", range.value()).put("max", range.maxValue())
        File.createTempFile("grid-$config-$phase-", ".json", File(System.getProperty("java.io.tmpdir")))
            .writeText(probe.toString())
    }

    private fun scrollSettingsToActualEnd(config: String) {
        val vertical = SemanticsMatcher("settings content scroll owner") {
            it.config.contains(SemanticsProperties.VerticalScrollAxisRange) && it.config.contains(SemanticsActions.ScrollBy)
        }
        val node = compose.onAllNodes(vertical, useUnmergedTree = true).fetchSemanticsNodes()
            .filter { it.boundsInRoot.width > 1 && it.boundsInRoot.height > 1 }
            .maxByOrNull { it.boundsInRoot.width * it.boundsInRoot.height }
            ?: error("Settings content scroller absent")
        val target = compose.onNode(SemanticsMatcher("settings scroll owner ${node.id}") { it.id == node.id }, useUnmergedTree = true)
        writeScrollProbe(config, "settings-before-end", node)
        val range = node.config[SemanticsProperties.VerticalScrollAxisRange]
        val remaining = range.maxValue() - range.value()
        if (remaining > 0) target.performSemanticsAction(SemanticsActions.ScrollBy) { scroll ->
            check(scroll(0f, remaining)) { "Settings refused its real ScrollBy action" }
        }
        compose.awaitOrDump("actual settings end before final export", 10_000) {
            val current = target.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            kotlin.math.abs(current.maxValue() - current.value()) <= 1f
        }
        writeScrollProbe(config, "settings-after-end", target.fetchSemanticsNode())
    }

    private fun checkLargeStudioAddReachable(config: String) {
        val target = compose.onNodeWithTag("studio-tab-COMPOSE", useUnmergedTree = true)
        target.performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        val owner = compose.onAllNodes(SemanticsMatcher("Studio content scroll owner") {
            it.config.contains(SemanticsProperties.VerticalScrollAxisRange) &&
                it.config.contains(SemanticsActions.ScrollBy)
        } and hasAnyDescendant(hasTestTag("studio-tab-COMPOSE")), useUnmergedTree = true)
            .fetchSemanticsNodes().single()
        val bounds = target.fetchSemanticsNode().boundsInRoot
        check(bounds.top >= owner.boundsInRoot.top && bounds.bottom <= owner.boundsInRoot.bottom) {
            "Studio add action is not fully inside its actual scroll viewport"
        }
        writeScrollProbe(config, "studio-add-reached", owner)
        val value = owner.config[SemanticsProperties.VerticalScrollAxisRange].value()
        if (value > 0) compose.onNode(SemanticsMatcher("Studio scroll owner ${owner.id}") { it.id == owner.id }, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> check(scroll(0f, -value)) }
        compose.waitForIdle()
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
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.waitUntil(20_000) { model.state.value.loaded && compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tour(config: String) {
        assumeTrue(System.getenv("GRID_TOUR") == "1")
        if (config == "grand-sombre") {
            val actual = compose.activity.resources.configuration
            check(actual.fontScale == 2f && actual.screenWidthDp == 360 &&
                (actual.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES) {
                "Expected real 360dp / fontScale2 / night resource configuration"
            }
            File.createTempFile("grid-$config-configuration-", ".json", File(System.getProperty("java.io.tmpdir")))
                .writeText(JSONObject().put("config", config).put("fontScale", actual.fontScale)
                    .put("screenWidthDp", actual.screenWidthDp).put("uiMode", actual.uiMode)
                    .put("limits", "Activity resources; individual components can retain explicit local font caps").toString())
        }
        seed()
        tap("nav-health"); compose.waitUntil(30_000) { has("body-summary") || has("body-empty") }
        capture(config, "01-corps"); scrollDown(); capture(config, "01b-corps-bas")
        tap("space-tab-progress"); capture(config, "02-progres"); scrollDown(); capture(config, "02b-progres-bas")
        tap("nav-today"); tap("space-tab-thread"); capture(config, "03-fil"); scrollDown(); capture(config, "03b-fil-bas")
        tap("space-tab-story"); capture(config, "04-chapitres"); scrollDown(); capture(config, "04b-chapitres-bas")
        tap("nav-training"); tap("space-tab-exercises"); capture(config, "05-exercices")
        val row = SemanticsMatcher("fiche") { it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { null }?.startsWith("exercise-catalogue-") == true }
        compose.waitUntil(10_000) { compose.onAllNodes(row, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val traceExercise = config == "grand" && System.getenv("GRID_EXERCISE_DIAGNOSTIC") == "1"
        val selectedRow = compose.onAllNodes(row, useUnmergedTree = true).onFirst()
        val selectedTag = if (traceExercise) selectedRow.fetchSemanticsNode().config[SemanticsProperties.TestTag] else null
        val clickStart = if (traceExercise) System.nanoTime() else 0L
        selectedRow.performSemanticsAction(SemanticsActions.OnClick)
        val clickReturned = if (traceExercise) System.nanoTime() else 0L
        compose.waitForIdle()
        val exerciseDiagnostic = if (traceExercise) {
            val traceDir = File(System.getProperty("java.io.tmpdir"), "grid-exercise-diagnostic")
            check(!traceDir.exists() && traceDir.mkdirs()) { "Never overwrite an earlier diagnostic" }
            val actual = compose.activity.resources.configuration
            check(actual.fontScale == 2f && actual.screenWidthDp == 360)
            JSONObject().put("scenario", "original-large-tour-instrumented-phase06")
                .put("fontScale", actual.fontScale).put("widthDp", actual.screenWidthDp).put("uiMode", actual.uiMode)
                .put("selectedCatalogueTag", selectedTag).put("lastAction", "exercise catalogue OnClick")
                .put("lastActionStartNs", clickStart).put("lastActionReturnedNs", clickReturned)
                .put("fixtureScrollActionsAfterOpen", 0).put("fixtureAnimationActionsAfterOpen", 0)
                .put("priorScope", "Original large tour phases01..05 retained; diagnostic only06")
                .put("lastPriorFixtureScroll", lastDiagnosticScroll ?: JSONObject.NULL)
                .put("sheetIdentityScope", "Semantic root id/bounds per attempt, not retained composition identity")
                .also { File(traceDir, "scenario.json").writeText(it.toString()) }
        } else null
        capture(config, "06-fiche-exercice", exerciseDiagnostic); back()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Composer une séance").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Composer une séance").onFirst().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        if (config == "grand-sombre") checkLargeStudioAddReachable(config)
        capture(config, "07-studio"); back()
        tap("top-settings"); capture(config, "08-parametres"); scrollDown(); capture(config, "08b-parametres-bas"); scrollSettingsToActualEnd(config); capture(config, "08c-parametres-fin"); back()
        tap("nav-map"); capture(config, "09-explorer")
    }

    /** One-scene discriminator; this is not the 15-screen tour or a physical rendering verdict. */
    @Test @Config(fontScale = 2f)
    fun largeExerciseCaptureDiscriminator() {
        assumeTrue(System.getenv("GRID_TOUR") == "1")
        val traceDir = File(System.getProperty("java.io.tmpdir"), "grid-exercise-diagnostic")
        check(!traceDir.exists() && traceDir.mkdirs()) { "Never overwrite an earlier diagnostic" }
        val actual = compose.activity.resources.configuration
        check(actual.fontScale == 2f && actual.screenWidthDp == 360)
        seed(); tap("nav-training"); tap("space-tab-exercises")
        val row = SemanticsMatcher("exercise catalogue row") {
            it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("exercise-catalogue-") == true
        }
        compose.awaitOrDump("actual catalogue row before single-scene capture", 10_000) {
            compose.onAllNodes(row, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        val target = compose.onAllNodes(row, useUnmergedTree = true).onFirst()
        val selectedTag = target.fetchSemanticsNode().config[SemanticsProperties.TestTag]
        val clickStart = System.nanoTime()
        target.performSemanticsAction(SemanticsActions.OnClick)
        val clickReturned = System.nanoTime()
        val context = JSONObject().put("scenario", "06-fiche-exercice-only-large")
            .put("fontScale", actual.fontScale).put("widthDp", actual.screenWidthDp).put("uiMode", actual.uiMode)
            .put("selectedCatalogueTag", selectedTag).put("lastAction", "exercise catalogue OnClick")
            .put("lastActionStartNs", clickStart).put("lastActionReturnedNs", clickReturned)
            .put("fixtureScrollActionsAfterOpen", 0).put("fixtureAnimationActionsAfterOpen", 0)
            .put("sheetIdentityScope", "Semantic root id/bounds per attempt; no assertion of Android Dialog or retained composition identity")
        File(traceDir, "scenario.json").writeText(context.toString())
        capture("grand-cible", "06-fiche-exercice", context)
    }

    @Test fun light() = tour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = tour("sombre")
    @Test @Config(fontScale = 2f) fun large() = tour("grand")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night", fontScale = 2f)
    fun largeDark() = tour("grand-sombre")
}

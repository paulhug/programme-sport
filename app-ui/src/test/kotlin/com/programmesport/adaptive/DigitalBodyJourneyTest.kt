package com.programmesport.adaptive

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.anatomy.MuscleRole
import java.io.File
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P7 dans l'application réelle : le Corps numérique traverse deux ans de séances réelles, change de couche, compare
 * avec la période d'avant, ouvre l'histoire d'une région, et chaque écran ouvert depuis la région y ramène.
 * Captures : `BODY_TOUR=1`, dossier `BODY_OUT`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class DigitalBodyJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private var n = 0
    private fun capture(name: String) {
        if (System.getenv("BODY_TOUR") != "1") return
        compose.waitForIdle()
        val out = File(System.getenv("BODY_OUT") ?: "build/screenshots/corps").apply { mkdirs() }
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf { it.isShowing && has("region-sheet") }?.window?.decorView
        val bitmap = if (dialog != null && dialog.width > 0) Bitmap.createBitmap(dialog.width, dialog.height, Bitmap.Config.ARGB_8888).also {
            it.eraseColor(android.graphics.Color.BLACK); dialog.draw(android.graphics.Canvas(it)) }
            else compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        File(out, "%02d-%s.png".format(++n, name)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun await(tag: String, ms: Long = 30_000) {
        compose.revealBodyTag(tag)
        compose.awaitOrDump(tag, ms) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun click(tag: String) {
        await(tag)
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        if (listOf("body-layer-", "body-span-", "body-window-", "body-voyage-").any(tag::startsWith))
            compose.awaitOrDump("commandes après nouvelle première image") { has("body-details") }
    }
    private fun firstTag(prefix: String) = compose.onAllNodes(SemanticsMatcher("tag $prefix") { it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(prefix) == true },
        useUnmergedTree = true).fetchSemanticsNodes().first().config[SemanticsProperties.TestTag]
    private fun scrollToRegionTag(prefix: String): String {
        await("region-exposure")
        val matcher = SemanticsMatcher("region row $prefix") {
            it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(prefix) == true
        }
        compose.onNodeWithTag("region-history").performScrollToNode(matcher)
        return firstTag(prefix)
    }
    private fun customActions(tag: String): List<androidx.compose.ui.semantics.CustomAccessibilityAction> {
        await(tag)
        return compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
            .first { SemanticsActions.CustomActions in it.config }.config[SemanticsActions.CustomActions]
    }
    private fun assertTouchableSemantics(tag: String) {
        val node = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
            .first { SemanticsActions.CustomActions in it.config }
        assertEquals(Role.Button, node.config[SemanticsProperties.Role])
        assertTrue(node.config[SemanticsProperties.ContentDescription].isNotEmpty())
    }

    private val zone = ZoneId.systemDefault()
    private val today = java.time.LocalDate.now(zone)
    private fun at(daysAgo: Long, h: Int) = today.minusDays(daysAgo).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
    private fun mapped() = vm().pack.exercises.first { e -> TodayAnatomy.shared.catalog[e.id]?.muscles?.containsValue(MuscleRole.PRIMARY) == true }

    private fun seed(years: Boolean, pain: Boolean = false) {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        val ex = mapped()
        val painZone = TodayAnatomy.shared.catalog[ex.id]!!.muscles.keys.first().value
        if (years) compose.repositoryFixture {
            // Deux ans : une séance de force tous les 10 jours, charge qui monte doucement.
            for (k in 0..72L) {
                val start = at(k * 10 + 1, 18); val id = "s$k"; val kg = 40.0 + (72 - k) * .5
                val sets = (1..3).map { i -> SetResult("$id-$i", "st", ex.id, Block.MAIN, i, start + i * 240_000L, Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 8) }
                val plan = Plan("p$k", "Force bas du corps", "strength", listOf(Step("st", ex.id, Block.MAIN, 3, 8, rest = 120, instruction = "", purpose = "")))
                model.repo.put("session", id, Codec.json.encodeToString(Session(id, plan, start, null, actual = sets, finished = start + 2_400_000L)))
                model.repo.put("activity", id, Codec.json.encodeToString(Activity(id, "strength", start, zone.id, 2400, sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = start)), sets = sets)))
            }
            if (pain) model.repo.put("pain", "p", Codec.json.encodeToString(Pain("p", painZone, "gauche", 4,
                at(3, 10), "séance", setOf("no_heavy"))))
        }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
        compose.onNodeWithTag("nav-health").performClick(); compose.waitForIdle()
        // La scène est calculée quand son résumé, ou sa phrase d'absence quand les deux disent la même chose, est affiché.
        await("digital-body"); compose.awaitOrDump("scène du corps", 30_000) { has("body-summary") || has("body-empty") }
    }

    private fun journey(prefix: String) {
        seed(years = true, pain = true)
        assertTrue(has("space-tab-digital"))
        await("body-honesty")
        compose.onNodeWithTag("body-honesty", useUnmergedTree = true).assertTextContains("Pas une fatigue", substring = true)
        capture("$prefix-corps-semaine")
        // Le temps : un mois, comparé au mois d'avant ; puis on remonte d'une période.
        click("body-span-MONTH"); click("body-compare")
        compose.revealFirstBodyReading()
        compose.awaitOrDump("une évolution est dite", 20_000) { compose.onAllNodes(SemanticsMatcher("change") { it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("body-region-change-") == true }, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.revealBodyTag("body-compare")
        capture("$prefix-corps-mois-compare")
        val label = compose.onNodeWithTag("body-window-label", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        click("body-window-previous")
        assertNotEquals(label, compose.onNodeWithTag("body-window-label", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].first().text)
        click("body-span-ALL"); compose.onNodeWithTag("body-window-label", useUnmergedTree = true).assertTextEquals("Depuis le début")
        compose.assertNoBodyNodes(hasText("nouveau", substring = true))
        // Les couches : charges déclarées, mobilité jamais inventée, douleurs déclarées.
        click("body-layer-LOADS"); compose.onNodeWithTag("body-honesty", useUnmergedTree = true).assertTextContains("Pas une force mesurée", substring = true)
        compose.revealFirstBodyReading()
        compose.awaitOrDump("couche charges", 20_000) { compose.onAllNodesWithText("exercice chargé", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.revealBodyTag("body-layer-LOADS")
        capture("$prefix-corps-charges")
        click("body-layer-MOBILITY")
        compose.awaitOrDump("couche mobilité", 20_000) { compose.onAllNodesWithText("pas les résultats des tests", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        click("body-layer-PAIN")
        compose.revealFirstBodyReading()
        compose.awaitOrDump("couche douleurs", 20_000) { compose.onAllNodesWithText("douleur déclarée", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.revealBodyTag("body-layer-PAIN")
        capture("$prefix-corps-douleurs")
        // Une région → son histoire → une fiche exercice → retour à la région.
        click("body-layer-LOAD")
        compose.revealFirstBodyReading()
        compose.awaitOrDump("régions de la sollicitation", 20_000) { compose.onAllNodes(SemanticsMatcher("région") { n -> n.config.getOrElseNullable(SemanticsProperties.TestTag) { null }
            ?.let { it.startsWith("body-region-") && !it.startsWith("body-region-change-") } == true }, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val region = compose.onAllNodes(SemanticsMatcher("région") { n -> n.config.getOrElseNullable(SemanticsProperties.TestTag) { null }
            ?.let { it.startsWith("body-region-") && !it.startsWith("body-region-change-") } == true }, useUnmergedTree = true)
            .fetchSemanticsNodes().first().config[SemanticsProperties.TestTag]
        click(region); await("region-sheet"); await("region-title"); await("region-exposure")
        capture("$prefix-region-histoire")
        click(scrollToRegionTag("region-exercise-"))
        await("return-from-exercise")
        compose.activity.onBackPressedDispatcher.onBackPressed(); compose.waitForIdle()
        await("region-sheet")
        // Et une séance → son bilan → retour à la région.
        click(scrollToRegionTag("region-session-"))
        await("training-recap")
        // Le bilan est une fenêtre de dialogue : on le ferme par son bouton, comme le ferait le retour du système.
        compose.onNodeWithText("Fermer").performScrollTo().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        await("region-sheet")
        // Le retour du système referme la région elle-même.
        compose.activity.onBackPressedDispatcher.onBackPressed(); compose.waitForIdle()
    }

    @Test fun twoYearsOfBodyAreTraversedAndEveryOpeningReturnsToTheRegion() = journey("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = journey("sombre")
    @Test @Config(fontScale = 2f) fun large() = journey("grand")

    @Test fun anEmptyJournalLightsNothingAndSaysSo() {
        seed(years = false)
        await("body-empty")
        compose.onNodeWithTag("body-empty", useUnmergedTree = true).assertTextContains("Ton corps s'allumera après ta première séance.", substring = true)
        click("body-layer-PAIN")
        compose.awaitOrDump("couche douleurs", 20_000) { compose.onAllNodesWithText("Aucune douleur déclarée", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        capture("clair-corps-vide")
    }

    @Test fun regionsAndLayersExposeOpenAndAskTalkBackActions() {
        seed(years = true)
        val layer = "body-layer-MOBILITY"
        assertTrue(customActions(layer).map { it.label }.containsAll(listOf("Ouvrir", "Demander")))
        assertTouchableSemantics(layer)
        compose.revealFirstBodyReading()
        compose.awaitOrDump("régions calculées") { compose.onAllNodes(SemanticsMatcher("région") { it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("body-region-") == true }, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val region = firstTag("body-region-")
        assertTrue(customActions(region).map { it.label }.containsAll(listOf("Ouvrir", "Demander")))
        assertTouchableSemantics(region)
    }

    @Test fun reducedMotionKeepsTheBodyReadable() {
        Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try { seed(years = true); await("digital-body-figure"); click("body-span-YEAR"); await("body-summary") }
        finally { Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    }
}

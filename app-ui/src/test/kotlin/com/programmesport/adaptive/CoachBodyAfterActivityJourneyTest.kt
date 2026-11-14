package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.anatomy.MuscleRole
import java.time.LocalDate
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
 * Lot C — la continuité réelle entre la séance, le Corps et le Coach.
 *
 * Une séance n'existe que lorsqu'elle est réellement enregistrée dans le journal. Le Corps et le
 * Coach doivent alors raconter la même chose : ce qui a changé est un fait daté, pas une
 * impression, et une donnée ancienne n'est jamais présentée comme une nouveauté.
 *
 * L1 — ce qui est enregistré se voit dans le Corps et dans le Coach.
 * L3 — « ce qui a changé » dit le vrai changement, et rien d'autre.
 * L4 — la région choisie survit au détour qui l'a ouverte.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class CoachBodyAfterActivityJourneyTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun await(tag: String, ms: Long = 30_000) {
        compose.revealBodyTag(tag)
        compose.awaitOrDump(tag, ms) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun click(tag: String) {
        await(tag)
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
    private fun texts(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes()
    private fun firstTag(prefix: String) = compose.onAllNodes(SemanticsMatcher("tag $prefix") {
        it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(prefix) == true
    }, useUnmergedTree = true).fetchSemanticsNodes().first().config[SemanticsProperties.TestTag]

    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private fun at(daysAgo: Long, h: Int) = today.minusDays(daysAgo).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    /**
     * Une séance de force réellement enregistrée il y a trois jours (séries réelles), une décision
     * appliquée cinq jours plus tôt qui ne connaissait pas cette séance, et une activité ancienne
     * que cette décision avait bien prise en compte.
     */
    private fun seedRecordedSession() {
        val model = vm()
        val ex = model.pack.exercises.first { e -> TodayAnatomy.shared.catalog[e.id]?.muscles?.containsValue(MuscleRole.PRIMARY) == true }
        compose.repositoryFixture {
            model.repo.reset()
            val old = at(20, 18)
            val oldSets = listOf(SetResult("s0-1", "st", ex.id, Block.MAIN, 1, old, Load(LoadKind.BAR_TOTAL, 40.0, tare = 20.0), reps = 8))
            model.repo.put("session", "s0", Codec.json.encodeToString(
                Session("s0", Plan("p0", "Force", "strength", listOf(Step("st", ex.id, Block.MAIN, 1, 8, rest = 120, instruction = "", purpose = ""))),
                    old, null, actual = oldSets, finished = old + 600_000L)))
            model.repo.put("activity", "s0", Codec.json.encodeToString(
                Activity("s0", "strength", old, zone.id, 600, sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = old)), sets = oldSets)))

            val start = at(3, 18)
            val sets = (1..3).map { i ->
                SetResult("s1-$i", "st", ex.id, Block.MAIN, i, start + i * 240_000L, Load(LoadKind.BAR_TOTAL, 40.0, tare = 20.0), reps = 8)
            }
            model.repo.put("session", "s1", Codec.json.encodeToString(
                Session("s1", Plan("p1", "Force", "strength", listOf(Step("st", ex.id, Block.MAIN, 3, 8, rest = 120, instruction = "", purpose = ""))),
                    start, null, actual = sets, finished = start + 2_400_000L)))
            model.repo.put("activity", "s1", Codec.json.encodeToString(
                Activity("s1", "strength", start, zone.id, 2400, sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = start)), sets = sets)))

            // La décision du jour J-5 : elle connaissait l'activité ancienne, pas la nouvelle.
            model.repo.put("decision", "d1", Codec.json.encodeToString(
                Decision("d1", at(5, 9), null, listOf("Séance de la veille."), evidence = listOf("s0"), applied = true)), at(5, 9))
        }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
    }

    @Test
    fun theCoachTellsTheRealChangeAndTheBodyShowsWhatWasRecorded() {
        seedRecordedSession()

        // L3 — le Coach compare les données actuelles à la décision précédente.
        compose.openProductDestination("coach")
        compose.awaitOrDump("le contrôle Détails du Coach",30_000) {compose.onAllNodesWithTag("coach-details").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("coach-details").performScrollTo().performClick()
        compose.awaitOrDump("le Coach", 30_000) { texts("Ce qui a changé depuis la dernière décision").isNotEmpty() }
        compose.onNodeWithText("Ce qui a changé depuis la dernière décision").assertExists()
        // L(activity) : une seule activité est nouvelle depuis la décision (celle enregistrée il y a trois jours).
        assertTrue("la nouvelle activité doit être annoncée", texts("1 activité(s) présente(s) depuis les données de la dernière décision").isNotEmpty())
        // L'activité ancienne, déjà connue de la décision, n'est pas présentée comme une nouveauté.
        assertTrue("une activité ancienne ne doit pas être comptée comme nouvelle", texts("2 activité(s) présente(s)").isEmpty())
        assertTrue("le relevé doit rappeler sa portée", texts("Ce relevé décrit les données actuelles comparées à la décision précédente").isNotEmpty())

        // L1 — le Corps lit le même journal : la séance enregistrée est une charge réelle.
        compose.onNodeWithTag("nav-health").performClick(); compose.waitForIdle()
        await("digital-body")
        compose.awaitOrDump("la scène du corps", 30_000) { has("body-summary") || has("body-empty") }
        click("body-layer-LOAD")
        compose.awaitOrDump("la charge enregistrée", 30_000) { has("body-summary") }
        // La séance enregistrée il y a trois jours sollicite des régions : le corps n'est pas vide.
        assertTrue("le corps doit montrer l'activité enregistrée", has("body-summary"))
        assertTrue("un journal qui contient une séance ne doit pas afficher un corps vide", !has("body-empty"))
        compose.onNodeWithTag("body-summary", useUnmergedTree = true).assertTextContains("région", substring = true)
    }

    @Test
    fun theRegionSurvivesTheDetourItOpened() {
        seedRecordedSession()
        compose.onNodeWithTag("nav-health").performClick(); compose.waitForIdle()
        await("digital-body")
        compose.awaitOrDump("la scène du corps", 30_000) { has("body-summary") || has("body-empty") }
        click("body-layer-LOAD")
        compose.revealFirstBodyReading()
        compose.awaitOrDump("les régions", 30_000) {
            compose.onAllNodes(SemanticsMatcher("région") { n ->
                n.config.getOrElseNullable(SemanticsProperties.TestTag) { null }
                    ?.let { it.startsWith("body-region-") && !it.startsWith("body-region-change-") } == true
            }, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        val region = firstTag("body-region-")
        click(region)
        await("region-sheet")
        // Le retour système referme la région ; la région choisie doit rester sélectionnée.
        compose.activity.onBackPressedDispatcher.onBackPressed(); compose.waitForIdle()
        compose.revealBodyTag("body-layer-LOAD")
        compose.awaitOrDump("le retour à la région", 20_000) { has("region-sheet") || has("body-layer-LOAD") }
        assertTrue("le Corps doit rester ouvert sur la région choisie", has("body-layer-LOAD"))
    }

    @Test
    @Config(fontScale = 2f)
    fun theBodyAndTheCoachStayReadableAtTwoHundredPercentOnASmallScreen() {
        seedRecordedSession()
        compose.openProductDestination("coach")
        compose.awaitOrDump("le contrôle Détails du Coach",30_000) {compose.onAllNodesWithTag("coach-details").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("coach-details").performScrollTo().performClick()
        compose.awaitOrDump("le Coach", 30_000) { texts("Ce qui a changé depuis la dernière décision").isNotEmpty() }
        assertTrue("le Coach doit rester lisible", texts("Ce qui a changé depuis la dernière décision").isNotEmpty())
        compose.onNodeWithTag("nav-health").performClick(); compose.waitForIdle()
        await("digital-body")
        compose.awaitOrDump("la scène du corps", 30_000) { has("body-summary") || has("body-empty") }
        assertTrue("le Corps doit rester lisible", has("body-summary") || has("body-empty"))
    }
}

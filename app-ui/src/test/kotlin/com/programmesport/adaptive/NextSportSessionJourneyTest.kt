package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/**
 * #300 — lot C : le parcours de bout en bout de « Ma séance suivante, réellement adaptée ».
 *
 * Une séance RÉELLEMENT écrite dans le journal — une série CHARGÉE et une série AU POIDS DU
 * CORPS — puis son bilan, puis « Et maintenant », puis la prochaine proposition détaillée :
 * la demande (30, 45, 60), la durée RÉELLE du contenu, la durée observée (inconnue quand elle
 * n'est pas mesurée), l'écart dit et le contenu complet.
 *
 * Le parcours ne demande jamais à la personne de deviner : ce qui est assertions vient du
 * journal et du moteur, pas d'un texte saisi à la main.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class NextSportSessionJourneyTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }

    private val zone: ZoneId = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private fun at(daysAgo: Long, h: Int) =
        today.minusDays(daysAgo).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun has(tag: String) =
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun await(tag: String, ms: Long = 30_000) = compose.awaitOrDump(tag, ms) { has(tag) }

    private fun text(tag: String): String = compose.onAllNodesWithTag(tag, useUnmergedTree = true)
        .fetchSemanticsNodes().first().config[SemanticsProperties.Text].joinToString(" ") { it.text }

    private fun tap(tag: String) {
        await(tag)
        val node = compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst()
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performTouchInput { click() }
        compose.waitForIdle()
    }

    /**
     * Une séance écrite : une série CHARGÉE (40 kg au total, barre comprise) et une série AU
     * POIDS DU CORPS, puis l'activité correspondante — le journal porte les deux faits.
     */
    private fun seedDoneSession(withSets: Boolean = true) {
        val model = vm()
        compose.repositoryFixture {
            model.repo.reset()
            val start = at(1, 18)
            val plan = Plan(
                "p1", "Force", "strength",
                listOf(
                    Step("st-1", "squat", Block.MAIN, 2, 8, rest = 120, instruction = "", purpose = ""),
                    Step("st-2", "wall_pushup", Block.MAIN, 2, 10, rest = 60, instruction = "", purpose = ""),
                ),
            )
            val sets = if (withSets) listOf(
                SetResult("r1", "st-1", "squat", Block.MAIN, 1, start, Load(LoadKind.BAR_TOTAL, 40.0, tare = 20.0), reps = 8),
                SetResult("r2", "st-2", "wall_pushup", Block.MAIN, 1, start + 180_000L, Load(LoadKind.BODYWEIGHT), reps = 10),
            ) else emptyList()
            model.repo.put("session", "s1", Codec.json.encodeToString(
                Session("s1", plan, start, null, stage = Stage.COMPLETE, actual = sets,
                    done = setOf("st-1", "st-2"), finished = start + 1_800_000L)))
            model.repo.put("activity", "s1", Codec.json.encodeToString(
                Activity("s1", "strength", start, zone.id, 1_800L,
                    sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = start)), sets = sets)))
        }
        compose.awaitOrDump("le journal chargé", 20_000) {
            vm().state.value.loaded && vm().state.value.sessions.size == 1
        }
    }

    private fun nextSessionJourney() {
        seedDoneSession()
        compose.openProductDestination("training")
        await("training-home-recent-s1")
        tap("training-home-recent-s1")

        // « Et maintenant » : la suite sportive est là, calculée sur le réalisé.
        await("next-sport-session", 60_000)

        // Ce qui a été fait : les séries réellement faites, la charge et le poids du corps.
        val done = text("next-sport-session-done")
        assertTrue(done, done.contains("2 séries faites sur 4"))

        // Les trois durées demandables sont offertes.
        assertTrue(has("next-sport-session-choice-30"))
        assertTrue(has("next-sport-session-choice-45"))
        assertTrue(has("next-sport-session-choice-60"))

        // La DEMANDE et la durée RÉELLE du contenu ne sont jamais confondues.
        val request = text("next-sport-session-requested")
        assertTrue(request, request.contains("45 min demandées"))
        assertTrue(request, request.contains("min en tout"))

        // La durée OBSERVÉE reste inconnue quand elle n'est pas mesurée : jamais un chiffre deviné.
        assertTrue(text("next-sport-session-observed").contains("durée non mesurée"))

        // Le contenu complet est présent, bloc par bloc.
        await("next-sport-session-blocks")

        // Changer de durée ne réécrit rien : la demande affichée change, le reste reste vrai.
        val model = vm()
        val before = compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "raw_activity", "goal", "test", "observation", "pain", "engagement") } }
        tap("next-sport-session-choice-60")
        assertTrue(text("next-sport-session-requested").contains("60 min demandées"))
        assertEquals(before, compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "raw_activity", "goal", "test", "observation", "pain", "engagement") } })

        // La fermeture rend l'accueil : le bilan se referme, et la suite sportive disparaît avec lui.
        val close = compose.onAllNodesWithText("Fermer", useUnmergedTree = true).onFirst()
        runCatching { close.performScrollTo() }
        close.assertIsDisplayed().performTouchInput { click() }
        compose.waitForIdle()
        compose.awaitOrDump("le bilan refermé", 20_000) { !has("next-sport-session") }
        assertTrue(compose.onAllNodesWithTag("training-home-recent-s1", useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun uneSeanceEcritureOuvreLaProchaineSeanceAvecSesDurees() = nextSessionJourney()

    @Test
    @Config(fontScale = 2f)
    fun choisirSoixanteMinutesResteVisibleEtTouchableA360DpAvecTexte200PourCent() = nextSessionJourney()

    @Test
    fun selectedNextSessionOpensTheExistingPreviewWithoutStartingOrWritingIt() {
        seedDoneSession()
        val model = vm()
        compose.openProductDestination("training")
        tap("training-home-recent-s1")
        await("next-sport-session", 60_000)
        val before = compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "raw_activity", "goal", "test", "observation", "pain", "engagement") } }
        tap("next-sport-session-choice-60")
        compose.onNodeWithTag("next-sport-session-choice-60").assertIsSelected()
        assertTrue(text("next-sport-session-requested").contains("60 min demandées"))
        tap("next-sport-session-preview")
        await("training-preview")
        compose.onNodeWithTag("training-preview").performScrollTo().assertIsDisplayed()
        compose.awaitOrDump("le bilan a cédé sa place à l’aperçu") { !has("next-sport-session") }
        // This is the existing preview, not an implicit start or a P4 placement.
        assertFalse(has("training-live"))
        assertEquals(before, compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "raw_activity", "goal", "test", "observation", "pain", "engagement") } })
        tap("training-preview-close")
        compose.awaitOrDump("l’aperçu est refermé") { !has("training-preview") }
        assertEquals(before, compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "raw_activity", "goal", "test", "observation", "pain", "engagement") } })
    }

    @Test
    fun chosenBudgetStartsItsExactNextPlanAfterExplicitConfirmationWithoutAPlanningSlot() {
        seedDoneSession()
        val model = vm()
        compose.openProductDestination("training")
        tap("training-home-recent-s1")
        await("next-sport-session", 60_000)
        val rendered = model.state.value
        assertNull(rendered.settings.weeklyMinutes)
        val input = rendered.input(model.pack)
        val source = rendered.sessions.single { it.id == "s1" }
        tap("next-sport-session-choice-60")
        compose.onNodeWithTag("next-sport-session-choice-60").assertIsSelected()
        tap("next-sport-session-preview")
        await("training-preview")
        assertNull(model.state.value.live)
        assertEquals(1, model.state.value.sessions.size)
        tap("training-start")
        compose.awaitOrDump("la proposition choisie a réellement commencé", 30_000) {
            model.state.value.live != null && has("training-live")
        }
        val started = requireNotNull(model.state.value.live)
        val prefix = "next-sport-strength-60-"
        assertTrue(started.plan.id.startsWith(prefix))
        val previewAt = started.plan.id.removePrefix(prefix).toLong()
        val expectedRaw = requireNotNull(NextSportSession.propose(model.pack, input, previewAt, 60,
            NextSportSession.kindOf(source), rendered.tests, NextSportSession.observedMinutes(source)).plan)
        val expected = com.programmesport.experience.training.NextSportSessionStart.identify(expectedRaw,
            NextSportSession.kindOf(source),60,previewAt)
        assertEquals(expected, started.plan)
        assertEquals(2, model.state.value.sessions.size)
        assertEquals(source, model.state.value.sessions.single { it.id == source.id })
        assertEquals(1, model.state.value.activities.size)
        assertTrue(model.state.value.decisions.any { it.applied && it.chosen == started.plan.id })
    }

    @Test
    fun aNewRestDecisionAfterPreviewRefusesTheOldNextProposalWithoutAnyStart() {
        seedDoneSession()
        val model = vm()
        compose.openProductDestination("training")
        tap("training-home-recent-s1")
        await("next-sport-session", 60_000)
        tap("next-sport-session-preview")
        await("training-preview")
        compose.runOnIdle { model.declineToday(true) }
        compose.awaitOrDump("repos canonique après l’aperçu", 20_000) {
            !model.busy.value && DayChoice.declined(model.state.value.decisions, model.state.value.activities, System.currentTimeMillis())
        }
        // L'aperçu ouvert relit sa source dès la décision de repos : il dit qu'il est périmé et
        // désactive « Commencer » au lieu de refuser après l'appui (Training2027Host.staleFr).
        await("training-preview-stale")
        compose.onNodeWithTag("training-preview-stale").assertTextEquals(
            "Le budget, le matériel, le programme ou le jour de cet aperçu a changé. " +
                "Reviens aux propositions pour relire la séance avant de commencer.")
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        tap("training-start")
        assertNull(model.state.value.live)
        assertEquals(1, model.state.value.sessions.size)
        assertEquals(1, model.state.value.activities.size)
        assertFalse(model.state.value.decisions.any { it.applied })
    }

    @Test
    fun restChosenBeforeOpeningTheRecapIsAlreadyExplainedWithoutAStartAction() {
        seedDoneSession()
        val model = vm()
        compose.runOnIdle { model.declineToday(true) }
        compose.awaitOrDump("repos canonique avant le bilan", 20_000) {
            !model.busy.value && DayChoice.declined(model.state.value.decisions,
                model.state.value.activities, System.currentTimeMillis())
        }
        val before = compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "decision", "pain", "settings") } }
        compose.openProductDestination("training")
        tap("training-home-recent-s1")
        await("next-sport-session-refused", 60_000)
        val refusal = compose.onNodeWithTag("next-sport-session-refused")
        refusal.performScrollTo().assertIsDisplayed()
        refusal.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion,
            androidx.compose.ui.semantics.LiveRegionMode.Polite))
        assertTrue(text("next-sport-session-refused").isNotBlank())
        compose.onNodeWithTag("next-sport-session-preview").assertDoesNotExist()
        assertNull(model.state.value.live)
        assertEquals(1, model.state.value.sessions.size)
        assertFalse(model.state.value.decisions.any { it.applied })
        assertEquals(before, compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "decision", "pain", "settings") } })
    }

    @Test
    fun uneSeanceSansSerieNInventeAucunRealise() {
        seedDoneSession(withSets = false)
        compose.openProductDestination("training")
        await("training-home-recent-s1")
        tap("training-home-recent-s1")
        await("next-sport-session", 60_000)

        // Aucune série : le réalisé le dit, et la suite reste proposée sans comparaison inventée.
        val done = text("next-sport-session-done")
        assertTrue(done, done.contains("0 série faite sur 4"))
        assertTrue(has("next-sport-session-unchanged"))
        // La durée demandée reste lisible même sans réalisé.
        assertTrue(text("next-sport-session-requested").contains("45 min demandées"))
    }
}

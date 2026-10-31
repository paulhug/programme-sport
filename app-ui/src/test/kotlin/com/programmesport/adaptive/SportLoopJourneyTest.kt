package com.programmesport.adaptive

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * NON QUALIFIÉ, conservé hors de main : premier échec observé à l'étape 4,
 * declarePain ne trouve pas le nœud « Épaule » après l'ouverture du choix Zone.
 * Seul le sélecteur de l'orbe est corrigé ; douleur, pause/reprise et fin restent à valider.
 *
 * Le parcours de référence de la boucle sportive, de bout en bout
 * (docs/DIRECTION-CLAUDE-REPRISE-20261030.md §5) : l'orbe propose la séance du jour, un toucher
 * ouvre son aperçu, on démarre, on déclare une douleur, on met la séance en pause et on la reprend
 * après une mise en arrière-plan, on arrive au bilan, la séance est au journal une seule fois, et
 * Jour affiche la carte « Faite » pendant que la semaine compte la séance.
 *
 * Un seul test, sept étapes, dans l'application réelle (moteur, journal et écrans réels) : un
 * parcours qui passe est une preuve ; sept tests qui passent sont sept preuves.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SportLoopJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun vm() = ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String, ms: Long = 30_000) = compose.awaitOrDump(tag, ms) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        runCatching { compose.onNodeWithTag(tag).performScrollTo() }
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }
    private fun textOf(tag: String) =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text]
            .orEmpty().joinToString(" ") { it.text }
    private fun enabled(tag: String) = runCatching { compose.onNodeWithTag(tag).assertIsEnabled() }.isSuccess

    @Test
    fun theSportLoopRunsFromTheOrbToTheDoneCardAndTheWeek() {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        compose.awaitOrDump("journal chargé", 20_000) { model.state.value.loaded }
        compose.onNodeWithTag("nav-today").performClick()
        compose.waitForIdle()

        // 1 — L'orbe propose la séance du jour.
        await("today-hero")
        compose.onNodeWithTag("today-hero").assertContentDescriptionContains("Prochaine séance", substring = true)

        // 2 — Un toucher ouvre l'aperçu, qui dit tout : la provenance et le « Pourquoi ».
        // Le doigt part du titre de l'orbe — l'objet du jour — et remonte jusqu'à l'orbe lui-même.
        compose.onNodeWithTag("today-hero", useUnmergedTree = true)
            .assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitForIdle()
        await("training-preview")
        await("training-preview-summary")
        await("training-preview-why")

        // 3 — Démarrer : deuxième toucher depuis l'ouverture, l'arène prend l'écran.
        tap("training-start")
        await("training-live")
        val live = model.state.value.live
        assertNotNull("la séance est ouverte", live)
        val sessionId = requireNotNull(live).id

        // 4 — Pendant : la douleur se déclare, puis la séance se met en pause et reprend après
        // une mise en arrière-plan.
        declarePain(model)
        tap("training-pause")
        await("training-paused")
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        await("training-paused")
        assertEquals("la séance survit à l'arrière-plan", sessionId, model.state.value.live?.id)
        tap("training-resume")
        await("training-live")

        // 5 — On enchaîne les séries jusqu'à la fin, puis on arrête : le bilan compare le prévu et le réalisé.
        var guard = 0
        while (guard++ < 60 && !has("training-all-done-finish")) {
            compose.waitForIdle()
            when {
                has("training-validate") && enabled("training-validate") -> tap("training-validate")
                has("training-ready") -> tap("training-ready")
                else -> compose.waitForIdle()
            }
        }
        await("training-all-done-finish")
        tap("training-all-done-finish")
        await("training-finish-confirm")
        tap("training-finish-confirm")
        await("training-recap")
        await("training-recap-next")
        await("training-recap-change")
        // « Et maintenant » : la phrase n'est pas un texte d'attente.
        compose.awaitOrDump("« Et maintenant » calculé", 20_000) { textOf("training-recap-change") != "Calcul de la suite…" }
        val changeFr = textOf("training-recap-change")
        assertTrue("« Et maintenant » dit quelque chose : « $changeFr »", changeFr.isNotBlank())

        // 6 — Le journal : la séance est enregistrée une fois, avec sa provenance.
        val recorded = model.state.value.activities.filter { it.id == sessionId }
        assertEquals("la séance est au journal une seule fois", 1, recorded.size)
        assertEquals("séance guidée", recorded.single().sources.single().name)

        // 7 — Retour à Jour : la carte « Faite » dit la même chose que le bilan, et la semaine compte.
        tap("action-Fermer")
        await("today-done-session")
        assertEquals("la carte « Faite » dit la phrase du bilan", changeFr, textOf("today-done-session-change"))
        compose.onNodeWithTag("nav-training").performClick()
        compose.waitForIdle()
        await("training-home-week")
        assertTrue(
            "la semaine compte la séance : ${textOf("training-home-week")}",
            textOf("training-home-week").contains("1 séance guidée"),
        )
    }

    /** Une douleur déclarée pendant la séance, dans une zone que la séance n'exerce pas. */
    private fun declarePain(model: AppModel) {
        tap("training-tools")
        await("training-tools-sheet")
        tap("training-pain")
        await("choice-Zone")
        // La prise de repères travaille tout le corps : aucune zone du corps n'est étrangère à la séance.
        // La douleur est donc déclarée SANS restriction de zone — elle est dite, elle ne suspend pas la séance.
        val zone = "epaule"
        compose.onNodeWithTag("choice-Zone").performClick()
        compose.onAllNodesWithText(BodyLocation.zones.getValue(zone)).onFirst().performClick()
        compose.onNodeWithTag("choice-Côté").performScrollTo().performClick()
        compose.onAllNodesWithText("Droit").onFirst().performClick()
        compose.onNode(hasSetTextAction() and hasText("Contexte d'apparition", substring = true))
            .performScrollTo().performTextInput("Test du parcours")
        // La prise de repères travaille tout le corps : aucune zone du corps n'est étrangère à la séance.
        // On retire donc la restriction de zone — la douleur reste déclarée, elle ne suspend pas la séance.
        val rules = compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState), useUnmergedTree = true,
        )
        assertTrue("la restriction de zone est cochée par défaut", rules[0].fetchSemanticsNode()
            .config[SemanticsProperties.ToggleableState] == ToggleableState.On)
        rules[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("action-Enregistrer").performScrollTo().performClick()
        compose.waitForIdle()
        compose.awaitOrDump("la douleur déclarée", 20_000) { model.state.value.pain.isNotEmpty() }
    }
}

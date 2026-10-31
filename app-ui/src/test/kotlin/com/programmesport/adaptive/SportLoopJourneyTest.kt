package com.programmesport.adaptive

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
 * Le parcours de référence de la boucle sportive, de bout en bout
 * (docs/DIRECTION-CLAUDE-REPRISE-20261030.md §5) : l'orbe propose la séance du jour, un toucher
 * ouvre son aperçu, on démarre, on déclare une douleur, on met la séance en pause et on la reprend
 * après une mise en arrière-plan, on arrive au bilan, la séance est au journal une seule fois, et
 * Jour affiche la carte « Faite » pendant que la semaine compte la séance.
 *
 * Un seul test, un parcours entier, dans l'application réelle (moteur, journal et écrans réels) :
 * un parcours qui passe est une preuve ; sept tests qui passent sont sept preuves.
 *
 * Le test ne modifie aucun écran : quand une étape échoue, c'est d'abord le sélecteur qu'on
 * regarde (nœud hors écran, menu qui ne s'ouvre pas, fenêtre à part, libellé mal recopié).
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
        // Pendant un enregistrement, le geste est avalé : on attend que l'application soit libre.
        compose.awaitOrDump("l'application est disponible", 20_000) { !vm().busy.value }
        // La scène peut changer entre le contrôle et le toucher (une écriture se termine) :
        // le nœud peut disparaître. Le geste est retenté, jamais doublé.
        var attempt = 0
        while (attempt++ < 4) {
            if (runCatching { compose.onNodeWithTag(tag).fetchSemanticsNode() }.isSuccess) {
                runCatching { compose.onNodeWithTag(tag).performScrollTo() }
                if (runCatching { compose.onNodeWithTag(tag).performClick() }.isSuccess) {
                    compose.waitForIdle()
                    return
                }
            }
            compose.waitForIdle()
            compose.awaitOrDump("l'application est disponible", 20_000) { !vm().busy.value }
        }
        throw AssertionError("$tag : le toucher n'a pas pu être injecté.\n${compose.screen()}")
    }

    /**
     * Un geste dont on attend l'effet : si le premier toucher est avalé (application en cours
     * d'écriture), le geste est retenté jusqu'à ce que l'effet soit visible.
     */
    private fun tapUntil(tag: String, what: String, ms: Long = 30_000, done: () -> Boolean) {
        try {
            compose.awaitOrDump(what, ms) {
                if (done()) return@awaitOrDump true
                if (has(tag)) {
                    runCatching { compose.onNodeWithTag(tag).performScrollTo() }
                    // Le nœud peut disparaître entre le contrôle et le toucher : le geste est
                    // sans effet, l'effet attendu est recontrôlé au tour suivant.
                    runCatching { compose.onNodeWithTag(tag).performClick() }
                    compose.waitForIdle()
                }
                false
            }
        } catch (refusal: AssertionError) {
            throw AssertionError(
                "$what : ${refusal.message}\nétat : busy=${vm().busy.value} " +
                    "stage=${vm().state.value.live?.stage} " +
                    "actions=${vm().state.value.live?.actions?.size}",
                refusal,
            )
        }
    }
    private fun textOf(tag: String) =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text]
            .orEmpty().joinToString(" ") { it.text }
    private fun enabled(tag: String) = runCatching { compose.onNodeWithTag(tag).assertIsEnabled() }.isSuccess

    /**
     * Choisir une valeur dans un choix déroulant.
     *
     * Le bouton vit dans un formulaire qui défile : sans défilement, le toucher part dans le vide
     * et le menu ne s'ouvre pas. Le menu, lui, est une fenêtre à part (une Popup) : ses entrées
     * ne sont pas des nœuds de l'écran, et la liste des zones est plus longue que la fenêtre.
     */
    private fun choose(label: String, value: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
        val item = compose.onNode(hasText(value) and hasAnyAncestor(isPopup()))
        runCatching { item.performScrollTo() }
        item.performClick()
        compose.waitForIdle()
    }

    /** Cliquer un bouton qui n'a pas d'étiquette propre : le bilan et le formulaire de douleur. */
    private fun clickInDialog(text: String) {
        compose.awaitOrDump("l'application est disponible", 20_000) { !vm().busy.value }
        var attempt = 0
        while (attempt++ < 4) {
            val node = compose.onAllNodes(hasText(text) and hasClickAction() and hasAnyAncestor(isDialog()))
            if (node.fetchSemanticsNodes().isNotEmpty()) {
                runCatching { node.onFirst().performScrollTo() }
                if (runCatching { node.onFirst().performClick() }.isSuccess) {
                    compose.waitForIdle()
                    return
                }
            }
            compose.waitForIdle()
        }
        throw AssertionError("« $text » : le toucher n'a pas pu être injecté.\n${compose.screen()}")
    }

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

        // 4 — Pendant : la douleur se déclare. Le produit fait ce qu'il fait : un signalement de
        // douleur interrompt l'effort, la séance se met en pause toute seule.
        declarePain(model)
        await("training-paused")
        compose.awaitOrDump("la séance interrompue par le signalement", 20_000) {
            model.state.value.live?.stage == Stage.PAUSED
        }

        // 5 — On reprend, on met en pause à la main, on passe en arrière-plan, on reprend encore :
        // la séance doit être la même, avec les mêmes séries.
        tapUntil("training-resume", "la séance reprend") { model.state.value.live?.stage != Stage.PAUSED }
        await("training-validate")
        tapUntil("training-pause", "la séance se met en pause") { model.state.value.live?.stage == Stage.PAUSED }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        await("training-paused")
        assertEquals("la séance survit à l'arrière-plan", sessionId, model.state.value.live?.id)
        tapUntil("training-resume", "la séance reprend après l'arrière-plan") {
            model.state.value.live?.stage != Stage.PAUSED
        }
        await("training-validate")

        // 6 — On enchaîne les séries jusqu'à la fin. Une étape sous restriction n'est pas validée :
        // elle est passée, comme l'offre le permet ; elle ne laisse aucune série au journal.
        val passedUnderRestriction = mutableListOf<String>()
        var guard = 0
        while (guard++ < 80 && !has("training-all-done-finish")) {
            compose.waitForIdle()
            // L'écriture de l'application est asynchrone : on décide sur un écran stabilisé.
            compose.awaitOrDump("l'application est disponible", 20_000) { !vm().busy.value }
            compose.waitForIdle()
            when {
                has("training-validate") && enabled("training-validate") -> tap("training-validate")
                has("training-restriction") && has("training-skip") -> {
                    model.state.value.live?.current?.let { passedUnderRestriction.add(it) }
                    tap("training-skip")
                }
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

        // 7 — Le journal : la séance est enregistrée une fois, avec sa provenance.
        val recorded = model.state.value.activities.filter { it.id == sessionId }
        assertEquals("la séance est au journal une seule fois", 1, recorded.size)
        assertEquals("séance guidée", recorded.single().sources.single().name)
        // Aucune réalisation inventée : aucune série validée sur une étape sous restriction.
        assertTrue(
            "aucune série sur une étape sous restriction : ${recorded.single().sets.map { it.step }}",
            recorded.single().sets.none { it.step in passedUnderRestriction },
        )

        // 8 — Retour à Jour : la carte « Faite » dit la même chose que le bilan, et la semaine compte.
        // Le bilan garde son libellé « Fermer » (D-14) : on le cherche par son texte, dans sa fenêtre.
        clickInDialog("Fermer")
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

    /**
     * Une douleur déclarée pendant la séance : la zone, le côté, le contexte, une restriction
     * explicite et l'enregistrement.
     *
     * La restriction de zone est cochée par défaut et elle reste cochée : une douleur d'épaule
     * suspend les étapes qui chargent l'épaule, et la séance passe ces étapes au lieu de les
     * valider. Aucune restriction du produit n'est désactivée pour faire passer le parcours.
     */
    private fun declarePain(model: AppModel) {
        tap("training-tools")
        await("training-tools-sheet")
        tap("training-pain")
        await("choice-Zone")
        choose("Zone", "Épaule")
        choose("Côté", "Droit")
        // Le libellé du produit est « Contexte d’apparition » : apostrophe typographique, pas droite.
        compose.onNode(hasSetTextAction() and hasText("Contexte d’apparition", substring = true))
            .performScrollTo().performTextInput("Test du parcours")
        clickInDialog("Enregistrer")
        compose.awaitOrDump("la douleur déclarée", 20_000) { model.state.value.pain.isNotEmpty() }
        val declared = model.state.value.pain.firstOrNull { it.context.contains("Test du parcours") }
        assertNotNull("la douleur déclarée est connue du produit", declared)
        val pain = requireNotNull(declared)
        assertEquals("la zone déclarée", "epaule", pain.zone)
        assertEquals("le côté déclaré", "droit", pain.side)
        assertTrue("la restriction de zone est explicite", "zone" in pain.rules)
    }
}

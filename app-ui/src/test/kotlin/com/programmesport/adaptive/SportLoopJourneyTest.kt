package com.programmesport.adaptive

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
import org.robolectric.annotation.SQLiteMode

private const val SPORT_LOOP_JOURNEY_DB = "SYNTHETIC-sport-loop-journey.db"

/** File-backed SQLite fixture only; production SQLCipher/Keystore remain a native proof. */
class SportLoopFileTestApplication : TestSportApplication() {
    override fun createDatabase(): LocalDatabase =
        Room.databaseBuilder(this, LocalDatabase::class.java, SPORT_LOOP_JOURNEY_DB).build()
}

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
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = SportLoopFileTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SportLoopJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String, ms: Long = 30_000) = compose.awaitOrDump(tag, ms) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        compose.awaitOrDump("l'application est disponible", 20_000) { !vm().busy.value }
        val node = compose.onNodeWithTag(tag)
        if (!node.isDisplayed()) node.performScrollTo()
        // Invoke exactly once. A missing effect fails; it must never replay a mutation.
        node.assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitForIdle()
    }

    private fun tapUntil(tag: String, what: String, ms: Long = 30_000, done: () -> Boolean) {
        assertFalse("précondition : $what n'a pas encore eu lieu", done())
        tap(tag)
        compose.awaitOrDump(what, ms, done)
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
        val nodes = compose.onAllNodes(hasText(text) and hasClickAction() and hasAnyAncestor(isDialog()))
        nodes.assertCountEquals(1)
        val node = nodes.onFirst()
        if (!node.isDisplayed()) node.performScrollTo()
        node.assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitForIdle()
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
        // The day's proposal is computed off Main: wait for it rather than reading « Calcul des propositions… ».
        compose.awaitOrDump("proposition du jour calculée", 30_000) {
            runCatching { compose.onNodeWithTag("today-hero").assertContentDescriptionContains("Prochaine séance", substring = true) }.isSuccess
        }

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

        val restrictedSteps = trainingRestrictions(requireNotNull(model.state.value.live),
            model.state.value.pain, model.pack, System.currentTimeMillis()).keys
        assertTrue("au moins un exercice de la séance est réellement concerné par la douleur", restrictedSteps.isNotEmpty())
        assertTrue("les étapes concernées chargent l'épaule", requireNotNull(model.state.value.live).plan.steps
            .filter { it.id in restrictedSteps }.all { step ->
                BodyLocation.affects("epaule", model.pack.exercises.first { it.id == step.exercise }.zones)
            })

        // 5 — On reprend, on met en pause à la main, on passe en arrière-plan, on reprend encore :
        // la séance doit être la même, avec les mêmes séries.
        tapUntil("training-resume", "la séance reprend") { model.state.value.live?.stage != Stage.PAUSED }
        await("training-validate")
        tapUntil("training-pause", "la séance se met en pause") { model.state.value.live?.stage == Stage.PAUSED }
        val beforeBackground = requireNotNull(model.state.value.live)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        await("training-paused")
        assertEquals("la séance survit à l'arrière-plan", sessionId, model.state.value.live?.id)
        assertEquals(beforeBackground.actual, model.state.value.live?.actual)
        // Activity recreation retains the ViewModel; this is not OS process death.
        compose.activityRule.scenario.recreate()
        await("training-paused")
        assertSame(model, vm())
        assertEquals(sessionId, model.state.value.live?.id)
        assertEquals(beforeBackground.actual, model.state.value.live?.actual)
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
        assertTrue("une étape restreinte a réellement été passée", passedUnderRestriction.isNotEmpty())
        assertTrue("toutes les étapes restreintes ont été rencontrées", passedUnderRestriction.containsAll(restrictedSteps))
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
        assertTrue("du travail réalisé est présent", recorded.single().sets.isNotEmpty())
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
        // Read committed rows through an independent file-backed Room connection, not vm.state.
        // This proves SQLite persistence, not SQLCipher/Keystore, process death or a physical reboot.
        val app = ApplicationProvider.getApplicationContext<SportLoopFileTestApplication>()
        assertTrue(app.getDatabasePath(SPORT_LOOP_JOURNEY_DB).isFile)
        compose.repositoryFixture {
            val reopened = Room.databaseBuilder(app, LocalDatabase::class.java, SPORT_LOOP_JOURNEY_DB).build()
            try {
                val facts = Snapshot(Repository(reopened).current(), true)
                assertNull(facts.live)
                assertEquals(listOf(recorded.single()), facts.activities.filter { it.id == sessionId })
                val saved = facts.sessions.single { it.id == sessionId }
                assertNotNull(saved.finished)
                assertTrue(saved.actual.none { it.step in restrictedSteps })
                assertEquals(1, facts.pain.count { it.context == "Test du parcours" })
            } finally { reopened.close() }
        }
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

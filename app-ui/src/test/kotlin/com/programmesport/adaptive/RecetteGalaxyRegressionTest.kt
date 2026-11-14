package com.programmesport.adaptive

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Non-regression for the Galaxy recette of 20 September 2026, points 2, 3, 4, 7, 8 and 9.
 * Each test pins one observed symptom, at the real phone width the report came from.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class RecetteGalaxyRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded
        }
        return vm
    }

    /** Point 3: five destinations, every label rendered in full, nothing truncated. */
    @Test fun `the bottom bar holds five destinations at phone width`() {
        ready()
        // Coque 2027 : quatre espaces, l'orbe de séance et l'étincelle de l'Assistant.
        listOf("nav-today", "nav-training", "nav-assistant", "nav-health", "nav-map", "dock-orb")
            .forEach { compose.onNodeWithTag(it).assertExists() }
        compose.assertTagShowsText("nav-label-today", "Jour")
        compose.onNodeWithText("Assistant").assertExists()
    }

    /** The training hub retains the former secondary destinations. */
    @Test fun secondaryTrainingDestinationsRemainReachable() {
        ready()
        compose.openProductDestination("training")
        listOf("Douleurs et restrictions","Tests physiques","Matériel et charges","Historique des séances").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
    }

    /**
     * Point 3: "Outils" was rendered one letter per line by an overflowing Row. Since 0.42 the
     * model is managed in Settings → Assistant / IA; the thread keeps only a menu entry to it.
     */
    @Test fun `the assistant bar keeps its secondary actions in an overflow menu`() {
        ready()
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-menu").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-input").assertExists()
        assertTrue(compose.onAllNodesWithTag("assistant-settings").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("assistant-menu").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-settings").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-threads").assertExists()
    }

    /** §10 du cycle 0.42 : sans modèle, un bandeau compact mène aux réglages — pas un panneau. */
    @Test fun `without a model the thread shows a compact banner that leads to the settings`() {
        ready()
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-model-banner").fetchSemanticsNodes().isNotEmpty() }
        // Recette 0.46 (WC-G46-AI-01) : la bannière nomme la phase réelle, jamais un « indisponible » vague.
        compose.onNodeWithTag("assistant-model-banner")
            .assert(hasText("Aucun modèle installé", substring = true) or hasText("Le modèle local est désactivé", substring = true) or
                // V1.1 : le modèle système (Gemini Nano) est la voie par défaut ; sa phase réelle est nommée.
                hasText("Gemini Nano · ", substring = true))
        compose.onNodeWithTag("assistant-configure").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-settings-local-ai").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Assistant / IA").assertExists()
    }

    /** Point 2: the composer must exist and stay usable with a multi-line draft. */
    @Test fun `the composer accepts a multi-line message and keeps its send control`() {
        ready()
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-input")
            .performTextReplacement("première ligne\ndeuxième ligne\ntroisième ligne\nquatrième ligne")
        compose.onNodeWithTag("assistant-send").assertExists()
        compose.onNodeWithTag("assistant-input").assertExists()
    }

    /** Point 9: choosing Clair or Sombre must override the device and persist. */
    @Test fun `the appearance choice is stored and overrides the system theme`() {
        val vm = ready()
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), Settings(theme = "dark")))
        }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.settings.theme == "dark"
        }
        assertEquals("dark", vm.state.value.settings.theme)
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), Settings(theme = "light")))
        }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.settings.theme == "light"
        }
        assertEquals("light", vm.state.value.settings.theme)
    }

    /** Point 3 du retour de recette 0.34 : un véritable espace Paramètres, atteignable depuis
     *  "Plus" en un tap, plutôt qu'à trois niveaux (Plus → Paramètres → Préférences et disponibilités). */
    @Test fun `settings is reachable from Plus and its toggles persist`() {
        val vm = ready()
        compose.openProductDestination("settings")
        compose.waitUntil(15000) { compose.onAllNodesWithText("Paramètres").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("settings-local-ai").assertExists().performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes(); !vm.state.value.settings.localAssistantEnabled
        }
        assertFalse("disabling local AI is a first-class, persisted choice", vm.state.value.settings.localAssistantEnabled)
    }

    /** Cycle 0.36, point 1 : le smoke test brut doit être atteignable depuis Paramètres et
     *  proposer les trois invites de la recette, indépendamment de tout appel réel au moteur
     *  natif (non exercé ici : voir RawInferenceMetricsTest côté engine-core pour la mesure). */
    @Test fun `the raw model smoke test is reachable from settings with its three canned prompts`() {
        ready()
        compose.openProductDestination("settings")
        compose.waitUntil(15000) { compose.onAllNodesWithText("Paramètres").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Test brut du modèle · diagnostic isolé").performScrollTo().performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("Test brut du modèle").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("choice-Invite à envoyer").assertExists()
        compose.onNodeWithText("Lancer le test").assertExists()
    }

    /** Cycle 0.36, point 2 : le badge moteur est replié par défaut — l'expérience normale ne
     *  montre plus "Repli déterministe" sans que quelqu'un l'ait explicitement demandé. */
    @Test fun `the engine diagnostic badge is hidden by default`() {
        val vm = ready()
        assertFalse(
            "diagnostics default must stay off so the normal experience is not the beta one",
            vm.state.value.settings.assistantDiagnosticsVisible,
        )
    }

    /** Cycle 0.37, point 6 : deux niveaux distincts. L'interface normale reste humaine ; les
     *  détails moteur/runtime/mémoire n'apparaissent que si le mode développeur est demandé. */
    @Test fun `developer diagnostics are off by default and gate the engine badge toggle`() {
        val vm = ready()
        assertFalse(
            "developer mode must not be the out-of-the-box experience",
            vm.state.value.settings.developerDiagnosticsEnabled,
        )
        compose.openProductDestination("settings")
        compose.waitUntil(15000) { compose.onAllNodesWithText("Paramètres").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("settings-diagnostics-visible").assertDoesNotExist()
        compose.onNodeWithTag("settings-developer-diagnostics").assertExists().performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.state.value.settings.developerDiagnosticsEnabled
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("settings-diagnostics-visible").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("settings-diagnostics-visible").performScrollTo().assertExists()
    }

    /** Cycle 0.37, point 2 : l'interface normale ne nomme plus notre implémentation. Le badge
     *  « LiteRT-LM / RAG » sur l'écran d'accueil était exactement ce que la recette appelait
     *  « une interface de développeur ». */
    @Test fun `the normal interface never names the inference runtime`() {
        ready()
        listOf("LiteRT-LM", "RAG", "100% Local").forEach { jargon ->
            compose.onAllNodesWithText(jargon).assertCountEquals(0)
        }
    }

    /** Every old secondary destination remains discoverable by the universal finder. */
    @Test fun theFinderStillListsEverySecondaryDestination() {
        ready()
        compose.onNodeWithTag("find-feature").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("Que cherches-tu ?").fetchSemanticsNodes().isNotEmpty() }
        listOf("settings","exercises","programs","tests","routes","body","profile","sync").forEach { id ->
            val destination=AppDestinations.all.first { it.id==id }
            compose.onNodeWithText("Que cherches-tu ?").performTextReplacement(destination.title)
            compose.onAllNodesWithText(destination.title).onLast().assertExists()
        }
    }

    /** Cycle 0.37, point 3 : une seule famille PROGRAMMES, ses trois usages nommés, et les deux
     *  anciennes destinations toujours atteignables — « Programmes d'objectifs » depuis le
     *  carrefour plutôt que comme une seconde entrée aux deux mots près identique. */
    @Test fun `the Programmes hub names the three usages and keeps every plan reachable`() {
        ready()
        compose.openProductDestination("programs")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        // On attend une marque propre au carrefour, pas le mot « Programmes » : celui-ci est
        // déjà le titre de la ligne de la feuille « Plus », donc l'attente serait satisfaite
        // avant même d'avoir navigué.
        compose.waitUntil(15000) { compose.onAllNodesWithTag("program-adaptive").fetchSemanticsNodes().isNotEmpty() }
        // Programmes 2027 : « En cours » (plan adaptatif, plans d'objectif, programmes), « Séance libre »,
        // et le catalogue des programmes de référence, toujours visible même sans objectif.
        compose.onNodeWithText("En cours").performScrollTo().assertExists()
        compose.onNodeWithText("Séance libre").performScrollTo().assertExists()
        listOf("leger_20m", "cooper_720", "run_5k", "run_42k", "pullup_max", "hang_max").forEach { id ->
            compose.onNodeWithTag("program-catalog-$id").performScrollTo().assertExists()
        }
        // The adaptive plan and the two free-session routes are offered whatever the state.
        compose.onNodeWithTag("program-adaptive").performScrollTo().assertExists()
        compose.onNodeWithTag("program-builder").performScrollTo().assertExists()
        compose.onNodeWithTag("program-ask").performScrollTo().assertExists()
    }

    /** Cycle 0.37, P0 : le profil mémoire est un choix persisté, pas une constante du code —
     *  c'est ce qui permet de distinguer « ce modèle est trop gros » de « nos budgets le
     *  rendent trop gros » (docs/DIAGNOSTIC-RUNTIME-IA-0.37.md). */
    @Test fun `the inference memory profile is an explicit persisted choice`() {
        val vm = ready()
        assertEquals(InferenceBudgets.default.id, vm.state.value.settings.inferenceBudgetId)
        compose.openProductDestination("settings")
        compose.waitUntil(15000) { compose.onAllNodesWithText("Paramètres").fetchSemanticsNodes().isNotEmpty() }
        // Depuis la 0.42, tout ce qui règle l'Assistant vit dans Paramètres → Assistant / IA.
        compose.onNodeWithText("Ouvrir les réglages de l'Assistant").performScrollTo().performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-settings-local-ai").fetchSemanticsNodes().isNotEmpty() }
        // Les réglages des modèles importés sont repliés sous leur section facultative.
        if (compose.onAllNodesWithTag("choice-Profil mémoire du modèle").fetchSemanticsNodes().isEmpty())
            compose.onNodeWithTag("assistant-imported-models").performScrollTo().performClick()
        compose.onNodeWithTag("choice-Profil mémoire du modèle").performScrollTo().assertExists()
        compose.onNodeWithTag("choice-Processeur du modèle").performScrollTo().assertExists()
    }
}

/**
 * Point 4: the thread must show an answer, not a receipt, and never the same greeting twice.
 * Exercised through the stored turn, which is what a reopened conversation renders.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class AssistantThreadContentTest {
    private fun repo(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java,
        ).build()
        try { block(Repository(db)) } finally { db.close() }
    }

    @Test fun `a stored turn keeps the reply, the engine facts and the actions apart`() = repo { repository ->
        val reply = interpretAssistant(
            repository, Snapshot(emptyList(), true), ContentPack.load(), null,
            "je veux un programme pour courir 23 km en 1 h 45", "conv-1",
        )
        val stored = repository.conversation("conv-1").single()
        assertFalse("the bubble text was the technical receipt until 0.33", stored.answer.contains("modification(s) proposée(s)"))
        assertTrue("the answer must state what was understood", stored.answer.contains("23 km"))
        assertTrue("the pace is computed by the engine", stored.engineFacts.any { it.contains("4:34/km") })
        assertTrue("saving waits for the review", stored.actions.any { it.kind == AssistantActions.REVIEW })
        assertEquals(reply.turn.id, stored.id)
    }

    @Test fun `a greeting is stored once`() = repo { repository ->
        interpretAssistant(repository, Snapshot(emptyList(), true), ContentPack.load(), null, "bonjour", "conv-2")
        val stored = repository.conversation("conv-2").single()
        assertTrue(stored.answer.startsWith("Bonjour"))
        assertEquals("conversation", stored.engineReport.intent)
    }

    /** Point 1: without a model installed, the turn must say so explicitly. */
    @Test fun `a turn records why the local model was not used`() = repo { repository ->
        interpretAssistant(repository, Snapshot(emptyList(), true), ContentPack.load(), null, "j'ai couru 8 km hier", "conv-3")
        val stored = repository.conversation("conv-3").single()
        assertEquals(AssistantEngine.DETERMINISTIC, stored.engineReport.engine)
        assertEquals(AssistantFallbackReason.MODEL_NOT_INSTALLED, stored.engineReport.reason)
        assertTrue(AssistantEngineDiagnosis.badge(stored.engineReport).contains("Repli déterministe"))
    }

    /**
     * Retour de recette 0.34 : après confirmation, le fil disait toujours "rien n'est
     * enregistré". Depuis la 0.42, c'est le journal lui-même qui garde la réponse et pose le reçu.
     */
    @Test fun `confirming clears the contradiction between the reply and the receipt`() = repo { repository ->
        val pack = ContentPack.load()
        val state = Snapshot(emptyList(), true)
        val reply = interpretAssistant(repository, state, pack, null, "Je vise 23 km en 1 h 45.", "conv-4")
        assertTrue(reply.turn.answer.contains(AssistantReplyComposer.AWAITING_CONFIRMATION))
        repository.confirmAssistant(assistantProposalFor(repository, state, pack, reply.turn), pack, turnId = reply.turn.id)
        val stored = repository.conversation("conv-4").single()
        assertFalse(stored.answer.contains("Rien n'est enregistré"))
        assertTrue(stored.receipt.startsWith("Objectif enregistré"))
        assertEquals(repository.current().single { it.kind == "goal" }.entity,
            stored.actions.single { it.kind == AssistantActions.OPEN_GOAL }.target)
        assertTrue(stored.actions.none { it.kind == AssistantActions.REVIEW })
        assertTrue("what was understood survives", stored.answer.contains("23 km"))
        assertEquals(1, repository.current().count { it.kind == "goal" })
    }

    /**
     * Retour de recette 0.34 : "si actuellement je suis à 6 min/km, combien de temps me
     * faudrait-il pour atteindre cet objectif ?" — résolu par le moteur depuis l'état réel.
     */
    @Test fun `a follow-up about the goal just created is answered by the engine`() = repo { repository ->
        val pack = ContentPack.load()
        val goal = RunningGoals.timedGoal(
            pack, RunningGoalPhrases.parse("je veux courir 23 km en 1 h 45")!!, System.currentTimeMillis(), "g-1",
        )
        repository.put("goal", goal.id, Codec.json.encodeToString(Goal.serializer(), goal))
        val state = Snapshot(repository.current(), true)
        val reply = interpretAssistant(
            repository, state, pack, null,
            "si actuellement je suis à 6 min/km, combien de temps me faudrait-il pour atteindre cet objectif ?",
            "conv-5",
        )
        assertEquals(AssistantTopic.GOAL_FOLLOW_UP, reply.plan.topic)
        assertTrue("current pace stated", reply.turn.answer.contains("6:00/km"))
        assertTrue("compared against the real target", reply.turn.answer.contains("4:34/km"))
    }

    /** Désactiver l'IA locale ne doit jamais tenter le modèle. */
    @Test fun `disabling local AI never attempts the model`() = repo { repository ->
        repository.put(
            "settings", "preferences",
            Codec.json.encodeToString(Settings.serializer(), Settings(localAssistantEnabled = false)),
        )
        val state = Snapshot(repository.current(), true)
        val neverCalled = object : LocalChatBackend {
            override val modelId = "fake-model"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply =
                error("le modele ne doit jamais etre tente pendant que l'IA locale est desactivee")
        }
        val reply = interpretAssistant(repository, state, ContentPack.load(), neverCalled, "j'ai couru 8 km hier", "conv-6")
        assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport.engine)
        assertEquals(AssistantFallbackReason.LOCAL_MODEL_DISABLED, reply.turn.engineReport.reason)
    }
}

/**
 * Point 4 du retour de recette 0.34 : la suppression de programme n'existait pas, et les
 * signalements de douleur n'avaient aucune suppression. Vérifie que la primitive générique de
 * suppression (tombstone) se comporte correctement pour ces deux nouveaux appels : l'objet
 * disparaît de l'instantané courant, et un objectif dont le programme est supprimé redevient
 * un objectif indépendant plutôt que de casser.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class DataLifecycleDeletionTest {
    private fun repo(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java,
        ).build()
        try { block(Repository(db)) } finally { db.close() }
    }

    @Test fun `deleting a program keeps its goals as independent, active goals`() = repo { repository ->
        val now = System.currentTimeMillis()
        val goal = Goal("g-1", "10 km", null, "custom_progress", null, "", 1.0, null, GoalStatus.ACTIVE, now, now, programId = "p-1")
        val program = GoalProgram("p-1", "Programme de test", null, created = now, modified = now, goalOrder = listOf(goal.id))
        repository.put("goal", goal.id, Codec.json.encodeToString(Goal.serializer(), goal))
        repository.put("goal_program", program.id, Codec.json.encodeToString(GoalProgram.serializer(), program))
        assertEquals(1, Snapshot(repository.current(), true).goalPrograms.size)

        repository.deleteGoalProgram(program.id) // the real deletion detaches its goals (GoalLifecycle.deletingProgram)

        val after = Snapshot(repository.current(), true)
        assertTrue("the program is gone from the current snapshot", after.goalPrograms.isEmpty())
        val survivingGoal = after.goals.single { it.id == goal.id }
        assertEquals("the goal itself is untouched, not deleted", GoalStatus.ACTIVE, survivingGoal.status)
        assertTrue(
            "an orphaned goal must resolve as independent, not crash",
            GoalPrograms.trainingGoals(after.goalPrograms, after.goals).any { it.id == goal.id },
        )
    }

    @Test fun `deleting a pain report removes it from the current snapshot`() = repo { repository ->
        val now = System.currentTimeMillis()
        val pain = Pain("pain-1", "genou", "droit", 4, now, "Déclaré via assistant", setOf("zone"))
        repository.put("pain", pain.id, Codec.json.encodeToString(Pain.serializer(), pain))
        assertEquals(1, Snapshot(repository.current(), true).pain.size)

        repository.delete("pain", pain.id)

        assertTrue(Snapshot(repository.current(), true).pain.isEmpty())
    }
}

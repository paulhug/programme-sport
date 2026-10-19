package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.programmesport.*
import com.programmesport.experience.training.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Parcours de la séance vivante (Entraînement 2027) sur le **vrai réducteur** de séance, tenu en
 * mémoire : chaque geste devient une action réellement appliquée, et l'écran se redessine depuis la
 * scène du moteur. Données de DÉMONSTRATION (plan synthétique, aucune donnée personnelle).
 *
 * Ce qui est prouvé : la série se règle au pouce et le bouton dit exactement ce qui sera enregistré ;
 * le repos n'avance jamais seul ; l'annulation retire la série ; un matériel occupé fait attendre
 * l'étape puis la rend ; la pause ne laisse que « Reprendre » ; l'arrêt dit ce qui sera compté et
 * le bilan compare prévu et réalisé ; une correction garde l'identité de la série.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Training2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun exercise(id: String, fr: String, type: String = "strength") = Exercise(id, fr, fr, emptyList(), type, emptySet(),
        emptyMap(), emptyMap(), emptySet(), Technique("Installation", "Exécution contrôlée de démonstration.", "", "", "", "", ""))
    private val exercises = listOf(
        exercise("arm_circle", "Cercles de bras", "mobility"), exercise("bench", "Développé couché"),
        exercise("db_row", "Tirage haltère"), exercise("plank", "Gainage", "core"),
        exercise("run", "Course", "run"), exercise("wall_ball", "Lancers de wall ball"),
        exercise("db_bench", "Développé couché avec haltères"),
    ).associateBy { it.id }
    private fun step(id: String, ex: String, block: Block, sets: Int, reps: Int? = null, seconds: Int? = null,
        load: Load = Load(LoadKind.BODYWEIGHT), rest: Int, rir: Int? = null) =
        Step(id, ex, block, sets, reps, seconds, load = load, rest = rest, rir = rir, instruction = "Consigne de démonstration.", purpose = "Démonstration")
    private val plan = Plan("demo", "Haut du corps (démonstration)", "strength", listOf(
        step("w", "arm_circle", Block.WARMUP, 1, seconds = 60, rest = 0),
        step("b", "bench", Block.MAIN, 3, reps = 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 120, rir = 2),
        step("r", "db_row", Block.MAIN, 2, reps = 10, load = Load(LoadKind.OBJECT, 22.0, "single_db"), rest = 90),
        step("p", "plank", Block.CORE, 1, seconds = 40, rest = 0),
    ))

    /** Séance enchaînée de démonstration (D1) : course → station → course ; une transition fondée, une inconnue. */
    private val chainedPlan = Plan("hyrox", "Course et stations (démonstration)", "hyrox", listOf(
        Step("h1", "run", Block.MAIN, 1, seconds = 240, rest = 0, paceLow = 330, paceHigh = 345, instruction = "Courir.", purpose = "Démonstration"),
        step("h2", "wall_ball", Block.MAIN, 1, reps = 15, rest = 0),
        Step("h3", "run", Block.MAIN, 1, seconds = 240, rest = 0, paceLow = 330, paceHigh = 345, instruction = "Courir.", purpose = "Démonstration"),
    ))
    private val chain = ChainedPlan(listOf(
        ChainedPhase("p1", 1, "run", "Course 1", listOf("h1"), "5:30 à 5:45 /km"),
        ChainedPhase("p2", 2, "hyrox", "Station · Wall ball", listOf("h2")),
        ChainedPhase("p3", 3, "run", "Course 2", listOf("h3"), "5:30 à 5:45 /km"),
    ), listOf(ChainedTransition("p1", "p2", 30, "objectif explicite")))

    /** Le journal en mémoire : le vrai réducteur, une horloge de démonstration. */
    private inner class Store(start: Plan = plan) {
        var session by mutableStateOf(SessionReducer.start("s", start, T0))
        var cue by mutableStateOf<Pair<Long, Cue>?>(null)
        // Horloge de démonstration lue par l'écran : la changer redessine, comme le ferait le minuteur d'affichage.
        var wall by mutableLongStateOf(T0)
        var mono by mutableLongStateOf(10_000L)
        private var n = 0L
        val sent = mutableListOf<TrainingCommand>()
        fun wait(seconds: Int) { wall += seconds * 1000L; mono += seconds * 1000L }
        fun send(c: TrainingCommand) {
            sent += c
            val id = "a${++n}"
            val a = when (c) {
                is TrainingCommand.Act -> Action(id, session.id, c.kind, wall, mono, BOOT, target = c.target)
                is TrainingCommand.Validate -> Action(id, session.id, ActionKind.VALIDATE, wall, mono, BOOT, c.result)
                is TrainingCommand.Correct -> Action(id, session.id, ActionKind.EDIT_RESULT, wall, mono, BOOT, c.result, c.result.id)
                is TrainingCommand.UndoEdit -> Action(id, session.id, ActionKind.UNDO_PLAN_EDIT, wall, mono, BOOT)
            }
            val before = session
            session = SessionReducer.apply(session, a)
            TrainingCues.forAction(a.kind, before, session) { exercises[it]?.fr ?: it }?.let { cue = n to it }
        }
        val timers = TimerReader { t -> t.frozen?.let { it * 1000L } ?: (t.seconds * 1000L - (mono - t.mono)).coerceAtLeast(0) }
    }

    private fun show(store: Store, minimize: (() -> Unit)? = null, elapsedFr: String? = null, pain: (() -> Unit)? = null,
        fontScale: Float = 1f, frame: androidx.compose.ui.unit.DpSize? = null, chain: ChainedPlan? = null,
        words: SessionWords = SessionWords(), inventory: List<Equipment> = emptyList()) = compose.setContent {
        val d = androidx.compose.ui.platform.LocalDensity.current
        CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale)) {
        androidx.compose.foundation.layout.Box(frame?.let { androidx.compose.ui.Modifier.size(it) } ?: androidx.compose.ui.Modifier) {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            val s = store.session
            if (s.finished == null) TrainingLive2027(
                LiveSessions.scene(LiveInputs(s, exercises, ProbeClock(store.wall, store.mono, BOOT), words = words)),
                store.timers, busy = false, send = store::send, openExercise = {},
                tools = TrainingTools(pain = pain, timeline = { TrainingReports.timeline(s, exercises, ZoneId.of("Europe/Paris")) }),
                cue = store.cue, elapsedFr = elapsedFr, newId = { "set-${s.actual.size + 1}" }, now = { store.wall }, minimize = minimize, chain = chain)
            else TrainingRecap2027(TrainingReports.of(s, exercises, DurationView.Elapsed(s.finished!! - s.started), ZoneId.of("Europe/Paris"), words = words),
                onClose = {}, openExercise = {}, send = store::send,
                correction = { id -> s.actual.find { it.id == id }?.let { r -> SetDraft.correcting(s.plan.steps.first { it.id == r.step }, r) } })
        }
        }
        }
    }

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config
        .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
    private fun bottom(tag: String) = compose.onNodeWithTag(tag).performClick()
    /** Un texte affiché quelque part sous le nœud [tag] (les cartes ne fusionnent pas toutes leurs lignes). */
    private fun assertUnder(tag: String, text: String) = assertTrue("« $text » sous $tag",
        compose.onAllNodes(hasAnyAncestor(hasTestTag(tag)) and hasText(text, substring = true, ignoreCase = true), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty() ||
        compose.onAllNodes(hasTestTag(tag) and hasText(text, substring = true, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty())

    /** Échauffement minuté puis premier exercice, comme un utilisateur. */
    private fun throughWarmup(store: Store) {
        bottom("training-validate")
        compose.onNodeWithTag("training-transition").assertExists()
        bottom("training-ready")
        compose.onNodeWithTag("training-exercise").assertTextEquals("Développé couché")
    }

    @Test fun aSetIsAdjustedWithTheThumbAndValidatedExactlyAsShown() {
        val store = Store(); show(store)
        compose.onNodeWithTag("training-work").assertExists()
        // CL-11 : une mobilité au poids du corps ne dit pas « poids du corps ».
        compose.onNodeWithTag("training-validate").assertTextEquals("Valider · 1 min")
        assertFalse("Le minuteur ne valide rien", store.sent.any { it is TrainingCommand.Validate })
        throughWarmup(store)
        compose.onNodeWithTag("training-set-ordinal").assertTextEquals("Série 1 sur 3")
        assertEquals("8", text("training-reps-value"))
        tap("training-reps-minus")
        tap("training-load-minus")
        tap("training-rir-1")
        assertEquals("7", text("training-reps-value"))
        assertEquals("57,5 kg", text("training-load-value"))
        compose.onNodeWithTag("training-validate").assertTextContains("Valider · 7 rép. · 57,5 kg au total, barre comprise · RIR 1", substring = true)
        bottom("training-validate")
        val r = store.session.actual.last()
        assertEquals(7, r.reps); assertEquals(57.5, r.load.kg!!, 0.0); assertEquals(1, r.rir); assertNull("Aucun effort inventé", r.rpe)
        compose.onNodeWithTag("training-rest").assertExists()
        compose.onNodeWithTag("training-status").assertTextContains("Série 1 enregistrée. Repos 2 min.", substring = true)
        assertUnder("training-next", "Ensuite · série 2 sur 3")
        // La série suivante repart de la charge réellement utilisée, et le dit.
        bottom("training-ready")
        assertEquals("57,5 kg", text("training-load-value"))
        compose.onNodeWithText("charge de la série précédente").assertExists()
    }

    @Test fun restNeverAdvancesByItselfAndUndoRemovesTheSet() {
        val store = Store(); show(store)
        throughWarmup(store)
        bottom("training-validate")
        store.wait(200)
        compose.waitUntil(5_000) { text("training-rest-state").startsWith("Repos prévu terminé") }
        assertEquals("Le repos écoulé ne fait pas avancer", Stage.REST, store.session.stage)
        compose.onNodeWithTag("training-ready").assertExists()
        tap("training-undo-last")
        assertEquals(0, store.session.actual.count { it.step == "b" })
        assertEquals(1, store.session.corrections.size)
        compose.onNodeWithTag("training-transition").assertExists()
        compose.onNodeWithTag("training-ready").assertTextContains("Commencer · Développé couché", substring = true)
    }

    @Test fun busyEquipmentWaitsAndComesBackFromTheRail() {
        val store = Store(); show(store)
        throughWarmup(store)
        tap("training-occupied")
        assertEquals(setOf("b"), store.session.pending)
        compose.onNodeWithTag("training-ready").assertTextContains("Commencer · Tirage haltère", substring = true)
        // L'étape attend dans le rail ; on la rouvre depuis son détail.
        tap("training-rail-b")
        assertUnder("training-step-detail", "Remise à plus tard")
        tap("training-detail-return-b")
        bottom("training-ready")
        compose.onNodeWithTag("training-set-ordinal").assertTextEquals("Série 1 sur 3")
        assertEquals("b", store.session.current)
    }

    @Test fun pauseLeavesOnlyResume() {
        val store = Store(); show(store)
        throughWarmup(store)
        compose.onNodeWithTag("training-pause").performClick()
        compose.onNodeWithTag("training-paused").assertExists()
        compose.onNodeWithTag("training-validate").assertDoesNotExist()
        compose.onNodeWithTag("training-occupied").assertDoesNotExist()
        compose.onNodeWithTag("training-pause").assertDoesNotExist()
        bottom("training-resume")
        compose.onNodeWithTag("training-work").assertExists()
    }

    @Test fun stoppingEarlySaysWhatWillCountAndTheReportComparesPlannedAndDone() {
        val store = Store(); show(store)
        throughWarmup(store)
        tap("training-reps-minus"); tap("training-reps-minus")
        bottom("training-validate")
        tap("training-finish")
        compose.onNodeWithTag("training-finish-body").assertTextEquals(
            "Seules les 2 séries validées seront comptées. 3 étapes non faites ne seront pas déclarées réalisées.")
        compose.onNodeWithTag("training-finish-confirm").assertTextEquals("Arrêter et garder les 2 séries")
        bottom("training-finish-confirm")
        assertEquals(Stage.ABORTED, store.session.stage)
        compose.onNodeWithTag("training-recap-outcome").assertTextEquals("Séance partiellement réalisée : vos 2 séries faites comptent, la séance ne compte pas comme réalisée")
        assertUnder("training-recap-line-b", "Partiel · 1 sur 3")
        assertUnder("training-recap-line-b", "−2 rép. par rapport à la cible")
        assertUnder("training-recap-line-r", "Non fait")
        // Correction après coup : seule la valeur change, l'identité et l'instant restent.
        val original = store.session.actual.first { it.step == "b" }
        tap("training-correct-${original.id}")
        tap("training-correct-reps-plus")
        tap("training-correct-save")
        val corrected = store.session.actual.first { it.step == "b" }
        assertEquals(original.id, corrected.id); assertEquals(original.at, corrected.at); assertEquals(7, corrected.reps)
        assertUnder("training-recap-line-b", "corrigée")
    }

    /** CV-SEANCE-6 : sans série, l'arrêt ne promet pas « sans enregistrer » ; la séance reste dans l'historique, abandonnée. */
    @Test fun stoppingWithoutAnySetSaysTheSessionStaysInTheHistory() {
        val store = Store(); show(store)
        compose.onNodeWithTag("training-finish").assertTextEquals("Arrêter la séance")
        tap("training-finish")
        compose.onNodeWithTag("training-finish-body").assertTextEquals(
            "Rien ne sera compté comme réalisé : ni performance, ni fatigue. La séance restera dans l'historique comme « abandonnée » ; vous pourrez l'y supprimer.")
        compose.onNodeWithTag("training-finish-confirm").assertTextEquals("Arrêter sans rien compter")
        bottom("training-finish-confirm")
        assertEquals(Stage.ABORTED, store.session.stage)
        assertTrue(store.session.actual.isEmpty())
    }

    /**
     * Recette Galaxy 0.46 : la séance se réduit sans rien écrire ; les outils secondaires sont rangés
     * derrière une seule entrée, par intention ; un code d'horloge du runtime n'atteint jamais l'écran.
     */
    @Test fun minimizingWritesNothingAndSecondaryToolsAreGroupedBehindOneEntry() {
        var minimized = 0
        var pains = 0
        val store = Store(); show(store, minimize = { minimized++ }, elapsedFr = "Durée inconnue · LEGACY_NO_ORIGIN", pain = { pains++ })
        val progress = text("training-progress")
        assertFalse(progress, progress.contains("LEGACY"))
        compose.onNodeWithTag("training-progress").assertTextContains("séance commencée avant que l'application mesure le temps", substring = true)
        compose.onNodeWithTag("training-minimize").performClick()
        assertEquals(1, minimized)
        assertTrue("Réduire n'engage aucune action de séance", store.sent.isEmpty())
        throughWarmup(store)
        // Sous le contenu : seulement deux portes, jamais huit boutons au même niveau.
        compose.onNodeWithTag("training-tools-entry").assertExists()
        compose.onNodeWithText("Signaler une douleur").assertDoesNotExist()
        tap("training-tools-entry")
        compose.onNodeWithTag("training-tools-sheet").assertExists()
        compose.onNodeWithText("SIGNALER ET CONSULTER").assertExists()
        compose.onNodeWithText("FIN DE SÉANCE").assertExists()
        compose.onNodeWithText("Signaler une douleur").performClick()
        assertEquals(1, pains)
        compose.onNodeWithTag("training-tools-sheet").assertDoesNotExist()
        compose.onNodeWithTag("training-tools").performClick()
        compose.onNodeWithTag("training-finish-tool").performScrollTo().performClick()
        compose.onNodeWithTag("training-finish-body").assertTextEquals(
            "Seule la série validée sera comptée. 3 étapes non faites ne seront pas déclarées réalisées.")
        assertEquals(Stage.WORK, store.session.stage)
    }

    /**
     * D4 (R17) : la boucle série / repos se joue au pouce, dans le tiers inférieur, sans mode à activer — minuteur d'une
     * série minutée, − / + de la valeur la plus probable, « +30 s », pause et action principale. La pause n'est plus en haut.
     */
    @Test fun theSetAndRestLoopIsPlayedWithTheThumbAtTheBottom() {
        val store = Store(); show(store)
        val height = compose.onRoot().getBoundsInRoot().bottom
        fun inThumbZone(tag: String) = assertTrue("$tag dans le tiers inférieur",
            compose.onNodeWithTag(tag).getBoundsInRoot().top >= height * 2 / 3)
        listOf("training-timer-start", "training-pause", "training-validate").forEach(::inThumbZone)
        throughWarmup(store)
        listOf("training-thumb-minus", "training-thumb-plus", "training-pause", "training-validate").forEach(::inThumbZone)
        compose.onAllNodesWithTag("training-pause").assertCountEquals(1)
        compose.onNodeWithTag("training-thumb-minus").performClick()
        assertEquals("Le pas du pouce règle la même série que la carte", "7", text("training-reps-value"))
        compose.onNodeWithTag("training-validate").assertTextContains("Valider · 7 rép.", substring = true)
        bottom("training-validate")
        listOf("training-extend", "training-pause", "training-ready").forEach(::inThumbZone)
        compose.onNodeWithTag("training-extend").performClick()
        assertTrue(store.sent.any { it is TrainingCommand.Act && it.kind == ActionKind.EXTEND })
        compose.onNodeWithTag("training-pause").performClick()
        compose.onNodeWithTag("training-paused").assertExists()
        inThumbZone("training-resume")
    }

    /** Petit écran (360 × 640 dp) et police 200 % : la rangée du pouce tient sur une ligne, entière, dans la moitié basse. */
    @Test fun onASmallScreenWithLargeTextTheThumbRowStaysOneLineAndReachable() {
        val store = Store(); show(store, fontScale = 2f, frame = androidx.compose.ui.unit.DpSize(360.dp, 640.dp))
        throughWarmup(store)
        val row = compose.onNodeWithTag("training-thumb-row").getBoundsInRoot()
        assertTrue("une seule ligne (${row.bottom - row.top})", row.bottom - row.top <= 64.dp)
        assertTrue("dans la moitié basse", row.top >= 320.dp)
        assertTrue("entière dans l'écran", compose.onNodeWithTag("training-validate").getBoundsInRoot().bottom <= 640.dp)
        compose.onNodeWithContentDescription("Mettre la séance en pause").assertExists()
        compose.onNodeWithTag("training-thumb-plus").performClick()
        assertEquals("9", text("training-reps-value"))
    }

    /** D1 : chaque phase garde sa métrique ; une transition fondée est un repère, une inconnue le reste. */
    @Test fun aChainedSessionSaysItsPhasesAndNeverInventsATransition() {
        val store = Store(chainedPlan); show(store, chain = chain)
        compose.onNodeWithTag("training-phase").assertTextContains("Phase 1 sur 3 · Course 1", substring = true)
        compose.onNodeWithTag("training-phase").assertTextContains("5:30 à 5:45 /km", substring = true)
        assertUnder("training-rail-h3", "3 · Course 2")
        // CL-11 : une course au poids du corps ne dit pas « Poids du corps » (la durée et l'allure disent tout).
        assertTrue("course sans « Poids du corps »", compose.onAllNodes(hasAnyAncestor(hasTestTag("training-work")) and hasText("Poids du corps", substring = true),
            useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("training-validate").assertTextEquals("Valider · 4 min")
        bottom("training-validate")
        compose.onNodeWithTag("training-chain-transition").assertTextEquals("Transition Course 1 → Station · Wall ball · 30 s (objectif explicite)")
        bottom("training-ready")
        compose.onNodeWithTag("training-phase").assertTextContains("Phase 2 sur 3 · Station · Wall ball", substring = true)
        bottom("training-validate")
        compose.onNodeWithTag("training-chain-transition").assertTextEquals("Transition Station · Wall ball → Course 2 · durée inconnue")
        assertTrue("Aucune durée de transition écrite dans la séance", store.session.actual.none { it.step.startsWith("p") })
    }

    /** Une phase qui finit sur un repos annonce déjà la transition vers la suivante. */
    @Test fun aPhaseEndingOnARestAlreadySaysTheTransition() {
        val withRest = chainedPlan.copy(steps = chainedPlan.steps.map { if (it.id == "h1") it.copy(rest = 60) else it })
        val store = Store(withRest); show(store, chain = chain)
        bottom("training-validate")
        compose.onNodeWithTag("training-rest").assertExists()
        compose.onNodeWithTag("training-chain-transition").assertTextEquals("Transition Course 1 → Station · Wall ball · 30 s (objectif explicite)")
    }

    @Test fun thePreviewOfAChainedSessionShowsPhasesAndHonestTransitions() {
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                TrainingPreview2027(PlanPreviews.of(chainedPlan, exercises), busy = false, error = null, onStart = {}, onDismiss = {}, openExercise = {}, chain = chain)
            }
        }
        compose.onNodeWithTag("training-preview-phase-p2").performScrollTo().assertTextContains("Phase 2 sur 3", substring = true, ignoreCase = true)
        compose.onNodeWithTag("training-preview-transition-p2").assertTextEquals("Transition Course 1 → Station · Wall ball · 30 s (objectif explicite)")
        compose.onNodeWithTag("training-preview-transition-p3").assertTextContains("durée inconnue", substring = true)
        compose.onNodeWithTag("training-preview-score-share").assertTextContains("1 transition de durée inconnue, non comptée", substring = true)
        // CL-11 : la station au poids du corps le dit ; les courses, non.
        assertEquals(1, compose.onAllNodesWithText("Poids du corps", useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onNodeWithTag("training-preview-score-phase-p3").performScrollTo().performClick()
        assertEquals("Phase 3 sur 3 · Course 2", text("training-preview-score-phase"))
    }

    @Test fun thePreviewShowsTheWholePrescriptionAndStartsOnlyOnTap() {
        var started = 0
        val run = Plan("run", "Course facile (démonstration)", "run", listOf(
            Step("r1", "run", Block.MAIN, 1, seconds = 1200, rest = 0, paceLow = 345, paceHigh = 365, instruction = "Courir facile.", purpose = "Démonstration"),
            Step("r2", "run", Block.COOLDOWN, 1, seconds = 300, rest = 0, instruction = "Ralentir.", purpose = "Démonstration"),
        ))
        val all = exercises + ("run" to exercise("run", "Course facile", "run"))
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                TrainingPreview2027(PlanPreviews.of(run, all), busy = false, error = null, onStart = { started++ }, onDismiss = {}, openExercise = {})
            }
        }
        assertUnder("training-preview-step-r1", "Allure 5:45 à 6:05 /km")
        assertUnder("training-preview-issues", PrescriptionIssue.PACE_MISSING.messageFr)
        assertEquals(0, started)
        compose.onNodeWithTag("training-start").performClick()
        assertEquals(1, started)
    }

    @Test fun thePreviewSaysWhyAnAdjustedDoseChangedAndDatesItFromTheJournal() {
        // Reprise après 18 jours (moteur actuel : `PrescriptionAdjustment` « return ») ; la date vient du journal.
        val baseline = DoseReference(4, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150)
        val plan = Plan("upper", "Haut du corps", "strength", listOf(
            Step("b1", "bench", Block.MAIN, 3, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150, instruction = "", purpose = "",
                adjustment = PrescriptionAdjustment("return", "Reprise · étape 2/3, cible 80 %…", listOf("a0"), baseline, "a0", 2, 18, 80)),
        ))
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                TrainingPreview2027(PlanPreviews.of(plan, exercises, ZoneId.of("Europe/Paris")) { if (it == "a0") 1_790_150_400_000L else null },
                    busy = false, error = null, onStart = {}, onDismiss = {}, openExercise = {})
            }
        }
        compose.onNodeWithTag("training-preview-why-b1", useUnmergedTree = true).performScrollTo()
        assertUnder("training-preview-why-b1", "Reprise après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant.")
        assertUnder("training-preview-why-b1", "4 → 3 séries depuis le 23 septembre.")
        // Les mots bruts du moteur ne sont plus affichés quand la cause est connue.
        compose.onAllNodesWithText("Adapté :", substring = true).assertCountEquals(0)
    }

    // — CV-SEANCE-8 : une séance, une durée, les mêmes mots de l'aperçu au bilan (DÉMONSTRATION). —

    private val dumbbells = Equipment("dumbbells", "Paire d’haltères", LoadKind.PAIR)
    private val choosePlan = Plan("on-demand-strength", "Musculation · haut du corps", "strength", listOf(
        Step("d", "db_bench", Block.MAIN, 2, 8, load = Load(LoadKind.PAIR, null, "dumbbells"), rest = 60, tempo = "3111", rir = 2,
            instruction = "Consigne de démonstration.", purpose = ""),
        step("p", "plank", Block.CORE, 1, seconds = 40, rest = 0),
    ))
    private val chooseRequest = OnDemandRequest2027(OnDemandKind2027.STRENGTH, 45, focus = OnDemandFocus2027.UPPER_BODY)
    private val chooseWords = SessionWords(chooseRequest, equipment = listOf(dumbbells))

    private fun assertNoInternalWords() = listOf("inconnu", "RIR cible", "Tempo :", "Objectif non indiqué", "3111", "dumbbells", "on-demand").forEach {
        assertTrue("« $it » affiché", compose.onAllNodes(hasText(it, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    /** 360 dp × 200 % : l'aperçu d'une séance changée dit « À savoir », la même durée et la charge à choisir sur place. */
    @Test fun thePreviewOfAChangedSessionSaysWhatToKnowOneDurationAndTheLoadToChoose() {
        val know = OnDemandWords.lines(OnDemandReport2027(chooseRequest, PlanDurations.minutes(choosePlan), 45,
            sessionEquipmentFr = listOf("Paire d’haltères")), ZoneId.of("Europe/Paris"), T0)
        val preview = PlanPreviews.of(choosePlan, exercises, ZoneId.of("Europe/Paris"), chooseWords, know)
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, 2f)) {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(360.dp, 640.dp)) {
                    MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                        TrainingPreview2027(preview, busy = false, error = null, onStart = {}, onDismiss = {}, openExercise = {})
                    }
                }
            }
        }
        compose.onNodeWithText("Musculation · haut du corps", substring = true).assertExists()
        assertTrue(text("training-preview-summary").startsWith(PlanDurations.approxFr(choosePlan) + " · estimation"))
        compose.onNodeWithTag("training-preview-know").performScrollTo().assertExists()
        know.linesFr.forEach { assertUnder("training-preview-know", it) }
        assertUnder("training-preview-step-d", "Charge à choisir sur place (Paire d’haltères)")
        assertUnder("training-preview-step-d", "Garder 2 répétitions en réserve")
        assertNoInternalWords()
        // Une séance du programme n'a pas de bloc « À savoir ».
        assertNull(PlanPreviews.of(plan, exercises).know)
    }

    /** 360 dp × 200 % : la séance vivante dit la durée de l'aperçu ; « À choisir » n'est jamais un kilo, « Valider » attend la saisie. */
    @Test fun aLoadToChooseOnSiteIsNeverInventedAndRequiredBeforeValidating() {
        val store = Store(choosePlan)
        show(store, fontScale = 2f, frame = androidx.compose.ui.unit.DpSize(360.dp, 640.dp), words = chooseWords)
        assertEquals("Séance en cours · ${PlanDurations.approxFr(choosePlan)} prévues", text("training-planned"))
        compose.onNodeWithTag("training-exercise").assertTextEquals("Développé couché avec haltères")
        assertEquals("À choisir", text("training-load-value"))
        assertUnder("training-set-card", "Indiquez la charge réellement utilisée.")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        compose.onNodeWithTag("training-load-entry").performScrollTo().performTextInput("14")
        compose.onNodeWithTag("training-validate").assertIsEnabled()
        bottom("training-validate")
        assertEquals(14.0, store.session.actual.single().load.kg!!, 0.0)
        assertNoInternalWords()
    }

    /** Le bilan dit la durée prévue de l'aperçu, à côté du temps réel, et les mêmes noms. */
    @Test fun theReportSaysThePlannedDurationOfThePreview() {
        val store = Store(choosePlan)
        store.send(TrainingCommand.Act(ActionKind.ABORT))
        show(store, words = chooseWords)
        assertEquals("Prévu : ${PlanDurations.approxFr(choosePlan)}", text("training-recap-planned"))
        compose.onNodeWithText("Développé couché avec haltères", substring = true).assertExists()
        assertNoInternalWords()
    }

    private companion object {
        const val T0 = 1_791_540_000_000L
        const val BOOT = "1"
    }
}

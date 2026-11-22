package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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

    /** Le journal en mémoire : le vrai réducteur, une horloge de démonstration. */
    private inner class Store {
        var session by mutableStateOf(SessionReducer.start("s", plan, T0))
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
        next: NextAfterSessionScene? = null, openNext: ((String) -> Unit)? = null,
        liveAdapt: ((LiveAdaptationSignal) -> Unit)? = null, nextUnavailableFr: String? = null,
        nextLoad: (String) -> NextSetLoadProposal? = { null }) = compose.setContent {
        CompositionLocalProvider(LocalNextSetLoad provides nextLoad) {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            val s = store.session
            if (s.finished == null) TrainingLive2027(
                LiveSessions.scene(LiveInputs(s, exercises, ProbeClock(store.wall, store.mono, BOOT))),
                store.timers, busy = false, send = store::send, openExercise = {},
                tools = TrainingTools(pain = pain, timeline = { TrainingReports.timeline(s, exercises, ZoneId.of("Europe/Paris")) }, liveAdapt = liveAdapt),
                cue = store.cue, elapsedFr = elapsedFr, newId = { "set-${s.actual.size + 1}" }, now = { store.wall }, minimize = minimize,
                // Load steps are offered only for confirmed equipment (LiveSetLoadSteps): the bench bar is confirmed here.
                inventory = listOf(Equipment("bar20", "Barre de démonstration", LoadKind.BAR_TOTAL, values = listOf(57.5, 60.0, 62.5), tare = 20.0, confirmed = true)))
            else TrainingRecap2027(TrainingReports.of(s, exercises, DurationView.Elapsed(s.finished!! - s.started), ZoneId.of("Europe/Paris")),
                onClose = {}, openExercise = {}, send = store::send,
                correction = { id -> s.actual.find { it.id == id }?.let { r -> SetDraft.correcting(s.plan.steps.first { it.id == r.step }, r) } },
                next = next, openNext = openNext, nextUnavailableFr = nextUnavailableFr)
        }
        }
    }

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config
        .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
    // At large text sizes the commands join the scrolling content: reach them as a person would.
    private fun bottom(tag: String) = compose.onNodeWithTag(tag).also { node -> runCatching { node.performScrollTo() } }.performClick()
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

    @Test fun aResultPhraseOnlyPreparesTheDraftUntilTheExistingValidation() {
        val store = Store(); show(store); throughWarmup(store)
        val before = store.session
        val sent = store.sent.size
        tap("training-phrase-open")
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextInput("12 à 55,5")
        compose.onNodeWithTag("training-phrase-preview").performScrollTo().assertTextContains("barre comprise", substring = true)
        assertEquals(before, store.session); assertEquals(sent, store.sent.size)
        tap("training-phrase-apply")
        assertEquals(before, store.session); assertEquals(sent, store.sent.size)
        bottom("training-validate")
        val result = store.session.actual.last()
        assertEquals(12, result.reps); assertEquals(55.5, result.load.kg!!, 0.0)
        assertEquals(LoadKind.BAR_TOTAL, result.load.kind); assertEquals(20.0, result.load.tare!!, 0.0)
        assertEquals(before.actual.size + 1, store.session.actual.size)
    }

    @Test fun strengthEffortCanBeReportedAsRpeWithoutInventingRir() {
        val store = Store(); show(store); throughWarmup(store)
        tap("training-rir-2")
        val before = store.session
        tap("training-effort-mode-rpe")
        assertFalse("Changer d’échelle ne convertit pas un ressenti", text("training-validate").contains("RIR"))
        assertFalse("Le RPE reste inconnu avant un choix", text("training-validate").contains("RPE"))
        compose.onNodeWithTag("training-rpe-9").performScrollTo().performClick()
        assertEquals("Le ressenti prépare seulement la saisie", before, store.session)
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        bottom("training-validate")
        val result = store.session.actual.last()
        assertEquals(9.0, result.rpe!!, 0.0)
        assertNull("Aucune conversion de RPE en répétitions en réserve", result.rir)
        tap("training-finish")
        bottom("training-finish-confirm")
        tap("training-correct-${result.id}")
        tap("training-correct-rpe-8")
        assertEquals("Une correction reste un brouillon jusqu'à Enregistrer", result, store.session.actual.last())
        tap("training-correct-save")
        val corrected = store.session.actual.last()
        assertEquals(result.id, corrected.id)
        assertEquals(result.at, corrected.at)
        assertEquals(8.0, corrected.rpe!!, 0.0)
        assertNull(corrected.rir)
    }

    @Test
    @Config(qualifiers = "fr-rFR-w360dp-h800dp")
    fun setMetricsAndControlsStayUsableAtTwoHundredPercent() {
        val store = Store()
        compose.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                    val session = store.session
                    TrainingLive2027(LiveSessions.scene(LiveInputs(session, exercises, ProbeClock(store.wall, store.mono, BOOT))),
                        store.timers, false, store::send, openExercise = {}, newId = { "set-${session.actual.size + 1}" }, now = { store.wall },
                        inventory = listOf(Equipment("bar20", "Barre de démonstration", LoadKind.BAR_TOTAL, values = listOf(57.5, 60.0, 62.5), tare = 20.0, confirmed = true)))
                }
            }
        }
        throughWarmup(store)
        val value = compose.onNodeWithTag("training-load-value", useUnmergedTree = true).performScrollTo()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        value.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertTrue("Le chiffre complet est mis en page", layouts.isNotEmpty())
        assertFalse("La charge ne s'écrase pas entre les commandes à 200 %", layouts.any { it.hasVisualOverflow })
        val before = store.session
        tap("training-load-minus")
        assertEquals(before, store.session)
        assertEquals("57,5 kg", text("training-load-value"))
        bottom("training-validate")
        assertEquals(57.5, store.session.actual.last().load.kg!!, 0.0)
    }

    @Test fun aLowerAvailableLoadOnlyPreparesTheNextDraftUntilValidation() {
        val store = Store()
        val inventory = listOf(Equipment("bar20", "Barre de démonstration", LoadKind.BAR_TOTAL,
            values = listOf(20.0, 50.0, 60.0), tare = 20.0, confirmed = true))
        show(store, nextLoad = { id ->
            val step = plan.steps.firstOrNull { it.id == id }
            val previous = store.session.actual.lastOrNull { it.step == id }
            if (step == null || previous == null) null else NextSetLoad.propose(previous, step, inventory)
        })
        throughWarmup(store)
        tap("training-rir-1")
        bottom("training-validate")
        val previous = store.session.actual.last()
        bottom("training-ready")
        assertEquals("60 kg", text("training-load-value"))
        val before = store.session
        tap("training-next-load-prepare")
        assertEquals("Préparer la charge n'écrit aucun résultat", before, store.session)
        assertEquals("50 kg", text("training-load-value"))
        bottom("training-validate")
        assertEquals(previous, store.session.actual.first { it.id == previous.id })
        assertEquals(50.0, store.session.actual.last().load.kg!!, 0.0)
        assertEquals(2, store.session.actual.last().ordinal)
    }

    @Test fun askingToAdaptDoesNotValidateTheDraftOrAdvanceTheSession() {
        val offered = mutableListOf<LiveAdaptationSignal>()
        val store = Store(); show(store, liveAdapt = { offered += it }); throughWarmup(store)
        tap("training-reps-minus")
        val before = store.session
        val sent = store.sent.size
        tap("training-too-hard")
        tap("training-fatigue")
        assertEquals(listOf(LiveAdaptationSignal.TOO_HARD, LiveAdaptationSignal.FATIGUE), offered)
        assertEquals(before, store.session)
        assertEquals(sent, store.sent.size)
        assertEquals("7", text("training-reps-value"))
        bottom("training-validate")
        assertEquals(7, store.session.actual.last().reps)
    }

    @Test fun aSetIsAdjustedWithTheThumbAndValidatedExactlyAsShown() {
        val store = Store(); show(store)
        compose.onNodeWithTag("training-work").assertExists()
        compose.onNodeWithTag("training-validate").assertTextContains("Valider · 1 min · poids du corps", substring = true)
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

    @Test fun stoppingAfterASetAndAnEquipmentDeferralKeepsThePerformedSetInTheReport() {
        val store = Store(); show(store)
        throughWarmup(store)
        bottom("training-validate")
        bottom("training-ready")
        val result = store.session.actual.single { it.step == "b" }
        tap("training-occupied")
        assertTrue("b" in store.session.pending)
        tap("training-finish")
        bottom("training-finish-confirm")
        assertEquals(result, store.session.actual.single { it.step == "b" })
        assertUnder("training-recap-line-b", "Partiel · 1 sur 3")
        compose.onNodeWithTag("training-recap-set-${result.id}").assertExists()
        assertUnder("training-recap-line-r", "Interrompu")
        compose.onNodeWithText("Fermer").performScrollTo().assertIsDisplayed()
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
        compose.onNodeWithTag("training-recap-outcome").assertTextEquals(
            "Séance partiellement réalisée : tes 2 séries faites comptent, la séance ne compte pas comme réalisée")
        assertUnder("training-recap-line-b", "Partiel · 1 sur 3")
        assertUnder("training-recap-line-b", "−2 rép. par rapport à la cible")
        assertUnder("training-recap-line-r", "Interrompu · la séance s'est arrêtée avant cette étape")
        // Correction après coup : seule la valeur change, l'identité et l'instant restent.
        val original = store.session.actual.first { it.step == "b" }
        tap("training-correct-${original.id}")
        tap("training-correct-reps-plus")
        tap("training-correct-save")
        val corrected = store.session.actual.first { it.step == "b" }
        assertEquals(original.id, corrected.id); assertEquals(original.at, corrected.at); assertEquals(7, corrected.reps)
        assertUnder("training-recap-line-b", "corrigée")
    }

    /** D-14 : le bilan se termine par « Et maintenant » ; la prochaine séance s'ouvre en aperçu, les constats gardent leur nature. */
    @Test fun theReportEndsWithWhatComesNextAndOpensItsPreview() {
        val opened = mutableListOf<String>()
        val next = NextAfterSessionScene("Haut du corps", "demain à 18h30", "upper-b", NextChange.CHANGED,
            "Découle de cette séance — Développé couché : +2,5 kg depuis le 30 octobre.",
            listOf(LearnedLine("Ta charge au développé couché monte depuis trois séances.", "mesuré")), null)
        val store = Store(); show(store, next = next, openNext = { opened += it })
        throughWarmup(store)
        bottom("training-validate")
        tap("training-finish")
        bottom("training-finish-confirm")
        compose.onNodeWithTag("training-recap-next").performScrollTo().assertExists()
        assertUnder("training-recap-next-session", "Prochaine séance : Haut du corps · demain à 18h30")
        compose.onNodeWithTag("training-recap-change", useUnmergedTree = true)
            .assertTextEquals("Découle de cette séance — Développé couché : +2,5 kg depuis le 30 octobre.")
        assertUnder("training-recap-learned", "Ta charge au développé couché monte depuis trois séances.")
        assertUnder("training-recap-learned", "mesuré")
        tap("training-recap-next-session")
        assertEquals(listOf("upper-b"), opened)
    }

    /** CV-SEANCE-6 : sans série, l'arrêt ne promet pas « sans enregistrer » ; la séance reste dans l'historique, abandonnée. */
    @Test fun aFailedNextSessionCalculationStillLeavesTheActualReviewUsable() {
        val failure = "La suite n’a pas pu être calculée. Tu peux retrouver ton programme depuis Jour."
        val store = Store(); show(store, nextUnavailableFr = failure)
        throughWarmup(store)
        tap("training-finish")
        bottom("training-finish-confirm")
        compose.onNodeWithTag("training-recap-reading").performScrollTo().assertExists()
        compose.onNodeWithTag("training-recap-change").performScrollTo().assertTextEquals(failure)
        compose.onNodeWithText("Calcul de la suite…").assertDoesNotExist()
        assertEquals(1, store.session.actual.size)
    }

    @Test fun stoppingWithoutAnySetSaysTheSessionStaysInTheHistory() {
        val store = Store(); show(store)
        compose.onNodeWithTag("training-finish").assertTextEquals("Arrêter la séance")
        tap("training-finish")
        compose.onNodeWithTag("training-finish-body").assertTextEquals(
            "Rien ne sera compté comme réalisé : ni performance, ni fatigue. La séance restera dans l'historique comme « abandonnée » ; tu pourras l'y supprimer.")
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
        compose.onNodeWithText("Signaler et consulter").assertExists()
        compose.onNodeWithText("Fin de séance").assertExists()
        compose.onNodeWithText("Signaler une douleur").performClick()
        assertEquals(1, pains)
        compose.onNodeWithTag("training-tools-sheet").assertDoesNotExist()
        compose.onNodeWithTag("training-tools").performClick()
        compose.onNodeWithTag("training-finish-tool").performScrollTo().performClick()
        compose.onNodeWithTag("training-finish-body").assertTextEquals(
            "Seule la série validée sera comptée. 3 étapes non faites ne seront pas déclarées réalisées.")
        assertEquals(Stage.WORK, store.session.stage)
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
        assertUnder("training-preview-step-r1", "La source de cette allure n’est pas conservée dans la prescription.")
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

    private companion object {
        const val T0 = 1_791_540_000_000L
        const val BOOT = "1"
    }
}

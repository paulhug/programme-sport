package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import com.programmesport.experience.training.*
import java.time.ZoneId
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Raccord de l'Entraînement 2027 au modèle de l'application (journal chiffré via `AppModel`).
 *
 * [TrainingCommand] est traduit en [SessionCommand] depuis la révision rendue, puis engagé par
 * [ActiveSessionRuntime.command] avec l'owner de composition. La transaction Android revérifie
 * [SessionActionSafety]. Annulation d'adaptation et éditeur restent les capacités du moteur réel.
 * [SessionTime] lit les millisecondes monotones et conserve une origine inconnue explicite.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrainingLiveHost(
    vm: AppModel,
    state: Snapshot,
    s: Session,
    busy: Boolean,
    exercise: (Exercise) -> Unit,
    routes: () -> Unit,
    pain: () -> Unit,
    finished: (String) -> Unit,
    /** Réduire la séance (WC-G46-TRAINING-01) : elle continue, la barre de reprise la ramène. */
    minimize: (() -> Unit)? = null,
    onAsk: ((AssistantContextSelection?, String) -> Unit)? = null,
) {
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val civil = rememberCivilClock(state.settings)
    val zone = civil.zone
    val runtime = vm.activeSession.runtime
    val gestureCurrent = trainingGestureCurrent()
    val dataEpoch by vm.dataEpoch.collectAsStateWithLifecycle()
    val observedEpoch by vm.dataEpoch.collectAsState()
    val owner = remember(s.id, dataEpoch) { runtime.attach() }
    DisposableEffect(owner) { onDispose { runtime.detach(owner) } }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val latestSession by rememberUpdatedState(s)
    val latestGestureCurrent by rememberUpdatedState(gestureCurrent)
    var clock by remember { mutableStateOf(runtime.clock.now()) }
    LaunchedEffect(lifecycle, runtime) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                clock = runtime.clock.now()
                runtime.state.value.session?.let { vm.activeSession.updateVoice(it, clock) }
                kotlinx.coroutines.delay(250)
            }
        }
    }
    val restrictions = remember(s, state.pain) { trainingRestrictions(s, state.pain, vm.pack, System.currentTimeMillis()) }
    // The scene's action probes read the SAME session clock as the recovery card below. A changed time
    // origin (reboot) recomputes it even when the session itself is unchanged, so an unknown rest is
    // never offered « +30 s » from a probe frozen on the previous origin.
    val probeOrigin = clock.boot
    val scene = remember(s, restrictions, probeOrigin) {
        val probe = runtime.clock.now()
        LiveSessions.scene(LiveInputs(s, exercises, ProbeClock(probe.wall, probe.mono, probe.boot), restrictions))
    }
    // The click captures its reviewed source in the existing Activity RAM memory BEFORE the sheet mounts.
    // Only the opaque key is saveable. A restored key without RAM never blesses today's source.
    val openings: LiveSheetReceiptMemory = androidx.lifecycle.viewmodel.compose.viewModel(key = "training-live-opening-reviews")
    openings.bindEpoch(vm.dataEpoch)
    var openingKey by rememberSaveable(s.id) { mutableStateOf<String?>(null) }
    // Volatile runtime events, claimed once while STARTED. No inferred/replayed action-size cues.
    val sent = remember(owner) { mutableMapOf<String, Session>() }
    var cue by remember { mutableStateOf<Pair<Long, Cue>?>(null) }
    var cueSource by remember { mutableStateOf<Session?>(null) }
    val cueGeneration = remember(owner) { longArrayOf(0) }
    LaunchedEffect(owner, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val generation = ++cueGeneration[0]
            try {
                runtime.cues(owner).collect { event ->
                    if (runtime.claim(event, owner)) {
                        val before = sent.remove(event.actionId) ?: latestSession
                        val after = withTimeoutOrNull(5_000) {
                            vm.state.first { snap -> snap.sessions.any { it.id == s.id && event.actionId in it.actions } }
                                .sessions.first { it.id == s.id }
                        }
                        if (after != null && generation == cueGeneration[0] && latestGestureCurrent() && runtime.attached(owner) &&
                            vm.dataEpoch.value == dataEpoch && SessionGuidanceAdmission.actionIsCurrent(after, event.actionId,
                                vm.state.value.sessions.singleOrNull { it.id == s.id })) {
                            TrainingCues.forAction(event.kind, before, after) { exercises[it]?.fr ?: it }
                                ?.let { cueSource = after; cue = (cue?.first ?: 0L) + 1 to it }
                        }
                    }
                }
            } finally { cueGeneration[0]++ }
        }
    }
    val timers = remember(runtime) { TimerReader { t -> SessionTime.remaining(t, runtime.clock.now()).millis } }
    fun send(c: TrainingCommand) {
        // Les gestes d'étape gardent leur révision rendue ; ils ne sont jamais réinterprétés sur le nouveau minuteur.
        // L'en-tête est aussi scellé : une ancienne reprise ne doit pas reprendre une pause ultérieure.
        val expected = expectedTrainingSource(c)
        val rendered = expected ?: latestSession
        if (!gestureCurrent() || !runtime.attached(owner) || vm.dataEpoch.value != dataEpoch ||
            expected != null && vm.state.value.sessions.singleOrNull { it.id == expected.id } != expected) {
            vm.message.value = "Cette commande appartient à une étape qui a changé. Relis la séance conservée."
            return
        }
        if (c is TrainingCommand.UndoEdit || c is TrainingCommand.Act && c.kind == ActionKind.UNDO_PLAN_EDIT) {
            vm.undoLiveEdit(rendered) { vm.message.value = it }
            return
        }
        val command = when (c) {
            is TrainingCommand.Act -> runtime.action(rendered, c.kind, target = c.target)
            is TrainingCommand.Validate -> runtime.action(rendered, ActionKind.VALIDATE, c.result)
            is TrainingCommand.Correct -> runtime.action(rendered, ActionKind.EDIT_RESULT, c.result, c.result.id)
            is TrainingCommand.UndoEdit -> return
        }
        sent[command.action.id] = rendered
        if (sent.size > 128) sent.remove(sent.keys.first())
        vm.sessionCommand(rendered, command, owner) {
            if (command.action.kind in setOf(ActionKind.FINISH, ActionKind.ABORT)) finished(rendered.id)
        }
    }
    val duration = SessionTime.reading(s, clock)
    val recovery = remember(s, clock) { SessionRecovery.inspect(s, clock) }
    val elapsed = duration.exactMillis?.let { "${HumanDuration.seconds(it / 1000)} depuis le début, pauses et repos compris" }
        ?: SessionClockWording.liveFr(LivePresence.startedFr(s, clock.wall, zone))
    // Fantôme de la dernière fois : pour chaque exercice, la séance la plus récente (hors celle-ci) qui l'a fait.
    val previous = remember(state.sessions, s.id, s.started, zone, minOf(civil.now, s.started), civil.refresh) {
        previousPerformances(state.sessions, s.id, zone, civil.now)
    }
    val nextLoads = remember(s, state.equipment) {
        val inventory = vm.pack.equipment.map { gear -> state.equipment.find { it.id == gear.id } ?: gear }
        s.plan.steps.mapNotNull { step ->
            s.actual.filter { it.step == step.id }.maxByOrNull { it.ordinal }?.let { previousSet ->
                step.id to NextSetLoad.propose(previousSet, step, inventory)
            }
        }.toMap()
    }
    val guidance = remember(vm.pack, s) { LiveStepGuidance.of(vm.pack, s) }
    val guidanceReader = remember(guidance) { { id: String -> guidance[id] } }
    val sourceCurrent: (Session) -> Boolean = remember(vm, owner, dataEpoch, gestureCurrent) { { source ->
        gestureCurrent() && runtime.attached(owner) && vm.dataEpoch.value == dataEpoch &&
            vm.state.value.sessions.singleOrNull { it.id == source.id } == source
    } }
    fun openReview(operation: String) {
        if (!sourceCurrent(s) || vm.busy.value || openingKey != null) {
            if (runtime.attached(owner) && vm.dataEpoch.value == dataEpoch)
                vm.message.value = "Relis la séance conservée et termine la revue déjà ouverte avant de demander une adaptation."
            return
        }
        val key = java.util.UUID.randomUUID().toString()
        openings.record(key, s, operation, vm.dataEpoch.value)
        openingKey = key
    }
    fun closeReview(key: String) {
        if (openingKey != key) return
        openings.find(key, vm.dataEpoch.value)?.let(openings::retire)
        openingKey = null
    }
    val explanation: ((TrainingExplanationRequest) -> Unit)? = remember(vm, owner, dataEpoch, onAsk, gestureCurrent) {
        onAsk?.let { ask -> { request ->
            val current = vm.state.value.sessions.singleOrNull { it.id == request.sessionId }
            val question = current?.takeIf { gestureCurrent() && runtime.attached(owner) && vm.dataEpoch.value == dataEpoch }
                ?.let { LiveStepGuidance.resolve(vm.pack, it, request) }
            if (question == null) vm.message.value = "Cette étape ou cette série a changé. Relis l’étape affichée avant de demander son explication."
            else ask(question.selection, question.prompt)
        } }
    }
    CompositionLocalProvider(LocalTrainingGestureCurrent provides gestureCurrent) {
    Surface(Modifier.fillMaxSize()) { CompositionLocalProvider(
        LocalTrainingSource provides s,
        LocalTrainingSourceCurrent provides sourceCurrent,
        LocalLiveStepGuidance provides guidanceReader,
        LocalTrainingExplanation provides explanation,
        LocalPreviousPerformance provides { id -> previous[id] },
        LocalNextSetLoad provides { id -> nextLoads[id] },
    ) {
        TrainingLive2027(
            scene, timers, busy, ::send,
            openExercise = { id -> exercises[id]?.let(exercise) },
            tools = TrainingTools(
                adapt = { openReview("editor:${PlanEditKind.REPLACE.name}") },
                liveAdapt = { openReview("adaptation:${it.name}") },
                liveBudget = { openReview("budget") },
                ask = onAsk?.let { ask -> {
                    if (sourceCurrent(s) && !vm.busy.value) ask(AssistantContextSelection(kind = "session", id = s.id), "Explique ma séance et comment adapter les prochains efforts.")
                    else if (runtime.attached(owner) && vm.dataEpoch.value == dataEpoch)
                        vm.message.value = "Relis la séance conservée avant de poser une question depuis cet ancien affichage."
                } },
                adaptEdit = { kind, target -> openReview("editor:" + listOfNotNull(kind.name, target).joinToString(":")) },
                pain = pain,
                route = if (s.plan.sport == "run") routes else null,
                timeline = { TrainingReports.timeline(s, exercises, zone) },
                // Note d'interruption et chronologie avec les mesures de santé de la séance : capacités existantes conservées.
                more = { SessionVoiceControls(vm, s); SessionContextControls(vm, s, busy) },
            ),
            inventory = vm.pack.equipment.map { gear -> state.equipment.find { it.id == gear.id } ?: gear },
            elapsedFr = elapsed,
            cue = cue,
            cueSource = cueSource,
            correction = { id -> s.actual.find { it.id == id }?.let { r -> s.plan.steps.find { it.id == r.step }?.let { SetDraft.correcting(it, r) } } },
            minimize = minimize,
            recovery = recovery,
            recoveryClock = runtime.clock::now,
        )
    } }
    val shownKey = openingKey
    val opening = shownKey?.let { openings.find(it, maxOf(dataEpoch, observedEpoch)) }
    if (shownKey != null && opening != null && opening.source.id == s.id) {
        val openingCurrent = { runtime.attached(owner) && vm.dataEpoch.value == dataEpoch && openingKey == shownKey &&
            openings.find(shownKey, vm.dataEpoch.value) === opening }
        when {
            opening.kind == "budget" -> LiveBudgetAdaptationSheet(vm, opening.source,
                dismiss = { closeReview(shownKey) }, isCurrent = openingCurrent)
            opening.kind.startsWith("adaptation:") -> {
                val signal = LiveAdaptationSignal.valueOf(opening.kind.removePrefix("adaptation:"))
                LiveAdaptationSheet(vm, opening.source, signal, dismiss = { closeReview(shownKey) }, isCurrent = openingCurrent)
            }
            opening.kind.startsWith("editor:") -> {
                val intent = opening.kind.removePrefix("editor:")
                val kind = PlanEditKind.valueOf(intent.substringBefore(':'))
                LiveSessionEditor(vm, opening.source, kind, intent.substringAfter(':', "").ifBlank { null },
                    isCurrent = openingCurrent) { closeReview(shownKey) }
            }
        }
    } else if (shownKey != null) {
        ModalBottomSheet(onDismissRequest = { if (gestureCurrent()) closeReview(shownKey) }) {
            Text("La source de cette revue n’est plus disponible en mémoire. Relis la séance conservée, puis ouvre une nouvelle revue.",
                modifier = Modifier.testTag("training-live-open-source-missing"))
            androidx.compose.material3.TextButton({ if (gestureCurrent()) closeReview(shownKey) }) { Text("Revenir à la séance") }
        }
    }
    }
}

/**
 * Restrictions affichées avec [SessionActionSafety.check], puis revérifiées sur les douleurs
 * courantes dans la transaction Android. Une seule politique, aucun refus contourné par l'écran.
 */
internal fun trainingRestrictions(s: Session, pains: List<Pain>, pack: Pack, now: Long): Map<String, String> {
    return s.plan.steps.mapNotNull { step ->
        val current = s.copy(current = step.id)
        val action = Action("restriction-probe", s.id, ActionKind.VALIDATE, now, 0, "probe")
        runCatching { SessionActionSafety.check(current, action, pains, pack) }.exceptionOrNull()
            ?.let { step.id to (it.message ?: "Restriction active") }
    }.toMap()
}

/** La séance prévue, en page plein écran (remplace l'ancienne boîte de dialogue d'aperçu). */
@Composable
internal fun TrainingPreviewHost(
    vm: AppModel,
    plan: Plan,
    busy: Boolean,
    error: String?,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
    exercise: (Exercise) -> Unit,
    route: () -> Unit,
    startLabel: String = "Commencer cette séance",
    previewReview: SessionPreviewReview? = null,
) {
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val journal by vm.state.collectAsStateWithLifecycle()
    val civil = rememberCivilClock(journal.settings)
    val zone = civil.zone
    val epoch by vm.dataEpoch.collectAsStateWithLifecycle()
    val gestureCurrent = trainingGestureCurrent()
    val attached = remember { booleanArrayOf(true) }
    DisposableEffect(attached) { onDispose { attached[0] = false } }
    val latestPlan by rememberUpdatedState(plan)
    val latestReview by rememberUpdatedState(previewReview)
    val catalogueDigest = vm.sessionPreviewCatalogueDigest
    val currentPreview = journal.loaded && SessionPreviewAuthority.isCurrent(previewReview, plan,
        vm.previewHeadIds(journal.entries), civil.now, zone, catalogueDigest, epoch)
    val staleFr = when {
        !journal.loaded -> "Lecture du journal avant de commencer…"
        previewReview == null -> "Cet aperçu temporaire n’a plus sa source de vérification. Rouvre une proposition depuis ton programme."
        !currentPreview -> "Le budget, le matériel, le programme ou le jour de cet aperçu a changé. Reviens aux propositions pour relire la séance avant de commencer."
        else -> null
    }
    fun current() = attached[0] && gestureCurrent() && latestPlan == plan && latestReview === previewReview
    fun startReviewed() {
        if (!current() || vm.busy.value) return
        val actual = vm.state.value
        val valid = actual.loaded && SessionPreviewAuthority.isCurrent(previewReview, plan,
            vm.previewHeadIds(actual.entries), System.currentTimeMillis(), AmbitionPathFeedClock.presentationZone(actual.settings),
            catalogueDigest, vm.dataEpoch.value)
        if (valid) onStart() else vm.message.value = "L’aperçu a changé. Reviens aux propositions avant de commencer."
    }
    // La date d'une référence de reprise vient du journal (activité d'ancrage) ; inconnue, elle n'est pas inventée.
    val scene = remember(plan, staleFr, journal.entries, zone) {
        val dates = journal.activities.associate { it.id to it.at }
        PlanPreviews.of(plan, exercises, zone) { dates[it] }.copy(staleFr = staleFr)
    }
    // Comprendre la séance (famille 12) : tiré de la prescription et du catalogue, aucune décision changée.
    val guide = remember(plan) {
        com.programmesport.experience.pedagogy.SessionGuides.of(plan, exercises, vm.pack.qualities.associate { it.id to it.name }, vm.pack.glossary)
    }
    val dismiss = { if (current() && !vm.busy.value) onDismiss() }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            TrainingPreview2027(scene, busy, error, ::startReviewed, dismiss, { id -> if (current()) exercises[id]?.let(exercise) }, route, guide, startLabel,
                startAllowed = currentPreview)
        }
    }
}

/** Le bilan d'une séance terminée, juste après ou depuis l'historique ; une série s'y corrige. */
private data class SessionNextReading(val scene: NextAfterSessionScene?, val unavailableFr: String?)

@Composable
internal fun TrainingRecapHost(vm: AppModel, state: Snapshot, s: Session, busy: Boolean, close: () -> Unit, exercise: (Exercise) -> Unit,
    editActivity: (() -> Unit)? = null,
    returnToTest: (() -> Unit)? = null,
    returnToPrograms: (() -> Unit)? = null,
    /** D-14 : ouvre l'aperçu de la prochaine séance depuis « Et maintenant ». */
    previewPlan: ((Plan) -> Unit)? = null,
    onAsk: ((AssistantContextSelection?, String) -> Unit)? = null,
    proactive: (@Composable () -> Unit)? = null,
    /** Brouillon RAM du contenu du Dialog ; « Annuler » explicite l'efface. */
    dialogUiState: VolatileUiStateMemory = androidx.lifecycle.viewmodel.compose.viewModel<CentralNavigationMemory>().sessionUiState("recap-dialog", s.id)) {
    val runtime = vm.activeSession.runtime
    val gestureCurrent = trainingGestureCurrent()
    val dataEpoch by vm.dataEpoch.collectAsStateWithLifecycle()
    val owner = remember(s.id, dataEpoch) { runtime.attach() }
    DisposableEffect(owner) { onDispose { runtime.detach(owner) } }
    val sourceCurrent: (Session) -> Boolean = remember(vm, owner, dataEpoch, gestureCurrent) { { source ->
        gestureCurrent() && runtime.attached(owner) && vm.dataEpoch.value == dataEpoch &&
            vm.state.value.sessions.singleOrNull { it.id == source.id } == source
    } }
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val civil = rememberCivilClock(state.settings)
    val zone = civil.zone
    // D-14 — « Et maintenant » : planning réel recalculé après l'écriture du journal (rememberSelfHost, hors du fil principal),
    // débrief P8 de cette séance ; aucune ancienne proposition n'est servie pendant le recalcul.
    val host = rememberSelfHost(vm, state)
    // Own the exact journal/session snapshot. A refreshed world immediately retires
    // the previous proposal, including while its replacement is still being calculated.
    val nextReading = computed(state, host.world, host.plans, s, civil.day, zone, civil.refresh) {
        if (!state.loaded || host.world == null) return@computed null
        val scene = runCatching {
            val now = civil.now
            val debrief = if (s.finished == null) null else runCatching { SelfKnowledgeBinding.debrief(state, vm.pack, now, zone, s.id) }.getOrNull()
            // #300 — la suite SPORTIVE : les trois durées demandables (30, 45, 60), la durée RÉELLE
            // du contenu, l'écart expliqué et le contenu complet. Calculée hors du fil principal ;
            // un refus de calcul n'empêche jamais le bilan de s'afficher.
            val sport = runCatching {
                val input = state.input(vm.pack).copy(declined = DayChoice.declined(state.decisions, state.activities, now, zone))
                NextSportSessionBinding.of(
                    vm.pack, input, now, s, input.settings.coachMaxMinutes ?: 45, state.tests, zone,
                )
            }.getOrNull()
            // D-14 — source unique : la carte « Faite » de Jour appelle ce même raccord, donc la
            // phrase est identique pour la même séance et le même état des données.
            NextAfterSessionBinding.of(host.world, s, { id -> exercises[id]?.fr ?: id }, zone, now, debrief, sport)
        }.getOrNull()
        SessionNextReading(scene, if (scene == null) "La suite n’a pas pu être calculée. Tu peux retrouver ton programme depuis Jour." else null)
    }.value
    val next = nextReading?.scene
    // A goal/equipment/journal change can retire a proposal without changing this session.
    // Keep the exact heads used by the rendered proposal; never bless it with newer heads.
    val proposalHeads = remember(state.entries) { actionVisibleHeads(state.entries).toSet() }
    fun proposalCurrent() = sourceCurrent(s) && !vm.busy.value &&
        proposalHeads == actionVisibleHeads(vm.state.value.entries).toSet()
    fun staleProposal() { vm.message.value = "La séance ou les données de préparation ont changé. Relis la proposition actuelle avant d’ouvrir son aperçu." }
    // Durée de séance hors pause explicite, repos/transitions inclus ; origine incertaine = inconnue.
    var deleteError by remember(s, dataEpoch) { mutableStateOf<String?>(null) }
    val report = remember(s, zone) {
        val time = SessionTime.reading(s, vm.activeSession.runtime.clock.now())
        TrainingReports.of(s, exercises, time.exactMillis?.let { DurationView.Measured(it - (time.byStageMillis[Stage.PAUSED] ?: 0), time.byStageMillis[Stage.PAUSED] ?: 0) }
            ?: DurationView.Unknown(time.issue?.name ?: "origine indisponible"), zone)
    }
    CompositionLocalProvider(LocalTrainingGestureCurrent provides gestureCurrent, LocalTrainingSource provides s,
        LocalTrainingSourceCurrent provides sourceCurrent) {
    // Le brouillon du bilan vit en RAM (jamais dans un Bundle) : la fenêtre du Dialog a son propre registre,
    // que ni la recréation d'Activity ni la réouverture du bilan ne retrouvent. Le contenu a donc son
    // propre hôte volatil, adossé à la mémoire de navigation (« recap-dialog », id de séance).
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) { VolatileUiStateHost(dialogUiState) {
        Surface(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            TrainingRecap2027(report, close, { id ->
                if (sourceCurrent(s)) {
                    val shownExercise = exercises[id]
                    if (shownExercise != null && s.plan.steps.any { it.exercise == id }) exercise(shownExercise)
                    else vm.message.value = "La fiche de cet exercice n’est plus disponible. Les séries conservées restent lisibles dans le bilan."
                } else vm.message.value = "Le bilan a changé. Relis la source avant d’ouvrir sa fiche."
            },
                correction = { id -> s.actual.find { it.id == id }?.let { r -> s.plan.steps.find { it.id == r.step }?.let { SetDraft.correcting(it, r) } } },
                saveCorrection = { result, saved ->
                    if (sourceCurrent(s)) {
                        val command = runtime.action(s, ActionKind.EDIT_RESULT, result, result.id)
                        vm.sessionCommand(s, command, owner, saved)
                    } else vm.message.value = "Cette série ou ce bilan a changé. Relis la source conservée avant de corriger."
                },
                busy = busy, inventory = vm.pack.equipment.map { gear -> state.equipment.find { it.id == gear.id } ?: gear }, editActivity = editActivity,
                onDelete = {
                    val heads = TrainingRecapActions.heads(s.id, state.entries)
                    if (sourceCurrent(s) && heads != null) {
                        deleteError = null
                        vm.deleteReviewedWorkout(s.id, heads, dataEpoch,
                            done = { if (runtime.attached(owner) && vm.dataEpoch.value == dataEpoch) close() },
                            onError = { error -> if (runtime.attached(owner) && vm.dataEpoch.value == dataEpoch &&
                                vm.state.value.sessions.singleOrNull { it.id == s.id } == s) deleteError = error })
                    }
                    else vm.message.value = "Le bilan a changé. Relis la séance avant de demander sa suppression."
                },
                deleteError = deleteError,
                discardCorrectionDraft = { dialogUiState.clear() },
                next = next,
                proactive = proactive,
                comparison = remember(s, report, civil.now) { sessionComparison(s, report, civil.now) },
                askComparison = onAsk?.let { ask -> { row ->
                    val sameStep = s.plan.steps.singleOrNull { it.id == row.stepId && it.exercise == row.exerciseId }
                    val preparation = row.role in setOf(ComparisonRole.WARMUP, ComparisonRole.COOLDOWN)
                    val reading = (if (preparation) "step:${row.stepId}" else "exercise:${row.exerciseId}").takeIf { it.length <= 80 }
                    if (sourceCurrent(s) && sameStep != null && reading != null)
                        ask(AssistantContextSelection(kind = "session", id = s.id, reading = reading), row.askPrompt)
                    else vm.message.value = "Cette étape ou sa lecture n’est plus disponible. Relis la source conservée avant de poser la question."
                } },
                nextUnavailableFr = nextReading?.unavailableFr,
                ask = onAsk?.let { ask -> {
                    if (sourceCurrent(s)) ask(AssistantContextSelection(kind = "session", id = s.id), "Explique ma séance, mes repères et la suite de mon programme.")
                    else vm.message.value = "Ce bilan a changé ou a été retiré. Ouvre la séance conservée avant de poser la question."
                } },
                askStep = onAsk?.let { ask -> { id ->
                    val reading = "step:$id".takeIf { it.length <= 80 }
                    if (sourceCurrent(s) && s.plan.steps.singleOrNull { it.id == id } != null && reading != null)
                        ask(AssistantContextSelection(kind = "session", id = s.id, reading = reading),
                            "Explique cette étape de la séance, le prévu et les seules séries réellement enregistrées. Distingue les mesures inconnues et les corrections.")
                    else vm.message.value = "Cette étape n’est plus disponible dans la source conservée."
                } },
                askSet = onAsk?.let { ask -> { id ->
                    val actual = s.actual.singleOrNull { it.id == id }
                    val selection = actual?.let { com.programmesport.experience.copilot.CopilotReadings.selection(
                        com.programmesport.experience.copilot.SelfNode.SetRecord(s.id, it.id), reading = "set-load") }
                    if (sourceCurrent(s) && selection != null) ask(selection,
                        "Explique cette série réellement enregistrée, sa charge, sa convention et son effort déclaré. Distingue les valeurs inconnues des valeurs enregistrées ou corrigées.")
                    else vm.message.value = "Cette série n’est plus disponible dans la source conservée."
                } },
                openNext = previewPlan?.let { open -> { id: String ->
                    if (proposalCurrent()) host.plans[id]?.let(open) ?: Unit else staleProposal()
                } },
                openSportProposal = previewPlan?.let { open -> { plan, minutes ->
                    if (proposalCurrent()) {
                        vm.prepareNextSportSessionPreview(s, minutes, plan, proposalHeads)
                        open(plan)
                    } else staleProposal()
                } },
                assessment = if (s.plan.id != "first-markers-pullup") null else ({
                    val reading = FirstPullupFeedback.read(vm.pack, state.input(vm.pack), s, System.currentTimeMillis())
                    SignatureSurface(SignatureTone.CALM) {
                        Text("${reading.repetitions} répétitions réellement validées", modifier = Modifier.testTag("first-pullup-repetitions"))
                        if (reading.retained) Text("Repère retenu : tu peux préparer le test de tractions jusqu'au ${date(reading.until!!)}. Les autres conditions de sécurité restent à vérifier.", modifier = Modifier.testTag("first-pullup-retained"))
                        else {
                            Text("Repère non retenu", modifier = Modifier.testTag("first-pullup-rejected"))
                            reading.reasons.forEach { Text(it) }
                            Text("Refaites la prise de repères pour préparer le test. Les séries réalisées restent dans le journal.")
                        }
                        returnToTest?.let { WideButton(if (reading.retained) "Préparer le test de tractions" else "Revenir au test de tractions", onClick = it) }
                        returnToPrograms?.let { Secondary("Retour à Programmes", onClick = it) }
                    }
                }))
        }}
    }
    }
}

/**
 * Accueil Entraînement 2027 branché sur la trajectoire du coach (même calcul que l'ancien
 * accueil et qu'Aujourd'hui, une fois par minute au plus) et sur les séances du journal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrainingHomeHost(
    vm: AppModel,
    state: Snapshot,
    preview: (Plan) -> Unit,
    navigate: (String) -> Unit,
    history: () -> Unit,
    activity: () -> Unit,
    calibration: () -> Unit,
    resumeLive: () -> Unit,
    openRecap: (String) -> Unit,
    onSessionSwitchAction: (com.programmesport.experience.training.OnDemandAction2027) -> Unit = {},
    /** Appui sur l'orbe du dock : ouvrir l'aperçu de la prochaine séance dès qu'elle est calculée (une fois par appui). */
    orbRequest: Long = 0L,
) {
    val demandEpoch by vm.dataEpoch.collectAsStateWithLifecycle()
    val civil = rememberCivilClock(state.settings)
    val tick = civil.now
    var retryGeneration by remember { mutableIntStateOf(0) }
    val zone = civil.zone
    var orbHandled by rememberSaveable { mutableLongStateOf(0L) }
    var sessionChangeOpen by rememberSaveable { mutableStateOf(false) }
    // Le parcours aquatique (N7) n'avait qu'une entrée, au fond de « Composer une séance » : il s'ouvre aussi d'ici.
    var aquaticOpen by rememberSaveable { mutableStateOf(false) }
    var demandGear by remember { mutableStateOf(false) }
    val declined = remember(state.decisions, state.activities, tick / 60_000, civil.day, zone, civil.refresh) {
        DayChoice.declined(state.decisions, state.activities, tick, zone)
    }
    val calculation = computed(state.entries, tick / 60_000, declined, zone, civil.refresh, retryGeneration) {
        val input = state.input(vm.pack).copy(declined = declined)
        Coach.build(vm.pack, input, state.tests, tick, false).also { vm.noteProposal(it, input, state.tests, tick) }
    }
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val sessions = calculation.value?.sessions.orEmpty()
    val trajectory = when {
        calculation.error != null -> com.programmesport.experience.today.Trajectory.Failed(calculation.error!!)
        calculation.value == null -> com.programmesport.experience.today.Trajectory.Computing
        else -> com.programmesport.experience.today.Trajectory.Ready(sessions.map {
            com.programmesport.experience.today.PlannedSession(it.plan, it.estimatedMinutes, it.intensity,
                it.priority.label.lowercase(java.util.Locale.FRENCH), it.goals.map { g -> g.name },
                com.programmesport.experience.engines.CoachDecisions.stability(it.stability))
        })
    }
    val scene = remember(trajectory, state.live, state.sessions, tick / 60_000) {
        TrainingHome.scene(TrainingHomeInputs(trajectory, state.live, state.sessions, exercises, java.time.Instant.ofEpochMilli(tick), zone))
    }
    LaunchedEffect(orbRequest, sessions) {
        if (orbRequest > orbHandled && sessions.isNotEmpty()) { orbHandled = orbRequest; preview(sessions.first().plan) }
    }
    TrainingHome2027(scene, resumeLive,
        preview = { id -> sessions.firstOrNull { it.plan.id == id }?.plan?.let(preview) },
        openRecap = openRecap, history = history, navigate = navigate, activity = activity, calibration = calibration,
        retry = { retryGeneration++ },
        chooseSession = { demandGear = false; sessionChangeOpen = true }, aquatic = { aquaticOpen = true },
        programs = remember(state.goals, vm.pack) {
            state.goals.filter { com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(it) && Coach.active(it) }.take(2).map { g ->
                val sheet = com.programmesport.programme.ProgramSheet.parse(g.name, java.time.LocalDate.now(), vm.pack.exercises)
                val title = g.name.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(80) ?: "Ambition"
                title to sheet.goals.take(3).map { com.programmesport.programme.ProgramSheet.lineFr(it).substringBefore(" — ") }
            }
        })
    if (aquaticOpen) AquaticLearningScreen(vm, state) { aquaticOpen = false }
    if (sessionChangeOpen) ModalBottomSheet(onDismissRequest = {
        vm.sessionSwitchRetention.clear()
        sessionChangeOpen = false
    }) {
        SessionSwitchSheetContent(
            navigate = onSessionSwitchAction, openOutdoor = { navigate("routes") },
            plannedFr = sessions.firstOrNull()?.plan?.name,
            pack = vm.pack,
            facts = onDemandFacts(state, declinedToday = false),
            bodyweightOnly = false,
            onEquipmentChoice = { demandGear = it },
            resting = declined,
            onRestToday = { vm.declineToday(it) },
            onClose = { vm.sessionSwitchRetention.clear(); sessionChangeOpen = false },
            retention = vm.sessionSwitchRetention,
            sourceEpoch = demandEpoch,
            onStart = { session, view, done ->
                val openingRevision = vm.sessionSwitchRetention.revision
                val openingEpoch = demandEpoch
                vm.startOnDemand(
                    session, vm.pack, onDemandFacts(state, declinedToday = false), view, view.consultation.proposal.request.bodyweightOnly,
                    expectedDataEpoch = demandEpoch,
                    onError = { done(false, it) },
                    onSaved = {
                        // The admitted write may finish after closing this review. It must not close a newer one.
                        val followReceipt = sessionChangeOpen && vm.sessionSwitchRetention.revision == openingRevision &&
                            vm.dataEpoch.value == openingEpoch
                        done(true, null)
                        if (followReceipt) {
                            sessionChangeOpen = false
                            onSessionSwitchAction(com.programmesport.experience.training.OnDemandAction2027.RESUME_SESSION)
                        }
                    },
                )
            },
        )
    }
}


/** Pour chaque exercice : la séance la plus récente, hors [currentId], qui en a enregistré des séries, et sa dernière série telle que déclarée. */
internal fun previousPerformances(sessions: List<Session>, currentId: String, zone: ZoneId, now: Long): Map<String, PreviousPerformance> {
    val current = sessions.singleOrNull { it.id == currentId } ?: return emptyMap()
    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.FRENCH)
    return PreviousSessionPerformance.of(sessions, current, now)
        .mapValues { (_, past) ->
            PreviousPerformance(java.time.Instant.ofEpochMilli(past.last.at).atZone(zone).format(fmt),
                past.sets.size, LiveSessions.setText(past.last))
        }
}

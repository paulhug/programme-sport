package com.programmesport.adaptive

import android.os.SystemClock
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
) {
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val zone = remember { ZoneId.systemDefault() }
    val runtime = vm.activeSession.runtime
    val owner = remember(s.id) { runtime.attach() }
    DisposableEffect(owner) { onDispose { runtime.detach(owner) } }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val latestSession by rememberUpdatedState(s)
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
    val scene = remember(s, restrictions) {
        LiveSessions.scene(LiveInputs(s, exercises, ProbeClock(System.currentTimeMillis(), SystemClock.elapsedRealtime(), vm.boot()), restrictions))
    }
    // Adaptation ouverte : « KIND » ou « KIND:étape » (identités seulement, aucune valeur de séance).
    var editor by rememberSaveable(s.id) { mutableStateOf<String?>(null) }
    // Volatile runtime events, claimed once while STARTED. No inferred/replayed action-size cues.
    val sent = remember(owner) { mutableMapOf<String, Session>() }
    var cue by remember { mutableStateOf<Pair<Long, Cue>?>(null) }
    LaunchedEffect(owner, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            runtime.cues(owner).collect { event ->
                if (runtime.claim(event, owner)) {
                    val before = sent.remove(event.actionId) ?: latestSession
                    val after = withTimeoutOrNull(5_000) {
                        vm.state.first { snap -> snap.sessions.any { it.id == s.id && event.actionId in it.actions } }
                            .sessions.first { it.id == s.id }
                    }
                    if (after != null) TrainingCues.forAction(event.kind, before, after) { exercises[it]?.fr ?: it }
                        ?.let { cue = (cue?.first ?: 0L) + 1 to it }
                }
            }
        }
    }
    val timers = remember(runtime) { TimerReader { t -> SessionTime.remaining(t, runtime.clock.now()).millis } }
    fun send(c: TrainingCommand) {
        // Header actions can retain a stable callback while only the work panel changes.
        // Read the latest rendered revision through State; never substitute an unseen store revision.
        val rendered = latestSession
        if (c is TrainingCommand.UndoEdit) { vm.undoLiveEdit(rendered); return }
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
    val elapsed = duration.exactMillis?.let { "${HumanDuration.seconds(it / 1000)} mesurées depuis le début" }
        ?: SessionClockWording.liveFr(LivePresence.startedFr(s, clock.wall, zone))
    // Fantôme de la dernière fois : pour chaque exercice, la séance la plus récente (hors celle-ci) qui l'a fait.
    val previous = remember(state.sessions, s.id) { previousPerformances(state.sessions, s.id, zone) }
    Surface(Modifier.fillMaxSize()) { CompositionLocalProvider(LocalPreviousPerformance provides { id -> previous[id] }) {
        TrainingLive2027(
            scene, timers, busy, ::send,
            openExercise = { id -> exercises[id]?.let(exercise) },
            tools = TrainingTools(
                adapt = { editor = PlanEditKind.REPLACE.name },
                adaptEdit = { kind, target -> editor = listOfNotNull(kind.name, target).joinToString(":") },
                pain = pain,
                route = if (s.plan.sport == "run") routes else null,
                timeline = { TrainingReports.timeline(s, exercises, zone) },
                // Note d'interruption et chronologie avec les mesures de santé de la séance : capacités existantes conservées.
                more = { SessionVoiceControls(vm, s); SessionContextControls(vm, s, busy) },
            ),
            inventory = vm.pack.equipment.map { gear -> state.equipment.find { it.id == gear.id } ?: gear },
            elapsedFr = elapsed,
            cue = cue,
            correction = { id -> s.actual.find { it.id == id }?.let { r -> s.plan.steps.find { it.id == r.step }?.let { SetDraft.correcting(it, r) } } },
            minimize = minimize,
        )
    } }
    editor?.let { e ->
        val kind = runCatching { PlanEditKind.valueOf(e.substringBefore(':')) }.getOrDefault(PlanEditKind.REPLACE)
        LiveSessionEditor(vm, s, kind, e.substringAfter(':', "").ifBlank { null }) { editor = null }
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
) {
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val journal by vm.state.collectAsStateWithLifecycle()
    // Empreinte capturée avec la proposition. Une relecture utilise le même instant, pas l'horloge de l'écran.
    val proposal = remember(plan.id) { vm.proposalStamp?.takeIf { plan.id in it.planIds } }
    val staleFr = remember(proposal, journal.entries, journal.loaded) {
        val captured = proposal
        if (captured == null || !journal.loaded) null
        else {
            val current = SportInputDigest.inputsDigest(vm.pack, journal.input(vm.pack), journal.tests, captured.decidedAt)
            com.programmesport.experience.engines.DecisionExplainer.of(
                com.programmesport.experience.engines.SessionDecision(
                    planId = plan.id, engine = plan.engine, engineVersion = plan.parameters,
                    decidedAt = captured.decidedAt, inputsDigest = captured.inputsDigest, doses = emptyList(),
                ),
                { it }, java.time.ZoneId.systemDefault(), currentDigest = current,
            ).staleFr
        }
    }
    // La date d'une référence de reprise vient du journal (activité d'ancrage) ; inconnue, elle n'est pas inventée.
    val scene = remember(plan, staleFr, journal.entries) {
        val dates = journal.activities.associate { it.id to it.at }
        PlanPreviews.of(plan, exercises, java.time.ZoneId.systemDefault()) { dates[it] }.copy(staleFr = staleFr)
    }
    // Comprendre la séance (famille 12) : tiré de la prescription et du catalogue, aucune décision changée.
    val guide = remember(plan) {
        com.programmesport.experience.pedagogy.SessionGuides.of(plan, exercises, vm.pack.qualities.associate { it.id to it.name }, vm.pack.glossary)
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            TrainingPreview2027(scene, busy, error, onStart, onDismiss, { id -> exercises[id]?.let(exercise) }, route, guide, startLabel)
        }
    }
}

/** Le bilan d'une séance terminée, juste après ou depuis l'historique ; une série s'y corrige. */
@Composable
internal fun TrainingRecapHost(vm: AppModel, state: Snapshot, s: Session, busy: Boolean, close: () -> Unit, exercise: (Exercise) -> Unit,
    editActivity: (() -> Unit)? = null,
    returnToTest: (() -> Unit)? = null,
    returnToPrograms: (() -> Unit)? = null,
    /** D-14 : ouvre l'aperçu de la prochaine séance depuis « Et maintenant ». */
    previewPlan: ((Plan) -> Unit)? = null) {
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val zone = remember { ZoneId.systemDefault() }
    // D-14 — « Et maintenant » : planning réel recalculé après l'écriture du journal (rememberSelfHost, hors du fil principal),
    // débrief P8 de cette séance ; aucune ancienne proposition n'est servie pendant le recalcul.
    val host = rememberSelfHost(vm, state)
    // Own the exact journal/session snapshot. A refreshed world immediately retires
    // the previous proposal, including while its replacement is still being calculated.
    val next = computed(state, host.world, host.plans, s) {
        if (!state.loaded || host.world == null) return@computed null
        runCatching {
            val now = System.currentTimeMillis()
            val debrief = if (s.finished == null) null else runCatching { SelfKnowledgeBinding.debrief(state, vm.pack, now, zone, s.id) }.getOrNull()
            // #300 — la suite SPORTIVE : les trois durées demandables (30, 45, 60), la durée RÉELLE
            // du contenu, l'écart expliqué et le contenu complet. Calculée hors du fil principal ;
            // un refus de calcul n'empêche jamais le bilan de s'afficher.
            val sport = runCatching {
                val input = state.input(vm.pack).copy(declined = DayChoice.declined(state.decisions, state.activities, now))
                NextSportSessionBinding.of(
                    vm.pack, input, now, s, input.settings.coachMaxMinutes ?: 45, state.tests, zone,
                )
            }.getOrNull()
            // D-14 — source unique : la carte « Faite » de Jour appelle ce même raccord, donc la
            // phrase est identique pour la même séance et le même état des données.
            NextAfterSessionBinding.of(host.world, s, { id -> exercises[id]?.fr ?: id }, zone, now, debrief, sport)?.let { scene ->
                // V1.1 : ce que la séance change dans tes programmes — un repère battu devient le nouveau point de départ,
                // et la prochaine dose en tient compte. L'IA du bilan reçoit ces lignes avec les autres.
                val input = state.input(vm.pack)
                val progress = state.goals.filter { com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(it) && Coach.active(it) }.flatMap { g ->
                    val sheet = com.programmesport.programme.ProgramSheet.parse(g.name, java.time.LocalDate.now(zone), vm.pack.exercises)
                    com.programmesport.programme.ProgramReferences.read(sheet, input, state.tests, now)
                        .filter { it.improved && it.measuredAt != null && s.finished != null && it.measuredAt!! >= s.started }
                        .map { com.programmesport.experience.training.LearnedLine(
                            "Nouveau repère — " + com.programmesport.programme.ProgramReferences.lineFr(it) + " ; la suite part de là.", "Programme") }
                }.distinct()
                if (progress.isEmpty()) scene else scene.copy(learned = progress + scene.learned, learnedEmptyFr = null)
            }
        }.getOrNull()
    }.value
    // Durées actives et pauses mesurées par SessionTime ; une origine incertaine reste inconnue.
    val report = remember(s) {
        val time = SessionTime.reading(s, vm.activeSession.runtime.clock.now())
        TrainingReports.of(s, exercises, time.exactMillis?.let { DurationView.Measured(it - (time.byStageMillis[Stage.PAUSED] ?: 0), time.byStageMillis[Stage.PAUSED] ?: 0) }
            ?: DurationView.Unknown(time.issue?.name ?: "origine indisponible"), zone)
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            TrainingRecap2027(report, close, { id -> exercises[id]?.let(exercise) },
                correction = { id -> s.actual.find { it.id == id }?.let { r -> s.plan.steps.find { it.id == r.step }?.let { SetDraft.correcting(it, r) } } },
                send = { c -> if (c is TrainingCommand.Correct) vm.action(ActionKind.EDIT_RESULT, c.result, c.result.id, s.id) },
                busy = busy, inventory = vm.pack.equipment.map { gear -> state.equipment.find { it.id == gear.id } ?: gear }, editActivity = editActivity,
                onDelete = { vm.deleteWorkout(s.id, close) },
                next = next,
                openNext = previewPlan?.let { open -> { id: String -> host.plans[id]?.let(open) ?: Unit } },
                openSportProposal = previewPlan?.let { open -> { plan, minutes ->
                    vm.prepareNextSportSessionPreview(s, minutes, plan, actionVisibleHeads(state.entries).toSet())
                    open(plan)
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
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var orbHandled by rememberSaveable { mutableLongStateOf(0L) }
    var sessionChangeOpen by rememberSaveable { mutableStateOf(false) }
    // Le parcours aquatique (N7) n'avait qu'une entrée, au fond de « Composer une séance » : il s'ouvre aussi d'ici.
    var aquaticOpen by rememberSaveable { mutableStateOf(false) }
    var demandGear by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); tick = System.currentTimeMillis() } }
    val declined = remember(state.decisions, state.activities, tick / 60_000) {
        DayChoice.declined(state.decisions, state.activities, tick)
    }
    val calculation = computed(state.entries, tick / 60_000, declined) {
        val input = state.input(vm.pack).copy(declined = declined)
        Coach.build(vm.pack, input, state.tests, tick, false).also { vm.noteProposal(it, input, state.tests, tick) }
    }
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val zone = remember { ZoneId.systemDefault() }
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
        retry = { tick = System.currentTimeMillis() + 60_000 },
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
            onStart = { session, view, done ->
                vm.startOnDemand(
                    session, vm.pack, onDemandFacts(state, declinedToday = false), view, view.consultation.proposal.request.bodyweightOnly,
                    onError = { done(false, it) },
                    onSaved = { done(true, null); sessionChangeOpen = false; onSessionSwitchAction(com.programmesport.experience.training.OnDemandAction2027.RESUME_SESSION) },
                )
            },
        )
    }
}


/** Pour chaque exercice : la séance la plus récente, hors [currentId], qui en a enregistré des séries, et sa dernière série telle que déclarée. */
internal fun previousPerformances(sessions: List<Session>, currentId: String, zone: ZoneId): Map<String, PreviousPerformance> {
    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.FRENCH)
    return sessions.asSequence().filter { it.id != currentId && it.actual.isNotEmpty() }.sortedByDescending { it.started }
        .flatMap { past -> past.actual.asSequence().map { past to it } }
        .groupBy { it.second.exercise }
        .mapValues { (_, rows) ->
            val past = rows.first().first
            val sets = rows.filter { it.first.id == past.id }.map { it.second }.sortedBy { it.ordinal }
            PreviousPerformance(java.time.Instant.ofEpochMilli(past.started).atZone(zone).format(fmt), sets.size, LiveSessions.setText(sets.last()))
        }
}

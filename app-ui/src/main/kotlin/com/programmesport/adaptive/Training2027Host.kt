package com.programmesport.adaptive

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.*
import com.programmesport.experience.training.*
import java.time.ZoneId

/**
 * Raccord de l'Entraînement 2027 au modèle de l'application (journal chiffré via `AppModel`).
 *
 * Toutes les écritures passent par les capacités existantes : `AppModel.action` (réducteur unique,
 * garde des douleurs au moment de l'écriture), `undoLiveEdit`, l'éditeur d'adaptation existant.
 * À la convergence (relais CW-TRAINING-002), [send] passe par le runtime de séance de Work
 * (`SessionCommand` + owner) sans changer l'écran ; les minuteurs se lisent alors avec `SessionTime`
 * (millisecondes, origine inconnue explicite) au lieu de la seconde entière d'aujourd'hui.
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
    val restrictions = remember(s, state.pain) { trainingRestrictions(s, state.pain, vm.pack, System.currentTimeMillis()) }
    val words = remember(vm.pack, state.equipment) { SessionWords(equipment = vm.pack.equipment + state.equipment) }
    val scene = remember(s, restrictions, words) {
        LiveSessions.scene(LiveInputs(s, exercises, ProbeClock(System.currentTimeMillis(), SystemClock.elapsedRealtime(), vm.boot()), restrictions, words))
    }
    // Adaptation ouverte : « KIND » ou « KIND:étape » (identités seulement, aucune valeur de séance).
    var editor by rememberSaveable(s.id) { mutableStateOf<String?>(null) }
    // Signal de l'action engagée : calculé entre l'état d'avant et celui que le journal renvoie.
    var pending by remember { mutableStateOf<Pair<ActionKind, Session>?>(null) }
    var cue by remember { mutableStateOf<Pair<Long, Cue>?>(null) }
    LaunchedEffect(s.actions.size) {
        val (kind, before) = pending ?: return@LaunchedEffect
        if (s.id == before.id && s.actions.size > before.actions.size) {
            TrainingCues.forAction(kind, before, s) { exercises[it]?.fr ?: it }?.let { cue = (cue?.first ?: 0L) + 1 to it }
            pending = null
        }
    }
    val boot = remember { vm.boot() }
    val timers = remember(boot) {
        TimerReader { t -> SessionReducer.remaining(t, System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot).toLong() * 1000 }
    }
    fun send(c: TrainingCommand) {
        when (c) {
            is TrainingCommand.Act -> {
                pending = c.kind to s
                vm.action(c.kind, target = c.target, sessionId = s.id) {
                    if (c.kind == ActionKind.FINISH || c.kind == ActionKind.ABORT) finished(s.id)
                }
            }
            is TrainingCommand.Validate -> { pending = ActionKind.VALIDATE to s; vm.action(ActionKind.VALIDATE, c.result, sessionId = s.id) }
            is TrainingCommand.Correct -> { pending = ActionKind.EDIT_RESULT to s; vm.action(ActionKind.EDIT_RESULT, c.result, c.result.id, s.id) }
            is TrainingCommand.UndoEdit -> { pending = ActionKind.UNDO_PLAN_EDIT to s; vm.undoLiveEdit(s) }
        }
    }
    val elapsed = remember(s.started, scene.progress) {
        "${HumanDuration.seconds(((System.currentTimeMillis() - s.started) / 1000).coerceAtLeast(0))} depuis le début"
    }
    Surface(Modifier.fillMaxSize()) {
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
                more = { SessionContextControls(vm, s, busy) },
            ),
            inventory = state.equipment,
            elapsedFr = elapsed,
            cue = cue,
            correction = { id -> s.actual.find { it.id == id }?.let { r -> s.plan.steps.find { it.id == r.step }?.let { SetDraft.correcting(it, r) } } },
            minimize = minimize,
        )
    }
    editor?.let { e ->
        val kind = runCatching { PlanEditKind.valueOf(e.substringBefore(':')) }.getOrDefault(PlanEditKind.REPLACE)
        LiveSessionEditor(vm, s, kind, e.substringAfter(':', "").ifBlank { null }) { editor = null }
    }
}

/**
 * Restrictions actives au moment de valider (même règle que `AppModel.action`, qui reste le seul
 * garde à l'écriture) : l'écran le dit **avant** l'appui, au lieu d'un refus après coup.
 * À la convergence : `SessionActionSafety.check` de Work, sans double règle.
 */
internal fun trainingRestrictions(s: Session, pains: List<Pain>, pack: Pack, now: Long): Map<String, String> {
    val active = pains.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
    if (active.isEmpty()) return emptyMap()
    if (active.any { it.redFlag }) return s.plan.steps.associate { it.id to "Effort interrompu : signal d’alerte actif. En urgence : 15 ou 112." }
    return s.plan.steps.mapNotNull { step ->
        val e = pack.exercises.find { it.id == step.exercise } ?: return@mapNotNull null
        val blocked = active.any { p ->
            ("zone" in p.rules && BodyLocation.affects(p.zone, e.zones)) || ("no_run" in p.rules && e.type == "run") ||
                ("no_impact" in p.rules && e.impact) || ("no_heavy" in p.rules && step.hard) || ("no_overhead" in p.rules && e.overhead)
        }
        if (blocked) step.id to "Restriction active : passez cette étape ou terminez la séance." else null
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
) {
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    // La date d'une référence de reprise vient du journal (activité d'ancrage) ; inconnue, elle n'est pas inventée.
    val scene = remember(plan) {
        val dates = vm.state.value.activities.associate { it.id to it.at }
        // Le matériel nomme une charge à choisir sur place, comme dans la séance vivante et le bilan (CV-SEANCE-8).
        PlanPreviews.of(plan, exercises, java.time.ZoneId.systemDefault(),
            SessionWords(equipment = vm.pack.equipment + vm.state.value.equipment)) { dates[it] }
    }
    // Comprendre la séance (famille 12) : tiré de la prescription et du catalogue, aucune décision changée.
    val guide = remember(plan) {
        com.programmesport.experience.pedagogy.SessionGuides.of(plan, exercises, vm.pack.qualities.associate { it.id to it.name }, vm.pack.glossary)
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            TrainingPreview2027(scene, busy, error, onStart, onDismiss, { id -> exercises[id]?.let(exercise) }, route, guide)
        }
    }
}

/** Le bilan d'une séance terminée, juste après ou depuis l'historique ; une série s'y corrige. */
@Composable
internal fun TrainingRecapHost(vm: AppModel, state: Snapshot, s: Session, busy: Boolean, close: () -> Unit, exercise: (Exercise) -> Unit,
    editActivity: (() -> Unit)? = null) {
    val exercises = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val zone = remember { ZoneId.systemDefault() }
    // Durée : sur cette branche, seule l'horloge civile est connue (pauses comprises) ; le temps mesuré du runtime Work la remplacera.
    val report = remember(s) {
        // Prise de repères (CV-TESTS-3) : le verdict du vrai verrou du test, lu dans le journal ; `null` pour une autre séance.
        TrainingReports.of(s, exercises, s.finished?.let { DurationView.Elapsed((it - s.started).coerceAtLeast(0)) }
            ?: DurationView.Unknown("séance en cours"), zone,
            com.programmesport.experience.training.MarkerVerdicts.of(vm.pack, state.input(vm.pack), s), System.currentTimeMillis(),
            SessionWords(equipment = vm.pack.equipment + state.equipment))
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            TrainingRecap2027(report, close, { id -> exercises[id]?.let(exercise) },
                correction = { id -> s.actual.find { it.id == id }?.let { r -> s.plan.steps.find { it.id == r.step }?.let { SetDraft.correcting(it, r) } } },
                send = { c -> if (c is TrainingCommand.Correct) vm.action(ActionKind.EDIT_RESULT, c.result, c.result.id, s.id) },
                busy = busy, inventory = state.equipment, editActivity = editActivity)
        }
    }
}

/**
 * Accueil Entraînement 2027 branché sur la trajectoire du coach (même calcul que l'ancien
 * accueil et qu'Aujourd'hui, une fois par minute au plus) et sur les séances du journal.
 */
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
) {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); tick = System.currentTimeMillis() } }
    val calculation = computed(state.entries, tick / 60_000) { Coach.build(vm.pack, state.input(vm.pack), state.tests, tick, false) }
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
    TrainingHome2027(scene, resumeLive,
        preview = { id -> sessions.firstOrNull { it.plan.id == id }?.plan?.let(preview) },
        openRecap = openRecap, history = history, navigate = navigate, activity = activity, calibration = calibration,
        retry = { tick = System.currentTimeMillis() + 60_000 })
}

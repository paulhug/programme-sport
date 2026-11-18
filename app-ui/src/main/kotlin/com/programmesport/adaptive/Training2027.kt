@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.programmesport.BenchmarkClock
import com.programmesport.Session
import com.programmesport.SessionRecoveryState
import com.programmesport.ActionKind
import com.programmesport.Block
import com.programmesport.Equipment
import com.programmesport.SetResult
import com.programmesport.Timer
import com.programmesport.number
import com.programmesport.experience.training.*
import kotlinx.coroutines.delay

/**
 * Entraînement 2027 — la séance comme objet vivant (contrat docs/contracts/TRAINING-2027.md).
 *
 * L'écran ne contient aucune règle de séance : la scène vient du moteur pur (`experience.training`,
 * qui interroge le vrai réducteur), chaque geste devient une [TrainingCommand] que l'hôte engage
 * dans le journal. Un bouton n'apparaît que si le réducteur accepte l'action ; un minuteur ne
 * valide jamais une série ; la fin d'un repos ne fait jamais avancer la séance.
 *
 * Une main : l'action principale est toujours en bas, à portée du pouce ; la série se règle par
 * − / + au lieu d'un clavier ; l'annulation de la dernière série reste visible pendant le repos.
 */
sealed interface TrainingCommand {
    data class Act(val kind: ActionKind, val target: String? = null, val expectedSession: com.programmesport.Session? = null) : TrainingCommand
    data class Validate(val result: SetResult, val expectedSession: com.programmesport.Session? = null) : TrainingCommand
    data class Correct(val result: SetResult, val expectedSession: com.programmesport.Session? = null) : TrainingCommand
    data object UndoEdit : TrainingCommand
}

/** Temps restant d'un minuteur en millisecondes ; `null` quand l'origine de l'horloge est inconnue. */
fun interface TimerReader { fun remainingMillis(t: Timer): Long? }

/** Optional host-supplied keyboard obstruction; production uses the platform IME insets. */
internal val LocalTrainingKeyboardInsets = compositionLocalOf<WindowInsets?> { null }

/** Outils de séance fournis par l'hôte ; `null` = absent de cette séance. */
data class TrainingTools(
    val adapt: (() -> Unit)? = null,
    val interruption: (() -> Unit)? = null,
    val pain: (() -> Unit)? = null,
    val route: (() -> Unit)? = null,
    val timeline: (() -> List<TimelineEvent>)? = null,
    /** Adaptation positionnée : remplacer ou retirer une étape, ajouter un exercice, changer l'ordre. */
    val adaptEdit: ((com.programmesport.PlanEditKind, String?) -> Unit)? = null,
    /** Contrôles propres à l'hôte (par exemple la chronologie avec les mesures de santé de la séance). */
    val more: (@Composable () -> Unit)? = null,
    /** Proposition moteur, toujours relue puis confirmée avant application. */
    val liveAdapt: ((com.programmesport.LiveAdaptationSignal) -> Unit)? = null,
    val ask: (() -> Unit)? = null,
    val liveBudget: (() -> Unit)? = null,
)

@Composable
internal fun blockColor(block: Block): Color = when (block) {
    Block.WARMUP -> MaterialTheme.colorScheme.tertiary
    Block.MAIN -> MaterialTheme.colorScheme.primary
    Block.CORE -> MaterialTheme.colorScheme.secondary
    Block.MOBILITY -> MaterialTheme.colorScheme.secondary.copy(alpha = .6f)
    Block.COOLDOWN -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Horloge d'affichage : avance seulement quand l'écran est visible, sans rien écrire. */
@Composable
private fun rememberTick(periodMs: Long = 250L, now: () -> Long): Long {
    var tick by remember { mutableLongStateOf(now()) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { tick = now(); delay(periodMs) } }
    }
    return tick
}

/** La dernière fois que cet exercice a été fait (séance close ou ouverte autre que celle-ci) : un fait du journal. */
data class PreviousPerformance(val dateFr: String, val setsDone: Int, val lastSetFr: String)

/** Fournie par l'hôte : exercice → sa dernière performance enregistrée. Vide par défaut (aperçus, tests isolés). */
val LocalPreviousPerformance = compositionLocalOf<(String) -> PreviousPerformance?> { { null } }

/** Proposition du moteur issue de la dernière série de cette même étape. */
val LocalNextSetLoad = compositionLocalOf<(String) -> com.programmesport.NextSetLoadProposal?> { { null } }

/**
 * Mode arène (refonte « Bugatti », 26/10) : la séance se joue toujours sur une scène sombre, quel que soit le thème,
 * comme un écran d'effort — contraste maximal en salle, l'univers braise en lumière d'ambiance. Le reste de
 * l'application garde le thème choisi ; la barre d'état passe en icônes claires le temps de la séance.
 */
@Composable
internal fun TrainingLive2027(
    scene: LiveScene,
    timers: TimerReader,
    busy: Boolean,
    send: (TrainingCommand) -> Unit,
    openExercise: (String) -> Unit,
    tools: TrainingTools = TrainingTools(),
    inventory: List<Equipment> = emptyList(),
    elapsedFr: String? = null,
    cue: Pair<Long, Cue>? = null,
    correction: ((String) -> SetDraft?)? = null,
    newId: () -> String = { java.util.UUID.randomUUID().toString() },
    now: () -> Long = System::currentTimeMillis,
    minimize: (() -> Unit)? = null,
    recovery: SessionRecoveryState? = null,
    recoveryClock: (() -> BenchmarkClock)? = null,
    cueSource: Session? = null,
) {
    val arena = remember { arenaColors() }
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (before != null) controller.isAppearanceLightStatusBars = before }
    }
    MaterialTheme(colorScheme = arena, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        // Surface : la couleur de contenu repart de l'arène (sinon un texte sans couleur explicite hériterait de l'encre claire).
        Surface(Modifier.fillMaxSize(), color = arena.background, contentColor = arena.onSurface) {
            Box(Modifier.fillMaxSize()) {
                AmbientBackdrop(Universe.TRAINING)
                key(scene.sessionId) { TrainingLiveBody(scene, timers, busy, send, openExercise, tools, inventory, elapsedFr, cue, correction, newId, now, minimize,
                    recovery, recoveryClock, cueSource) }
            }
        }
    }
}

/** Palette de l'arène : le schéma sombre de l'application, posé sur un noir chaud plutôt qu'un gris. */
private fun arenaColors() = sportColors(true).copy(
    background = Color(0xFF0C0810), surface = Color(0xFF0C0810), surfaceContainerLowest = Color(0xFF08060B),
    surfaceContainerLow = Color(0xFF151019), surfaceContainer = Color(0xFF1B1520), surfaceContainerHigh = Color(0xFF241C2A),
    surfaceContainerHighest = Color(0xFF2E2435), surfaceVariant = Color(0xFF2A2131),
)

@Composable
private fun TrainingLiveBody(
    scene: LiveScene,
    timers: TimerReader,
    busy: Boolean,
    send: (TrainingCommand) -> Unit,
    openExercise: (String) -> Unit,
    tools: TrainingTools = TrainingTools(),
    inventory: List<Equipment> = emptyList(),
    /** « 18 min depuis le début » : fourni par l'hôte selon ce qu'il sait prouver. */
    elapsedFr: String? = null,
    /** Dernier signal engagé par l'hôte (incrémenté à chaque action) : annoncé et vibré une fois. */
    cue: Pair<Long, Cue>? = null,
    /** Brouillon de correction d'une série déjà enregistrée (identité et instant conservés). */
    correction: ((String) -> SetDraft?)? = null,
    newId: () -> String = { java.util.UUID.randomUUID().toString() },
    now: () -> Long = System::currentTimeMillis,
    /** Réduire la séance (WC-G46-TRAINING-01) : retour au reste de l'application, séance conservée et reprise par la barre. */
    minimize: (() -> Unit)? = null,
    recovery: SessionRecoveryState? = null,
    recoveryClock: (() -> BenchmarkClock)? = null,
    cueSource: Session? = null,
) {
    val renderedSource = LocalTrainingSource.current
    val gestureCurrent = trainingGestureCurrent()
    val scopedSend: (TrainingCommand) -> Unit = { command -> if (gestureCurrent()) send(scopeTrainingCommand(command, renderedSource)) }
    var selected by rememberSaveable(scene.sessionId) { mutableStateOf<String?>(null) }
    // The Root private RAM registry owns this holder; detail navigation must not unregister an unsaved correction.
    val detailStates = rememberSaveableStateHolder()
    var toolsOpen by rememberSaveable(scene.sessionId) { mutableStateOf(false) }
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val finishRevision = remember(renderedSource, scene) { trainingConfirmationRevision(renderedSource, scene, "finish-session") }
    var confirmFinishRevision by rememberSaveable(scene.sessionId) { mutableStateOf<String?>(null) }
    val confirmFinish = confirmFinishRevision == finishRevision
    fun setFinish(value: Boolean) {
        if (gestureCurrent() && (renderedSource == null || sourceCurrent(renderedSource))) {
            if (value) confirmFinishRevision = finishRevision
            else if (confirmFinishRevision == finishRevision) confirmFinishRevision = null
        }
    }
    var status by remember { mutableStateOf<String?>(null) }
    var statusVisible by remember { mutableStateOf(false) }
    var statusSource by remember { mutableStateOf<Session?>(null) }
    var statusIsCue by remember { mutableStateOf(false) }
    val cueLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(cueLifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && statusIsCue) status = null
        }
        cueLifecycle.addObserver(observer)
        onDispose { cueLifecycle.removeObserver(observer) }
    }
    val haptics = LocalHapticFeedback.current
    val hapticsOn = LocalSportHaptics.current
    LaunchedEffect(confirmFinishRevision, finishRevision) {
        if (confirmFinishRevision != null && confirmFinishRevision != finishRevision) {
            confirmFinishRevision = null
            status = "La séance a changé. Relis les séries conservées avant de redemander sa clôture."
            statusVisible = true
            statusSource = null
            statusIsCue = false
        }
    }
    LaunchedEffect(cue?.first) {
        val c = cue?.second ?: return@LaunchedEffect
        if (!gestureCurrent() || cueSource != null && (cueSource != renderedSource || !sourceCurrent(cueSource))) return@LaunchedEffect
        c.announceFr?.let { status = it }
        statusSource = cueSource
        statusIsCue = true
        // Une confirmation (série enregistrée, annulation) se lit aussi à l'écran ; un simple passage d'étape est seulement annoncé.
        statusVisible = c.haptic != Haptic.TICK
        if (hapticsOn) c.haptic?.let { haptics.performHapticFeedback(if (it == Haptic.TICK) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress) }
    }
    val motion = rememberForegroundMotion()
    // Gerbe de validation : une série réellement enregistrée (signal confirmé par l'hôte) fait jaillir une onde braise
    // depuis le bouton ; un simple passage d'étape n'en fait pas. Aucune onde sans mouvement.
    val burst = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(cue?.first) {
        val c = cue?.second ?: return@LaunchedEffect
        if (!gestureCurrent() || cueSource != null && (cueSource != renderedSource || !sourceCurrent(cueSource))) return@LaunchedEffect
        if (motion && c.haptic != null && c.haptic != Haptic.TICK) { burst.snapTo(0f); burst.animateTo(1f, tween(720)) }
    }
    val focus = scene.focus
    // La série en cours de réglage : survit à la rotation, repart de la cible à chaque nouvelle série.
    // Pausing the same set must keep its saved draft and reconstruction seed across recreation.
    val work = (focus as? Focus.Work) ?: (focus as? Focus.Paused)?.workBeforePause
    val draftKey = work?.let { "${it.step.id}:${it.ordinal}:${scene.lastSet?.result?.id}" } ?: "none"
    val seed = work?.draft?.resolveEquipment(inventory)
    val draftOwner = "${scene.sessionId}:$draftKey"
    var draft by rememberSaveable(draftOwner, saver = draftSaver(seed, draftOwner)) { mutableStateOf(seed) }
    // Ces deux saisies restent ici, hors du contenu animé : mettre en pause ne doit pas les effacer.
    val quickEntry = rememberSaveable(draftOwner, saver = ownedSetInputSaver(draftOwner, false)) { mutableStateOf(false) }
    val phraseEntry = rememberSaveable(draftOwner, saver = ownedSetInputSaver(draftOwner, "")) { mutableStateOf("") }
    val initialLoadText = seed?.loadInputFr.orEmpty()
    val loadEntry = rememberSaveable(draftOwner, saver = ownedSetInputSaver(draftOwner, initialLoadText)) { mutableStateOf(initialLoadText) }
    val initialRepsText = seed?.reps?.toString().orEmpty()
    val repsEntry = rememberSaveable(draftOwner, saver = ownedSetInputSaver(draftOwner, initialRepsText)) { mutableStateOf(initialRepsText) }
    val initialDistanceText = seed?.distanceM?.let(::recordedNumberFr).orEmpty()
    val distanceEntry = rememberSaveable(draftOwner, saver = ownedSetInputSaver(draftOwner, initialDistanceText)) { mutableStateOf(initialDistanceText) }

    // L'en-tête et les commandes rejoignent le défilement quand la place manque ;
    // les brouillons restent au-dessus de ce choix de layout, avec leurs propriétaires inchangés.
    val large = largeText()
    val top: @Composable () -> Unit = {
        TrainingHeader(scene, elapsedFr?.let(SessionClockWording::humanize), busy, scopedSend, minimize) { toolsOpen = true }
        TrainingRail(scene, selected) { id -> selected = if (selected == id) null else id }
    }
    val admittedStatusSource = statusSource
    val keyboardInsets = LocalTrainingKeyboardInsets.current ?: WindowInsets.ime
    val keyboardVisible = keyboardInsets.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(keyboardInsets.only(WindowInsetsSides.Bottom))) {
    // A large footer must not remove the input viewport. In compact/IME layouts it is reachable in the same scroll.
    val scrollActions = large || maxHeight < 480.dp || keyboardVisible
    Column(Modifier.fillMaxSize().testTag("training-live")) {
        if (!scrollActions) top()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (scrollActions) top()
            Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                status?.takeIf { admittedStatusSource == null || admittedStatusSource == renderedSource && sourceCurrent(admittedStatusSource) }?.let {
                    if (statusVisible) Text(it, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("training-status"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else Box(Modifier.size(1.dp).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = it }.testTag("training-status"))
                }
                if (recovery?.needed == true && recoveryClock != null) SessionRecoveryCard(recovery, busy, recoveryClock, scopedSend) { setFinish(true) }
                selected?.let { id -> scene.rail.firstOrNull { it.id == id } }?.let { step ->
                    detailStates.SaveableStateProvider("${scene.sessionId}:${step.id}") {
                        StepDetail(step, scene, busy, openExercise, scopedSend, correction, inventory, tools.adaptEdit) { selected = null }
                    }
                }
                AnimatedContent(focus, label = "training-focus", contentKey = { focusKey(it) },
                    transitionSpec = { if (motion) fadeIn(tween(220)) togetherWith fadeOut(tween(120)) else EnterTransition.None togetherWith ExitTransition.None }) { f ->
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        val currentPanel = focusKey(f) == focusKey(scene.focus)
                        val panelBusy = busy || !currentPanel
                        val panelSend: (TrainingCommand) -> Unit = { command -> if (currentPanel) scopedSend(command) }
                        when (f) {
                            is Focus.Work -> WorkFocus(f, draft ?: f.draft, { if (gestureCurrent()) draft = it }, scene, timers, panelBusy, panelSend, openExercise, inventory, now, quickEntry, phraseEntry, loadEntry, repsEntry, distanceEntry)
                            is Focus.Rest -> RestFocus(f, scene, timers, panelBusy, panelSend, openExercise, now) { selected = it }
                            is Focus.Transition -> TransitionFocus(f, scene, panelBusy, panelSend, openExercise) { selected = it }
                            is Focus.Paused -> {
                                PausedFocus(f, timers)
                                f.workBeforePause?.let { LiveStepGuidance2027(it.step.id, LiveGuidancePhase.PAUSED, busy, openExercise) }
                            }
                            is Focus.AllDone -> AllDoneFocus(f, scene, panelBusy, panelSend) { selected = it }
                            is Focus.Closed -> Text(if (f.complete) "Séance terminée." else "Séance arrêtée : seul le réalisé est compté.",
                                style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                StepEscapes(scene, busy, scopedSend)
                if (scene.focus is Focus.Work || scene.focus is Focus.Rest || scene.focus is Focus.Transition) {
                    tools.liveAdapt?.let { adapt ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Ajuster les prochains efforts", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton({ adapt(com.programmesport.LiveAdaptationSignal.TOO_HARD) }, enabled = !busy,
                                    modifier = Modifier.testTag("training-too-hard")) { Text("Trop dur") }
                                OutlinedButton({ adapt(com.programmesport.LiveAdaptationSignal.FATIGUE) }, enabled = !busy,
                                    modifier = Modifier.testTag("training-fatigue")) { Text("Je suis fatigué") }
                            }
                        }
                    }
                }
                tools.ask?.let { ask -> TextButton(ask, modifier = Modifier.testTag("training-ask")) { Text("Demander à l’IA") } }
                if (scene.focus !is Focus.Closed) tools.liveBudget?.let { shorten ->
                    OutlinedButton(shorten, enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("training-budget-open")) {
                        Text("Raccourcir avec un budget de temps")
                    }
                }
                SessionToolsEntry(scene, busy, { toolsOpen = true }) { setFinish(true) }
                Spacer(Modifier.height(8.dp))
            }
            if (scrollActions) BottomAction(scene, draft, phraseEntry, confirmFinish, busy, ::setFinish, scopedSend, newId, now)
            }
        }
        if (!scrollActions) BottomAction(scene, draft, phraseEntry, confirmFinish, busy, ::setFinish, scopedSend, newId, now)
    }
    }
    if (burst.value < 1f) {
        val hero = universe(Universe.TRAINING).hero
        Canvas(Modifier.fillMaxSize()) {
            val t = burst.value
            val c = Offset(size.width / 2, size.height - 60.dp.toPx())
            val r = size.width * (.15f + .85f * t)
            drawCircle(hero[0].copy(alpha = (1f - t) * .55f), radius = r, center = c, style = Stroke((1f - t) * 18.dp.toPx() + 2f))
            drawCircle(hero[1].copy(alpha = (1f - t) * .35f), radius = r * .7f, center = c, style = Stroke((1f - t) * 10.dp.toPx() + 1f))
        }
    }
    if (toolsOpen) ModalBottomSheet(onDismissRequest = { toolsOpen = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.pageMargin).padding(bottom = 28.dp)
            .testTag("training-tools-sheet"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SessionTools(scene, tools, busy, { c -> if (gestureCurrent()) { toolsOpen = false; scopedSend(c) } }, close = { if (gestureCurrent()) toolsOpen = false }) { if (gestureCurrent()) { toolsOpen = false; setFinish(true) } }
        }
    }
}

private fun focusKey(f: Focus): String = when (f) {
    is Focus.Work -> "work:${f.step.id}:${f.ordinal}"
    is Focus.Rest -> "rest:${f.after.id}:${f.afterOrdinal}"
    is Focus.Transition -> "transition:${f.next?.step?.id}"
    is Focus.Paused -> "paused"
    is Focus.AllDone -> "done"
    is Focus.Closed -> "closed"
}

/** rememberSaveable ne compare pas ses inputs lors d'une restauration : la valeur porte donc son propriétaire. */
internal inline fun <reified T : Any> ownedSetInputSaver(owner: String, initial: T) = listSaver<MutableState<T>, Any>(
    save = { listOf(owner, it.value) },
    restore = { values -> mutableStateOf(if (values.size == 2 && values[0] == owner) values[1] as? T ?: initial else initial) },
)

/** Brouillon d'écran seulement : identité, convention et valeurs exactes, y compris une saisie incomplète. */
internal fun draftSaver(seed: SetDraft?, owner: String, sourceKey: String? = null) = listSaver<MutableState<SetDraft?>, Any?>(
    save = { state -> state.value?.let { d -> listOf(owner, sourceKey,
        d.reps, d.seconds, d.distanceM, d.load.kg, d.load.kind.name, d.load.equipment, d.load.tare, d.load.band,
        d.loadFromPrevious, d.rir, d.rpe, d.technique, d.context, d.realRest) } ?: emptyList() },
    restore = { values ->
        val restored = if (seed != null && values.size == 16 && values[0] == owner && values[1] == sourceKey) {
            runCatching {
                seed.copy(reps = values[2] as Int?, seconds = values[3] as Int?, distanceM = values[4] as Double?,
                    load = com.programmesport.Load(com.programmesport.LoadKind.valueOf(values[6] as String),
                        values[5] as Double?, values[7] as String?, values[8] as Double?, values[9] as String?),
                    loadFromPrevious = values[10] as Boolean, rir = values[11] as Int?, rpe = values[12] as Double?,
                    technique = values[13] as Boolean?, context = values[14] as String, realRest = values[15] as Int?)
            }.getOrDefault(seed)
        } else seed
        mutableStateOf(restored)
    },
)

@Composable
private fun TrainingHeader(scene: LiveScene, elapsedFr: String?, busy: Boolean, send: (TrainingCommand) -> Unit,
    minimize: (() -> Unit)?, openTools: () -> Unit) {
    // Séance immersive (refonte 26/10) : la séance prend tout l'écran sous un bandeau braise ; la navigation de
    // l'application s'efface tant qu'elle est ouverte. Le titre garde deux lignes, la pause devient une pastille.
    // Arène : l'en-tête est posé à même la scène sombre (plus de bandeau), la couleur est réservée à l'effort en cours.
    val u = universe(Universe.TRAINING).copy(onHero = Color.White, onHeroMuted = Color.White.copy(alpha = .66f))
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 6.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                minimize?.let { IconButton(it, Modifier.testTag("training-minimize")) {
                    Icon(SportIcons.ChevronDown, "Réduire la séance : elle continue, la barre de reprise la ramène", Modifier.size(26.dp), tint = u.onHero)
                } } ?: Spacer(Modifier.width(12.dp))
                Text("Séance en cours", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = u.onHeroMuted)
                IconButton(openTools, Modifier.testTag("training-tools")) {
                    Icon(SportIcons.More, "Outils de séance : adapter, signaler, terminer", Modifier.size(22.dp), tint = u.onHero)
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(scene.titleFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = u.onHero,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                // Avancement sur toute la largeur : séries, étapes et temps (mesuré, ou dit inconnu) ne se tronquent plus.
                Text(listOfNotNull(scene.progress.shortFr, elapsedFr).joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                    color = u.onHeroMuted, maxLines = if (largeText()) 4 else 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                        .semantics { contentDescription = listOfNotNull(scene.progress.textFr, elapsedFr).joinToString(", ") }
                        .testTag("training-progress"))
                ProgressLine(scene)
                if (scene.actions.pause) Surface(onClick = { if (!busy) send(TrainingCommand.Act(ActionKind.PAUSE)) },
                    shape = RoundedCornerShape(50), color = u.onHero.copy(alpha = .18f), contentColor = u.onHero,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.Button }.testTag("training-pause")) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Canvas(Modifier.size(12.dp)) {
                            val w = size.width * .32f
                            drawRoundRect(u.onHero, Offset(0f, 0f), Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(2f))
                            drawRoundRect(u.onHero, Offset(size.width - w, 0f), Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(2f))
                        }
                        Text("Mettre en pause", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/** Une ligne fine, segmentée par étape et colorée par bloc : la séance entière d'un regard. */
@Composable
private fun ProgressLine(scene: LiveScene, onHero: Color? = null) {
    val steps = scene.rail.filter { it.status != StepStatus.RETIRED }
    val total = steps.sumOf { it.sets }.coerceAtLeast(1)
    // Sur le bandeau : le réalisé en blanc plein, le reste en blanc voilé ; ailleurs, la couleur des blocs.
    val colors = steps.map { onHero ?: blockColor(it.block) }
    val track = onHero?.copy(alpha = .28f) ?: MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(6.dp)
        .semantics { contentDescription = scene.progress.textFr }) {
        var x = 0f
        val gap = 2.dp.toPx()
        steps.forEachIndexed { i, s ->
            val w = size.width * s.sets / total - gap
            drawRoundRect(track, Offset(x, 0f), Size(w.coerceAtLeast(1f), size.height), androidx.compose.ui.geometry.CornerRadius(3f))
            val filled = when (s.status) { StepStatus.DONE -> 1f; else -> s.setsDone.toFloat() / s.sets.coerceAtLeast(1) }
            if (filled > 0f) drawRoundRect(colors[i], Offset(x, 0f), Size((w * filled).coerceAtLeast(1f), size.height), androidx.compose.ui.geometry.CornerRadius(3f))
            x += w + gap
        }
    }
}

@Composable
private fun TrainingRail(scene: LiveScene, selected: String?, select: (String) -> Unit) {
    val scroll = rememberScrollState()
    val motion = rememberForegroundMotion()
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Les cartes s'élargissent avec le texte (jusqu'à 200 %) : un nom d'exercice reste lisible sur deux lignes.
    val cardW = 124.dp * density.fontScale.coerceIn(1f, 1.7f)
    LaunchedEffect(scene.currentIndex, cardW) {
        if (scene.currentIndex > 0) {
            val target = with(density) { ((cardW + 8.dp) * (scene.currentIndex - 1).coerceAtLeast(0)).roundToPx() }
            if (motion) scroll.animateScrollTo(target) else scroll.scrollTo(target)
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = Spacing.pageMargin, vertical = 6.dp).testTag("training-rail"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        scene.rail.forEachIndexed { i, step ->
            val color = blockColor(step.block)
            val current = step.status == StepStatus.CURRENT
            val faded = step.status in setOf(StepStatus.SKIPPED, StepStatus.RETIRED)
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.width(cardW).clip(shape)
                    .background(if (current) color.copy(alpha = .14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f))
                    .border(if (current || selected == step.id) 2.dp else 0.dp, if (current || selected == step.id) color else Color.Transparent, shape)
                    .clickable { select(step.id) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Étape ${i + 1} sur ${scene.rail.size}, ${step.nameFr}, ${step.statusFr}"
                        if (selected == step.id) stateDescription = "détail ouvert"
                    }
                    .testTag("training-rail-${step.id}"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color.copy(alpha = if (faded) .35f else 1f)))
                    Text("${i + 1} · ${LiveSessions.blockShortFr(step.block)}", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Text(step.nameFr, style = MaterialTheme.typography.bodySmall, fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = if (faded) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                step.railMarkFr?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    ?: SetDots(step.setsDone, step.sets, color, faded)
            }
        }
    }
}

@Composable
private fun SetDots(done: Int, sets: Int, color: Color, faded: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(sets.coerceAtMost(12)) { i ->
            Box(Modifier.size(6.dp).clip(CircleShape).background(
                if (i < done) color.copy(alpha = if (faded) .4f else 1f) else MaterialTheme.colorScheme.outlineVariant))
        }
    }
}

@Composable
private fun StepDetail(step: RailStep, scene: LiveScene, busy: Boolean, openExercise: (String) -> Unit, send: (TrainingCommand) -> Unit,
    correction: ((String) -> SetDraft?)?, inventory: List<Equipment>, adaptEdit: ((com.programmesport.PlanEditKind, String?) -> Unit)?, close: () -> Unit) {
    val gestureCurrent = trainingGestureCurrent()
    val attached = remember(step.id) { booleanArrayOf(true) }
    DisposableEffect(attached) { onDispose { attached[0] = false } }
    var editing by rememberSaveable(step.id) { mutableStateOf<String?>(null) }
    var resetRevision by rememberSaveable(step.id) { mutableStateOf<String?>(null) }
    var resetStale by rememberSaveable(step.id) { mutableStateOf(false) }
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val latestScene by rememberUpdatedState(scene)
    val latestStep by rememberUpdatedState(step)
    val latestBusy by rememberUpdatedState(busy)
    fun detailCurrent() = attached[0] && gestureCurrent() && latestScene == scene && latestStep == step &&
        (source == null || sourceCurrent(source))
    fun closeDetail() { if (detailCurrent()) { attached[0] = false; close() } }
    val currentRevision = remember(source, scene, step.id) { trainingConfirmationRevision(source, scene, step.id) }
    LaunchedEffect(resetRevision, currentRevision) {
        if (resetRevision != null && resetRevision != currentRevision) { resetRevision = null; resetStale = true }
    }
    val guide = LocalLiveStepGuidance.current(step.id)
    val explanation = LocalTrainingExplanation.current
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .6f),
        modifier = Modifier.fillMaxWidth().testTag("training-step-detail")) {
        Column(Modifier.padding(Spacing.panelPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Overline("${step.blockFr} · ${step.statusFr}")
            Text(step.nameFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            PrescriptionLines(step.prescription)
            if (step.instructionFr.isNotBlank()) Text(step.instructionFr, style = MaterialTheme.typography.bodyMedium)
            guide?.prerequisitesFr?.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            step.results.forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Série ${line.ordinal} : ${line.textFr}${if (line.corrected) " · corrigée" else ""}", Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall)
                    if (correction != null && editing != line.resultId && correction(line.resultId) != null)
                        TextButton({ if (detailCurrent() && !latestBusy) editing = line.resultId },
                            Modifier.testTag("training-live-correct-${line.resultId}")) { Text("Corriger") }
                }
                if (editing == line.resultId) CorrectionEditor(correction?.invoke(line.resultId), busy, inventory,
                    { editing = null }, committed = { editing = null }) {
                    send(TrainingCommand.Correct(it))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ if (detailCurrent()) openExercise(step.exerciseId) }) { Text("Voir la fiche") }
                if (guide != null && explanation != null) {
                    TextButton({ if (detailCurrent() && !latestBusy) explanation(guide.question(TrainingExplanationTopic.MOVEMENT)) }, enabled = !busy,
                        modifier = Modifier.testTag("training-detail-explain-movement-${step.id}")) { Text("Expliquer ce mouvement") }
                    TextButton({ if (detailCurrent() && !latestBusy) explanation(guide.question(TrainingExplanationTopic.PLANNED_LOAD)) }, enabled = !busy,
                        modifier = Modifier.testTag("training-detail-explain-load-${step.id}")) { Text("Expliquer le prévu de cette étape") }
                }
                if (step.id in scene.actions.returnTo) TextButton({ if (detailCurrent() && !latestBusy) { send(TrainingCommand.Act(ActionKind.RETURN, step.id)); closeDetail() } }, enabled = !busy,
                    modifier = Modifier.testTag("training-detail-return-${step.id}")) { Text("Reprendre maintenant") }
                if (adaptEdit != null && step.id in scene.actions.replaceable) TextButton({ if (detailCurrent() && !latestBusy) { adaptEdit(com.programmesport.PlanEditKind.REPLACE, step.id); closeDetail() } },
                    enabled = !busy, modifier = Modifier.testTag("training-replace-${step.id}")) { Text("Remplacer") }
                if (adaptEdit != null && step.id in scene.actions.removable) TextButton({ if (detailCurrent() && !latestBusy) { adaptEdit(com.programmesport.PlanEditKind.REMOVE, step.id); closeDetail() } },
                    enabled = !busy, modifier = Modifier.testTag("training-remove-${step.id}")) { Text("Retirer") }
                if (step.id in scene.actions.resetSteps && resetRevision == null) TextButton({ if (detailCurrent() && !latestBusy) { resetRevision = currentRevision; resetStale = false } }, enabled = !busy,
                    modifier = Modifier.testTag("training-reset-step-${step.id}")) { Text("Remettre à zéro") }
                TextButton(::closeDetail) { Text("Fermer") }
            }
            if (resetStale) Text("La séance a changé. Relis les séries conservées avant de redemander leur remise à zéro.",
                modifier = Modifier.testTag("training-reset-step-stale"), style = MaterialTheme.typography.bodySmall)
            if (resetRevision == currentRevision && step.id in scene.actions.resetSteps) InlineConfirm(
                "Les ${step.results.size} résultat${if (step.results.size > 1) "s" else ""} de cet exercice seront retirés ; les autres sont conservés. La correction reste dans le journal. " +
                    "Le brouillon et le minuteur de la série en cours devront être repris. Le temps total déjà mesuré reste conservé.",
                "Remettre à zéro", busy, "training-reset-step-confirm", { if (detailCurrent()) resetRevision = null }) {
                if (detailCurrent() && !latestBusy && resetRevision == currentRevision) {
                    send(TrainingCommand.Act(ActionKind.RESET_STEP, step.id))
                    resetRevision = null
                }
            }
        }
    }
}

/** Une confirmation sur place, sans fenêtre : ce qui va se passer, puis deux choix clairs. */
@Composable
internal fun InlineConfirm(bodyFr: String, actionFr: String, busy: Boolean, tag: String, cancel: () -> Unit, confirm: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(bodyFr, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(cancel, Modifier.weight(1f)) { Text("Annuler") }
                Button(confirm, Modifier.weight(1f).testTag(tag), enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)) { Text(actionFr) }
            }
        }
    }
}

/** Toute la prescription, chaque élément sur sa ligne : rien n'est résumé au point de se perdre. */
@Composable
private fun PrescriptionLines(p: Prescription, big: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = p.lineFr }) {
        Text(if (big) p.perSetFr.replaceFirstChar { it.uppercase() } else p.doseFr,
            style = if (big) SportType.metric.copy(fontSize = 28.sp, lineHeight = 32.sp) else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold)
        Text(p.loadFr, style = MaterialTheme.typography.bodyLarge)
        p.paceFr?.let { Text("Allure $it", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium) }
        p.paceProvenanceFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        p.tempo?.let { Text(it.textFr, style = MaterialTheme.typography.bodyMedium) }
        p.rirFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        p.restFr?.let { Text("Repos $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        p.issues.forEach { Text(it.messageFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

/** Le reste de la prescription, sous la scène : allure, tempo, réserve, repos, alertes — en lignes courtes. */
@Composable
private fun PrescriptionDetails(p: Prescription) {
    // Un tempo entièrement chiffré a son métronome juste dessous ; sinon il reste une ligne.
    val lines = listOfNotNull(p.paceFr?.let { "Allure $it" }, p.tempo?.takeIf { it.secondsPerRep == null }?.textFr, p.rirFr, p.restFr?.let { "Repos $it" })
    if (lines.isEmpty() && p.issues.isEmpty() && p.paceProvenanceFr == null) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lines.forEach { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 7.dp)) }
        }
        p.paceProvenanceFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        p.issues.forEach { Text(it.messageFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

/** « 8 répétitions » → (« 8 », « répétitions ») ; « 4 min » → (« 4 », « min ») ; sinon le texte entier reste un seul bloc. */
internal fun heroDose(perSetFr: String): Pair<String, String>? {
    val m = Regex("^(\\d+(?:[.,:]\\d+)?)\\s+(.+)$").find(perSetFr.trim()) ?: return null
    return m.groupValues[1] to m.groupValues[2]
}

/**
 * La scène de l'effort : le geste dessiné, son nom, la série et la dose en chiffre géant (Barlow, lisible à deux mètres),
 * sur la lumière braise de l'univers. Toucher le dessin ou le nom ouvre la fiche, sans rien valider.
 */
@Composable
private fun PerformanceStage(f: Focus.Work, openExercise: (String) -> Unit) {
    val step = f.step
    val p = step.prescription
    val u = universe(Universe.TRAINING)
    val large = largeText()
    val dose = heroDose(p.perSetFr)
    val motion = rememberForegroundMotion()
    // Le chiffre entre en scène à chaque nouvelle série : il monte et se pose (immobile si les animations sont réduites).
    val enter = remember(step.id, f.ordinal) { androidx.compose.animation.core.Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(step.id, f.ordinal) { if (motion) enter.animateTo(1f, spring(dampingRatio = .62f, stiffness = 260f)) }
    Surface(shape = RoundedCornerShape(32.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().testTag("training-stage")) {
        HeroBackground(u) {
            Box(Modifier.fillMaxWidth()) {
                if (!large) ExerciseSketchPreview(step.exerciseId, Modifier.align(Alignment.TopEnd).padding(14.dp).size(118.dp, 150.dp)
                    .clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Ouvrir la fiche") { openExercise(step.exerciseId) })
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(listOfNotNull(f.stageFr, step.preparesFr?.let { "prépare $it" }).joinToString(" · ").uppercase(java.util.Locale.FRENCH),
                        style = SportType.overline, color = u.onHeroMuted, modifier = Modifier.padding(end = if (large) 0.dp else 128.dp))
                    Text(step.nameFr, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = u.onHero,
                        modifier = Modifier.padding(end = if (large) 0.dp else 128.dp).clickable { openExercise(step.exerciseId) }
                            .semantics { heading() }.testTag("training-exercise"))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Série ${f.ordinal} sur ${step.sets}", style = MaterialTheme.typography.titleMedium, color = u.onHero,
                            modifier = Modifier.testTag("training-set-ordinal"))
                        SetDots(step.setsDone, step.sets, u.onHero)
                    }
                    Spacer(Modifier.height(if (large) 4.dp else 18.dp))
                    Column(Modifier.graphicsLayer { translationY = (1f - enter.value) * 40.dp.toPx(); alpha = enter.value.coerceIn(0f, 1f) }
                        .semantics(mergeDescendants = true) { contentDescription = p.lineFr }.testTag("training-dose")) {
                        if (dose != null) {
                            Text(dose.first, style = SportType.hero.copy(fontSize = if (large) 72.sp else 120.sp, lineHeight = if (large) 70.sp else 108.sp), color = u.onHero)
                            Text(dose.second, style = MaterialTheme.typography.titleLarge, color = u.onHero)
                        } else Text(p.perSetFr.replaceFirstChar { it.uppercase() }, style = SportType.metric, color = u.onHero)
                        Text(p.loadFr, style = MaterialTheme.typography.bodyLarge, color = u.onHeroMuted)
                    }
                    // Le fantôme de la dernière fois : ce qui a été fait sur ce même geste, tel que déclaré, sans comparaison inventée.
                    LocalPreviousPerformance.current(step.exerciseId)?.let { prev ->
                        Row(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .12f))
                            .padding(horizontal = 12.dp, vertical = 8.dp).semantics(mergeDescendants = true) {
                                contentDescription = "La dernière fois, ${prev.dateFr} : ${prev.setsDone} série${if (prev.setsDone > 1) "s" else ""}, dernière série ${prev.lastSetFr}"
                            }.testTag("training-ghost"),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(width = 4.dp, height = 28.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .45f)))
                            Column {
                                Text("LA DERNIÈRE FOIS · ${prev.dateFr.uppercase(java.util.Locale.FRENCH)}", style = SportType.overline, color = u.onHeroMuted)
                                Text("${prev.setsDone} série${if (prev.setsDone > 1) "s" else ""} · ${prev.lastSetFr}", style = MaterialTheme.typography.titleSmall,
                                    color = u.onHero, maxLines = 2)
                            }
                        }
                    }
                    if (large) TextButton({ openExercise(step.exerciseId) }) { Text("Fiche de l’exercice", color = u.onHero) }
                }
            }
        }
    }
}

@Composable
private fun WorkFocus(f: Focus.Work, draft: SetDraft, change: (SetDraft) -> Unit, scene: LiveScene, timers: TimerReader, busy: Boolean,
    send: (TrainingCommand) -> Unit, openExercise: (String) -> Unit, inventory: List<Equipment>, now: () -> Long,
    quickEntry: MutableState<Boolean>, phraseEntry: MutableState<String>, loadEntry: MutableState<String>, repsEntry: MutableState<String>, distanceEntry: MutableState<String>) {
    val step = f.step
    val color = blockColor(step.block)
    Column(Modifier.testTag("training-work"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PerformanceStage(f, openExercise)
        PrescriptionDetails(step.prescription)
        step.prescription.tempo?.let { TempoMetronome2027(it, "${step.id}:${f.ordinal}") }
        f.restrictionFr?.let {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(it, Modifier.padding(14.dp).testTag("training-restriction"), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        if (step.instructionFr.isNotBlank()) Instruction(step.instructionFr)
        LiveStepGuidance2027(step.id, LiveGuidancePhase.WORK, busy, openExercise,
            scene.lastSet?.result?.takeIf { it.step == step.id }?.id)
        step.results.forEach {
            Text("Série ${it.ordinal} : ${it.textFr}${if (it.corrected) " · corrigée" else ""}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (step.timed) WorkTimer(scene, f, timers, busy, send, now)
        SetCard(draft, change, inventory, quickEntry, phraseEntry, loadEntry, repsEntry, distanceEntry, busy)
    }
}

@Composable
private fun Instruction(text: String) {
    var open by rememberSaveable(text) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = !open }.semantics { stateDescription = if (open) "consigne ouverte" else "consigne repliée" }) {
        Text(if (open) "Consigne" else "Consigne · toucher pour lire", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (open) Text(text, style = MaterialTheme.typography.bodyMedium)
        else Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Le réglage de la série : − / + au pouce, rien n'est écrit avant « Valider ». */
@Composable
private fun SetCard(d: SetDraft, change: (SetDraft) -> Unit, inventory: List<Equipment>, quickEntry: MutableState<Boolean>, phraseEntry: MutableState<String>, loadEntry: MutableState<String>, repsEntry: MutableState<String>, distanceEntry: MutableState<String>, busy: Boolean) {
    val gestureCurrent = trainingGestureCurrent()
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val attached = remember(d.stepId, d.ordinal) { booleanArrayOf(true) }
    DisposableEffect(attached) { onDispose { attached[0] = false } }
    val latestDraft by rememberUpdatedState(d)
    val latestBusy by rememberUpdatedState(busy)
    val latestInventory by rememberUpdatedState(inventory)
    fun editable() = !latestBusy && latestDraft == d && latestInventory == inventory && attached[0] && gestureCurrent() && (source == null || sourceCurrent(source))
    val update: (SetDraft) -> Unit = { next ->
        if (!busy && editable()) {
            if (next.load != d.load) loadEntry.value = next.loadInputFr
            if (next.reps != d.reps) repsEntry.value = next.reps?.toString().orEmpty()
            if (next.distanceM != d.distanceM) distanceEntry.value = next.distanceM?.let(::recordedNumberFr).orEmpty()
            change(next)
        }
    }
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f),
        modifier = Modifier.fillMaxWidth().testTag("training-set-card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Overline("À confirmer · série ${d.ordinal}")
            Text(d.preparationFr, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("training-set-preparation"))
            val countableTimed = d.targetReps == null && d.targetSeconds != null &&
                LocalLiveStepGuidance.current(d.stepId)?.exerciseType in setOf("strength", "core", "cardio")
            if (countableTimed) {
                var enteredReps by repsEntry
                OutlinedTextField(enteredReps, { raw ->
                    if (editable()) {
                        val reps = if (raw.isBlank()) null else raw.trim().toIntOrNull()?.takeIf { it > 0 } ?: 0
                        update(d.copy(reps = reps))
                        enteredReps = raw
                    }
                }, enabled = !busy,
                    label = { Text("Répétitions réellement réalisées · facultatif") },
                    supportingText = { Text("Le chronomètre ne les compte pas. Laisse vide si tu ne les as pas comptées.") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth().testTag("training-optional-reps"))
            }
            d.reps?.takeIf { !countableTimed }?.let { reps ->
                Stepper("Répétitions${if (d.perSide) " par côté" else ""}", "$reps", "training-reps",
                    enabled = !busy, minus = if (reps > 1) ({ update(d.stepReps(-1)) }) else null, plus = { update(d.stepReps(1)) },
                    hint = d.targetReps?.takeIf { it != reps }?.let { "cible $it" })
            }
            d.seconds?.let { s ->
                Stepper("Durée faite à confirmer${if (d.perSide) " par côté" else ""}", com.programmesport.HumanDuration.seconds(s.toLong(), com.programmesport.HumanDuration.Precision.SECONDS),
                    "training-seconds", enabled = !busy, minus = if (s > 5) ({ update(d.stepSeconds(-5)) }) else null, plus = { update(d.stepSeconds(5)) },
                    hint = d.targetSeconds?.takeIf { it != s }?.let { "cible ${com.programmesport.HumanDuration.seconds(it.toLong(), com.programmesport.HumanDuration.Precision.SECONDS)}" })
            }
            d.distanceM?.let { m ->
                Stepper("Distance", "${recordedNumberFr(m)} m", "training-distance",
                    enabled = !busy, minus = if (m > 50) ({ update(d.withDistance(m - 50)) }) else null, plus = { update(d.withDistance(m + 50)) },
                    hint = d.targetDistanceM?.takeIf { it != m }?.let { "cible ${Prescriptions.distanceFr(it)}" })
            }
            if (d.loadAdjustable) {
                var enteredKg by loadEntry
                androidx.compose.material3.OutlinedTextField(
                    value = enteredKg,
                    enabled = !busy,
                    onValueChange = { raw ->
                        if (editable()) {
                            update(SetLoadEntry.apply(d, raw))
                            enteredKg = raw
                        }
                    },
                    label = { Text("Charge réellement utilisée (kg)") },
                    supportingText = { Text(Prescriptions.loadParts(d.load).second ?: "Poids de l’objet utilisé") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("training-load-input"),
                )
                val down = LiveSetLoadSteps.next(d, inventory, up = false)
                val up = LiveSetLoadSteps.next(d, inventory, up = true)
                LiveSetLoadSteps.noticeFr(d, inventory)?.let { notice ->
                    Text(notice, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("training-live-stock-unrelated"))
                }
                val (roundedAmount, roundedConvention) = Prescriptions.loadParts(d.load)
                val amount = d.load.kg?.let { roundedAmount.replace("${number(it)} kg", "${recordedNumberFr(it)} kg") } ?: roundedAmount
                val convention = d.load.kg?.let { roundedConvention?.replace("${number(it)} kg", "${recordedNumberFr(it)} kg") } ?: roundedConvention
                Stepper("Charge${convention?.let { " · $it" } ?: ""}", amount, "training-load",
                    enabled = !busy,
                    minus = down?.let { { LiveSetLoadSteps.prepare(d, inventory, latestInventory, up = false)?.let(update) } },
                    plus = up?.let { { LiveSetLoadSteps.prepare(d, inventory, latestInventory, up = true)?.let(update) } },
                    hint = when {
                        d.load.kg == null -> "inconnue : indique la charge utilisée, jamais 0 kg à la place"
                        d.loadFromPrevious -> "charge de la série précédente"
                        d.load.kg != d.targetLoad.kg -> d.targetLoad.kg?.let { "cible ${Prescriptions.kg(it)}" }
                        else -> null
                    })
            } else if (d.load.kind == com.programmesport.LoadKind.BAND) {
                var enteredBand by loadEntry
                OutlinedTextField(enteredBand, { raw -> if (editable()) {
                    update(d.withBand(raw)); enteredBand = raw
                } }, enabled = !busy, singleLine = true,
                    label = { Text("Élastique réellement utilisé · nom ou couleur") },
                    supportingText = { Text("Identifie l’élastique utilisé. Aucun équivalent en kg n’est déduit ; la cible reste distincte.") },
                    modifier = Modifier.fillMaxWidth().testTag("training-band-input"))
            } else Text(recordedLoadFr(d.load), style = MaterialTheme.typography.bodyMedium)
            LocalNextSetLoad.current(d.stepId)?.let { proposal ->
                proposal.load?.let { load ->
                    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth().testTag("training-next-load")) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Pour cette série", style = MaterialTheme.typography.titleMedium)
                            proposal.factsFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            if (load != d.load) OutlinedButton({ update(d.copy(load = load, loadFromPrevious = false)) },
                                modifier = Modifier.fillMaxWidth().testTag("training-next-load-prepare"), enabled = !busy) {
                                Text("Préparer ${Prescriptions.loadFr(load).replaceFirstChar { it.lowercase() }}")
                            }
                            Text("Indique ensuite ce que tu as réellement fait, puis valide la série.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            SetEffortInput(d, update, enabled = !busy)
            var showReview by rememberSaveable(d.stepId, d.ordinal) { mutableStateOf(false) }
            val advancedDeclaration = d.realRest != null || d.technique != null || d.context != "normal"
            if (!advancedDeclaration) TextButton({ if (editable()) showReview = !showReview }, enabled = !busy,
                modifier = Modifier.testTag("training-set-review-toggle")) { Text(if (showReview) "Replier l’enregistrement" else "Relire tout l’enregistrement") }
            if (showReview || advancedDeclaration) {
                Text(SetResultPhrase.reviewFr(d).joinToString("\n"), style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("training-set-review"))
            }
            if (d.reps != null || d.seconds != null || d.distanceM != null) {
                var quick by quickEntry
                var phrase by phraseEntry
                TextButton({ if (editable()) quick = !quick }, Modifier.testTag("training-phrase-open"), enabled = !busy) { Text("Saisie rapide") }
                if (quick) {
                    val renderedPhrase = phrase
                    val preview = remember(d, renderedPhrase) { SetResultPhrase.preview(d, renderedPhrase) }
                    val example = when {
                        d.reps != null && d.loadAdjustable && d.load.kind != com.programmesport.LoadKind.EQUIPMENT_UNKNOWN -> "8 à 60 kg, RPE 7,5, repos 90 s"
                        d.reps != null -> "8 répétitions, RIR 2, repos 90 s"
                        d.seconds != null -> "durée 45 s, repos 90 s"
                        else -> "distance 250 m, repos 90 s"
                    }
                    androidx.compose.material3.OutlinedTextField(phrase, { if (editable()) phrase = it }, enabled = !busy,
                        label = { Text("Valeurs réellement effectuées") }, placeholder = { Text(example) },
                        singleLine = true, modifier = Modifier.fillMaxWidth().testTag("training-phrase-input"))
                    preview?.let { next ->
                        Text(SetResultPhrase.reviewFr(next).joinToString("\n"),
                            modifier = Modifier.testTag("training-phrase-preview"), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (phrase.isNotBlank() && preview == null) Text(
                        "Phrase non reconnue ou incompatible avec cette série. Rien n’est reporté. Utilise les unités explicites et un seul ressenti, RPE ou RIR.",
                        modifier = Modifier.testTag("training-phrase-refused"), color = MaterialTheme.colorScheme.error)
                    OutlinedButton({ if (editable() && preview != null && phrase == renderedPhrase && latestDraft == d) {
                        update(preview); phrase = ""; quick = false
                    } }, enabled = preview != null && !busy,
                        modifier = Modifier.testTag("training-phrase-apply")) { Text("Reporter dans la série") }
                    if (phrase.isNotBlank()) TextButton({ if (editable()) phrase = "" }, enabled = !busy,
                        modifier = Modifier.testTag("training-phrase-discard")) { Text("Effacer la saisie rapide") }
                    Text("Sépare les valeurs par des virgules : durée en s ou min, distance en m ou km, RPE ou RIR, repos avant cette série. La charge garde sa convention affichée. Relis toutes les valeurs conservées et celles de la phrase ; ce bouton prépare le brouillon, puis tu valides séparément la série.", style = MaterialTheme.typography.bodySmall)
                }
            }
            MoreDetails(d, update, distanceEntry, enabled = !busy, canEdit = ::editable)
            d.blockerFr?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** Une seule saisie du ressenti pour la série en cours et sa correction ; aucune conversion entre échelles. */
@Composable
internal fun SetEffortInput(d: SetDraft, change: (SetDraft) -> Unit, prefix: String = "training", enabled: Boolean = true) {
    val gestureCurrent = trainingGestureCurrent()
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val latestDraft by rememberUpdatedState(d)
    val latestEnabled by rememberUpdatedState(enabled)
    fun editable() = latestEnabled && latestDraft == d && gestureCurrent() && (source == null || sourceCurrent(source))
    if (d.effortApplies) {
        val canUseRir = d.rirApplies || d.rir != null
        var useRpe by rememberSaveable(d.stepId, d.ordinal) { mutableStateOf(d.rpe != null || !canUseRir) }
        var lowRpe by rememberSaveable(d.stepId, d.ordinal) { mutableStateOf(d.rpe?.let { it < 5 } == true) }
        LaunchedEffect(d.rpe, d.rir, canUseRir) {
            if (d.rpe != null) useRpe = true else if (d.rir != null) useRpe = false else if (!canUseRir) useRpe = true
        }
        if (canUseRir) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!useRpe, { if (editable() && useRpe) useRpe = false },
                    label = { Text("Répétitions en réserve") }, modifier = Modifier.testTag("$prefix-effort-mode-rir"), enabled = enabled)
                FilterChip(useRpe, { if (editable() && !useRpe) useRpe = true },
                    label = { Text("Effort sur 10") }, modifier = Modifier.testTag("$prefix-effort-mode-rpe"), enabled = enabled)
            }
        }
        if (useRpe && d.rir != null) Text("RIR ${d.rir} conservé jusqu’à la déclaration d’un RPE.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("$prefix-effort-retained"))
        if (!useRpe && d.rpe != null) Text("RPE ${recordedNumberFr(requireNotNull(d.rpe))} conservé jusqu’à la déclaration d’un RIR.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("$prefix-effort-retained"))
        if (canUseRir && !useRpe) EffortChips("Répétitions encore possibles · facultatif", listOf(0, 1, 2, 3, 4, 5), d.rir,
            { if (it == 5) "5+" else "$it" }, "$prefix-rir", enabled = enabled) {
            if (editable()) change(d.withRir(if (d.rir == it) null else it))
        } else {
            val selected = d.rpe?.takeIf { it % 1.0 == 0.0 }?.toInt()
            EffortChips("Effort ressenti sur 10 · facultatif", (5..10).toList(), selected, { "$it" }, "$prefix-rpe", enabled = enabled) {
                if (editable()) change(d.withRpe(if (d.rpe == it.toDouble()) null else it.toDouble()))
            }
            TextButton({ if (editable()) lowRpe = !lowRpe }, enabled = enabled, modifier = Modifier.testTag("$prefix-rpe-low-expand")) {
                Text(if (lowRpe) "Replier les efforts de 0 à 4" else "Effort inférieur à 5")
            }
            if (lowRpe) EffortChips("Effort léger · facultatif", (0..4).toList(), selected, { "$it" }, "$prefix-rpe", enabled = enabled, containerTag = "$prefix-rpe-low") {
                if (editable()) change(d.withRpe(if (d.rpe == it.toDouble()) null else it.toDouble()))
            }
        }
        if (useRpe) d.rpe?.takeIf { it % 1.0 != 0.0 }?.let {
            Text("Effort renseigné : ${recordedNumberFr(it)} / 10", modifier = Modifier.testTag("$prefix-effort-exact-value"))
        }
        else d.rir?.takeIf { it > 5 }?.let {
            Text("Réserve renseignée : $it répétitions", modifier = Modifier.testTag("$prefix-effort-exact-value"))
        }
        Text(if (canUseRir && !useRpe) "Laisse vide si tu ne sais pas. 0 signifie aucune répétition de plus possible." else "Laisse vide si tu ne sais pas. 10 correspond à un effort maximal.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (d.rpe != null || d.rir != null) TextButton({ if (editable()) change(d.copy(rir = null, rpe = null)) }, enabled = enabled,
            modifier = Modifier.testTag("$prefix-effort-clear")) { Text("Retirer le ressenti de cette série") }
    } else if (d.rpe != null || d.rir != null) {
        Text("Effort de préparation renseigné dans la source : ${d.rpe?.let { "RPE ${recordedNumberFr(it)}" } ?: "RIR ${d.rir}"}. Il reste distinct de l'effort du travail.",
            modifier = Modifier.testTag("$prefix-effort-preparation-source"))
        TextButton({ if (editable()) change(d.copy(rir = null, rpe = null)) }, enabled = enabled,
            modifier = Modifier.testTag("$prefix-effort-preparation-clear")) { Text("Retirer ce ressenti de préparation") }
    }
}

@Composable
private fun Stepper(label: String, value: String, tag: String, minus: (() -> Unit)?, plus: (() -> Unit)?, hint: String?, enabled: Boolean = true) {
    val frame = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
        contentDescription = "$label : $value${hint?.let { ", $it" } ?: ""}"
        customActions = if (!enabled) emptyList() else listOfNotNull(
            minus?.let { CustomAccessibilityAction("Diminuer") { it(); true } },
            plus?.let { CustomAccessibilityAction("Augmenter") { it(); true } },
        )
    }.testTag(tag)
    // At 200 % text the metric keeps a large reading size that still fits a 360 dp screen without overflow.
    val metricSize = 44.sp
    val reading: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Compteur : la valeur roule vers le haut quand elle augmente, vers le bas quand elle diminue.
            val motion = rememberForegroundMotion()
            AnimatedContent(value, label = "stepper-$tag", transitionSpec = {
                val up = (targetState.filter { it.isDigit() }.toLongOrNull() ?: 0L) >= (initialState.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                if (motion) (androidx.compose.animation.slideInVertically(tween(180)) { h -> if (up) h else -h } + fadeIn(tween(180))) togetherWith
                    (androidx.compose.animation.slideOutVertically(tween(160)) { h -> if (up) -h else h } + fadeOut(tween(120)))
                else EnterTransition.None togetherWith ExitTransition.None
            }) { v ->
                Text(v, style = SportType.metric.copy(fontSize = metricSize, lineHeight = metricSize * 1.05f), maxLines = 1,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = metricSize),
                    modifier = Modifier.testTag("$tag-value"))
            }
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    val controls: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundButton("−", "Diminuer : ${label.lowercase()}", enabled && minus != null, "$tag-minus") { minus?.invoke() }
            RoundButton("+", "Augmenter : ${label.lowercase()}", enabled && plus != null, "$tag-plus") { plus?.invoke() }
        }
    }
    if (largeText()) Column(frame, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        reading(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { controls() }
    } else Row(frame, verticalAlignment = Alignment.CenterVertically) {
        reading(Modifier.weight(1f))
        controls()
    }
}

@Composable
private fun RoundButton(text: String, description: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val u = universe(Universe.TRAINING)
    FilledTonalButton(onClick, enabled = enabled, shape = CircleShape, contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = u.tint, contentColor = u.onTint),
        modifier = Modifier.size(56.dp).semantics { contentDescription = description }.testTag(tag)) {
        Text(text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EffortChips(title: String, values: List<Int>, selected: Int?, label: (Int) -> String, tag: String, enabled: Boolean = true, containerTag: String = tag, pick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag(containerTag)) {
            values.forEach { v ->
                FilterChip(selected = selected == v, onClick = { pick(v) }, label = { Text(label(v)) }, modifier = Modifier.testTag("$tag-$v"), enabled = enabled)
            }
        }
    }
}

@Composable
private fun MoreDetails(d: SetDraft, change: (SetDraft) -> Unit, distanceEntry: MutableState<String>, enabled: Boolean = true, canEdit: () -> Boolean = { true }) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton({ if (canEdit()) open = !open }, Modifier.testTag("training-more"), enabled = enabled) { Text(if (open) "Moins de détails" else "Technique, contexte, repos réel") }
    if (!open) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (d.exercise == "swim_freestyle" && d.targetDistanceM == null) {
            if (d.distanceM == null) TextButton({ if (canEdit()) { change(d.copy(distanceM = 0.0)); distanceEntry.value = "" } }, enabled = enabled,
                modifier = Modifier.testTag("training-distance-add")) { Text("Noter une distance mesurée") }
            else {
                var distance by distanceEntry
                OutlinedTextField(distance, { raw ->
                    if (canEdit()) {
                        change(d.copy(distanceM = raw.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: 0.0))
                        // change() synchronizes numeric shortcuts; the user's unfinished decimal remains the field's source.
                        distance = raw
                    }
                }, enabled = enabled, label = { Text("Distance réellement nagée (mètres)") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("training-measured-distance"))
                Text("Saisis seulement une distance connue : longueurs terminées × longueur réelle du bassin. Le chronomètre ne la mesure pas.")
                TextButton({ if (canEdit()) { distanceEntry.value = ""; change(d.copy(distanceM = null)) } }, enabled = enabled,
                    modifier = Modifier.testTag("training-distance-remove")) { Text("Ne pas noter de distance") }
            }
        }
        Text("Technique", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(null to "Non évaluée", true to "Maîtrisée", false to "Dégradée").forEach { (v, l) ->
                FilterChip(selected = d.technique == v, onClick = { change(d.withTechnique(v)) }, label = { Text(l) }, enabled = enabled,
                    modifier = Modifier.testTag("training-technique-${v ?: "unknown"}"))
            }
        }
        Text("Contexte", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("normal" to "Habituel", "light" to "Allégé volontairement", "pain" to "Douleur", "calibration" to "Prise de repères",
                "return" to "Reprise", "illness" to "Maladie / récupération").forEach { (v, l) ->
                FilterChip(selected = d.context == v, onClick = { change(d.withContext(v)) }, label = { Text(l) }, enabled = enabled,
                    modifier = Modifier.testTag("training-context-$v"))
            }
        }
        Stepper("Repos réel avant cette série", d.realRest?.let { com.programmesport.HumanDuration.seconds(it.toLong(), com.programmesport.HumanDuration.Precision.SPORT_REST) } ?: "non mesuré",
            "training-real-rest", minus = d.realRest?.let { r -> { change(d.withRealRest((r - 15).takeIf { it >= 0 })) } },
            plus = { change(d.withRealRest((d.realRest ?: 0) + 15)) }, hint = null, enabled = enabled)
    }
}

/** Un anneau de temps : il se vide, il ne décide rien. */
@Composable
private fun TimeRing(remainingMs: Long?, totalSeconds: Int, label: String, tag: String, breathe: Boolean = false, descriptionFr: String? = null) {
    // L'anneau porte la braise de l'univers : du corail au violet, le long du temps restant.
    val hero = universe(Universe.TRAINING).hero
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f)
    val seconds = remainingMs?.let { ((it + 999) / 1000).toInt() }
    val text = seconds?.let { "%d:%02d".format(it / 60, it % 60) } ?: "—"
    // Texte agrandi : l'anneau grandit un peu, et les chiffres se réduisent pour rester dedans (jamais « 0:0 / 0 »).
    // Arène : l'anneau devient l'objet de l'écran (≈ 260 dp à 360 dp de large), avec un halo braise qui respire à la seconde.
    val ring = 256.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.1f)
    val motion = rememberForegroundMotion()
    // Perf : les valeurs animées restent des State lus au dessin ; la composition ne suit que la phase (inspire/expire).
    val breathState: androidx.compose.runtime.State<Float> = if (motion) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "ring-breath")
        t.animateFloat(.55f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(1000), androidx.compose.animation.core.RepeatMode.Reverse), label = "ring-halo")
    } else remember { androidx.compose.runtime.mutableFloatStateOf(.8f) }
    // Respiration guidée du repos : 4 s d'inspiration (le halo grandit), 6 s d'expiration (il revient). Visuel seulement.
    val cycleState: androidx.compose.runtime.State<Float> = if (motion && breathe) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "rest-breathing")
        t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(10_000, easing = androidx.compose.animation.core.LinearEasing)), label = "breathing-cycle")
    } else remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val inhale by remember(cycleState) { androidx.compose.runtime.derivedStateOf { cycleState.value < .4f } }
    val haptics = LocalHapticFeedback.current
    val hapticsOn = LocalSportHaptics.current
    val breathingSource = LocalTrainingSource.current
    val breathingSourceCurrent = LocalTrainingSourceCurrent.current
    val breathingLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var previousInhale by remember(breathe, motion, hapticsOn) { mutableStateOf(inhale) }
    LaunchedEffect(inhale, breathe, motion, hapticsOn) {
        if (breathe && motion && hapticsOn && seconds != null && seconds > 0 && previousInhale != inhale &&
            breathingLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            (breathingSource == null || breathingSourceCurrent(breathingSource)))
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        previousInhale = inhale
    }
    fun lung(): Float { val c = cycleState.value; return if (c < .4f) c / .4f else 1f - (c - .4f) / .6f }
    fun halo(): Float = when {
        breathe && motion -> .35f + .65f * lung()
        motion && seconds != null && seconds > 0 -> breathState.value
        else -> .8f
    }
    Box(Modifier.size(ring).semantics(mergeDescendants = true) {
        contentDescription = descriptionFr ?: if (seconds == null) "$label : temps inconnu" else "$label : ${com.programmesport.HumanDuration.seconds(seconds.toLong(), com.programmesport.HumanDuration.Precision.SECONDS)} restantes"
    }.testTag(tag), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 18.dp.toPx()
            val inset = stroke / 2
            val haloR = size.minDimension * (if (breathe && motion) .40f + .28f * lung() else .62f)
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(hero[1].copy(alpha = .30f * halo()), Color.Transparent),
                center = center, radius = haloR), radius = haloR)
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            val fraction = if (remainingMs == null || totalSeconds <= 0) 0f else (remainingMs / (totalSeconds * 1000f)).coerceIn(0f, 1f)
            if (fraction > 0f) {
                val sweep = androidx.compose.ui.graphics.Brush.sweepGradient(hero + hero.first(), center = center)
                rotate(-90f) { drawArc(sweep, 0f, 360f * fraction, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round)) }
            }
        }
        Column(Modifier.padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FitText(text, SportType.hero.copy(fontSize = 84.sp, lineHeight = 84.sp), Modifier.testTag("$tag-value"), minScale = .4f)
            Text(if (breathe && motion) (if (inhale) "inspire" else "expire") else label, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Échéance observée au premier plan seulement ; aucun signal d'un ancien panneau ou après verrouillage. */
@Composable
private fun TimerEndCue(timer: Timer?, remainingMs: Long?, rest: Boolean, owner: String, active: Boolean, timers: TimerReader) {
    val haptics = LocalHapticFeedback.current
    val hapticsOn = LocalSportHaptics.current
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val timerIdentity = timer?.let { "${TrainingCues.timerKey(it)}:${it.durationMillis}:${it.frozen}:${it.frozenMillis}:${it.clockIssue}" }
    val key = "$owner:$timerIdentity"
    val observation = remember(key, source) { SessionTimerObservation(source, timer) }
    var signalled by rememberSaveable(key, saver = ownedSetInputSaver(key, false)) { mutableStateOf(false) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    var announcement by remember(key, source) { mutableStateOf<String?>(null) }
    fun foreground() = active && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
        (source == null || sourceCurrent(source))
    DisposableEffect(lifecycle, observation) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_PAUSE) {
                observation.leaveForeground()
                announcement = null
            }
        }
        lifecycle.addObserver(observer)
        onDispose { observation.leaveForeground(); lifecycle.removeObserver(observer) }
    }
    SideEffect {
        if (!foreground()) announcement = null
        // Lire l'horloge à la reprise : une ancienne valeur affichée >0 ne doit pas réarmer un repos déjà terminé.
        observation.observe(source, timer, timer?.let(timers::remainingMillis), foreground())
    }
    val ended = remainingMs == 0L
    LaunchedEffect(key, ended, active, lifecycleState) {
        if (active && ended && !signalled && timer != null && timers.remainingMillis(timer) == 0L) {
            signalled = true
            val cue = TrainingCues.timerEnded(rest, observation.takeEnd(source, timer, timers.remainingMillis(timer), foreground()))
            announcement = cue?.announceFr
            if (cue?.haptic != null && hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    if (foreground()) announcement?.let { Box(Modifier.size(1.dp).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = it }) }
}

@Composable
private fun WorkTimer(scene: LiveScene, f: Focus.Work, timers: TimerReader, busy: Boolean, send: (TrainingCommand) -> Unit, now: () -> Long) {
    val tick = rememberTick(now = now)
    val target = f.draft.targetSeconds ?: return
    val timer = f.workTimer
    val reading = timer?.let { t -> tick.let { timers.remainingMillis(t) } }
    val display = SessionTimerPresentation.work(timer, target, reading, f.step.perSide)
    val remaining = display.remainingMillis
    val active = (scene.focus as? Focus.Work)?.let { it.step.id == f.step.id && it.ordinal == f.ordinal && it.workTimer == f.workTimer } == true
    TimerEndCue(f.workTimer, if (f.workTimer == null) null else remaining, rest = false,
        owner = "${scene.sessionId}:work:${f.step.id}:${f.ordinal}", active = active, timers = timers)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeRing(remaining, f.workTimer?.seconds ?: target, display.labelFr, "training-work-timer", descriptionFr = display.descriptionFr)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (scene.actions.startTimer) FilledTonalButton({ send(TrainingCommand.Act(ActionKind.START_TIMER)) }, enabled = !busy,
                modifier = Modifier.testTag("training-timer-start")) { Text(if (f.workTimer == null) "Démarrer" else "Reprendre") }
            if (scene.actions.pauseTimer && (remaining ?: 0) > 0) FilledTonalButton({ send(TrainingCommand.Act(ActionKind.PAUSE_TIMER)) }, enabled = !busy,
                modifier = Modifier.testTag("training-timer-pause")) { Text("Suspendre") }
            if (scene.actions.resetTimer) TextButton({ send(TrainingCommand.Act(ActionKind.RESET_TIMER)) }, enabled = !busy,
                modifier = Modifier.testTag("training-timer-reset")) { Text("Remettre au départ") }
        }
        Text(display.stateFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("training-work-timer-state"))
    }
}

@Composable
private fun RestFocus(f: Focus.Rest, scene: LiveScene, timers: TimerReader, busy: Boolean, send: (TrainingCommand) -> Unit,
    openExercise: (String) -> Unit, now: () -> Long, openSource: (String) -> Unit) {
    val tick = rememberTick(now = now)
    val remaining = f.timer?.let { t -> tick.let { timers.remainingMillis(t) } }
    val active = (scene.focus as? Focus.Rest)?.let { it.after.id == f.after.id && it.afterOrdinal == f.afterOrdinal && it.timer == f.timer } == true
    TimerEndCue(f.timer, remaining, rest = true, owner = "${scene.sessionId}:rest:${f.after.id}:${f.afterOrdinal}", active = active, timers = timers)
    Column(Modifier.fillMaxWidth().testTag("training-rest"), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Overline("Repos")
        val motion = rememberForegroundMotion()
        var breathe by rememberSaveable(scene.sessionId) { mutableStateOf(false) }
        f.timer?.let { TimeRing(remaining, it.seconds, "repos", "training-rest-timer", breathe = breathe && motion) }
        // Respiration guidée : proposée seulement si les animations sont permises (elle n'existe que par le mouvement).
        if (motion && f.timer != null) FilterChip(breathe, { breathe = !breathe },
            label = { Text(if (breathe) "Respiration guidée · 4 s / 6 s" else "Respirer avec le repos") },
            modifier = Modifier.testTag("training-rest-breathe"))
        Text(when {
            f.timer == null -> "Repos libre : reprends quand tu veux."
            remaining == null -> "Temps inconnu : l'origine du minuteur a changé."
            remaining == 0L -> "Repos prévu terminé. Reprends quand tu veux."
            else -> "Rien n'avance tout seul : la suite attend ton signal."
        }, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("training-rest-state"))
        if (scene.actions.extend) OutlinedButton({ send(TrainingCommand.Act(ActionKind.EXTEND)) }, enabled = !busy,
            modifier = Modifier.testTag("training-extend")) { Text("+30 s") }
        LastSetRow(scene, busy, send, openSource)
        f.next?.let { NextCard(it, openExercise) }
        LiveStepGuidance2027(f.after.id, LiveGuidancePhase.REST, busy, openExercise,
            scene.lastSet?.result?.takeIf { it.step == f.after.id }?.id)
    }
}

/** La dernière série enregistrée, annulable tant que le réducteur l'accepte (repos ou transition). */
@Composable
private fun LastSetRow(scene: LiveScene, busy: Boolean, send: (TrainingCommand) -> Unit, openSource: (String) -> Unit) {
    scene.lastSet?.let { last ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(last.textFr, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            if (scene.actions.undoLast) TextButton({ send(TrainingCommand.Act(ActionKind.UNDO_LAST)) }, enabled = !busy,
                modifier = Modifier.testTag("training-undo-last")) { Text("Annuler") }
            else TextButton({ openSource(last.result.step) }, enabled = !busy,
                modifier = Modifier.testTag("training-last-set-source")) { Text("Revoir la série conservée") }
        }
    }
}

@Composable
private fun NextCard(next: NextUp, openExercise: (String) -> Unit) {
    val color = blockColor(next.step.block)
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = color.copy(alpha = .10f),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.testTag("training-next")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline(if (next.sameStep) "Ensuite · série ${next.ordinal} sur ${next.step.sets}" else "Ensuite · ${next.step.blockFr}")
            Text(next.step.nameFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(listOfNotNull(next.step.prescription.perSetFr, next.step.prescription.loadFr, next.step.prescription.paceFr?.let { "allure $it" }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium)
            if (!next.sameStep) TextButton({ openExercise(next.step.exerciseId) }) { Text("Voir la fiche") }
        }
    }
}

@Composable
private fun TransitionFocus(f: Focus.Transition, scene: LiveScene, busy: Boolean, send: (TrainingCommand) -> Unit, openExercise: (String) -> Unit,
    openSource: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("training-transition"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Overline("Transition")
        Text("Installe-toi. Rien n'est validé tant que tu ne le dis pas.", style = MaterialTheme.typography.bodyLarge)
        LastSetRow(scene, busy, send, openSource)
        f.next?.let { next ->
            NextCard(next, openExercise)
            if (next.step.instructionFr.isNotBlank()) Instruction(next.step.instructionFr)
            LiveStepGuidance2027(next.step.id, LiveGuidancePhase.TRANSITION, busy, openExercise,
                scene.lastSet?.result?.takeIf { it.step == next.step.id }?.id)
        }
    }
}

@Composable
private fun PausedFocus(f: Focus.Paused, timers: TimerReader) {
    val source = LocalTrainingSource.current
    val timerState = when {
        source?.stage == com.programmesport.Stage.PAUSED -> SessionTimerPresentation.paused(
            listOfNotNull(source.timer, source.workTimer).map(timers::remainingMillis))
        else -> f.workBeforePause?.let { work -> SessionTimerPresentation.paused(
            listOfNotNull(work.workTimer).map(timers::remainingMillis)) }
            ?: "La séance attend ton signal pour reprendre. Les temps restants ne sont pas disponibles dans cette vue."
    }
    Column(Modifier.fillMaxWidth().testTag("training-paused"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Séance en pause", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Text("Pause ${f.wasFr}. $timerState Les séries déjà validées sont conservées ; aucune série en cours n’est validée par la pause.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("training-paused-timer-state"))
    }
}

@Composable
private fun AllDoneFocus(f: Focus.AllDone, scene: LiveScene, busy: Boolean, send: (TrainingCommand) -> Unit,
    selectStep: (String) -> Unit) {
    val waiting = scene.rail.filter { it.status == StepStatus.WAITING }
    val guides = LocalLiveStepGuidance.current
    Column(Modifier.fillMaxWidth().testTag("training-all-done"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Overline(if (waiting.isEmpty()) "Fin des étapes" else "Étapes en attente")
        Text(when {
            waiting.isNotEmpty() -> "Des étapes attendent leurs prérequis."
            f.pending.isNotEmpty() -> "Il reste des étapes remises à plus tard."
            else -> "Toutes les étapes sont faites ou passées."
        },
            style = MaterialTheme.typography.headlineSmall)
        if (waiting.isNotEmpty()) Column(Modifier.testTag("training-waiting"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Ces étapes n'ont pas été réalisées. Revois leur préparation dans le plan ; l'arrêt ne comptera que tes séries validées.")
            waiting.forEach { step ->
                TextButton({ selectStep(step.id) }, enabled = !busy,
                    modifier = Modifier.testTag("training-waiting-step-${step.id}")) { Text("Revoir : ${step.nameFr}") }
            }
            val prerequisites = waiting.flatMap { step ->
                guides(step.id)?.source?.plan?.steps?.singleOrNull { it.id == step.id }?.dependsOn.orEmpty()
            }.distinct().mapNotNull { id -> scene.rail.singleOrNull { it.id == id && it.status != StepStatus.DONE } }
            prerequisites.forEach { step ->
                OutlinedButton({ selectStep(step.id) }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("training-waiting-prerequisite-${step.id}")) {
                    Text("Revoir le prérequis : ${step.nameFr}")
                }
            }
        }
        f.pending.forEach { step ->
            if (step.id in scene.actions.returnTo) OutlinedButton({ send(TrainingCommand.Act(ActionKind.RETURN, step.id)) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("training-return-${step.id}")) { Text("Reprendre : ${step.nameFr}") }
        }
    }
}

/** Échappatoires de l'étape en cours : jamais un faux « fait ». */
@Composable
private fun StepEscapes(scene: LiveScene, busy: Boolean, send: (TrainingCommand) -> Unit) {
    val pending = scene.rail.filter { it.id in scene.actions.returnTo }
    if (!scene.actions.occupied && !scene.actions.skip && pending.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (scene.actions.occupied) TextButton({ send(TrainingCommand.Act(ActionKind.OCCUPIED)) }, enabled = !busy,
                modifier = Modifier.testTag("training-occupied")) { Text("Matériel occupé · plus tard") }
            if (scene.actions.skip) TextButton({ send(TrainingCommand.Act(ActionKind.SKIP)) }, enabled = !busy,
                modifier = Modifier.testTag("training-skip")) { Text(scene.actions.skipFr) }
        }
        if (pending.isNotEmpty() && scene.focus !is Focus.AllDone) {
            Text("À reprendre", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pending.forEach { step ->
                    AssistChip({ send(TrainingCommand.Act(ActionKind.RETURN, step.id)) }, label = { Text(step.nameFr, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        enabled = !busy, modifier = Modifier.testTag("training-return-${step.id}"))
                }
            }
        }
    }
}

/** Sous le contenu : deux portes seulement, les outils (feuille groupée) et la fin de séance. */
@Composable
private fun SessionToolsEntry(scene: LiveScene, busy: Boolean, openTools: () -> Unit, finish: () -> Unit) {
    HorizontalDivider()
    val tools: @Composable () -> Unit = { TextButton(openTools, modifier = Modifier.testTag("training-tools-entry")) { Text("Adapter ou signaler…") } }
    // Les deux portes passent l'une sous l'autre quand elles ne tiennent plus côte à côte (texte agrandi).
    if (scene.focus is Focus.Closed) tools()
    else ActionPair(Modifier.fillMaxWidth(), start = tools, end = {
        TextButton(finish, enabled = !busy, modifier = Modifier.testTag("training-finish")) {
            Text(scene.actions.finish.entryFr())
        }
    })
}

/**
 * Outils de séance, rangés par intention (recette 0.46 : « commandes secondaires au même niveau »).
 * Chaque bouton reste soumis au réducteur ; rien n'est retiré, seulement hiérarchisé.
 */
@Composable
private fun SessionTools(scene: LiveScene, tools: TrainingTools, busy: Boolean, send: (TrainingCommand) -> Unit, close: () -> Unit, finish: () -> Unit) {
    var timeline by rememberSaveable { mutableStateOf(false) }
    var confirmRestart by rememberSaveable(scene.sessionId) { mutableStateOf(false) }
    Text("Outils de séance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
    val adapt = listOfNotNull(
        tools.adapt?.let { a -> Triple("Adapter la séance", "training-adapt") { close(); a() } },
        tools.adaptEdit?.takeIf { scene.actions.canAdd }?.let { e -> Triple("Ajouter un exercice", "training-add") { close(); e(com.programmesport.PlanEditKind.ADD, null) } },
        tools.adaptEdit?.takeIf { scene.actions.canReorder }?.let { e -> Triple("Changer l'ordre", "training-reorder") { close(); e(com.programmesport.PlanEditKind.REORDER, null) } },
        if (scene.actions.undoEdit) Triple("Annuler la dernière adaptation", "training-undo-edit") { send(TrainingCommand.UndoEdit) } else null,
    )
    if (adapt.isNotEmpty()) ToolGroup("Adapter") {
        adapt.forEach { (label, tag, action) -> ToolRow(label, tag, !busy, action) }
    }
    val note = listOfNotNull(
        tools.pain?.let { p -> Triple("Signaler une douleur", "training-pain") { close(); p() } },
        tools.route?.let { r -> Triple("Parcours de la sortie", "training-route") { close(); r() } },
        tools.timeline?.let { Triple(if (timeline) "Masquer la chronologie" else "Chronologie de la séance", "training-timeline-toggle") { timeline = !timeline } },
    )
    if (note.isNotEmpty() || tools.more != null) ToolGroup("Signaler et consulter") {
        note.forEach { (label, tag, action) -> ToolRow(label, tag, true, action) }
        if (timeline) tools.timeline?.invoke()?.let { events ->
            Column(Modifier.padding(horizontal = 12.dp).testTag("training-timeline"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                events.forEach { e -> Text("${e.timeFr} · ${e.textFr}", style = MaterialTheme.typography.bodySmall) }
            }
        }
        tools.more?.invoke()
    }
    ToolGroup("Fin de séance") {
        if (scene.actions.resetSession && !confirmRestart) ToolRow("Recommencer depuis le départ", "training-restart", !busy) { confirmRestart = true }
        if (confirmRestart) InlineConfirm("Tous les résultats de cette séance seront retirés des calculs. La séance repart en pause au début ; la correction reste dans le journal.",
            "Recommencer", busy, "training-restart-confirm", { confirmRestart = false }) {
            send(TrainingCommand.Act(ActionKind.RESET_SESSION)); confirmRestart = false
        }
        if (scene.focus !is Focus.Closed) ToolRow(scene.actions.finish.entryFr(),
            "training-finish-tool", !busy, finish)
    }
}

@Composable
private fun ToolGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title.uppercase(java.util.Locale.FRENCH), style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp), content = content)
        }
    }
}

@Composable
private fun ToolRow(label: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick, enabled = enabled, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().testTag(tag),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
    }
}

/** L'action principale du moment ; le parent la fixe ou la rend défilable selon la place disponible. */
@Composable
private fun BottomAction(scene: LiveScene, draft: SetDraft?, phraseEntry: State<String>, confirmFinish: Boolean, busy: Boolean, setConfirm: (Boolean) -> Unit,
    send: (TrainingCommand) -> Unit, newId: () -> String, now: () -> Long) {
    val latestDraft by rememberUpdatedState(draft)
    val latestScene by rememberUpdatedState(scene)
    val latestBusy by rememberUpdatedState(busy)
    val gestureCurrent = trainingGestureCurrent()
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val attached = remember(scene.sessionId) { booleanArrayOf(true) }
    DisposableEffect(attached) { onDispose { attached[0] = false } }
    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = Spacing.pageMargin, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (confirmFinish) {
                val f = scene.actions.finish
                Text(f.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(f.bodyFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("training-finish-body"))
                // Texte agrandi : deux boutons pleine largeur, l'un sous l'autre (plus de mots coupés en syllabes).
                if (largeText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ setConfirm(false) }, Modifier.fillMaxWidth()) { Text("Continuer") }
                    LiveButton({ setConfirm(false); send(TrainingCommand.Act(f.kind)) }, busy, Modifier.fillMaxWidth().testTag("training-finish-confirm")) { Text(f.actionFr) }
                } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ setConfirm(false) }, Modifier.weight(1f)) { Text("Continuer") }
                    LiveButton({ setConfirm(false); send(TrainingCommand.Act(f.kind)) }, busy, Modifier.weight(1f).testTag("training-finish-confirm")) { Text(f.actionFr) }
                }
                return@Column
            }
            when (val f = scene.focus) {
                is Focus.Work -> {
                    val d = draft ?: f.draft
                    val pendingPhrase = phraseEntry.value.isNotBlank()
                    val blocked = f.restrictionFr != null || d.blockerFr != null || pendingPhrase
                    if (pendingPhrase) Text("Reporte ou efface ta saisie rapide avant de valider.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("training-phrase-pending"))
                    LiveButton({ if (attached[0] && !latestBusy && gestureCurrent() && latestDraft == draft && latestScene == scene &&
                        phraseEntry.value.isBlank() && (source == null || sourceCurrent(source))) {
                        d.build(newId(), now())?.let { send(TrainingCommand.Validate(it)) }
                    } }, busy, enabled = !blocked,
                        modifier = Modifier.fillMaxWidth().testTag("training-validate")) {
                        Text("Valider · ${d.summaryFr}", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                is Focus.Rest, is Focus.Transition -> {
                    val next = (f as? Focus.Rest)?.next ?: (f as? Focus.Transition)?.next
                    if (scene.actions.ready) LiveButton({ send(TrainingCommand.Act(ActionKind.READY)) }, busy,
                        modifier = Modifier.fillMaxWidth().testTag("training-ready")) {
                        Text(when {
                            next == null -> "Je suis prêt"
                            next.sameStep -> "Je suis prêt · série ${next.ordinal}"
                            else -> "Commencer · ${next.step.nameFr}"
                        }, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                is Focus.Paused -> if (scene.actions.resume) LiveButton({ send(TrainingCommand.Act(ActionKind.RESUME)) }, busy,
                    modifier = Modifier.fillMaxWidth().testTag("training-resume")) { Text("Reprendre") }
                is Focus.AllDone -> LiveButton({ setConfirm(true) }, busy,
                    modifier = Modifier.fillMaxWidth().testTag("training-all-done-finish")) {
                    Text(scene.actions.finish.entryFr())
                }
                is Focus.Closed -> Unit
            }
        }
    }
}

/**
 * Le geste principal de la séance : plein, dans l'accent braise, 60 dp. Pendant l'écriture d'une action il ne grise plus
 * (l'ancien bouton clignotait en gris à chaque série) : il garde sa couleur, ignore un second appui et montre une
 * petite roue ; TalkBack entend « enregistrement en cours ».
 */
@Composable
internal fun LiveButton(onClick: () -> Unit, busy: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) {
    val u = universe(Universe.TRAINING)
    Button({ if (!busy) onClick() }, modifier.heightIn(min = 60.dp).semantics { if (busy) stateDescription = "enregistrement en cours" },
        enabled = enabled, shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(containerColor = u.accent, contentColor = u.onAccent)) {
        content()
        if (busy) {
            Spacer(Modifier.width(10.dp))
            CircularProgressIndicator(Modifier.size(16.dp), color = u.onAccent, strokeWidth = 2.dp)
        }
    }
}

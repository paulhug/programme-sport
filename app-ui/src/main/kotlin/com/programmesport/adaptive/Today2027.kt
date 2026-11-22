@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.*
import com.programmesport.anatomy.AnatomyAtlas2027
import com.programmesport.anatomy.AnatomyDetail
import com.programmesport.anatomy.AnatomyLayerMode
import com.programmesport.anatomy.AnatomyRenderer2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.BodyView
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.Highlight
import com.programmesport.editorial.EditorialCorpus
import com.programmesport.editorial.EditorialEntry
import com.programmesport.editorial.QuoteSheet
import com.programmesport.experience.discovery.FirstUseFacts
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.discovery.FirstUseScreen
import com.programmesport.experience.today.*
import com.programmesport.experience.ambition.AmbitionPathFeedScene
import com.programmesport.experience.training.LivePresence
import com.programmesport.experience.training.NextAfterSessionBinding
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Aujourd'hui 2027 : l'écran dessine la scène composée par `experience-2027` (TodayComposer) et
 * transmet chaque geste au réducteur pur (TodayReducer). Aucune règle produit ne vit ici : seulement
 * le chargement des données, le dessin, et l'exécution des effets (navigation, vibration, annonce).
 *
 * Capacités conservées de l'écran précédent : séance du jour et son raisonnement, aperçu complet,
 * autre sport, douleur / restriction, sans matériel, repos (réversible), semaine, dernière activité,
 * cap, univers Entraînement et Santé, signaux santé sous FLAG_SECURE, Assistant, personnalisation.
 */
@Composable
internal fun Today2027(
    vm: AppModel,
    state: Snapshot,
    busy: Boolean,
    preview: (Plan) -> Unit,
    add: () -> Unit,
    pain: () -> Unit,
    navigate: (String) -> Unit,
    openAssistantPrompt: (String) -> Unit,
    openHealthMetric: (String) -> Unit,
    /** Geste du jour → fiche d'exercice ; objectif du cap → sa trajectoire (null : la trajectoire entière). */
    openExercise: (String) -> Unit = {},
    openGoal: (String?) -> Unit = { navigate("coach") },
    /** La séance ouverte reprend le premier plan (barre de reprise). */
    resumeLive: () -> Unit = {},
    onSessionSwitchAction: (com.programmesport.experience.training.OnDemandAction2027) -> Unit = {},
    pathFeed: AmbitionPathFeedScene = AmbitionPathFeedScene(),
    onReviewPath: ((String) -> Unit)? = null,
    proactive: (@Composable () -> Unit)? = null,
) {
    val batterySnapshot by vm.sportState.collectAsState()
    val batteryLine = computed(batterySnapshot?.revision, System.currentTimeMillis() / 60_000) {
        val current = batterySnapshot
        com.programmesport.experience.programs.Batteries.todayLineFr(current?.batteries.orEmpty().mapNotNull { b ->
            current?.let { com.programmesport.experience.programs.BatteryJournalBinding.read(vm.pack, it, b.id, System.currentTimeMillis()) }
        })
    }.value
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val hapticsEnabled = LocalSportHaptics.current
    val motion = rememberForegroundMotion()
    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val foreground = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    val civilClock = rememberCivilClock(state.settings)
    val zone = civilClock.zone

    var declined by rememberSaveable {
        mutableStateOf(DayChoice.declined(state.decisions, state.activities, civilClock.now, zone))
    }
    var withoutEquipment by rememberSaveable { mutableStateOf(false) }
    var demandGear by remember { mutableStateOf(false) }
    var sessionChangeOpen by rememberSaveable { mutableStateOf(false) }
    var retryCalculation by remember { mutableIntStateOf(0) }
    val tick = civilClock.now
    val persistedRest = remember(state.decisions, state.activities, civilClock.day, zone, civilClock.refresh, tick / 60_000) {
        DayChoice.declined(state.decisions, state.activities, tick, zone)
    }
    LaunchedEffect(persistedRest) { declined = persistedRest }
    val calculation = computed(state.entries, declined, withoutEquipment, tick / 60000, zone, civilClock.refresh, retryCalculation) {
        val input = state.input(vm.pack).let { input -> input.copy(declined = declined,
            settings = input.settings.copy(timeZoneId = zone.id)) }
        val trajectory = Coach.build(vm.pack, input, state.tests, tick, withoutEquipment)
        vm.noteProposal(trajectory, input, state.tests, tick)
        Engine(vm.pack, Clock.fixed(Instant.ofEpochMilli(tick), zone)).recommend(input) to trajectory
    }
    val today = civilClock.day

    // Bibliothèque éditoriale et atlas : chargés une fois, hors fil principal.
    var editorial by remember(today) { mutableStateOf<TodayEditorial?>(null) }
    val editorialEpoch by vm.dataEpoch.collectAsState()
    LaunchedEffect(today, vm.repo, editorialEpoch) {
        try {
            // Une référence retirée du corpus reste dans l'historique : la page du jour concerné le dit, sans message répété.
            editorial = TodayEditorial.load(context, vm.repo, today)
        }
        catch (c: CancellationException) { throw c }
        catch (e: Exception) { vm.message.value = "Historique éditorial non chargé ; données conservées." }
    }
    val anatomy by produceState<TodayAnatomy?>(null) {
        withContext(Dispatchers.Main.immediate) {
            value = withContext(Dispatchers.Default) { runCatching { TodayAnatomy.shared }.getOrNull() }
        }
    }
    var favorites by remember(editorial) { mutableStateOf(editorial?.store?.favoriteIds ?: emptySet()) }

    var retrySignals by remember { mutableIntStateOf(0) }
    val signalRead = rememberTodayHealthSignalRead(civilClock, retrySignals)
    val signals = when {
        signalRead.error != null -> SignalsInput.Failed
        signalRead.value == null -> SignalsInput.Loading
        else -> SignalsInput.Ready(signalRead.value.map { ObservedSignal(it.key, it.label, it.value, it.at, it.source) })
    }

    val names = remember(vm.pack) { vm.pack.exercises.associate { it.id to it.fr } }
    val activities = remember(state.activities, zone) {
        state.activities.filter { ActivityFacts.isObserved(it) }.mapNotNull { a ->
            val outcome = ActivityOutcome.of(a.state.name) ?: return@mapNotNull null
            DayActivity(a.id, ActivityCivilTime.day(a, zone), sportName(a.sport), a.duration, activityNeedsReview(a), a.sport, outcome, a.corrected)
        }
    }
    val sessions = calculation.value?.second?.sessions.orEmpty()
    val trajectory = when {
        calculation.error != null -> Trajectory.Failed(calculation.error!!)
        calculation.value == null -> Trajectory.Computing
        else -> Trajectory.Ready(
            sessions.map { PlannedSession(it.plan, it.estimatedMinutes, it.intensity, it.priority.label.lowercase(Locale.FRENCH), it.goals.map { g -> g.name },
                com.programmesport.experience.engines.CoachDecisions.stability(it.stability)) },
            calculation.value?.first?.message,
        )
    }
    // Geste du jour : repères des exercices de la prochaine séance (guide complet, sinon fiche essentielle), lus hors du fil principal.
    val firstPlan = sessions.firstOrNull()?.plan
    val gestureExercises = firstPlan?.steps?.map { it.exercise }?.distinct().orEmpty()
    val gestureFacts by produceState(emptyMap<String, GestureFacts>(), gestureExercises) {
        withContext(Dispatchers.Main.immediate) {
            value = withContext(Dispatchers.Default) { gestureExercises.mapNotNull { id -> todayGestureFacts(id)?.let { id to it } }.toMap() }
        }
    }
    val exercisesById = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
    val live = state.live?.let { s -> LivePresence.badge(s, exercisesById, tick, zone) }?.let { LiveNote(it.titleFr, it.nowFr) }
    // D-14 — la carte « Faite » : la séance du jour close, et la MÊME phrase que celle du bilan.
    // Source unique : `NextAfterSessionBinding` — aucune deuxième rédaction de l'explication.
    val selfHost = rememberSelfHost(vm, state)
    val doneSession by produceState<DoneSessionCard?>(null, selfHost, state.sessions, tick) {
        withContext(Dispatchers.Main.immediate) {
            value = withContext(Dispatchers.Default) {
                val day = Instant.ofEpochMilli(tick).atZone(zone).toLocalDate()
                state.sessions
                    .filter { it.finished != null }
                    .filter { Instant.ofEpochMilli(it.finished!!).atZone(zone).toLocalDate() == day }
                    .maxByOrNull { it.finished!! }
                    ?.let { closed ->
                        val next = NextAfterSessionBinding.of(selfHost.world, closed, { id -> names[id] ?: id }, zone, tick)
                        DoneSessionCard(closed.id, com.programmesport.SessionTitlePresentation.title(closed.plan.name), next.changeFr, next.change)
                    }
            }
        }
    }
    // Same effective goals as the existing planner: paused/archived parents are not active caps,
    // and inherited deadlines retain their adopted program semantics.
    val activeGoals = remember(state.goalPrograms, state.goals) {
        GoalPrograms.trainingGoals(state.goalPrograms, state.goals).filter(Coach::active)
    }
    val inputs = TodayInputs(
        now = Instant.ofEpochMilli(tick).atZone(zone), trajectory = trajectory, declined = declined, withoutEquipment = withoutEquipment,
        activities = activities, signals = signals, daily = editorial?.daily, weekTitle = editorial?.weekTitle,
        pastPhrases = editorial?.past.orEmpty(), retiredPhraseDays = editorial?.retiredDays.orEmpty(), activeGoalsFr = activeGoals.map { it.name },
        sections = state.settings.homeSections.toSet(), exerciseNames = names, pastDays = 2,
        goals = activeGoals.map { g -> TodayGoal(g.id, g.name, g.deadline?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() },
            state.goalPrograms.firstOrNull { it.id == g.programId }?.title) },
        live = live,
        doneSession = doneSession,
    )
    val composer = remember(anatomy, gestureFacts) { TodayComposer(anatomy?.catalog, GestureSource { gestureFacts[it] }) }
    val scene = remember(inputs, composer) { composer.compose(inputs) }


    val pagerState = rememberPagerState(initialPage = scene.todayPage) { scene.pages.size }
    val savedKey = "today-v1-$today"
    val checkpointState = rememberSaveable(savedKey, stateSaver = ClaudeTodayCheckpoint.saver(savedKey)) {
        mutableStateOf(ClaudeTodayCheckpoint.of(savedKey, scene, TodayUi.initial(scene)))
    }
    // API 35 can restore a null into this non-null state. Rebuild the checkpoint from the scene;
    // never invent a session, and never crash on the missing value.
    val checkpoint = (checkpointState as MutableState<ClaudeTodayCheckpoint?>).value
        ?: ClaudeTodayCheckpoint.of(savedKey, scene, TodayUi.initial(scene)).also { checkpointState.value = it }
    val ui = checkpoint.resolve(scene)
    val sheet = ui.sheet?.let { editorial?.corpus?.get(it) }
    val quickMenu = ui.quickActions

    @Suppress("DEPRECATION") // announceForAccessibility : annonce ponctuelle d'un changement de jour ou d'élément sous le doigt.
    fun perform(effect: TodayEffect) {
        when (effect) {
            is TodayEffect.Haptic -> if (foreground && hapticsEnabled) haptic.performHapticFeedback(
                if (effect.kind == HapticKind.LONG_PRESS || effect.kind == HapticKind.CONFIRM) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
            is TodayEffect.Announce -> if (foreground) view.announceForAccessibility(effect.textFr)
            is TodayEffect.OpenPlan -> sessions.firstOrNull { it.plan.id == effect.planId }?.let { preview(it.plan) }
            is TodayEffect.OpenQuote -> Unit // UI checkpoint already holds the ID; no effect replay on restore
            is TodayEffect.ToggleFavorite -> editorial?.store?.let { store ->
                val on = effect.entryId !in favorites
                scope.launch {
                    try {
                        val updated = editorial?.binding?.favorite(effect.entryId, on, today.toString()) ?: return@launch
                        editorial = editorial?.copy(store = updated)
                        favorites = updated.favoriteIds
                    } catch (c: CancellationException) { throw c }
                    catch (e: Exception) { vm.message.value = "Favori non enregistré ; réessaie." }
                }
            }
            is TodayEffect.OpenActivity -> navigate("progress")
            is TodayEffect.OpenMetric -> openHealthMetric(effect.key)
            is TodayEffect.Navigate -> navigate(effect.target)
            is TodayEffect.Modal -> when (effect.kind) { "activity" -> add(); "pain" -> pain(); else -> navigate("tests") }
            TodayEffect.ToggleRest -> vm.declineToday(!declined)
            TodayEffect.ToggleEquipment -> withoutEquipment = !withoutEquipment
            TodayEffect.RetryCalculation -> retryCalculation++
            TodayEffect.RetrySignals -> retrySignals++
            is TodayEffect.AskAssistant -> openAssistantPrompt(effect.promptFr)
            TodayEffect.Personalize -> Unit
            is TodayEffect.OpenExercise -> openExercise(effect.id)
            is TodayEffect.OpenGoal -> openGoal(effect.id)
            TodayEffect.ResumeLive -> resumeLive()
        }
    }
    fun dispatch(event: TodayEvent) {
        val (next, effects) = TodayReducer.reduce(scene, ui, event)
        checkpointState.value = ClaudeTodayCheckpoint.of(savedKey, scene, next)
        effects.forEach(::perform)
    }
    val selectPage = bindClaudeTodayPager(pagerState, scene, checkpoint, motion) { dispatch(TodayEvent.SettlePage(it)) }

    Page("") {
        Column(Modifier.fillMaxWidth().testTag("today-2027").semantics { contentDescription = scene.contentDescriptionFr },
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            TodayHeader(scene.header) { dispatch(TodayEvent.TapWeekTitle) }
            // Peau 2026-11 : la séance du jour d'abord, puis les tuiles (semaine, corps, objectif), le reste ensuite.
            val (firstHint, closeFirstHint) = rememberFirstUseHint(
                FirstUseScreen.TODAY,
                FirstUseFacts(
                    activitiesRecorded = state.activities.count { ActivityFacts.isCompleted(it) },
                    liveSession = state.live != null || state.liveBenchmark != null,
                    firstSessionIsCalibration = firstPlan?.calibration == true,
                ),
            )
            FirstUseHint2027(firstHint, closeFirstHint)
            DayTabs(scene.pages, pagerState.currentPage, selectPage)
            HorizontalPager(pagerState, Modifier.fillMaxWidth().testTag("today-days"), pageSpacing = 24.dp, verticalAlignment = Alignment.Top) { index ->
                when (val page = scene.pages[index]) {
                    is DayPage.Today -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        batteryLine?.let { Text(it, Modifier.testTag("today-battery-line"), style = MaterialTheme.typography.bodyMedium) }
                        // V1.1 : le programme en cours, en une ligne par objectif avec le repère à jour.
                        val programCardReading = computed(state.entries, civilClock.day, civilClock.zone.id, civilClock.refresh, vm.pack) {
                            val input = state.input(vm.pack)
                            state.goals.asSequence()
                                .filter { com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(it) && Coach.active(it) }
                                .mapNotNull { goal ->
                                    try { com.programmesport.programme.CanonicalProgramContext.resolve(goal, state.goalPrograms,
                                        civilClock.now, civilClock.zone, vm.pack.exercises) }
                                    catch (_: IllegalArgumentException) { null }
                                }
                                .firstOrNull { it.trainingEnabled }?.let { canonical ->
                                    val references = com.programmesport.programme.ProgramReferences.read(canonical.sheet, input, state.tests,
                                        civilClock.now, state.observations)
                                    // Every axis keeps its line; an axis without a measured reference still says what it aims at.
                                    canonical.sheet.goals.map { goal ->
                                        references.firstOrNull { it.goal == goal }?.let(com.programmesport.programme.ProgramReferences::lineFr)
                                            ?: com.programmesport.programme.ProgramSheet.lineFr(goal)
                                    }
                                }.orEmpty()
                        }
                        val programCard = programCardReading.value.orEmpty()
                        if (programCard.isNotEmpty()) HomeFold("program", "Ton programme", programCard.first()) {
                            Card(onClick = { navigate("programs") }, shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth().testTag("today-program")) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    programCard.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                                }
                            }
                        }
                        TodayPageContent(page, scene.actions, ui, favorites, anatomy, busy, motion, live, resumeLive, ::dispatch) {
                        demandGear = withoutEquipment
                        sessionChangeOpen = true
                        }
                    }
                    is DayPage.Past -> PastPageContent(page, favorites, ::dispatch)
                    is DayPage.Next -> NextPageContent(page, ::dispatch)
                }
            }
            scene.rhythm?.let { HomeFold("cockpit", "Ta semaine") { WeekCockpit(it, motion) { dispatch(TodayEvent.OpenProgress) } } }
            // Voiture du futur (26/10) : l'accueil s'ouvre sur le corps, allumé par les séries réelles des 7 derniers jours.
            HomeFold("body", "Ton corps cette semaine") { LivingBody2027(state.sessions, tick, motion) }
            scene.cap?.let { cap -> HomeFold("cap", "Le cap", cap.goals.firstOrNull()?.let { shortTitleFr(it.nameFr) }) { CapModule(cap, ::dispatch) } }
            // P2 : ce qui mérite ton attention ce matin, composé par le moteur (ou une seule ligne calme).
            MorningBrief2027(motion)
            proactive?.invoke()
            if (onReviewPath != null && pathFeed.hasVisibleBriefContent)
                AmbitionPathDay2027(pathFeed, onReviewPath)
            WeekReviewEntry()
            // Bas de page 2027 (recette 0.46 : « trop plat, parfois vide ») : quatre modules utiles, chacun sa forme.
            scene.rhythm?.let { HomeFold("rhythm", "Ton rythme") { WeekModule(it, ui.rhythmFocus, motion, ::dispatch) } }
            scene.gesture?.let { HomeFold("gesture", "Geste du jour") { GestureCard(it, { id -> ExerciseSketchPreview(id, Modifier.fillMaxSize().padding(6.dp)) }, ::dispatch) } }
            HomeFold("signals", "Signaux santé") { SignalsBlock(scene.signals, ::dispatch) }
        }
        HomePersonalization(vm, state)
    }

    // « Mes phrases » : historique, favoris, recherche ; ouvert depuis la fiche d'une phrase.
    var libraryOpen by rememberSaveable(savedKey) { mutableStateOf(false) }
    sheet?.let { entry ->
        QuoteSheetDialog(entry, editorial, entry.id in favorites, onFavorite = { perform(TodayEffect.ToggleFavorite(entry.id)); perform(TodayEffect.Haptic(HapticKind.CONFIRM)) },
            openLibrary = { dispatch(TodayEvent.DismissSheet); libraryOpen = true }) {
            dispatch(TodayEvent.DismissSheet)
        }
    }
    if (libraryOpen) editorial?.let { e ->
        EditorialLibraryDialog(e, favorites, toggleFavorite = { id -> perform(TodayEffect.ToggleFavorite(id)) }) { libraryOpen = false }
    }
    if (sessionChangeOpen) ModalBottomSheet(onDismissRequest = {
        vm.sessionSwitchRetention.clear()
        sessionChangeOpen = false
    }) {
        SessionSwitchSheetContent(
            navigate = onSessionSwitchAction, openOutdoor = { navigate("routes") }, openExercise = openExercise,
            plannedFr = when (val hero = (scene.pages.getOrNull(scene.todayPage) as? DayPage.Today)?.hero) {
                is Hero.Session -> hero.nameFr
                is Hero.Rest -> hero.next?.nameFr
                else -> null
            },
            pack = vm.pack,
            // Une séance explicitement demandée n'est pas bloquée par « Pas aujourd'hui ».
            facts = onDemandFacts(state, declinedToday = false),
            bodyweightOnly = withoutEquipment,
            onEquipmentChoice = { demandGear = it },
            resting = declined,
            onRestToday = { vm.declineToday(it) },
            onClose = { vm.sessionSwitchRetention.clear(); sessionChangeOpen = false },
            retention = vm.sessionSwitchRetention,
            sourceEpoch = editorialEpoch,
            onStart = { session, view, done ->
                val openingRevision = vm.sessionSwitchRetention.revision
                val openingEpoch = editorialEpoch
                vm.startOnDemand(
                    session, vm.pack, onDemandFacts(state, declinedToday = false), view, view.consultation.proposal.request.bodyweightOnly,
                    expectedDataEpoch = editorialEpoch,
                    onError = { done(false, it) },
                    onSaved = {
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
    if (quickMenu) ModalBottomSheet(onDismissRequest = { dispatch(TodayEvent.DismissQuickActions) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.pageMargin).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(DayActions.SETTINGS_FR, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }.padding(bottom = 4.dp))
            scene.actions.filter { it.id != QuickAction.Id.PERSONALIZE }.forEach { action ->
                ListRow("", action.labelFr, null, Modifier.testTag("today-quick-${action.id.name.lowercase()}"), icon = when (action.id) {
                    QuickAction.Id.OTHER_SPORT -> SportIcons.Routes
                    QuickAction.Id.PAIN -> SportIcons.Body
                    QuickAction.Id.EQUIPMENT -> SportIcons.Settings
                    QuickAction.Id.REST -> SportIcons.Pause
                    else -> SportIcons.Assistant
                }) { dispatch(TodayEvent.Quick(action.id)) }
            }
        }
    }
}

// ------------------------------------------------------------------------------- chargements

/** Durable metadata and immutable read snapshot. Selection policy and corpus remain Claude's. */
internal data class TodayEditorial(
    val corpus: EditorialCorpus,
    val store: ClaudeEditorialSnapshot,
    val binding: ClaudeEditorialBinding,
    val daily: EditorialEntry?,
    val weekTitle: EditorialEntry?,
    val past: Map<LocalDate, EditorialEntry>,
    val missing: List<EditorialReference.Missing>,
) {
    val retiredDays: Set<LocalDate> get() = missing.filter { it.shown.slot == EditorialSlot.DAILY }.mapTo(mutableSetOf()) { LocalDate.parse(it.shown.day) }

    companion object {
        suspend fun load(context: android.content.Context, repository: Repository, today: LocalDate): TodayEditorial {
            EditorialInterimMigration.migrate(context, repository)
            return withContext(Dispatchers.Default) {
                val corpus = EditorialCorpus.default
                val binding = ClaudeEditorialBinding(JournalEditorialPersonalStore(repository), corpus)
                val daily = binding.select(today, EditorialSlot.DAILY)
                val week = binding.select(today, EditorialSlot.WEEK_TITLE)
                val refs = binding.references()
                val past = refs.filterIsInstance<EditorialReference.Present>()
                    .filter { it.shown.slot == EditorialSlot.DAILY && it.shown.day < today.toString() }
                    .associate { LocalDate.parse(it.shown.day) to it.entry }
                TodayEditorial(corpus, binding.snapshot(), binding,
                    (daily as? EditorialReference.Present)?.entry, (week as? EditorialReference.Present)?.entry,
                    past, refs.filterIsInstance<EditorialReference.Missing>())
            }
        }
    }
}

/** Atlas 2027 et catalogue anatomique, partagés par le processus (chargement unique). */
internal class TodayAnatomy private constructor(val catalog: ExerciseAnatomyCatalog, val renderer: AnatomyRenderer2027) {
    companion object {
        val shared: TodayAnatomy by lazy {
            val a = AnatomyV2.default
            TodayAnatomy(a.exercises, AnatomyRenderer2027(a.taxonomy, AnatomyAtlas2027.load(a.taxonomy)))
        }
    }
}

// ------------------------------------------------------------------------------- en-tête et jours

@Composable
private fun TodayHeader(header: Header, openWeekTitle: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Overline("${header.dateFr} · ${header.weekFr}")
        header.weekTitle?.let { title ->
            val box = Modifier.clip(RoundedCornerShape(8.dp)).combinedClickable(onClickLabel = "Voir la fiche du titre", onClick = openWeekTitle)
                .testTag("today-week-title").padding(vertical = 2.dp)
            // Le titre de la semaine est une citation : sa source est dite dessous, sinon la phrase se lit comme adressée
            // à la personne (revue des états vides, 30/10). Toujours sur deux lignes : côte à côte, le titre se coupait.
            Column(box, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title.textFr, style = MaterialTheme.typography.titleLarge)
                Text(title.attributionFr,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DayTabs(pages: List<DayPage>, current: Int, select: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        pages.forEachIndexed { i, page ->
            val active = i == current
            Column(Modifier.clip(RoundedCornerShape(8.dp)).combinedClickable(onClickLabel = "Aller à ${page.titleFr}") { select(i) }
                .testTag("today-day-$i").padding(top = 4.dp), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(page.titleFr, style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Box(Modifier.height(2.dp).width(28.dp).background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(1.dp)))
            }
        }
    }
}

@Composable
private fun EpigraphView(epigraph: Epigraph, favorite: Boolean, dispatch: (TodayEvent) -> Unit) {
    // Recette 18/11 : la phrase du jour accompagne, elle ne domine plus l'Accueil.
    val size = when (epigraph.size) { EpigraphSize.LARGE -> 19.sp; EpigraphSize.MEDIUM -> 17.sp; EpigraphSize.SMALL -> 16.sp }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .combinedClickable(onClickLabel = "Voir la fiche de la phrase", onLongClickLabel = if (favorite) "Retirer des favoris" else "Ajouter aux favoris",
            onLongClick = { dispatch(TodayEvent.LongPressEpigraph) }) { dispatch(TodayEvent.TapEpigraph) }
        .testTag("today-epigraph").semantics { contentDescription = "Phrase du jour : ${epigraph.line.textFr}, ${epigraph.line.attributionFr}" + if (favorite) ", favori" else "" },
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("« ${epigraph.line.textFr} »", style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic,
            fontSize = size, lineHeight = size * 1.2f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("— ${epigraph.line.attributionFr}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
            if (favorite) Text("★", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TodayPageContent(page: DayPage.Today, actions: List<QuickAction>, ui: TodayUi, favorites: Set<String>, anatomy: TodayAnatomy?,
    busy: Boolean, motion: Boolean, live: LiveNote?, resumeLive: () -> Unit,
    dispatch: (TodayEvent) -> Unit, openSessionChange: () -> Unit) {
    val planned = when (val hero = page.hero) {
        is Hero.Session -> hero.nameFr
        is Hero.Rest -> hero.next?.nameFr
        else -> null
    }
    val entry = DayActions.available(planned, live != null, page.hero is Hero.Computing)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        page.epigraph?.let { HomeFold("epigraph", "Phrase du jour", it.line.textFr) { EpigraphView(it, it.line.entryId in favorites, dispatch) } }
        if (live != null) SignatureSurface(SignatureTone.CALM) {
            Overline("Séance en cours")
            Text(com.programmesport.SessionTitlePresentation.title(live.nameFr), style = MaterialTheme.typography.headlineSmall)
            Text(live.nowFr, style = MaterialTheme.typography.bodyMedium)
            Button(resumeLive, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("today-open-session")) {
                Text(DayActions.RESUME_FR)
            }
        } else HeroObject(page.hero, ui, anatomy, busy, motion, dispatch)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entry?.let {
                FilledTonalButton(openSessionChange, Modifier.heightIn(min = 48.dp).testTag("today-change-session")) {
                    Icon(SportIcons.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(it.labelFr)
                }
            }
            TextButton({ dispatch(TodayEvent.LongPressHero) },
                Modifier.heightIn(min = 48.dp).testTag("today-day-settings")) { Text(DayActions.SETTINGS_FR) }
            actions.filter { it.active && it.id in setOf(QuickAction.Id.EQUIPMENT, QuickAction.Id.REST) }.forEach { action ->
                FilterChip(selected = true, onClick = { dispatch(TodayEvent.Quick(action.id)) }, label = { Text(action.labelFr) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("today-chip-${action.id.name.lowercase()}"))
            }
        }
        if (page.doneToday.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline("Déjà fait aujourd'hui")
            page.doneToday.forEach { ActivityRow(it) { dispatch(TodayEvent.OpenActivity(it.id)) } }
        }
        page.doneSession?.let { DoneSessionCard2027(it) }
    }
}

/**
 * La carte « Faite » (D-14) : la séance du jour close et la phrase qui dit ce qu'elle change.
 * La phrase est celle du bilan, mot pour mot : la source unique est `NextAfterSessionBinding`.
 */
@Composable
private fun DoneSessionCard2027(card: DoneSessionCard) {
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("today-done-session")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Overline("Faite")
            Text(card.titleFr, style = MaterialTheme.typography.titleMedium)
            Text(card.changeFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("today-done-session-change"))
        }
    }
}

@Composable
private fun PastPageContent(page: DayPage.Past, favorites: Set<String>, dispatch: (TodayEvent) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(page.titleFr, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
        Text(page.summaryFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        page.activities.forEach { ActivityRow(it) { dispatch(TodayEvent.OpenActivity(it.id)) } }
        page.epigraph?.let { Overline("Phrase de ce jour-là"); EpigraphView(it, it.line.entryId in favorites, dispatch) }
            ?: Text(if (page.phraseRetired) "La phrase montrée ce jour-là a depuis été retirée de la bibliothèque." else "Aucune phrase n'a été montrée ce jour-là.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NextPageContent(page: DayPage.Next, dispatch: (TodayEvent) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(page.titleFr, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
        Text(page.noteFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        page.sessions.forEach { teaser -> TeaserCard(teaser) { dispatch(TodayEvent.OpenTeaser(teaser.planId)) } }
    }
}

@Composable
private fun ActivityRow(line: ActivityLine, open: () -> Unit) {
    Surface(onClick = open, color = Color.Transparent, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(line.sportFr, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text(line.detailFr, style = MaterialTheme.typography.labelMedium,
                color = if (line.needsReview) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TeaserCard(teaser: SessionTeaser, open: () -> Unit) {
    Card(onClick = open, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().testTag("today-teaser-${teaser.rank}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${teaser.rank}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(teaser.nameFr, style = MaterialTheme.typography.titleMedium)
                Text("${teaser.durationFr} · ${teaser.intensityFr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Chantier F — la justification du Coach, mot pour mot.
                teaser.whyFr.firstOrNull()?.let { why ->
                    Text(why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("today-teaser-why-${teaser.rank}"))
                }
            }
            Icon(SportIcons.ChevronForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ------------------------------------------------------------------------------- objet principal

@Composable
private fun HeroObject(hero: Hero, ui: TodayUi, anatomy: TodayAnatomy?, busy: Boolean, motion: Boolean, dispatch: (TodayEvent) -> Unit) {
    val d = dawn()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) TodayMotion.pressScale(!motion) else 1f, if (motion) tween(140) else snap(), label = "hero-press")
    val label = when (hero) { is Hero.Session -> "${hero.overlineFr} : ${hero.nameFr}, ${hero.durationFr}"; is Hero.Rest -> hero.titleFr; is Hero.Start -> hero.titleFr
        is Hero.Empty -> hero.messageFr; is Hero.Computing -> hero.messageFr; is Hero.Failure -> hero.messageFr }
    Surface(shape = RoundedCornerShape(30.dp), color = Color.Transparent, contentColor = d.ink, shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(interactionSource = interaction, indication = LocalIndication.current, onClickLabel = "Ouvrir",
                onLongClickLabel = "Actions rapides", onLongClick = { dispatch(TodayEvent.LongPressHero) }) { dispatch(TodayEvent.TapHero) }
            .semantics { contentDescription = label }.testTag("today-hero")) {
        Box(Modifier.background(Brush.linearGradient(d.colors))) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (hero) {
                    is Hero.Session -> SessionHeroContent(hero, ui, anatomy, d, busy, motion, dispatch)
                    is Hero.Rest -> {
                        Text("Aujourd'hui", style = SportType.overline, color = d.muted)
                        Text(hero.titleFr, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold))
                        Text(hero.bodyFr, style = MaterialTheme.typography.bodyMedium, color = d.muted)
                        hero.next?.let { TeaserCard(it) { dispatch(TodayEvent.OpenTeaser(it.planId)) } }
                    }
                    is Hero.Start -> {
                        Text("Pour commencer", style = SportType.overline, color = d.muted)
                        Text(hero.titleFr, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold))
                        Text(hero.bodyFr, style = MaterialTheme.typography.bodyMedium, color = d.muted)
                        Button({ dispatch(TodayEvent.TapHero) }, colors = ButtonDefaults.buttonColors(containerColor = d.ink, contentColor = d.colors.first())) { Text(hero.actionFr) }
                    }
                    is Hero.Computing -> {
                        Text("Prochaine séance", style = SportType.overline, color = d.muted)
                        Text(hero.messageFr, style = MaterialTheme.typography.titleLarge)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    is Hero.Failure -> {
                        Text(hero.messageFr, style = MaterialTheme.typography.titleMedium)
                        TextButton({ dispatch(TodayEvent.TapHero) }) { Text(hero.retryFr, color = d.ink) }
                    }
                    is Hero.Empty -> Text(hero.messageFr, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** Carte de séance repliée ou dépliée : mémoire de session en RAM seulement (aucun stockage), par séance. */
internal object TodaySessionCardMemory {
    private val collapsed = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    fun expanded(planId: String): Boolean = collapsed[planId] != true
    fun set(planId: String, expanded: Boolean) { if (expanded) collapsed.remove(planId) else collapsed[planId] = true }
    internal fun resetForTest() = collapsed.clear()
}

@Composable
private fun SessionHeroContent(hero: Hero.Session, ui: TodayUi, anatomy: TodayAnatomy?, d: Dawn, busy: Boolean, motion: Boolean, dispatch: (TodayEvent) -> Unit) {
    // Repliable : repliée = titre + durée + Démarrer ; dépliée (par défaut, comportement d'avant) = détail.
    // L'état est gardé pendant la session pour cette séance (planId).
    val expanded = TodaySessionCardMemory.expanded(hero.planId)
    val title = com.programmesport.SessionTitlePresentation.title(hero.nameFr)
    // Une séance est ouverte : le héros le dit et la reprend, au lieu d'en proposer une seconde.
    hero.live?.let { live ->
        Row(Modifier.background(d.ink.copy(alpha = .10f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp).testTag("today-hero-live"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).background(d.ink, CircleShape))
            Text("Séance en cours · ${com.programmesport.SessionTitlePresentation.title(live.nameFr)} · ${live.nowFr}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (!expanded) {
        Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("today-session-title"))
        Text(hero.durationFr, style = SportType.metric.copy(fontSize = 36.sp, lineHeight = 40.sp), modifier = Modifier.testTag("today-session-duration"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ dispatch(TodayEvent.TapHero) }, enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = d.ink, contentColor = d.colors.first()),
                modifier = Modifier.testTag("today-open-session")) { Text(if (hero.live != null) "Reprendre la séance" else "Démarrer") }
            TextButton({ TodaySessionCardMemory.set(hero.planId, true) }, Modifier.testTag("today-session-expand")) { Text("Voir le détail", color = d.ink) }
        }
        return
    }
    Text(hero.overlineFr, style = SportType.overline, color = d.muted)
    Text(title, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp),
        modifier = Modifier.testTag("today-session-title"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(hero.durationFr, style = SportType.metric.copy(fontSize = 40.sp, lineHeight = 44.sp), modifier = Modifier.testTag("today-session-duration"))
        Chip("Intensité ${hero.intensityFr}", d)
        Chip(hero.priorityFr, d)
    }
    Text(hero.goalsFr, style = MaterialTheme.typography.bodyMedium, color = d.muted)
    if (hero.withoutEquipment) Chip("Sans matériel · séance recalculée", d)
    SessionStructure(hero.timeline, ui.segmentFocus, d, dispatch)
    hero.focus?.let { focus -> MuscleFocusRow(focus, anatomy, d) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ dispatch(TodayEvent.TapHero) }, enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = d.ink, contentColor = d.colors.first()),
            modifier = Modifier.testTag("today-open-session")) { Text(if (hero.live != null) "Reprendre la séance" else "Voir la séance complète") }
        TextButton({ dispatch(TodayEvent.ToggleWhy) }, Modifier.testTag("today-why")) {
            Text(if (ui.why) "Masquer le raisonnement" else "Pourquoi cette séance ?", color = d.ink)
        }
        TextButton({ TodaySessionCardMemory.set(hero.planId, false) }, Modifier.testTag("today-session-collapse")) { Text("Replier", color = d.ink) }
    }
    AnimatedVisibility(ui.why, enter = if (motion) fadeIn() + expandVertically() else EnterTransition.None,
        exit = if (motion) fadeOut() + shrinkVertically() else ExitTransition.None) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            hero.engineMessageFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = d.muted) }
            hero.reasonsFr.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun Chip(text: String, d: Dawn) {
    Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        modifier = Modifier.background(d.ink.copy(alpha = .08f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp))
}

private fun blockColor(block: Block, dark: Boolean): Color = when (block) {
    Block.WARMUP -> if (dark) Color(0xFF6FD6CC) else Color(0xFF13877E)
    Block.MAIN -> if (dark) Color(0xFF8EA0FF) else Color(0xFF2F4FE8)
    Block.CORE -> if (dark) Color(0xFF45C9AD) else Color(0xFF179E86)
    Block.MOBILITY -> if (dark) Color(0xFFB996F2) else Color(0xFF9A6BE0)
    Block.COOLDOWN -> if (dark) Color(0xFF9FB1C4) else Color(0xFF7F93A8)
}

/** Structure de la séance : un segment par exercice, largeur = part des séries prescrites. Toucher ou glisser pour lire. */
@Composable
internal fun SessionStructure(timeline: SessionTimeline, focus: Int?, d: Dawn, dispatch: (TodayEvent) -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val segments = timeline.segments
    fun at(x: Float, width: Float): Int? { val f = (x / width).coerceIn(0f, .9999f); return segments.indexOfFirst { f >= it.start && f < it.end }.takeIf { it >= 0 } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp)).testTag("today-structure")
            .semantics { contentDescription = "Structure de la séance : ${segments.size} exercices, ${timeline.totalSets} séries. Glisser pour lire chaque exercice."
                customActions = segments.map { segment -> CustomAccessibilityAction("${segment.nameFr} : ${segment.prescriptionFr}") {
                    dispatch(TodayEvent.ScrubSegment(segment.index)); true
                } } }
            .pointerInput(segments) { detectTapGestures { p -> dispatch(TodayEvent.ScrubSegment(at(p.x, size.width.toFloat()))) } }
            .pointerInput(segments) {
                detectHorizontalDragGestures(onDragStart = { p -> dispatch(TodayEvent.ScrubSegment(at(p.x, size.width.toFloat()))) },
                    onDragEnd = { dispatch(TodayEvent.ScrubSegment(null)) }) { change, _ -> dispatch(TodayEvent.ScrubSegment(at(change.position.x, size.width.toFloat()))) }
            }) {
            segments.forEach { s ->
                val left = s.start * size.width
                val w = (s.end - s.start) * size.width
                drawRect(blockColor(s.block, dark), Offset(left, 0f), Size((w - 2f).coerceAtLeast(1f), size.height))
                if (focus == s.index) drawRect(Color.White, Offset(left + 1.5f, 1.5f), Size((w - 5f).coerceAtLeast(1f), size.height - 3f), style = Stroke(3f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            timeline.blocks.forEach { b ->
                val weight = (b.end - b.start).coerceAtLeast(0.001f)
                Box(Modifier.weight(weight)) {
                    if (b.end - b.start >= 0.14f) Text(b.labelFr, style = SportType.overline.copy(fontSize = 9.sp), color = d.muted, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
        }
        val seg = focus?.let { segments.getOrNull(it) }
        if (seg != null) Column {
            Text(seg.nameFr, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
            Text(seg.prescriptionFr, style = MaterialTheme.typography.labelSmall, color = d.muted)
        } else Text("${segments.size} exercices · ${timeline.totalSets} séries · glisser sur la barre pour les parcourir",
            style = MaterialTheme.typography.labelSmall, color = d.muted)
    }
}

/** Carte musculaire de la séance (face et dos), rendue par l'atlas 2027 et rejouée sur le Canvas natif. */
@Composable
internal fun MuscleFocusRow(focus: MuscleFocus, anatomy: TodayAnatomy?, d: Dawn) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val ops by produceState<NativeDrawOps?>(null, anatomy, focus.highlights, dark) {
        withContext(Dispatchers.Main.immediate) {
            value = anatomy?.let { a -> withContext(Dispatchers.Default) { runCatching { compileFocus(a.renderer, focus.highlights, dark) }.getOrNull() } }
        }
    }
    // Grand texte : la figure passe au-dessus des noms (côte à côte, ils s'écrasaient en colonne de mots) ; sinon, inchangé.
    @Composable fun Figure() = Box(Modifier.size(width = 120.dp, height = 146.dp).background(d.ink.copy(alpha = .06f), RoundedCornerShape(16.dp))
        .semantics { contentDescription = focus.descriptionFr }, contentAlignment = Alignment.Center) {
        ops?.let { compiled -> Canvas(Modifier.fillMaxSize().padding(6.dp)) { drawIntoCanvas { compiled.draw(it.nativeCanvas, size.width, size.height) } } }
    }
    if (largeText()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Figure()
        MuscleWords(focus, d, Modifier.fillMaxWidth())
    } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Figure()
        MuscleWords(focus, d, Modifier.weight(1f))
    }
}

@Composable
private fun MuscleWords(focus: MuscleFocus, d: Dawn, modifier: Modifier) {
    // P1-8 : trois muscles principaux d'abord, le reste à la demande ; TalkBack lit toujours la liste entière.
    val view = remember(focus) { com.programmesport.experience.today.MuscleFocusView.of(focus) }
    var open by rememberSaveable(focus.primaryFr, focus.secondaryFr) { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(Modifier.testTag("today-muscles").clearAndSetSemantics { contentDescription = view.spokenFr }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Fait travailler", style = SportType.overline, color = d.muted)
            Text(view.shownFr.joinToString(", "), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            if (open && view.morePrimaryFr.isNotEmpty()) Text("Principaux aussi : ${view.morePrimaryFr.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall, color = d.ink, modifier = Modifier.testTag("today-muscles-more-primary"))
            if (open && view.secondaryFr.isNotEmpty()) Text("Aussi : ${view.secondaryFr.joinToString(", ")}", style = MaterialTheme.typography.bodySmall,
                color = d.muted, modifier = Modifier.testTag("today-muscles-secondary"))
            if (focus.coverage < focus.total) Text("Carte partielle : ${focus.coverage} exercices sur ${focus.total}.", style = MaterialTheme.typography.bodySmall, color = d.muted)
        }
        view.moreFr?.let { more ->
            TextButton({ open = !open }, Modifier.heightIn(min = 48.dp).testTag("today-muscles-toggle")
                .semantics { stateDescription = if (open) "liste dépliée" else "liste repliée" },
                contentPadding = PaddingValues(horizontal = 0.dp)) {
                Text(if (open) "Réduire" else "$more muscles", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun compileFocus(renderer: AnatomyRenderer2027, highlights: List<Highlight>, dark: Boolean): NativeDrawOps {
    val theme = if (dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT
    val scenes = listOf(BodyView.ANTERIOR, BodyView.POSTERIOR).map { renderer.render(it, AnatomyLayerMode.MUSCLES, theme, highlights, AnatomyDetail.LIGHT) }
    val box = scenes.first().viewBox
    return NativeDrawOps.compile(scenes.map { it.ops }, listOf(0f to 0f, 420f to 0f), Bounds(0f, 0f, 420f + box.width, box.height))
}

// ------------------------------------------------------------------------------- rythme, signaux, cap

@Composable
internal fun SignalsBlock(signals: SignalsView, dispatch: (TodayEvent) -> Unit) {
    // Mesures de santé visibles : capture d'écran bloquée (politique de Work), seulement pendant leur affichage réel.
    // Recette S21+ (F2) : posée au niveau de l'accueil, la protection restait active pli fermé et noircissait toute l'app.
    // Passe 5 du S21+ : basculer FLAG_SECURE recrée la surface et fait clignoter l'écran. Un rafraîchissement des signaux
    // (Prêts → Chargement → Prêts) ne doit donc pas retirer puis remettre la protection : une fois des valeurs montrées,
    // elle tient jusqu'à ce que le bloc quitte l'écran (pli fermé, accueil quitté) ou que les signaux soient retirés.
    val ready = (signals as? SignalsView.Ready)?.secureWindow == true
    var secure by remember { mutableStateOf(false) }
    if (ready) secure = true
    if (signals == SignalsView.Hidden) secure = false
    val window = LocalContext.current.healthActivity()?.window
    DisposableEffect(window, secure) {
        val release = if (secure) HealthWindowPrivacy.acquire(window) else ({})
        onDispose { release() }
    }
    when (signals) {
        SignalsView.Hidden -> Unit
        SignalsView.Loading -> Unit
        is SignalsView.Failed -> TextButton({ dispatch(TodayEvent.RetrySignals) }, Modifier.testTag("today-health-signals-retry")) { Text(signals.retryFr) }
        is SignalsView.Ready -> Column(Modifier.fillMaxWidth().testTag("today-health-signals"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Overline("Signaux reçus")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                signals.cards.forEach { card ->
                    Card(onClick = { dispatch(TodayEvent.TapSignal(card.key)) }, modifier = Modifier.widthIn(min = 144.dp, max = 240.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).background(if (card.freshness == Freshness.FRESH) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline, CircleShape))
                                Text(card.labelFr, style = MaterialTheme.typography.labelMedium)
                            }
                            Text(card.valueFr, style = MaterialTheme.typography.titleLarge)
                            Text("${card.whenFr} · ${card.sourceFr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------- fiche de citation

@Composable
internal fun QuoteSheetDialog(entry: EditorialEntry, editorial: TodayEditorial?, favorite: Boolean, onFavorite: () -> Unit,
                              openLibrary: (() -> Unit)? = null, dismiss: () -> Unit) {
    val context = LocalContext.current
    val sheet by produceState<QuoteSheet?>(null, entry, favorite, editorial?.store) {
        value = editorial?.let { it.binding.sheet(entry, it.store) }
    }
    var copied by remember(entry) { mutableStateOf(false) }
    val day = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
    // The sheet measures an unbounded child and only the top of that child stays inside the
    // window (partial expansion, 200 % text, a long "Montrée le" list). Actions stay above the
    // scrolling citation so favorite, copy, share and library remain reachable.
    val textCap = (LocalConfiguration.current.screenHeightDp - 240).coerceAtLeast(160).dp
    val share = sheet?.shareText ?: "« ${entry.textFr} »\n— ${entry.attributionFr}"
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin).padding(bottom = 28.dp).testTag("today-quote-sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = favorite, onClick = onFavorite, label = { Text(if (favorite) "★ Favori" else "☆ Ajouter aux favoris") }, modifier = Modifier.testTag("today-quote-favorite"))
                AssistChip(onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Phrase", share)); copied = clipboard != null
                }, label = { Text(if (copied) "Copiée" else "Copier avec l'attribution") })
                AssistChip(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, share) }
                    context.startActivity(Intent.createChooser(send, "Partager la phrase"))
                }, label = { Text("Partager") })
                openLibrary?.let { AssistChip(onClick = it, label = { Text("Toutes mes phrases") }, modifier = Modifier.testTag("today-quote-library")) }
            }
            Column(Modifier.fillMaxWidth().heightIn(max = textCap).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("« ${entry.textFr} »", style = MaterialTheme.typography.headlineSmall)
                entry.original?.takeIf { it != entry.textFr }?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("— ${entry.attributionFr}", style = MaterialTheme.typography.titleSmall)
                entry.contextFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                listOfNotNull(
                    "Nature" to entry.kind.labelFr, "Fiabilité" to entry.reliability.labelFr,
                    entry.source?.let { "Source" to it }, entry.translation?.let { "Traduction" to it }, "Usage" to entry.usage.labelFr,
                    sheet?.shownOn?.takeIf { it.isNotEmpty() }?.let { days -> "Montrée le" to days.joinToString(", ") { day.format(LocalDate.parse(it)) } },
                ).forEach { (k, v) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(k, Modifier.width(92.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

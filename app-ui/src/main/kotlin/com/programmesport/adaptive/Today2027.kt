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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.programmesport.experience.today.*
import com.programmesport.healtharchive.HealthDataFiles
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val hapticsEnabled = LocalSportHaptics.current
    val motion = rememberForegroundMotion()
    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val foreground = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    val zone = remember { ZoneId.systemDefault() }

    var declined by rememberSaveable { mutableStateOf(false) }
    var withoutEquipment by rememberSaveable { mutableStateOf(false) }
    var retryCalculation by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60000); refreshTick = System.currentTimeMillis() } }
    val tick = remember(state.entries, refreshTick, retryCalculation) { System.currentTimeMillis() }
    val calculation = computed(state.entries, declined, withoutEquipment, tick / 60000, retryCalculation) {
        val input = state.input(vm.pack).copy(declined = declined)
        Engine(vm.pack, Clock.fixed(Instant.ofEpochMilli(tick), ZoneOffset.UTC)).recommend(input) to
            Coach.build(vm.pack, input, state.tests, tick, withoutEquipment)
    }
    val today = remember(tick) { Instant.ofEpochMilli(tick).atZone(zone).toLocalDate() }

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
    val anatomy by produceState<TodayAnatomy?>(null) { value = withContext(Dispatchers.Default) { runCatching { TodayAnatomy.shared }.getOrNull() } }
    var favorites by remember(editorial) { mutableStateOf(editorial?.store?.favoriteIds ?: emptySet()) }

    var signals by remember { mutableStateOf<SignalsInput>(SignalsInput.Loading) }
    var retrySignals by remember { mutableIntStateOf(0) }
    LaunchedEffect(retrySignals) {
        signals = SignalsInput.Loading
        signals = try {
            val data = withContext(Dispatchers.IO) { HealthDataFiles.open(context) }
            SignalsInput.Ready(readTodayHealthSignals(data, Instant.now(), zone).map { ObservedSignal(it.key, it.label, it.value, it.at, it.source) })
        } catch (c: CancellationException) { throw c } catch (t: Throwable) {
            if (ScreenFailures.fatal(t)) throw t
            SignalsInput.Failed
        }
    }

    val names = remember(vm.pack) { vm.pack.exercises.associate { it.id to it.fr } }
    val activities = remember(state.activities, zone) {
        state.activities.filter { it.state == ActivityState.COMPLETED }.map { a ->
            DayActivity(a.id, Instant.ofEpochMilli(a.at).atZone(zone).toLocalDate(), sports[a.sport] ?: a.sport, a.duration, activityNeedsReview(a))
        }
    }
    val sessions = calculation.value?.second?.sessions.orEmpty()
    val trajectory = when {
        calculation.error != null -> Trajectory.Failed(calculation.error!!)
        calculation.value == null -> Trajectory.Computing
        else -> Trajectory.Ready(
            sessions.map { PlannedSession(it.plan, it.estimatedMinutes, it.intensity, it.priority.label.lowercase(Locale.FRENCH), it.goals.map { g -> g.name }) },
            calculation.value?.first?.message,
        )
    }
    val inputs = TodayInputs(
        now = Instant.ofEpochMilli(tick).atZone(zone), trajectory = trajectory, declined = declined, withoutEquipment = withoutEquipment,
        activities = activities, signals = signals, daily = editorial?.daily, weekTitle = editorial?.weekTitle,
        pastPhrases = editorial?.past.orEmpty(), retiredPhraseDays = editorial?.retiredDays.orEmpty(), activeGoalsFr = state.goals.filter(Coach::active).map { it.name },
        sections = state.settings.homeSections.toSet(), exerciseNames = names, pastDays = 2,
    )
    val composer = remember(anatomy) { TodayComposer(anatomy?.catalog) }
    val scene = remember(inputs, composer) { composer.compose(inputs) }

    // Mesures de santé visibles : capture d'écran bloquée (politique de Work), seulement pendant l'affichage.
    val secure = (scene.signals as? SignalsView.Ready)?.secureWindow == true
    val window = context.healthActivity()?.window
    DisposableEffect(window, secure) {
        val release = if (secure) HealthWindowPrivacy.acquire(window) else ({})
        onDispose { release() }
    }

    val pagerState = rememberPagerState(initialPage = scene.todayPage) { scene.pages.size }
    val savedKey = "today-v1-$today"
    var checkpoint by rememberSaveable(savedKey, stateSaver = ClaudeTodayCheckpoint.saver(savedKey)) {
        mutableStateOf(ClaudeTodayCheckpoint.of(savedKey, scene, TodayUi.initial(scene)))
    }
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
                    catch (e: Exception) { vm.message.value = "Favori non enregistré ; réessayez." }
                }
            }
            is TodayEffect.OpenActivity -> navigate("progress")
            is TodayEffect.OpenMetric -> openHealthMetric(effect.key)
            is TodayEffect.Navigate -> navigate(effect.target)
            is TodayEffect.Modal -> when (effect.kind) { "activity" -> add(); "pain" -> pain(); else -> navigate("tests") }
            TodayEffect.ToggleRest -> declined = !declined
            TodayEffect.ToggleEquipment -> withoutEquipment = !withoutEquipment
            TodayEffect.RetryCalculation -> retryCalculation++
            TodayEffect.RetrySignals -> retrySignals++
            is TodayEffect.AskAssistant -> openAssistantPrompt(effect.promptFr)
            TodayEffect.Personalize -> Unit
        }
    }
    fun dispatch(event: TodayEvent) {
        val (next, effects) = TodayReducer.reduce(scene, ui, event)
        checkpoint = ClaudeTodayCheckpoint.of(savedKey, scene, next)
        effects.forEach(::perform)
    }
    val selectPage = bindClaudeTodayPager(pagerState, scene, checkpoint, motion) { dispatch(TodayEvent.SettlePage(it)) }

    Page("") {
        Column(Modifier.fillMaxWidth().testTag("today-2027").semantics { contentDescription = scene.contentDescriptionFr },
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            TodayHeader(scene.header) { dispatch(TodayEvent.TapWeekTitle) }
            DayTabs(scene.pages, pagerState.currentPage, selectPage)
            HorizontalPager(pagerState, Modifier.fillMaxWidth().testTag("today-days"), pageSpacing = 24.dp, verticalAlignment = Alignment.Top) { index ->
                when (val page = scene.pages[index]) {
                    is DayPage.Today -> TodayPageContent(page, scene.actions, ui, favorites, anatomy, busy, motion, ::dispatch)
                    is DayPage.Past -> PastPageContent(page, favorites, ::dispatch)
                    is DayPage.Next -> NextPageContent(page, ::dispatch)
                }
            }
            scene.rhythm?.let { RhythmBand(it, ui.rhythmFocus, motion, ::dispatch) }
            TextButton({ navigate("progress") }, Modifier.testTag("today-week-details")) { Text("Explorer mes progrès") }
            SignalsBlock(scene.signals, ::dispatch)
            ContextBlock(scene.context, ::dispatch)
            TextButton({ dispatch(TodayEvent.Quick(QuickAction.Id.ASK_WHY)) }) { Text("Comprendre ma prochaine séance") }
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
    if (quickMenu) ModalBottomSheet(onDismissRequest = { dispatch(TodayEvent.DismissQuickActions) }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Overline("Actions rapides")
            scene.actions.filter { it.id != QuickAction.Id.PERSONALIZE }.forEach { action ->
                TextButton({ dispatch(TodayEvent.Quick(action.id)) }, Modifier.fillMaxWidth().testTag("today-quick-${action.id.name.lowercase()}")) {
                    Text(action.labelFr, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
                }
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
            Row(Modifier.clip(RoundedCornerShape(8.dp)).combinedClickable(onClickLabel = "Voir la fiche du titre", onClick = openWeekTitle)
                .testTag("today-week-title").padding(vertical = 2.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title.textFr, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), modifier = Modifier.weight(1f, fill = false))
                Text("titre de la semaine", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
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
    val size = when (epigraph.size) { EpigraphSize.LARGE -> 28.sp; EpigraphSize.MEDIUM -> 22.sp; EpigraphSize.SMALL -> 18.sp }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .combinedClickable(onClickLabel = "Voir la fiche de la phrase", onLongClickLabel = if (favorite) "Retirer des favoris" else "Ajouter aux favoris",
            onLongClick = { dispatch(TodayEvent.LongPressEpigraph) }) { dispatch(TodayEvent.TapEpigraph) }
        .testTag("today-epigraph").semantics { contentDescription = "Phrase du jour : ${epigraph.line.textFr}, ${epigraph.line.attributionFr}" + if (favorite) ", favori" else "" },
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("« ${epigraph.line.textFr} »", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
            fontSize = size, lineHeight = size * 1.2f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("— ${epigraph.line.attributionFr}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
            if (favorite) Text("★", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TodayPageContent(page: DayPage.Today, actions: List<QuickAction>, ui: TodayUi, favorites: Set<String>, anatomy: TodayAnatomy?,
    busy: Boolean, motion: Boolean, dispatch: (TodayEvent) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        page.epigraph?.let { EpigraphView(it, it.line.entryId in favorites, dispatch) }
        HeroObject(page.hero, ui, anatomy, busy, motion, dispatch)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            actions.filter { it.id in setOf(QuickAction.Id.OTHER_SPORT, QuickAction.Id.PAIN, QuickAction.Id.EQUIPMENT, QuickAction.Id.REST) }.forEach { action ->
                FilterChip(selected = action.active, onClick = { dispatch(TodayEvent.Quick(action.id)) }, label = { Text(action.labelFr) },
                    modifier = Modifier.testTag("today-chip-${action.id.name.lowercase()}"))
            }
        }
        if (page.doneToday.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline("Déjà fait aujourd'hui")
            page.doneToday.forEach { ActivityRow(it) { dispatch(TodayEvent.OpenActivity(it.id)) } }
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
            }
            Text("→", style = MaterialTheme.typography.titleLarge)
        }
    }
}

// ------------------------------------------------------------------------------- objet principal

internal data class Dawn(val colors: List<Color>, val ink: Color, val muted: Color)

@Composable
internal fun dawn(): Dawn {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    return if (dark) Dawn(listOf(Color(0xFF3B2230), Color(0xFF261F47), Color(0xFF0F3539)), Color(0xFFF4EEF7), Color(0xFFC5B6C9))
    else Dawn(listOf(Color(0xFFFFD8C4), Color(0xFFE6D9FF), Color(0xFFD2EEEE)), Color(0xFF1B1622), Color(0xFF5C4F62))
}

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
                        Text("AUJOURD'HUI", style = SportType.overline, color = d.muted)
                        Text(hero.titleFr, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold))
                        Text(hero.bodyFr, style = MaterialTheme.typography.bodyMedium, color = d.muted)
                        hero.next?.let { TeaserCard(it) { dispatch(TodayEvent.OpenTeaser(it.planId)) } }
                    }
                    is Hero.Start -> {
                        Text("POUR COMMENCER", style = SportType.overline, color = d.muted)
                        Text(hero.titleFr, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold))
                        Text(hero.bodyFr, style = MaterialTheme.typography.bodyMedium, color = d.muted)
                        Button({ dispatch(TodayEvent.TapHero) }, colors = ButtonDefaults.buttonColors(containerColor = d.ink, contentColor = d.colors.first())) { Text(hero.actionFr) }
                    }
                    is Hero.Computing -> {
                        Text("PROCHAINE SÉANCE", style = SportType.overline, color = d.muted)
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

@Composable
private fun SessionHeroContent(hero: Hero.Session, ui: TodayUi, anatomy: TodayAnatomy?, d: Dawn, busy: Boolean, motion: Boolean, dispatch: (TodayEvent) -> Unit) {
    Text(hero.overlineFr.uppercase(Locale.FRENCH), style = SportType.overline, color = d.muted)
    Text(hero.nameFr, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(hero.durationFr, style = SportType.metric.copy(fontSize = 40.sp, lineHeight = 44.sp))
        Chip("Intensité ${hero.intensityFr}", d)
        Chip(hero.priorityFr, d)
    }
    Text(hero.goalsFr, style = MaterialTheme.typography.bodyMedium, color = d.muted)
    if (hero.withoutEquipment) Chip("Sans matériel · séance recalculée", d)
    SessionStructure(hero.timeline, ui.segmentFocus, d, dispatch)
    hero.focus?.let { focus -> MuscleFocusRow(focus, anatomy, d) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ dispatch(TodayEvent.TapHero) }, enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = d.ink, contentColor = d.colors.first()),
            modifier = Modifier.testTag("today-open-session")) { Text("Voir la séance complète") }
        TextButton({ dispatch(TodayEvent.ToggleWhy) }, Modifier.testTag("today-why")) {
            Text(if (ui.why) "Masquer le raisonnement" else "Pourquoi cette séance ?", color = d.ink)
        }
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
    Block.WARMUP -> if (dark) Color(0xFFF2A862) else Color(0xFFE8913F)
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
                    if (b.end - b.start >= 0.14f) Text(b.labelFr.uppercase(Locale.FRENCH), style = SportType.overline.copy(fontSize = 9.sp), color = d.muted, maxLines = 1, overflow = TextOverflow.Clip)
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
private fun MuscleFocusRow(focus: MuscleFocus, anatomy: TodayAnatomy?, d: Dawn) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val ops by produceState<NativeDrawOps?>(null, anatomy, focus.highlights, dark) {
        value = anatomy?.let { a -> withContext(Dispatchers.Default) { runCatching { compileFocus(a.renderer, focus.highlights, dark) }.getOrNull() } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 120.dp, height = 146.dp).background(d.ink.copy(alpha = .06f), RoundedCornerShape(16.dp))
            .semantics { contentDescription = focus.descriptionFr }, contentAlignment = Alignment.Center) {
            ops?.let { compiled -> Canvas(Modifier.fillMaxSize().padding(6.dp)) { drawIntoCanvas { compiled.draw(it.nativeCanvas, size.width, size.height) } } }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("FAIT TRAVAILLER", style = SportType.overline, color = d.muted)
            Text(focus.primaryFr.joinToString(", "), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            if (focus.secondaryFr.isNotEmpty()) Text("Aussi : ${focus.secondaryFr.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = d.muted)
            if (focus.coverage < focus.total) Text("Carte partielle : ${focus.coverage} exercices sur ${focus.total}.", style = MaterialTheme.typography.bodySmall, color = d.muted)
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
internal fun RhythmBand(rhythm: Rhythm, focus: Int?, motion: Boolean, dispatch: (TodayEvent) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val line = MaterialTheme.colorScheme.outlineVariant
    val highlight = MaterialTheme.colorScheme.surfaceContainerHigh
    val review = MaterialTheme.colorScheme.error
    val reveal = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) { if (motion) reveal.animateTo(1f, tween(520)) else reveal.snapTo(1f) }
    val n = rhythm.days.size
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Overline("Rythme · 14 jours")
            Text("barre pleine = ${HumanDuration.seconds(rhythm.scaleSeconds)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(rhythm.headlineFr, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Text(listOfNotNull(rhythm.verified7Fr?.let { "$it vérifiées sur 7 jours" }, rhythm.toReview7.takeIf { it > 0 }?.let { "$it à relire, exclues du volume" })
            .joinToString(" · ").ifEmpty { "Aucune durée vérifiée sur 7 jours" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(Modifier.fillMaxWidth().height(110.dp).testTag("today-rhythm").semantics {
                contentDescription = rhythm.descriptionFr
                customActions = rhythm.days.mapIndexed { i, day -> CustomAccessibilityAction(day.detailFr) {
                    dispatch(TodayEvent.ScrubRhythm(i)); true
                } }
            }
            .pointerInput(rhythm) { detectTapGestures { p -> dispatch(TodayEvent.ScrubRhythm((p.x / size.width * n).toInt().coerceIn(0, n - 1))) } }
            .pointerInput(rhythm) {
                detectHorizontalDragGestures(onDragStart = { p -> dispatch(TodayEvent.ScrubRhythm((p.x / size.width * n).toInt().coerceIn(0, n - 1))) },
                    onDragEnd = { dispatch(TodayEvent.ScrubRhythm(null)) }) { change, _ ->
                    dispatch(TodayEvent.ScrubRhythm((change.position.x / size.width * n).toInt().coerceIn(0, n - 1)))
                }
            }) {
            val col = size.width / n
            val barW = (col * .62f).coerceAtMost(18.dp.toPx())
            val base = size.height - 4f
            val top = 10f
            rhythm.days.forEachIndexed { i, day ->
                val cx = col * i + col / 2
                if (focus == i) drawRoundRect(highlight, Offset(col * i + 1f, 0f), Size(col - 2f, size.height), CornerRadius(8f, 8f))
                drawLine(line, Offset(cx - barW / 2, base + 2f), Offset(cx + barW / 2, base + 2f), 3f)
                val h = (base - top) * day.height * reveal.value
                if (h > 0f) drawRoundRect(if (day.isToday) primary else primary.copy(alpha = .5f), Offset(cx - barW / 2, base - h), Size(barW, h), CornerRadius(6f, 6f))
                if (day.toReview > 0 && day.height == 0f) drawRect(review.copy(alpha = .55f), Offset(cx - barW / 2, base - 10f), Size(barW, 8f))
                if (day.unknownDuration > 0) drawCircle(ink, 4f, Offset(cx, base - h - 10f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            rhythm.days.forEach { d -> Text(d.initialFr, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                color = if (d.isToday) primary else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(7f))
            Text("7 derniers jours", Modifier.weight(7f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Text(rhythm.days[focus ?: (n - 1)].detailFr, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("today-rhythm-detail"))
    }
}

@Composable
private fun SignalsBlock(signals: SignalsView, dispatch: (TodayEvent) -> Unit) {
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

@Composable
private fun ContextBlock(rows: List<ContextRow>, dispatch: (TodayEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Overline("Cap et univers")
        rows.forEachIndexed { i, row ->
            val icon = when (row.kind) {
                ContextRow.Kind.LAST_ACTIVITY -> SportIcons.Progress
                ContextRow.Kind.GOALS -> SportIcons.Goals
                ContextRow.Kind.TRAINING -> SportIcons.Programs
                ContextRow.Kind.HEALTH -> SportIcons.Body
            }
            ListRow("", row.titleFr, row.subtitleFr, icon = icon, modifier = Modifier.testTag("today-context-${row.target}")) { dispatch(TodayEvent.TapContext(i)) }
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
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.pageMargin).padding(bottom = 28.dp).testTag("today-quote-sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("« ${entry.textFr} »", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic))
            entry.original?.takeIf { it != entry.textFr }?.let { Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif), color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = favorite, onClick = onFavorite, label = { Text(if (favorite) "★ Favori" else "☆ Ajouter aux favoris") }, modifier = Modifier.testTag("today-quote-favorite"))
                val share = sheet?.shareText ?: "« ${entry.textFr} »\n— ${entry.attributionFr}"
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
        }
    }
}

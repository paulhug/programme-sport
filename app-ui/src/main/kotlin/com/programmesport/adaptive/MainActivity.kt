package com.programmesport.adaptive

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.programmesport.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString

val sports =
    linkedMapOf(
        "strength" to "Musculation",
        "run" to "Course",
        "hyrox" to "HYROX",
        "swim" to "Natation",
        "bike" to "Vélo",
        "climb" to "Escalade",
        "walk" to "Marche",
        "ruck" to "Marche chargée",
        "mobility" to "Mobilité",
        "other" to "Autre activité",
    )
val stamp: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
    .withResolverStyle(java.time.format.ResolverStyle.STRICT)

fun date(ms: Long) =
    Instant.ofEpochMilli(ms)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.FRENCH))

fun inputDate(ms: Long = System.currentTimeMillis()) =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(stamp)

fun parseDate(s: String) =
    LocalDateTime.parse(s, stamp).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun decimal(s: String) = s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

class MainActivity : ComponentActivity() {
    private var sessionNotificationPermissionAsked = false
    private val sessionNotificationPermission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        (application as SportApplication).activeSession.runtime.diagnostics.count(
            if (granted) "notifications_allowed" else "notifications_denied")
    }
    private val appLock: AppLockModel by viewModels()
    private val authenticator by lazy { SystemAppAuthentication(this, appLock.controller) }

    override fun onDestroy() {
        authenticator.cancel()
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        appLock.controller.visible()
        (application as SportApplication).healthAuto.onVisible()
    }

    override fun onStop() {
        appLock.controller.hidden()
        (application as SportApplication).healthAuto.onHidden()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (appLock.controller.state.value.enabled)
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val lockState by appLock.controller.state.collectAsState()
            val lockControls =
                LockControls(lockState, authenticator::request, authenticator::cancel)
            SideEffect {
                HealthWindowPrivacy.lock(window,lockState.enabled)
            }
            val vm: AppModel = viewModel()
            val dataEpoch by vm.dataEpoch.collectAsState()
            val state by vm.state.collectAsStateWithLifecycle()
            LaunchedEffect(state.live?.id) {
                state.live?.let { session ->
                    (application as SportApplication).activeSession.startFromVisibleUi(session.id)
                    if (!sessionNotificationPermissionAsked && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        sessionNotificationPermissionAsked = true
                        sessionNotificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            val theme = state.settings.theme
            val dark = theme == "dark" || (theme == "system" && isSystemInDarkTheme())
            val colors = sportColors(dark)
            // The platform theme is resolved from resource qualifiers, so it follows the *system*
            // mode only. When the user overrides it (Clair/Sombre), the window background and the
            // system bar icons would stay in the other mode and the choice would look ignored —
            // point 9 of the Galaxy recette. Both are therefore driven by the effective mode.
            SideEffect {
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(colors.background.toArgb()))
                window.insetsController?.setSystemBarsAppearance(
                    if (dark) 0 else
                        android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                            android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                )
            }
            DisposableEffect(
                state.live?.id,
                state.liveBenchmark?.id,
                state.settings.keepScreen,
                lockState.locked,
            ) {
                if (
                    (state.live != null || state.liveBenchmark != null) &&
                        state.settings.keepScreen &&
                        !lockState.locked
                )
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
            // Until cycle 0.37 this read `MaterialTheme(colorScheme = colors)` — a palette and
            // nothing else, so type, shape and density stayed Material defaults and the
            // application looked like a default Android application whatever colours it wore.
            // That is why three recettes in a row asked for a redesign and got adjustments.
            MaterialTheme(colorScheme = colors, typography = SportTypography, shapes = SportShapes) {
                CompositionLocalProvider(LocalAppLock provides lockControls, LocalSportHaptics provides state.settings.haptics) {
                    // A reset/restore invalidates all old forms; a simple app lock preserves them.
                    key(dataEpoch) {
                        val contentHolder = rememberSaveableStateHolder()
                        if (lockState.locked) LockedAppScreen(lockControls)
                        else
                            contentHolder.SaveableStateProvider("sport-content") {
                                SportApp(vm, state)
                            }
                    }
                }
            }
        }
    }
}

/**
 * Un groupe de contenu dans une page.
 *
 * ## Ce qui change au cycle 0.38, et pourquoi
 *
 * `Panel` était une `Card` grise, appelée près de cent cinquante fois. Un écran était donc,
 * littéralement, un empilement de rectangles gris de la même valeur — le reproche formulé à
 * trois recettes d'affilée, et resté vrai après la 0.37 : « largement une liste de grosses
 * cartes », « je dois encore chercher pour voir les différences ».
 *
 * Une carte est une promesse : *ceci mérite sa propre surface*. Quand tout en est une, plus
 * rien ne l'est. Un groupe se pose maintenant **sur le fond de la page**, annoncé par son
 * titre et séparé par un filet. La hiérarchie vient du texte et de l'espace, comme dans une
 * page imprimée — ce que font Apple Fitness, Garmin Connect et WHOOP, chacun à sa manière.
 *
 * La surface reste disponible, pour ce qui la mérite vraiment : [elevated] la rend, et une
 * page n'en compte qu'une ou deux — la séance du jour, l'objectif actif. C'est ce contraste
 * qui les fait exister.
 *
 * Aucun appelant n'a eu à changer : la signature est la même, les titres et les testTags
 * aussi. Un seul endroit décide, comme le veut le système de design.
 */
@Composable
fun Panel(
    title: String? = null,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val body: @Composable ColumnScope.() -> Unit = {
        title?.let {
            Text(
                it,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        content()
    }
    if (elevated) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Spacing.panelCorner),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                Modifier.padding(Spacing.panelPadding),
                verticalArrangement = Arrangement.spacedBy(Spacing.panelGap),
                content = body,
            )
        }
    } else {
        // Ni carte, ni filet : l'espace sépare. Un filet sous chaque groupe laisserait un
        // trait orphelin en bas de chaque page, et rétablirait en creux l'empilement qu'on
        // vient d'enlever. C'est [Spacing.pageGap] qui porte la séparation, et le titre du
        // groupe qui porte l'annonce.
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.panelGap),
            content = body,
        )
    }
}

/**
 * Every screen's frame. The title block is deliberately set as a unit — heading tight against
 * its subtitle, then a larger gap before the content — so a page announces itself once instead
 * of repeating its own name inside the first card.
 */
@Composable
fun Page(title: String, subtitle: String? = null, scrollState: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    val motion=rememberSportMotion()
    val opacity=remember(title) { androidx.compose.animation.core.Animatable(if(motion)0f else 1f) }
    LaunchedEffect(title,motion) { if(motion)opacity.animateTo(1f,androidx.compose.animation.core.tween(240)) else opacity.snapTo(1f) }
    Column(
        Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth().graphicsLayer { alpha=opacity.value }
            .verticalScroll(scrollState)
            .padding(horizontal = Spacing.pageMargin, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.pageGap),
    ) {
        if (title.isNotBlank()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.unit)) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun WideButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) { Text(text) }
}

@Composable
fun Secondary(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(text) }
}

@Composable
fun Empty(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

// These destinations are pages, not dialogs. They replace the current Scaffold content.
private enum class SyncPage { SAMSUNG, HEALTH_CONNECT, HEALTH_LIBRARY, FILE_IMPORT, HEALTH_BACKUP }

@Composable
fun SportApp(vm: AppModel, state: Snapshot) {
    val protectedAction=rememberProtectedAction {vm.message.value=it;vm.cancelBackupExport()}
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var modal by rememberSaveable { mutableStateOf<String?>(null) }
    var chosenPlanJson by rememberSaveable { mutableStateOf<String?>(null) }
    val chosenPlan = chosenPlanJson?.let { Codec.json.decodeFromString<Plan>(it) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var originTab by rememberSaveable { mutableIntStateOf(0) }
    var routeOpen by rememberSaveable { mutableStateOf(false) }
    var routePlanJson by rememberSaveable { mutableStateOf<String?>(null) }
    var routeOriginTab by rememberSaveable { mutableIntStateOf(0) }
    val showRoutes: (Plan?) -> Unit = { plan ->
        if (routePlanJson != plan?.let { Codec.json.encodeToString(it) })
            vm.routeController.invalidate()
        routePlanJson = plan?.let { Codec.json.encodeToString(it) }
        routeOriginTab = tab
        routeOpen = true
        tab = 3
    }
    val returnFromRoutes = {
        routeOpen = false
        tab = routeOriginTab
    }
    BackHandler(enabled = routeOpen) { returnFromRoutes() }
    val screenStates = rememberSaveableStateHolder()
    val showPlan: (Plan) -> Unit = { chosenPlanJson = Codec.json.encodeToString(it) }
    val showExercise: (Exercise) -> Unit = {
        originTab = tab
        detailId = it.id
        tab = 2
    }
    val returnFromDetail = {
        detailId = null
        tab = originTab
    }
    BackHandler(enabled = detailId != null) { returnFromDetail() }
    var activity by rememberJsonDraft<Activity?>(null)
    var goal by rememberJsonDraft<Goal?>(null)
    var pain by rememberJsonDraft<Pain?>(null)
    // La mesure en cours de correction, ou null pour une saisie neuve. Un brouillon comme les
    // autres : la boîte de dialogue survit à une rotation sans perdre la valeur saisie.
    var observation by rememberJsonDraft<Observation?>(null)
    var painSpotId by rememberSaveable { mutableStateOf<String?>(null) }
    var librarySection by rememberSaveable { mutableStateOf("exercises") }
    var equipment by rememberJsonDraft<Equipment?>(null)
    var equipmentFromCalibration by rememberSaveable { mutableStateOf(false) }
    var testsOpen by rememberSaveable { mutableStateOf(false) }
    var programsOpen by rememberSaveable { mutableStateOf(false) }
    // Cycle 0.37: the single PROGRAMMES entry point. `programsOpen` keeps its meaning —
    // the adaptive running programme — and is now reached through the hub rather than
    // being one of two similarly-named destinations in "Plus".
    var programsHubOpen by rememberSaveable { mutableStateOf(false) }
    var goalProgramsOpen by rememberSaveable { mutableStateOf(false) }
    var assistantProgramId by rememberSaveable { mutableStateOf<String?>(null) }
    var assistantInitialPrompt by rememberSaveable { mutableStateOf("") }
    var assistantInitialContextJson by rememberSaveable { mutableStateOf<String?>(null) }
    var assistantContextRequestId by rememberSaveable { mutableLongStateOf(0L) }
    var assistantOpen by rememberSaveable { mutableStateOf(false) }
    var syncHubOpen by rememberSaveable { mutableStateOf(false) }
    var syncPage by rememberSaveable { mutableStateOf<SyncPage?>(null) }
    var coachRoadmapId by rememberSaveable { mutableStateOf<String?>(null) }
    var coachOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var assistantSettingsOpen by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = coachOpen && detailId == null && chosenPlan == null) { coachOpen = false; coachRoadmapId = null }
    BackHandler(enabled = goalProgramsOpen && detailId == null) { goalProgramsOpen = false }
    BackHandler(enabled = assistantOpen && detailId == null) {
        assistantOpen = false; assistantInitialPrompt = ""; assistantInitialContextJson = null
    }
    BackHandler(enabled = syncHubOpen && syncPage == null && detailId == null) { syncHubOpen = false }
    BackHandler(enabled = syncPage != null) { syncPage = null }
    BackHandler(enabled = programsOpen && detailId == null) { programsOpen = false }
    BackHandler(enabled = programsHubOpen && detailId == null && !programsOpen) { programsHubOpen = false }
    BackHandler(enabled = testsOpen && detailId == null && !programsOpen) { testsOpen = false }
    BackHandler(enabled = settingsOpen && detailId == null) { settingsOpen = false }
    var history by rememberSaveable { mutableStateOf(false) }
    var healthMetricKey by rememberSaveable { mutableStateOf<String?>(null) }
    // Exactly the behaviour the bottom bar had inline before it was reduced to five items:
    // switching tab clears every overlay and detail state. Kept as one function so the bar and
    // the "Plus" sheet cannot drift apart.
    val goToTab: (Int) -> Unit = { target ->
        healthMetricKey = null
        if (target == 3 && tab != 3) {
            routeOriginTab = tab.takeIf { it != 3 } ?: 0
            if (routePlanJson != null) vm.routeController.invalidate()
            routePlanJson = null
        }
        tab = if (target == 7) 0 else target
        detailId = null
        routeOpen = target == 3
        chosenPlanJson = null
        history = false
        testsOpen = false
        programsOpen = false
        programsHubOpen = false
        goalProgramsOpen = false
        assistantOpen = target == 7
        syncHubOpen = false
        syncPage = null
        coachOpen = false
        settingsOpen = false
        if (target == 2) librarySection = "exercises"
    }
    val selectFeature: (String) -> Unit = { feature ->
        healthMetricKey = null
        modal = null
        chosenPlanJson = null
        detailId = null
        testsOpen = false
        programsOpen = false
        programsHubOpen = false
        goalProgramsOpen = false
        assistantProgramId = null
        assistantOpen = false
        syncHubOpen = false
        syncPage = null
        history = false
        routeOpen = false
        coachOpen = false
        coachRoadmapId = null
        settingsOpen = false
        assistantSettingsOpen = false
        when (feature) {
            "coach" -> { tab = 5; coachOpen = true }
            "assistant" -> assistantOpen = true
            "roadmap" -> {
                coachRoadmapId = state.goals.firstOrNull { Coach.active(it) }?.id ?: "sample"
                coachOpen = true
            }
            "sync" -> syncHubOpen = true
            "health" -> goToTab(6)
            "training" -> goToTab(5)
            "exercises" -> goToTab(2)
            "goal-projects" -> goalProgramsOpen = true
            "tests" -> testsOpen = true
            "programs" -> programsHubOpen = true
            "running-program" -> programsOpen = true
            "body" -> modal = "body"
            "equipment" -> { librarySection = "equipment"; tab = 2 }
            "builder" -> modal = "builder"
            "routes" -> showRoutes(null)
            "progress" -> tab = 1
            "profile" -> tab = 4
            "settings" -> settingsOpen = true
            "assistant-settings" -> { settingsOpen = true; assistantSettingsOpen = true }
            // Sans cette branche, un identifiant inconnu — une destination renommée d'un côté
            // et pas de l'autre — fermait toutes les surfaces ouvertes et n'en ouvrait aucune,
            // sans un mot. C'est la forme silencieuse du défaut « Carte corporelle ouvre
            // Parcours » signalé à la recette. `tools/check_destinations.py` empêche la
            // divergence ; ceci la rend visible si elle survient quand même.
            else -> vm.message.value = "Destination inconnue : « $feature »."
        }
    }
    val openAssistantWithPrompt: (String) -> Unit = { prompt ->
        assistantInitialPrompt = prompt
        assistantInitialContextJson = null
        selectFeature("assistant")
    }
    val openAssistantWithContext: (String, AssistantContextSelection?) -> Unit = { prompt, selection ->
        assistantInitialPrompt = prompt
        assistantInitialContextJson = selection?.let { Codec.json.encodeToString(it) }
        assistantContextRequestId++
        selectFeature("assistant")
    }
    val openHealthMetric: (String) -> Unit = { key ->
        selectFeature("health")
        healthMetricKey = key
    }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val prepared by vm.prepared.collectAsStateWithLifecycle()
    val backupNeedsPassword by vm.backupNeedsPassword.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.message.value = null
        }
    }
    val jsonExport =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) {
            if(it==null) vm.cancelBackupExport()
            else protectedAction.request("Exporter la sauvegarde chiffrée") { vm.exportBackup(it) }
        }
    val csvExport =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
            it?.let {uri -> protectedAction.request("Exporter les données personnelles en CSV") {vm.exportCsv(uri)} }
        }
    val import =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            it?.let(vm::inspect)
        }
    Scaffold(
        topBar = {
            // Cycle 0.38 : le nom de l'application occupait le haut de CHAQUE écran, au-dessus
            // du titre de l'écran lui-même. Une personne qui ouvre l'application sait quelle
            // application elle a ouverte ; ce qu'elle cherche à savoir, c'est où elle est —
            // et chaque page le dit déjà, en grand, juste en dessous. Cette bande était donc
            // du décor répété quinze fois, et elle repoussait le vrai titre vers le bas.
            //
            // Il reste une rangée fine portant les deux seules actions globales, en icônes :
            // rien n'est retiré, la place revient au contenu.
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                if (!syncHubOpen) IconButton({ selectFeature("sync") }, Modifier.testTag("top-sync")) {
                    Icon(SportIcons.Sync, "Synchronisation", Modifier.size(22.dp))
                }
                IconButton({ selectFeature("settings") }, Modifier.testTag("top-settings")) {
                    Icon(SportIcons.Settings, "Paramètres", Modifier.size(22.dp))
                }
                IconButton({ modal = "navigate" }, Modifier.testTag("find-feature")) {
                    Icon(SportIcons.Search, "Rechercher", Modifier.size(22.dp))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            val primary = when {
                assistantOpen -> 7
                syncHubOpen || syncPage != null -> 6
                coachOpen || testsOpen || programsOpen || programsHubOpen || goalProgramsOpen || routeOpen || tab == 2 || tab == 5 -> 5
                tab == 1 -> 1
                tab == 6 -> 6
                else -> 0
            }
            val destinations = listOf(
                    Triple(0, "Aujourd’hui", SportIcons.Today),
                    Triple(5, "Entraînement", SportIcons.Library),
                    Triple(7, "Assistant", SportIcons.Assistant),
                    Triple(6, "Santé", SportIcons.Body),
                    Triple(1, "Progrès", SportIcons.Progress),
                )
            SignatureNavigation(destinations, primary, goToTab)
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
            if (!state.loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (routeOpen) {
                val routePlan = routePlanJson?.let { Codec.json.decodeFromString<Plan>(it) }
                screenStates.SaveableStateProvider("planner-${routePlan?.id ?: "free"}") {
                    RoutePlannerScreen(
                        vm,
                        state,
                        routePlan,
                        if (chosenPlan != null) "Retour à l’aperçu"
                        else if (modal == "calibration") "Retour aux repères"
                        else if (routeOriginTab == 0 && state.live != null) "Retour à la séance"
                        else if (routeOriginTab == 2) "Retour aux exercices"
                        else if (routeOriginTab == 4) "Retour au profil"
                        else if (routeOriginTab == 1) "Retour aux progrès"
                        else "Retour à Aujourd’hui",
                        returnFromRoutes,
                    )
                }
            } else if (detailId != null) {
                vm.pack.exercises
                    .find { it.id == detailId }
                    ?.let { exercise ->
                        screenStates.SaveableStateProvider("detail-${exercise.id}") {
                            ExerciseDetailScreen(
                                exercise,
                                if (chosenPlan != null) "Retour à l’aperçu"
                                else if (state.liveBenchmark != null && originTab == 0)
                                    "Retour au test"
                                else if (originTab == 0 && state.live != null) "Retour à la séance"
                                else if (originTab == 0) "Retour à Aujourd’hui"
                                else if (originTab == 1) "Retour aux progrès"
                                else "Retour aux exercices",
                                returnFromDetail,
                            )
                        }
                    }
            } else if (coachOpen) {
                screenStates.SaveableStateProvider("coach") {
                    CoachScreen(vm,state,{coachOpen=false; coachRoadmapId=null},showPlan,
                        {modal="activity";activity=null},{modal="pain";pain=null},
                        {selectFeature("equipment")},{modal="calibration"},
                        coachRoadmapId)
                }
            } else if (assistantOpen) {
                screenStates.SaveableStateProvider("assistant") {
                    AssistantScreen(vm,state,{assistantOpen=false; assistantInitialPrompt=""; assistantInitialContextJson=null}, assistantInitialPrompt,
                        initialContext = assistantInitialContextJson?.let { Codec.json.decodeFromString<AssistantContextSelection>(it) },
                        contextRequestId = assistantContextRequestId) { destination ->
                        when(destination.kind) {
                            "program" -> if(state.goalPrograms.any { it.id==destination.id }) {
                                selectFeature("goal-projects");assistantProgramId=destination.id
                            } else vm.message.value="Ce programme a été supprimé ou n’est plus disponible."
                            "goal" -> if(state.goals.any { it.id==destination.id }) {
                                selectFeature("coach");coachRoadmapId=destination.id
                            } else vm.message.value="Cet objectif a été supprimé ou n’est plus disponible."
                            "activity" -> state.activities.firstOrNull { it.id==destination.id }?.let { activity=it;modal="activity" }
                                ?: run { vm.message.value="Cette séance a été supprimée ou n’est plus disponible." }
                            "observation" -> state.observations.firstOrNull { it.id==destination.id }?.let { observation=it;modal="observation" }
                                ?: run { vm.message.value="Cette mesure a été supprimée ou n’est plus disponible." }
                            "pain" -> state.pain.firstOrNull { it.id==destination.id }?.let { pain=it;modal="pain" }
                                ?: run { vm.message.value="Cette déclaration a été supprimée ou n’est plus disponible." }
                            else -> selectFeature(destination.kind)
                        }
                    }
                }
            } else if (syncPage != null) {
                // Opaque, exclusive page inside Scaffold's safe area. Consume its insets
                // above, so the IME only adds the remaining keyboard obstruction.
                Surface(
                    modifier = Modifier.fillMaxSize().imePadding().testTag("sync-page"),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    when (syncPage) {
                        SyncPage.SAMSUNG -> SamsungHealthEntry { syncPage = null }
                        SyncPage.HEALTH_LIBRARY -> HealthConnectDataEntry(browseOnly=true,onSources={selectFeature("sync")},onAssistant={selectFeature("assistant")}) {syncPage=null}
                        SyncPage.HEALTH_CONNECT -> HealthConnectDataEntry(legacy={syncPage=null;modal="health-connect"}) { syncPage=null }
                        SyncPage.FILE_IMPORT -> ActivityFileImportScreen(vm) { syncPage = null }
                        SyncPage.HEALTH_BACKUP -> HealthBackupScreen { syncPage = null }
                        null -> Unit
                    }
                }
            } else if (syncHubOpen) {
                screenStates.SaveableStateProvider("sync-hub") {
                    SyncHubScreen(
                        vm = vm,
                        state = state,
                        dismiss = { syncHubOpen = false },
                        onOpenHealthConnect = { syncHubOpen = false; modal = "health-connect" },
                        onOpenSamsungHealth = { syncPage = SyncPage.SAMSUNG },
                        onOpenHealthArchive = { syncPage = SyncPage.HEALTH_CONNECT },
                        onOpenFileImport = { syncPage = SyncPage.FILE_IMPORT },
                        onOpenRoutes = { selectFeature("routes") },
                    )
                }
            } else if (goalProgramsOpen) {
                screenStates.SaveableStateProvider("goal-programs") {
                    GoalProgramsScreen(vm,state,{goalProgramsOpen=false},assistantProgramId)
                }
            } else if (settingsOpen) {
                screenStates.SaveableStateProvider("settings") {
                    var diagnosticsOpen by rememberSaveable { mutableStateOf(false) }
                    var rawSmokeTestOpen by rememberSaveable { mutableStateOf(false) }
                    var dataManagementOpen by rememberSaveable { mutableStateOf(false) }
                    if (diagnosticsOpen) {
                        DiagnosticsScreen { diagnosticsOpen = false }
                    } else if (rawSmokeTestOpen) {
                        RawModelSmokeTestScreen(vm) { rawSmokeTestOpen = false }
                    } else if (assistantSettingsOpen) {
                        AssistantSettingsScreen(
                            vm, state,
                            back = { assistantSettingsOpen = false },
                            openRawModelSmokeTest = { rawSmokeTestOpen = true },
                        )
                    } else if (dataManagementOpen) {
                        DataManagementScreen(
                            vm, state, protectedAction,
                            back = { dataManagementOpen = false },
                            openBackup = { modal = "backup-password" },
                            openCsvExport = { modal = "csv-export" },
                            openRestore = {
                                import.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                            },
                            openReset = { modal = "reset" },
                            openHealthBackup = { syncPage = SyncPage.HEALTH_BACKUP },
                        )
                    } else {
                        SettingsScreen(
                            vm = vm,
                            state = state,
                            dismiss = { settingsOpen = false },
                            openAssistantSettings = { assistantSettingsOpen = true },
                            openRawModelSmokeTest = { rawSmokeTestOpen = true },
                            openGoals = { selectFeature("coach") },
                            openPrograms = { selectFeature("goal-projects") },
                            openSync = { selectFeature("sync") },
                            openDiagnostics = { diagnosticsOpen = true },
                            openAdvancedPreferences = { modal = "settings" },
                            openBackup = { modal = "backup-password" },
                            openCsvExport = { modal = "csv-export" },
                            openRestore = {
                                import.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                            },
                            openReset = { modal = "reset" },
                            openDataManagement = { dataManagementOpen = true },
                        )
                    }
                }
            } else if (programsOpen) {
                screenStates.SaveableStateProvider("running-programs") {
                    RunningProgramsScreen(vm, state, { programsOpen = false }, { programsOpen = false; testsOpen = true }, showPlan)
                }
            } else if (programsHubOpen) {
                screenStates.SaveableStateProvider("programs-hub") {
                    ProgramsHubScreen(state, { programsHubOpen = false }) { entry ->
                        programsHubOpen = false
                        when (entry.destination) {
                            // A plan d'objectif opens on its own roadmap rather than on the
                            // generic one: the entry already knows which goal it stands for.
                            "roadmap" -> {
                                coachRoadmapId = entry.destinationId
                                coachOpen = true
                            }
                            "goal-projects" -> {
                                assistantProgramId = entry.destinationId
                                goalProgramsOpen = true
                            }
                            "activity" -> state.activities.firstOrNull { it.id==entry.destinationId }?.let { activity=it;modal="activity" }
                                ?: run { vm.message.value="Cette séance n’est plus disponible." }
                            else -> selectFeature(entry.destination)
                        }
                    }
                }
            } else if (testsOpen) {
                screenStates.SaveableStateProvider("benchmarks") {
                    BenchmarkHub(vm, state, { testsOpen = false }, showExercise, { programsOpen = true }) {
                        testsOpen = false
                        tab = 0
                    }
                }
            } else
                screenStates.SaveableStateProvider("tab-$tab") {
                    when (tab) {
                        0 ->
                            if (state.liveBenchmark != null)
                                BenchmarkLiveScreen(vm, state.liveBenchmark!!, showExercise) {
                                    modal = "pain"
                                    pain = null
                                }
                            else if (state.live != null)
                                LiveScreen(
                                    vm,
                                    state.live!!,
                                    busy,
                                    showExercise,
                                    { showRoutes(state.live?.plan) },
                                    {
                                        modal = "pain"
                                        pain = null
                                    },
                                )
                            else
                                Today(
                                    vm,
                                    state,
                                    busy,
                                    showPlan,
                                    { showRoutes(null) },
                                    {
                                        modal = "activity"
                                        activity = null
                                    },
                                    {
                                        modal = "pain"
                                        pain = null
                                    },
                                    {
                                        screenStates.removeState("calibration")
                                        modal = "calibration"
                                    },
                                    { testsOpen = true },
                                    { programsOpen = true },
                                    selectFeature,
                                    openAssistantWithPrompt,
                                    openHealthMetric,
                                )
                        1 ->
                            if (history)
                                HistoryScreen(
                                    state,
                                    vm,
                                    { history = false },
                                    {
                                        activity = it
                                        modal = "activity"
                                    },
                                    showPlan,
                                )
                            else
                                ProgressScreen(
                                    state,
                                    vm.pack,
                                    { history = true },
                                    {
                                        goal = null
                                        modal = "goal"
                                    },
                                    {
                                        goal = it
                                        modal = "goal"
                                    },
                                    {
                                        observation = null
                                        modal = "observation"
                                    },
                                    showExercise,
                                    { testsOpen = true },
                                    {
                                        observation = it
                                        modal = "observation"
                                    },
                                    { vm.deleteObservation(it) },
                                    openHealth = { selectFeature("health") },
                                )
                        5 -> TrainingHomeScreen(vm, state, showPlan, selectFeature,
                            { history = true; tab = 1 }, { modal = "activity" }, { modal = "calibration" })
                        6 -> HealthHomeScreen(
                            sources = { selectFeature("sync") },
                            archive = { syncPage = SyncPage.HEALTH_LIBRARY },
                            assistant = openAssistantWithContext,
                            initialMetricKey = healthMetricKey,
                        )
                        2 ->
                            LibraryScreen(
                                vm,
                                state,
                                showExercise,
                                showPlan,
                                { modal = "builder" },
                                {
                                    equipment = it
                                    modal = "equipment"
                                },
                                librarySection,
                                { librarySection = it },
                                { testsOpen = true },
                            )
                        4 ->
                            ProfileScreen(
                                vm,
                                state,
                                { modal = "settings" },
                                { modal = "observation" },
                                {
                                    pain = null
                                    modal = "pain"
                                },
                                {
                                    pain = it
                                    modal = "pain"
                                },
                                { modal = "backup-password" },
                                { modal = "csv-export" },
                                {
                                    import.launch(
                                        arrayOf(
                                            "application/json",
                                            "text/plain",
                                            "application/octet-stream",
                                        )
                                    )
                                },
                                { modal = "reset" },
                                { modal = "body" },
                            )
                    }
                }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        }
    }
    if (detailId == null && !routeOpen)
        chosenPlan?.let { p ->
            screenStates.SaveableStateProvider("preview-${p.id}") {
                var startError by rememberSaveable { mutableStateOf<String?>(null) }
                PlanDialog(
                    p,
                    vm.pack,
                    busy,
                    onDismiss = { chosenPlanJson = null },
                    onStart = {
                        startError = null
                        vm.start(p, onError = { startError = it }) {
                            chosenPlanJson = null
                            modal = null
                            programsOpen = false
                            testsOpen = false
                            coachOpen = false
                            tab = 0
                        }
                    },
                    exercise = showExercise,
                    route = { showRoutes(p) },
                    error = startError,
                )
            }
        }
    if (backupNeedsPassword)
        BackupPasswordDialog(false, busy, vm::cancelBackupImport, vm::unlockBackup)
    when (modal) {
        "backup-password" ->
            BackupPasswordDialog(true, busy, { modal = null }) { password ->
                try {
                    vm.prepareBackupExport(password)
                    modal = null
                    jsonExport.launch("programme-sport-${LocalDate.now()}.psbackup")
                } catch (_: Exception) {
                    vm.cancelBackupExport()
                    vm.message.value = "Le sélecteur de fichier n’a pas pu être ouvert. Réessayez."
                } finally {
                    password.fill('\u0000')
                }
            }
        "csv-export" ->
            Confirm(
                "Exporter un CSV non chiffré ?",
                "Le tableur pourra lire vos données personnelles et de santé sans mot de passe. Choisissez un emplacement privé. Pour une sauvegarde complète protégée, utilisez la sauvegarde chiffrée.",
                "Exporter le CSV lisible",
                { modal = null },
            ) {
                modal = null
                csvExport.launch("programme-sport-${LocalDate.now()}.csv")
            }
        "activity" ->
            ActivityForm(activity, state.activities, { modal = null }) { a ->
                vm.saveActivity(a) { modal = null }
            }
        "observation" ->
            ObservationForm(observation, state.observations, { modal = null }) { o ->
                vm.save("observation", o.id, Codec.json.encodeToString(o), o.at) { modal = null }
            }
        "goal" ->
            GoalForm(goal, vm.pack, { modal = null }) { g ->
                vm.save("goal", g.id, Codec.json.encodeToString(g)) { modal = null }
            }
        "pain" ->
            PainForm(pain, { modal = null; painSpotId = null },
                initialSpot = listOf("front", "back").flatMap(BodyLocation::spots).find { it.id == painSpotId }) { p ->
                vm.save("pain", p.id, Codec.json.encodeToString(p), p.at) { modal = null; painSpotId = null }
            }
        "navigate" -> FeatureFinder({ modal = null }, selectFeature)
        // Health Connect owns a FormDialog. Samsung and TCX own Pages and are routed
        // exclusively inside Scaffold above, never superimposed on the current tab.
        "health-connect" -> HealthConnectScreen(vm.health, { run -> vm.recordSyncRun(run) }, vm::reportScreenFailure) { modal = null }
        "body" -> BodyOverview(state, { modal = null }, { spot ->
            pain = null
            painSpotId = spot?.id
            modal = "pain"
        }, { p -> pain = p; painSpotId = null; modal = "pain" })
        "equipment" ->
            equipment?.let { e ->
                val returnFromEquipment = {
                    modal = if (equipmentFromCalibration) "calibration" else null
                    equipmentFromCalibration = false
                }
                EquipmentForm(e, returnFromEquipment) { v ->
                    vm.save("equipment", v.id, Codec.json.encodeToString(v)) {
                        returnFromEquipment()
                    }
                }
            }
        "settings" ->
            SettingsForm(state.settings, { modal = null }) { s ->
                vm.save("settings", "preferences", Codec.json.encodeToString(s)) { modal = null }
            }
        "calibration" ->
            if (detailId == null && chosenPlan == null) {
                screenStates.SaveableStateProvider("calibration") {
                    CalibrationForm(vm, state, { modal = null }, showPlan, showExercise) {
                        equipment = it
                        equipmentFromCalibration = true
                        modal = "equipment"
                    }
                }
            }
        "builder" ->
            Builder(vm, state, { modal = null }, course = { modal = null; testsOpen = true }) { p ->
                modal = null
                chosenPlanJson = Codec.json.encodeToString(p)
            }
        "reset" ->
            Confirm(
                "Effacer le journal local ?",
                "Sans sauvegarde, ces données ne pourront pas être récupérées. Cette action efface aussi les corrections et les séances en cours.",
                "Effacer",
                { modal = null },
            ) {
                protectedAction.request("Effacer le journal local et ses révisions") {vm.reset();modal=null}
            }
    }
    prepared?.let { b ->
        Confirm(
            "Restauration vérifiée",
            "${b.entries.size} événements valides, format ${b.schema}. Remplacer le journal actuel par cette sauvegarde ? Exportez d’abord le journal actuel si vous souhaitez le conserver.",
            "Remplacer le journal",
            { vm.prepared.value = null },
        ) {
            protectedAction.request("Remplacer le journal par la sauvegarde vérifiée") {vm.restore()}
        }
    }
}

@Composable
fun Today(
    vm: AppModel,
    state: Snapshot,
    busy: Boolean,
    preview: (Plan) -> Unit,
    routes: () -> Unit,
    add: () -> Unit,
    pain: () -> Unit,
    calibration: () -> Unit,
    tests: () -> Unit = {},
    programs: () -> Unit = {},
    navigate: (String) -> Unit = {},
    openAssistantPrompt: (String) -> Unit = {},
    openHealthMetric: (String) -> Unit = { navigate("health") },
) {
    val scope = rememberCoroutineScope()
    var declined by rememberSaveable { mutableStateOf(false) }
    var withoutEquipment by rememberSaveable { mutableStateOf(false) }
    var refreshTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60000)
            refreshTick = System.currentTimeMillis()
        }
    }
    val tick=remember(state.entries,refreshTick) {System.currentTimeMillis()}
    val calculation = computed(state.entries,declined,withoutEquipment,tick/60000) {
        val input=state.input(vm.pack).copy(declined=declined)
        Engine(vm.pack, Clock.fixed(Instant.ofEpochMilli(tick), ZoneOffset.UTC)).recommend(input) to Coach.build(vm.pack,input,state.tests,tick,withoutEquipment)
    }
    val rec=calculation.value?.first
    val trajectory=calculation.value?.second
    Page("") {
        TodaySignature(state, rec?.message, navigate, openHealthMetric)
        // The session of the day is the reason this screen exists, so it is what the eye lands
        // on: its name at headline weight, its duration as a figure, and the rest demoted. The
        // engine's own message and the reasons behind the choice are still here — folded, not
        // removed, per the "simplicité en surface, puissance en profondeur" this cycle adopts.
        //
        // Cycle 0.38 : c'est LE panneau surélevé de cet écran. Depuis que `Panel` est plat par
        // défaut, une surface est redevenue une promesse — « ceci mérite son propre plan » — et
        // la séance du jour est la seule chose de l'écran d'accueil qui la mérite.
        SignatureSurface(SignatureTone.WARM) {
            val session = trajectory?.sessions?.firstOrNull()
            if (session == null) {
                Text(
                    rec?.message ?: calculation.error ?: "Calcul des propositions…",
                    style = MaterialTheme.typography.titleMedium,
                )
                if (state.activities.isEmpty()) EmptyState(
                    SportIcons.Tests,
                    "Votre historique est vide",
                    "La prise de repères construit des références actuelles. Les charges des anciens " +
                        "programmes ne sont jamais utilisées comme performances.",
                    "Faire un test guidé",
                ) { navigate("tests") }
            } else {
                val p = session.plan
                Overline("Prochaine séance")
                Text(p.name, style = MaterialTheme.typography.displaySmall)
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Metric(HumanDuration.minutes(session.estimatedMinutes.toLong()), "durée")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                        IntensityBadge(session.intensity)
                        Text(
                            "Priorité ${session.priority.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Tokens.priorityColor(session.priority),
                        )
                    }
                }
                Text(
                    session.goals.joinToString { it.name }.ifBlank { "Entretien général" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WideButton("Voir la séance complète", !busy) { preview(p) }
                if (p.reasons.isNotEmpty()) {
                    var whyOpen by rememberSaveable { mutableStateOf(false) }
                    // Same wording as CoachScreen's own disclosure, deliberately: it is the same
                    // gesture. The two screens are mutually exclusive branches, so they are never
                    // composed together, but this file already carries a comment about a label
                    // shared between Home and Coach biting a test — hence the tag.
                    TextButton({ whyOpen = !whyOpen }, Modifier.testTag("today-why")) {
                        Text(if (whyOpen) "Masquer le raisonnement" else "Pourquoi cette séance ?")
                    }
                    if (whyOpen) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rec?.message?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        p.reasons.forEach {
                            Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick = add, label = { Text("Autre sport aujourd’hui") })
                AssistChip(onClick = pain, label = { Text("Douleur / restriction") })
                AssistChip(
                    onClick = { withoutEquipment = !withoutEquipment },
                    label = { Text(if (withoutEquipment) "Rétablir mon matériel" else "Sans matériel") },
                )
            }
            Secondary(
                if (declined) "Revoir les propositions" else "Aujourd’hui, je préfère me reposer"
            ) {
                declined = !declined
            }
        }
        if ("week" in state.settings.homeSections) ActivityWeekSummary(state.activities) { navigate("progress") }
        TodayContext(state, navigate, openAssistantPrompt)
        HomePersonalization(vm, state)
    }
}

@Composable
fun PlanDialog(
    plan: Plan,
    pack: Pack,
    busy: Boolean,
    onDismiss: () -> Unit,
    onStart: () -> Unit,
    exercise: (Exercise) -> Unit,
    route: () -> Unit,
    error: String? = null,
) {
    FormDialog(plan.name, onDismiss) {
        SignatureSurface(SignatureTone.WARM) {
            Overline(if (plan.calibration) "Prise de repères" else "Votre parcours de séance")
            Metric(plan.steps.size.toString(), "étapes")
            Text(plan.steps.map { blockLabel(it.block) }.distinct().joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium)
        }
        Empty(
            if (plan.calibration)
                "Prise de repères sous-maximale. Les quantités sont des cibles ajustables, pas une mesure de votre capacité."
            else "Les cibles sont distinctes du réalisé. Arrêtez ou adaptez si nécessaire."
        )
        plan.steps.forEachIndexed { index, s ->
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
              Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Overline("${index + 1} · ${blockLabel(s.block)}")
                Text(pack.exercises.first{it.id==s.exercise}.fr, style = MaterialTheme.typography.titleLarge)
                ExerciseDetailsTag { exercise(pack.exercises.first { it.id == s.exercise }) }
                Text(s.label())
                s.adjustment?.let { change ->
                    Text("Adaptation de cette séance", fontWeight = FontWeight.SemiBold)
                    Text(change.reason)
                    if (change.kind == "return")
                        Empty(
                            "La phase suivante exige des séries complètes, une technique maîtrisée et une marge ou un effort réel renseigné. Un échauffement seul ne fait pas avancer la reprise."
                        )
                }
                Text(s.instruction)
                Empty(s.purpose)
              }
            }
        }
        if (plan.sport == "run") Secondary("Préparer le parcours de cette course", route)
        error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("plan-start-error"),
            )
        }
        WideButton("Commencer cette séance", !busy, onStart)
    }
}

fun blockLabel(b: Block) =
    when (b) {
        Block.WARMUP -> "Échauffement"
        Block.MAIN -> "Travail"
        Block.CORE -> "Gainage"
        Block.MOBILITY -> "Mobilité"
        Block.COOLDOWN -> "Retour au calme"
    }

@Composable
fun LiveScreen(
    vm: AppModel,
    s: Session,
    busy: Boolean,
    exercise: (Exercise) -> Unit,
    routes: () -> Unit,
    pain: () -> Unit,
) {
    val runtime = vm.activeSession.runtime
    val owner = remember(s.id) { runtime.attach() }
    DisposableEffect(owner) { onDispose { runtime.detach(owner) } }
    fun sessionAction(kind: ActionKind, result: SetResult? = null, target: String? = null) {
        vm.action(kind, result, target, owner = owner)
    }
    var editor by rememberSaveable { mutableStateOf(false) }
    var full by rememberSaveable { mutableStateOf(false) }
    var finish by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var mono by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(s.id, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val clock = runtime.clock.now()
                now = clock.wall
                mono = clock.mono
                delay(1000) // Visible presentation only; no business transition or background tick.
            }
        }
    }
    val current = s.plan.steps.find { it.id == s.current }
    val e = vm.pack.exercises.find { it.id == current?.exercise }
    Page("") {
        SignatureSurface(SignatureTone.CALM) {
            Text("Séance en cours", style = SportType.overline)
            Text(s.plan.name, style = MaterialTheme.typography.displaySmall)
            if (s.plan.steps.isNotEmpty()) LinearProgressIndicator(progress = { s.done.size.toFloat()/s.plan.steps.size },
                modifier = Modifier.fillMaxWidth())
            Text("${s.actual.size} séries ou étapes enregistrées · ${s.done.size}/${s.plan.steps.size} exercices terminés",
                style = MaterialTheme.typography.bodyMedium)
        }
        if (s.plan.sport == "run") Secondary("Voir ou préparer le parcours", routes)
        Panel {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ full = !full }, Modifier.weight(1f)) {
                    Text(if (full) "Revenir au guidage" else "Toute la séance")
                }
                OutlinedButton(pain, Modifier.weight(1f)) { Text("Douleur") }
            }
        }
        if (full)
            s.plan.steps.forEach { step ->
                Panel(vm.pack.exercises.first { it.id == step.exercise }.fr) {
                    Text(step.label())
                    Text(
                        when (step.id) {
                            in s.done -> "Terminé"
                            in s.retired ->
                                "Suite remplacée ou retirée · ${s.actual.count { it.step == step.id }} résultat(s) conservé(s)"
                            in s.skipped -> "Non effectué"
                            in s.pending -> "À reprendre"
                            s.current -> "En cours"
                            else -> "À venir"
                        }
                    )
                    ExerciseDetailsTag {
                        exercise(vm.pack.exercises.first { it.id == step.exercise })
                    }
                    ResetStepButton(vm, s, step)
                }
            }
        else {
            SignatureSurface(SignatureTone.CALM) {
                Overline(if (current != null) blockLabel(current.block) else "Fin des étapes disponibles")
                if (current != null && e != null) {
                    ExerciseSketchPreview(e.id, Modifier.fillMaxWidth().height(160.dp))
                    ExerciseHeading(e.fr) { exercise(e) }
                    Text(current.label())
                    Text(current.instruction)
                }
                when (s.stage) {
                    Stage.REST -> {
                        val r =
                            s.timer?.let { SessionTime.remaining(it, BenchmarkClock(now, mono, vm.boot())).seconds }
                        if (r != null) CountdownDisplay("Repos", r, s.timer?.seconds ?: 0)
                        else Text("Temps inconnu · origine de l’horloge modifiée")
                        Empty(
                            if (r == 0)
                                "Repos prévu terminé. Passez à la suite quand vous êtes prêt."
                            else "Vous pouvez prolonger ou reprendre quand vous êtes prêt."
                        )
                        WideButton("Je suis prêt", !busy) { sessionAction(ActionKind.READY) }
                        Secondary("Ajouter 30 secondes") { sessionAction(ActionKind.EXTEND) }
                    }
                    Stage.TRANSITION -> {
                        Empty(
                            "Transition : installez-vous avant de reprendre. Aucune série n’est validée automatiquement."
                        )
                        if (
                            current != null ||
                                s.plan.steps.any { it.id !in s.done + s.pending + s.skipped }
                        )
                            WideButton("Prêt pour l’étape", !busy) { sessionAction(ActionKind.READY) }
                    }
                    Stage.PAUSED -> {
                        Text("Séance en pause", style = MaterialTheme.typography.titleLarge)
                        WideButton("Reprendre", !busy) { sessionAction(ActionKind.RESUME) }
                    }
                    Stage.WARMUP,
                    Stage.WORK,
                    Stage.COOLDOWN ->
                        if (current != null)
                            key(
                                s.id,
                                current.id,
                                s.actual.count { it.step == current.id },
                                s.corrections.count {
                                    !it.kind.startsWith("EDIT_PLAN") && it.kind != "UNDO_PLAN_EDIT"
                                },
                            ) {
                                current.seconds?.let { target ->
                                    val remaining =
                                        s.workTimer?.let {
                                            SessionTime.remaining(it, BenchmarkClock(now, mono, vm.boot())).seconds
                                        } ?: if (s.workTimer == null) target else null
                                    if (remaining != null) CountdownDisplay(
                                        if (current.perSide) "Durée · un côté"
                                        else "Durée de l’exercice",
                                        remaining,
                                        s.workTimer?.seconds ?: target,
                                    ) else Text("Temps inconnu · réinitialisation explicite nécessaire")
                                    if (s.workTimer == null || s.workTimer?.frozen != null)
                                        Secondary(
                                            if (s.workTimer == null) "Démarrer le minuteur"
                                            else "Reprendre le minuteur"
                                        ) {
                                            sessionAction(ActionKind.START_TIMER)
                                        }
                                    else if (remaining != null && remaining > 0)
                                        Secondary("Suspendre le minuteur") {
                                            sessionAction(ActionKind.PAUSE_TIMER)
                                        }
                                    if (s.workTimer != null)
                                        TextButton({ sessionAction(ActionKind.RESET_TIMER) }) {
                                            Text("Remettre le minuteur au départ")
                                        }
                                    Empty(
                                        if (remaining == 0)
                                            "Temps prévu écoulé. Renseignez et validez le réalisé lorsque vous avez terminé."
                                        else "Le minuteur ne remplit ni ne valide le réalisé."
                                    )
                                }
                                ActualForm(
                                    current,
                                    s.actual.count { it.step == current.id } + 1,
                                    busy,
                                ) { r ->
                                    sessionAction(ActionKind.VALIDATE, r)
                                }
                            }
                    else -> Unit
                }
            }
            if (current != null && current.id !in s.done && s.stage != Stage.PAUSED)
                Panel {
                    Secondary("Matériel occupé · remettre à plus tard") {
                        sessionAction(ActionKind.OCCUPIED)
                    }
                    Secondary("Ne pas effectuer cette étape") { sessionAction(ActionKind.SKIP) }
                }
            if (s.pending.isNotEmpty())
                Panel("À reprendre") {
                    s.pending.forEach { id ->
                        val step = s.plan.steps.first { it.id == id }
                        Secondary(vm.pack.exercises.first { it.id == step.exercise }.fr) {
                            sessionAction(ActionKind.RETURN, target = id)
                        }
                    }
                }
            val upcoming =
                s.plan.steps
                    .filter { it.id !in s.done + s.skipped + s.pending && it.id != s.current }
                    .take(2)
            if (upcoming.isNotEmpty())
                Panel("Ensuite") {
                    upcoming.forEach { step ->
                        Text(
                            vm.pack.exercises.first { it.id == step.exercise }.fr,
                            fontWeight = FontWeight.Medium,
                        )
                        Empty(step.label())
                        ExerciseDetailsTag {
                            exercise(vm.pack.exercises.first { it.id == step.exercise })
                        }
                    }
                }
        }
        SectionHeader("Adapter et contrôler")
        Secondary("Adapter la séance") { editor = true }
        SessionContextControls(vm,s,busy)
        if (LiveSessionEditing.canUndo(s))
            Secondary("Annuler la dernière adaptation") { vm.undoLiveEdit(s) }
        SessionCorrections(vm, s)
        if (s.stage != Stage.PAUSED) Secondary("Mettre en pause") { sessionAction(ActionKind.PAUSE) }
        Secondary("Terminer ou arrêter ici") { finish = true }
    }
    if (editor) LiveSessionEditor(vm, s) { editor = false }
    if (finish)
        Confirm(
            "Terminer la séance ?",
            "Seules les ${s.actual.size} séries ou étapes effectivement validées seront comptées. Les étapes restantes ne seront pas déclarées réalisées.",
            "Enregistrer et terminer",
            { finish = false },
        ) {
            sessionAction(if (s.done.size == s.plan.steps.size) ActionKind.FINISH else ActionKind.ABORT)
            finish = false
        }
}

@Composable
fun ActualForm(
    step: Step,
    ordinal: Int,
    busy: Boolean,
    existing: SetResult? = null,
    onSave: (SetResult) -> Unit,
) {
    var reps by rememberSaveable { mutableStateOf(existing?.reps?.toString() ?: "") }
    var seconds by rememberSaveable { mutableStateOf(existing?.seconds?.toString() ?: "") }
    var distance by rememberSaveable { mutableStateOf(existing?.distanceM?.let(::number) ?: "") }
    var kg by rememberSaveable { mutableStateOf(existing?.load?.kg?.let(::number) ?: "") }
    var rir by rememberSaveable { mutableStateOf(existing?.rir?.toString() ?: "") }
    var effort by rememberSaveable { mutableStateOf(existing?.rpe?.let(::number) ?: "") }
    var realRest by rememberSaveable { mutableStateOf(existing?.realRest?.toString() ?: "") }
    var technique by rememberSaveable {
        mutableStateOf(
            when (existing?.techniqueOk) {
                true -> "yes"
                false -> "no"
                null -> "unknown"
            }
        )
    }
    var context by rememberSaveable { mutableStateOf(existing?.context ?: "normal") }
    var error by remember { mutableStateOf<String?>(null) }
    Text("Réalisé · série $ordinal/${step.sets}", fontWeight = FontWeight.SemiBold)
    if (step.reps != null)
        Field(
            "Répétitions effectuées" + (if (step.perSide) " par côté" else ""),
            reps,
            { reps = it },
            "Cible : ${step.reps}",
            KeyboardType.Number,
        )
    if (step.seconds != null)
        Field(
            "Durée effectuée en secondes" + (if (step.perSide) " par côté" else ""),
            seconds,
            { seconds = it },
            "Cible : ${step.seconds}",
            KeyboardType.Number,
        )
    if (step.distanceM != null)
        Field("Distance effectuée en mètres", distance, { distance = it },
            keyboardType = KeyboardType.Number)
    if (step.load.kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND))
        Field("Charge réellement utilisée · ${step.load.label()}", kg, { kg = it },
            keyboardType = KeyboardType.Decimal)
    else Text(step.load.label())
    if (existing == null)
        TextButton({
            reps = step.reps?.toString() ?: ""
            seconds = step.seconds?.toString() ?: ""
            distance = step.distanceM?.toString() ?: ""
            kg = step.load.kg?.toString() ?: ""
        }) {
            Text("J’ai effectué exactement la cible")
        }
    if (step.block !in setOf(Block.WARMUP, Block.COOLDOWN)) {
        // Deux champs pour la même fin de série, l'un après l'autre : le RIR réel puis le
        // RPE réel. Un seul est demandé maintenant, et le second est déduit quand il peut
        // l'être — sans être enregistré comme déclaré. Voir SetEffortFields et EffortScale.
        SetEffortFields(rir, { rir = it }, effort, { effort = it }, repsExpected = step.reps != null)
        Field(
            "Repos avant cette série en secondes · facultatif",
            realRest,
            { realRest = it },
            "Inconnu si non mesuré",
            KeyboardType.Number,
        )
        Choose(
            "Technique",
            technique,
            linkedMapOf("unknown" to "Non évaluée", "yes" to "Maîtrisée", "no" to "Dégradée"),
        ) {
            technique = it
        }
        Choose(
            "Contexte",
            context,
            linkedMapOf(
                "normal" to "Habituel",
                "light" to "Allégé volontairement",
                "pain" to "Douleur",
                "calibration" to "Prise de repères",
                "return" to "Reprise après interruption",
                "illness" to "Maladie / récupération",
            ),
        ) {
            context = it
        }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    WideButton(if (existing == null) "Valider le réalisé" else "Enregistrer la correction", !busy) {
        try {
            val r = reps.takeIf { it.isNotBlank() }?.toIntOrNull()
            val sec = seconds.takeIf { it.isNotBlank() }?.toIntOrNull()
            val dist = distance.takeIf { it.isNotBlank() }?.let(::decimal)
            require(step.reps == null || r != null && r > 0)
            require(step.seconds == null || sec != null && sec > 0)
            require(step.distanceM == null || dist != null && dist > 0)
            val actualRir = rir.takeIf { it.isNotBlank() }?.toIntOrNull()
            val actualRpe = effort.takeIf { it.isNotBlank() }?.let(::decimal)
            val actualRest = realRest.takeIf { it.isNotBlank() }?.toIntOrNull()
            require(rir.isBlank() || actualRir != null && actualRir in 0..10)
            require(effort.isBlank() || actualRpe != null && actualRpe in 0.0..10.0)
            require(realRest.isBlank() || actualRest != null && actualRest >= 0)
            val load =
                if (step.load.kind in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND)) step.load
                else step.load.copy(kg = decimal(kg))
            require(load.valid())
            onSave(
                SetResult(
                    existing?.id ?: UUID.randomUUID().toString(),
                    step.id,
                    step.exercise,
                    step.block,
                    ordinal,
                    existing?.at ?: System.currentTimeMillis(),
                    load,
                    r,
                    sec,
                    dist,
                    actualRir,
                    actualRpe,
                    realRest = actualRest,
                    techniqueOk =
                        when (technique) {
                            "yes" -> true
                            "no" -> false
                            else -> null
                        },
                    context = context,
                    perSide = step.perSide,
                )
            )
        } catch (_: Exception) {
            error =
                "Vérifiez le réalisé et les valeurs facultatives. Aucun champ vide n’est remplacé par une estimation."
        }
    }
}

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.repeatOnLifecycle
import com.programmesport.*
import com.programmesport.outing.OutingNotification
import java.time.*
import com.programmesport.experience.training.LivePresence
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString

/** Table Experience canonique ; l'ordre historique du sélecteur reste prioritaire. */
internal fun sportName(id: String?): String = com.programmesport.experience.journal.SportNames.fr(id)
val sports = (listOf("strength", "run", "hyrox", "swim", "bike", "climb", "walk", "ruck", "mobility", "other") +
    com.programmesport.experience.journal.SportNames.ids).distinct().associateWithTo(linkedMapOf()) { sportName(it) }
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
    private var openLiveRequest by mutableLongStateOf(0L)
    private var openTodayRequest by mutableLongStateOf(0L)
    private var openOutingRequest by mutableLongStateOf(0L)
    private var openOutingId by mutableStateOf<String?>(null)
    /** Tracé GPX reçu par « Partager » (décision du propriétaire, 20/11/2026) : ouvert dans Itinéraire puis importé. */
    private var sharedGpx by mutableStateOf<android.net.Uri?>(null)

    private fun takeSharedGpx(intent: android.content.Intent?) {
        if (intent?.action != android.content.Intent.ACTION_SEND) return
        sharedGpx = intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)
            ?.takeIf { it.scheme == "content" }
    }

    private fun takeOutingIntent(intent: android.content.Intent?) {
        val id = OutingNotification.openRequest(intent?.action, intent?.getStringExtra(OutingNotification.EXTRA_ID))
        if (intent?.action == OutingNotification.OPEN_ACTION) {
            openOutingId = id
            openOutingRequest++
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ActiveSessionNotification.OPEN_SESSION) openLiveRequest++
        if (intent.action == HomeWidgets.OPEN_TODAY) openTodayRequest++
        takeOutingIntent(intent)
        takeSharedGpx(intent)
    }
    private val sessionNotificationPermission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        (application as SportApplication).activeSession.runtime.diagnostics.count(
            if (granted) "notifications_allowed" else "notifications_denied")
    }
    private val appLock: AppLockModel by viewModels()
    private val cameraModel: AppModel by viewModels()
    private val authenticator by lazy { SystemAppAuthentication(this, appLock.controller) }
    private val backupAuthentication by lazy {
        UnifiedBackupAuthentication(this, appLock.controller, cameraModel.unifiedBackupHandoff) { cameraModel.message.value=it }
    }
    private val backupExportPickers=mutableMapOf<String,androidx.activity.result.ActivityResultLauncher<String>>()
    private val backupRestorePickers=mutableMapOf<String,androidx.activity.result.ActivityResultLauncher<Array<String>>>()

    internal fun backupAuthorizationGeneration()=appLock.controller.authorizationGeneration
    internal fun requestUnifiedBackupAuthentication()=backupAuthentication.request()
    internal fun invalidateUnifiedBackupAuthentication()=backupAuthentication.cancel()
    internal fun cancelUnifiedBackup() {
        backupAuthentication.cancel()
        cameraModel.unifiedBackupHandoff.close()
    }
    private fun registerBackupExportPicker(operation:String):androidx.activity.result.ActivityResultLauncher<String> {
        backupExportPickers[operation]?.let {return it}
        val launcher=activityResultRegistry.register("unified-backup-export-$operation",ActivityResultContracts.CreateDocument("application/octet-stream")) {uri ->
            if(BuildConfig.DEBUG)android.util.Log.i("Backup","picker returned uri=${uri!=null} step=${cameraModel.unifiedBackupHandoff.state.value?.step} " +
                "sameOperation=${cameraModel.unifiedBackupHandoff.state.value?.operation==operation}")
            if(uri==null)cameraModel.unifiedBackupHandoff.clearIf(operation)
            else cameraModel.unifiedBackupHandoff.exportDestination(operation,uri)
            backupExportPickers.remove(operation)?.unregister()
        }
        if(cameraModel.unifiedBackupHandoff.state.value?.let {it.operation==operation && it.step==UnifiedBackupHandoff.Step.EXPORT_CHOOSING}==true)
            backupExportPickers[operation]=launcher
        else launcher.unregister()
        return launcher
    }
    private fun registerBackupRestorePicker(operation:String):androidx.activity.result.ActivityResultLauncher<Array<String>> {
        backupRestorePickers[operation]?.let {return it}
        val launcher=activityResultRegistry.register("unified-backup-restore-$operation",ActivityResultContracts.OpenDocument()) {uri ->
            if(uri==null)cameraModel.unifiedBackupHandoff.clearIf(operation)
            else cameraModel.unifiedBackupHandoff.pickedRestore(operation,uri)
            backupRestorePickers.remove(operation)?.unregister()
        }
        if(cameraModel.unifiedBackupHandoff.state.value?.let {it.operation==operation && it.step==UnifiedBackupHandoff.Step.RESTORE_CHOOSING}==true)
            backupRestorePickers[operation]=launcher
        else launcher.unregister()
        return launcher
    }
    internal fun launchUnifiedBackupExportPicker(operation:String) {
        val handoff=cameraModel.unifiedBackupHandoff
        // Passe finale du S21+ : « Choisir le fichier » fermait la fenêtre sans ouvrir de sélecteur, sans trace. Chaque sortie
        // est maintenant dite à l'écran et journalisée en debug (Backup), sans aucun contenu.
        fun trace(m:String) {if(BuildConfig.DEBUG)android.util.Log.i("Backup",m)}
        trace("export picker requested step=${handoff.state.value?.step} sameOperation=${handoff.state.value?.operation==operation}")
        if(!handoff.exportChoosing(operation)) {
            trace("exit: not EXPORT_READY")
            cameraModel.message.value="La sauvegarde n’est plus prête. Recommence depuis « Créer une sauvegarde »."
            return
        }
        val prepared=handoff.state.value?.prepared ?: run {
            trace("exit: nothing prepared")
            handoff.clearIf(operation)
            cameraModel.message.value="La sauvegarde n’a pas pu être préparée. Recommence depuis « Créer une sauvegarde »."
            return
        }
        val filename=when(prepared.scope) {
            UnifiedBackupScope.BOTH -> "Programme-Sport-${LocalDate.now()}.psbackup"
            UnifiedBackupScope.JOURNAL -> "Programme-Sport-Journal-${LocalDate.now()}.psbackup"
            UnifiedBackupScope.HEALTH -> "Programme-Sport-Sante-${LocalDate.now()}.pshealth"
        }
        try {registerBackupExportPicker(operation).launch(filename);trace("picker launched")}
        catch(t:RuntimeException) {trace("launch failed: ${t::class.java.simpleName}");handoff.clearIf(operation);cameraModel.message.value="Le fichier n’a pas pu être choisi. Réessaie."}
    }
    internal fun launchUnifiedBackupRestorePicker() {
        val operation=cameraModel.unifiedBackupHandoff.beginRestorePicker()
        try {registerBackupRestorePicker(operation).launch(arrayOf("*/*"))}
        catch(t:RuntimeException) {cameraModel.unifiedBackupHandoff.clearIf(operation);cameraModel.message.value="Le fichier n’a pas pu être choisi. Réessaie."}
    }
    private fun registerPendingBackupPicker() {
        cameraModel.unifiedBackupHandoff.state.value?.let {current ->
            when(current.step) {
                UnifiedBackupHandoff.Step.EXPORT_CHOOSING -> registerBackupExportPicker(current.operation)
                UnifiedBackupHandoff.Step.RESTORE_CHOOSING -> registerBackupRestorePicker(current.operation)
                else -> Unit
            }
        }
    }
    override fun onResume() {
        super.onResume()
        backupAuthentication.visible()
    }
    override fun onPause() {
        backupAuthentication.hidden()
        super.onPause()
    }

    override fun onDestroy() {
        backupAuthentication.cancel()
        backupExportPickers.values.toList().forEach {it.unregister()};backupExportPickers.clear()
        backupRestorePickers.values.toList().forEach {it.unregister()};backupRestorePickers.clear()
        authenticator.cancel()
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        appLock.controller.visible()
        (application as SportApplication).healthAuto.onVisible()
    }

    override fun onStop() {
        cameraModel.unifiedBackupHandoff.stopped()
        appLock.controller.hidden()
        (application as SportApplication).healthAuto.onHidden()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerPendingBackupPicker()
        if (savedInstanceState == null && intent?.action == ActiveSessionNotification.OPEN_SESSION) openLiveRequest++
        if (savedInstanceState == null && intent?.action == HomeWidgets.OPEN_TODAY) openTodayRequest++
        if (savedInstanceState == null) takeOutingIntent(intent)
        if (savedInstanceState == null) takeSharedGpx(intent)
        RecipeCapture.load(this)
        if (appLock.controller.state.value.enabled)
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        // D20 owns and clocks its isolated camera read explicitly; never prewarm it here.
        if (!BuildConfig.D20_ISOLATED_FIXTURE && !appLock.controller.state.value.locked)
            cameraModel.outdoorCamera.prepare("route-planner")
        setContent {
            val lockState by appLock.controller.state.collectAsState()
            val lockControls =
                LockControls(lockState, authenticator::request, authenticator::cancel)
            val recipeCapture by RecipeCapture.allowed.collectAsState()
            SideEffect {
                HealthWindowPrivacy.lock(window,lockState.enabled)
                HealthWindowPrivacy.recipeCapture(window, recipeCapture, BuildConfig.PRIVATE_RECIPE)
            }
            val vm: AppModel = viewModel()
            val journalGestures=remember(appLock.controller) {JournalGestureAuthority(
                generation={appLock.controller.authorizationGeneration},
                allowed={!appLock.controller.state.value.locked && !appLock.controller.state.value.busy &&
                    lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)},
                sourceGeneration={vm.dataEpoch.value})}
            SideEffect {vm.bindJournalGestureAuthority(journalGestures)}
            ObserveNarrationPresentation(vm)
            DisposableEffect(journalGestures) {onDispose {journalGestures.close()}}
            SideEffect { vm.setAmbitionPresentationActive(!lockState.locked) }
            LaunchedEffect(lockState.locked, vm) {
                if (!BuildConfig.D20_ISOLATED_FIXTURE && !lockState.locked)
                    vm.outdoorCamera.prepare("route-planner")
            }
            val dataEpoch by vm.dataEpoch.collectAsState()
            val centralNavigation: CentralNavigationMemory = viewModel()
            centralNavigation.ensureEpoch(dataEpoch)
            if (lockState.locked) centralNavigation.captureOpenEditors()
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
                CompositionLocalProvider(LocalJournalGestureAuthority provides journalGestures,LocalAppLock provides lockControls, LocalAssistantInputEnabled provides { !appLock.controller.state.value.locked }, LocalSportHaptics provides state.settings.haptics,
                    LocalGoalFormZone provides AmbitionPathFeedClock.presentationZone(state.settings)) {
                    // Guidage Outdoor : le réglage haptique suit aussi les vibrations écran éteint (VIBRATE).
                    LaunchedEffect(state.loaded,state.settings.haptics,state.settings.guidanceVibration,state.settings.guidanceVoice,state.settings.guidanceTurns,state.settings.guidanceWaypoints) {
                        if(!state.loaded)return@LaunchedEffect
                        ((application as SportApplication).outdoorGuidance.output as? AndroidGuidanceOutput)?.let {
                        it.hapticsAllowed=state.settings.haptics; it.vibrationAllowed=state.settings.guidanceVibration }
                        (application as SportApplication).outdoorGuidance.preferences(state.settings.guidanceVoice,state.settings.guidanceTurns,state.settings.guidanceWaypoints) }
                    // A reset/restore invalidates all old forms; a simple app lock preserves them.
                    key(dataEpoch) {
                        val contentHolder = rememberSaveableStateHolder()
                        if (lockState.locked) LockedAppScreen(lockControls)
                        else
                            contentHolder.SaveableStateProvider("sport-content") {
                                SportApp(vm, state, openLiveRequest, { openLiveRequest = 0L }, openOutingRequest, openOutingId,
                                    openTodayRequest = openTodayRequest, consumeOpenToday = { openTodayRequest = 0L },
                                    sharedGpx = sharedGpx, consumeSharedGpx = { sharedGpx = null }) {
                                    openOutingRequest = 0L
                                }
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
            // Aucun mot coupé, même à 200 % sur un écran étroit.
            FitText(title, MaterialTheme.typography.headlineMedium, Modifier.semantics { heading() })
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
fun WideButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) { Text(text) }
}

@Composable
fun Secondary(text: String, onClick: () -> Unit) {
    // Refonte : l'action secondaire est une surface tonale pleine, sans contour.
    FilledTonalButton(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(text) }
}

@Composable
fun Empty(text: String) {
    // Première impression (19/11) : un vrai état vide (« Aucun… », « Rien… », « Pas encore… ») est une petite carte calme
    // avec son icône ; les autres phrases restent des notes discrètes. Le texte est inchangé.
    val empty = Regex("^(Aucun|Aucune|Rien|Pas encore)\\b").containsMatchIn(text)
    if (empty) Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(18.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBadge(SportIcons.Info, MaterialTheme.colorScheme.onSurfaceVariant, 32.dp)
        Text(text, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
    } else Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

// These destinations are pages, not dialogs. They replace the current Scaffold content.
private enum class SyncPage { SAMSUNG, HEALTH_CONNECT, HEALTH_LIBRARY, FILE_IMPORT, HEALTH_BACKUP }

@Composable
fun SportApp(
    vm: AppModel,
    state: Snapshot,
    openLiveRequest: Long = 0L,
    consumeOpenLive: () -> Unit = {},
    openOutingRequest: Long = 0L,
    openOutingId: String? = null,
    openTodayRequest: Long = 0L,
    consumeOpenToday: () -> Unit = {},
    sharedGpx: android.net.Uri? = null,
    consumeSharedGpx: () -> Unit = {},
    consumeOpenOuting: () -> Unit = {},
) {
    val protectedAction=rememberProtectedAction {vm.message.value=it;vm.cancelBackupExport()}
    val civilClock = rememberCivilClock(state.settings)
    val welcomeContext = androidx.compose.ui.platform.LocalContext.current
    val welcomeMemory = LocalFirstUseMemory.current ?: remember(welcomeContext) {
        PreferencesFirstUseMemory(welcomeContext.applicationContext)
    }
    // Reuse the existing first-calibration presentation preference. The two-screen welcome
    // now explains that same first measurement; no new preference key or journal fact.
    val welcomeKey = com.programmesport.experience.discovery.FirstUse.TODAY_CALIBRATION.id
    var welcomeClosed by rememberSaveable {
        mutableStateOf(runCatching { welcomeKey in welcomeMemory.closed() }.getOrDefault(false))
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var modal by rememberSaveable { mutableStateOf<String?>(null) }
    var searchReturn by rememberSaveable { mutableStateOf(false) }
    val restoreSearch = { if (searchReturn) { searchReturn = false; modal = "navigate" } }
    val navigationMemory: CentralNavigationMemory = viewModel()
    val navigationDataEpoch by vm.dataEpoch.collectAsStateWithLifecycle()
    navigationMemory.ensureEpoch(navigationDataEpoch)
    var chosenPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.loaded, chosenPlanId) {
        val id = chosenPlanId
        if (state.loaded && id != null && (navigationMemory.previewPlan.value == null || navigationMemory.previewReview.value == null)) {
            chosenPlanId = null
            navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null
            vm.message.value = "L’aperçu temporaire n’a pas été repris. Ouvre une nouvelle proposition depuis ton programme."
        }
    }
    // Bilan d'une séance d'Entraînement 2027 (juste après la fin, ou ouvert depuis l'historique).
    var trainingRecapId by rememberSaveable { mutableStateOf<String?>(null) }
    val chosenPlan = navigationMemory.previewPlan.value?.takeIf { it.id == chosenPlanId }
    val chosenPreviewReview = navigationMemory.previewReview.value?.takeIf { it.shown == chosenPlan }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailShowEnglishName by rememberSaveable { mutableStateOf(false) }
    var originTab by rememberSaveable { mutableIntStateOf(0) }
    var routeOpen by rememberSaveable { mutableStateOf(false) }
    var routeOutingVisible by remember { mutableStateOf(false) }
    val outingRuntime = (androidx.compose.ui.platform.LocalContext.current.applicationContext as SportApplication).outdoorRecording
    LaunchedEffect(outingRuntime, state.loaded) {
        if (state.loaded) try { outingRuntime.refresh() }
        catch (c: kotlinx.coroutines.CancellationException) { throw c }
        catch (t: Throwable) {
            if (com.programmesport.ScreenFailures.fatal(t)) throw t
            vm.message.value = "Lecture de la sortie conservée impossible ; aucun enregistrement n'a été relancé."
        }
    }
    val outingFacts = recordingInput(outingRuntime)
    val outingBadge = com.programmesport.experience.outdoor.OutingRecording.badge(outingFacts, System.currentTimeMillis(), ZoneId.systemDefault())

    var routePlanId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.loaded, routePlanId) {
        val id = routePlanId
        if (state.loaded && id != null && navigationMemory.routePlan.value == null) {
            val canonical = centralNavigationPlan(id, vm.state.value)
            navigationMemory.routePlan.value = canonical
            if (canonical == null) {
                routePlanId = null
                vm.routeController.invalidate()
                vm.message.value = "La sortie reste accessible ; la séance temporaire doit être relue depuis ton programme."
            }
        }
    }
    var routeOriginTab by rememberSaveable { mutableIntStateOf(0) }
    var routeOpenSavedId by rememberSaveable { mutableStateOf<String?>(null) }
    var routeOpenSavedRequest by rememberSaveable { mutableLongStateOf(0L) }
    var measuredTraceId by rememberSaveable { mutableStateOf<String?>(null) }
    var openTraceRestore by rememberSaveable { mutableStateOf(false) }
    var measuredReturnActivityId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingTraceActivity by rememberSaveable { mutableStateOf<String?>(null) }
    var openedOutingRequest by rememberSaveable { mutableLongStateOf(0L) }
    var openedOutingId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.loaded, openOutingRequest) {
        if (!state.loaded || openOutingRequest == 0L) return@LaunchedEffect
        openedOutingId = openOutingId
        measuredTraceId=null;openTraceRestore=false
        openedOutingRequest++
        if (!routeOpen) routeOriginTab = tab
        routeOpen = true
        tab = 3
        modal = null
        detailId = null
        consumeOpenOuting()
    }
    val showRoutes: (Plan?) -> Unit = { plan ->
        navigationMemory.routeSessionId.value=null
        openedOutingId=null;openTraceRestore=false
        measuredTraceId = null
        measuredReturnActivityId = null
        val provenAssistantTransfer = plan == null && vm.routePlannerPrivateDraft.hasCurrentAssistantTransfer(vm.routeController)
        if (navigationMemory.routePlan.value != plan && !provenAssistantTransfer) vm.routeController.invalidate()
        navigationMemory.routePlan.value = plan
        routePlanId = plan?.id
        routeOriginTab = tab
        routeOpen = true
        tab = 3
    }
    // GPX partagé : Itinéraire d'abord (son ouverture peut vider le planificateur), puis l'import borné et vérifié.
    LaunchedEffect(sharedGpx) {
        val uri = sharedGpx ?: return@LaunchedEffect
        modal = null
        vm.pendingSharedGpx.value = uri
        showRoutes(null)
        consumeSharedGpx()
    }
    // Séance active (recette 0.46, WC-G46-TRAINING-01) : une surface qu'on ouvre et qu'on réduit, jamais
    // un remplacement d'Aujourd'hui. Une séance nouvelle et récente s'ouvre d'elle-même ; une séance restée
    // ouverte attend dans la barre de reprise ; un « réduire » est respecté jusqu'à la séance suivante.
    val screenStates = rememberSaveableStateHolder()
    var assistantOpen by rememberSaveable { mutableStateOf(false) }
    var liveOpen by rememberSaveable { mutableStateOf(false) }
    // L'orbe du dock (coque 2027) : un appui sans séance en cours demande l'aperçu de la prochaine séance proposée.
    var orbRequest by rememberSaveable { mutableLongStateOf(0L) }
    var liveSeenId by rememberSaveable { mutableStateOf<String?>(null) }
    var liveReturnRoute by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.loaded, state.live?.id) {
        val live = state.live
        if (state.loaded && live?.id != liveSeenId) {
            liveReturnRoute = false
            liveSeenId?.let {screenStates.removeState("live-session:$it")}
            liveSeenId = live?.id
            // An admitted older launch may finish while a newer session choice is being reviewed.
            // Its own onSaved callback already owns explicit resume; automatic presence must not replace that review.
            liveOpen = !assistantOpen && trainingRecapId == null && vm.sessionSwitchRetention.visibleOwnerState.value == null &&
                LivePresence.openOnLaunch(live, System.currentTimeMillis())
        }
    }
    LaunchedEffect(state.loaded, state.live?.id, openLiveRequest) {
        if (state.loaded && openLiveRequest != 0L) {
            liveOpen = state.live != null
            liveReturnRoute = routeOpen
            modal = null
            searchReturn = false
            trainingRecapId = null
            detailId = null
            routeOpen = false
            chosenPlanId = null; navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null
            consumeOpenLive()
        }
    }
    val liveVisible = liveOpen && !assistantOpen && state.live != null && state.liveBenchmark == null && !routeOpen && detailId == null
    val minimizeLive = {
        navigationMemory.captureOpenEditors()
        liveOpen = false
        if (liveReturnRoute) { routeOpen = true; liveReturnRoute = false }
    }
    val previewGestureCurrent = trainingGestureCurrent()
    val showPlan: (Plan) -> Unit = { p ->
        if (previewGestureCurrent() && navigationDataEpoch == vm.dataEpoch.value && state.loaded &&
            vm.previewHeadIds(vm.state.value.entries) == vm.previewHeadIds(state.entries)) {
            navigationMemory.previewReview.value = com.programmesport.experience.training.SessionPreviewAuthority.capture(
                p, vm.previewHeadIds(state.entries), civilClock.now, civilClock.zone, vm.sessionPreviewCatalogueDigest, navigationDataEpoch)
            navigationMemory.previewPlan.value = p
            chosenPlanId = p.id
        } else vm.message.value = "Cette proposition a changé. Relis les choix actuels avant d’ouvrir son aperçu."
    }
    val showExercise: (Exercise) -> Unit = {
        detailShowEnglishName = false
        originTab = tab
        detailId = it.id
        tab = 2
    }
    var activity by navigationMemory.activityDraft
    LaunchedEffect(pendingTraceActivity, state.activities, state.loaded) {
        if (!state.loaded) return@LaunchedEffect
        val id = pendingTraceActivity ?: return@LaunchedEffect
        val saved = state.activities.firstOrNull { it.id == id }
        pendingTraceActivity = null
        if (saved != null) {
            activity = saved
            modal = "activity-details"
        } else restoreSearch()
    }
    var goal by navigationMemory.goalDraft
    var managingProgressGoal by rememberSaveable { mutableStateOf<String?>(null) }
    var pain by navigationMemory.painDraft
    // La mesure en cours de correction, ou null pour une saisie neuve. Un brouillon comme les
    // autres : la boîte de dialogue survit à une rotation sans perdre la valeur saisie.
    var observation by navigationMemory.observationDraft
    var painZonePrefill by navigationMemory.painZonePrefill
    var painSpotId by rememberSaveable { mutableStateOf<String?>(null) }
    var librarySection by rememberSaveable { mutableStateOf("exercises") }
    var equipment by navigationMemory.equipmentDraft
    var equipmentFromCalibration by rememberSaveable { mutableStateOf(false) }
    // Each equipment form opened from calibration is a new sub-step: its abandoned fields never
    // restore into the next one, while the calibration modal memory itself is kept (B1).
    var calibrationEquipmentOpening by rememberSaveable { mutableIntStateOf(0) }
    var editObjectIds by rememberSaveable { mutableStateOf<Map<String, String>>(emptyMap()) }
    var editObjectsRestored by remember { mutableStateOf(false) }
    LaunchedEffect(state.loaded) {
        if (!state.loaded || editObjectsRestored) return@LaunchedEffect
        // A ViewModel keeps in-progress edits through rotation/lock. A new process may only
        // reread canonical objects; raw unsaved values are never reconstructed from Bundle.
        val fresh = vm.state.value
        if (activity == null) activity = fresh.activities.singleOrNull { it.id == editObjectIds["activity"] }
        if (goal == null) goal = fresh.goals.singleOrNull { it.id == editObjectIds["goal"] }
        if (pain == null) pain = fresh.pain.singleOrNull { it.id == editObjectIds["pain"] }
        if (observation == null) observation = fresh.observations.singleOrNull { it.id == editObjectIds["observation"] }
        if (equipment == null) equipment = fresh.equipment.singleOrNull { it.id == editObjectIds["equipment"] }
        val missing = (modal == "activity-details" && activity == null) ||
            (modal == "progress-goal-actions" && goal == null && managingProgressGoal == null)
        if (missing) {
            modal = null
            vm.message.value = "Cet élément n’a pas été retrouvé dans le journal. Tes données enregistrées sont conservées."
        }
        editObjectsRestored = true
    }
    LaunchedEffect(editObjectsRestored, activity?.id, goal?.id, pain?.id, observation?.id, equipment?.id) {
        if (editObjectsRestored) editObjectIds = buildMap {
            activity?.id?.let { put("activity", it) }; goal?.id?.let { put("goal", it) }
            pain?.id?.let { put("pain", it) }; observation?.id?.let { put("observation", it) }
            equipment?.id?.let { put("equipment", it) }
        }
    }
    var testsOpen by rememberSaveable { mutableStateOf(false) }
    var testRequest by rememberSaveable { mutableStateOf<String?>(null) }
    var returningBatteryRun by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.liveBenchmark?.id, state.benchmarks) {
        val live = state.liveBenchmark
        if (live?.conditions?.battery != null) returningBatteryRun = live.id
        else returningBatteryRun?.let { id ->
            val finished = state.benchmarks.firstOrNull { it.id == id && it.finished != null }
            finished?.conditions?.battery?.let { context ->
                testRequest = "battery:${context.batteryId}"
                testsOpen = true
                tab = 0
                returningBatteryRun = null
            }
        }
    }

    var programsOpen by rememberSaveable { mutableStateOf(false) }
    // Cycle 0.37: the single PROGRAMMES entry point. `programsOpen` keeps its meaning —
    // the adaptive running programme — and is now reached through the hub rather than
    // being one of two similarly-named destinations in "Plus".
    var programsHubOpen by rememberSaveable { mutableStateOf(false) }
    var ambitionOpen by rememberSaveable { mutableStateOf(false) }
    // Counts real openings of the creation sheet. An Activity recreation restores ambitionOpenSeen and
    // therefore keeps the same opening: the sheet's restored detailed view is not mistaken for a new one.
    var ambitionOpening by rememberSaveable { mutableIntStateOf(0) }
    var ambitionOpenSeen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ambitionOpen) {
        if (ambitionOpen && !ambitionOpenSeen) ambitionOpening++
        ambitionOpenSeen = ambitionOpen
    }
    // Question identities, not answers: closing/reopening must not restart the three-question budget.
    var creationQuestionIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var ambitionCatalogue by rememberSaveable { mutableStateOf(false) }
    var ambitionGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var ambitionRevisionGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    val pathFeedRead by vm.ambitionPathFeedRead.collectAsStateWithLifecycle()
    val pathFeedHeads = remember(state.loaded, state.entries) { state.entries.map { it.id }.sorted() }
    val pathFeedLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vm, state.loaded, pathFeedHeads, pathFeedLifecycle) {
        pathFeedLifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            val goals = if (state.loaded) state.goals.filter {
                com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(it)
            }.map { it.id } else emptyList()
            // Resume is a new read even when no canonical head changed. Only real safety
            // boundaries schedule another read; time alone never writes a revision.
            while (true) {
                vm.readAmbitionPathFeed(pathFeedHeads, goals)
                if (goals.isEmpty()) awaitCancellation()
                val now = System.currentTimeMillis()
                val next = AmbitionPathFeedClock.nextDeadline(state.pain, now) ?: awaitCancellation()
                delay((next - now).coerceAtLeast(1L))
            }
        }
    }
    // Never render an old scene for a new snapshot, even before its refresh effect has started.
    val pathFeed = if (state.loaded && !pathFeedRead.loading && pathFeedRead.headIds == pathFeedHeads) pathFeedRead.scene
        else com.programmesport.experience.ambition.AmbitionPathFeedScene()
    val openPathReview: (String) -> Unit = { id -> ambitionRevisionGoalId = id }
    val revisionController = vm.ambitionRevision
    val revisionScene by revisionController.presentation.collectAsStateWithLifecycle()
    val revisionAction by revisionController.action.collectAsStateWithLifecycle()
    val revisionBusy by revisionController.busy.collectAsStateWithLifecycle()
    val revisionError by revisionController.errorFr.collectAsStateWithLifecycle()
    val revisionDecidedGoalId by revisionController.decidedGoalId.collectAsStateWithLifecycle()
    LaunchedEffect(ambitionRevisionGoalId) {
        ambitionRevisionGoalId?.let(revisionController::open) ?: revisionController.close()
    }
    DisposableEffect(revisionController) { onDispose { revisionController.dismissReview() } }
    LaunchedEffect(revisionDecidedGoalId) {
        revisionDecidedGoalId?.let { id ->
            ambitionRevisionGoalId = null
            ambitionGoalId = id
            vm.readAmbitionPage(id)
            revisionController.close()
        }
    }
    var ambitionTestReturnGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var ambitionTestReturnAtelier by rememberSaveable { mutableStateOf(false) }
    var ambitionPlacementOpen by rememberSaveable { mutableStateOf(false) }
    var ambitionPlacementCandidateId by rememberSaveable { mutableStateOf<String?>(null) }
    var ambitionPracticeOpen by rememberSaveable { mutableStateOf(false) }
    var practicePreview by remember(ambitionPlacementOpen) { mutableStateOf<Plan?>(null) }
    val placementController = vm.ambitionPlacement
    val placementState by placementController.state.collectAsStateWithLifecycle()
    val practiceController = if (ambitionPracticeOpen) vm.ambitionPractice else null
    val practiceState = practiceController?.state?.collectAsStateWithLifecycle()?.value
    val practiceSavedGoalId by vm.ambitionPracticeSavedGoalId.collectAsStateWithLifecycle()
    LaunchedEffect(practiceController, ambitionGoalId, ambitionPlacementCandidateId) {
        val goalId = ambitionGoalId
        val candidateId = ambitionPlacementCandidateId
        if (practiceController != null && goalId != null && candidateId != null) practiceController.open(goalId, candidateId)
    }
    DisposableEffect(practiceController) { onDispose { practiceController?.discardReview() } }
    LaunchedEffect(practiceSavedGoalId) {
        practiceSavedGoalId?.let { id ->
            practiceController?.close()
            ambitionPracticeOpen = false
            ambitionPlacementOpen = false
            ambitionPlacementCandidateId = null
            ambitionGoalId = id
            vm.readAmbitionPage(id)
            vm.ambitionPracticeSavedGoalId.value = null
        }
    }
    val closeAmbitionPractice = {
        if (practiceController?.state?.value?.action?.phase != com.programmesport.experience.actions.ActionPhase.WRITING) {
            practiceController?.close()
            ambitionPracticeOpen = false
            ambitionPlacementOpen = ambitionGoalId != null && ambitionPlacementCandidateId != null
        }
    }
    LaunchedEffect(ambitionPlacementOpen, ambitionGoalId, ambitionPlacementCandidateId) {
        if (ambitionPlacementOpen) ambitionGoalId?.let { placementController.open(it, ambitionPlacementCandidateId) }
    }
    LaunchedEffect(placementState.action?.phase) {
        if (placementState.action?.phase == com.programmesport.experience.actions.ActionPhase.DONE) {
            ambitionPlacementOpen = false
            ambitionPlacementCandidateId = null
            placementController.close()
        }
    }
    val closeAmbitionPlacement = {
        if (placementState.action?.phase != com.programmesport.experience.actions.ActionPhase.WRITING) {
            placementController.close()
            ambitionPlacementOpen = false
            ambitionPlacementCandidateId = null
        }
    }
    val ambitionPage by vm.ambitionPage.collectAsStateWithLifecycle()
    val ambitionPageReading by vm.ambitionPageReading.collectAsStateWithLifecycle()
    LaunchedEffect(ambitionGoalId, state.entries) {
        ambitionGoalId?.let(vm::readAmbitionPage)
    }

    val proofInspector = vm.proofInspector
    val inspectedProof by proofInspector.state.collectAsStateWithLifecycle()
    DisposableEffect(proofInspector) { onDispose { proofInspector.close() } }
    val journalUndo by vm.journalUndo.collectAsStateWithLifecycle()
    val renderedJournalUndo=journalUndo
    val journalGesture=journalGestureLease()
    val journalUndoSecondsLeft by vm.journalUndoSecondsLeft.collectAsStateWithLifecycle()
    val declarationController = vm.ambitionDeclarations
    DisposableEffect(declarationController) { onDispose { declarationController.dismissReview() } }
    LaunchedEffect(ambitionOpen) { declarationController.dismissReview() }
    val declarationRecords by declarationController.records.collectAsStateWithLifecycle()
    val declarationReading by declarationController.reading.collectAsStateWithLifecycle()
    val declarationAction by declarationController.action.collectAsStateWithLifecycle()
    val declarationReceipt by declarationController.receipt.collectAsStateWithLifecycle()
    val declarationNotice by declarationController.notice.collectAsStateWithLifecycle()
    val ambitionController = vm.ambitionAtelier
    val ambitionScene by ambitionController.presentation.collectAsStateWithLifecycle()
    val ambitionAction by ambitionController.action.collectAsStateWithLifecycle()
    val ambitionCreationBusy by ambitionController.busy.collectAsStateWithLifecycle()
    val ambitionLocalReadState by ambitionController.modelState.collectAsStateWithLifecycle()
    val adoptedAmbitionId by ambitionController.adoptedGoalId.collectAsStateWithLifecycle()
    LaunchedEffect(adoptedAmbitionId) {
        if (adoptedAmbitionId != null) {
            creationQuestionIds = emptyList()
            navigationMemory.pendingCreationAnswer.value = ""
            navigationMemory.pendingCreationQuestionId.value = null
            navigationMemory.creationUiState.clear()
        }
    }
    val ambitionClarifications by ambitionController.clarifications.collectAsStateWithLifecycle()
    val ambitionEditingGoalId by ambitionController.editingGoalId.collectAsStateWithLifecycle()
    var focusedReferenceGoalId by rememberSaveable(navigationDataEpoch) { mutableStateOf<String?>(null) }
    var focusedReferenceRequirementId by rememberSaveable(navigationDataEpoch) { mutableStateOf<String?>(null) }
    val ambitionNotice by ambitionController.notice.collectAsStateWithLifecycle()
    val closeAmbitionAtelier = {
        navigationMemory.captureOpenEditors()
        if (ambitionAction?.phase != com.programmesport.experience.actions.ActionPhase.WRITING &&
            declarationAction?.phase != com.programmesport.experience.actions.ActionPhase.WRITING) {
            protectedAction.cancel(); declarationController.dismissReview()
            ambitionController.closeEditor(); ambitionOpen = false
            focusedReferenceGoalId = null; focusedReferenceRequirementId = null
        }
    }
    val openAmbitionTest: (String) -> Unit = { protocolId ->
        if (ambitionAction?.phase != com.programmesport.experience.actions.ActionPhase.WRITING &&
            ambitionScene.understanding.canConfirm) {
            val requestedProtocol = vm.pack.tests.singleOrNull { it.id == protocolId }
            if (requestedProtocol != null && requestedProtocol.guided == null &&
                !com.programmesport.chemin.c5.ManualBenchmarkProtocols.supports(requestedProtocol)) {
                vm.message.value = "Ce protocole est présent, mais sa saisie n'est pas encore raccordée. Aucun résultat n'est créé."
            } else if (requestedProtocol != null) {
                ambitionController.dismissReview()
                ambitionTestReturnGoalId = ambitionGoalId
                ambitionTestReturnAtelier = ambitionOpen
                ambitionOpen = false; ambitionGoalId = null
                testRequest = protocolId; testsOpen = true
            } else vm.message.value = "Ce test n'est pas disponible dans le catalogue actuel. Aucune mesure n'est créée."
        }
    }
    val restoreAmbitionAfterTest: () -> Boolean = {
        val previousGoal = ambitionTestReturnGoalId
        val previousAtelier = ambitionTestReturnAtelier
        if (previousGoal == null && !previousAtelier) false else {
            ambitionTestReturnGoalId = null; ambitionTestReturnAtelier = false
            ambitionGoalId = previousGoal
            if (previousAtelier) { ambitionOpen = true; ambitionController.refresh() }
            else previousGoal?.let(vm::readAmbitionPage)
            true
        }
    }

    var goalProgramsOpen by rememberSaveable { mutableStateOf(false) }
    var assistantProgramId by rememberSaveable { mutableStateOf<String?>(null) }
    var programReturnAmbitionId by rememberSaveable { mutableStateOf<String?>(null) }
    var assistantInitialPrompt by navigationMemory.assistantPrompt
    var assistantInitialContextJson by rememberSaveable { mutableStateOf<String?>(null) }
    var assistantContextRequestId by rememberSaveable { mutableLongStateOf(0L) }
    // Volatile source-bound Assistant→Créer transfer, never a restored permit.
    var assistantCreationTransfer by remember { mutableStateOf<String?>(null) }

    var assistantOriginKey by rememberSaveable { mutableStateOf<String?>(null) }
    var assistantOriginIntent by rememberSaveable { mutableStateOf<String?>(null) }
    var assistantReturnTab by rememberSaveable { mutableStateOf<Int?>(null) }
    var assistantReturnDetail by rememberSaveable { mutableStateOf<String?>(null) }
    // Presentation navigation only: identities/flags, never copied health values or GPS positions.
    var assistantScreenReturn by rememberSaveable { mutableStateOf<Map<String, String>>(emptyMap()) }
    var assistantScreenTitle by rememberSaveable { mutableStateOf("") }
    var syncHubOpen by rememberSaveable { mutableStateOf(false) }
    var syncPage by rememberSaveable { mutableStateOf<SyncPage?>(null) }
    var historyCatchUpChannel by rememberSaveable { mutableStateOf<String?>(null) }
    var coachRoadmapId by rememberSaveable { mutableStateOf<String?>(null) }
    var coachGoalSelectionRequest by rememberSaveable { mutableStateOf<String?>(null) }
    var coachOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(adoptedAmbitionId) {
        adoptedAmbitionId?.let { id ->
            // Leave the sheet so the existing canonical receipt/Undo snackbar remains reachable.
            ambitionOpen = false
            programsHubOpen = true
            ambitionCatalogue = false
            ambitionGoalId = id
            coachOpen = false
            ambitionController.consumeAdoptionNavigation(id)
        }
    }
    var coachReturnTab by rememberSaveable { mutableStateOf<Int?>(null) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var dataManagementOpen by rememberSaveable { mutableStateOf(false) }
    var assistantSettingsOpen by rememberSaveable { mutableStateOf(false) }
    // Recherche → destination : on ne rouvre la requête que lorsque plus aucune surface
    // ouverte par ce parcours ne reste. Un écran intermédiaire (test depuis Programmes,
    // page de synchro) se ferme d'abord sur son parent.
    val leaveSearchIfClear = {
        val covered = modal != null || routeOpen || detailId != null || chosenPlanId != null ||
            testsOpen || programsOpen || programsHubOpen || goalProgramsOpen || assistantOpen ||
            syncHubOpen || syncPage != null || settingsOpen || coachOpen || ambitionGoalId != null ||
            (liveOpen && state.live != null) || trainingRecapId != null
        if (!covered) restoreSearch()
    }
    val returnFromRoutes = {
        val backToActivity = measuredReturnActivityId
        routeOpen = false
        routeOpenSavedId = null
        measuredTraceId = null
        tab = routeOriginTab
        measuredReturnActivityId = null
        openTraceRestore=false;openedOutingId=null
        pendingTraceActivity = backToActivity
        if (backToActivity == null) leaveSearchIfClear()
    }
    val returnFromDetail = {
        detailId = null
        tab = originTab
        if (chosenPlanId == null) leaveSearchIfClear()
    }
    val closeCoach = {
        coachOpen = false; coachRoadmapId = null
        coachReturnTab?.let {tab=it}; coachReturnTab=null
        leaveSearchIfClear()
    }
    BackHandler(enabled = coachOpen && !testsOpen && detailId == null && chosenPlan == null) { closeCoach() }
    val closeGoalPrograms = {
        goalProgramsOpen = false
        val origin = programReturnAmbitionId
        programReturnAmbitionId = null
        if (origin != null) ambitionGoalId = origin else leaveSearchIfClear()
    }
    BackHandler(enabled = goalProgramsOpen && ambitionGoalId == null && detailId == null) { closeGoalPrograms() }
    BackHandler(enabled = assistantOpen && detailId == null) {
        assistantOpen = false; assistantInitialPrompt = ""; assistantInitialContextJson = null
        leaveSearchIfClear()
    }
    BackHandler(enabled = syncHubOpen && syncPage == null && detailId == null) { syncHubOpen = false; leaveSearchIfClear() }
    BackHandler(enabled = syncPage != null) { syncPage = null; leaveSearchIfClear() }
    BackHandler(enabled = programsOpen && detailId == null) { programsOpen = false; leaveSearchIfClear() }
    BackHandler(enabled = programsHubOpen && detailId == null && !programsOpen && !testsOpen && !coachOpen && !goalProgramsOpen) {
        programsHubOpen = false; leaveSearchIfClear()
    }
    BackHandler(enabled = testsOpen && detailId == null && !programsOpen) {
        testsOpen = false
        if (!restoreAmbitionAfterTest()) leaveSearchIfClear()
    }
    BackHandler(enabled = settingsOpen && detailId == null) { settingsOpen = false; leaveSearchIfClear() }
    BackHandler(enabled = liveVisible && detailId == null && !routeOpen && chosenPlan == null) { minimizeLive() }
    var history by rememberSaveable { mutableStateOf(false) }
    // P5 : Jour se lit au présent (« Aujourd'hui ») ou sur toute la vie (« Le Fil »).
    var jourView by rememberSaveable { mutableStateOf("today") }
    // C-15 : le widget sans séance en cours ouvre Jour, au présent, quel que soit l'écran laissé.
    LaunchedEffect(openTodayRequest) {
        if (openTodayRequest != 0L) {
            liveOpen = false
            modal = null; searchReturn = false; trainingRecapId = null; detailId = null; routeOpen = false; chosenPlanId = null; navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null
            tab = 0; jourView = "today"
            consumeOpenToday()
        }
    }
    var threadFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var threadReturnTab by rememberSaveable { mutableStateOf<Int?>(null) }
    var threadReturnView by rememberSaveable { mutableStateOf<String?>(null) }
    // P7 : l'espace Corps s'ouvre sur le Corps numérique ; la région ouverte et son retour survivent aux écrans qu'elle ouvre.
    // 3 gestes : l'onglet Corps rouvre le dernier sous-onglet choisi à la main (Corps ou Santé), même après un redémarrage.
    val bodyViewContext = LocalContext.current
    var bodyView by rememberSaveable { mutableStateOf(BodyViewChoice.read(bodyViewContext)) }
    val bodyAmbitionNavigation = rememberBodyAmbitionNavigation()
    var bodyRegion by rememberSaveable { mutableStateOf<String?>(null) }
    var bodyRegionReturn by rememberSaveable { mutableStateOf<String?>(null) }
    // Dernier retour d'un onglet atteint depuis la recherche (Exercices, Santé, Entraînement,
    // Progrès, Profil, Matériel). Posé avant le contenu : un retour interne de cet onglet,
    // enregistré plus tard, passe devant. Le journal ouvert depuis Progrès se referme d'abord.
    BackHandler(enabled = searchReturn && history && modal == null && detailId == null && !routeOpen &&
        chosenPlanId == null && !testsOpen && !programsOpen && !programsHubOpen && !goalProgramsOpen &&
        !assistantOpen && !syncHubOpen && syncPage == null && !settingsOpen && !coachOpen &&
        trainingRecapId == null) { history = false }
    BackHandler(enabled = searchReturn && !history && modal == null && detailId == null && !routeOpen &&
        chosenPlanId == null && !testsOpen && !programsOpen && !programsHubOpen && !goalProgramsOpen &&
        !assistantOpen && !syncHubOpen && syncPage == null && !settingsOpen && !coachOpen &&
        !(liveOpen && state.live != null) && trainingRecapId == null) { restoreSearch() }
    BackHandler(enabled = routeOpen) { returnFromRoutes() }
    BackHandler(enabled = detailId != null) { returnFromDetail() }
    var healthMetricKey by rememberSaveable { mutableStateOf<String?>(null) }
    var healthMetricRequest by rememberSaveable { mutableLongStateOf(0L) }
    // Exactly the behaviour the bottom bar had inline before it was reduced to five items:
    // switching tab clears every overlay and detail state. Kept as one function so the bar and
    // the "Plus" sheet cannot drift apart.
    val goToTab: (Int) -> Unit = goToTab@ { target ->
        navigationMemory.captureOpenEditors()
        if (revisionAction?.phase == com.programmesport.experience.actions.ActionPhase.WRITING) return@goToTab
        assistantScreenReturn = emptyMap(); assistantScreenTitle = ""
        programReturnAmbitionId = null
        ambitionGoalId = null
        ambitionOpen = false
        ambitionTestReturnGoalId = null; ambitionTestReturnAtelier = false
        ambitionRevisionGoalId = null; revisionController.close()
        threadReturnTab = null; threadReturnView = null
        searchReturn = false
        liveReturnRoute = false
        healthMetricKey = null
        if (target == 3 && tab != 3) {
            routeOriginTab = tab.takeIf { it != 3 } ?: 0
            if (routePlanId != null) vm.routeController.invalidate()
            routePlanId = null; navigationMemory.routePlan.value = null
        }
        tab = if (target == 7) 0 else target
        liveOpen = false
        detailId = null
        routeOpen = target == 3
        chosenPlanId = null; navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null
        history = false
        testsOpen = false
        programsOpen = false
        programsHubOpen = false
        goalProgramsOpen = false
        assistantOpen = target == 7
        syncHubOpen = false
        syncPage = null
        coachOpen = false
        coachReturnTab = null
        settingsOpen = false
        if (target == 2) librarySection = "exercises"
    }
    val openTimeline: (java.time.LocalDate) -> Unit = { day ->
        val origin = if(assistantOpen) 7 else tab
        val originView = jourView
        goToTab(0)
        threadReturnTab = origin; threadReturnView = originView
        jourView = "thread"; threadFocus = day.toString()
    }
    val selectFeature: (String) -> Unit = selectFeature@ { feature ->
        navigationMemory.captureOpenEditors()
        if (revisionAction?.phase == com.programmesport.experience.actions.ActionPhase.WRITING) return@selectFeature
        assistantScreenReturn = emptyMap(); assistantScreenTitle = ""
        programReturnAmbitionId = null
        ambitionGoalId = null
        ambitionOpen = false
        ambitionTestReturnGoalId = null; ambitionTestReturnAtelier = false
        ambitionRevisionGoalId = null; revisionController.close()
        searchReturn = false
        liveReturnRoute = false
        healthMetricKey = null
        liveOpen = false
        modal = null
        chosenPlanId = null; navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null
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
        coachReturnTab = null
        coachRoadmapId = null
        coachGoalSelectionRequest = null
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
            // La destination « Santé » ouvre Santé ; l’espace Corps du dock, lui, s’ouvre sur le Corps numérique.
            "health" -> { goToTab(6); bodyView = "health" }
            "training" -> goToTab(5)
            "exercises" -> goToTab(2)
            "goal-projects" -> goalProgramsOpen = true
            "tests" -> testsOpen = true
            "programs" -> { programsHubOpen = true; ambitionCatalogue = false }
            "running-program" -> programsOpen = true
            "body" -> modal = "body"
            "equipment" -> { librarySection = "equipment"; tab = 2 }
            "builder" -> modal = "builder"
            // V1.1 : « Créer » → un programme avec un objectif s'ouvre sur l'atelier, phrase vide.
            "ambition-new" -> {
                ambitionController.openCreation()
                ambitionOpen = true
            }
            "routes" -> showRoutes(null)
            "fiches" -> modal = "fiches"
            "progress" -> tab = 1
            // D-15 : l'ancien profil et les paramètres ne font plus qu'un écran, les Paramètres.
            "profile" -> settingsOpen = true
            "settings" -> settingsOpen = true
            "backup" -> syncPage = SyncPage.HEALTH_BACKUP
            "assistant-settings" -> { settingsOpen = true; assistantSettingsOpen = true }
            // Sans cette branche, un identifiant inconnu — une destination renommée d'un côté
            // et pas de l'autre — fermait toutes les surfaces ouvertes et n'en ouvrait aucune,
            // sans un mot. C'est la forme silencieuse du défaut « Carte corporelle ouvre
            // Parcours » signalé à la recette. `tools/check_destinations.py` empêche la
            // divergence ; ceci la rend visible si elle survient quand même.
            else -> vm.message.value = "Destination inconnue : « $feature »."
        }
    }
    val openCreation: () -> Unit = { selectFeature("ambition-new") }
    // Every entry point resolves the current journal identity before choosing its canonical page.
    val openGoal: (String?, Boolean) -> Unit = openGoal@ { id, restoreOrigin ->
        if (revisionAction?.phase == com.programmesport.experience.actions.ActionPhase.WRITING) return@openGoal
        val goal = vm.state.value.goals.firstOrNull { it.id == id }
        if (goal == null) {
            vm.message.value = "Cet objectif a été supprimé ou n'est plus disponible."
        } else if (com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal)) {
            selectFeature("programs")
            ambitionGoalId = goal.id
        } else {
            val origin = tab
            selectFeature("coach")
            coachRoadmapId = goal.id
            if (restoreOrigin) coachReturnTab = origin
        }
    }
    val openAssistantWithPrompt: (String) -> Unit = { prompt ->
        assistantInitialPrompt = prompt
        assistantInitialContextJson = null
        assistantContextRequestId++
        selectFeature("assistant")
    }
    val openAssistantWithContext: (String, AssistantContextSelection?) -> Unit = { prompt, selection ->
        assistantInitialPrompt = prompt
        assistantInitialContextJson = selection?.let { Codec.json.encodeToString(it) }
        assistantContextRequestId++
        selectFeature("assistant")
    }
    val askScreenContext: (AssistantContextSelection?, String) -> Unit = { selection, prompt ->
        val origin = buildMap<String, String> {
            put("tab", tab.toString()); put("jour", jourView); put("body", bodyView)
            put("programs", programsHubOpen.toString()); put("route", routeOpen.toString())
            put("live", liveOpen.toString()); put("creation", ambitionOpen.toString())
            state.live?.id?.takeIf { liveOpen }?.let { put("liveSession", it) }
            put("settings", settingsOpen.toString()); put("syncHub", syncHubOpen.toString())
            put("history", history.toString()); put("coach", coachOpen.toString())
            put("tests", testsOpen.toString()); put("runningPrograms", programsOpen.toString())
            put("goalPrograms", goalProgramsOpen.toString())
            ambitionGoalId?.let { put("ambition", it) }
            syncPage?.let { put("sync", it.name) }
            trainingRecapId?.let { put("recap", it) }
            detailId?.let { put("detail", it) }
            coachRoadmapId?.let { put("coachGoal", it) }
            coachReturnTab?.let { put("coachReturn", it.toString()) }
            testRequest?.let { put("testRequest", it) }
            assistantProgramId?.let { put("programId", it) }
            programReturnAmbitionId?.let { put("programReturnAmbition", it) }
            val metric = selection?.healthMetric
            if (metric != null) put("healthMetric", "${metric.metric}|${metric.unit}|${metric.sourceKey}")
            else healthMetricKey?.let { put("healthMetric", it) }
        }
        val title = when {
            trainingRecapId != null -> "ton bilan"
            liveOpen && state.live != null -> "ta séance"
            ambitionOpen -> "ton ambition"
            ambitionGoalId != null -> "ton programme"
            routeOpen -> "Outdoor"
            syncPage == SyncPage.HEALTH_BACKUP -> "ta sauvegarde"
            tab == 6 && bodyView == "health" -> "Santé"
            programsHubOpen -> "tes ambitions"
            tab == 5 -> "Entraîner"
            else -> "Jour"
        }
        trainingRecapId = null
        openAssistantWithContext(prompt, selection)
        assistantOriginKey = null; assistantOriginIntent = null
        assistantScreenReturn = origin; assistantScreenTitle = title
    }
    val restoreAssistantScreen: () -> Unit = {
        val origin = assistantScreenReturn
        assistantScreenReturn = emptyMap()
        assistantScreenTitle = ""
        assistantOpen = false; assistantInitialPrompt = ""; assistantInitialContextJson = null
        if (origin.isNotEmpty()) {
            goToTab(origin["tab"]?.toIntOrNull() ?: 0)
            jourView = origin["jour"] ?: "today"; bodyView = origin["body"] ?: "digital"
            programsHubOpen = origin["programs"] == "true"
            settingsOpen = origin["settings"] == "true"; syncHubOpen = origin["syncHub"] == "true"
            history = origin["history"] == "true"; coachOpen = origin["coach"] == "true"
            testsOpen = origin["tests"] == "true"; programsOpen = origin["runningPrograms"] == "true"
            goalProgramsOpen = origin["goalPrograms"] == "true"
            testRequest = origin["testRequest"]
            assistantProgramId = origin["programId"]
            programReturnAmbitionId = origin["programReturnAmbition"]
            routeOpen = origin["route"] == "true"
            val returnedSessionId = origin["liveSession"]
            liveOpen = origin["live"] == "true" && returnedSessionId != null && vm.state.value.live?.id == returnedSessionId
            ambitionGoalId = origin["ambition"]?.takeIf { id -> vm.state.value.goals.any { it.id == id } }
            if (origin["ambition"] != null && ambitionGoalId == null)
                vm.message.value = "Cette ambition n’est plus dans le journal. Tu peux retrouver tes autres ambitions."
            ambitionOpen = origin["creation"] == "true"
            trainingRecapId = origin["recap"]?.takeIf { id -> vm.state.value.sessions.any { it.id == id && it.finished != null } }
            if (origin["live"] == "true" && !liveOpen) {
                val finished = vm.state.value.sessions.singleOrNull { it.id == returnedSessionId && it.finished != null }
                if (finished != null) trainingRecapId = finished.id
                else vm.message.value = "Cette séance n’est plus active. Tu retrouves tes séances dans Entraîner."
            }
            syncPage = SyncPage.entries.firstOrNull { it.name == origin["sync"] }
            detailId = origin["detail"]?.takeIf { id -> vm.pack.exercises.any { it.id == id } }
            coachRoadmapId = origin["coachGoal"]; coachReturnTab = origin["coachReturn"]?.toIntOrNull()
            healthMetricKey = origin["healthMetric"]
            if (healthMetricKey != null) healthMetricRequest++
            if (ambitionOpen) {
                val editing = ambitionController.editingGoalId.value
                if (editing != null && vm.state.value.goals.none { it.id == editing }) {
                    ambitionController.closeEditor(); ambitionOpen = false
                    vm.message.value = "Cette ambition n’est plus disponible. Ton autre brouillon est conservé."
                } else if (ambitionController.presentation.value.understanding.confirmed) ambitionController.refresh()
            }
        } else leaveSearchIfClear()
    }
    BackHandler(enabled = assistantOpen && assistantScreenReturn.isNotEmpty() && detailId == null) { restoreAssistantScreen() }
    val openHealthMetric: (String) -> Unit = { key ->
        selectFeature("health")
        healthMetricKey = key
        healthMetricRequest++
    }
    val resumeLive = {
        liveReturnRoute = routeOpen
        routeOpen = false
        detailId = null
        chosenPlanId = null; navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null
        trainingRecapId = null
        modal = null
        liveOpen = state.live != null
    }
    val dispatchSessionSwitch: (com.programmesport.experience.training.OnDemandAction2027) -> Unit = { action ->
        when (action) {
            com.programmesport.experience.training.OnDemandAction2027.LOG_CLIMB -> { activity = null; modal = "activity" }
            com.programmesport.experience.training.OnDemandAction2027.CREATE_HYROX_GOAL -> { goal = null; modal = "goal" }
            com.programmesport.experience.training.OnDemandAction2027.SET_EASY_PACE,
            com.programmesport.experience.training.OnDemandAction2027.OPEN_PREFERENCES -> selectFeature("settings")
            com.programmesport.experience.training.OnDemandAction2027.TAKE_LUC_LEGER -> selectFeature("tests")
            com.programmesport.experience.training.OnDemandAction2027.RESUME_SESSION -> { resumeLive(); liveOpen = true }
            else -> Unit // Les recalculs typés restent dans l'hôte de consultation, sans écriture.
        }
    }
    BackHandler(enabled = ambitionGoalId != null && ambitionRevisionGoalId == null && chosenPlan == null && detailId == null && !ambitionOpen && !ambitionPlacementOpen && !ambitionPracticeOpen) {
        ambitionGoalId = null
    }
    if (ambitionRevisionGoalId != null) {
        var revisionPreview by remember(ambitionRevisionGoalId) { mutableStateOf<Plan?>(null) }
        val writingRevision by rememberUpdatedState(revisionAction?.phase == com.programmesport.experience.actions.ActionPhase.WRITING)
        val closeRevision = {
            if (!writingRevision) { revisionController.close(); ambitionRevisionGoalId = null }
        }
        ModalBottomSheet(onDismissRequest = closeRevision,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
                confirmValueChange = { value -> value != SheetValue.Hidden || !writingRevision })) {
            val scene = revisionScene
            if (scene != null) AmbitionRevision2027(scene, closeRevision,
                revisionController::prepareAdoption, revisionController::prepareKeep,
                onSession = { candidate ->
                    if (!writingRevision) {
                        revisionPreview = candidate.plan
                    }
                }, action = revisionAction, onConfirmAction = revisionController::confirm,
                onDismissAction = revisionController::dismissReview,
                onUndoAction = {renderedJournalUndo?.let {vm.undoJournalChange(it,journalGesture)}},
                onPrepareReconfirmation = revisionController::prepareReconfirmation,
                modifier = Modifier.fillMaxHeight(0.95f))
            else Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(revisionError ?: if (revisionBusy) "Lecture du chemin adopté et des faits actuels…" else "La comparaison n'est pas disponible.")
                TextButton(closeRevision, Modifier.heightIn(min = 48.dp)) { Text("Fermer sans décider") }
            }
        }
        revisionPreview?.let { plan -> AmbitionRevisionPreview2027(plan, vm.pack) { revisionPreview = null } }
    }
    inspectedProof?.let { inspection ->
        ProofSource2027(inspection, proofInspector::close, proofInspector::openCurrentVersion)
    }
    if (ambitionOpen) {
        val writingAtelier by rememberUpdatedState(ambitionAction?.phase == com.programmesport.experience.actions.ActionPhase.WRITING ||
            declarationAction?.phase == com.programmesport.experience.actions.ActionPhase.WRITING)
        val atelierSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
            confirmValueChange = { value -> value != SheetValue.Hidden || !writingAtelier })
        val dismissAtelierSheet = rememberAmbitionSheetDismissal(atelierSheetState, writingAtelier, closeAmbitionAtelier)
        ModalBottomSheet(onDismissRequest = dismissAtelierSheet, sheetState = atelierSheetState) {
            val ambitionModelReading by ambitionController.modelReading.collectAsState()
            VolatileUiStateHost(navigationMemory.creationUiState) {
            AmbitionAtelier2027(ambitionScene,
                { if (!writingAtelier) ambitionController.edit(it) },
                { if (!writingAtelier) ambitionController.confirmUnderstanding() },
                { if (!writingAtelier) ambitionController.showStep(it) },
                onClose = closeAmbitionAtelier,
                modelReading = ambitionModelReading,
                localReadState = ambitionLocalReadState,
                onRetryLocalRead = ambitionController::retryModelRead,
                focusedRequirementId = focusedReferenceRequirementId.takeIf { focusedReferenceGoalId == ambitionEditingGoalId },
                onSession = { candidate ->
                    if (!writingAtelier) {
                        ambitionController.dismissReview(); ambitionOpen = false; showPlan(candidate.plan)
                    }
                },
                onPrepareAdoption = { if (!writingAtelier) { declarationController.dismissReview(); ambitionController.prepareAdoption() } },
                action = ambitionAction, onConfirmAction = { if (!writingAtelier) ambitionController.confirmAdoption() },
                onDismissAction = { if (!writingAtelier) ambitionController.dismissReview() },
                sourceManagement = {
                    AmbitionDeclarations2027(declarationRecords, declarationReading,
                        declarationAction?.copy(undoSecondsLeft = journalUndoSecondsLeft.takeIf {
                            it > 0 && declarationReceipt?.undo === journalUndo }), declarationNotice,
                        enabled = ambitionAction?.phase != com.programmesport.experience.actions.ActionPhase.WRITING,
                        onPrepare = { label, scopeId, fields, id ->
                            ambitionController.dismissReview(); declarationController.prepare(label, scopeId, fields, id)
                        }, onDelete = { id -> ambitionController.dismissReview(); declarationController.prepareDelete(id) },
                        onDismiss = declarationController::dismissReview,
                        onUndo = {
                            renderedJournalUndo?.takeIf { it === declarationReceipt?.undo && vm.journalGestureAccepted(journalGesture) }?.let { vm.undoJournalChange(it,journalGesture); declarationController.dismissReview() }
                        },
                        onConfirm = {
                            declarationController.confirmationDigest?.let { digest ->
                                if (declarationController.requiresAuthentication)
                                    protectedAction.request("Supprimer cette déclaration") { declarationController.confirm(digest, true) }
                                else declarationController.confirm(digest)
                            }
                        })
                },
                clarification = ambitionClarifications,
                onConfigurationChange = { if (!writingAtelier) ambitionController.updateProtocolChoice(it) },
                onOpenTest = { if (!writingAtelier) openAmbitionTest(it) },
                onInspectSource = { source ->
                    if (!writingAtelier) {
                        ambitionController.dismissReview(); proofInspector.open(source)
                    }
                },
                creationQuestionIds = creationQuestionIds,
                onCreationQuestionAnswered = { id -> creationQuestionIds = (creationQuestionIds + id).distinct().take(3) },
                pendingCreationAnswer = navigationMemory.pendingCreationAnswer,
                pendingCreationQuestionId = navigationMemory.pendingCreationQuestionId,
                onAdvancedExerciseGoal = { modal = "exercise-goal" },
                creationBusy = ambitionCreationBusy,
                creationZoneId = civilClock.zone.id,
                onAsk = { askScreenContext(null, "Aide-moi à préciser cette ambition : " + ambitionScene.phrase) },
                compactCreation = ambitionEditingGoalId == null,
                openingId = ambitionOpening,
                phraseEditable = ambitionEditingGoalId == null,
                prepareLabelFr = if (ambitionEditingGoalId == null) "Vérifier et créer mon programme" else "Revoir les conditions de cette ambition",
                noticeFr = ambitionNotice,
                closeLabelFr = if (ambitionEditingGoalId == null) "Garder le brouillon et fermer" else "Fermer sans valider les conditions",
                onOpenThread = {
                    if (!writingAtelier) {
                        ambitionController.closeEditor(); ambitionOpen = false; ambitionGoalId = null
                        tab = 0; jourView = "thread"
                    }
                },
                modifier = Modifier.fillMaxHeight(0.95f))
            }
        }
    }
    if (ambitionPlacementOpen) {
        val writingPlacement = placementState.action?.phase == com.programmesport.experience.actions.ActionPhase.WRITING
        val writingPlacementNow by rememberUpdatedState(writingPlacement)
        ModalBottomSheet(onDismissRequest = closeAmbitionPlacement,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
                confirmValueChange = { value -> value != SheetValue.Hidden || !writingPlacementNow })) {
            val candidate = placementState.candidate
            if (candidate == null) Column(Modifier.fillMaxWidth().padding(20.dp).testTag("ambition-placement-loading"),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (placementState.busy) "Relecture de cette séance depuis les faits actuels…"
                    else placementState.errorFr ?: "Cette séance n'est plus proposée ; relis le chemin de l'ambition.")
                TextButton(closeAmbitionPlacement, Modifier.testTag("ambition-placement-back")) { Text("Retour à l'ambition") }
            } else Column {
                if (placementState.practiceAvailable && placementState.action == null && !placementState.busy && placementState.errorFr == null) {
                    TextButton({
                        placementController.dismissReview()
                        ambitionPlacementOpen = false
                        ambitionPracticeOpen = true
                    }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-practice-open")) {
                        Text("Choisir une pratique pour cette sortie")
                    }
                }
                AmbitionPlacement2027(candidate, placementState.result, placementState.action,
                placementState.reviewCurrent,
                onPrepare = { id, date, time, zone, offset -> placementController.prepare(id, date, time, zone, offset); Unit },
                onConfirm = { placementController.confirm(); Unit },
                onDismissReview = placementController::dismissReview,
                onClose = closeAmbitionPlacement,
                onUndo = {renderedJournalUndo?.let {vm.undoJournalChange(it,journalGesture)}},
                busy = placementState.busy, errorFr = placementState.errorFr,
                onPreview = { proposed -> if (!writingPlacement) {
                    placementController.dismissReview()
                    if (proposed.plan.steps.any { com.programmesport.chemin.c5.D37PracticeMarkers.read(it.id) != null })
                        practicePreview = proposed.plan
                    else showPlan(proposed.plan)
                } })
            }
        }
    }
    if (practiceController != null && practiceState != null) {
        val practiceWritingNow by rememberUpdatedState(practiceState.action?.phase == com.programmesport.experience.actions.ActionPhase.WRITING)
        ModalBottomSheet(onDismissRequest = closeAmbitionPractice,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
                confirmValueChange = { value -> value != SheetValue.Hidden || !practiceWritingNow })) {
            D37Practice2027(practiceState,
                onChooseTime = { practiceController.chooseTime(it); Unit },
                onPrepareDescent = { choice, input -> practiceController.prepareDescent(choice, input); Unit },
                onPrepareNight = { choice, input -> practiceController.prepareNight(choice, input); Unit },
                onInvalidateClock = { practiceController.invalidate(); Unit },
                onDiscardReview = practiceController::discardReview,
                onConfirm = { practiceController.confirm(); Unit },
                onClose = closeAmbitionPractice,
                onUndo = {renderedJournalUndo?.let {vm.undoJournalChange(it,journalGesture)}})
        }
    }
    practicePreview?.let { plan -> AmbitionRevisionPreview2027(plan, vm.pack) { practicePreview = null } }
    val recipeCapture by RecipeCapture.allowed.collectAsState()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val prepared by vm.prepared.collectAsStateWithLifecycle()
    val backupNeedsPassword by vm.backupNeedsPassword.collectAsStateWithLifecycle()
    val backupImportError by vm.backupImportError.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val actionDraft by vm.actionDraft.collectAsStateWithLifecycle()
    val actionView by vm.actionView.collectAsStateWithLifecycle()
    val actionReviewHeads by vm.actionReviewHeads.collectAsStateWithLifecycle()
    val visibleActionReceipt by vm.actionReceipt.collectAsStateWithLifecycle()
    val actionGestures=journalActionGestures(vm,actionDraft,visibleActionReceipt?.undo,journalGesture)
    val visibleActionHeads = remember(state.entries) { actionVisibleHeads(state.entries) }
    val staleAction = actionDraft != null && state.loaded && actionReviewHeads != null && actionReviewHeads != visibleActionHeads
    val observedStaleDraft=actionDraft
    val observedStaleHeads=actionReviewHeads
    LaunchedEffect(staleAction,observedStaleDraft,observedStaleHeads) {
        if (staleAction && observedStaleDraft!=null && vm.actionDraft.value===observedStaleDraft &&
            vm.actionReviewHeads.value==observedStaleHeads) {
            vm.dismissActionDraft()
            vm.message.value = "Le journal a changé. Ouvre un nouvel aperçu avant de confirmer."
        }
    }
    actionView?.takeUnless { staleAction }?.let { view ->
        val reviewWindow = LocalContext.current.healthActivity()?.window
        DisposableEffect(reviewWindow) {
            val release = HealthWindowPrivacy.acquire(reviewWindow)
            onDispose { release() }
        }
        ModalBottomSheet(onDismissRequest=actionGestures.dismiss,
            sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                ActionCard2027(view,
                    onConfirm=actionGestures.confirm,
                    onDismiss=actionGestures.dismiss,
                    onUndo=actionGestures.undo)
            }
        }
    }
    LaunchedEffect(message,journalUndo,journalGesture) {
        message?.let { text ->
            val receipt=journalUndo?.takeUnless {vm.actionReceipt.value?.undo===it}
            val result=snackbar.showSnackbar(text,actionLabel=if(receipt!=null) "Annuler" else null,
                duration=if(receipt!=null) SnackbarDuration.Long else SnackbarDuration.Short)
            if(!vm.journalGestureAccepted(journalGesture))return@LaunchedEffect
            if(result==SnackbarResult.ActionPerformed && receipt!=null)vm.undoJournalChange(receipt,journalGesture)
            else vm.dismissJournalUndo(receipt)
            if(vm.message.value==text)vm.message.value=null
        }
    }
    val jsonExport =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) {
            if(it==null) vm.cancelBackupExport()
            else protectedAction.request("Exporter la sauvegarde chiffrée") { vm.exportBackup(it) }
        }
    val startCsvExport=rememberCsvExportPicker(vm)
    val import =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            it?.let(vm::inspect)
        }
    val recordNavigation=ActivityRecordNavigation(
        correct={saved -> vm.run {
            val fresh=requireNotNull(vm.repo.activity(saved.id)) {"Cette activité n’est plus dans le journal. Aucune correction n’a été ouverte."}
            activity=fresh;modal="activity"
        }},
        remove={saved,done -> vm.deleteWorkout(saved.id) {done()}},
        openTrace={saved,id,done -> vm.run {
            requireOutdoorTracePresent((vm.getApplication<android.app.Application>() as SportApplication).outdoorRecording,id)
            done();openedOutingId=null;measuredTraceId=id;measuredReturnActivityId=saved.id;modal=null
            if(!routeOpen) {routeOriginTab=tab;routeOpen=true;tab=3}
        }},
        restoreTrace={saved ->
            openedOutingId=null;measuredReturnActivityId=saved.id;measuredTraceId=null;openTraceRestore=true;modal=null
            if(!routeOpen) {routeOriginTab=tab;routeOpen=true;tab=3}
        },
        // Fantôme : la trace devient le tracé du planificateur ; la référence reste en mémoire, rien n'est écrit.
        ghostReplay={_,plan,done ->
            vm.ghostSession.hold(plan);vm.routeController.showImported(listOf(plan.route))
            done();openedOutingId=null;measuredTraceId=null;measuredReturnActivityId=null;modal=null
            if(!routeOpen) {routeOriginTab=tab;routeOpen=true;tab=3}
        })
    // P1/P2 — le monde de soi, la lentille « Demander » et ses actions (aucune n'écrit : elles ouvrent des écrans).
    var weekReviewOpen by rememberSaveable { mutableStateOf(false) }
    var weekReviewSection by rememberSaveable { mutableIntStateOf(0) }
    var weekReviewSource by rememberSaveable { mutableStateOf(false) }
    var weekReviewAssistant by rememberSaveable { mutableStateOf(false) }
    val openPlanningGoalSource: (Goal, GoalProgram?) -> Unit = planningGoal@{ expectedGoal, expectedParent ->
        if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture)) return@planningGoal
        val freshState = vm.state.value
        val freshGoal = freshState.goals.singleOrNull { it.id == expectedGoal.id }
        val freshParent = expectedGoal.programId?.let { id -> freshState.goalPrograms.singleOrNull { it.id == id } }
        if (freshGoal != expectedGoal || freshParent != expectedParent || expectedGoal.programId != expectedParent?.id) {
            vm.message.value = "L’objectif ou son programme a changé. Relis sa source depuis la semaine."
        } else {
            weekReviewOpen = false; weekReviewSource = false
            if (expectedParent != null && com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(expectedGoal)) {
                selectFeature("goal-projects")
                assistantProgramId = expectedParent.id
                ambitionGoalId = expectedGoal.id
            } else {
                modal = null
                openGoal(expectedGoal.id, true)
            }
        }
    }
    val choosePlanningGoals: () -> Unit = {
        if (navigationDataEpoch == vm.dataEpoch.value && vm.journalGestureAccepted(journalGesture)) {
            weekReviewOpen = false; weekReviewSource = false
            selectFeature("coach")
            coachGoalSelectionRequest = UUID.randomUUID().toString()
        }
    }
    val selfHost = rememberSelfHost(vm, state)
    var askKeys by rememberSaveable { mutableStateOf("") }
    val askStack = remember(askKeys) { askKeys.split('\u001F').mapNotNull { com.programmesport.experience.copilot.SelfNode.parse(it.ifEmpty { null }) } }
    val askOpen: (com.programmesport.experience.copilot.SelfNode) -> Unit = { node -> askKeys = node.key }
    val askAct: (com.programmesport.experience.copilot.AskAction) -> Unit = { action ->
        askKeys = ""
        when (action) {
            is com.programmesport.experience.copilot.AskAction.Open -> when (val n = action.node) {
                is com.programmesport.experience.copilot.SelfNode.Goal -> openGoal(n.id, true)
                is com.programmesport.experience.copilot.SelfNode.Session -> vm.state.value.sessions.singleOrNull { it.id == n.id }?.let { source ->
                    if (source.finished != null) trainingRecapId = source.id
                    else if (vm.state.value.live?.id == source.id) { assistantOpen = false; resumeLive(); liveOpen = true }
                    else vm.message.value = "Cette séance n’est pas la séance active. Relis les séances conservées."
                } ?: run { vm.message.value = "Cette séance n’existe plus." }
                is com.programmesport.experience.copilot.SelfNode.SetRecord -> vm.state.value.sessions.singleOrNull {
                    it.id == n.sessionId && it.actual.any { s -> s.id == n.setId }
                }?.let { source ->
                    if (source.finished != null) trainingRecapId = source.id
                    else if (vm.state.value.live?.id == source.id) { assistantOpen = false; resumeLive(); liveOpen = true }
                    else vm.message.value = "La séance de cette série n’est plus active. Relis sa source."
                } ?: run { vm.message.value = "Cette série n’existe plus." }
                is com.programmesport.experience.copilot.SelfNode.Activity -> vm.state.value.activities.singleOrNull { it.id == n.id }?.let { activity = it; modal = "activity-details" } ?: run { vm.message.value = "Cette activité n’existe plus." }
                is com.programmesport.experience.copilot.SelfNode.Exercise -> vm.pack.exercises.firstOrNull { it.id == n.id }?.let(showExercise) ?: run { vm.message.value = "Cet exercice n’existe plus." }
                is com.programmesport.experience.copilot.SelfNode.Muscle -> askKeys = n.key
                is com.programmesport.experience.copilot.SelfNode.Route -> if(vm.state.value.routes.any { it.id == n.id }) {
                    showRoutes(null); routeOpenSavedRequest++; routeOpenSavedId = n.id
                } else vm.message.value = "Cet itinéraire n’existe plus."
                is com.programmesport.experience.copilot.SelfNode.Test -> vm.state.value.tests.singleOrNull { it.id == n.id }?.let {
                    testRequest = "result:${it.id}"; testsOpen = true
                } ?: run { vm.message.value = "Ce résultat de test n’existe plus." }
                is com.programmesport.experience.copilot.SelfNode.HealthMetric -> openHealthMetric(n.metric)
                is com.programmesport.experience.copilot.SelfNode.Period -> openTimeline(n.from)
            }
            com.programmesport.experience.copilot.AskAction.OpenPlanning -> { modal = "planning" }
            is com.programmesport.experience.copilot.AskAction.NotePain -> { pain = null; painSpotId = null; painZonePrefill = action.zoneFr; modal = "pain" }
            is com.programmesport.experience.copilot.AskAction.OpenTimeline -> openTimeline(action.day)
            com.programmesport.experience.copilot.AskAction.OpenHealthSettings -> selectFeature("assistant-settings")
            com.programmesport.experience.copilot.AskAction.OpenTests -> testsOpen = true
            is com.programmesport.experience.copilot.AskAction.PreviewPlan -> selfHost.plans[action.planId]?.let(showPlan)
                ?: run { vm.message.value = "Cette séance n'est plus proposée." }
        }
    }
    val askHandlers = AskHandlers(askAct) { scene, prompt, card ->
        askKeys = ""
        assistantOriginKey = scene.node.key
        assistantOriginIntent = scene.intents.firstOrNull { it.card == card }?.id
        assistantReturnTab = tab; assistantReturnDetail = detailId
        val reading = scene.intents.firstOrNull { it.card == card && it.kind != com.programmesport.experience.copilot.AskKind.ACTION }?.id
        val selection = com.programmesport.experience.copilot.CopilotReadings.selection(scene.node, reading)
            ?: scene.context?.let { c -> runCatching { AssistantContextSelection(c.kind, c.id, c.from, c.until, reading=reading) }.getOrNull() }
        if (selection != null) openAssistantWithContext(prompt, selection) else openAssistantWithPrompt(prompt)
    }
    // Retour à la région d'origine : quand l'écran qu'elle a ouvert se referme et que le Corps est de nouveau visible.
    val overlay = detailId != null || trainingRecapId != null || chosenPlanId != null || modal != null || coachOpen || testsOpen || assistantOpen || liveOpen
    BackHandler(enabled = threadReturnTab != null && tab == 0 && jourView == "thread" && !overlay) {
        val origin = requireNotNull(threadReturnTab)
        val originView = threadReturnView
        goToTab(origin)
        if(origin == 0) jourView = originView ?: "today"
    }
    LaunchedEffect(bodyRegionReturn, overlay, ambitionGoalId, tab, bodyView) {
        val back = bodyRegionReturn ?: return@LaunchedEffect
        if (overlay || ambitionGoalId != null) return@LaunchedEffect
        if (tab == 6 && bodyView == "digital") bodyRegion = back
        bodyRegionReturn = null
    }
    val narrationPolicy by vm.narrationPolicy.collectAsState()
    CompositionLocalProvider(LocalActivityRecordNavigation provides recordNavigation, LocalAsk provides askOpen,
        LocalGoalFormZone provides civilClock.zone,
        LocalSelfWorld provides selfHost.world, LocalAskAct provides askAct, LocalNarrate provides vm::narrate, LocalNarrationPolicy provides narrationPolicy, LocalDayWeather provides vm.dayWeatherHost,
        LocalOpenDigitalBody provides { goToTab(6); bodyView = "digital" },
        LocalAssistantContextRequest provides { assistantContextRequestId },
        LocalAssistantSurfaceActive provides { assistantOpen && !routeOpen && detailId == null && !coachOpen &&
            !ambitionOpen && ambitionGoalId == null && modal == null && trainingRecapId == null &&
            (!weekReviewOpen || weekReviewAssistant) },
        LocalWeekReview provides { weekReviewSource = false; weekReviewAssistant = false; weekReviewOpen = true }) {
    assistantCreationTransfer?.let { transfer ->
        AssistantCreationTransferHost(vm, transfer, { assistantContextRequestId },
            currentToken = { assistantCreationTransfer?.takeIf { ambitionOpen && !assistantOpen && !routeOpen && !coachOpen && trainingRecapId == null && modal == null && detailId == null } },
            dismiss = { if (assistantCreationTransfer == transfer) assistantCreationTransfer = null })
    }
    val weekSourceOverlay = detailId != null || trainingRecapId != null || chosenPlanId != null || modal != null || coachOpen || testsOpen || routeOpen
    if (weekReviewOpen && !(weekReviewAssistant && assistantOpen) && !(weekReviewSource && weekSourceOverlay)) WeekReview2027(vm, state, { weekReviewOpen = false },
        section = weekReviewSection, onSection = { weekReviewSection = it },
        source = { node ->
            weekReviewSource = true
            if (node is com.programmesport.experience.copilot.SelfNode.Test) assistantOpen = false
            askAct(com.programmesport.experience.copilot.AskAction.Open(node))
        },
        planning = { weekReviewSource = true; modal = "planning" },
        ask = { prompt, selection ->
            weekReviewSource = false; weekReviewAssistant = true
            assistantOriginKey = null; assistantOriginIntent = null
            val question = AssistantScreenQuestions.week(civilClock.day, civilClock.zone)
            askScreenContext(selection ?: question.selection, prompt)
            assistantScreenTitle = "ta semaine"
        })
    // While typing, give the transcript the space occupied by global tools. They
    // return with the keyboard closed; navigation callbacks and Android Back stay intact.
    val assistantKeyboardVisible = assistantOpen && detailId == null && !liveVisible && !coachOpen && WindowInsets.isImeVisible
    Scaffold(
        // Séance immersive : ni barre d'outils ni navigation tant que la séance est ouverte (elle se réduit par son chevron).
        topBar = { if (!(routeOpen && routeOutingVisible) && !liveVisible && !assistantKeyboardVisible) {
            // Cycle 0.38 : le nom de l'application occupait le haut de CHAQUE écran, au-dessus
            // du titre de l'écran lui-même. Une personne qui ouvre l'application sait quelle
            // application elle a ouverte ; ce qu'elle cherche à savoir, c'est où elle est —
            // et chaque page le dit déjà, en grand, juste en dessous. Cette bande était donc
            // du décor répété quinze fois, et elle repoussait le vrai titre vers le bas.
            //
            // Il reste une rangée fine portant les deux seules actions globales, en icônes :
            // rien n'est retiré, la place revient au contenu.
            Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                if (!assistantOpen) AssistantSpark { goToTab(7) }
                Spacer(Modifier.weight(1f))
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
            }
        } },
        bottomBar = { Column {
            // Reserve the receipt's height in Scaffold's content padding on every screen.
            // The Assistant keeps its own receipt above its composer.
            if (!assistantOpen) SnackbarHost(snackbar, Modifier.fillMaxWidth().testTag("global-receipt-dock"))
            if (!(routeOpen && routeOutingVisible)) OutdoorRecordingAccess2027(outingRuntime,outingBadge) {id ->
                if(outingRuntime.state.value.metadata?.id==id) {
                    openedOutingId=id
                    measuredTraceId=null;openTraceRestore=false
                    openedOutingRequest++
                    if(!routeOpen)routeOriginTab=tab
                    routeOpen=true;tab=3;modal=null;detailId=null
                }
            }
            if (!(routeOpen && routeOutingVisible) && !liveVisible) {
            state.live?.takeIf { state.loaded && !liveVisible && state.liveBenchmark == null }?.let { live ->
                var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000) }
                LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); minute = System.currentTimeMillis() / 60_000 } }
                val names = remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }
                val badge = remember(live, minute) { LivePresence.badge(live, names, System.currentTimeMillis(), ZoneId.systemDefault()) }
                val runtime = vm.activeSession.runtime
                LiveSessionBar(badge, { badge.restTimer?.let { SessionTime.remaining(it, runtime.clock.now()).seconds?.toLong() } }, open = {
                    resumeLive()
                })
            }
            val primary = when {
                settingsOpen -> -1
                liveVisible -> 5
                assistantOpen -> 7
                routeOpen -> 3
                syncHubOpen || syncPage != null -> 6
                coachOpen || testsOpen || programsOpen || programsHubOpen || goalProgramsOpen || routeOpen || tab == 2 || tab == 5 -> 5
                tab == 1 -> 6
                tab == 6 -> 6
                else -> 0
            }
            // Coque 2027 : quatre espaces et l'orbe de la séance au centre ; l'Assistant est l'étincelle du haut.
            val spaces = listOf(
                Space2027(0, "Jour", SportIcons.Today, Universe.TODAY, "today"),
                Space2027(5, "Entraîner", SportIcons.Library, Universe.TRAINING, "training"),
                Space2027(3, "Explorer", SportIcons.Routes, Universe.OUTDOOR, "map"),
                Space2027(6, "Corps", SportIcons.Body, Universe.HEALTH, "health"),
            )
            val live = state.live?.takeIf { state.liveBenchmark == null }
            val orb = live?.let { l ->
                val planned = l.plan.steps.sumOf { it.sets }.coerceAtLeast(1)
                OrbState.Resume(l.actual.size.toFloat() / planned, "${l.actual.size} ${if (l.actual.size <= 1) "série" else "séries"} sur $planned")
            } ?: OrbState.Start
            val startOrResume = { if (live != null) resumeLive() else { goToTab(5); orbRequest = System.currentTimeMillis() } }
            // Appui long sur l'orbe : les gestes les plus fréquents, à un pouce, depuis n'importe quel espace.
            val quick = listOf(
                QuickAction2027(if (live != null) "Reprendre" else "Séance du jour", SportIcons.Resume, "session") { startOrResume() },
                QuickAction2027("Activité libre", SportIcons.Edit, "activity") { activity = null; modal = "activity" },
                QuickAction2027("Douleur", SportIcons.Protection, "pain") { pain = null; modal = "pain" },
                QuickAction2027("Ma semaine", SportIcons.Today, "week-review") { weekReviewSource = false; weekReviewAssistant = false; weekReviewOpen = true },
                QuickAction2027("Créer", SportIcons.Edit, "ambition") { openCreation() },
                QuickAction2027("Assistant", SportIcons.Assistant, "assistant") { goToTab(7) },
            )
            // L'orbe incarné : l'intention vient du brief (calculé hors fil principal) ; sans lui, le geste de toujours.
            val generatingAssistant = vm.assistantPending.collectAsState().value != null
            val brief = remember(selfHost.world) { selfHost.world?.let(com.programmesport.experience.copilot.MorningBrief::compose) }
            val orbIntent = com.programmesport.experience.copilot.OrbIntents.of(live?.let { (orb as? OrbState.Resume)?.labelFr ?: "" }, brief, generatingAssistant, selfHost.world)
            // Keep the receipt and composer usable in short/large-text or IME viewports.
            // The conversation retains its own back/origin navigation while this temporary dock is occupied.
            if (!assistantOpen || (snackbar.currentSnackbarData == null && !assistantKeyboardVisible)) Dock2027(spaces, primary, goToTab, orb, {
                when (val t = orbIntent.tap) {
                    is com.programmesport.experience.copilot.OrbTap.Open -> askAct(t.action)
                    else -> startOrResume()
                }
            }, quick, orbIntent)
        } } },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
            // La lueur de l'espace courant, derrière tout le contenu.
            AmbientBackdrop(when {
                assistantOpen -> Universe.ASSISTANT
                routeOpen || tab == 3 -> Universe.OUTDOOR
                syncHubOpen || syncPage != null || tab == 6 || tab == 1 -> Universe.HEALTH
                tab == 5 || tab == 2 || coachOpen || testsOpen || programsOpen || programsHubOpen || goalProgramsOpen -> Universe.TRAINING
                else -> Universe.TODAY
            })
            if (!state.loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (!welcomeClosed && tab == 0 && !routeOpen && !liveVisible && !assistantOpen &&
                !syncHubOpen && syncPage == null && !settingsOpen && !programsHubOpen && !testsOpen &&
                !coachOpen && !ambitionOpen && ambitionGoalId == null && modal == null && chosenPlan == null &&
                trainingRecapId == null && state.liveBenchmark == null && state.goals.isEmpty() &&
                state.activities.isEmpty() && state.sessions.isEmpty() && state.tests.isEmpty() &&
                state.observations.isEmpty() && state.pain.isEmpty() && state.routes.isEmpty()) {
                CreationWelcome2027(onCreate = createWelcome@{
                    if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture) || tab != 0)
                        return@createWelcome
                    welcomeClosed = true
                    runCatching { welcomeMemory.close(welcomeKey) }
                    openCreation()
                }, onLater = laterWelcome@{
                    if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture) || tab != 0)
                        return@laterWelcome
                    welcomeClosed = true
                    runCatching { welcomeMemory.close(welcomeKey) }
                })
            } else if (routeOpen) {
                val programSessionId=navigationMemory.routeSessionId.value
                val storedRoutePlan=navigationMemory.routePlan.value?.takeIf {it.id==routePlanId}
                val routePlan=if(programSessionId==null || !state.loaded)storedRoutePlan
                    else OutdoorProgramSessions.find(state,programSessionId)
                screenStates.SaveableStateProvider("planner-${routePlan?.id ?: "free"}") {
                    Column(Modifier.fillMaxSize()) {
                    if (!routeOutingVisible) {
                        val routeContext by vm.routeController.state.collectAsStateWithLifecycle()
                        val savedRoute = routeContext.selected?.id?.takeIf { id -> state.routes.any { it.id == id } }
                        val linkedSession = programSessionId?.takeIf { id -> state.sessions.any { it.id == id } }
                        AssistantContextEntry(AssistantScreenQuestions.outdoor(savedRoute, linkedSession), askScreenContext)
                    }
                    Box(Modifier.weight(1f)) {
                    RoutePlannerScreen(
                        vm,
                        state,
                        routePlan,
                        if (chosenPlan != null) "Retour à l’aperçu"
                        else if (modal == "calibration") "Retour aux repères"
                        else if (liveOpen) "Retour à la séance"
                        else if (searchReturn) "Retour à la recherche"
                        else if (routeOriginTab == 2) "Retour aux exercices"
                        else if (routeOriginTab == 4) "Retour au profil"
                        else if (routeOriginTab == 1) "Retour aux progrès"
                        else "Retour à Aujourd’hui",
                        returnFromRoutes,
                        onOutingVisibilityChanged = { routeOutingVisible = it },
                        programSessionId=programSessionId,
                        openSavedRouteId = routeOpenSavedId, openSavedRouteRequest = routeOpenSavedRequest,
                        onOpenActivity = {saved -> activity=saved;modal="activity-details"},
                        consultedTraceId = measuredTraceId,
                        onConsultTrace = { measuredTraceId = it },
                        openRecordingId = openedOutingId, openRecordingRequest = openedOutingRequest,
                        openTraceRestore=openTraceRestore,
                    )
                    }
                    }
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
                                else if (liveOpen) "Retour à la séance"
                                else if (searchReturn) "Retour à la recherche"
                                else if (originTab == 0) "Retour à Aujourd’hui"
                                else if (originTab == 1) "Retour aux progrès"
                                else "Retour aux exercices",
                                // Depuis la séance en cours : l'explorateur suit le tempo prescrit de cet exercice.
                                tempo = state.live?.takeIf { liveOpen && chosenPlan == null }?.plan?.steps?.firstOrNull { it.exercise == exercise.id }?.tempo,
                                // Famille 12 : la fiche dit la dose de la séance d'où l'on vient (aperçu ou séance en cours) et
                                // l'étape d'apprentissage tirée du journal. Le produit nomme l'état `liveOpen` (Claude : `liveVisible`).
                                pack = vm.pack,
                                sessionStep = (chosenPlan ?: state.live?.takeIf { liveOpen }?.plan)?.steps?.firstOrNull { it.exercise == exercise.id },
                                activities = state.activities,
                                showEnglishName = detailShowEnglishName,
                                onBack = returnFromDetail,
                            )
                        }
                    }
            } else if (liveVisible) {
                // Entraînement 2027 : la séance comme objet vivant (TRAINING-2027), réductible.
                screenStates.SaveableStateProvider("live-session:${state.live!!.id}") {
                VolatileUiStateHost(navigationMemory.sessionUiState("live", state.live!!.id)) {
                val routeSourceSessionId=state.live!!.id
                TrainingLiveHost(
                    vm,
                    state,
                    state.live!!,
                    busy,
                    showExercise,
                    {
                        val source=vm.state.value.live?.takeIf {it.id==routeSourceSessionId}
                        if(source!=null) {
                            showRoutes(OutdoorProgramSessions.plan(source))
                            navigationMemory.routeSessionId.value=source.id
                        } else vm.message.value="La séance ouverte a changé ; rouvre sa sortie depuis sa fiche."
                    },
                    {
                        modal = "pain"
                        pain = null
                    },
                    finished = { trainingRecapId = it; liveOpen = false },
                    minimize = minimizeLive,
                    onAsk = askScreenContext,
                )
                }
                }
            } else if (ambitionGoalId != null) {
                val page = ambitionPage?.takeIf { it.goalId == ambitionGoalId }
                if (page == null) Column(Modifier.fillMaxSize().padding(16.dp)) {
                    TextButton({ ambitionGoalId = null }) { Text(if (goalProgramsOpen) "Retour au programme" else if (coachOpen) "Retour au Coach" else "Retour aux ambitions") }
                    Text(if (ambitionPageReading) "Lecture des faits de ton ambition…" else "Cette ambition ne peut pas être affichée. Aucun fait n'est inventé.")
                } else screenStates.SaveableStateProvider("ambition:${page.goalId}") {
                val programReading = computed(page.goal, state.entries, civilClock.day, civilClock.zone.id, civilClock.refresh) {
                    val now = System.currentTimeMillis()
                    val sourceGoal = requireNotNull(state.goals.singleOrNull { it.id == page.goalId }) { "Cette ambition a changé : relis le programme." }
                    val sheet = com.programmesport.programme.CanonicalProgramContext.resolve(sourceGoal,
                        state.goalPrograms, now, civilClock.zone, vm.pack.exercises).sheet
                    val readings = com.programmesport.programme.ProgramProgress.read(sheet,
                        state.input(vm.pack), state.tests, now, state.observations, civilClock.zone)
                    val references = com.programmesport.programme.ProgramReferences.fromReadings(readings)
                    val firstReferences = FirstProgramReferenceBinding.readForGoal(vm.repo, vm.pack, sourceGoal,
                        references, page.path.sessions)
                    Triple(ProgramProgressBinding.read(readings, civilClock.zone, ambitionId = page.goalId), references, firstReferences)
                }
                AmbitionDetail2027(page, availableDays = state.settings.weeklyMinutes.orEmpty().filterValues { it > 0 }.keys,
                    firstReferences = programReading.value?.third?.let { it.copy(sourceCurrent = it.matches(state)) },
                    onChooseReferenceConditions = { requirementId ->
                        val reading = programReading.value?.third
                        if (navigationDataEpoch == vm.dataEpoch.value && reading?.matches(vm.state.value) == true && reading.actionable &&
                            reading.needs.any { need -> need.protocols.any { it.requirementId == requirementId } }) {
                            focusedReferenceGoalId = page.goalId; focusedReferenceRequirementId = requirementId
                            ambitionController.openGoal(page.goalId); ambitionOpen = true
                        } else vm.message.value = "Les repères ont changé. Relis le programme avant de choisir ses conditions."
                    },
                    onOpenReferenceTest = { protocolId ->
                        val reading = programReading.value?.third
                        val option = reading?.needs?.flatMap { it.protocols }?.firstOrNull {
                            it.canOpen && it.option.protocol.id == protocolId && vm.pack.tests.any { current -> current == it.option.protocol }
                        }
                        if (navigationDataEpoch == vm.dataEpoch.value && page.isCurrent && reading?.matches(vm.state.value) == true && reading.actionable && option != null) {
                            ambitionTestReturnGoalId = page.goalId; ambitionTestReturnAtelier = false
                            ambitionGoalId = null; testRequest = protocolId; testsOpen = true
                        } else vm.message.value = "Le protocole ou ses conditions ont changé. Relis ce repère avant d’ouvrir le test."
                    },
                    onRecordReferenceWeight = {
                        val reading = programReading.value?.third
                        if (navigationDataEpoch == vm.dataEpoch.value && reading?.matches(vm.state.value) == true && reading.actionable &&
                            reading.needs.any { it.reference?.kind == com.programmesport.programme.ProgramSheet.Kind.BODY_WEIGHT }) {
                            observation = null; modal = "observation"
                        } else vm.message.value = "Les repères ont changé. Relis le programme avant de saisir cette mesure."
                    },
                    progressReadings = programReading.value?.first.orEmpty(),
                    progressSelectionMemory = navigationMemory.progressSelections,
                    onOpenProgressSource = { source ->
                        val resolved = ProgressSources.resolve(source, vm.state.value)
                        if (resolved == null) vm.message.value = "Ce repère a changé ou sa source n’est plus disponible. Relis la progression."
                        else when (resolved.navigation.kind) {
                            "session" -> trainingRecapId = resolved.navigation.id
                            "activity" -> vm.state.value.activities.singleOrNull { it.id == resolved.navigation.id }?.let {
                                activity = it; modal = "activity-details"
                            }
                            "test" -> {
                                ambitionTestReturnGoalId = page.goalId; ambitionTestReturnAtelier = false
                                ambitionGoalId = null; testRequest = "result:${resolved.navigation.id}"; testsOpen = true
                            }
                            "observation" -> vm.state.value.observations.singleOrNull { it.id == resolved.navigation.id }?.let {
                                observation = it; modal = "observation"
                            }
                            else -> vm.message.value = "Cette source ne peut pas être ouverte depuis la progression."
                        }
                    },
                    onAskProgressSource = { source ->
                        val resolved = ProgressSources.resolve(source, vm.state.value)
                        val question = resolved?.question
                        if (question != null) askScreenContext(question.selection, question.prompt)
                        else vm.message.value = "Ouvre la source pour relire ce repère. Aucune autre mesure n’a été choisie."
                    },
                    onAsk = {
                        val question = AssistantScreenQuestions.ambition(page.goalId)
                        askScreenContext(question.selection, question.prompt)
                    },
                    referenceLines = programReading.value?.second.orEmpty().map(com.programmesport.programme.ProgramReferences::lineFr),
                    backLabel = if (goalProgramsOpen) "Retour au programme" else if (coachOpen) "Retour au Coach" else "Retour aux ambitions",
                    onOpenProgram = if (goalProgramsOpen) null else openParent@{ expectedParent ->
                        if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture))
                            return@openParent
                        val currentGoal = vm.state.value.goals.singleOrNull { it.id == page.goalId }
                        val currentParent = vm.state.value.goalPrograms.singleOrNull { it.id == expectedParent.id }
                        if (currentGoal == page.goal && currentGoal?.programId == expectedParent.id && currentParent == expectedParent) {
                            programReturnAmbitionId = page.goalId
                            assistantProgramId = expectedParent.id
                            goalProgramsOpen = true
                            ambitionGoalId = null
                        } else vm.message.value = "L’ambition ou son programme a changé. Relis sa fiche avant d’ouvrir le parent."
                    },
                    onBack = { ambitionGoalId = null },
                    onRefresh = { ambitionGoalId?.let(vm::readAmbitionPage) },
                    onClarifyConditions = {
                        focusedReferenceGoalId = null; focusedReferenceRequirementId = null
                        ambitionController.openGoal(page.goalId); ambitionOpen = true
                    },
                    onPrepareDeadline = { expected, deadline -> vm.prepareAmbitionDeadline(expected, deadline) },
                    onInspectSource = proofInspector::open,
                    onReviewPath = { ambitionRevisionGoalId = page.goalId },
                    onSession = { candidate -> showPlan(candidate.plan) },
                    onPlaceSession = { candidate ->
                        ambitionPlacementCandidateId = candidate.id
                        ambitionPlacementOpen = true
                    },
                    onPreparePause = { vm.prepareCapabilityAction(CapabilityRequest.PauseGoal(page.goalId)) },
                    onConfirmAction = actionGestures.confirm,
                    onDismissAction = actionGestures.dismiss,
                    onUndoAction = actionGestures.undo,
                    onOpenThread = { goToTab(0); jourView = "thread" },
                    refreshing = ambitionPageReading,
                    zoneId = civilClock.zone.id)
                }
            } else if (coachOpen && !testsOpen) {
                screenStates.SaveableStateProvider("coach") {
                    CoachScreen(vm,state,closeCoach,showPlan,
                        {modal="activity";activity=null},{modal="pain";pain=null},
                        {selectFeature("equipment")},{modal="calibration"},
                        coachRoadmapId, goalSelectionRequest = coachGoalSelectionRequest,
                        onPrepareTest = prepareCoachTest@{ id ->
                            if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture))
                                return@prepareCoachTest
                            if (vm.pack.tests.any { it.id == id && it.guided?.mode?.isRun == true }) {
                                testRequest = id; testsOpen = true
                            } else vm.message.value = "Les règles de ce test ne sont plus disponibles."
                        }, onOpenAmbition = openCoachAmbition@{ expected ->
                            if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture))
                                return@openCoachAmbition
                            val current = vm.state.value.goals.singleOrNull { it.id == expected.id }
                            if (current == expected && com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(expected))
                                ambitionGoalId = expected.id
                            else vm.message.value = "Cette ambition a changé. Reprends depuis ses données actuelles."
                        })
                }
            } else if (assistantOpen) {
                screenStates.SaveableStateProvider("assistant") {
                    val originNode = com.programmesport.experience.copilot.SelfNode.parse(assistantOriginKey)
                    val originScene = remember(originNode, selfHost.world) { originNode?.let { n -> selfHost.world?.let { com.programmesport.experience.copilot.AskComposer.scene(n, it) } } }
                    val origin = if (assistantScreenReturn.isNotEmpty()) AssistantOrigin(assistantScreenTitle,
                        "Écran consulté", null, restoreAssistantScreen) else originScene?.let { sc -> AssistantOrigin(sc.titleFr, sc.natureFr, sc.intents.firstOrNull { it.id == assistantOriginIntent }?.card) {
                        assistantOpen = false; assistantInitialPrompt = ""; assistantInitialContextJson = null
                        assistantReturnTab?.let { tab = it }; detailId = assistantReturnDetail
                        assistantOriginKey = null; assistantOriginIntent = null; askKeys = sc.node.key
                    } }
                    AssistantScreenConnected(vm,state,{
                        if (assistantScreenReturn.isNotEmpty()) restoreAssistantScreen()
                        else { assistantOpen=false; assistantInitialPrompt=""; assistantInitialContextJson=null; assistantOriginKey=null; leaveSearchIfClear() }
                    }, assistantInitialPrompt,
                        origin = origin,
                        receipt = { SnackbarHost(snackbar, Modifier.testTag("assistant-receipt-dock")) },
                        // Relais Work C01 : un contexte sauvegardé illisible est abandonné, jamais un plantage à la reprise.
                        initialContext = decodeAssistantContext(assistantInitialContextJson),
                        contextRequestId = assistantContextRequestId, onSessionSwitchAction = dispatchSessionSwitch) { destination ->
                        // Resolve saved links against the journal visible at the gesture, including a just-confirmed P4 receipt.
                        val navigationState = vm.state.value
                        when(destination.kind) {
                            "program" -> if(navigationState.goalPrograms.any { it.id==destination.id }) {
                                selectFeature("goal-projects");assistantProgramId=destination.id
                            } else vm.message.value="Ce programme a été supprimé ou n’est plus disponible."
                            "goal" -> openGoal(destination.id, false)
                            "exercise", "session", "route", "test" -> com.programmesport.experience.copilot.SelfNode.parse("${destination.kind}:${destination.id}")?.let {
                                askAct(com.programmesport.experience.copilot.AskAction.Open(it))
                            }
                            "timeline" -> runCatching { java.time.LocalDate.parse(destination.id) }.fold(
                                { askAct(com.programmesport.experience.copilot.AskAction.OpenTimeline(it)) },
                                { vm.message.value = "Date du Fil invalide." })
                            "health" -> { assistantScreenReturn = emptyMap(); selectFeature("health") }
                            "backup" -> { assistantScreenReturn = emptyMap(); selectFeature("backup") }
                            "assistant-settings" -> { assistantScreenReturn = emptyMap(); selectFeature("assistant-settings") }
                            "data-management" -> { assistantScreenReturn = emptyMap(); selectFeature("settings"); dataManagementOpen = true }
                            "sync" -> { assistantScreenReturn = emptyMap(); selectFeature("sync") }
                            "health-connect-permissions" -> { assistantScreenReturn = emptyMap(); selectFeature("sync"); syncHubOpen = false; syncPage = SyncPage.HEALTH_CONNECT }
                            "samsung-permissions" -> { assistantScreenReturn = emptyMap(); selectFeature("sync"); syncHubOpen = false; syncPage = SyncPage.SAMSUNG }
                            "planning" -> modal = "planning"
                            "pain-form" -> askAct(com.programmesport.experience.copilot.AskAction.NotePain(destination.id))
                            "activity" -> navigationState.activities.firstOrNull { it.id==destination.id }?.let { activity=it;modal="activity-details" }
                                ?: run { vm.message.value="Cette séance a été supprimée ou n’est plus disponible." }
                            "observation" -> navigationState.observations.firstOrNull { it.id==destination.id }?.let { observation=it;modal="observation" }
                                ?: run { vm.message.value="Cette mesure a été supprimée ou n’est plus disponible." }
                            "pain" -> navigationState.pain.firstOrNull { it.id==destination.id }?.let { pain=it;modal="pain" }
                                ?: run { vm.message.value="Cette déclaration a été supprimée ou n’est plus disponible." }
                            // V1.1 : « Préparer ce programme » ouvre l'atelier Ambition sur la phrase de la personne.
                            "ambition" -> {
                                val token = destination.id
                                if (AssistantCreationHandoff.decode(token) == null)
                                    vm.message.value = "Reprends la création depuis le message courant ; aucune phrase n’a été remplacée."
                                else {
                                    selectFeature("ambition-new")
                                    assistantCreationTransfer = token
                                }
                            }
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
                        SyncPage.SAMSUNG -> PrivateSurfaceStateHost("samsung-health-source") {
                            SamsungHealthEntry(historyCatchUpOnly = historyCatchUpChannel == "SAMSUNG_DIRECT") {
                                syncPage = null; historyCatchUpChannel = null; leaveSearchIfClear()
                            }
                        }
                        SyncPage.HEALTH_LIBRARY -> HealthConnectDataEntry(browseOnly=true,onSources={selectFeature("sync")},onAssistant={askScreenContext(AssistantScreenQuestions.health.selection, AssistantScreenQuestions.health.prompt)}) {syncPage=null;leaveSearchIfClear()}
                        SyncPage.HEALTH_CONNECT -> HealthConnectDataEntry(legacy={syncPage=null;modal="health-connect"},
                            historyCatchUpOnly=historyCatchUpChannel == "HEALTH_CONNECT",
                            onBackup={syncPage=SyncPage.HEALTH_BACKUP;historyCatchUpChannel=null}) { syncPage=null;historyCatchUpChannel=null;leaveSearchIfClear() }
                        SyncPage.FILE_IMPORT -> ActivityFileImportScreen(vm) { syncPage = null; leaveSearchIfClear() }
                        SyncPage.HEALTH_BACKUP -> Column(Modifier.fillMaxSize()) {
                            AssistantContextEntry(AssistantScreenQuestions.backup, askScreenContext)
                            Box(Modifier.weight(1f)) { UnifiedBackupScreen(vm) { syncPage = null; leaveSearchIfClear() } }
                        }
                        null -> Unit
                    }
                }
            } else if (syncHubOpen) {
                screenStates.SaveableStateProvider("sync-hub") {
                    SyncHubScreen(
                        vm = vm,
                        state = state,
                        dismiss = { syncHubOpen = false; leaveSearchIfClear() },
                        // Health Connect opens above the hub: « Retour » comes back to the hub it was opened from.
                        onOpenHealthConnect = { syncPage = SyncPage.HEALTH_CONNECT },
                        onOpenSamsungHealth = { syncPage = SyncPage.SAMSUNG },
                        onOpenHealthArchive = { syncPage = SyncPage.HEALTH_CONNECT },
                        onOpenPreviewReview = { modal = "health-connect" },
                        onOpenHealthLibrary = { syncPage = SyncPage.HEALTH_LIBRARY },
                        onOpenFileImport = { syncPage = SyncPage.FILE_IMPORT },
                        onOpenRoutes = { selectFeature("routes") },
                    )
                }
            } else if (goalProgramsOpen) {
                screenStates.SaveableStateProvider("goal-programs") {
                    GoalProgramsScreen(vm, state, closeGoalPrograms, assistantProgramId,
                        onOpenAmbition = { expectedParent, expectedGoal ->
                            if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture))
                                return@GoalProgramsScreen
                            val currentGoal = vm.state.value.goals.singleOrNull { it.id == expectedGoal.id }
                            val currentParent = vm.state.value.goalPrograms.singleOrNull { it.id == expectedParent.id }
                            if (currentGoal == expectedGoal && currentGoal?.programId == expectedParent.id && currentParent == expectedParent)
                                ambitionGoalId = expectedGoal.id
                            else vm.message.value = "L’objectif ou son programme a changé. Reprends depuis ses données actuelles."
                        }, onAsk = askProgram@{ expectedParent ->
                            if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture)) return@askProgram
                            val expectedHead = state.entries.singleOrNull { it.kind == "goal_program" && it.entity == expectedParent.id }
                            val currentHead = vm.state.value.entries.singleOrNull { it.kind == "goal_program" && it.entity == expectedParent.id }
                            val parent = vm.state.value.goalPrograms.singleOrNull { it.id == expectedParent.id }
                            if (expectedHead == null || expectedHead != currentHead || parent != expectedParent) {
                                vm.message.value = "Ce programme a changé. Rouvre sa source avant de demander son explication."
                            } else {
                                val question = AssistantScreenQuestions.program(expectedParent.id)
                                askScreenContext(question.selection, question.prompt)
                            }
                        })
                }
            } else if (settingsOpen) {
                screenStates.SaveableStateProvider("settings") {
                    var diagnosticsOpen by rememberSaveable { mutableStateOf(false) }
                    var rawSmokeTestOpen by rememberSaveable { mutableStateOf(false) }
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
                            openBackup = { syncPage = SyncPage.HEALTH_BACKUP },
                            openCsvExport = { modal = "csv-export" },
                            openRestore = { syncPage = SyncPage.HEALTH_BACKUP },
                            openReset = { modal = "reset" },
                            openHealthBackup = { syncPage = SyncPage.HEALTH_BACKUP },
                        )
                    } else {
                        SettingsScreen(
                            vm = vm,
                            state = state,
                            dismiss = { settingsOpen = false; leaveSearchIfClear() },
                            openAssistantSettings = { assistantSettingsOpen = true },
                            openRawModelSmokeTest = { rawSmokeTestOpen = true },
                            openGoals = { selectFeature("coach") },
                            openPrograms = { selectFeature("goal-projects") },
                            openSync = { selectFeature("sync") },
                            openDiagnostics = { diagnosticsOpen = true },
                            openAdvancedPreferences = { modal = "settings" },
                            openBackup = { syncPage = SyncPage.HEALTH_BACKUP },
                            openCsvExport = { modal = "csv-export" },
                            openRestore = { syncPage = SyncPage.HEALTH_BACKUP },
                            openReset = { modal = "reset" },
                            openDataManagement = { dataManagementOpen = true },
                            openBody = { modal = "body" },
                            openMeasure = { modal = "observation" },
                            newPain = { pain = null; modal = "pain" },
                            editPain = { pain = it; modal = "pain" },
                            restoreTrace = {
                                measuredTraceId=null;openedOutingId=null;measuredReturnActivityId=null
                                openTraceRestore=true;routeOriginTab=tab;routeOpen=true;tab=3;modal=null;settingsOpen=false
                            },
                        )
                    }
                }
            } else if (programsOpen) {
                screenStates.SaveableStateProvider("running-programs") {
                    RunningProgramsScreen(vm, state, { programsOpen = false; leaveSearchIfClear() }, { programsOpen = false; testsOpen = true }, showPlan)
                }
            } else if (programsHubOpen && !testsOpen) {
                screenStates.SaveableStateProvider("programs-hub") {
                    // Programmes 2027 (PROGRAMS-2027) : en cours avec jauges réelles, catalogue de référence toujours visible.
                    Column(Modifier.fillMaxSize()) { SpaceTabs(Universe.TRAINING, listOf("sessions" to "Séances", "programs" to "Ambitions", "exercises" to "Exercices"), "programs") { key ->
                        when (key) { "sessions" -> goToTab(5); "programs" -> selectFeature("programs"); else -> selectFeature("exercises") } }
                    if (!ambitionCatalogue) {
                        Column(Modifier.weight(1f)) {
                            Ambition2027(state.goals.filter(com.programmesport.chemin.c6.AmbitionAdoption::isAmbition), onNewAmbition = openCreation,
                                onOpenGoal = { goal -> ambitionGoalId = goal.id },
                                modifier = Modifier.weight(1f),
                                draftPhrase = ambitionScene.phrase.takeIf { it.isNotBlank() && adoptedAmbitionId == null && ambitionEditingGoalId == null },
                                onResumeDraft = { ambitionOpen = true },
                                onAsk = { askScreenContext(null, "Explique mes ambitions et les programmes en cours.") },
                                zoneId = civilClock.zone.id)
                            TextButton({ ambitionCatalogue = true }, Modifier.fillMaxWidth()) { Text("Voir les préparations et objectifs existants") }
                        }
                    } else ProgramsHost(vm, state,
                        openTests = { id -> testRequest = id; testsOpen = true },
                        createGoal = openCreation) { entry ->
                        when (entry.destination) {
                            "coach" -> { coachRoadmapId = null; coachOpen = true }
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
                            "running-program" -> programsOpen = true
                            "activity" -> state.activities.firstOrNull { it.id==entry.destinationId }?.let { activity=it;modal="activity-details" }
                                ?: run { vm.message.value="Cette séance n’est plus disponible." }
                            else -> selectFeature(entry.destination)
                        }
                    } }
                }
            } else if (testsOpen) {
                screenStates.SaveableStateProvider("benchmarks") {
                    BenchmarkHub(vm, state, { testsOpen = false; if (!restoreAmbitionAfterTest()) leaveSearchIfClear() }, showExercise, { programsOpen = true }, testRequest, { testRequest = null }, assessmentStarted = {
                        testsOpen = false
                        liveOpen = true
                    }, openBatteryPlace = { place ->
                        testsOpen = false
                        when (place) {
                            com.programmesport.experience.programs.BatteryPlace.CURRENT_SESSION -> { tab = 0; liveOpen = state.live != null }
                            com.programmesport.experience.programs.BatteryPlace.SETTINGS,
                            com.programmesport.experience.programs.BatteryPlace.EASY_PACE -> selectFeature("settings")
                            com.programmesport.experience.programs.BatteryPlace.EQUIPMENT -> selectFeature("equipment")
                            com.programmesport.experience.programs.BatteryPlace.RUN_SESSIONS -> selectFeature("running-program")
                        }
                    }, returnToPrograms = { testsOpen = false; if (!restoreAmbitionAfterTest()) { programsOpen = false; programsHubOpen = true } },
                        returnLabel = if (coachOpen) "Retour aux objectifs de course" else "Retour à Programmes") {
                        testsOpen = false
                        programsHubOpen = false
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
                            else Column(Modifier.fillMaxSize()) {
                                SpaceTabs(Universe.TODAY, listOf("today" to "Aujourd'hui", "thread" to "Le Fil", "story" to "Chapitres"), jourView) { threadReturnTab = null; threadReturnView = null; jourView = it }
                                if (jourView == "today") AssistantContextEntry(AssistantScreenQuestions.today, askScreenContext)
                                if (jourView == "story") Story2027(selfHost.world, remember(vm.pack) { vm.pack.exercises.associateBy { it.id } }, state.live, askAct, openRecap = { trainingRecapId = it }, preparedBook = selfHost.book, bookPreparedByHost = true)
                                else if (jourView == "thread") LifeThread2027(vm, state, focusRequest = threadFocus, consumeFocus = { threadFocus = null },
                                    openActivity = { id ->
                                        if (state.sessions.any { it.id == id && it.finished != null }) trainingRecapId = id
                                        else state.activities.firstOrNull { it.id == id }?.let { activity = it; modal = "activity-details" }
                                    },
                                    resumeLive = resumeLive, preview = showPlan,
                                    pathFeed = pathFeed, onReviewPath = openPathReview,
                                    openGoal = { id -> val origin=tab; selectFeature("coach"); coachRoadmapId = id; coachReturnTab=origin })
                                else Today(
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
                                    { prompt -> askScreenContext(null, prompt) },
                                    openHealthMetric,
                                    openExercise = { id -> vm.pack.exercises.firstOrNull { it.id == id }?.let(showExercise) },
                                    openGoal = { id -> val origin=tab; selectFeature("coach"); coachRoadmapId = id; coachReturnTab=origin },
                                    resumeLive = resumeLive, onSessionSwitchAction = dispatchSessionSwitch,
                                    pathFeed = pathFeed, onReviewPath = openPathReview,
                                    proactive = { ProactiveDailyCoach(vm, state, navigate = { destination ->
                                        when (destination.kind) {
                                            "session" -> vm.state.value.sessions.singleOrNull { it.id == destination.id }?.let { current ->
                                                if (current.finished == null) resumeLive() else trainingRecapId = current.id
                                            }
                                            "activity" -> vm.state.value.activities.singleOrNull { it.id == destination.id }?.let { current ->
                                                activity = current; modal = "activity-details"
                                            }
                                            else -> selectFeature(destination.kind)
                                        }
                                    },
                                        started = { dispatchSessionSwitch(com.programmesport.experience.training.OnDemandAction2027.RESUME_SESSION) }) },
                                )
                            }
                        1 ->
                            if (history)
                                HistoryScreen(
                                    state,
                                    vm,
                                    { history = false },
                                    { opened ->
                                        // Une séance guidée s'ouvre sur son bilan prévu/réalisé ; une activité libre sur sa fiche.
                                        if (state.sessions.any { it.id == opened.id && it.finished != null }) trainingRecapId = opened.id
                                        else {
                                            activity = opened
                                            modal = "activity-details"
                                        }
                                    },
                                    showPlan,
                                )
                            else Column(Modifier.fillMaxSize()) { SpaceTabs(Universe.HEALTH, listOf("digital" to "Corps", "health" to "Santé", "progress" to "Progrès"), "progress") { key -> if (key == "progress") tab = 1 else { tab = 6; bodyView = key; BodyViewChoice.write(bodyViewContext, key) } }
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
                                    manageGoal = { id -> managingProgressGoal = id; modal = "progress-goal-actions" },
                                    onInspectSource = proofInspector::open,
                                    onOpenProgressSource = openProgressSource@{ lease ->
                                        val current=vm.state.value
                                        if(navigationDataEpoch!=vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture) || !lease.isCurrent(current)) {
                                            vm.message.value="Cette source a changé ou n’est plus disponible. Relis la progression."
                                            return@openProgressSource
                                        }
                                        val resolved=lease.source?.let {ProgressSources.resolve(it,current)}
                                        if(resolved==null)vm.message.value="Cette source ne peut pas être ouverte ; aucune autre mesure n’a été choisie."
                                        else when(resolved.navigation.kind) {
                                            "session" -> trainingRecapId=resolved.navigation.id
                                            "activity" -> current.activities.singleOrNull {it.id==resolved.navigation.id}?.let {activity=it;modal="activity-details"}
                                            "test" -> {testRequest="result:${resolved.navigation.id}";testsOpen=true}
                                            "observation" -> current.observations.singleOrNull {it.id==resolved.navigation.id}?.let {observation=it;modal="observation"}
                                            else -> vm.message.value="Cette source n’est pas disponible depuis la progression."
                                        }
                                    },
                                    readAmbitionFacts = { vm.repo.ambitionFacts(vm.pack) },
                                    ambitionHeadRevisions = remember(vm.repo) {
                                        vm.repo.objectSearchRevisions(Journal.kinds - setOf("assistant_turn", "conversation_meta"))
                                    },
                                    readAmbitionRevision = vm.repo::ambitionRevision,
                                ) }
                        // Entraînement 2027 (TRAINING-2027) : séance en cours, prochaine séance, suite, dernières séances, univers.
                        5 -> Column(Modifier.fillMaxSize()) { SpaceTabs(Universe.TRAINING, listOf("sessions" to "Séances", "programs" to "Ambitions", "exercises" to "Exercices"), "sessions") { key ->
                        when (key) { "sessions" -> goToTab(5); "programs" -> selectFeature("programs"); else -> selectFeature("exercises") } }
                        AssistantContextEntry("Explique mon programme, ma prochaine séance et les choix possibles aujourd’hui.", onAsk = askScreenContext)
                        TrainingHomeHost(vm, state, showPlan, selectFeature, orbRequest = orbRequest,
                            history = { history = true; tab = 1 }, activity = { modal = "activity" }, calibration = { modal = "calibration" },
                            resumeLive = resumeLive, openRecap = { trainingRecapId = it }, onSessionSwitchAction = dispatchSessionSwitch) }
                        6 -> Column(Modifier.fillMaxSize()) { SpaceTabs(Universe.HEALTH, listOf("digital" to "Corps", "health" to "Santé", "progress" to "Progrès"), bodyView) { key -> if (key == "progress") tab = 1 else { bodyView = key; BodyViewChoice.write(bodyViewContext, key) } }
                        if (bodyView == "digital") Column(Modifier.fillMaxSize()) {
                            val bodyRead = rememberBodyFactsRead(state, vm.pack, selfHost.world?.anatomy)
                            val bodyFacts = bodyRead.world
                            val renderBody: @Composable (BodyAmbitionState) -> Unit = { ambitions ->
                             PrivateSurfaceStateHost("digital-body") {
                              CompositionLocalProvider(LocalBodyAnatomyPending provides bodyRead.anatomyPending) {
                                DigitalBody2027(bodyFacts, bodyRegion, { bodyRegion = it }, { a ->
                                    // Ce qu'ouvre une région y ramène : la région est rouverte au retour.
                                    if (bodyRegion != null) bodyRegionReturn = bodyRegion
                                    bodyRegion = null
                                    askAct(a)
                                }, ambitions = ambitions, navigation = bodyAmbitionNavigation, storyWorld = selfHost.world,
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                                    openAmbition = { id ->
                                        bodyRegionReturn = bodyRegion; bodyRegion = null; ambitionGoalId = id
                                    }) { id ->
                                    bodyRegionReturn = bodyRegion; bodyRegion = null; selfHost.plans[id]?.let(showPlan)
                                }
                              }
                             }
                            }
                            val taxonomy = bodyFacts?.anatomy?.taxonomy
                            if (taxonomy != null) BodyAmbitionHost(vm.repo, vm.pack, taxonomy, state.entries, renderBody)
                            else renderBody(BodyAmbitionState.Unavailable)
                        } else Column(Modifier.fillMaxSize()) {
                        AssistantContextEntry(AssistantScreenQuestions.health, askScreenContext)
                        VolatileUiStateHost(navigationMemory.healthUiState) {
                        HealthCivilZoneHost(civilClock) {
                        Health2027Connected(
                            vm,
                            // Corps : le corps vivant d'abord (séries réelles des 7 derniers jours), la santé mesurée ensuite.
                            top = { LivingBody2027(state.sessions, System.currentTimeMillis(), rememberForegroundMotion()) },
                            sources = { selectFeature("sync") },
                            review = { modal = "health-connect" },
                            archive = { syncPage = SyncPage.HEALTH_LIBRARY },
                            assistant = { prompt, selection -> askScreenContext(selection, prompt) },
                            openHistoryCatchUp = { channel ->
                                historyCatchUpChannel=channel.name
                                syncPage=when(channel) {
                                    com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT -> SyncPage.SAMSUNG
                                    com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT -> SyncPage.HEALTH_CONNECT
                                }
                            },
                            initialMetricKey = healthMetricKey,
                            metricRequest = healthMetricRequest,
                            // Brief Santé (WC-G46-HEALTH-01) : séances guidées terminées du journal ; la mobilité ouvre sa vraie séance type.
                            training = remember(state.sessions) {
                                state.sessions.filter { it.finished != null }.sortedByDescending { it.finished }.take(3).map { s ->
                                    com.programmesport.experience.health.TrainingFact(com.programmesport.experience.training.Readable.planFr(s.plan.name),
                                        java.time.Instant.ofEpochMilli(s.finished!!), HumanDuration.seconds((s.finished!! - s.started) / 1000))
                                }
                            },
                            openMobility = vm.pack.templates.firstOrNull { it.id == "mobility" }?.let { t -> { showPlan(t) } },
                        ) } } } }
                        2 -> Column(Modifier.fillMaxSize()) { SpaceTabs(Universe.TRAINING, listOf("sessions" to "Séances", "programs" to "Ambitions", "exercises" to "Exercices"), "exercises") { key ->
                        when (key) { "sessions" -> goToTab(5); "programs" -> selectFeature("programs"); else -> selectFeature("exercises") } }
                            LibraryScreen(
                                vm,
                                state,
                                showExercise,
                                showPlan,
                                { modal = "builder" },
                                equipmentOpen@{ selected ->
                                    if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture)) return@equipmentOpen
                                    if (state.equipment.singleOrNull { it.id == selected.id } != vm.state.value.equipment.singleOrNull { it.id == selected.id }) {
                                        vm.message.value = "Ce matériel a changé. Relis sa version avant de le modifier."
                                        return@equipmentOpen
                                    }
                                    equipment = selected
                                    modal = "equipment"
                                },
                                librarySection,
                                { librarySection = it },
                                { testsOpen = true },
                                exerciseFromSearch = { exercise, query ->
                                    showExercise(exercise)
                                    detailShowEnglishName = exerciseEnglishNameFromSearch(exercise, query)
                                },
                            ) }
                        // D-15 : un ancien état « onglet 4 » (profil) s'ouvre désormais sur les Paramètres.
                        4 -> LaunchedEffect(Unit) { tab = 0; settingsOpen = true }
                    }
                }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        }
    }
    }
    if (detailId == null && !routeOpen)
        chosenPlan?.let { p ->
            screenStates.SaveableStateProvider("preview-${p.id}") {
                var startError by rememberSaveable { mutableStateOf<String?>(null) }
                TrainingPreviewHost(
                    vm,
                    p,
                    busy,
                    error = startError,
                    onDismiss = { chosenPlanId = null; navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null; leaveSearchIfClear() },
                    onStart = start@{
                        val reviewed = chosenPreviewReview ?: run {
                            startError = "Rouvre une proposition pour vérifier son aperçu avant de commencer."
                            return@start
                        }
                        startError = null
                        val saved: () -> Unit = {
                            chosenPlanId = null; navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null
                            modal = null
                            programsOpen = false
                            programsHubOpen = false
                            testsOpen = false
                            coachOpen = false
                            coachReturnTab = null
                            liveOpen = true
                        }
                        // Passe avant APK du S21+ : un aperçu périmé après une sortie restait affiché avec ce seul refus, sans issue.
                        // Ce refus précis ferme l'aperçu ; la séance du jour, recalculée, se rouvre en un toucher et démarre.
                        val refused: (String) -> Unit = { reason ->
                            if (reason.startsWith("L’aperçu, le budget, le matériel ou le programme a changé")) {
                                chosenPlanId = null; navigationMemory.previewPlan.value = null; navigationMemory.previewReview.value = null
                                vm.message.value = "La séance a été mise à jour après ta dernière activité : rouvre-la pour la vérifier, puis commence."
                            } else startError = reason
                        }
                        val plannedId=p.id.takeIf {id -> id.startsWith("week-") || state.activities.any {it.id==id && it.state==ActivityState.PLANNED && it.targets==p.steps}}
                        if(plannedId!=null) vm.startAdoptedActivity(plannedId,p,onError=refused,onSaved=saved,expectedPreview=reviewed)
                        else vm.start(p,onError=refused,onSaved=saved,expectedPreview=reviewed)
                    },
                    exercise = showExercise,
                    route = { showRoutes(p) },
                    previewReview = chosenPreviewReview,
                )
            }
        }
    trainingRecapId?.let { id ->
        state.sessions.firstOrNull { it.id == id && it.finished != null }?.let { session ->
            VolatileUiStateHost(navigationMemory.sessionUiState("recap", session.id)) {
            TrainingRecapHost(vm, state, session, busy, { trainingRecapId = null; leaveSearchIfClear() }, showExercise,
                returnToTest = {
                    trainingRecapId = null; liveOpen = false; programsHubOpen = true
                    testRequest = "pullup_max"; testsOpen = true
                }, returnToPrograms = {
                    trainingRecapId = null; liveOpen = false; testsOpen = false; programsHubOpen = true
                },
                editActivity = state.activities.firstOrNull { it.id == id }?.let { saved -> { trainingRecapId = null; activity = saved; modal = "activity" } },
                previewPlan = { p -> trainingRecapId = null; showPlan(p) },
                onAsk = askScreenContext,
                proactive = {
                    SessionAmbitionContributions2027(vm, state, session.id) { witness ->
                        if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture))
                            return@SessionAmbitionContributions2027
                        val owner = witness.parent ?: witness.source
                        val current = vm.state.value
                        val exact = current.entries.singleOrNull { it.kind == owner.kind && it.entity == owner.id && it.id == owner.revision && !it.deleted }
                        val saved = current.activities.singleOrNull { it.id == owner.id }
                        if (owner.kind == "activity" && exact != null && saved != null) {
                            trainingRecapId = null; activity = saved; modal = "activity-details"
                        } else if (owner.kind == "test" && exact != null && current.tests.singleOrNull { it.id == owner.id } != null) {
                            askOpen(com.programmesport.experience.copilot.SelfNode.Test(owner.id))
                        } else vm.message.value = "Cette source a changé, a été retirée ou n’a pas de fiche ouvrable ici ; aucune autre révision n’est ouverte à sa place."
                    }
                    ProactiveSessionCoach(vm, state, session,
                    started = { trainingRecapId = null; dispatchSessionSwitch(com.programmesport.experience.training.OnDemandAction2027.RESUME_SESSION) }) })
            }
        }
    }
    if (backupNeedsPassword)
        BackupPasswordDialog(false, busy, vm::cancelBackupImport, error = backupImportError, submit = vm::unlockBackup)
    val modalOwner = modal?.let { kind ->
        val id = when (kind) {
            "activity", "activity-details" -> activity?.id
            "goal" -> goal?.id
            "pain" -> pain?.id
            "observation" -> observation?.id
            "equipment" -> equipment?.id
            else -> null
        }
        // Equipment opened from calibration belongs to that calibration: clearing here would bump
        // the volatile revision, whose key enters every descendant rememberSaveable key, so the
        // calibration fields saved by screenStates would no longer match on return (B1).
        if (kind == "equipment" && equipmentFromCalibration) "calibration:" else "$kind:${id.orEmpty()}"
    }
    LaunchedEffect(modalOwner) {
        if (navigationMemory.modalOwner != modalOwner) {
            navigationMemory.modalUiState.clear()
            navigationMemory.modalOwner = modalOwner
        }
    }
    VolatileUiStateHost(navigationMemory.modalUiState) {
    when (modal) {
        "backup-password" ->
            BackupPasswordDialog(true, busy, { modal = null }) { password ->
                try {
                    vm.prepareBackupExport(password)
                    modal = null
                    jsonExport.launch("programme-sport-${LocalDate.now()}.psbackup")
                } catch (_: Exception) {
                    vm.cancelBackupExport()
                    vm.message.value = "Le sélecteur de fichier n’a pas pu être ouvert. Réessaie."
                } finally {
                    password.fill('\u0000')
                }
            }
        "csv-export" ->
            Confirm(
                "Exporter un CSV non chiffré ?",
                "Le tableur pourra lire tes données personnelles et de santé sans mot de passe. Choisis un emplacement privé. La sauvegarde chiffrée du journal exclut les points des traces Outdoor enregistrées ; sauvegarde chaque trace depuis Outdoor.",
                "Exporter le CSV lisible",
                { modal = null },
            ) {
                modal = null
                startCsvExport()
            }
        "activity-details" -> activity?.let { saved ->
            ActivityRecordDetails(saved, vm.pack,
                onStartPlanned=if(saved.state==ActivityState.PLANNED && saved.targets.isNotEmpty()) ({
                    val current = vm.state.value.activities.singleOrNull { it.id == saved.id }
                    if (current == null || current != saved || current.state != ActivityState.PLANNED || current.targets.isEmpty())
                        vm.message.value = "Cette séance prévue a changé. Rouvre sa fiche avant son aperçu."
                    else { showPlan(WeekActions.adoptedPlan(current)); modal=null }
                }) else null,
                onCorrect={fresh -> recordNavigation.correct(fresh)},
                onRemove={vm.deleteWorkout(saved.id) {modal=null;leaveSearchIfClear()}},
                onOpenTrace={id -> vm.run {
                    openedOutingId=null
                    requireOutdoorTracePresent((vm.getApplication<android.app.Application>() as SportApplication).outdoorRecording,id)
                    measuredTraceId=id;measuredReturnActivityId=saved.id;modal=null
                    if(!routeOpen) {routeOriginTab=tab;routeOpen=true;tab=3}
                }},
                onRestoreTrace={
                    measuredReturnActivityId=saved.id;measuredTraceId=null;openTraceRestore=true;modal=null
                    if(!routeOpen) {routeOriginTab=tab;routeOpen=true;tab=3}
                },
                dismiss={modal=null;leaveSearchIfClear()})
        }
        "activity" ->
            ActivityFormWithReceipt(activity, activity?.let { opened -> state.activities.singleOrNull { it.id == opened.id } }, state.activities,
                courseOptions = vm::activityCourseChoices, remove=activity?.let {a->{vm.deleteWorkout(a.id) {modal=null;leaveSearchIfClear()}}}, openTrace={id ->
                vm.run {
                    openedOutingId=null
                    requireOutdoorTracePresent((vm.getApplication<android.app.Application>() as SportApplication).outdoorRecording,id)
                    measuredTraceId = id
                    measuredReturnActivityId = activity?.id
                    modal = null
                    if (!routeOpen) {
                        routeOriginTab = tab
                        routeOpen = true
                        tab = 3
                    }
                }
            }, dismiss={ modal = null; leaveSearchIfClear() }) { expected, value, failed, accepted ->
                vm.saveActivity(expected, value, onError = failed, onSaved = accepted)
            }
        "observation" ->
            ObservationFormWithReceipt(observation, observation?.let { opened -> state.observations.singleOrNull { it.id == opened.id } },
                state.observations, { modal = null }) { expected, value, failed, accepted ->
                vm.saveObservation(expected, value, onError = failed, onSaved = accepted)
            }
        "exercise-goal" -> GoalEditorWithReceipt(null, null, "main-exercise-goal", { modal = null }, state.goalPrograms,
            save = { expected, parent, value, failure, accepted ->
                vm.saveGoal(expected, value, expectedProgram = parent, onError = failure, onSaved = accepted)
            }, onAccepted = {
                if (ambitionOpen && ambitionController.presentation.value.understanding.confirmed) ambitionController.refresh()
            }) { source, close, submit -> ExerciseGoalForm(source, vm.pack, state.equipment, close, submit) }
        "goal" ->
            GoalFormWithReceipt(goal, goal?.let { opened -> state.goals.singleOrNull { it.id == opened.id } },
                state.goalPrograms, vm.pack, { modal = null }) { expected, parent, g, failure, accepted ->
                val effectiveDeadline = if (expected != null && parent != null)
                    GoalPrograms.resolve(parent, expected).deadline else expected?.deadline
                if(expected != null && effectiveDeadline != null && g.deadline != null && g.deadline!! > effectiveDeadline &&
                    g.copy(deadline = expected.deadline, inheritProgramDeadline = expected.inheritProgramDeadline,
                        modified = expected.modified) == expected) {
                    vm.prepareCapabilityAction(CapabilityRequest.ExtendGoalDeadline(g.id, g.deadline!!),
                        expectedGoal = expected, expectedProgram = parent, guardExpectedProgram = true,
                        onError = failure, onPrepared = accepted)
                } else vm.saveGoal(expected, g, expectedProgram = parent, onError = failure, onSaved = accepted)
            }
        "pain" ->
            PainFormWithReceipt(pain, pain?.let { opened -> state.pain.singleOrNull { it.id == opened.id } },
                { modal = null; painSpotId = null; painZonePrefill = null },
                initialSpot = listOf("front", "back").flatMap(BodyLocation::spots).find { it.id == painSpotId }, initialZone = painZonePrefill) { expected, value, failed, accepted ->
                vm.savePain(expected, value, onError = failed, onSaved = accepted)
            }
        "progress-goal-actions" -> {
            val current = state.goals.firstOrNull { it.id == managingProgressGoal }
            if (current != null) GoalActionsSheet(vm, current, state.goalPrograms,
                { managingProgressGoal = null; modal = null }) { goal = current; modal = "goal" }
            else LaunchedEffect(managingProgressGoal) { managingProgressGoal = null; modal = null }
        }
        "fiches" -> {
            val favorites by vm.fieldGuideFavorites.collectAsState()
            FieldGuides2027(favorites, vm::toggleFieldGuideFavorite, { modal = null })
        }
        "navigate" -> GlobalSearchHost(vm, state, { modal = null }, { id -> selectFeature(id); searchReturn = true },
            askAssistant = { question -> modal = null; assistantOriginKey = null; assistantOriginIntent = null; openAssistantWithContext(question, null) }) searchTarget@{ target ->
            if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture)) return@searchTarget
            if (target is ObjectSearchTarget.EquipmentItem &&
                state.equipment.singleOrNull { it.id == target.value.id } != vm.state.value.equipment.singleOrNull { it.id == target.value.id }) {
                vm.message.value = "Ce matériel a changé. Relis sa version avant de le modifier."
                return@searchTarget
            }
            modal = null
            liveOpen = false
            when (target) {
                is ObjectSearchTarget.ExerciseItem -> {
                    showExercise(target.value)
                    detailShowEnglishName = exerciseEnglishNameFromSearch(target.value, vm.globalSearchContext.query)
                }
                is ObjectSearchTarget.EquipmentItem -> { equipment = target.value; modal = "equipment" }
                is ObjectSearchTarget.Template -> showPlan(target.value)
                is ObjectSearchTarget.Program -> { selectFeature("goal-projects"); assistantProgramId = target.value.id }
                is ObjectSearchTarget.GoalItem -> openGoal(target.value.id, false)
                is ObjectSearchTarget.SessionItem -> trainingRecapId = target.value.id
                is ObjectSearchTarget.ActivityItem -> { activity = target.value; modal = "activity-details" }
                is ObjectSearchTarget.Route -> { showRoutes(null); routeOpenSavedRequest++; routeOpenSavedId = target.value.id }
                is ObjectSearchTarget.Definition, is ObjectSearchTarget.Feature -> Unit
            }
            searchReturn = true
        }
        // Health Connect owns a FormDialog. Samsung and TCX own Pages and are routed
        // exclusively inside Scaffold above, never superimposed on the current tab.
        "health-connect" -> HealthConnectScreen(vm.health, { run -> vm.recordSyncRun(run) }, vm::reportScreenFailure) { modal = null; leaveSearchIfClear() }
        "body" -> BodyOverview(state, { modal = null; leaveSearchIfClear() }, { spot ->
            pain = null
            painSpotId = spot?.id
            modal = "pain"
        }, { p -> pain = p; painSpotId = null; modal = "pain" })
        "equipment" ->
            equipment?.let { e -> key(if (equipmentFromCalibration) calibrationEquipmentOpening else -1) {
                val returnFromEquipment = {
                    modal = if (equipmentFromCalibration) "calibration" else null
                    equipmentFromCalibration = false
                    leaveSearchIfClear()
                }
                EquipmentFormWithReceipt(e,
                    canonicalSource = e.takeIf { state.equipment.any { stored -> stored.id == e.id } },
                    current = state.equipment.singleOrNull { it.id == e.id }, dismiss = returnFromEquipment) { expected, value, failed, accepted ->
                    vm.saveEquipment(expected, value, onError = failed, onSaved = accepted)
                }
            } }
        "settings" ->
            SettingsForm(state.settings, { modal = null }) { s ->
                vm.run {
                    vm.repo.updateSettings { current ->
                        current.copy(theme = s.theme, interfaceLevel = s.interfaceLevel,
                            easyPace = s.easyPace, keepScreen = s.keepScreen, availability = s.availability)
                    }
                    vm.message.value = "Enregistré sur cet appareil"
                    modal = null
                }
            }
        "calibration" ->
            if (detailId == null && chosenPlan == null) {
                screenStates.SaveableStateProvider("calibration") {
                    CalibrationForm(vm, state, { modal = null }, showPlan, showExercise) equipmentCalibration@{ selected ->
                        if (navigationDataEpoch != vm.dataEpoch.value || !vm.journalGestureAccepted(journalGesture)) return@equipmentCalibration
                        if (state.equipment.singleOrNull { it.id == selected.id } != vm.state.value.equipment.singleOrNull { it.id == selected.id }) {
                            vm.message.value = "Ce matériel a changé. Relis sa version avant de le modifier."
                            return@equipmentCalibration
                        }
                        equipment = selected
                        calibrationEquipmentOpening++
                        equipmentFromCalibration = true
                        modal = "equipment"
                    }
                }
            }
        "builder" ->
            Builder(vm, state, { modal = null; searchReturn = false }, course = { modal = null; testsOpen = true },
                planning = { modal = "studio-planning" }) { p ->
                modal = null
                showPlan(p)
            }
        "studio-planning" -> {
            val draft = state.values<WorkoutDraft>(WorkoutStudio.DRAFT).firstOrNull()
            val disciplines = draft?.steps.orEmpty().map { step ->
                draft?.guided?.firstOrNull { it.stepId == step.id }?.sport?.sport ?: MultisportJournal.disciplineOf(vm.pack, step)
            }.distinct()
            val sport = disciplines.singleOrNull()?.let { if (it == "combat") "martial_arts" else it }
                ?.takeIf { id -> com.programmesport.experience.planning.PlanningForm.sports.any { it.id == id } } ?: "other"
            SportPlanningScreen(vm, { modal = "builder" }, { p ->
                modal = null; showPlan(p)
            }, chooseGoals = choosePlanningGoals, onOpenGoalSource = openPlanningGoalSource,
                initialDraft = com.programmesport.experience.planning.EngagementDraft(
                name = draft?.name.orEmpty(), sport = sport, weekly = false,
                minutes = null, customMinutes = true))
        }
        "planning" -> SportPlanningScreen(vm, { modal = null }, { p -> modal = null; showPlan(p) },
            chooseGoals = choosePlanningGoals, onOpenGoalSource = openPlanningGoalSource)
        "reset" ->
            Confirm(
                "Effacer le journal local ?",
                "Sans sauvegarde, ces données ne pourront pas être récupérées. Cette action efface aussi les corrections et les séances en cours. Les traces GPS restent dans Outdoor, où elles se suppriment séparément.",
                "Effacer",
                { modal = null },
                busy = busy,
            ) {
                protectedAction.request("Effacer le journal local et ses révisions") {vm.reset();modal=null}
            }
    }
    }
    if (askStack.isNotEmpty()) CompositionLocalProvider(LocalAsk provides { n -> askKeys = (askStack.map { it.key } + n.key).joinToString("\u001F") }) {
        AskSheet(askStack, selfHost.world, askHandlers,
            push = { n -> askKeys = (askStack.map { it.key } + n.key).joinToString("\u001F") },
            pop = { askKeys = askStack.dropLast(1).joinToString("\u001F") { it.key } },
            dismiss = { askKeys = "" })
    }
    prepared?.let { b ->
        Confirm(
            "Restauration vérifiée",
            "${b.entries.size} événements valides, format ${b.schema}. Remplacer le journal actuel par cette sauvegarde ? L'état précédent sera sauvegardé automatiquement sur cet appareil avant le remplacement, puis consultable dans Gestion des données.",
            "Remplacer le journal",
            { vm.discardBackupPreview() },
            busy = busy,
        ) {
            protectedAction.request("Remplacer le journal par la sauvegarde vérifiée") {vm.restore(b)}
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
    openExercise: (String) -> Unit = {},
    openGoal: (String?) -> Unit = { navigate("coach") },
    resumeLive: () -> Unit = {},
    onSessionSwitchAction: (com.programmesport.experience.training.OnDemandAction2027) -> Unit = {},
    pathFeed: com.programmesport.experience.ambition.AmbitionPathFeedScene = com.programmesport.experience.ambition.AmbitionPathFeedScene(),
    onReviewPath: ((String) -> Unit)? = null,
    proactive: (@Composable () -> Unit)? = null,
) {
    // Aujourd'hui 2027 : scène composée par `experience-2027`, gestes et effets par son réducteur.
    // Les entrées `routes`, `calibration`, `tests` et `programs` restent dans la signature pour le
    // shell ; Outdoor, prise de repères et programmes s'ouvrent depuis Entraînement.
    Today2027(vm, state, busy, preview, add, pain, navigate, openAssistantPrompt, openHealthMetric, openExercise, openGoal, resumeLive, onSessionSwitchAction,
        pathFeed = pathFeed, onReviewPath = onReviewPath, proactive = proactive)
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
                "Vérifie le réalisé et les valeurs facultatives. Aucun champ vide n’est remplacé par une estimation."
        }
    }
}

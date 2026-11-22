package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import com.programmesport.outing.MeasuredTrace
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val runModes =
    linkedMapOf(
        "EASY" to "Mixte / facile",
        "ROAD" to "Route",
        "TRAIL" to "Chemins / trail",
        "INTERVALS" to "Fractionné sur un terrain",
        "SHUTTLE" to "Luc Léger · navettes 20 m",
        "HILLS" to "Dénivelé",
    )

val travelModes = linkedMapOf("RUN" to "Course", "WALK" to "Marche", "BIKE" to "Vélo")

@Composable
internal fun RoutePlannerScreen(
    vm: AppModel,
    snapshot: Snapshot,
    plan: Plan?,
    returnLabel: String,
    onBack: () -> Unit,
    controller: RouteController = vm.routeController,
    offlineController: OfflineRouteController = vm.offlineMaps,
    onOutingVisibilityChanged: (Boolean) -> Unit = {},
    openSavedRouteId: String? = null,
    openSavedRouteRequest: Long = 0L,
    onOpenActivity: (Activity) -> Unit = {},
    consultedTraceId: String? = null,
    onConsultTrace: (String) -> Unit = {},
    /** Identifiant porté par la notification « Ouvrir ». N'ouvre pas le GPS. */
    openRecordingId: String? = null,
    openRecordingRequest: Long = 0L,
    openTraceRestore: Boolean = false,
    programSessionId:String?=null,
) {
    val context=androidx.compose.ui.platform.LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val operationBusy by vm.busy.collectAsStateWithLifecycle()
    val state by controller.state.collectAsStateWithLifecycle()
    // Pendant que la carte est à l'écran, le traitement des cartes téléchargées attend : la fluidité d'abord.
    DisposableEffect(Unit) { vm.osmModules.mapInUse = true; onDispose { vm.osmModules.mapInUse = false } }
    val renderedOperation=state.operation
    val renderedSegments=state.segments
    val screenOwner=remember(vm,state.selected?.id,consultedTraceId,openSavedRouteId,openSavedRouteRequest,openRecordingId,openRecordingRequest) {
        java.util.concurrent.atomic.AtomicBoolean(true)
    }
    DisposableEffect(screenOwner) {onDispose {screenOwner.set(false)}}
    val atlasPublication by controller.atlasPublication.collectAsStateWithLifecycle()
    val usableSelection = state.selected?.takeIf { vm.routePlannerPrivateDraft.current.assistantTransferIssue.value==null &&
        RouteMath.valid(it) && state.kind(it) != RouteProposalKind.PARTIAL }
    val selectedPlanReading by produceState<Pair<RunningRoute, com.programmesport.outing.OutdoorUse.Plan>?>(null, state.selected) {
        value = controller.selectedPlanReading()
    }

    val planReading = selectedPlanReading?.takeIf { it.first == state.selected }?.second
    val planRequest=controller.plannedRequest()?.takeIf { state.selected?.travel==it.travel }
    val selectedGeoReading by produceState<Pair<RunningRoute,GeoFidelity.RouteReading>?>(null,state.selected,planRequest) {
        val selected=state.selected
        value=selected?.let { route -> withContext(Dispatchers.Default) { route to GeoFidelity.route(route,planRequest) } }
    }
    val geographicReading=selectedGeoReading?.takeIf { it.first==state.selected }?.second
    val offline by offlineController.state.collectAsStateWithLifecycle()
    val location = rememberOutdoorLocationSession()
    val recordingRuntime=(androidx.compose.ui.platform.LocalContext.current.applicationContext as SportApplication).outdoorRecording
    val recordingState by recordingRuntime.state.collectAsStateWithLifecycle()
    // Mode fantôme : la référence vit en mémoire dans l'AppModel ; l'écart se relit à chaque point du relevé.
    val ghostHeld by vm.ghostSession.current.collectAsStateWithLifecycle()
    val ghostReading = remember(ghostHeld,recordingState.phase,recordingState.metadata?.routeId,recordingState.report) {
        ghostReadingFor(ghostHeld,recordingState)
    }
    val recordingExperience = recordingInput(recordingRuntime)
    val recordingBadge = com.programmesport.experience.outdoor.OutingRecording.badge(recordingExperience, System.currentTimeMillis(), java.time.ZoneId.systemDefault())

    val recordingPosition by recordingRuntime.position.collectAsStateWithLifecycle()
    var recordingOpenError by remember(openRecordingId, openRecordingRequest) { mutableStateOf<String?>(null) }
    LaunchedEffect(openRecordingId, openRecordingRequest) {
        val id = openRecordingId ?: return@LaunchedEffect
        recordingOpenError = null
        val held = recordingRuntime.state.value
        if (held.metadata?.id == id && held.phase != OutdoorRecordingPhase.EMPTY) return@LaunchedEffect
        if (recordingRuntime.serviceAttached || held.phase in setOf(OutdoorRecordingPhase.RECORDING, OutdoorRecordingPhase.PAUSED, OutdoorRecordingPhase.INTERRUPTED)) {
            recordingOpenError = if (held.metadata == null) "Un enregistrement est en cours d'ouverture. Réessaye lorsque ses commandes sont disponibles ; aucune autre sortie n'a été ouverte."
                else "Une autre sortie est ouverte. Ses commandes restent ci-dessous ; termine-la avant d'ouvrir cette ancienne notification."
            return@LaunchedEffect
        }
        try {
            recordingRuntime.refresh()
            val current = recordingRuntime.state.value
            if (current.metadata?.id != id) {
                if (recordingRuntime.serviceAttached || current.phase in setOf(OutdoorRecordingPhase.RECORDING, OutdoorRecordingPhase.PAUSED, OutdoorRecordingPhase.INTERRUPTED)) {
                    recordingOpenError = if (current.metadata == null) "Un enregistrement est en cours d'ouverture. Réessaye lorsque ses commandes sont disponibles ; aucune autre sortie n'a été ouverte."
                else "Une autre sortie est ouverte. Ses commandes restent ci-dessous ; termine-la avant d'ouvrir cette ancienne notification."
                    return@LaunchedEffect
                }
                recordingRuntime.inspect(id)
            }
        } catch (c: kotlinx.coroutines.CancellationException) { throw c }
          catch (t: Throwable) {
              if (com.programmesport.ScreenFailures.fatal(t)) throw t
              recordingOpenError = "Cette sortie ne peut pas être ouverte. Retrouve-la dans l’historique."
          }
    }
    val recordingOwnsPosition=recordingState.phase==OutdoorRecordingPhase.RECORDING
    val visiblePosition=if(recordingOwnsPosition) recordingPosition else location.state
    val privateDraft = vm.routePlannerPrivateDraft.current
    privateDraft.seed(snapshot.settings)
    val mapState=privateDraft.map
    val mapControls = remember { OutdoorMapControls() }
    var plannerOpen by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    // Option « Nouveauté » : « Mes classiques » (0.0, comportement actuel) ou « Découvrir » (0.8). RAM seulement.
    var discover by remember(controller) { mutableStateOf(controller.noveltyPreference > 0.0) }
    val setDiscover: (Boolean) -> Unit = { on ->
        discover = on
        controller.noveltyPreference = if (on) RouteNoveltyHistory.DISCOVER_PREFERENCE else 0.0
    }
    // Un contrôleur sans source d'historique (écran ouvert hors AppModel) reçoit celle des traces enregistrées.
    LaunchedEffect(controller, vm) { if (controller.noveltyHistory == null) controller.noveltyHistory = { vm.routeNoveltyHistory.index() } }
    // A searched place is a camera destination, never an implicitly retained departure.
    var focusedSearchPlace by mapState.place
    var searchPlaceNoticeVisible by mapState.noticeVisible
    var outdoorSheet by rememberSaveable { mutableStateOf(OutdoorSheet.HALF) }
    var trackingRoute by remember(state.selected?.id) { mutableStateOf(false) }
    // Navigation only: restore the exact report, never its measures, permission or a command.
    var showingOuting by rememberSaveable(privateDraft) { mutableStateOf(false) }
    var shownOutingRecordingId by rememberSaveable(privateDraft) {mutableStateOf<String?>(null)}
    var shownOutingRouteId by rememberSaveable(privateDraft) {mutableStateOf<String?>(null)}
    var consultedTraceIdLocal by rememberSaveable(privateDraft) { mutableStateOf(consultedTraceId) }
    var lastConsultedArgument by rememberSaveable(privateDraft) { mutableStateOf(consultedTraceId) }
    val recordingOpen=recordingState.metadata!=null && recordingState.phase!=OutdoorRecordingPhase.EMPTY
    val recordingActiveNow=recordingState.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)
    val presentedOutingTarget=recordingRuntime.commandTarget(recordingState.metadata?.id)
    val presentedOutingRoute=state.selected
    val outingVisible = OutdoorOutingNavigation.visible(showingOuting,shownOutingRecordingId,shownOutingRouteId,
        recordingState.metadata?.id,state.selected?.id,recordingOpen,recordingActiveNow,trackingRoute)
    fun openOuting(expected:OutdoorRecordingCommandTarget?=presentedOutingTarget,preview:Boolean=false):Boolean {
        if(!screenOwner.get() || vm.routePlannerPrivateDraft.current!==privateDraft)return false
        val current=recordingRuntime.state.value
        if(!preview && expected!=null) {
            if(!recordingRuntime.matchesCommandTarget(expected) || current.phase==OutdoorRecordingPhase.EMPTY)return false
            shownOutingRecordingId=expected.recordingId
        } else {
            if(current.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED) ||
                presentedOutingRoute==null || controller.state.value.selected!=presentedOutingRoute)return false
            shownOutingRecordingId=null;trackingRoute=true
        }
        shownOutingRouteId=presentedOutingRoute?.id
        consultedTraceIdLocal=null;showingOuting=true;plannerOpen=false;searchOpen=false
        return true
    }
    fun closeDeletedOuting(expected:OutdoorRecordingCommandTarget?=presentedOutingTarget) {
        if(screenOwner.get() && vm.routePlannerPrivateDraft.current===privateDraft && expected!=null &&
            recordingRuntime.commandTicket()==expected.ticket && recordingRuntime.state.value.metadata==null &&
            (shownOutingRecordingId==null || shownOutingRecordingId==expected.recordingId)) {
            showingOuting=false;trackingRoute=false;plannerOpen=false;location.stop()
        }
    }
    LaunchedEffect(mapState,state.selected?.id) {
        if(mapState.observeRoute(state.selected?.id) && shownOutingRouteId!=state.selected?.id) {
            showingOuting=false;plannerOpen=true
        }
    }
    var previousRecordingId by rememberSaveable(privateDraft) {mutableStateOf(recordingState.metadata?.id)}
    var previousRecordingActive by rememberSaveable(privateDraft) {mutableStateOf(recordingActiveNow)}
    LaunchedEffect(recordingState.metadata?.id,recordingState.phase) {
        val current=recordingState
        val id=current.metadata?.id
        if(OutdoorOutingNavigation.completed(previousRecordingId,previousRecordingActive,id,current.phase==OutdoorRecordingPhase.FINISHED)!=null)
            recordingRuntime.commandTarget(id)?.let {openOuting(it)}
        // An initial empty read must not erase the restored source before its actual metadata arrives.
        if(id!=null) {previousRecordingId=id;previousRecordingActive=current.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)}
    }
    var startRecordingRequest by remember {mutableLongStateOf(0L)}
    var discardRecordingRequest by remember {mutableStateOf<Pair<String,Long>?>(null)}
    var discardSequence by remember {mutableLongStateOf(0L)}
    LaunchedEffect(openRecordingId,openRecordingRequest,recordingState.metadata?.id,recordingState.phase,consultedTraceId) {
        if(consultedTraceId==null && openRecordingId!=null && recordingState.metadata?.id==openRecordingId && recordingState.phase!=OutdoorRecordingPhase.EMPTY)
            recordingRuntime.commandTarget(openRecordingId)?.let {openOuting(it)}
    }
    val notifyOuting by rememberUpdatedState(onOutingVisibilityChanged)
    LaunchedEffect(outingVisible) { notifyOuting(outingVisible) }
    DisposableEffect(Unit) { onDispose { notifyOuting(false) } }
    androidx.activity.compose.BackHandler(outingVisible) { showingOuting = false }
    var liveTilesConsent by rememberMapLiveTilesConsent()
    // Stopping GPS doesn't make the retained camera centre public again.
    var privateViewport by remember { mutableStateOf(false) }
    fun markPrivateViewport() {privateViewport=true;mapState.markPrivate()}
    var cameraReadRequest by remember { mutableIntStateOf(0) }
    val cameraRead by key(vm,cameraReadRequest) {
        produceState<Computed<com.programmesport.experience.outdoor.OutdoorCameraAccess>>(Computed()) {
        withContext(Dispatchers.Main.immediate) {
            value=Computed()
            try { value=Computed(vm.outdoorCamera.open("route-planner")) }
            catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
            catch(failure:Throwable) {
                if(com.programmesport.ScreenFailures.fatal(failure))throw failure
                value=Computed(error="La dernière vue Outdoor ne peut pas être relue. Réessaie ; tes traces sont intactes.")
            }
        }
        }
    }
    val retainedPrivateViewport=privateViewport || mapState.privateViewport || cameraRead.value?.snapshot?.privateViewport==true ||
        recordingState.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED) ||
        outingVisible && shownOutingRecordingId==recordingState.metadata?.id && recordingState.phase==OutdoorRecordingPhase.FINISHED
    val cameraProblem by vm.outdoorCamera.problem.collectAsStateWithLifecycle()

    LaunchedEffect(recordingState.phase) {
        if(recordingState.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {markPrivateViewport()}
    }
    var progress by remember(state.selected, visiblePosition, trackingRoute) { mutableStateOf<OutdoorRouteProgress?>(null) }
    LaunchedEffect(state.selected,visiblePosition,trackingRoute) {
        if(trackingRoute)progress=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            OutdoorProgress.calculate(state.selected,visiblePosition.fix,
                android.os.SystemClock.elapsedRealtimeNanos(),visiblePosition.permission)
        }
    }
    LaunchedEffect(Unit) { offlineController.refresh() }
    LaunchedEffect(state.selected) { offlineController.select(state.selected) }
    val pageScroll = rememberScrollState()
    LaunchedEffect(openRecordingId, openRecordingRequest,openTraceRestore) {
        if (openRecordingId != null || openTraceRestore) {
            plannerOpen = true; outdoorSheet = OutdoorSheet.FULL
        }
    }
    // Ancres de défilement (Outdoor 2027) : la planification et les cartes hors ligne sont sous la carte et le parcours.
    var planY by remember { mutableIntStateOf(0) }
    var offlineY by remember { mutableIntStateOf(0) }
    // The sheet and its scroll remain owned by the person, including after calculation.
    val uiScope = rememberCoroutineScope()
    val outingCommand=rememberOutingCommand(recordingRuntime,
        onPrivate={markPrivateViewport();location.stop()},
        onFailure={recordingOpenError=it})
    val outingActive=recordingState.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)
    val startEntry=com.programmesport.experience.outdoor.OutdoorStart.entry(usableSelection!=null,outingActive || trackingRoute)
    // Recette S21+ : une sortie terminée ET déjà gardée au journal ne doit plus remplacer « Démarrer une sortie » par
    // « Voir le bilan » (il fallait un arrêt forcé). Un bilan pas encore gardé reste prioritaire : rien n'est perdu.
    val finishedRecap=recordingState.metadata!=null && recordingState.phase==OutdoorRecordingPhase.FINISHED
    val recapKept=finishedRecap && recordingState.metadata?.id?.let { id ->
        snapshot.activities.any { a -> a.sources.any { it.recordId == "outdoor:$id" } } } == true
    val retainedRecap=finishedRecap && !recapKept
    val mapEntryLabel=if(retainedRecap) "Voir le bilan" else startEntry.labelFr
    fun enterOuting() {
        if(retainedRecap) {openOuting();return}
        if(vm.routePlannerPrivateDraft.current.assistantTransferIssue.value!=null && !outingActive && !trackingRoute) {
            plannerOpen=true;outdoorSheet=OutdoorSheet.FULL;return
        }
        if (state.selected != null && usableSelection == null && !outingActive && !trackingRoute) return
        if(!startEntry.opensSheet)openOuting(preview=trackingRoute && shownOutingRecordingId==null)
        else {plannerOpen=true;startRecordingRequest++}
    }
    var savedOffset by rememberSaveable {mutableIntStateOf(0)}
    var universeOpen by rememberSaveable { mutableStateOf(false) }
    val savedRoutes by remember(vm.repo,savedOffset) {vm.repo.routeSummaries(savedOffset)}.collectAsStateWithLifecycle(initialValue=emptyList())
    var inspectedRoutePoint by remember { mutableStateOf<GeoPoint?>(null) }
    LaunchedEffect(state.selected?.id) { inspectedRoutePoint=null }
    LaunchedEffect(progress?.snappedPoint,trackingRoute) {
        val currentProgress=progress
        if(trackingRoute && currentProgress?.reliable==true) {
            val route=state.selected
            val samples=when {
                route==null -> emptyList()
                route.elevationSegments.isNotEmpty() -> route.elevationSegments.getOrNull(currentProgress.segmentIndex ?: -1).orEmpty()
                route.elevationProfile.isNotEmpty() -> route.elevationProfile
                else -> RouteMath.segments(route).getOrNull(currentProgress.segmentIndex ?: -1).orEmpty().filter {it.elevation!=null}
            }
            // Select an existing retained altitude sample. Never synthesize a GPS altitude.
            currentProgress.snappedPoint?.let { point ->
                inspectedRoutePoint=samples.minByOrNull {RouteMath.distance(point,it)}
            }
        }
    }
    var query by privateDraft.query
    var placeLookup by rememberSaveable { mutableStateOf(false) }
    var pendingIndex by rememberSaveable { mutableIntStateOf(-1) }
    var lat by privateDraft.lat
    var lon by privateDraft.lon
    var startLabel by privateDraft.startLabel
    var venueLat by privateDraft.venueLat
    var venueLon by privateDraft.venueLon
    var venueLabel by privateDraft.venueLabel
    var searchingVenue by rememberSaveable { mutableStateOf(false) }
    var shape by rememberSaveable { mutableStateOf("GENERATED_LOOP") }
    var advancedSection by rememberSaveable { mutableStateOf<String?>(null) }
    var routeMenuOpen by remember { mutableStateOf(false) }
    var fieldSearchTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var fieldPendingPlace by remember { mutableStateOf<PlaceResult?>(null) }
    var recentPlacesJson by privateDraft.recentPlacesJson
    val recentPlaces = remember(recentPlacesJson) { PlaceSearchPresentation.readRecent(recentPlacesJson) }
    var calculateRevision by remember { mutableLongStateOf(0L) }
    var clearTarget by remember { mutableStateOf<String?>(null) }
    var savedRouteToDelete by remember { mutableStateOf<String?>(null) }
    var clearExpectedRoute by remember { mutableStateOf<RunningRoute?>(null) }
    var longPressPoint by remember { mutableStateOf<GeoPoint?>(null) }
    fun rememberPlace(place: PlaceResult) {
        recentPlacesJson = PlaceSearchPresentation.writeRecent((listOf(place) + recentPlaces.filterNot { PlaceSearchPresentation.samePlace(it, place) }).take(5))
    }
    var stopsJson by privateDraft.stopsJson
    val stops=remember(stopsJson) { Codec.json.decodeFromString<List<RouteWaypoint>>(stopsJson) }
    var searchingStop by privateDraft.searchingStop
    var editingStopId by privateDraft.editingStopId
    var undoStopsJson by privateDraft.undoStopsJson
    val renderedUndo=undoStopsJson
    var undoRoute by remember { mutableStateOf<RunningRoute?>(null) }
    var undoMode by remember { mutableStateOf<String?>(null) }
    var undoProof by remember {mutableStateOf<RoutePlannerRequestProof?>(null)}
    var originFromGps by privateDraft.originFromGps
    var departureManuallyCleared by privateDraft.departureManuallyCleared
    var originWaypointId by privateDraft.originWaypointId
    // Provenance follows a point through reversal and undo, not the current field.
    // This remains local form state; no GPS origin is promoted to a public search bias.
    var gpsWaypointsJson by privateDraft.gpsWaypointsJson
    val gpsWaypoints=remember(gpsWaypointsJson) {Codec.json.decodeFromString<List<RouteWaypoint>>(gpsWaypointsJson)}
    fun wasGpsWaypoint(id:String,point:GeoPoint)=gpsWaypoints.any {it.id==id && it.point==point}
    fun retainGpsWaypoint(id:String,point:GeoPoint) {
        if(!wasGpsWaypoint(id,point))gpsWaypointsJson=Codec.json.encodeToString(gpsWaypoints+RouteWaypoint(id,"",point))
    }
    fun restoreOriginProvenance(point:GeoPoint) {
        vm.routePlannerPrivateDraft.confirmManualDeparture(privateDraft)
        val known=gpsWaypoints.firstOrNull {it.point==point}
        originFromGps=known!=null
        if(known!=null)originWaypointId=known.id
    }
    var suggestions by rememberSaveable { mutableStateOf(false) }
    var searchAround by rememberSaveable { mutableStateOf(true) }
    var pickOnMap by rememberSaveable { mutableStateOf(false) }
    var online by rememberMapBackgroundPreference()
    val mapNetworkAvailable by rememberMapNetworkAvailability()
    var regionalDownloadOpen by rememberSaveable { mutableStateOf(false) }
    var backgroundCovered by remember { mutableStateOf(false) }
    val regionalState by vm.regionalMaps.state.collectAsState()
    val regionalImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm.regionalMaps::importDocument) }
    var mode by rememberSaveable { mutableStateOf("EASY") }
    var travel by rememberSaveable { mutableStateOf("RUN") }
    // One recipe for the saved list and global search. An explicit new selection reloads
    // its current head; rotation preserves form edits, a new controller reloads the same ID.
    var openedSavedRoute by privateDraft.openedSavedRoute
    var openedSavedRequest by privateDraft.openedSavedRequest
    var openedControllerOwner by privateDraft.openedControllerOwner
    fun showSavedRoute(id: String, request: Long? = null, populateForm: Boolean = true) = controller.loadSaved(
        read = {requireNotNull(vm.repo.route(id)) {"Ce parcours n’est plus disponible."}},
        loaded = { route ->
        if (populateForm) {
            restoreOriginProvenance(route.origin)
            lat = route.origin.lat.toString()
            lon = route.origin.lon.toString()
            shape=route.shape.name
            stopsJson=Codec.json.encodeToString(route.waypoints)
            undoStopsJson=null;editingStopId=null
            searchingStop=null
            mode = route.mode.name
            travel = route.travel.name
            venueLat = ""
            venueLon = ""
            venueLabel = ""
            startLabel = "Départ du parcours enregistré"
        }
        if (request != null) {
            openedSavedRoute=id;openedSavedRequest=request;openedControllerOwner=vm.routeUiIdentity
        }
    })
    LaunchedEffect(openSavedRouteId,openSavedRouteRequest,vm.routeUiIdentity) {
        val id=openSavedRouteId
        val newSelection=openedSavedRoute!=id || openedSavedRequest!=openSavedRouteRequest
        if (id!=null && (newSelection || openedControllerOwner!=vm.routeUiIdentity))
            showSavedRoute(id,openSavedRouteRequest,populateForm=newSelection)
    }
    var walkPace by rememberSaveable { mutableStateOf("") }
    var bikeSpeed by rememberSaveable { mutableStateOf("") }
    val plannedRun = plan?.steps?.filter { it.exercise == "run" }.orEmpty()
    val plannedMain = plannedRun.filter { it.block == Block.MAIN }
    var doseMode by rememberSaveable {
        mutableStateOf(if (plannedMain.any { it.seconds != null }) "time" else "distance")
    }
    var minutes by rememberSaveable {
        mutableStateOf(
            plannedMain
                .sumOf { (it.seconds ?: 0) * it.sets }
                .takeIf { it > 0 }
                ?.let { number(it / 60.0) } ?: ""
        )
    }
    var kilometres by rememberSaveable {
        mutableStateOf(
            plannedMain
                .sumOf { (it.distanceM ?: 0.0) * it.sets }
                .takeIf { it > 0 }
                ?.let { number(it / 1000) } ?: ""
        )
    }
    var paceText by rememberSaveable {
        mutableStateOf(snapshot.settings.easyPace?.let(PaceInput::minutesText) ?: "")
    }
    var ascent by rememberSaveable { mutableStateOf("") }
    var seed by rememberSaveable { mutableIntStateOf(0) }
    var localError by remember { mutableStateOf<String?>(null) }
    val assistantRequest=vm.routePlannerPrivateDraft.pendingAssistantRequest
    LaunchedEffect(assistantRequest,controller,privateDraft) {
        if(assistantRequest==null || vm.routePlannerPrivateDraft.current !== privateDraft)return@LaunchedEffect
        val live=controller.state.value
        val offered=vm.routePlannerPrivateDraft.consumeAssistantRequest(controller.plannedRequest(),live.selected,live.currentRouteIds,live.operation)
            ?: run {plannerOpen=true;outdoorSheet=OutdoorSheet.FULL;return@LaunchedEffect}
        val request=offered.request
        shape=request.shape.name;mode=request.mode.name;travel=request.travel.name
        doseMode=if(request.durationSeconds!=null)"time" else "distance"
        minutes=request.durationSeconds?.let {number(it/60.0)}.orEmpty()
        kilometres=request.distanceM?.let {number(it/1000.0)}.orEmpty()
        paceText=request.paceSecondsPerKm?.let(PaceInput::minutesText).orEmpty()
        walkPace=if(request.travel==TravelMode.WALK)paceText else ""
        bikeSpeed=request.speedKmh?.let(::number).orEmpty()
        ascent=request.desiredAscentM?.let(::number).orEmpty();seed=request.seed
        undoRoute=null;undoMode=null;localError=null;calculateRevision=0
        searchingVenue=false;searchOpen=false;placeLookup=false;pickOnMap=false;suggestions=false
        pendingIndex=-1;fieldSearchTarget=null;fieldPendingPlace=null;mapState.clear()
        // Recette S21+ (D4) : le panneau plein écran restauré cachait la boucle reçue ; elle s'affiche au-dessus du panneau mi-hauteur.
        // Passe 8 : même à mi-hauteur le panneau couvrait la boucle ; il s'ouvre réduit, la boucle cadrée au-dessus.
        outdoorSheet=OutdoorSheet.PEEK
    }
    val special = mode in setOf("INTERVALS", "SHUTTLE")
    val origin =
        decimal(lat)?.let { a -> decimal(lon)?.let { b -> GeoPoint(a, b).takeIf { it.valid() } } }
    val venue =
        decimal(venueLat)?.let { a ->
            decimal(venueLon)?.let { b -> GeoPoint(a, b).takeIf { it.valid() } }
        }
    LaunchedEffect(visiblePosition.fix, location.requested) {
        val fix = visiblePosition.fix
        if (privateDraft.permitsAutomaticDeparture(vm.routePlannerPrivateDraft.pendingAssistantRequest!=null) && origin == null &&
            OutdoorRecordingService.permitted(context) && location.requested && visiblePosition.status == OutdoorLocationStatus.ACTIVE &&
            fix?.fresh(android.os.SystemClock.elapsedRealtimeNanos()) == true) {
            lat = fix.point.lat.toString(); lon = fix.point.lon.toString(); startLabel = "Ma position"; originFromGps = true
            retainGpsWaypoint(originWaypointId,fix.point)
        }
    }
    fun invalidate() {
        controller.invalidate()
        localError = null
    }
    fun draftCurrent()=vm.routePlannerPrivateDraft.current===privateDraft && controller.isCurrent(renderedOperation)
    fun currentStopsMatch()=Codec.json.decodeFromString<List<RouteWaypoint>>(privateDraft.stopsJson.value)==stops
    fun requestProof()=RoutePlannerRequestProof(lat,lon,venueLat,venueLon,shape,mode,travel,doseMode,minutes,kilometres,paceText,walkPace,bikeSpeed,ascent)
    fun commitStops(change: RouteWaypointChange) {
        if(vm.routePlannerPrivateDraft.current!==privateDraft || !controller.isCurrent(renderedOperation) ||
            !privateDraft.commitStops(change))return
        undoProof=requestProof()
        undoMode = mode
        undoRoute = state.selected?.takeIf { route -> origin != null && RouteFreshness.publishable(route,
            RouteFreshness.Request(origin, change.before, RouteShape.valueOf(shape), TravelMode.valueOf(travel))) != null }
        // The private draft has already committed this exact before/after pair.
        searchingStop = null; editingStopId = null
        invalidate()
        if (advancedSection == null) calculateRevision++
    }
    fun moveStage(id: String, delta: Int) {
        if(!draftCurrent() || !currentStopsMatch())return
        val index = if (id.startsWith("leg-")) {
            if (state.segments.size != stops.size) return
            id.removePrefix("leg-").toIntOrNull() ?: return
        } else stops.indexOfFirst { it.id == id }
        val stop = stops.getOrNull(index) ?: return
        val to = index + delta
        if (to !in stops.indices) return
        commitStops(RouteWaypointEdits.move(stops, stop.id, to))
    }
    fun choose(point: GeoPoint, label: String) {
        if (searchingStop != null) {
            if (advancedSection == null) shape = if (stops.size + (if (editingStopId == null) 1 else 0) > 1) "ORDERED" else "POINT_TO_POINT"
            val change = editingStopId?.let { RouteWaypointEdits.replace(stops, it, label.take(240), point) }
                ?: RouteWaypointEdits.insert(stops, searchingStop!!.coerceIn(0, stops.size),
                    RouteWaypoint(java.util.UUID.randomUUID().toString(), label.take(240), point))
            commitStops(change); query = ""
        } else if (searchingVenue) {
            invalidate()
            venueLat = point.lat.toString(); venueLon = point.lon.toString(); venueLabel = label
            searchingVenue = false; query = ""
        } else {
            invalidate()
            vm.routePlannerPrivateDraft.confirmManualDeparture(privateDraft)
            lat = point.lat.toString(); lon = point.lon.toString(); startLabel = label
            originFromGps = false; departureManuallyCleared = false
        }
        focusManager.clearFocus()
        keyboard?.hide()
        fieldPendingPlace?.let(::rememberPlace)
        fieldPendingPlace = null
        fieldSearchTarget = null
        placeLookup = false
        pickOnMap = false
        pendingIndex = -1
        plannerOpen = true
        if (advancedSection == null) calculateRevision++
    }
    fun useSearchedPlace(place:PlaceResult,arrival:Boolean=false,manual:Boolean=false) {
        if(!screenOwner.get() || vm.routePlannerPrivateDraft.current!==privateDraft || !mapState.admits(place))return
        mapState.clear()
        fieldPendingPlace=place
        searchingVenue=false
        searchingStop=if(arrival) stops.size else null
        editingStopId=null
        if(arrival) shape=if(stops.isEmpty()) "POINT_TO_POINT" else "ORDERED"
        pendingIndex=state.places.indexOf(place)
        suggestions=false
        placeLookup=false
        if(!manual && com.programmesport.experience.outdoor.PlaceAdmission.providerPointConfirmable(place)) {
            choose(place.point,place.label)
        } else {
            // A city/extent can frame the map, but only a deliberate map point can
            // become a precise departure or stage through the existing confirmation.
            pickOnMap=true
            plannerOpen=false
        }
    }
    fun closePlaceSearch() {
        searchOpen=false;fieldSearchTarget=null;fieldPendingPlace=null
        suggestions=false;placeLookup=false;controller.dismissPlaces(renderedOperation)
        focusManager.clearFocus();keyboard?.hide()
    }
    LaunchedEffect(mapState.pendingCenter,cameraRead.value,mapControls.centerOwner) {
        if(cameraRead.value!=null)mapState.deliver(mapControls)
    }
    // Recette S21+ (D4, GPX partagé) : à la réouverture d'Outdoor, le texte de recherche restauré d'une visite précédente
    // relançait une recherche 600 ms après l'ouverture, et cette recherche remplaçait l'état du contrôleur : la boucle
    // transmise par l'Assistant ou le GPX importé disparaissaient. Seul un texte saisi depuis l'ouverture déclenche une recherche.
    val openedQuery = remember { query }
    var queryTypedSinceOpen by remember { mutableStateOf(false) }
    LaunchedEffect(query) { if (query != openedQuery) queryTypedSinceOpen = true }
    LaunchedEffect(query,suggestions,searchAround,searchingStop,searchingVenue,queryTypedSinceOpen) {
        if(queryTypedSinceOpen && suggestions && query.trim().length in 3..200) {
            val typed = query
            kotlinx.coroutines.delay(600)
            if (!suggestions || query != typed || vm.routePlannerPrivateDraft.pendingAssistantRequest != null) return@LaunchedEffect
            pendingIndex = -1
            placeLookup = true
            controller.search(query,searchingVenue,if(searchAround && !originFromGps)origin else null,autocomplete=true)
        }
    }
    val placePhase = when {
        placeLookup && state.loading && state.progress?.startsWith("Recherche") == true ->
            com.programmesport.experience.outdoor.PlanningPhase.READING
        placeLookup && !state.loading && state.error != null ->
            com.programmesport.experience.outdoor.PlanningPhase.FAILED
        else -> com.programmesport.experience.outdoor.PlanningPhase.READY
    }
    val importer =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importGpx(uri, TravelMode.valueOf(travel))
        }
    // GPX partagé (« Partager » d'Android) : même chemin que le bouton d'import, après les remises à zéro de l'ouverture.
    val sharedGpx by vm.pendingSharedGpx.collectAsState()
    LaunchedEffect(sharedGpx) {
        val uri = sharedGpx ?: return@LaunchedEffect
        // Plus de délai : la recherche restaurée qui effaçait l'import à l'ouverture ne part plus (voir plus haut).
        if (vm.pendingSharedGpx.value != uri) return@LaunchedEffect
        vm.pendingSharedGpx.value = null
        vm.importGpx(uri, TravelMode.valueOf(travel))
    }
    val longImporter =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNullOrEmpty()) vm.message.value = "Import annulé : aucune partie lue. Rien n’est assemblé."
            else vm.importLongParts(uris, TravelMode.valueOf(travel))
        }
    val routeExport=rememberOutdoorGpxDocumentPicker<OutdoorPlannedGpxSource>(
        epoch={vm.dataEpoch.value},
        sourceCurrent={source -> !vm.busy.value && screenOwner.get() && vm.routePlannerPrivateDraft.current===privateDraft &&
            controller.isCurrent(source.operation) && controller.state.value.selected===source.route},
        prepare={source -> plannedOutdoorGpxFiles(source.route)},
        description="Exporter les coordonnées du parcours GPX",onNotice={vm.message.value=it})
    val startExport:(RunningRoute)->Unit={route -> routeExport.start(OutdoorPlannedGpxSource(route,renderedOperation))}
    val coverage = offline.coverage2027()
    val profileCalc = computed(state.selected) { state.selected?.let(com.programmesport.experience.outdoor.OutdoorScenes::profile) }
    // A retained route is not made partial by legs belonging to the replacement request.
    val selectedSegments = state.segments.takeUnless { state.selected?.let { state.kind(it) == RouteProposalKind.RETAINED } == true }.orEmpty()
    val outdoorInputs = remember(state.selected, selectedSegments, state.loading, coverage, trackingRoute, progress, visiblePosition) {
        com.programmesport.experience.outdoor.OutdoorInputs(state.selected, selectedSegments,
            computing = state.loading, offline = coverage, location = visiblePosition, tracking = trackingRoute, progress = progress)
    }
    val effortReading = computed(state.selected,paceText,walkPace,bikeSpeed) { state.selected?.let { route ->
        val pace=runCatching { PaceInput.parseMinutes(if(route.travel==TravelMode.WALK) walkPace else paceText,route.travel) }.getOrNull()
        AtlasEffortBinding.profile(route) to AtlasEffortBinding.activity(route,pace,decimal(bikeSpeed))
    } }
    val outdoorReadings = computed(state.selected, profileCalc.value) {
        val r = state.selected
        val p = profileCalc.value
        if (r == null || p == null) null else com.programmesport.experience.outdoor.OutdoorRelief.scene(p) to
            com.programmesport.experience.outdoor.OutdoorConfidence.scene(r, p.totalM)
    }
    // Opaque navigation IDs only, never trace coordinates or a pending GPS/recording command.
    LaunchedEffect(consultedTraceId) {
        val changed=consultedTraceId!=lastConsultedArgument
        if(changed) {consultedTraceIdLocal=consultedTraceId;lastConsultedArgument=consultedTraceId}
        if(consultedTraceId!=null) {
            markPrivateViewport()
            if(changed || !showingOuting) {showingOuting=false;plannerOpen=false}
        }
    }
    val liveTraceId = OutdoorOutingNavigation.measuredId(recordingState.metadata?.id,recordingActiveNow,
        recordingState.phase==OutdoorRecordingPhase.FINISHED,outingVisible && shownOutingRecordingId==recordingState.metadata?.id)
    val shownTraceId = consultedTraceIdLocal ?: liveTraceId
    val measuredReading=rememberOutdoorMeasuredTrace(recordingRuntime,shownTraceId,recordingState)
    val openMeasured: (String) -> Unit = open@{ id ->
        if(!screenOwner.get() || vm.routePlannerPrivateDraft.current!==privateDraft)return@open
        markPrivateViewport()
        mapState.measuredFraming.consult(id)
        consultedTraceIdLocal = id
        showingOuting=false;plannerOpen=false
        onConsultTrace(id)
    }
    // Une lecture précédente ne doit jamais être présentée comme la nouvelle trace pendant l’IO.
    val visibleMeasuredReading = measuredReading?.takeIf { it.outingId == shownTraceId }
    val atlasKey=Pair(Triple(state.selected,shownTraceId,recordingState),atlasPublication)
    val atlasTerrain by produceState<Pair<Any,com.programmesport.experience.outdoor.AtlasReading>?>(null,atlasKey) {
        val route=atlasKey.first.first ?: return@produceState
        val publication=atlasKey.second?.takeIf { route.id in it.routes.map { it.id } }
        value=try {
            val traces=recordingRuntime.atlasTraces(route.id,atlasKey.first.second)
            withContext(Dispatchers.Default) {atlasKey to AtlasJourneyBinding.read(route,traces.first,traces.second,System.currentTimeMillis(),publication,true)}
        } catch(cancel:kotlinx.coroutines.CancellationException) {throw cancel}
        catch(error:Exception) {
            atlasKey to com.programmesport.experience.outdoor.AtlasReading(route.name,route.distanceM,
                com.programmesport.experience.outdoor.FollowVerdict.INSUFFICIENT,0.0,0.0,null,emptyList(),
                listOf("Analyse du parcours indisponible. Distance annoncée par l’itinéraire."),null)
        }
    }
    val terrain=atlasTerrain?.takeIf {it.first==atlasKey}?.second

    // Recherche d'une commune : son contour officiel et un repère sur le village (chef-lieu), pas dans la vallée.
    val searchedCommune by produceState<CommuneOutline?>(null, focusedSearchPlace) {
        value = null
        // Recherche complète (« municipality ») ou rapide (catégorie IGN « commune ») : les deux désignent une commune.
        val place = focusedSearchPlace?.takeIf { it.ignType == "municipality" || "commune" in it.categories } ?: return@produceState
        value = try { withContext(Dispatchers.IO) { vm.communeOutlines.read(place.point) } }
            catch (c: CancellationException) { throw c } catch (e: Exception) { null }
    }
    // La commune trouvée se voit en entier : le cadrage suit son contour, pas un point.
    LaunchedEffect(searchedCommune) {
        val b = searchedCommune?.bounds ?: return@LaunchedEffect
        val lonSpan = (b.east - b.west).coerceAtLeast(1e-4)
        val latSpan = ((b.north - b.south) / kotlin.math.cos(Math.toRadians((b.north + b.south) / 2))).coerceAtLeast(1e-4)
        val zoom = kotlin.math.log2(360.0 * 1.56 / (maxOf(lonSpan, latSpan * 1.6) * 1.3)).coerceIn(9.0, 15.5)
        mapControls.nextCenterZoom = zoom
        mapControls.centerOn(GeoPoint((b.north + b.south) / 2, (b.east + b.west) / 2))
    }
    // Lieux ouverts depuis l'Assistant (trouver_lieux) : la carte cadre le plus proche, la liste permet d'en choisir un.
    LaunchedEffect(state.operation) {
        val places = state.places
        if (state.operation?.kind != RouteOperation.Kind.IMPORT || places.isEmpty() || state.routes.isNotEmpty()) return@LaunchedEffect
        mapControls.nextCenterZoom = if (places.size == 1) 15.0 else 13.0
        mapControls.centerOn(places.first().point)
    }
    val retainedMap = rememberRetainedOutdoorMap { mapModifier, compact, cameraPadding ->
        val cameraAccess=cameraRead.value
        val displayedSearchPlace=focusedSearchPlace
        when {
            cameraRead.error!=null -> Column(mapModifier.padding(16.dp)) {
                Text(requireNotNull(cameraRead.error))
                TextButton({cameraReadRequest++}) {Text("Réessayer")}
            }
            cameraAccess==null -> Box(mapModifier,contentAlignment=Alignment.Center) {
                Text("Lecture de la dernière vue…",Modifier.testTag("outdoor-camera-loading"))
            }
            else -> key(cameraAccess) { NativeRouteMap(
                    state.selected?.takeIf { it.imported }?.origin ?: origin,
                    state.selected,
                    if (special) venue else null,
                    outdoorOnlineAllowed(online,retainedPrivateViewport,liveTilesConsent),
                    if (pickOnMap && !outingVisible)
                        { point ->
                            val pending = fieldPendingPlace
                            choose(
                                point,
                                pending?.label ?: if (searchingStop!=null) "Étape choisie sur la carte" else if (searchingVenue) "Terrain choisi sur la carte"
                                else "Départ choisi sur la carte",
                            )
                        }
                    else null,
                    pickTarget = when {
                        editingStopId != null -> "waypoint:$editingStopId"
                        searchingStop != null -> "insert:$searchingStop:${stops.joinToString { it.id }}"
                        searchingVenue -> "venue"
                        else -> "departure"
                    },
                    editableWaypoints = if (!special && !outingVisible) stops else emptyList(),
                    onMoveWaypoint = if (!special && !outingVisible && !pickOnMap) { id, point ->
                        stops.firstOrNull { it.id == id }?.let { stop ->
                            commitStops(RouteWaypointEdits.replace(stops, id, stop.label, point))
                        }
                    } else null,
                    onLongPress = if (!outingVisible && !pickOnMap) { point -> longPressPoint = point } else null,
                    alternatives = state.routes,
                    offlineManifest = offline.manifest?.takeUnless { offline.outdated },
                    offlineView = offline.viewport,
                    onOfflineViewport = offlineController::viewport,
                    inspectedPoint = inspectedRoutePoint,
                    onInspectPoint = { inspectedRoutePoint=it },
                    communeOutlineJson = searchedCommune?.lineJson(),
                    ghostPoint = ghostReading?.ghostPoint,
                    searchPlacePoint = searchedCommune?.chefLieu ?: displayedSearchPlace?.point,
                    searchPlaceLabelFr = displayedSearchPlace?.label.orEmpty(),
                    onSearchPlaceTap = {displayedSearchPlace?.let(mapState::reopen)},
                    onMapInteraction = { mapState.interact() },
                    location=visiblePosition,locationEnabled=location.requested || recordingState.phase==OutdoorRecordingPhase.RECORDING,diagnosticsEnabled=snapshot.settings.developerDiagnosticsEnabled,privateViewport=retainedPrivateViewport,modifier=mapModifier,compact=compact,
                    // The foreground recording owns this fix; the stopped consultation
                    // controller cannot supply acquisition timings for another provider session.
                    acquisitionProbe=if(recordingOwnsPosition)null else location.acquisitionProbe,regionalMaps=vm.regionalMaps,
                    demModules=vm.demModules,
                    onAllowLiveTiles={ online = true },
                    liveTilesConsentNeeded=online && retainedPrivateViewport && !liveTilesConsent,
                    onConsentLiveTiles={ liveTilesConsent = true },
                    onDownloadRegion={ bounds ->
                        vm.regionalDownload.prepare(bounds.west, bounds.south, bounds.east, bounds.north)
                        regionalDownloadOpen = true; mapControls.options = true
                    },
                    onLocalCoverageChanged={ backgroundCovered = it },
                    networkAvailable=mapNetworkAvailable,
                    contentPadding = cameraPadding,
                    bare = !outingVisible,
                    controls = mapControls,
                    measured = visibleMeasuredReading?.segments.orEmpty(),
                    measuredAnchors = visibleMeasuredReading?.anchors.orEmpty(),
                    frameMeasured = consultedTraceIdLocal != null,
                    measuredFrameSourceId=consultedTraceIdLocal,
                    measuredFramingMemory=mapState.measuredFraming,
                    optionsExtra = {
                        recordingBadge?.let { badge -> OutdoorNotice2027(badge.noticeFr, badge.openFr, onAction = { openOuting() }) }
                        if(recordingState.phase==OutdoorRecordingPhase.RECORDING) Text("Position de l’enregistrement actif · commandes dans Enregistrement de la sortie.")
                        else OutdoorLocationControls(location.state,location.requested,
                            onActivate={markPrivateViewport();location.activate()},
                            onStop={trackingRoute=false;showingOuting=false;location.stop()},
                            onRetry=location.retry,progress=progress,
                            onOpenAppSettings=location.openAppSettings,onOpenLocationSettings=location.openLocationSettings,
                            settingsError=location.settingsError,compact=true)
                        if (regionalDownloadOpen) RegionalDownloadPanel(regionalState.plan, regionalState.busy,
                            regionalState.publishing, mapNetworkAvailable, vm.regionalDownload::startExplicit,
                            vm.regionalDownload::cancel, { regionalDownloadOpen = false })
                        if (regionalDownloadOpen) RegionalDownloadNotice(regionalState.message, regionalState.error)
                        cameraProblem?.let {Text(it)}
                    },
                    // Passe 7 (D4) : une boucle reçue de l'Assistant est toujours cadrée, quelle que soit la vue mémorisée (même d'une
                    // session antérieure, sans identifiant de parcours).
                    restoredCamera = if (vm.routePlannerPrivateDraft.pendingAssistantRequest != null) null
                        else mapState.restoredCamera(cameraAccess.snapshot?.pose, state.selected?.id),
                    onPerspectiveChanged = mapState::requestPerspective,
                    onCameraSettled = {pose -> if(mapState.settled(pose,mapControls.centerOwner,retainedPrivateViewport))vm.outdoorCamera.save(cameraAccess,
                        com.programmesport.experience.outdoor.OutdoorCameraSnapshot(pose,retainedPrivateViewport))},
                ) }
        }
    }
    if (outingVisible) {
        val displayedRecording=recordingState.takeIf {shownOutingRecordingId!=null && shownOutingRecordingId==it.metadata?.id}
        val line=displayedRecording?.let {com.programmesport.experience.outdoor.OutingRecording.line(recordingExperience,System.currentTimeMillis(),java.time.ZoneId.systemDefault())}
        val scene = remember(outdoorInputs, profileCalc.value,recordingState.metadata,line,recordingExperience.measuredM) {
            outdoorRecordedScene(outdoorInputs,profileCalc.value,displayedRecording?.metadata,line,displayedRecording?.let {recordingExperience.measuredM})
        }
        fun sourceCurrent()=screenOwner.get() && vm.routePlannerPrivateDraft.current===privateDraft &&
            if(displayedRecording!=null)presentedOutingTarget?.let {recordingRuntime.matchesCommandTarget(it)}==true
            else recordingRuntime.state.value.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED) && controller.state.value.selected==presentedOutingRoute
        OutdoorOuting2027(scene,
            onStop = { if(sourceCurrent()) {showingOuting=false;trackingRoute=false;plannerOpen=false;location.stop()} },
            onShowRoute = { if(sourceCurrent())showingOuting=false },
            confidence = outdoorReadings.value?.second,
            terrain = terrain,
            recording=line,recordingId=displayedRecording?.metadata?.id,onCommand=outingCommand,
            onDeleteRecording={if(sourceCurrent())displayedRecording?.metadata?.id?.let {id->discardSequence++;discardRecordingRequest=id to discardSequence}},
            ghost=ghostReading,
            hasPlannedRoute=state.selected!=null && (line==null || recordingState.metadata?.routeId==state.selected?.id),
            onRecord={if(sourceCurrent()) {showingOuting=false;plannerOpen=true;outdoorSheet=OutdoorSheet.FULL;startRecordingRequest++}},
            recordingControls = if(displayedRecording!=null) ({
                recordingOpenError?.let { Text(it,Modifier.testTag("recording-command-error"),color=MaterialTheme.colorScheme.error) }
                OutdoorProgramPace2027(plan,recordingRuntime,snapshot.goals,programSessionId)
                OutdoorRecordingPanel(recordingRuntime,state.selected,{markPrivateViewport();location.stop()},onOpenActivity,
                    guidanceVibration=snapshot.settings.guidanceVibration,onGuidanceVibration={ on -> vm.run { vm.repo.updateGuidanceSettings(vibration=on) } },
                    guidanceHost={ guidance, route, kind, fix -> OutdoorGuidanceControls2027(guidance,route,kind,fix,vm,snapshot.settings,recordingState.phase==OutdoorRecordingPhase.PAUSED,
                        onShowMap={if(openOuting()) {trackingRoute=true;markPrivateViewport()}}) },
                    onOpenMeasuredTrace=openMeasured,compactOuting=true,
                    discardRequest=discardRecordingRequest,onDiscardRequestConsumed={discardRecordingRequest=null},
                    canStart={vm.routePlannerPrivateDraft.current===privateDraft && privateDraft.assistantTransferIssue.value==null &&
                        vm.routePlannerPrivateDraft.pendingAssistantRequest==null && controller.state.value.selected==state.selected},
                    deleteScope=vm.viewModelScope,onClose={closeDeletedOuting()})
            }) else null,
            map = { m ->
                val guidance = recordingRuntime.guidance
                if (guidance != null && recordingState.metadata?.routeId == state.selected?.id)
                    OutdoorGuidanceMap2027(guidance, snapshot.settings, recordingState.phase==OutdoorRecordingPhase.PAUSED,
                        { prefs -> vm.run { vm.repo.updateGuidanceSettings(prefs.voice,prefs.vibration,prefs.turns,prefs.waypoints) } }, m,
                        map={ retainedMap(it,true,PaddingValues(0.dp)) })
                else retainedMap(m,true,PaddingValues(0.dp))
            })
    } else {
        LaunchedEffect(pickOnMap) { if (pickOnMap) plannerOpen=false }
        androidx.activity.compose.BackHandler(searchOpen || plannerOpen && openSavedRouteId == null ||
            focusedSearchPlace != null && searchPlaceNoticeVisible && !pickOnMap) {
            when {
                searchOpen -> closePlaceSearch()
                !plannerOpen && searchPlaceNoticeVisible -> searchPlaceNoticeVisible=false
                outdoorSheet == OutdoorSheet.FULL -> outdoorSheet=OutdoorSheet.HALF
                outdoorSheet == OutdoorSheet.HALF -> outdoorSheet=OutdoorSheet.PEEK
                else -> plannerOpen=false
            }
        }
        fun calculateRoute() {
            try {
                require(privateDraft.assistantTransferIssue.value==null) { "Choisis à nouveau le départ : la proposition Assistant a expiré." }
                val start = requireNotNull(origin) { "Choisis le départ avant le calcul" }
                val inputPace = if (travel == "WALK") walkPace else paceText
                val pace =
                    if (travel == "BIKE" || inputPace.isBlank()) null
                    else PaceInput.parseMinutes(inputPace, TravelMode.valueOf(travel))
                val chosenVenue =
                    if (special)
                        requireNotNull(venue) { "Choisis aussi le terrain d’entraînement" }
                    else null
                val request =
                    RouteRequest(
                        start,
                        RunMode.valueOf(mode),
                        distanceM =
                            if (!special && shape=="GENERATED_LOOP" && doseMode == "distance")
                                requireNotNull(decimal(kilometres)) {
                                    "Renseigne une distance en kilomètres"
                                } * 1000
                            else null,
                        durationSeconds =
                            if (!special && shape=="GENERATED_LOOP" && doseMode == "time")
                                (requireNotNull(decimal(minutes)) {
                                        "Renseigne une durée en minutes"
                                    } * 60)
                                    .roundToInt()
                            else null,
                        paceSecondsPerKm = pace,
                        desiredAscentM =
                            ascent
                                .takeIf { it.isNotBlank() }
                                ?.let { requireNotNull(decimal(it)) },
                        venue = chosenVenue,
                        seed = seed,
                        shape=if(special)RouteShape.GENERATED_LOOP else RouteShape.valueOf(shape),
                        waypoints=if(special)emptyList() else stops,
                        travel = TravelMode.valueOf(travel),
                        speedKmh =
                            if (travel == "BIKE" && bikeSpeed.isNotBlank())
                                requireNotNull(decimal(bikeSpeed)) {
                                    "Vitesse en km/h invalide"
                                }
                            else null,
                    )
                RouteMath.pace(request)
                if (!special) {
                    if(request.shape==RouteShape.GENERATED_LOOP)RouteMath.target(request) else RouteItinerary.points(request)
                }
                localError = null
                placeLookup = false
                if(special) controller.calculate(request) else controller.inquire(AtlasChoice.Intention(
                    discipline=when(request.travel) {
                        TravelMode.WALK->AtlasChoice.Discipline.WALK
                        TravelMode.BIKE->AtlasChoice.Discipline.BIKE
                        TravelMode.RUN->when(request.mode) {RunMode.TRAIL->AtlasChoice.Discipline.TRAIL;RunMode.HILLS->AtlasChoice.Discipline.HILLS;else->AtlasChoice.Discipline.ROAD_RUN}
                    },origin=request.origin,shape=request.shape,waypoints=request.waypoints,
                    distanceM=request.distanceM,durationSeconds=request.durationSeconds,
                    desiredAscentM=request.desiredAscentM,enteredPaceSecondsPerKm=request.paceSecondsPerKm,
                    enteredSpeedKmh=request.speedKmh,seed=request.seed))
                seed++
            } catch (e: Exception) {
                localError =
                    e.message?.takeIf {
                        !it.startsWith("Failed requirement") &&
                            !it.startsWith("For input string") &&
                            !it.startsWith("Required value")
                    } ?: "Vérifie les nombres ; l’allure se renseigne en minutes par km."
            }
        }
        LaunchedEffect(calculateRevision) {
            if (vm.routePlannerPrivateDraft.pendingAssistantRequest==null && calculateRevision > 0 && advancedSection == null && origin != null && stops.isNotEmpty()) calculateRoute()
        }
        fun beginFieldSearch(target: String, text: String) {
            controller.dismissPlaces()
            fieldSearchTarget = target
            fieldPendingPlace = null
            searchingVenue = false
            searchingStop = when {
                target == "departure" -> null
                target == "arrival" -> stops.lastIndex.takeIf { it >= 0 } ?: 0
                else -> stops.size.coerceAtLeast(1) - 1
            }
            editingStopId = if (target == "arrival") stops.lastOrNull()?.id else null
            query = text
            pendingIndex = -1
            placeLookup = true
            suggestions = true
            searchOpen = true
        }
        fun clearDraft(target: String) {
            controller.invalidate()
            fieldPendingPlace = null; fieldSearchTarget = null; pendingIndex = -1
            placeLookup = false; suggestions = false; query = ""
            if (target != "arrival") { vm.routePlannerPrivateDraft.confirmManualDeparture(privateDraft);lat = ""; lon = ""; startLabel = ""; originFromGps = false; departureManuallyCleared = true }
            if (target != "departure") stopsJson = "[]"
            searchingStop = null; editingStopId = null; undoStopsJson = null
        }
        fun requestClear(target: String) {
            if(!draftCurrent())return
            val expected = state.selected
            val selectedId = expected?.id
            if (selectedId == null) clearDraft(target)
            else uiScope.launch {
                val stored = withContext(Dispatchers.IO) { vm.repo.route(selectedId) }
                if (!draftCurrent() || controller.state.value.selected != expected) return@launch
                if (stored == null) clearDraft(target)
                else { savedRouteToDelete = selectedId; clearExpectedRoute = expected; clearTarget = target }
            }
        }
        @Composable fun RecordingControls(details: Boolean) {
                OutdoorProgramPace2027(plan,recordingRuntime,snapshot.goals,programSessionId)
                OutdoorRecordingPanel((androidx.compose.ui.platform.LocalContext.current.applicationContext as SportApplication).outdoorRecording, state.selected,
                    onPrivateLocation={markPrivateViewport();location.stop()},onOpenActivity=onOpenActivity,
                    guidanceVibration=snapshot.settings.guidanceVibration,onGuidanceVibration={ on -> vm.run { vm.repo.updateGuidanceSettings(vibration=on) } },
                    guidanceHost={ guidance, route, kind, fix -> OutdoorGuidanceControls2027(guidance,route,kind,fix,vm,snapshot.settings,recordingState.phase==OutdoorRecordingPhase.PAUSED,
                        onShowMap={if(openOuting()) {trackingRoute=true;markPrivateViewport()}}) },
                    onOpenMeasuredTrace=openMeasured,
                    following=trackingRoute,showEntry=false,showDetails=details,
                    startRequest=startRecordingRequest,onStartRequestConsumed={startRecordingRequest=0L},canStart={vm.routePlannerPrivateDraft.current===privateDraft && privateDraft.assistantTransferIssue.value==null &&
                        vm.routePlannerPrivateDraft.pendingAssistantRequest==null && controller.state.value.selected==state.selected},
                    deleteScope=vm.viewModelScope,onClose={closeDeletedOuting()},
                    onRecordStarted={ target ->
                        val started=recordingRuntime.state.value
                        if(recordingRuntime.matchesCommandTarget(target) && openOuting(target))
                            trackingRoute=started.metadata?.routeId?.let {it==presentedOutingRoute?.id}==true
                    },
                    onReturnToOuting={recordingRuntime.commandTarget(recordingRuntime.state.value.metadata?.id)?.let {openOuting(it)}},
                    onFollowOnly={
                        if(openOuting(preview=true)) {
                            markPrivateViewport()
                            if(!location.requested)location.activate()
                        }
                    })
        }
        @OptIn(ExperimentalMaterial3Api::class)
        @Composable fun NoveltyChoice() {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().testTag("route-novelty")) {
                    SegmentedButton(!discover, { setDiscover(false) }, SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("route-novelty-classics")) { Text("Mes classiques") }
                    SegmentedButton(discover, { setDiscover(true) }, SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("route-novelty-discover")) { Text("Découvrir") }
                }
                Text(if (discover) "Les boucles générées favorisent les rues que tu n'as jamais parcourues, d'après tes traces enregistrées sur cet appareil."
                    else "Les boucles générées restent celles qui collent le mieux à la distance demandée.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("route-novelty-hint"))
            }
        }
        @Composable fun SimplePlannerBody() {
            RecordingControls(false)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recordingOpenError?.let { Text(it, Modifier.testTag("recording-open-error"), color = MaterialTheme.colorScheme.error) }
                RouteEndpointField("Départ", startLabel.ifBlank { if (origin != null) "Départ mémorisé" else "" }, { beginFieldSearch("departure", it) }, { requestClear("departure") })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(reverse@{
                        if(!draftCurrent() || !currentStopsMatch())return@reverse
                        val last = stops.lastOrNull()
                        if (origin != null && last != null) {
                            val reversed = stops.dropLast(1).reversed() + RouteWaypoint(originWaypointId, startLabel.ifBlank { "Départ initial" }, origin)
                            if(originFromGps)retainGpsWaypoint(originWaypointId,origin)
                            originFromGps=wasGpsWaypoint(last.id,last.point)
                            lat = last.point.lat.toString(); lon = last.point.lon.toString(); startLabel = last.label; originWaypointId = last.id
                            stopsJson = Codec.json.encodeToString(reversed); invalidate(); calculateRevision++
                        }
                    }, enabled = origin != null && stops.isNotEmpty(), modifier = Modifier.semantics { contentDescription = "Inverser départ et arrivée" }.testTag("route-reverse")) { Text("⇅") }
                }
                RouteEndpointField("Arrivée", stops.lastOrNull()?.label.orEmpty(), { beginFieldSearch("arrival", it) }, { requestClear("arrival") })
                SimpleRouteStages(stops.dropLast(1), { changed ->
                    commitStops(RouteWaypointEdits.change(stops, changed + listOfNotNull(stops.lastOrNull())) )
                }, { id ->
                    val at = stops.indexOfFirst { it.id == id }
                    if (at >= 0) { beginFieldSearch("stage", stops[at].label); searchingStop = at; editingStopId = id }
                })
                TextButton({ beginFieldSearch("stage", "") }) { Text("+ Ajouter une étape") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    linkedMapOf("WALK" to "À pied", "RUN" to "Course", "BIKE" to "Vélo").forEach { (id, title) ->
                        FilterChip(travel == id, { travel = id; if (special) mode = "EASY"; invalidate(); calculateRevision++ },
                            label = { Text(title) }, modifier = Modifier.weight(1f).testTag("travel-$id"))
                    }
                }
                // La nouveauté ne concerne que les boucles générées (sans arrivée) : avec une arrivée ou des étapes elle est sans effet,
                // donc elle n'est pas affichée. Ajoutée dans tous les cas, elle allongeait le corps, l'en-tête (« Plus d’options »)
                // sortait de l'écran au défilement et « Circuit ou aller-retour » devenait inatteignable (relecture Claude 20/11).
                if (stops.isEmpty()) NoveltyChoice()
                fieldPendingPlace?.let { place ->
                    PlaceConfirmation(place, { choose(it.point, it.label) }, { pickOnMap = true; searchOpen = false }, { fieldPendingPlace = null; fieldSearchTarget = null; searchingStop = null; editingStopId = null; pendingIndex = -1; controller.dismissPlaces() })
                }
                state.selected?.let { route ->
                    when (state.kind(route)) {
                        RouteProposalKind.PARTIAL -> Text("Tracé partiel · itinéraire incomplet", Modifier.testTag("route-simple-state"), color = MaterialTheme.colorScheme.error)
                        RouteProposalKind.RETAINED -> Text("Tracé précédent", Modifier.testTag("route-simple-state"))
                        else -> {}
                    }
                    val duration = route.durationEstimateSeconds?.let { "${SessionReducer.minutesLabel(it)} estimées" } ?: "Durée inconnue"
                    val climb = route.ascentM?.let { "+${number(it)} m" } ?: "D+ inconnu"
                    Text("${number(route.distanceM / 1000)} km · $duration · $climb", Modifier.testTag("route-simple-result"),
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    state.noveltyReadings[route.id]?.let {
                        Text(RouteNoveltyHistory.label(it), Modifier.testTag("route-novelty-share"), style = MaterialTheme.typography.bodySmall)
                    }
                }
                RouteSearchStatus(state, {controller.cancel(renderedOperation)}, {controller.retry(renderedOperation)})
                localError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        @Composable fun CalculationDetails() {
                Text("Recherche et calcul en ligne : l’adresse recherchée et les points du trajet sont envoyés à l’IGN à pied en France, à BRouter à vélo et à pied hors de France (OpenStreetMap). Le relief hors de France, ou en repli d’un trou IGN, interroge Copernicus GLO-30 sur AWS, puis les tuiles terrain AWS si la tuile manque. La recherche de lieux utiles, seulement si tu la lances, interroge Overpass (OpenStreetMap). Le fond choisi est fourni par l’IGN ou OpenStreetMap. Aucune donnée d’entraînement, note, photo ou trace enregistrée n’est envoyée.")
                Text("Le GPX contient un tracé, pas le fond de carte. Import et consultation des traces fonctionnent hors ligne.")
                Text("Une boucle automatique essaie cinq orientations ; un parcours par étapes respecte leur ordre. Les tracés distincts s’ajoutent aux propositions jusqu’à un changement de paramètres. Enregistre ceux à garder après fermeture.")
                Text("Le parcours coché est celui de la carte et de la sortie. Un parcours partiel n’est pas un itinéraire complet. Une recherche ou une analyse n’enregistre pas automatiquement de parcours.")
                effortReading.value?.let { (effort, activityEffort) ->
                    Text(activityEffort.duration.formulaFr)
                    Text(activityEffort.relativeCostM.formulaFr)
                    (effort.notes + activityEffort.notes).distinct().forEach { Text(it) }
                }
                atlasPublication?.experience?.let { reading ->
                    (reading.provenance + reading.estimates + reading.limits).distinct().forEach { Text(it) }
                }
                RouteOfflineCapabilities()
        }
        @Composable fun OverflowBody() {
            TextButton({ advancedSection = null }) { Text("Revenir à l’itinéraire") }
            when (advancedSection) {
                "Comment c’est calculé" -> CalculationDetails()
                "Restaurer une trace GPS" -> RecordingControls(true)
                "Importer un parcours" -> {
                    Secondary("Importer un fichier GPX") { importer.launch(arrayOf("application/gpx+xml", "application/xml", "*/*")) }
                    Secondary("Importer les parties d’un GPX long") { longImporter.launch(arrayOf("application/gpx+xml", "application/xml", "*/*")) }
                    Text("Parcours en plusieurs fichiers : sélectionne toutes ses parties d’un coup. S’il en manque une, le parcours restera incomplet.")
                }
                "Préparer la carte sans réseau" -> {
                    OutlinedButton({ mapControls.prepareDownload() }, enabled = mapControls.downloadAvailable && mapNetworkAvailable && !regionalState.busy,
                        modifier = Modifier.fillMaxWidth().testTag("regional-download-prepare-route")) { Text("Préparer la carte de la zone affichée") }
                    RegionalMapPreparation(state.selected?.origin ?: origin,
                        regionalState.regions.any { it.presence == com.programmesport.regional.RegionalMapStore.Presence.READY &&
                            (state.selected?.origin ?: origin)?.let { point -> it.card?.covers(point) } == true },
                        mapNetworkAvailable, { regionalImport.launch(arrayOf("*/*")) })
                    OfflineMapPanel(offline, offlineController) { route ->
                        restoreOriginProvenance(route.origin)
                        lat = route.origin.lat.toString(); lon = route.origin.lon.toString()
                        shape = route.shape.name; stopsJson = Codec.json.encodeToString(route.waypoints)
                        mode = route.mode.name; travel = route.travel.name; startLabel = "Départ du parcours enregistré"
                        controller.showSaved(route)
                    }
                }
            }
        }
        @Composable fun PlannerBody() {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.pageGap)) {
                recordingOpenError?.let { Text(it, Modifier.testTag("recording-open-error"), color = MaterialTheme.colorScheme.error) }
                OutlinedButton({ universeOpen = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("outdoor-universe-open")) { Text("Expéditions et carnet") }
                RecordingControls(true)
                visibleMeasuredReading?.takeIf { consultedTraceIdLocal != null }?.let { reading ->
                    Text(reading.noticeFr, Modifier.testTag("measured-trace-notice"))
                    if (reading.status == MeasuredTrace.Status.DRAWN && state.selected != null)
                        Text("Tracé prévu", Modifier.testTag("planned-route-legend"))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    travelModes.forEach { (key, label) ->
                        FilterChip(
                            travel == key,
                            {
                                travel = key
                                if (key != "RUN" && special) {
                                    mode = "EASY"
                                    searchingVenue = false
                                    pickOnMap = false
                                }
                                invalidate()
                            },
                            label = { Text(label) },
                            modifier =
                                Modifier.weight(1f).heightIn(min = 48.dp).testTag("travel-$key"),
                        )
                    }
                }
                NoveltyChoice()
                val modeReading = com.programmesport.outing.OutdoorUse.modes().let { modes ->
                    modes.firstOrNull { it.travel.name == travel && it.mode.name == mode }
                        ?: modes.firstOrNull { it.travel.name == travel }
                }
                modeReading?.let { Text(it.durationFr, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("outdoor-g49-mode-reading")) }
                Secondary("Importer un fichier GPX") {
                    importer.launch(
                        arrayOf(
                            "application/gpx+xml",
                            "application/xml",
                            "text/xml",
                            "application/octet-stream",
                            "*/*",
                        )
                    )
                }
                Secondary("Importer les parties d’un GPX long") {
                    longImporter.launch(
                        arrayOf(
                            "application/gpx+xml",
                            "application/xml",
                            "text/xml",
                            "application/octet-stream",
                            "*/*",
                        )
                    )
                }
                Text(
                    "Parcours en plusieurs fichiers : sélectionne toutes ses parties d’un coup. S’il en manque une, le parcours restera incomplet.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        {
                            searchingVenue = false
                            searchingStop = null
                            editingStopId = null
                            pickOnMap = true
                        },
                        Modifier.weight(1f),
                    ) {
                        Text("Placer le départ")
                    }

                }
                if (pickOnMap)
                    Text(
                        "Touche la carte pour placer ${if(searchingStop!=null) "l’étape" else if(searchingVenue) "le terrain" else "le départ"}. Fais glisser pour déplacer ; pince à deux doigts ou utilise + et − pour zoomer."
                    )
                Text(
                    if (origin == null) "Aucun départ retenu"
                    else "Départ retenu · ${startLabel.ifBlank { "coordonnées saisies" }}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("retained-departure"),
                )
            OfflineZones2027(
                com.programmesport.experience.outdoor.OutdoorPlanning.zones(
                    when {
                        offline.busy && offline.estimate == null && offline.progress == null ->
                            com.programmesport.experience.outdoor.PlanningPhase.READING
                        offline.error != null && offline.estimate == null && offline.summaries.isEmpty() && offline.manifest == null ->
                            com.programmesport.experience.outdoor.PlanningPhase.FAILED
                        else -> com.programmesport.experience.outdoor.PlanningPhase.READY
                    },
                    com.programmesport.experience.outdoor.OutdoorPlanningBinding.zones(
                        offline.summaries, offline.route?.id, offline.outdated, offline.error != null,
                    ),
                ),
                onOpen = { id ->
                    offlineController.openSaved(id) { route ->
                        restoreOriginProvenance(route.origin)
                        lat=route.origin.lat.toString();lon=route.origin.lon.toString()
                        shape=route.shape.name;stopsJson=Codec.json.encodeToString(route.waypoints)
                        mode=route.mode.name;travel=route.travel.name;startLabel="Départ du parcours enregistré"
                        controller.showSaved(route)
                    }
                },
                onRetry = { offlineController.refresh() },
            )
            OfflineMapPanel(offline,offlineController) { route->
                restoreOriginProvenance(route.origin)
                lat=route.origin.lat.toString();lon=route.origin.lon.toString()
                shape=route.shape.name;stopsJson=Codec.json.encodeToString(route.waypoints)
                mode=route.mode.name;travel=route.travel.name;startLabel="Départ du parcours enregistré"
                controller.showSaved(route)
            }
            Text(when {
                state.loading && state.requestActive -> "Nouveau tracé en cours de calcul."
                state.currentRouteIds.isNotEmpty() -> "Nouveau parcours complet disponible."
                state.segments.any { it.route != null } -> "Proposition partielle disponible."
                state.routes.any { RouteMath.valid(it) } -> "Pas de nouveau parcours complet. Tes tracés restent disponibles."
                else -> "Choisis un départ et des étapes pour tracer ton parcours."
            }, Modifier.testTag("route-request-status"))
            state.selected?.let { route -> Text(when (state.kind(route)) {
                RouteProposalKind.RETAINED -> "Tracé précédent sélectionné : ${route.name}."
                RouteProposalKind.PARTIAL -> "Parcours partiel sélectionné : ${route.name}."
                RouteProposalKind.CURRENT -> "Nouveau parcours complet sélectionné : ${route.name}."
                RouteProposalKind.STORED -> "Parcours sélectionné : ${route.name}."
            }, Modifier.testTag("route-selection-identity")) }
            if (state.routes.isNotEmpty())
                Panel(
                    if (state.routes.any { it.imported }) "Traces du fichier GPX"
                    else "Parcours proposés"
                ) {
                    state.routes.forEach { r ->
                        val publication=atlasPublication
                        val inSearch=publication?.routes?.any { it.id==r.id }==true
                        val retained=publication!=null && publication.finished && publication.phase==AtlasRun.Phase.PUBLISHED && publication.selectedId==r.id
                        val onMap=state.selected?.id==r.id
                        val kind = state.kind(r)
                        val qualifier = when (kind) {
                            RouteProposalKind.RETAINED -> "ancien tracé conservé · "
                            RouteProposalKind.PARTIAL -> "tronçon uniquement · "
                            RouteProposalKind.CURRENT -> "nouveau parcours complet · "
                            RouteProposalKind.STORED -> "parcours conservé · "
                        }
                        val mark=when {
                            onMap && retained -> "✓ retenu · "
                            retained -> "retenu · "
                            onMap && inSearch -> "✓ aperçu · "
                            onMap -> "✓ "
                            inSearch -> "disponible · "
                            else -> ""
                        }
                        OutlinedButton(
                            { controller.select(r,renderedOperation) },
                            Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text("$mark$qualifier${r.name} · ${number(r.distanceM/1000)} km")
                        }
                        state.noveltyReadings[r.id]?.let {
                            Text(RouteNoveltyHistory.label(it), Modifier.testTag("route-novelty-share-${r.id}"), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        when {
                            atlasPublication?.selectedId!=null && atlasPublication?.finished==true && atlasPublication?.phase==AtlasRun.Phase.PUBLISHED ->
                                "« retenu » est le choix de l'analyse. Le coche est le parcours de la carte et de la sortie."
                            atlasPublication!=null ->
                                "Choisis le parcours à utiliser pour ta sortie. Les parcours partiels sont indiqués."
                            else -> "Touche un parcours pour l'afficher sur la carte et le prendre au départ."
                        },
                        style=MaterialTheme.typography.bodySmall,
                    )
                    Text("${state.routes.size} parcours disponibles")
                    TextButton({ controller.invalidate(renderedOperation) }) {
                        Text("Effacer les propositions")
                    }
                }

            // Outdoor 2027 (OUTDOOR-2027) : le parcours choisi comme objet — faits vrais, tronçons, hors ligne,
            // suivi, profil-instrument dont le curseur est partagé avec la carte (inspectedRoutePoint).
            if (state.selected != null || state.segments.isNotEmpty()) {
                if(shape=="GENERATED_LOOP")Text("4 · Vérifier l’aperçu puis enregistrer",style=MaterialTheme.typography.titleLarge)
                val readings = outdoorReadings
                val outdoorScene = remember(planReading, geographicReading, state.selected, state.segments, state.loading, coverage, trackingRoute, progress, location.state, profileCalc.value) {
                    com.programmesport.experience.outdoor.OutdoorScenes.route(outdoorInputs.copy(planReading = planReading, geographicReading=geographicReading), profileCalc.value)
                }
                val cursor = remember(outdoorScene.profile, inspectedRoutePoint) {
                    outdoorScene.profile?.let { p -> inspectedRoutePoint?.let { com.programmesport.experience.outdoor.OutdoorScenes.nearest(p, it) } }
                }
                atlasPublication?.let { publication ->
                    val ids=publication.routes.map { it.id }
                    val touches=state.routes.any { it.id in ids } || state.selected?.id in ids
                    val explain=publication.phase==AtlasRun.Phase.REFUSED || publication.phase==AtlasRun.Phase.CANCELLED ||
                        publication.phase==AtlasRun.Phase.INCOMPLETE || (publication.routes.isEmpty() && publication.finished)
                    if(touches || state.loading || explain) Panel("Choix Atlas") {
                        val selectedId=state.selected?.id
                        val retained=publication.finished && publication.phase==AtlasRun.Phase.PUBLISHED && publication.selectedId!=null
                        Text(when {
                            retained && publication.selectedId==selectedId -> "Retenu par l'analyse et affiché sur la carte. La sortie utilisera cet itinéraire."
                            retained -> "L'analyse a retenu un autre itinéraire. L'affichage actuel est un aperçu, pas ce choix."
                            selectedId!=null && selectedId in ids -> "Aperçu coché pour la carte. Aucun choix automatique. La sortie utilisera ce parcours sans le déclarer complet."
                            publication.routes.isEmpty() -> "Aucun itinéraire pour l’instant."
                            else -> "Recherche Atlas. Le parcours affiché ne vient pas de cette demande."
                        })
                        when(publication.phase) {
                            AtlasRun.Phase.CANCELLED -> Text("Recherche annulée. Les parcours disponibles restent proposés.")
                            AtlasRun.Phase.INCOMPLETE -> Text("Réponse incomplète. Ce n'est pas un itinéraire complet.")
                            AtlasRun.Phase.REFUSED -> Text("Aucun itinéraire retenu.")
                            AtlasRun.Phase.SUPERSEDED -> Text("Cette demande a été remplacée.")
                            AtlasRun.Phase.SEARCHING -> Text("Recherche en cours. L'aperçu n'est pas un choix.")
                            else -> if(!publication.finished) Text("Recherche non terminée.")
                        }
                        publication.stopFr?.let { Text(it) }
                        publication.report?.linesFr?.forEach { Text(it) }
                        publication.experience?.let { reading ->
                            reading.refusals.distinct().forEach { Text(it) }
                        }
                        Text("Enregistre le parcours que tu souhaites garder.")
                    }
                }
                terrain?.let {TerrainRibbon2027(it)}
                effortReading.value?.let { (effort, activityEffort) ->
                    Panel("Analyse Atlas · ${when(activityEffort.travel) { TravelMode.RUN -> "course"; TravelMode.WALK -> "marche"; TravelMode.BIKE -> "vélo" }}") {
                        activityEffort.duration.value?.let { Text("Durée indicative : ${kotlin.math.round(it / 60).toInt()} min · estimation") }
                        activityEffort.relativeCostM.value?.let { Text("Effort estimé : ${kotlin.math.round(it).toInt()} mètres équivalents") }
                        Text("${effort.segments.size} tronçon(s). Touche le profil pour consulter le tronçon correspondant.")
                        val selectedEffort=cursor?.distanceM?.let { distance -> effort.segments.firstOrNull {distance>=it.fromM && distance<=it.toM} } ?: effort.segments.firstOrNull()
                        listOfNotNull(selectedEffort).forEach { segment ->
                            Text("Tronçon ${segment.index+1} · référence de marche uniquement : " + (segment.effortSeconds?.let { "${kotlin.math.round(it/60).toInt()} min estimées" } ?: "indisponible — ${segment.gapFr.orEmpty()}"))
                        }
                        if(effort.sources.isNotEmpty()) Text("Sources : ${effort.sources.joinToString()}")
                    }
                }
                val relief = readings.value?.first
                val confidence = readings.value?.second
                val tilesRead = com.programmesport.GeoFidelity.tilesRead(
                    verifiedPages = offline.verifiedPages,
                    requiredPages = offline.manifest?.pages?.size ?: 0,
                    outdated = offline.outdated,
                    integrityFailure = offline.integrityFailure,
                )
                val planned = controller.plannedRequest()?.takeIf { state.selected?.travel == it.travel }
                val preparation = remember(outdoorScene, planReading, geographicReading, relief, confidence, profileCalc.value, tilesRead, planned, state.selected) {
                    val scene = com.programmesport.experience.outdoor.OutdoorPreparation.scene(com.programmesport.experience.outdoor.PrepInputs(
                        com.programmesport.experience.outdoor.OutdoorInputs(state.selected, selectedSegments, offline = coverage, planReading=planReading, geographicReading=geographicReading),
                        profileCalc.value, relief, confidence, java.time.Instant.now()))
                    val route = state.selected
                    if (scene == null || route == null) scene
                    else com.programmesport.experience.outdoor.OutdoorReception.present(
                        scene,
                        com.programmesport.GeoFidelity.route(route, planned, tilesRead),
                    )
                }
                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                OutdoorRoute2027(outdoorScene, cursor,
                    onCursor = { inspectedRoutePoint = it.point },
                    onSelectLeg = { index ->controller.selectSegment(index,renderedOperation,renderedSegments.firstOrNull{it.index==index}?.route) },
                    onRevisitSteps = { uiScope.launch { pageScroll.animateScrollTo(planY) } },
                    onSave = usableSelection?.let { r -> { vm.save("route", r.id, Codec.json.encodeToString(r), r.computedAt) } },
                    onExport = usableSelection?.let { r -> { startExport(r) } },
                    terrain = {
                        state.selected?.let { r ->
                            // Les montées et la pente la plus raide sont lues par le relief 2027 ; l'ancien résumé ne sert qu'à défaut.
                            if (r.elevationProfile.isNotEmpty() && relief == null) RouteSlopeSummary(r.elevationProfile)
                            RouteTerrainDetails(r)
                        }
                    },
                    extras = {
                        state.selected?.let { r ->
                            recordingRuntime.guidance?.let { OutdoorPreparedStages2027(it,r) }
                            r.notes.filterNot { note -> com.programmesport.experience.outdoor.RouteFigures.isDurationNote(note) ||
                                com.programmesport.experience.outdoor.RouteFigures.LAB_WORDS.any { note.contains(it,ignoreCase=true) } }
                                .forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                            if (r.travel == TravelMode.BIKE && !r.imported)
                                TextButton({ uriHandler.openUri("https://www.openstreetmap.org/copyright") }) { Text("Crédits OpenStreetMap ↗") }
                        }
                    },
                    confidence = confidence, relief = relief, preparation = preparation,
                    actionTargetFr = state.selected?.let { route ->
                        "Actions pour ${route.name} · " + when(state.kind(route)) {
                            RouteProposalKind.RETAINED -> "ancien tracé conservé"
                            RouteProposalKind.PARTIAL -> "tronçon uniquement"
                            RouteProposalKind.CURRENT -> "nouveau parcours complet"
                            RouteProposalKind.STORED -> "parcours conservé"
                        }
                    },
                    onPrepare = { item ->
                        when (item.action) {
                            com.programmesport.experience.outdoor.PrepAction.DOWNLOAD_OFFLINE -> uiScope.launch { pageScroll.animateScrollTo(offlineY) }
                            com.programmesport.experience.outdoor.PrepAction.RECALCULATE, com.programmesport.experience.outdoor.PrepAction.SET_PACE ->
                                uiScope.launch { pageScroll.animateScrollTo(planY) }
                            com.programmesport.experience.outdoor.PrepAction.ESTIMATE_AS_WALK -> {
                                travel=TravelMode.WALK.name;mode=RunMode.TRAIL.name;invalidate()
                                uiScope.launch { pageScroll.animateScrollTo(planY) }
                            }
                            com.programmesport.experience.outdoor.PrepAction.EXPORT_GPX -> usableSelection?.let { r -> startExport(r) }
                            else -> {}
                        }
                    },
                    // Sans profil : le passage est situé sur le tracé lui-même, et la carte le montre.
                    onShowAt = { m -> state.selected?.let { r -> com.programmesport.experience.outdoor.OutdoorConfidence.pointAt(r, m)?.let { inspectedRoutePoint = it } } })
            }
            // Planifier : sous la carte et le parcours choisi. Les recherches d’étape ou de départ ramènent ici.
            Box(Modifier.fillMaxWidth().onGloballyPositioned { planY = it.positionInParent().y.toInt() }) {
                Text("Préparer un parcours", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            }
            if (!backgroundCovered) {
                Text("Télécharger la carte de cette zone pour l’utiliser sans réseau")
                OutlinedButton({ mapControls.prepareDownload() }, enabled = mapControls.downloadAvailable && mapNetworkAvailable && !regionalState.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("regional-download-prepare-route")) { Text("Préparer la carte de la zone affichée") }
            }
            RegionalMapPreparation(state.selected?.origin ?: origin,
                regionalState.regions.any { it.presence == com.programmesport.regional.RegionalMapStore.Presence.READY &&
                    (state.selected?.origin ?: origin)?.let { point -> it.card?.covers(point) } == true },
                mapNetworkAvailable, { regionalImport.launch(arrayOf("*/*")) })
            if(!special) RouteWaypointsEditor(shape,stops,startLabel,
                onShape={if(draftCurrent()){shape=it;searchingStop=null;editingStopId=null;invalidate()}},
                onStops={commitStops(RouteWaypointEdits.change(stops,it))},
                onAdd=add@{index,map->
                    if(!draftCurrent() || !currentStopsMatch())return@add
                    searchingStop=index;editingStopId=null;searchingVenue=false;query="";pickOnMap=map
                },onEdit=edit@{id ->
                    if(!draftCurrent() || !currentStopsMatch())return@edit
                    val at=stops.indexOfFirst { it.id==id }
                    if(at>=0) { editingStopId=id;searchingStop=at;searchingVenue=false;query=stops[at].label;pickOnMap=false
                        uiScope.launch { pageScroll.animateScrollTo(planY) } }
                },onUndo=if(renderedUndo==null)null else {
                    undo@{
                        if(!controller.isCurrent(renderedOperation) || vm.routePlannerPrivateDraft.current!==privateDraft || undoStopsJson!=renderedUndo)return@undo
                        val liveStops=Codec.json.decodeFromString<List<RouteWaypoint>>(privateDraft.stopsJson.value)
                        val restored=runCatching { Codec.json.decodeFromString<RouteWaypointChange>(renderedUndo).undo(liveStops) }
                        undoStopsJson=null
                        restored.fold(onSuccess={ stopsJson=Codec.json.encodeToString(it)
                            searchingStop=null;editingStopId=null;pickOnMap=false
                            val previous = undoRoute?.takeIf { route -> origin != null && undoMode == mode && undoProof==requestProof() && RouteFreshness.publishable(route,
                                RouteFreshness.Request(origin, it, RouteShape.valueOf(shape), TravelMode.valueOf(travel))) != null }
                            invalidate(); previous?.let(controller::showSaved); undoRoute=null },
                            onFailure={ vm.message.value="Cette annulation n’est plus disponible ; les étapes sont conservées." }) }
                },onReverse=if(origin==null || stops.isEmpty())null else {
                    reverse@{
                        if(!draftCurrent() || !currentStopsMatch())return@reverse
                        val last=stops.last()
                        val reversed=stops.dropLast(1).reversed()+RouteWaypoint(originWaypointId,startLabel.ifBlank { "Départ initial" },origin)
                        if(originFromGps)retainGpsWaypoint(originWaypointId,origin)
                        originFromGps=wasGpsWaypoint(last.id,last.point)
                        lat=last.point.lat.toString();lon=last.point.lon.toString();startLabel=last.label;originWaypointId=last.id;undoStopsJson=null;editingStopId=null
                        stopsJson=Codec.json.encodeToString(reversed);searchingStop=null;invalidate()
                    }
                })
            if (!special && (stops.isNotEmpty() || state.segments.isNotEmpty())) {
                val routeShape = runCatching { RouteShape.valueOf(shape) }.getOrDefault(RouteShape.ORDERED)
                val stages = com.programmesport.experience.outdoor.OutdoorPlanningBinding.stages(routeShape, stops, state.segments)
                LongRoutes2027(
                    com.programmesport.experience.outdoor.OutdoorPlanning.route(stages),
                    onMoveUp = { moveStage(it, -1) },
                    onMoveDown = { moveStage(it, 1) },
                    showReorderControls = false,
                )
            }
            val searchingArrival=shape in setOf("ORDERED","POINT_TO_POINT") && searchingStop!=null && stops.isEmpty()
            Panel(if(searchingArrival) "Chercher l’arrivée" else if(searchingStop!=null) "Chercher l’étape ${searchingStop!!+1}" else if (searchingVenue) "Chercher un terrain par son nom" else if(shape=="GENERATED_LOOP") "1 · Choisir le départ" else "Point de départ") {
                Text(
                    if (startLabel.isBlank())
                        "Choisis ton départ."
                    else startLabel
                )
                if (searchingVenue || searchingStop!=null) Secondary("Revenir au point de départ") {
                    searchingStop=null;editingStopId=null;pickOnMap=false
                    searchingVenue = false
                    query = ""
                    pendingIndex = -1
                    placeLookup = false
                    controller.dismissPlaces()
                }
                Field(
                    if (searchingVenue) "Nom du terrain et commune" else "Commune, lac, sommet, refuge ou adresse",
                    query,
                    { query = it;fieldPendingPlace=null;pendingIndex=-1;controller.dismissPlaces() },
                    "Ex. : Lac Sainte-Anne, Ceillac",
                )
                Text("Recherche et calcul en ligne", style=MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("Suggestions en ligne pendant la saisie",Modifier.weight(1f))
                    Switch(suggestions,{suggestions=it;if(!it) {placeLookup=false;fieldPendingPlace=null;controller.dismissPlaces(renderedOperation)}})
                }
                if(origin!=null) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("Privilégier les lieux près du départ",Modifier.weight(1f))
                    Switch(searchAround,{searchAround=it;fieldPendingPlace=null;controller.dismissPlaces(renderedOperation)})
                }
                WideButton(
                    if(searchingArrival) "Rechercher l’arrivée" else if(searchingStop!=null) "Rechercher cette étape" else if (searchingVenue) "Rechercher le terrain" else "Rechercher le départ",
                    !state.loading,
                ) {
                    localError = null
                    pendingIndex = -1
                    if (query.isBlank()) {
                        placeLookup = false
                        localError = "Recherche vide : aucun lieu n’est proposé."
                    } else {
                        placeLookup = true
                        controller.search(query, searchingVenue,if(searchAround && !originFromGps)origin else null)
                    }
                }
                if ((!special || !searchingVenue) && (placeLookup || state.places.isNotEmpty())) {
                    PlannerPlaceResults(
                        query, placePhase, state.places, fieldPendingPlace,
                        { if(it in controller.state.value.places) {fieldPendingPlace=it;pendingIndex=-1} },
                        { if(it==fieldPendingPlace && it in controller.state.value.places) {controller.dismissPlaces();choose(it.point, it.label)} },
                        {
                            pickOnMap = true
                        },
                        { pendingIndex = -1;fieldPendingPlace=null },
                        {controller.retry(renderedOperation)},
                    )
                }
                var coordinates by rememberSaveable { mutableStateOf(false) }
                TextButton({ coordinates = !coordinates }) {
                    Text(if (coordinates) "Masquer les coordonnées" else "Saisir des coordonnées")
                }
                if (coordinates) {
                    Field(
                        "Latitude du départ",
                        lat,
                        {
                            vm.routePlannerPrivateDraft.confirmManualDeparture(privateDraft)
                            lat = it
                            startLabel = "Départ saisi"
                            invalidate()
                        },
                        // Une coordonnée porte un signe, et aucun clavier numérique de Compose
                        // ne l'offre de façon fiable : un clavier « nombre » rendrait une
                        // longitude négative impossible à saisir. Décision déclarée plutôt
                        // qu'omise — c'est ce que `check_field_keyboards` vérifie.
                        keyboardType = KeyboardType.Text,
                    )
                    Field(
                        "Longitude du départ",
                        lon,
                        {
                            vm.routePlannerPrivateDraft.confirmManualDeparture(privateDraft)
                            lon = it
                            startLabel = "Départ saisi"
                            invalidate()
                        },
                        keyboardType = KeyboardType.Text,
                    )
                }
                if (origin != null) {
                    Secondary("Conserver ce départ sur l’appareil") {
                        val label = startLabel
                        vm.updateSettings { copy(departure = origin, departureLabel = label) }
                    }
                    if (snapshot.settings.departure != null)
                        TextButton({
                            vm.updateSettings { copy(departure = null, departureLabel = null) }
                        }) {
                            Text("Oublier le départ mémorisé")
                        }
                }
            }
            Panel(if(shape=="GENERATED_LOOP") "2 · Choisir la distance ou la durée" else "Quelle sortie ?") {
                Choose(
                    "Type de parcours",
                    mode,
                    if (travel == "RUN") runModes
                    else runModes.filterKeys { it !in setOf("INTERVALS", "SHUTTLE") },
                ) {
                    mode = it
                    invalidate()
                }
                if (plan != null && plannedRun.isNotEmpty() && travel == "RUN") {
                    Text("Séance : ${plan.name}")
                    if (plannedRun.all { it.seconds != null }) {
                        Secondary(
                            "Utiliser tous les blocs de course · ${SessionReducer.minutesLabel(plannedRun.sumOf { it.seconds!!*it.sets })}"
                        ) {
                            minutes = number(plannedRun.sumOf { it.seconds!! * it.sets } / 60.0)
                            doseMode = "time"
                            invalidate()
                        }
                        Empty(
                            "Le bloc principal est prérempli. L’option ci-dessus inclut aussi la course d’échauffement et de retour au calme. Marche, mobilité et repos ne sont pas convertis en kilomètres."
                        )
                    }
                }
                if (!special && shape=="GENERATED_LOOP") {
                    Choose(
                        "Cible de la boucle",
                        doseMode,
                        linkedMapOf("distance" to "Distance", "time" to "Durée"),
                    ) {
                        doseMode = it
                        invalidate()
                    }
                    if (doseMode == "distance")
                        Field(
                            "Distance souhaitée (km)",
                            kilometres,
                            {
                                kilometres = it
                                invalidate()
                            },
                            "Ex. : 15",
                            keyboardType = KeyboardType.Decimal,
                        )
                    else
                        Field(
                            "Durée souhaitée (min)",
                            minutes,
                            {
                                minutes = it
                                invalidate()
                            },
                            "Ex. : 20",
                            keyboardType = KeyboardType.Decimal,
                        )
                    Empty(
                        "Distance de la boucle : 0,5 à ${number(RouteMath.maxTargetDistanceM(TravelMode.valueOf(travel)) / 1000)} km."
                    )
                }
                if (travel == "BIKE") {
                    Field(
                        "Vitesse prévue (km/h)",
                        bikeSpeed,
                        {
                            bikeSpeed = it
                            invalidate()
                        },
                        "Ex. : 20",
                        keyboardType = KeyboardType.Decimal,
                    )
                } else {
                    PaceField(
                        "Allure prévue (min/km)",
                        if (travel == "WALK") walkPace else paceText,
                        {
                            if (travel == "WALK") walkPace = it else paceText = it
                            invalidate()
                        },
                        TravelMode.valueOf(travel),
                    )
                }
                Empty(
                    if (doseMode == "time" && !special && shape=="GENERATED_LOOP")
                        "Nécessaire pour convertir la durée en distance."
                    else if (travel == "WALK") "Facultative : sans allure saisie, base indicative de 4 km/h lorsque le dénivelé est disponible."
                    else "Facultative : repère de durée à partir de ton allure ou vitesse."
                )
                Empty(
                    if (travel == "RUN") "L’allure préremplie vient de ton allure facile enregistrée ; tu peux la modifier. Elle ne constitue pas une estimation de trek."
                    else if (travel == "WALK") "La montée est prise en compte de façon indicative ; descente, difficulté, météo, charge et pauses restent à évaluer."
                    else "Le repère de durée ne modélise pas le relief, les pauses ou la circulation."
                )
                if (mode == "HILLS")
                    Field(
                        "Dénivelé positif souhaité (m)",
                        ascent,
                        {
                            ascent = it
                            invalidate()
                        },
                        "Facultatif",
                        KeyboardType.Number,
                    )
                if (mode == "ROAD" && travel != "BIKE")
                    Empty(
                        "Chemins, sentiers et escaliers sont exclus du calcul lorsque le réseau permet une boucle. Le revêtement réel reste à vérifier."
                    )
                if (mode == "TRAIL" && travel != "BIKE")
                    Empty(
                        "Le calcul privilégie les chemins ruraux ; la part de chemins connue est affichée. Il peut rester des portions de route pour rejoindre le départ."
                    )
            }
            if (special)
                Panel(
                    if (mode == "SHUTTLE") "Terrain pour les navettes"
                    else "Terrain pour le fractionné"
                ) {
                    if (mode == "SHUTTLE")
                        Text(
                            "Choisis une surface plane, régulière et dégagée. Mesure deux lignes espacées de 20 m avec un outil adapté et prévois de la place au-delà. Une carte ou le GPS ne certifie pas cette mesure."
                        )
                    else
                        Text(
                            "Repère une piste ou une portion régulière permettant les répétitions prévues, sans interruption fréquente. Vérifie l’accès et l’état du sol sur place."
                        )
                    Text(if (venueLabel.isBlank()) "Aucun terrain choisi" else venueLabel)
                    Empty("Pas besoin de connaître un parc : choisis d’abord ton adresse ou ta commune comme départ, puis recherche les équipements alentour.")
                    WideButton("Trouver des terrains autour du départ", !state.loading && origin != null) {
                        searchingVenue = true
                        pickOnMap = false
                        localError = null
                        placeLookup = true
                        controller.nearbyVenues(origin!!)
                    }
                    Empty("Stades et salles recensés à moins de 5 km à vol d’oiseau. Liste non exhaustive ; ouverture au public, sol et espace de 20 m non garantis. Le point choisi est envoyé à l’IGN à ta demande.")
                    if (searchingVenue && (placeLookup || state.places.isNotEmpty())) {
                        PlannerPlaceResults(
                            query, placePhase, state.places, fieldPendingPlace,
                            { if(it in controller.state.value.places) {fieldPendingPlace=it;pendingIndex=-1} },
                            {
                                if(it==fieldPendingPlace && it in controller.state.value.places) {
                                    controller.dismissPlaces();choose(it.point, it.label)
                                    searchingVenue = false
                                    query = ""
                                }
                            },
                            {
                                pickOnMap = true
                                },
                            { pendingIndex = -1;fieldPendingPlace=null },
                            {controller.retry(renderedOperation)},
                        )
                    }
                    Secondary("Chercher un terrain par son nom") {
                        searchingVenue = true
                        query = ""
                        controller.invalidate()
                        uiScope.launch { pageScroll.animateScrollTo(planY) }
                    }
                    Secondary("Choisir le terrain sur la carte") {
                        searchingVenue = true
                        pickOnMap = true
                    }
                    Empty(
                        "Le calcul ci-dessous prépare l’aller-retour piéton pour rejoindre ce terrain. Les répétitions sur place restent celles de la séance et ne sont pas ajoutées à la distance d’accès."
                    )
                }
            localError?.let { message->
                Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.errorContainer,modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text("Un détail à compléter",style=MaterialTheme.typography.titleSmall)
                        Text(message,style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            RouteSearchStatus(state, {controller.cancel(renderedOperation)}, {controller.retry(renderedOperation)})
            WideButton(
                if (special) "Calculer l’accès aller-retour"
                else if(shape!="GENERATED_LOOP") "Calculer ce parcours par étapes"
                else if (state.routes.isEmpty()) "3 · Générer la boucle"
                else "Chercher d’autres boucles",
                !state.loading,
            ) {
                calculateRoute()
            }
            if (savedRoutes.isNotEmpty() || savedOffset>0)
                Panel("Mes parcours prévus") {
                    savedRoutes.take(10).forEach { summary ->
                        Secondary("${summary.name} · ${number(summary.distanceM/1000)} km") { showSavedRoute(summary.id) }
                        TextButton({ vm.delete("route", summary.id) }) { Text("Retirer ce parcours") }
                    }
                    if(savedOffset>0) Secondary("Parcours plus récents") {savedOffset=(savedOffset-10).coerceAtLeast(0)}
                    if(savedRoutes.size>10) Secondary("Parcours plus anciens") {savedOffset+=10}
                }
            Box(Modifier.onGloballyPositioned { offlineY = it.positionInParent().y.toInt() })
            OfflineMapPanel(offline,offlineController) { route->
                restoreOriginProvenance(route.origin)
                lat=route.origin.lat.toString();lon=route.origin.lon.toString()
                shape=route.shape.name;stopsJson=Codec.json.encodeToString(route.waypoints)
                mode=route.mode.name;travel=route.travel.name;startLabel="Départ du parcours enregistré"
                controller.showSaved(route)
            }
            Disclosure("Comment c’est calculé", "route-planner-calculation") { CalculationDetails() }
        }
        }
        LaunchedEffect(openTraceRestore) { if (openTraceRestore) advancedSection = "Restaurer une trace GPS" }
        val gps = when {
            !location.requested && recordingState.phase != OutdoorRecordingPhase.RECORDING -> OutdoorGps2027(OutdoorGps2027.Kind.OFF)
            visiblePosition.status == OutdoorLocationStatus.ACTIVE -> OutdoorGps2027(OutdoorGps2027.Kind.FIX, visiblePosition.fix?.accuracyM?.roundToInt())
            visiblePosition.status == OutdoorLocationStatus.STALE -> OutdoorGps2027(OutdoorGps2027.Kind.STALE)
            visiblePosition.status == OutdoorLocationStatus.WAITING -> OutdoorGps2027(OutdoorGps2027.Kind.SEARCHING)
            else -> OutdoorGps2027(OutdoorGps2027.Kind.UNAVAILABLE)
        }
        Box(Modifier.fillMaxSize()) {
            OutdoorMap2027(
                map={m,padding -> retainedMap(m, true, padding)},
                backLabelFr=returnLabel, onBack=onBack,
                onSearch={mapState.clear();fieldSearchTarget=null;fieldPendingPlace=null;query="";searchOpen=true;placeLookup=true;suggestions=true},
                onLayers={mapControls.options=true},
                gps=gps,
                onLocate={
                    if (recordingState.phase == OutdoorRecordingPhase.RECORDING) mapControls.locate()
                    else if (!location.requested) {markPrivateViewport();location.activate()}
                    else mapControls.locate()
                },
                attributionFr=mapControls.attribution,
                layersActiveFr=mapControls.layer,
                bearing=mapControls.bearing, onResetNorth={mapControls.resetNorth()},
                onZoomIn=null, onZoomOut=null, // pincer pour zoomer : la carte garde sa place
                tracking=mapControls.following,
                onPrimary={mapState.clear();if(retainedRecap || usableSelection!=null || outingActive || trackingRoute) enterOuting() else {plannerOpen=true}},
                primaryFr=if(pickOnMap) null else if(retainedRecap || usableSelection!=null || outingActive || trackingRoute) mapEntryLabel else "Tracer un parcours",
                secondaryFr=if(pickOnMap) null else if(retainedRecap || usableSelection!=null || outingActive || trackingRoute) "Tracer un parcours" else startEntry.labelFr,
                // Recette 18/11 : sans sortie en cours, les deux départs attendent derrière un bouton rond sur le côté.
                threeD=mapControls.threeD, onToggle3D={mapControls.toggle3D()},
                actionsCollapsed=!(retainedRecap || usableSelection!=null || outingActive || trackingRoute),
                onSecondary={mapState.clear();if(retainedRecap || usableSelection!=null || outingActive || trackingRoute) {plannerOpen=true} else enterOuting()},
                notice=when {
                    pickOnMap -> ({
                        OutdoorNotice2027(pickOnMapNoticeFr(fieldPendingPlace, searchingStop != null, searchingVenue), "Annuler", {pickOnMap=false;pendingIndex=-1;searchingStop=null;editingStopId=null;searchingVenue=false;placeLookup=false;query="";plannerOpen=true})
                    })
                    else -> null
                },
                bottomNotice=focusedSearchPlace?.takeIf { searchPlaceNoticeVisible && !plannerOpen && !pickOnMap }?.let { place ->
                    { OutdoorSearchPlaceNotice2027(place.label,
                        onRouteTo={useSearchedPlace(place,arrival=true)},
                        onStartFrom={useSearchedPlace(place)},
                        onDismiss={if(screenOwner.get() && vm.routePlannerPrivateDraft.current===privateDraft)mapState.dismiss(place)},
                        sourceIdentity=PlaceSearchSelection.key(place)) }
                } ?: mapControls.tappedPoi?.takeIf { !plannerOpen && !pickOnMap }?.let { poi ->
                    { val facts by localFactsAt(vm, poi.point); OutdoorPoiNotice2027(poi, { mapControls.tappedPoi = null }, facts) }
                } ?: inspectedRoutePoint?.takeIf { !plannerOpen && !pickOnMap }?.let { touched ->
                    // Le chemin touché sur le tracé : surface et difficulté si la base locale connaît ce chemin (sinon aucune fiche).
                    { val facts by localFactsAt(vm, touched)
                        facts?.path?.takeIf { MapPoiReading.pathFactsFr(it).size > 1 }?.let { path -> OutdoorPathNotice2027(path) { inspectedRoutePoint = null } } }
                },
                panel=if(plannerOpen) OutdoorPanel2027(outdoorSheet, {outdoorSheet=it},
                    header={
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (advancedSection == null) "Itinéraire" else advancedSection.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                            Box {
                                IconButton({ routeMenuOpen = true }, Modifier.semantics { contentDescription = "Plus d’options d’itinéraire" }) { Icon(SportIcons.More, null) }
                                DropdownMenu(routeMenuOpen, { routeMenuOpen = false }) {
                                    listOf("Circuit ou aller-retour", "Préparer la carte sans réseau", "Importer un parcours", "Expéditions et carnet", "Restaurer une trace GPS", "Comment c’est calculé").forEach { title ->
                                        DropdownMenuItem(text = { Text(title) }, onClick = {
                                            routeMenuOpen = false
                                            when (title) {
                                                "Expéditions et carnet" -> universeOpen = true
                                                else -> advancedSection = title
                                            }
                                        })
                                    }
                                }
                            }
                            // Recette du 20/11 : un geste clair pour revenir à la carte libre, le parcours restant affiché.
                            if (advancedSection == null) IconButton({ plannerOpen = false },
                                Modifier.testTag("outdoor-panel-minimize").semantics { contentDescription = "Réduire, revenir à la carte" }) { Icon(SportIcons.ChevronDown, null) }
                            IconButton({ if (advancedSection == null) requestClear("all") else { advancedSection = null } } /* V1.1 : « Fermer » ne ferme que la section */,
                                Modifier.testTag("outdoor-panel-close").semantics { contentDescription = if (advancedSection == null) "Effacer l’itinéraire" else "Fermer" }) { Icon(SportIcons.Close, null) }
                        }
                    },
                    body={Column {
                        privateDraft.assistantTransferIssue.value?.let { Text(it,Modifier.testTag("assistant-route-transfer-expired"),color=MaterialTheme.colorScheme.error) }
                        when (advancedSection) { null -> SimplePlannerBody(); "Circuit ou aller-retour" -> PlannerBody(); else -> OverflowBody() }
                    }},
                    actions={if (advancedSection == null || advancedSection == "Circuit ou aller-retour") Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Aucun parcours : « Sortie libre » démarre un enregistrement sans itinéraire (enterOuting). « Commencer » seulement avec un parcours choisi.
                    val nothingYet = !operationBusy && usableSelection == null && !outingActive && !trackingRoute && state.selected == null
                    val canStartRoute = !operationBusy && (usableSelection != null || outingActive || trackingRoute)
                    if (nothingYet) Text("Indique un départ et une distance ou une arrivée : le parcours s'affichera ici, prêt à démarrer.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else if (!canStartRoute && !operationBusy)
                        Text("Choisis ou calcule un parcours pour pouvoir commencer.", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ enterOuting() }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("recording-start"),
                            enabled = canStartRoute || nothingYet) {
                            Text(when {
                                outingActive || trackingRoute -> startEntry.labelFr
                                nothingYet -> com.programmesport.experience.outdoor.OutdoorStart.FREE_TITLE_FR
                                else -> "Commencer"
                            })
                        }
                        if (advancedSection == null && !nothingYet) OutlinedButton({ usableSelection?.let { vm.save("route", it.id, Codec.json.encodeToString(it), it.computedAt) } },
                            Modifier.weight(1f).heightIn(min = 48.dp).testTag("outdoor-save"), enabled = !operationBusy && usableSelection != null) { Text("Enregistrer") }
                    } }},
                    onDismiss={plannerOpen=false}, scrollState=pageScroll,actionsWhenPeek=true) else null,
            )
            if(searchOpen) {
                val searchPlaces=PlaceSearchPresentation.results(state.places, recentPlaces, query)
                val displayedQuery=query
                val displayedTarget=fieldSearchTarget
                val displayedStop=searchingStop
                val displayedEdit=editingStopId
                val displayedVenue=searchingVenue
                val displayedAround=searchAround
                val searchOwner=remember(privateDraft,displayedQuery,displayedTarget,displayedStop,displayedEdit,
                    displayedVenue,displayedAround,renderedOperation) {java.util.concurrent.atomic.AtomicBoolean(true)}
                DisposableEffect(searchOwner) {onDispose {searchOwner.set(false)}}
                fun currentSearch()=searchOwner.get() && screenOwner.get() &&
                    vm.routePlannerPrivateDraft.current===privateDraft && searchOpen && query==displayedQuery &&
                    fieldSearchTarget==displayedTarget && searchingStop==displayedStop && editingStopId==displayedEdit &&
                    searchingVenue==displayedVenue && searchAround==displayedAround && controller.isCurrent(renderedOperation)
                // Recette S21+ (C1) : frapper vite ne doit perdre aucune lettre. La saisie exige seulement que la recherche
                // soit encore à cet écran ; l'égalité avec l'état affiché (qui retarde d'une recomposition) reste exigée au choix.
                fun ownsSearch()=searchOwner.get() && screenOwner.get() && vm.routePlannerPrivateDraft.current===privateDraft && searchOpen
                OutdoorSearchOverlay2027(query, {if(ownsSearch()) {
                    query=it;pendingIndex=-1;fieldPendingPlace=null;controller.dismissPlaces(renderedOperation)
                }},
                    searchPlaces.map { p -> PlaceResult2027(PlaceSearchSelection.key(p),PlaceSearchPresentation.name(p),PlaceSearchPresentation.detail(p,searchPlaces),null,PlaceSearchPresentation.icon(p)) },
                    onPick={hit -> if(currentSearch())PlaceSearchSelection.resolveCurrent(hit.id,searchPlaces,
                        PlaceSearchPresentation.results(controller.state.value.places,PlaceSearchPresentation.readRecent(recentPlacesJson),query))?.let {place ->
                        searchOwner.set(false)
                        controller.dismissPlaces(renderedOperation)
                        rememberPlace(place)
                        focusManager.clearFocus(); keyboard?.hide()
                        // V1.1 lot 6 : le zoom suit le type de lieu.
                        val placeZoom=when (place.ignType) { "municipality" -> 12.0; "street" -> 15.5; "housenumber" -> 16.5
                            else -> if (place.kind?.contains("sommet", true) == true || place.kind == "peak") 14.5 else 15.0 }
                        mapState.measuredFraming.explicitViewport(consultedTraceIdLocal!=null,consultedTraceIdLocal)
                        mapState.requestCenter(place.point,placeZoom)
                        if (fieldSearchTarget != null) {
                            fieldPendingPlace = place
                            pendingIndex = state.places.indexOf(place)
                            searchOpen = false; suggestions = false; plannerOpen = true
                        } else {
                        focusedSearchPlace=place;searchPlaceNoticeVisible=true
                        pendingIndex=-1;searchOpen=false;plannerOpen=false;placeLookup=false;suggestions=false
                        }
                    } },
                    onClose={if(currentSearch()) {searchOwner.set(false);closePlaceSearch()}},
                    // Recette 20/11 : un échec de la recherche mondiale se dit, au lieu d'une liste seulement française.
                    statusFr=if(state.loading) "Recherche…" else state.error ?: controller.searchFailureFr?.takeIf { query.length >= 3 },
                )
            }
            longPressPoint?.let { point ->
                AlertDialog(onDismissRequest = { longPressPoint = null },
                    title = { Text("Ce point sur la carte") },
                    text = { Column {
                        listOf("Départ ici", "Arrivée ici", "Ajouter une étape ici").forEachIndexed { index, title ->
                            TextButton({
                                advancedSection = null
                                fieldPendingPlace = null; editingStopId = if (index == 1) stops.lastOrNull()?.id else null
                                searchingVenue = false
                                searchingStop = when (index) { 0 -> null; 1 -> stops.lastIndex.coerceAtLeast(0); else -> (stops.size - 1).coerceAtLeast(0) }
                                fieldSearchTarget = when (index) { 0 -> "departure"; 1 -> "arrival"; else -> "stage" }
                                choose(point, when (index) { 0 -> "Départ choisi sur la carte"; 1 -> "Arrivée choisie sur la carte"; else -> "Étape choisie sur la carte" })
                                longPressPoint = null
                            }) { Text(title) }
                        }
                    } },
                    confirmButton = { TextButton({ longPressPoint = null }) { Text("Annuler") } })
            }
            clearTarget?.let { target ->
                AlertDialog(onDismissRequest = { clearTarget = null; savedRouteToDelete = null },
                    title = { Text("Supprimer ce parcours enregistré ?") },
                    confirmButton = { TextButton({
                        val id = savedRouteToDelete
                        if (!vm.busy.value) {
                            if (id != null && controller.state.value.selected == clearExpectedRoute) {
                                vm.delete("route", id); clearDraft(target)
                            }
                            clearTarget = null; savedRouteToDelete = null; clearExpectedRoute = null
                        }
                    }, enabled = !operationBusy) { Text("Supprimer") } },
                    dismissButton = { TextButton({ clearTarget = null; savedRouteToDelete = null }) { Text("Annuler") } })
            }
            if (universeOpen) {
                var routeOffset by rememberSaveable { mutableIntStateOf(0) }
                var pinnedRouteIds by remember { mutableStateOf(emptySet<String>()) }
                var routeRetry by remember { mutableIntStateOf(0) }
                val routePage by remember(vm.repo, routeOffset) { vm.repo.routeSummaries(routeOffset) }
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val routeRevisions by remember(vm.repo) { vm.repo.objectSearchRevisions(setOf("route")) }
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val routeReading by produceState<Result<List<RunningRoute>>?>(null, routePage, pinnedRouteIds, routeRevisions, routeRetry) {
                    value = null
                    value = withContext(Dispatchers.IO) {
                        try { Result.success(readOutdoorRoutes(vm.repo, routePage.take(10).map { it.id }, pinnedRouteIds)) }
                        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (failure: Exception) { Result.failure(failure) }
                    }
                }
                val loadedTraces by androidx.compose.runtime.produceState(emptyList<TraceChoice>(), universeOpen) {
                    value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { traceChoices(recordingRuntime.store) }.getOrDefault(emptyList())
                    }
                }
                val outdoorApp = androidx.compose.ui.platform.LocalContext.current.applicationContext as SportApplication
                val osmHttp = remember(outdoorApp) {
                    MapHttp(java.io.File(outdoorApp.cacheDir, "osm-gate"), minimumIntervalMillis = 2000)
                }
                OutdoorUniverseHost(
                    routes = routeReading?.getOrNull().orEmpty(),
                    onRoutesNeeded = { pinnedRouteIds = it },
                    routeChoicesControls = {
                        Text("Parcours enregistrés · page ${routeOffset / 10 + 1}")
                        if (routeReading == null) Text("Lecture des parcours…")
                        if (routeReading?.isFailure == true) {
                            Text("Lecture impossible. Les parcours conservés n’ont pas été modifiés.")
                            OutlinedButton({ routeRetry++ }) { Text("Relire les parcours") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ routeOffset = (routeOffset - 10).coerceAtLeast(0) }, enabled = routeOffset > 0) { Text("Précédents") }
                            OutlinedButton({ routeOffset += 10 }, enabled = routePage.size > 10) { Text("Suivants") }
                        }
                    },
                    activities = snapshot.activities,
                    traces = loadedTraces,
                    offline = { id ->
                        val summary = offline.summaries.any { it.routeId == id }
                        val manifest = offline.manifest?.takeIf { it.route.id == id }
                        when {
                            manifest != null && offline.coverage2027() == com.programmesport.experience.outdoor.OfflineCoverage.CURRENT -> com.programmesport.experience.outdoor.OfflineHint.CURRENT
                            manifest != null && offline.coverage2027() == com.programmesport.experience.outdoor.OfflineCoverage.OUTDATED -> com.programmesport.experience.outdoor.OfflineHint.OUTDATED
                            manifest != null && offline.coverage2027() == com.programmesport.experience.outdoor.OfflineCoverage.FAILED -> com.programmesport.experience.outdoor.OfflineHint.FAILED
                            summary -> com.programmesport.experience.outdoor.OfflineHint.PRESENT
                            else -> com.programmesport.experience.outdoor.OfflineHint.ABSENT
                        }
                    },
                    contours = contoursFrom(offline.viewport?.features.orEmpty()),
                    store = outdoorApp.outdoorUniverse,
                    onClose = { universeOpen = false },
                    onPrepareOffline = { route ->
                        universeOpen = false
                        offlineController.select(route)
                        advancedSection = "Préparer la carte sans réseau"
                        plannerOpen = true
                    },
                    onShowOnMap = { id ->
                        universeOpen = false
                        showSavedRoute(id)
                    },
                    loadTraceLines = { id -> traceLines(recordingRuntime.store, id) },
                    coverageAreas = { id ->
                        offline.manifest?.takeIf { it.route.id == id }?.coverageAreas?.size
                    },
                    altitude = { id -> runCatching { outdoorApp.offlineAltitude.read(id) }.getOrNull() },
                    outingSignal = { id ->
                        runCatching {
                            when (recordingRuntime.store.readMarks(id).lastOrNull()?.kind) {
                                com.programmesport.outing.OutingMarkKind.STOP -> com.programmesport.experience.outdoor.OutingSignal.TERMINAL
                                com.programmesport.outing.OutingMarkKind.INTERRUPT -> com.programmesport.experience.outdoor.OutingSignal.INTERRUPTED
                                com.programmesport.outing.OutingMarkKind.PAUSE -> com.programmesport.experience.outdoor.OutingSignal.PAUSED
                                com.programmesport.outing.OutingMarkKind.START, com.programmesport.outing.OutingMarkKind.RESUME -> com.programmesport.experience.outdoor.OutingSignal.RECORDING
                                null -> com.programmesport.experience.outdoor.OutingSignal.ABSENT
                            }
                        }.getOrDefault(com.programmesport.experience.outdoor.OutingSignal.ABSENT)
                    },
                    onBindOffline = { route -> offlineController.select(route) },
                    places = offline.viewport?.features.orEmpty().filter { it.layer in offlinePoiLayers }.take(24),
                    onShowTrace = { id ->
                        universeOpen = false
                        openMeasured(id)
                    },
                    onShowPlace = { lat, lon ->
                        universeOpen = false
                        plannerOpen = false
                        val point = com.programmesport.GeoPoint(lat, lon)
                        if (point.valid()) inspectedRoutePoint = point
                    },
                    onSearchOsm = { box ->
                        val search = OsmSearch { url ->
                            osmHttp.text(url, ttlSeconds = 0, cacheResponse = false, retryTransient = false, channel = MapChannel.PLACES)
                        }
                        withContext(Dispatchers.IO) {
                            search.lookup(box, java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString())
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PlannerPlaceResults(
    query: String,
    phase: com.programmesport.experience.outdoor.PlanningPhase,
    places: List<PlaceResult>,
    pendingPlace: PlaceResult?,
    onSelect: (PlaceResult) -> Unit,
    onConfirm: (PlaceResult) -> Unit,
    onPlaceOnMap: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val displayed = PlaceSearchPresentation.results(places, query = query)
    val hits = displayed.map { place ->
        com.programmesport.experience.outdoor.PlaceHit(PlaceSearchSelection.key(place), PlaceSearchPresentation.name(place), PlaceSearchPresentation.detail(place), place.kind)
    }
    val pending = pendingPlace?.takeIf {it in displayed}
    val chosen = pending?.let(PlaceSearchSelection::key)
    val scene = com.programmesport.experience.outdoor.OutdoorPlanning.places(query, phase, hits, chosen)
    PlaceSearch2027(
        scene.copy(lines = scene.lines.mapIndexed { index, line -> line.copy(subtitleFr = PlaceSearchPresentation.detail(displayed[index], displayed)) }),
        onChoose = { id ->
            PlaceSearchSelection.resolve(id,displayed)?.let(onSelect)
        },
        onRetry = onRetry,
        icons = displayed.associate {place ->PlaceSearchSelection.key(place) to PlaceSearchPresentation.icon(place)},
    )
    if (com.programmesport.experience.outdoor.PlaceAdmission.sharesAName(displayed)) {
        Text(
            "Plusieurs lieux portent exactement ce nom : choisis une ligne. Aucune n’est retenue.",
            modifier = Modifier.testTag("place-homonyms"),
        )
    }
    if (pending != null) {
        val confirmation = remember { BringIntoViewRequester() }
        Column(Modifier.bringIntoViewRequester(confirmation)) {
            PlaceConfirmation(pending, onConfirm, onPlaceOnMap, onCancel)
        }
    }
}

@Composable
private fun PlaceConfirmation(
    place: PlaceResult,
    onConfirm: (PlaceResult) -> Unit,
    onPlaceOnMap: () -> Unit,
    onCancel: () -> Unit,
) {
    val admission = com.programmesport.experience.outdoor.PlaceAdmission
    val confirmable = admission.providerPointConfirmable(place)
    Text(
        when {
            confirmable -> "Confirme ce point pour l’utiliser. Un simple choix ne crée pas d’étape."
            admission.waterExtent(place) ->
                "Ce lieu est une étendue d’eau. Choisis un point de départ sur la rive."
            else -> "Ce résultat est imprécis. Il n’est pas retenu comme position exacte."
        },
        modifier = Modifier.testTag("place-admission"),
    )
    if (confirmable) {
        Button(onClick = { onConfirm(place) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("place-confirm")) {
            Text("Confirmer ce point")
        }
    } else {
        Button(onClick = onPlaceOnMap, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("place-on-map")) {
            Text("Placer le point sur la carte")
        }
    }
    TextButton(onClick = onCancel, modifier = Modifier.testTag("place-cancel")) {
        Text("Annuler sans créer d’étape")
    }
}

@Composable
fun RouteSearchStatus(state: PlannerState, onCancel: () -> Unit, onRetry: () -> Unit) {
    state.error?.let { message->
        Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.errorContainer,modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                state.failureCode?.let { code ->
                    Text(when(code) {
                        RouteFailureCode.PAS_DE_RESEAU -> "Connexion indisponible"
                        RouteFailureCode.SERVICE_INDISPONIBLE -> "Service de calcul indisponible"
                        RouteFailureCode.PAS_DE_CHEMIN_PROCHE -> "Aucune boucle continue trouvée"
                        RouteFailureCode.DISTANCE_INATTEIGNABLE -> "Distance cible non atteinte"
                        RouteFailureCode.CONSENTEMENT_ABSENT -> "Accord réseau requis"
                        RouteFailureCode.HORS_COUVERTURE -> "Zone non couverte"
                    },style=MaterialTheme.typography.titleSmall,modifier=Modifier.testTag("route-failure-code"))
                }
                Text(message,style=MaterialTheme.typography.bodyMedium)
            }
        }
    }
    state.notice?.let { Text(it) }
    if (state.loading) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(state.progress ?: "Recherche en cours…")
        Text(
            "${state.elapsedSeconds} s écoulées · ${state.routes.size} parcours ${if (state.routes.size > 1) "disponibles" else "disponible"}"
        )
        if (state.routes.isNotEmpty())
            Text(
                "Tu peux déjà consulter les parcours ci-dessous ou arrêter la recherche pour les conserver."
            )
        Secondary("Arrêter la recherche", onCancel)
    }
    if (!state.loading && state.canRetry && (state.error != null || state.notice != null))
        Secondary("Réessayer avec les mêmes paramètres", onRetry)
    if (state.attempts.isNotEmpty()) {
        var details by rememberSaveable { mutableStateOf(false) }
        TextButton({ details = !details }) {
            Text(
                if (details) "Masquer les tentatives"
                else "Détail des ${state.attempts.size} tentatives"
            )
        }
        if (details)
            state.attempts.forEach { attempt ->
                val label =
                    when (attempt.status) {
                        RouteAttemptStatus.WAITING -> "En attente"
                        RouteAttemptStatus.RUNNING -> "Calcul en cours"
                        RouteAttemptStatus.FOUND -> "Parcours obtenu"
                        RouteAttemptStatus.DUPLICATE -> "Tracé identique"
                        RouteAttemptStatus.REJECTED -> "Aucun tracé compatible"
                        RouteAttemptStatus.INTERRUPTED -> "Calcul interrompu"
                        RouteAttemptStatus.NOT_TRIED -> "Recherche arrêtée avant la fin du calcul"
                    }
                Text(
                    "Tentative ${attempt.index + 1} · $label",
                    style = MaterialTheme.typography.labelLarge,
                )
                attempt.detail?.let { Empty(it) }
            }
    }
}

@Composable internal fun RouteOfflineCapabilities() {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick={open=!open}) { Text("Que reste-t-il disponible sans réseau ?") }
    if(open) {
        Text("Trace enregistrée / GPX : consultable localement, segments conservés.")
        Text("Fond cartographique de la zone téléchargée : carte vectorielle IGN, courbes et POI dans la couverture affichée, détails conservés au zoom. Les tuiles déjà consultées hors de cette zone restent un simple cache sans garantie.")
        Text("Position GPS et guidage : Ma position fonctionne localement lorsque tu l’actives et que la localisation Android est disponible. Position approximative, ancienne ou peu précise : progression fiable indisponible. Écran fermé ou en pause : acquisition arrêtée. Aucune navigation vocale ni recalcul automatique.")
        Text("Calcul ou recalcul : services distants, réseau requis. Un parcours enregistré reste consultable sans recalcul.")
        Text("Altitude : profil déjà conservé consultable ; ajout d’altitudes manquantes via service distant.")
    }
}

/** D46: map background preference is independent from voluntary GPS activation. */
internal fun outdoorOnlineAllowed(online:Boolean,privateViewport:Boolean,liveTilesConsent:Boolean):Boolean =
    online && (!privateViewport || liveTilesConsent)

/** The dashboard deliberately excludes route geometry. Read only this page and the open expedition. */
internal suspend fun readOutdoorRoutes(repo: Repository, pageIds: List<String>, referencedIds: Set<String>): List<RunningRoute> =
    (pageIds + referencedIds).distinct().mapNotNull { repo.route(it) }

/** Ce que la base locale « Données détaillées » sait autour d'un point ; null tant que la lecture n'est pas faite ou hors couverture. */
@Composable
private fun localFactsAt(vm: AppModel, point: GeoPoint): androidx.compose.runtime.State<com.programmesport.osmdata.LocalFacts?> =
    androidx.compose.runtime.produceState<com.programmesport.osmdata.LocalFacts?>(null, point) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { vm.osmModules.index.facts(point) }.getOrNull() }
    }

/** Recette S21+ : dire pourquoi un lieu cherché ne suffit pas, et quel point toucher. Sans lieu en attente : la consigne seule. */
internal fun pickOnMapNoticeFr(place: PlaceResult?, stop: Boolean, venue: Boolean): String {
    place ?: return "Touche la carte pour placer le point"
    val commune = place.ignType == "municipality" || place.kind == "commune" || "commune" in place.categories
    val what = when {
        commune -> "une commune entière"
        place.ignType == "street" -> "une rue entière"
        place.ignType == "locality" -> "un lieu-dit étendu"
        else -> "une zone"
    }
    val target = if (venue) "le terrain exact" else if (stop) "l'étape exacte" else "le départ exact"
    return "« ${place.label.substringBefore(" — ").substringBefore(",").trim()} » désigne $what, pas un point précis. Touche la carte pour placer $target."
}

package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.launch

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
    /** Parcours enregistré à afficher dès l'ouverture (recherche globale) : le même chemin que « Mes parcours prévus ». */
    openSavedRouteId: String? = null,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val offline by offlineController.state.collectAsStateWithLifecycle()
    val location = rememberOutdoorLocationSession()
    var trackingRoute by remember(state.selected?.id) { mutableStateOf(false) }
    var liveTilesConsent by remember { mutableStateOf(false) }
    // Stopping GPS doesn't make the retained camera centre public again.
    var privateViewport by remember { mutableStateOf(false) }
    var progress by remember(state.selected, location.state, trackingRoute) { mutableStateOf<OutdoorRouteProgress?>(null) }
    LaunchedEffect(state.selected,location.state,trackingRoute) {
        if(trackingRoute)progress=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            OutdoorProgress.calculate(state.selected,location.state.fix,
                android.os.SystemClock.elapsedRealtimeNanos(),location.state.permission)
        }
    }
    LaunchedEffect(Unit) { offlineController.refresh() }
    LaunchedEffect(state.selected) { offlineController.select(state.selected) }
    val pageScroll = rememberScrollState()
    // Ancres de défilement (Outdoor 2027) : la planification et les cartes hors ligne sont sous la carte et le parcours.
    var planY by remember { mutableIntStateOf(0) }
    var offlineY by remember { mutableIntStateOf(0) }
    // Un parcours choisi, calculé ou rouvert s'affiche sur la carte, en haut : on y remonte.
    LaunchedEffect(state.selected?.id) { if (state.selected != null) pageScroll.animateScrollTo(0) }
    val uiScope = rememberCoroutineScope()
    var savedOffset by rememberSaveable {mutableIntStateOf(0)}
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
    var query by rememberSaveable { mutableStateOf("") }
    var lat by rememberSaveable {
        mutableStateOf(snapshot.settings.departure?.lat?.toString() ?: "")
    }
    var lon by rememberSaveable {
        mutableStateOf(snapshot.settings.departure?.lon?.toString() ?: "")
    }
    var startLabel by rememberSaveable { mutableStateOf(snapshot.settings.departureLabel ?: "") }
    var venueLat by rememberSaveable { mutableStateOf("") }
    var venueLon by rememberSaveable { mutableStateOf("") }
    var venueLabel by rememberSaveable { mutableStateOf("") }
    var searchingVenue by rememberSaveable { mutableStateOf(false) }
    var shape by rememberSaveable { mutableStateOf("GENERATED_LOOP") }
    var stopsJson by rememberSaveable { mutableStateOf("[]") }
    val stops=remember(stopsJson) { Codec.json.decodeFromString<List<RouteWaypoint>>(stopsJson) }
    var searchingStop by rememberSaveable { mutableStateOf<Int?>(null) }
    var editingStopId by rememberSaveable { mutableStateOf<String?>(null) }
    var undoStopsJson by rememberSaveable { mutableStateOf<String?>(null) }
    var originWaypointId by rememberSaveable { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var suggestions by rememberSaveable { mutableStateOf(false) }
    var searchAround by rememberSaveable { mutableStateOf(true) }
    var pickOnMap by rememberSaveable { mutableStateOf(false) }
    var online by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf("EASY") }
    var travel by rememberSaveable { mutableStateOf("RUN") }
    // Ouvrir un parcours enregistré : une seule recette, pour la liste et pour la recherche globale.
    fun showSavedRoute(id: String) = vm.run {
        val route=requireNotNull(vm.repo.route(id)) {"Ce parcours n’est plus disponible."}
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
        controller.showSaved(route)
    }
    var openedSavedRoute by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openSavedRouteId) {
        if (openSavedRouteId != null && openedSavedRoute != openSavedRouteId) { openedSavedRoute = openSavedRouteId; showSavedRoute(openSavedRouteId) }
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
    val special = mode in setOf("INTERVALS", "SHUTTLE")
    val origin =
        decimal(lat)?.let { a -> decimal(lon)?.let { b -> GeoPoint(a, b).takeIf { it.valid() } } }
    val venue =
        decimal(venueLat)?.let { a ->
            decimal(venueLon)?.let { b -> GeoPoint(a, b).takeIf { it.valid() } }
        }
    fun invalidate() {
        controller.invalidate()
        localError = null
    }
    fun commitStops(change: RouteWaypointChange) {
        if (change.before == change.after) return
        stopsJson = Codec.json.encodeToString(change.after)
        undoStopsJson = Codec.json.encodeToString(change)
        searchingStop = null; editingStopId = null
        invalidate()
    }
    fun choose(point: GeoPoint, label: String) {
        if (searchingStop != null) {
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
            lat = point.lat.toString(); lon = point.lon.toString(); startLabel = label
        }
        pickOnMap = false
    }
    LaunchedEffect(query,suggestions,searchAround,searchingStop,searchingVenue) {
        if(suggestions && query.trim().length in 3..200) {
            kotlinx.coroutines.delay(600)
            controller.search(query,searchingVenue,if(searchAround)origin else null,autocomplete=true)
        }
    }
    val importer =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importGpx(uri, TravelMode.valueOf(travel))
        }
    val protectedExport=rememberProtectedAction {vm.exportPreparedRoute(null);vm.message.value=it}
    val export =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/gpx+xml")
        ) { uri ->
            if(uri==null) vm.exportPreparedRoute(null)
            else protectedExport.request("Exporter les coordonnées du parcours GPX") {vm.exportPreparedRoute(uri)}
        }
    Column(Modifier.fillMaxSize()) {
        TextButton(
            onBack,
            Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("return-from-routes"),
        ) {
            Text("← $returnLabel")
        }
        Page("Carte et parcours", "À ciel ouvert · préparez votre prochaine sortie", scrollState = pageScroll) {
            SignatureSurface(SignatureTone.AURORA) {
                Text("OUTDOOR",style=MaterialTheme.typography.labelLarge)
                Text(state.selected?.name ?: "Choisissez votre horizon.",style=MaterialTheme.typography.headlineLarge)
                Text(state.selected?.let { "${number(it.distanceM/1000)} km · ${travelModes.getValue(it.travel.name)}" } ?: "Une boucle près de vous, une traversée ou un trek par étapes.",style=MaterialTheme.typography.bodyLarge)
            }
            // Outdoor 2027 (recette Galaxy 0.46) : la carte au centre, puis le parcours choisi et ce qu’il faut savoir avant de partir ;
            // la planification vient ensuite. Ordre décidé par Claude (Experience) ; la carte elle-même reste celle de Work.
            Panel("Carte") {
                OutdoorLocationControls(location.state,location.requested,
                    onActivate={privateViewport=true;liveTilesConsent=false;location.activate()},
                    onStop={trackingRoute=false;liveTilesConsent=false;location.stop()},
                    onRetry=location.retry,progress=progress,
                    onOpenAppSettings=location.openAppSettings,onOpenLocationSettings=location.openLocationSettings,
                    settingsError=location.settingsError)
                if(state.selected!=null) {
                    OutlinedButton(onClick={
                        trackingRoute=!trackingRoute
                        if(trackingRoute && !location.requested) {privateViewport=true;liveTilesConsent=false;location.activate()}
                    },modifier=Modifier.fillMaxWidth().testTag("outdoor-track-route")) {
                        Text(if(trackingRoute) "Arrêter le suivi du parcours" else "Suivre ce parcours")
                    }
                    if(trackingRoute)Text("Progression locale sur le tracé sélectionné · profil synchronisé lorsque la position est fiable. Aucun recalcul ou enregistrement GPS automatique.",style=MaterialTheme.typography.bodySmall)
                    if(trackingRoute && progress?.reliable!=true)Text("Profil en consultation : synchronisation de la position suspendue.",style=MaterialTheme.typography.bodySmall)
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
                if(privateViewport && !liveTilesConsent) {
                    Text("La carte peut montrer votre position, même après l’arrêt du suivi. Les fonds en ligne sont suspendus : leurs requêtes de tuiles révèlent la zone affichée à IGN / OpenStreetMap.",style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("outdoor-live-network-paused"))
                    Secondary("Autoriser les fonds IGN / OSM autour de ma position") {liveTilesConsent=true;online=true}
                } else if (!online) WideButton("Afficher la carte en ligne") { online = true }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        {
                            searchingVenue = false
                            searchingStop = null
                            pickOnMap = true
                            online = true
                        },
                        Modifier.weight(1f),
                    ) {
                        Text("Placer le départ")
                    }
                    if (online)
                        OutlinedButton(
                            {
                                online = false
                                liveTilesConsent=false
                                pickOnMap = false
                            },
                            Modifier.weight(1f),
                        ) {
                            Text("Couper les fonds en ligne")
                        }
                }
                if (pickOnMap)
                    Text(
                        "Touchez la carte pour placer ${if(searchingStop!=null) "l’étape" else if(searchingVenue) "le terrain" else "le départ"}. Glissez pour déplacer ; pincez à deux doigts ou utilisez + et − pour zoomer."
                    )
                NativeRouteMap(
                    state.selected?.takeIf { it.imported }?.origin ?: origin,
                    state.selected,
                    if (special) venue else null,
                    outdoorOnlineAllowed(online,privateViewport,liveTilesConsent) && !offline.busy,
                    if (pickOnMap)
                        { point ->
                            choose(
                                point,
                                if (searchingStop!=null) "Étape choisie sur la carte" else if (searchingVenue) "Terrain choisi sur la carte"
                                else "Départ choisi sur la carte",
                            )
                        }
                    else null,
                    alternatives = state.routes,
                    offlineManifest = offline.manifest?.takeUnless { offline.outdated },
                    offlineView = offline.viewport,
                    onOfflineViewport = offlineController::viewport,
                    inspectedPoint = inspectedRoutePoint,
                    onInspectPoint = { inspectedRoutePoint=it },
                    location=location.state,locationEnabled=location.requested,privateViewport=privateViewport,
                )
            }
            if (state.routes.isNotEmpty())
                Panel(
                    if (state.routes.any { it.imported }) "Traces du fichier GPX"
                    else "Parcours proposés"
                ) {
                    state.routes.forEach { r ->
                        OutlinedButton(
                            { controller.select(r) },
                            Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(
                                "${if(state.selected?.id==r.id) "✓ " else ""}${r.name} · ${number(r.distanceM/1000)} km"
                            )
                        }
                    }
                    Empty(
                        "${state.routes.size} parcours disponibles. Une boucle automatique essaie 5 orientations ; un parcours par étapes respecte leur ordre. Les tracés distincts des relances s’ajoutent à la liste. Ils restent proposés tant que les paramètres ne changent pas. Enregistrez ceux à conserver après fermeture."
                    )
                    TextButton({ controller.invalidate() }) {
                        Text("Effacer les propositions")
                    }
                }
            // Outdoor 2027 (OUTDOOR-2027) : le parcours choisi comme objet — faits vrais, tronçons, hors ligne,
            // suivi, profil-instrument dont le curseur est partagé avec la carte (inspectedRoutePoint).
            if (state.selected != null || state.segments.isNotEmpty()) {
                val offlineCoverage = when {
                    offline.busy -> com.programmesport.experience.outdoor.OfflineCoverage.DOWNLOADING
                    offline.error != null -> com.programmesport.experience.outdoor.OfflineCoverage.FAILED
                    offline.manifest == null -> com.programmesport.experience.outdoor.OfflineCoverage.NONE
                    offline.outdated -> com.programmesport.experience.outdoor.OfflineCoverage.OUTDATED
                    else -> com.programmesport.experience.outdoor.OfflineCoverage.CURRENT
                }
                // Le profil coûte O(points) (un GPX importé peut en avoir 20 000) : calculé hors du fil principal.
                val profileCalc = computed(state.selected) { state.selected?.let(com.programmesport.experience.outdoor.OutdoorScenes::profile) }
                // Relief et praticabilité par segment (route-safety-v2, avec le résumé de terrain reçu) : O(points), hors du fil principal.
                val readings = computed(state.selected, profileCalc.value) {
                    state.selected?.let { r -> val p = profileCalc.value
                        p?.let(com.programmesport.experience.outdoor.OutdoorRelief::scene) to com.programmesport.experience.outdoor.OutdoorConfidence.scene(r, p?.totalM ?: r.distanceM) }
                }
                val outdoorScene = remember(state.selected, state.segments, state.loading, offlineCoverage, trackingRoute, progress, location.state, profileCalc.value) {
                    com.programmesport.experience.outdoor.OutdoorScenes.route(com.programmesport.experience.outdoor.OutdoorInputs(
                        state.selected, state.segments, computing = state.loading, offline = offlineCoverage, location = location.state,
                        tracking = trackingRoute, progress = progress), profileCalc.value)
                }
                val cursor = remember(outdoorScene.profile, inspectedRoutePoint) {
                    outdoorScene.profile?.let { p -> inspectedRoutePoint?.let { com.programmesport.experience.outdoor.OutdoorScenes.nearest(p, it) } }
                }
                val relief = readings.value?.first
                val confidence = readings.value?.second
                val preparation = remember(outdoorScene, relief, confidence, profileCalc.value) {
                    com.programmesport.experience.outdoor.OutdoorPreparation.scene(com.programmesport.experience.outdoor.PrepInputs(
                        com.programmesport.experience.outdoor.OutdoorInputs(state.selected, state.segments, offline = offlineCoverage),
                        profileCalc.value, relief, confidence, java.time.Instant.now()))
                }
                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                OutdoorRoute2027(outdoorScene, cursor,
                    onCursor = { inspectedRoutePoint = it.point },
                    onSelectLeg = { controller.selectSegment(it) },
                    onRevisitSteps = { uiScope.launch { pageScroll.animateScrollTo(planY) } },
                    onSave = state.selected?.let { r -> { vm.save("route", r.id, Codec.json.encodeToString(r), r.computedAt) } },
                    onExport = state.selected?.let { r -> { vm.prepareRouteExport(r); export.launch("programme-sport-parcours.gpx") } },
                    terrain = {
                        state.selected?.let { r ->
                            // Les montées et la pente la plus raide sont lues par le relief 2027 ; l'ancien résumé ne sert qu'à défaut.
                            if (r.elevationProfile.isNotEmpty() && relief == null) RouteSlopeSummary(r.elevationProfile)
                            RouteTerrainDetails(r)
                        }
                    },
                    extras = {
                        state.selected?.let { r ->
                            r.notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                            if (r.travel == TravelMode.BIKE && !r.imported)
                                TextButton({ uriHandler.openUri("https://www.openstreetmap.org/copyright") }) { Text("Crédits OpenStreetMap ↗") }
                        }
                    },
                    confidence = confidence, relief = relief, preparation = preparation,
                    onPrepare = { item ->
                        when (item.action) {
                            com.programmesport.experience.outdoor.PrepAction.DOWNLOAD_OFFLINE -> uiScope.launch { pageScroll.animateScrollTo(offlineY) }
                            com.programmesport.experience.outdoor.PrepAction.RECALCULATE, com.programmesport.experience.outdoor.PrepAction.SET_PACE ->
                                uiScope.launch { pageScroll.animateScrollTo(planY) }
                            com.programmesport.experience.outdoor.PrepAction.EXPORT_GPX -> state.selected?.let { r -> vm.prepareRouteExport(r); export.launch("programme-sport-parcours.gpx") }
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
            if(!special) RouteWaypointsEditor(shape,stops,startLabel,
                onShape={shape=it;searchingStop=null;editingStopId=null;invalidate()},
                onStops={commitStops(RouteWaypointEdits.change(stops,it))},
                onAdd={index,map->
                    searchingStop=index;editingStopId=null;searchingVenue=false;query="";pickOnMap=map
                    if(map)online=true
                    uiScope.launch { pageScroll.animateScrollTo(if(map) 0 else planY) }
                },onEdit={id ->
                    val at=stops.indexOfFirst { it.id==id }
                    if(at>=0) { editingStopId=id;searchingStop=at;searchingVenue=false;query=stops[at].label;pickOnMap=false
                        uiScope.launch { pageScroll.animateScrollTo(planY) } }
                },onUndo=if(undoStopsJson==null)null else {
                    { val restored=runCatching { Codec.json.decodeFromString<RouteWaypointChange>(undoStopsJson!!).undo(stops) }
                        undoStopsJson=null
                        restored.fold(onSuccess={ stopsJson=Codec.json.encodeToString(it)
                            searchingStop=null;editingStopId=null;pickOnMap=false;invalidate() },
                            onFailure={ vm.message.value="Cette annulation n’est plus disponible ; les étapes sont conservées." }) }
                },onReverse=if(origin==null || stops.isEmpty())null else {
                    {
                        val last=stops.last()
                        val reversed=stops.dropLast(1).reversed()+RouteWaypoint(originWaypointId,startLabel.ifBlank { "Départ initial" },origin)
                        lat=last.point.lat.toString();lon=last.point.lon.toString();startLabel=last.label;originWaypointId=last.id;undoStopsJson=null;editingStopId=null
                        stopsJson=Codec.json.encodeToString(reversed);searchingStop=null;invalidate()
                    }
                })
            val searchingArrival=shape in setOf("ORDERED","POINT_TO_POINT") && searchingStop!=null && stops.isEmpty()
            Panel(if(searchingArrival) "Chercher l’arrivée" else if(searchingStop!=null) "Chercher l’étape ${searchingStop!!+1}" else if (searchingVenue) "Chercher un terrain par son nom" else "Point de départ") {
                Text(
                    if (startLabel.isBlank())
                        "Choisissez votre départ ; aucune adresse n’est présumée."
                    else startLabel
                )
                if (searchingVenue || searchingStop!=null) Secondary("Revenir au point de départ") {
                    searchingStop=null;editingStopId=null;pickOnMap=false
                    searchingVenue = false
                    query = ""
                    controller.cancel()
                }
                Field(
                    if (searchingVenue) "Nom du terrain et commune" else "Commune, lac, sommet, refuge ou adresse",
                    query,
                    { query = it },
                    "Ex. : Lac Sainte-Anne, Ceillac",
                )
                Empty(
                    "Recherche et calcul en ligne : l’adresse recherchée et les points du trajet sont envoyés à l’IGN à pied, à BRouter à vélo (données OpenStreetMap). Le fond choisi est fourni par l’IGN ou OpenStreetMap. Aucune donnée d’entraînement n’est envoyée."
                )
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("Suggestions en ligne pendant la saisie",Modifier.weight(1f))
                    Switch(suggestions,{suggestions=it})
                }
                if(origin!=null) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("Privilégier les lieux près du départ",Modifier.weight(1f))
                    Switch(searchAround,{searchAround=it})
                }
                WideButton(
                    if(searchingArrival) "Rechercher l’arrivée" else if(searchingStop!=null) "Rechercher cette étape" else if (searchingVenue) "Rechercher le terrain" else "Rechercher le départ",
                    !state.loading,
                ) {
                    localError = null
                    controller.search(query, searchingVenue,if(searchAround)origin else null)
                }
                if (!special || !searchingVenue) state.places.forEach { place ->
                    FeatureTile(place.label,place.kind.orEmpty()) { choose(place.point, place.label) }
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
                            lon = it
                            startLabel = "Départ saisi"
                            invalidate()
                        },
                        keyboardType = KeyboardType.Text,
                    )
                }
                if (origin != null) {
                    Secondary("Conserver ce départ sur l’appareil") {
                        vm.save(
                            "settings",
                            "preferences",
                            Codec.json.encodeToString(
                                snapshot.settings.copy(
                                    departure = origin,
                                    departureLabel = startLabel,
                                )
                            ),
                        )
                    }
                    if (snapshot.settings.departure != null)
                        TextButton({
                            vm.save(
                                "settings",
                                "preferences",
                                Codec.json.encodeToString(
                                    snapshot.settings.copy(departure = null, departureLabel = null)
                                ),
                            )
                        }) {
                            Text("Oublier le départ mémorisé")
                        }
                }
            }
            Panel("Quelle sortie ?") {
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
                    else "Facultative : laissez vide si vous ne souhaitez pas estimer la durée."
                )
                Empty(
                    "Le temps annoncé dépend de cette allure ; relief, feux, pauses et conditions peuvent le modifier."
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
                            "Choisissez une surface plane, régulière et dégagée. Mesurez deux lignes espacées de 20 m avec un outil adapté et prévoyez de la place au-delà. Une carte ou le GPS ne certifie pas cette mesure."
                        )
                    else
                        Text(
                            "Repérez une piste ou une portion régulière permettant les répétitions prévues, sans interruption fréquente. Vérifiez l’accès et l’état du sol sur place."
                        )
                    Text(if (venueLabel.isBlank()) "Aucun terrain choisi" else venueLabel)
                    Empty("Pas besoin de connaître un parc : choisissez d’abord votre adresse ou votre commune comme départ, puis recherchez les équipements alentour.")
                    WideButton("Trouver des terrains autour du départ", !state.loading && origin != null) {
                        searchingVenue = true
                        pickOnMap = false
                        localError = null
                        controller.nearbyVenues(origin!!)
                    }
                    Empty("Stades et salles recensés à moins de 5 km à vol d’oiseau. Liste non exhaustive ; ouverture au public, sol et espace de 20 m non garantis. Le point choisi est envoyé à l’IGN à votre demande.")
                    if (searchingVenue) state.places.forEach { place ->
                        FeatureTile(place.label,
                            listOfNotNull(place.city, origin?.let { "${number(RouteMath.distance(it, place.point) / 1000)} km à vol d’oiseau" }).joinToString(" · ")) {
                            choose(place.point, place.label)
                            searchingVenue = false
                            query = ""
                        }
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
                        online = true
                        uiScope.launch { pageScroll.animateScrollTo(0) }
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
            RouteSearchStatus(state, controller::cancel, controller::retry)
            WideButton(
                if (special) "Calculer l’accès aller-retour"
                else if(shape!="GENERATED_LOOP") "Calculer ce parcours par étapes"
                else if (state.routes.isEmpty()) "Proposer des boucles"
                else "Chercher d’autres boucles",
                !state.loading,
            ) {
                try {
                    val start = requireNotNull(origin) { "Choisissez le départ avant le calcul" }
                    val inputPace = if (travel == "WALK") walkPace else paceText
                    val pace =
                        if (travel == "BIKE" || inputPace.isBlank()) null
                        else PaceInput.parseMinutes(inputPace, TravelMode.valueOf(travel))
                    val chosenVenue =
                        if (special)
                            requireNotNull(venue) { "Choisissez aussi le terrain d’entraînement" }
                        else null
                    val request =
                        RouteRequest(
                            start,
                            RunMode.valueOf(mode),
                            distanceM =
                                if (!special && shape=="GENERATED_LOOP" && doseMode == "distance")
                                    requireNotNull(decimal(kilometres)) {
                                        "Renseignez une distance en kilomètres"
                                    } * 1000
                                else null,
                            durationSeconds =
                                if (!special && shape=="GENERATED_LOOP" && doseMode == "time")
                                    (requireNotNull(decimal(minutes)) {
                                            "Renseignez une durée en minutes"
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
                    online = true
                    controller.calculate(request)
                    seed++
                } catch (e: Exception) {
                    localError =
                        e.message?.takeIf {
                            !it.startsWith("Failed requirement") &&
                                !it.startsWith("For input string") &&
                                !it.startsWith("Required value")
                        } ?: "Vérifiez les nombres ; l’allure se renseigne en minutes par km."
                }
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
            Empty(
                "Le GPX contient un tracé, pas le fond de carte. Import et consultation des traces fonctionnent hors ligne."
            )
            RouteOfflineCapabilities()
            Box(Modifier.onGloballyPositioned { offlineY = it.positionInParent().y.toInt() })
            OfflineMapPanel(offline,offlineController) { route->
                lat=route.origin.lat.toString();lon=route.origin.lon.toString()
                shape=route.shape.name;stopsJson=Codec.json.encodeToString(route.waypoints)
                mode=route.mode.name;travel=route.travel.name;startLabel="Départ du parcours enregistré"
                controller.showSaved(route);uiScope.launch { pageScroll.animateScrollTo(0) }
            }
        }
    }
}

@Composable
fun RouteSearchStatus(state: PlannerState, onCancel: () -> Unit, onRetry: () -> Unit) {
    state.error?.let { message->
        Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.errorContainer,modifier=Modifier.fillMaxWidth()) {
            Text(message,Modifier.padding(16.dp),style=MaterialTheme.typography.bodyMedium)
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
                "Vous pouvez déjà consulter les parcours ci-dessous ou arrêter la recherche pour les conserver."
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

/** Each call handles one connected segment. A tap selects an existing profile sample;
 * no interpolated altitude is presented as an observation. */
@Composable
internal fun ElevationChart(points: List<GeoPoint>,selectedPoint: GeoPoint? = null,onPoint: (GeoPoint)->Unit = {}) {
    val profile=remember(points) {
        if(points.size<2 || points.any { it.elevation?.isFinite()!=true })null else {
            var distance=0.0
            points.mapIndexed { index,point->
                if(index>0)distance+=RouteMath.distance(points[index-1],point)
                distance to point
            }
        }
    } ?: return
    var selected by remember(points) { mutableIntStateOf(-1) }
    val feedback=LocalHapticFeedback.current
    val haptics=LocalSportHaptics.current
    fun select(index:Int) {
        if(selected!=index && haptics)feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        selected=index;onPoint(profile[index].second)
    }
    LaunchedEffect(selectedPoint,profile) {
        if(selectedPoint!=null) {
            val index=profile.indices.minBy {RouteMath.distance(profile[it].second,selectedPoint)}
            if(RouteMath.distance(profile[index].second,selectedPoint)<25.0)selected=index
        }
    }
    val low=remember(profile) { profile.minOf { it.second.elevation!! } }
    val high=remember(profile) { profile.maxOf { it.second.elevation!! } }
    val range=(high-low).coerceAtLeast(10.0)
    val total=profile.last().first.coerceAtLeast(1.0)
    val ink=MaterialTheme.colorScheme.primary
    Text("Profil de relief estimé · ${low.roundToInt()} à ${high.roundToInt()} m",style=MaterialTheme.typography.labelMedium)
    Canvas(Modifier.fillMaxWidth().height(150.dp).testTag("route-elevation-inspect")
        .pointerInput(profile) { detectTapGestures { at->
            val target=(at.x/size.width.coerceAtLeast(1)).coerceIn(0f,1f)*total
            select(profile.indices.minBy { abs(profile[it].first-target) })
        } }
        .pointerInput(profile) { detectHorizontalDragGestures {change,_->change.consume();val target=(change.position.x/size.width.coerceAtLeast(1)).coerceIn(0f,1f)*total;select(profile.indices.minBy {abs(profile[it].first-target)})} }
        .semantics { contentDescription="Profil altimétrique estimé, ${profile.size} points ; détails accessibles par les boutons précédent et suivant." }) {
        fun at(i:Int)=Offset((profile[i].first/total*size.width).toFloat(),
            (size.height-8-(profile[i].second.elevation!!-low)/range*(size.height-16)).toFloat())
        val path=Path().apply {moveTo(at(0).x,at(0).y);profile.indices.drop(1).forEach {lineTo(at(it).x,at(it).y)} }
        val area=Path().apply {addPath(path);lineTo(size.width,size.height);lineTo(0f,size.height);close()}
        drawPath(area,Brush.verticalGradient(listOf(ink.copy(alpha=.25f),ink.copy(alpha=.02f))))
        drawPath(path,ink,style=Stroke(3.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round,join=androidx.compose.ui.graphics.StrokeJoin.Round))
        if(selected>=0) {
            drawLine(ink.copy(alpha=.28f),Offset(at(selected).x,0f),Offset(at(selected).x,size.height),1.dp.toPx())
            drawCircle(ink.copy(alpha=.18f),9.dp.toPx(),at(selected));drawCircle(Color.White,5.dp.toPx(),at(selected));drawCircle(ink,3.dp.toPx(),at(selected))
        }
    }
    Text("Touchez le profil pour un point existant. Altitude du fichier ou du modèle de terrain, pas une mesure live ni une garantie de praticabilité.",style=MaterialTheme.typography.bodySmall)
    if(selected>=0) {
        val (distance,point)=profile[selected]
        Text("Point ${selected+1} / ${profile.size} · ${number(distance/1000)} km depuis le début de ce segment · ${number(point.elevation!!)} m",Modifier.testTag("route-elevation-point"))
        Text("Coordonnées du point : ${point.lat}, ${point.lon}",style=MaterialTheme.typography.bodySmall)
    }
    Row(Modifier.fillMaxWidth()) {
        TextButton(enabled=selected>0,onClick={select(selected-1)},modifier=Modifier.weight(1f)) { Text("Point précédent") }
        TextButton(enabled=selected<profile.lastIndex,onClick={select(selected+1)},modifier=Modifier.weight(1f)) { Text(if(selected<0)"Inspecter les points" else "Point suivant") }
    }
}

@Composable internal fun RouteOfflineCapabilities() {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick={open=!open}) { Text("Que reste-t-il disponible sans réseau ?") }
    if(open) {
        Text("Trace enregistrée / GPX : consultable localement, segments conservés.")
        Text("Fond cartographique de la zone téléchargée : carte vectorielle IGN, courbes et POI dans la couverture affichée, détails conservés au zoom. Les tuiles déjà consultées hors de cette zone restent un simple cache sans garantie.")
        Text("Position GPS et guidage : Ma position fonctionne localement lorsque vous l’activez et que la localisation Android est disponible. Position approximative, ancienne ou peu précise : progression fiable indisponible. Écran fermé ou en pause : acquisition arrêtée. Aucune navigation vocale ni recalcul automatique.")
        Text("Calcul ou recalcul : services distants, réseau requis. Un parcours enregistré reste consultable sans recalcul.")
        Text("Altitude : profil déjà conservé consultable ; ajout d’altitudes manquantes via service distant.")
    }
}

/** Online map consent predating GPS cannot silently authorize revealing a live viewport. */
internal fun outdoorOnlineAllowed(online:Boolean,privateViewport:Boolean,liveTilesConsent:Boolean):Boolean =
    online && (!privateViewport || liveTilesConsent)

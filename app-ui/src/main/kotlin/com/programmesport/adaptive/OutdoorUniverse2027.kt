package com.programmesport.adaptive

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.programmesport.Activity
import com.programmesport.GeoPoint
import com.programmesport.OfflineMapFeature
import com.programmesport.OfflineMapLayer
import com.programmesport.RunningRoute
import com.programmesport.experience.outdoor.AdventureBook2027
import com.programmesport.experience.outdoor.Adventure
import com.programmesport.experience.outdoor.Expedition
import com.programmesport.experience.outdoor.AdventureResult
import com.programmesport.experience.outdoor.AltitudeCorridor2027
import com.programmesport.experience.outdoor.AltitudeGrid
import com.programmesport.experience.outdoor.DayRole
import com.programmesport.experience.outdoor.DayStatus
import com.programmesport.experience.outdoor.GearSlot
import com.programmesport.experience.outdoor.Expedition2027
import com.programmesport.experience.outdoor.ExpeditionKind
import com.programmesport.experience.outdoor.ExpeditionResult
import com.programmesport.experience.outdoor.NoteAnchor
import com.programmesport.experience.outdoor.NoteAnchorKind
import com.programmesport.experience.outdoor.OfflineHint
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import com.programmesport.experience.outdoor.OutingSignal
import com.programmesport.experience.outdoor.RouteOffer
import com.programmesport.experience.outdoor.SourcedContour
import com.programmesport.experience.outdoor.StopKind
import com.programmesport.experience.outdoor.Terrain2027
import com.programmesport.experience.outdoor.TerrainCamera
import com.programmesport.experience.outdoor.TerrainInput
import com.programmesport.outing.SampleUse
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class TraceChoice(val id: String, val title: String)

internal fun contoursFrom(features: List<OfflineMapFeature>): List<SourcedContour> =
    features.filter { it.layer == OfflineMapLayer.CONTOURS && it.altitudeM != null && it.paths.any { path -> path.size > 1 } }
        .map { feature ->
            SourcedContour(feature.id, feature.altitudeM!!, feature.paths.flatten(), "Courbe du paquet hors ligne déjà ouvert")
        }

/** Lecture seule des traces. N'ouvre pas le GPS et ne charge pas une sortie dans l'enregistreur. */
internal fun traceChoices(store: com.programmesport.outing.OutingStore): List<TraceChoice> =
    store.ids().mapNotNull { id -> runCatching { store.metadata(id) }.getOrNull() }.map { TraceChoice(it.id, it.title) }

internal fun traceLines(store: com.programmesport.outing.OutingStore, id: String): List<List<GeoPoint>> {
    val points = runCatching { store.readJournal(id) }.getOrDefault(emptyList())
        .filter { it.use == SampleUse.ACCEPTED || it.use == SampleUse.STILL }
        .map { GeoPoint(it.lat, it.lon) }
    return if (points.size > 1) listOf(points) else emptyList()
}

private enum class UniversePage { HOME, EXPEDITION, DAY, ROADBOOK, TERRAIN, JOURNAL, ADVENTURE }

@Composable
internal fun OutdoorUniverseHost(
    routes: List<RunningRoute>,
    activities: List<Activity>,
    traces: List<TraceChoice>,
    offline: (String) -> OfflineHint,
    contours: List<SourcedContour>,
    store: OutdoorUniverseStore,
    onClose: () -> Unit,
    onPrepareOffline: (RunningRoute) -> Unit,
    onShowOnMap: (String) -> Unit,
    loadTraceLines: (String) -> List<List<GeoPoint>> = { emptyList() },
    coverageAreas: (String) -> Int? = { null },
    altitude: (String) -> AltitudeGrid? = { null },
    outingSignal: (String) -> OutingSignal = { OutingSignal.ABSENT },
    onBindOffline: (RunningRoute) -> Unit = {},
    places: List<OfflineMapFeature> = emptyList(),
    onShowTrace: (String) -> Unit = {},
    onShowPlace: (Double, Double) -> Unit = { _, _ -> },
    onRoutesNeeded: (Set<String>) -> Unit = {},
    routeChoicesControls: @Composable () -> Unit = {},
    onSearchOsm: (suspend (com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse)? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    val loadedIndex = remember(revision) { runCatching { store.index() } }
    val index = loadedIndex.getOrNull() ?: OutdoorUniverseStore.Index(emptyList(), emptyList(), 0)
    var page by remember { mutableStateOf(UniversePage.HOME) }
    var expeditionId by remember { mutableStateOf<String?>(null) }
    var pendingCreation by remember { mutableStateOf<Expedition?>(null) }
    var dayId by remember { mutableStateOf<String?>(null) }
    var adventureKey by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var statement by remember { mutableStateOf<String?>(null) }
    var relief by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf(TerrainCamera()) }
    var selectedPart by remember { mutableStateOf<String?>(null) }
    var selectedDistance by remember { mutableStateOf<Double?>(null) }
    var pendingPhotoAdventure by remember { mutableStateOf<String?>(null) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    var backupBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingBackupPassword by remember { mutableStateOf(CharArray(0)) }
    val expedition = index.expeditions.firstOrNull { it.id == expeditionId }
    val neededRoutes = expedition?.days.orEmpty().mapNotNull { it.routeId }.toSet()
    LaunchedEffect(neededRoutes) { onRoutesNeeded(neededRoutes) }
    val day = expedition?.days?.firstOrNull { it.id == dayId }
    val routesById = remember(routes) { routes.associateBy { it.id } }
    val routeIds = remember(routes) { routes.map { it.id } }
    var storedGrids by remember { mutableStateOf<Map<String, AltitudeGrid>>(emptyMap()) }
    LaunchedEffect(routeIds, revision, page) {
        storedGrids = withContext(Dispatchers.IO) {
            routeIds.mapNotNull { id -> runCatching { altitude(id) }.getOrNull()?.let { id to it } }.toMap()
        }
    }
    fun refresh() { revision++ }
    fun writeDocument(action: () -> Unit): Boolean = try {
        action(); error = null; refresh(); true
    } catch (_: Exception) {
        error = "Écriture interrompue. Le brouillon reste affiché ; relisez les données conservées avant de réessayer."
        false
    }
    fun saveExpedition(value: Expedition, after: () -> Unit = {}) {
        if (writeDocument { store.saveExpedition(value) }) after()
    }
    fun saveAdventure(value: Adventure, after: () -> Unit = {}) {
        if (writeDocument { store.saveAdventure(value) }) after()
    }
    fun now() = System.currentTimeMillis()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        val adventureId = pendingPhotoAdventure
        pendingPhotoAdventure = null
        if (uri == null || adventureId == null) return@rememberLauncherForActivityResult
        scope.launch {
            val copy = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { com.programmesport.InputLimits.read(it, OutdoorPhotoIntake.MAX_SOURCE_BYTES) }
                }.getOrNull()?.let { original -> try { OutdoorPhotoIntake.privateCopy(original) } finally { original.fill(0) } }
            }
            val current = runCatching { store.index() }.getOrNull()?.adventures?.firstOrNull { it.id == adventureId }
            if (copy == null || current == null) {
                error = "Cette image n'a pas pu être recopiée. Rien n'a été ajouté."
            } else {
                val added = AdventureBook2027.addPhoto(current, "", now())
                if (added is AdventureResult.Ok) {
                    writeDocument {
                        store.savePhoto(added.adventure.photos.last().id, copy)
                        store.saveAdventure(added.adventure)
                    }
                    copy.fill(0)
                } else error = (added as AdventureResult.Rejected).messageFr
            }
        }
    }
    val exportDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val bytes = backupBytes
        backupBytes = null
        if (uri == null || bytes == null) {
            bytes?.fill(0)
            if (uri == null) backupMessage = "Copie annulée. Rien n'a été écrit."
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val written = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null }.getOrDefault(false)
            }
            bytes.fill(0)
            backupMessage = if (written) "Copie chiffrée écrite à l'endroit choisi. Le mot de passe n'est pas conservé." else "Écriture impossible. Rien n'a été ajouté ailleurs."
        }
    }
    val importDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val password = pendingBackupPassword
        pendingBackupPassword = CharArray(0)
        if (uri == null) {
            password.fill('\u0000')
            backupMessage = "Restauration annulée. Rien n'a été écrit."
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { com.programmesport.InputLimits.read(it, com.programmesport.EncryptedBackup.MAX_BYTES) } ?: return@runCatching "Lecture impossible. Rien n'a été écrit."
                    try {
                        val report = store.restoreEncrypted(bytes, password)
                        "Restauration : ${report.added} ajouté(s), ${report.unchanged} inchangé(s), ${report.conflicts.size} conflit(s). Un contenu différent déjà présent est conservé."
                    } finally {
                        bytes.fill(0)
                    }
                }.getOrElse { "Restauration refusée. Rien n'a été écrasé." }
            }
            password.fill('\u0000')
            backupMessage = message
            refresh()
        }
    }
    fun exportUniverse(password: String) {
        val chars = password.toCharArray()
        if (chars.size !in 12..256) {
            chars.fill('\u0000')
            backupMessage = "Choisissez un mot de passe de 12 à 256 caractères."
            return
        }
        scope.launch {
            val outcome = withContext(Dispatchers.IO) { runCatching { store.exportEncrypted(chars) } }
            chars.fill('\u0000')
            val bytes = outcome.getOrElse {
                backupMessage = it.message ?: "Copie impossible. Rien n'a été écrit."
                return@launch
            }
            backupBytes?.fill(0)
            backupBytes = bytes
            exportDoc.launch("programme-sport-univers.psuniverse")
        }
    }
    fun importUniverse(password: String) {
        val chars = password.toCharArray()
        if (chars.size !in 12..256) {
            chars.fill('\u0000')
            backupMessage = "Choisissez un mot de passe de 12 à 256 caractères."
            return
        }
        pendingBackupPassword.fill('\u0000')
        pendingBackupPassword = chars
        importDoc.launch(arrayOf("application/octet-stream", "*/*"))
    }
    BackHandler {
        when (page) {
            UniversePage.HOME -> onClose()
            UniversePage.DAY -> page = UniversePage.EXPEDITION
            UniversePage.ADVENTURE -> page = UniversePage.JOURNAL
            else -> page = UniversePage.HOME
        }
    }
    val scroll = rememberScrollState()
    LaunchedEffect(page) { scroll.scrollTo(0) }
    Surface(Modifier.fillMaxSize().testTag("ou-host")) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loadedIndex.isFailure) {
                Text("Le carnet ne peut pas être lu. Aucun document n’a été réinitialisé.")
                OutlinedButton({ refresh() }) { Text("Relire le carnet") }
                return@Column
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("ou-error"))
                OutlinedButton({ refresh() }) { Text("Relire les données conservées") }
            }
            routeChoicesControls()
            when (page) {
                UniversePage.HOME -> HomePage(index, onClose, backupMessage, { name, kind, count ->
                    when (val result = pendingCreation?.takeIf { it.name == name.trim() && it.kind == kind && it.days.size == count }
                        ?.let { ExpeditionResult.Ok(it) } ?: Expedition2027.create(name, kind, count, now())) {
                        is ExpeditionResult.Ok -> {
                            pendingCreation = result.expedition
                            saveExpedition(result.expedition) { expeditionId = result.expedition.id; page = UniversePage.EXPEDITION; pendingCreation = null }
                        }
                        is ExpeditionResult.Rejected -> error = result.messageFr
                    }
                }, { id -> expeditionId = id; page = UniversePage.EXPEDITION }, { page = UniversePage.JOURNAL }, ::exportUniverse, ::importUniverse)
                UniversePage.EXPEDITION -> expedition?.let { exp ->
                    ExpeditionPage(exp, routesById, statement, { page = UniversePage.HOME }, { id -> dayId = id; page = UniversePage.DAY }, { id, delta ->
                        when (val moved = Expedition2027.moveDay(exp, id, delta, now())) {
                            is ExpeditionResult.Ok -> { saveExpedition(moved.expedition) }
                            is ExpeditionResult.Rejected -> error = moved.messageFr
                        }
                    }, {
                        val proposal = Expedition2027.propose(exp, routes.map { RouteOffer(it.id, it.name, it.distanceM.takeIf { d -> d.isFinite() && d > 0 }, it.ascentM) }, now())
                        val ok = proposal.result as ExpeditionResult.Ok
                        saveExpedition(ok.expedition) { statement = proposal.statementFr }
                    }, { page = UniversePage.ROADBOOK }, {
                        selectedPart = exp.days.firstOrNull()?.id
                        relief = false
                        page = UniversePage.TERRAIN
                    }, { updated ->
                        saveExpedition(updated)
                    }, {
                        writeDocument {
                            check(store.undoExpedition(exp.id) != null) { "Aucune modification précédente à annuler." }
                        }
                    })
                } ?: Text("Expédition introuvable.")
                UniversePage.DAY -> if (expedition != null && day != null) DayPage(expedition, day, routes, traces, activities, offline, coverageAreas, storedGrids, outingSignal, onPrepareOffline, onShowOnMap, onBindOffline, { page = UniversePage.EXPEDITION }, { updated ->
                    saveExpedition(updated)
                }, { message -> error = message }, {
                    selectedPart = day.id
                    relief = false
                    page = UniversePage.TERRAIN
                }, places, onShowPlace, onSearchOsm) else Text("Journée introuvable.")
                UniversePage.ROADBOOK -> expedition?.let { exp ->
                    val book = Expedition2027.roadbook(exp, routesById, coverageAreas, offline)
                    Text(book.titleFr, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("ou-roadbook").semantics { heading() })
                    Text(book.introFr)
                    book.days.forEach { dayBook ->
                        Text(dayBook.titleFr, style = MaterialTheme.typography.titleMedium)
                        dayBook.lines.forEach { Text(it) }
                    }
                    OutlinedButton({ page = UniversePage.EXPEDITION }, Modifier.heightIn(min = 48.dp)) { Text("Retour à l'expédition") }
                }
                UniversePage.TERRAIN -> {
                    val inputs = (expedition?.days ?: emptyList()).map { item ->
                        TerrainInput(item.id, item.title, item.routeId?.let { routesById[it] })
                    }.ifEmpty { listOf(TerrainInput("libre", "Parcours", routes.firstOrNull())) }
                    val usable = inputs.mapNotNull { input ->
                        val route = input.route ?: return@mapNotNull null
                        AltitudeCorridor2027.matching(route, storedGrids[route.id])
                    }
                    val stale = inputs.count { input ->
                        val route = input.route ?: return@count false
                        val grid = storedGrids[route.id]
                        grid != null && AltitudeCorridor2027.matching(route, grid) == null
                    }
                    val sourced = usable.flatMap { AltitudeCorridor2027.sourced(it) }
                    val holes = usable.sumOf { it.holes }
                    val inputKey = inputs.joinToString("|") { input ->
                        val route = input.route
                        val first = route?.points?.firstOrNull()
                        val last = route?.points?.lastOrNull()
                        "${input.id}:${input.label}:${route?.id}:${route?.points?.size}:${first?.lat?.toBits()}:${last?.lon?.toBits()}:${route?.distanceM?.toBits()}"
                    }
                    val gridKey = usable.joinToString("|") { "${it.routeId}:${it.stamp}:${it.samples.size}:${it.known}" }
                    val contourKey = contours.joinToString("|") { "${it.id}:${it.vertices.size}:${it.altitudeM}" }
                    val model = remember(inputKey, gridKey, contourKey, revision) { Terrain2027.build(inputs, contours, sourced, holes) }
                    val plan = remember(inputKey) { Terrain2027.plan(inputs) }
                    val projected = remember(model, camera) { Terrain2027.project(model, camera) }
                    Text("Relief reçu", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    Text(model.explanationFr, modifier = Modifier.testTag("ou-terrain-explanation"))
                    if (stale > 0) Text("$stale grille(s) enregistrée(s) pour un autre tracé. Elles ne sont pas affichées.", modifier = Modifier.testTag("ou-altitude-stale"))
                    usable.forEach { grid -> Text(grid.summaryFr, modifier = Modifier.testTag("ou-altitude-${grid.routeId}")) }
                    Text(if (relief && model.vertices.isNotEmpty()) "Vue en relief" else "Vue en plan", modifier = Modifier.testTag("ou-view-mode"))
                    ControlRow {
                        OutlinedButton({ relief = false }, Modifier.heightIn(min = 48.dp).testTag("ou-show-2d")) { Text("Carte 2D") }
                        Button({ relief = true }, Modifier.heightIn(min = 48.dp).testTag("ou-show-3d"), enabled = model.vertices.isNotEmpty()) { Text("Voir en relief") }
                    }
                    if (relief && model.vertices.isNotEmpty()) ReliefCanvas(model, projected, camera, selectedPart, selectedDistance, { camera = it })
                    else PlanCanvas(plan, selectedPart, selectedDistance)
                    val yawLabel = "Orientation ${camera.yawDeg.roundToInt()} degrés"
                    val pitchLabel = "Inclinaison ${camera.pitchDeg.roundToInt()} degrés"
                    val zoomLabel = "Zoom ${(camera.zoom * 100).roundToInt()} pour cent"
                    val panLabel = "Déplacement horizontal ${(camera.panX * 100).roundToInt()}"
                    Text(yawLabel, modifier = Modifier.testTag("ou-yaw").semantics { contentDescription = yawLabel })
                    Text(pitchLabel, modifier = Modifier.testTag("ou-pitch").semantics { contentDescription = pitchLabel })
                    Text(zoomLabel, modifier = Modifier.testTag("ou-zoom").semantics { contentDescription = zoomLabel })
                    Text(panLabel, modifier = Modifier.testTag("ou-pan-x").semantics { contentDescription = panLabel })
                    val distanceLabel = selectedDistance?.let { "${it.roundToInt()} m" } ?: "aucun"
                    Text("Repère $distanceLabel", modifier = Modifier.testTag("ou-marker"))
                    ControlRow {
                        OutlinedButton({ camera = camera.rotate(-15.0) }, Modifier.heightIn(min = 48.dp).testTag("ou-yaw-left").semantics { contentDescription = "Tourner à gauche" }) { Text("Tourner à gauche") }
                        OutlinedButton({ camera = camera.rotate(15.0) }, Modifier.heightIn(min = 48.dp).testTag("ou-yaw-right").semantics { contentDescription = "Tourner à droite" }) { Text("Tourner à droite") }
                    }
                    ControlRow {
                        OutlinedButton({ camera = camera.tilt(-8.0) }, Modifier.heightIn(min = 48.dp).testTag("ou-tilt-down").semantics { contentDescription = "Relever" }) { Text("Relever") }
                        OutlinedButton({ camera = camera.tilt(8.0) }, Modifier.heightIn(min = 48.dp).testTag("ou-tilt-up").semantics { contentDescription = "Incliner" }) { Text("Incliner") }
                        OutlinedButton({ camera = camera.zoomBy(1.25) }, Modifier.heightIn(min = 48.dp).testTag("ou-zoom-in").semantics { contentDescription = "Zoomer" }) { Text("Zoomer") }
                        OutlinedButton({ camera = camera.zoomBy(0.8) }, Modifier.heightIn(min = 48.dp).testTag("ou-zoom-out").semantics { contentDescription = "Éloigner" }) { Text("Éloigner") }
                    }
                    ControlRow {
                        OutlinedButton({ camera = camera.pan(-0.2, 0.0) }, Modifier.heightIn(min = 48.dp).testTag("ou-pan-left").semantics { contentDescription = "Déplacer à gauche" }) { Text("Déplacer à gauche") }
                        OutlinedButton({ camera = camera.pan(0.2, 0.0) }, Modifier.heightIn(min = 48.dp).testTag("ou-pan-right").semantics { contentDescription = "Déplacer à droite" }) { Text("Déplacer à droite") }
                        OutlinedButton({ camera = camera.pan(0.0, -0.2) }, Modifier.heightIn(min = 48.dp).testTag("ou-pan-up").semantics { contentDescription = "Déplacer vers le haut" }) { Text("Déplacer vers le haut") }
                        OutlinedButton({ camera = camera.pan(0.0, 0.2) }, Modifier.heightIn(min = 48.dp).testTag("ou-pan-down").semantics { contentDescription = "Déplacer vers le bas" }) { Text("Déplacer vers le bas") }
                    }
                    OutlinedButton({ camera = camera.reset() }, Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Recentrer" }) { Text("Recentrer") }
                    model.features.forEach { feature ->
                        OutlinedButton({
                            selectedPart = feature.partId
                            selectedDistance = (feature.fromM + feature.toM) / 2
                        }, Modifier.heightIn(min = 48.dp).testTag("ou-feature-${feature.id}")) { Text(feature.labelFr) }
                    }
                    model.difficulties.forEach { Text(it.textFr) }
                    expedition?.days?.forEach { item ->
                        OutlinedButton({ selectedPart = item.id }, Modifier.heightIn(min = 48.dp).testTag("ou-part-${item.id}")) { Text(item.title) }
                    }
                    OutlinedButton({ page = if (dayId != null) UniversePage.DAY else UniversePage.EXPEDITION }, Modifier.heightIn(min = 48.dp)) { Text("Retour") }
                }
                UniversePage.JOURNAL -> JournalPage(index, activities, traces.map { it.id }.toSet(), { page = UniversePage.HOME }) { key ->
                    adventureKey = key
                    page = UniversePage.ADVENTURE
                }
                UniversePage.ADVENTURE -> {
                    val scene = AdventureBook2027.timeline(activities, index.adventures, traces.map { it.id }.toSet(), index.expeditions)
                    val line = scene.lived.firstOrNull { it.key == adventureKey || it.adventureId == adventureKey }
                    if (line == null) Text("Aventure introuvable.")
                    else {
                        val traceId = line.traceId
                        var geometry by remember(line.key) { mutableStateOf<List<List<GeoPoint>>?>(null) }
                        LaunchedEffect(line.key, line.tracePresent, traceId) {
                            geometry = if (!line.tracePresent || traceId == null) null
                            else withContext(Dispatchers.IO) { runCatching { loadTraceLines(traceId) }.getOrDefault(emptyList()) }
                        }
                        val view = AdventureBook2027.view(line, geometry)
                        Text(line.titleFr, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("ou-adventure-title").semantics { heading() })
                        Text(if (line.tracePresent && view.geometry == null) "Trace référencée, sans segment affichable. Le parcours prévu ne la remplace pas." else view.messageFr, modifier = Modifier.testTag("ou-adventure-message"))
                        if (line.tracePresent && traceId != null) {
                            OutlinedButton({ onShowTrace(traceId) }, Modifier.heightIn(min = 48.dp).testTag("ou-show-trace")) { Text("Voir la trace enregistrée sur la carte") }
                            Text("La carte déjà utilisée pour les sorties affiche cette trace. Un parcours prévu ouvert à côté n'est pas mis à sa place.")
                        }
                        view.geometry?.let { lines -> PlanOfTrace(lines) }
                        val adventure = index.adventures.firstOrNull { it.id == line.adventureId }
                        var draft by remember(line.key) { mutableStateOf("") }
                        var editingNote by remember(line.key) { mutableStateOf<String?>(null) }
                        var anchorKind by remember(line.key) { mutableStateOf(NoteAnchorKind.ADVENTURE) }
                        var anchorLabel by remember(line.key) { mutableStateOf("") }
                        adventure?.notes?.forEach { note ->
                            val anchor = when (note.anchor.kind) {
                                NoteAnchorKind.ADVENTURE -> "Note personnelle, sur l'aventure."
                                NoteAnchorKind.STAGE -> "Note personnelle, sur l'étape ${note.anchor.label.ifBlank { note.anchor.stageId ?: "" }}."
                                NoteAnchorKind.PLACE -> "Note personnelle, sur le lieu ${note.anchor.label}. Ce n'est pas une information cartographique."
                            }
                            Text(anchor, modifier = Modifier.testTag("ou-note-anchor-${note.id}"))
                            Text(note.text, modifier = Modifier.testTag("ou-note-${note.id}"))
                            OutlinedButton({
                                draft = note.text
                                editingNote = note.id
                            }, Modifier.heightIn(min = 48.dp).testTag("ou-edit-note-${note.id}")) { Text("Corriger") }
                            OutlinedButton({
                                saveAdventure(AdventureBook2027.deleteNote(adventure, note.id))
                            }, Modifier.heightIn(min = 48.dp).testTag("ou-delete-note-${note.id}")) { Text("Supprimer la note") }
                        }
                        if (adventure != null && adventure.photos.isNotEmpty()) PhotoGallery(adventure.photos, { store.photo(it) }) { id ->
                            writeDocument {
                                store.saveAdventure(AdventureBook2027.deletePhoto(adventure, id))
                                store.deletePhoto(id)
                            }
                        }
                        OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth().testTag("ou-note-draft"), label = { Text("Note personnelle") })
                        ControlRow {
                            NoteAnchorKind.entries.forEach { kind ->
                                FilterChip(anchorKind == kind, { anchorKind = kind }, modifier = Modifier.testTag("ou-anchor-${kind.name}"), label = { Text(when (kind) {
                                    NoteAnchorKind.ADVENTURE -> "Aventure"
                                    NoteAnchorKind.STAGE -> "Étape"
                                    NoteAnchorKind.PLACE -> "Lieu"
                                }) })
                            }
                        }
                        if (anchorKind != NoteAnchorKind.ADVENTURE) {
                            OutlinedTextField(anchorLabel, { anchorLabel = it }, Modifier.fillMaxWidth().testTag("ou-anchor-label"), label = { Text("Nom de l'étape ou du lieu, sans position devinée") })
                        }
                        Button({
                            val base = adventure ?: activities.firstOrNull { it.id == line.activityId }?.let { activity ->
                                (AdventureBook2027.remember(activity, traces.map { it.id }.toSet(), expeditionId, dayId) as? AdventureResult.Ok)?.adventure
                            }
                            if (base == null) error = "Aucune sortie Outdoor à annoter."
                            else {
                                val editing = editingNote
                                val result = if (editing == null) AdventureBook2027.addNote(base, draft, NoteAnchor(anchorKind, label = anchorLabel), now())
                                else AdventureBook2027.editNote(base, editing, draft, now())
                                when (result) {
                                    is AdventureResult.Ok -> { saveAdventure(result.adventure) { draft = ""; editingNote = null } }
                                    is AdventureResult.Rejected -> error = result.messageFr
                                }
                            }
                        }, Modifier.heightIn(min = 48.dp).testTag("ou-add-note")) { Text("Ajouter la note") }
                        OutlinedButton({
                            val base = adventure ?: activities.firstOrNull { it.id == line.activityId }?.let { activity ->
                                (AdventureBook2027.remember(activity, traces.map { it.id }.toSet(), null, null) as? AdventureResult.Ok)?.adventure?.takeIf { writeDocument { store.saveAdventure(it) } }
                            }
                            if (base == null) error = "Aucune sortie Outdoor pour une photo."
                            else { pendingPhotoAdventure = base.id; picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        }, Modifier.heightIn(min = 48.dp).testTag("ou-add-photo")) { Text("Ajouter une photo") }
                        OutlinedButton({ page = UniversePage.JOURNAL }, Modifier.heightIn(min = 48.dp)) { Text("Retour au carnet") }
                    }
                }
            }
            if (index.unreadable > 0) Text("${index.unreadable} document(s) illisible(s) conservé(s), non interprété(s).")
        }
    }
}

@Composable
private fun HomePage(
    index: OutdoorUniverseStore.Index,
    onClose: () -> Unit,
    backupMessage: String?,
    onCreate: (String, ExpeditionKind, Int) -> Unit,
    onOpen: (String) -> Unit,
    onJournal: () -> Unit,
    onExport: (String) -> Unit,
    onImport: (String) -> Unit,
) {
    Text("Expéditions et carnet", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("ou-title").semantics { heading() })
    Text("Préparer un voyage, consulter le relief reçu, retrouver une sortie déjà au journal.")
    index.expeditions.forEach { exp ->
        OutlinedButton({ onOpen(exp.id) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ou-open-${exp.id}")) {
            Text("${exp.name}, ${exp.days.size} journées")
        }
    }
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(ExpeditionKind.RANDONNEE) }
    var days by remember { mutableStateOf("5") }
    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().testTag("ou-name"), label = { Text("Nom de l'expédition") })
    ControlRow {
        ExpeditionKind.entries.forEach { item ->
            FilterChip(kind == item, { kind = item }, label = { Text(Expedition2027.kindFr(item)) })
        }
    }
    OutlinedTextField(days, { days = it }, Modifier.fillMaxWidth().testTag("ou-days"), label = { Text("Nombre de journées") })
    Button({ onCreate(name, kind, days.toIntOrNull() ?: -1) }, Modifier.heightIn(min = 48.dp).testTag("ou-create")) { Text("Créer l'expédition") }
    OutlinedButton(onJournal, Modifier.heightIn(min = 48.dp).testTag("ou-journal")) { Text("Carnet d'aventures") }
    backupMessage?.let { Text(it, modifier = Modifier.testTag("ou-backup-message")) }
    var password by remember { mutableStateOf("") }
    OutlinedTextField(
        password,
        { password = it },
        Modifier.fillMaxWidth().testTag("ou-backup-password"),
        label = { Text("Mot de passe de la copie") },
        visualTransformation = PasswordVisualTransformation(),
    )
    Text("La copie contient les expéditions, les notes et les photos du carnet. Elle ne contient pas les traces GPS. Vous choisissez l'endroit du fichier. Un document différent déjà présent n'est pas écrasé.")
    OutlinedButton({
        val typed = password
        password = ""
        onExport(typed)
    }, Modifier.heightIn(min = 48.dp).testTag("ou-backup-export")) { Text("Enregistrer une copie chiffrée") }
    OutlinedButton({
        val typed = password
        password = ""
        onImport(typed)
    }, Modifier.heightIn(min = 48.dp).testTag("ou-backup-import")) { Text("Restaurer une copie chiffrée") }
    OutlinedButton(onClose, Modifier.heightIn(min = 48.dp).testTag("ou-close")) { Text("Fermer") }
}

@Composable
private fun ExpeditionPage(
    exp: com.programmesport.experience.outdoor.Expedition,
    routes: Map<String, RunningRoute>,
    statement: String?,
    onBack: () -> Unit,
    onDay: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onPropose: () -> Unit,
    onRoadbook: () -> Unit,
    onTerrain: () -> Unit,
    onUpdate: (com.programmesport.experience.outdoor.Expedition) -> Unit,
    onUndo: () -> Unit,
) {
    Text(exp.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(Expedition2027.kindFr(exp.kind))
    Text("Aucune activité sportive n'est créée parce qu'une journée est planifiée.", modifier = Modifier.testTag("ou-no-activity"))
    statement?.let { Text(it, modifier = Modifier.testTag("ou-proposal")) }
    val weeks = (exp.days.size + Expedition2027.WEEK_DAYS - 1) / Expedition2027.WEEK_DAYS
    var week by remember(exp.id) { mutableIntStateOf(0) }
    val shownWeek = week.coerceIn(0, (weeks - 1).coerceAtLeast(0))
    if (weeks > 1) {
        Text("Semaines", modifier = Modifier.testTag("ou-weeks"))
        ControlRow {
            (0 until weeks).forEach { index ->
                FilterChip(selected = shownWeek == index, onClick = { week = index }, label = { Text("Semaine ${index + 1}") }, modifier = Modifier.testTag("ou-week-$index"))
            }
        }
    }
    exp.days.forEachIndexed { index, day ->
        if (index / Expedition2027.WEEK_DAYS != shownWeek) return@forEachIndexed
        val routeName = day.routeId?.let { routes[it]?.name ?: "Parcours introuvable" } ?: "Sans parcours"
        Text("Journée ${index + 1}. ${day.title}. ${Expedition2027.roleFr(day.role)}. ${Expedition2027.statusFr(day.status)}. $routeName", modifier = Modifier.testTag("ou-day-${day.id}"))
        ControlRow {
            OutlinedButton({ onDay(day.id) }, Modifier.heightIn(min = 48.dp).testTag("ou-edit-${day.id}")) { Text("Ouvrir") }
            OutlinedButton({ onMove(day.id, -1) }, Modifier.heightIn(min = 48.dp).testTag("ou-earlier-${day.id}")) { Text("Plus tôt") }
            OutlinedButton({ onMove(day.id, 1) }, Modifier.heightIn(min = 48.dp).testTag("ou-later-${day.id}")) { Text("Plus tard") }
        }
    }
    GearEditor(exp, onUpdate)
    Button(onPropose, Modifier.heightIn(min = 48.dp).testTag("ou-propose")) { Text("Proposer une organisation") }
    OutlinedButton(onRoadbook, Modifier.heightIn(min = 48.dp).testTag("ou-roadbook-open")) { Text("Carnet de route") }
    OutlinedButton(onTerrain, Modifier.heightIn(min = 48.dp).testTag("ou-terrain-open")) { Text("Relief des journées") }
    OutlinedButton(onUndo, Modifier.heightIn(min = 48.dp).testTag("ou-undo")) { Text("Annuler la dernière modification") }
    OutlinedButton(onBack, Modifier.heightIn(min = 48.dp)) { Text("Toutes les expéditions") }
}

@Composable
private fun DayPage(
    exp: com.programmesport.experience.outdoor.Expedition,
    day: com.programmesport.experience.outdoor.ExpeditionDay,
    routes: List<RunningRoute>,
    traces: List<TraceChoice>,
    activities: List<Activity>,
    offline: (String) -> OfflineHint,
    coverageAreas: (String) -> Int?,
    storedGrids: Map<String, AltitudeGrid>,
    outingSignal: (String) -> OutingSignal,
    onPrepareOffline: (RunningRoute) -> Unit,
    onShowOnMap: (String) -> Unit,
    onBindOffline: (RunningRoute) -> Unit,
    onBack: () -> Unit,
    onSave: (com.programmesport.experience.outdoor.Expedition) -> Unit,
    onError: (String) -> Unit,
    onTerrain: () -> Unit,
    places: List<OfflineMapFeature> = emptyList(),
    onShowPlace: (Double, Double) -> Unit = { _, _ -> },
    onSearchOsm: (suspend (com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse)? = null,
) {
    val routeId = day.routeId
    val route = routeId?.let { id -> routes.firstOrNull { it.id == id } }
    LaunchedEffect(route?.id) { route?.let(onBindOffline) }
    LaunchedEffect(day.id, day.traceId, day.activityId, day.status) {
        val signal = day.traceId?.let(outingSignal) ?: OutingSignal.ABSENT
        val published = day.activityId?.let { id -> activities.any { it.id == id } } == true
        val result = Expedition2027.observe(exp, day.id, signal, published, System.currentTimeMillis())
        if (result is ExpeditionResult.Ok) {
            val updated = result.expedition.days.firstOrNull { it.id == day.id }
            if (updated != null && updated.status != day.status) onSave(result.expedition)
        }
    }
    val facts = route?.let { Expedition2027.facts(it, offline(it.id), coverageAreas(it.id)) }
    val stored = route?.let { storedGrids[it.id] }
    val freshGrid = route?.let { AltitudeCorridor2027.matching(it, stored) }
    Text(day.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("ou-day-title").semantics { heading() })
    Text("État : ${Expedition2027.statusFr(day.status)}")
    day.civilDate?.let { Text("Date civile choisie : $it. Sans heure.", modifier = Modifier.testTag("ou-day-date-shown")) }
    facts?.let {
        Text(it.distanceFr)
        Text(it.ascentFr)
        Text(it.durationFr)
        Text(it.provenanceFr, modifier = Modifier.testTag("ou-provenance"))
        it.terrainFr.forEach { line -> Text(line) }
        it.unknownFr.forEach { line -> Text(line) }
        Text(it.offlineFr, modifier = Modifier.testTag("ou-offline"))
        Text(it.sectionsFr, modifier = Modifier.testTag("ou-sections"))
    } ?: Text(if (day.routeId == null) "Aucun parcours associé." else "Parcours introuvable. Il n'est pas recréé.")
    when {
        freshGrid != null -> Text(freshGrid.summaryFr, modifier = Modifier.testTag("ou-altitude"))
        stored != null -> Text("Une grille d'altitude existe pour un autre tracé. Elle n'est pas affichée.", modifier = Modifier.testTag("ou-altitude-stale"))
        route != null -> Text("Pas de grille d'altitude préparée pour cette journée.", modifier = Modifier.testTag("ou-altitude-absent"))
    }
    DayStatus.entries.forEach { status ->
        OutlinedButton({
            when (val result = Expedition2027.setStatus(exp, day.id, status, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> onSave(result.expedition)
                is ExpeditionResult.Rejected -> onError(result.messageFr)
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-status-${status.name}")) { Text(Expedition2027.statusFr(status)) }
    }
    Text("Rôle de la journée : ${Expedition2027.roleFr(day.role)}", modifier = Modifier.testTag("ou-role"))
    ControlRow {
        DayRole.entries.forEach { role ->
            FilterChip(day.role == role, {
                when (val result = Expedition2027.setRole(exp, day.id, role, System.currentTimeMillis())) {
                    is ExpeditionResult.Ok -> onSave(result.expedition)
                    is ExpeditionResult.Rejected -> onError(result.messageFr)
                }
            }, modifier = Modifier.testTag("ou-role-${role.name}"), label = { Text(Expedition2027.roleFr(role)) })
        }
    }
    Text("Parcours déjà obtenus")
    routes.forEach { item ->
        OutlinedButton({
            when (val result = Expedition2027.attachRoute(exp, day.id, item.id, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> onSave(result.expedition)
                is ExpeditionResult.Rejected -> onError(result.messageFr)
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-route-${item.id}")) { Text(item.name) }
    }
    Text("Traces enregistrées")
    traces.forEach { trace ->
        OutlinedButton({
            when (val result = Expedition2027.attachTrace(exp, day.id, trace.id, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> onSave(result.expedition)
                is ExpeditionResult.Rejected -> onError(result.messageFr)
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-trace-${trace.id}")) { Text(trace.title) }
    }
    day.activityId?.let { id -> activities.firstOrNull { it.id == id } }?.takeIf { it.zone.isNotBlank() }?.let { activity ->
        Text("Fuseau de l'activité enregistrée : ${activity.zone}. La date civile de la journée n'est pas convertie.", modifier = Modifier.testTag("ou-zone"))
    }
    activities.filter(AdventureBook2027::isOutdoor).forEach { activity ->
        OutlinedButton({
            val traceId = AdventureBook2027.traceId(activity, traces.map { it.id }.toSet())
            when (val result = Expedition2027.attachActivity(exp, day.id, activity.id, traceId, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> onSave(result.expedition)
                is ExpeditionResult.Rejected -> onError(result.messageFr)
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-activity-${activity.id}")) { Text(activity.notes ?: activity.sport) }
    }
    if (route != null) {
        OutlinedButton({ onShowOnMap(route.id) }, Modifier.heightIn(min = 48.dp).testTag("ou-classic-map")) { Text("Voir sur la carte") }
        OutlinedButton({ onPrepareOffline(route) }, Modifier.heightIn(min = 48.dp).testTag("ou-prepare-map")) { Text("Préparer la carte hors ligne") }
    }
    OutlinedButton(onTerrain, Modifier.heightIn(min = 48.dp).testTag("ou-day-terrain")) { Text("Relief de cette journée") }
    var titleDraft by remember(day.id, day.title) { mutableStateOf(day.title) }
    OutlinedTextField(titleDraft, { titleDraft = it }, Modifier.fillMaxWidth().testTag("ou-day-title-edit"), label = { Text("Titre de la journée") })
    OutlinedButton({
        when (val result = Expedition2027.retitleDay(exp, day.id, titleDraft, System.currentTimeMillis())) {
            is ExpeditionResult.Ok -> onSave(result.expedition)
            is ExpeditionResult.Rejected -> onError(result.messageFr)
        }
    }, Modifier.heightIn(min = 48.dp).testTag("ou-save-title")) { Text("Enregistrer le titre") }
    var dateDraft by remember(day.id, day.civilDate) { mutableStateOf(day.civilDate.orEmpty()) }
    OutlinedTextField(dateDraft, { dateDraft = it }, Modifier.fillMaxWidth().testTag("ou-day-date"), label = { Text("Date civile AAAA-MM-JJ") })
    OutlinedButton({
        when (val result = Expedition2027.setDate(exp, day.id, dateDraft, System.currentTimeMillis())) {
            is ExpeditionResult.Ok -> onSave(result.expedition)
            is ExpeditionResult.Rejected -> onError(result.messageFr)
        }
    }, Modifier.heightIn(min = 48.dp).testTag("ou-save-date")) { Text("Enregistrer la date") }
    var notes by remember(day.id, day.notes) { mutableStateOf(day.notes) }
    OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth().testTag("ou-day-notes"), label = { Text("Notes de la journée") })
    OutlinedButton({
        when (val result = Expedition2027.setNotes(exp, day.id, notes, System.currentTimeMillis())) {
            is ExpeditionResult.Ok -> onSave(result.expedition)
            is ExpeditionResult.Rejected -> onError(result.messageFr)
        }
    }, Modifier.heightIn(min = 48.dp).testTag("ou-save-notes")) { Text("Enregistrer les notes") }
    val offered = places.mapNotNull { com.programmesport.experience.outdoor.UsefulPlace2027.from(it) }.take(24)
    Text(
        if (offered.isEmpty()) "Aucun lieu du paquet hors ligne ouvert pour cette vue. Un nom ne crée pas de position."
        else "Lieux du paquet hors ligne déjà ouvert. Une pièce jointe reprend la position reçue. Ce n'est pas un détour calculé.",
        modifier = Modifier.testTag("ou-places"),
    )
    offered.take(8).forEach { place ->
        Text("${Expedition2027.stopFr(place.kind)} : ${place.name}. ${place.detailFr}", modifier = Modifier.testTag("ou-place-${place.featureId}"))
        OutlinedButton({
            when (val result = Expedition2027.addStop(exp, day.id, place.kind, place.name, place.detailFr, System.currentTimeMillis(), place.lat, place.lon, place.sourceFr, place.waterFr)) {
                is ExpeditionResult.Ok -> onSave(result.expedition)
                is ExpeditionResult.Rejected -> onError(result.messageFr)
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-attach-place-${place.featureId}")) { Text("Rattacher ce lieu à la journée") }
    }
    OsmSearchBlock(exp, day, route, onSearchOsm, onSave, onError, onShowPlace)
    var stopName by remember(day.id) { mutableStateOf("") }
    var stopKind by remember(day.id) { mutableStateOf(StopKind.PAUSE) }
    var stopLat by remember(day.id) { mutableStateOf("") }
    var stopLon by remember(day.id) { mutableStateOf("") }
    OutlinedTextField(stopName, { stopName = it }, Modifier.fillMaxWidth().testTag("ou-stop-name"), label = { Text("Arrêt déclaré") })
    OutlinedTextField(stopLat, { stopLat = it }, Modifier.fillMaxWidth().testTag("ou-stop-lat"), label = { Text("Latitude choisie, facultative") })
    OutlinedTextField(stopLon, { stopLon = it }, Modifier.fillMaxWidth().testTag("ou-stop-lon"), label = { Text("Longitude choisie, facultative") })
    Text("Le nom seul ne place pas l'arrêt. Les deux coordonnées viennent d'un choix ou d'une source déjà obtenue. La potabilité d'un point d'eau reste inconnue si elle n'est pas fournie.")
    ControlRow {
        StopKind.entries.forEach { kind ->
            FilterChip(stopKind == kind, { stopKind = kind }, modifier = Modifier.testTag("ou-stop-kind-${kind.name}"), label = { Text(Expedition2027.stopFr(kind)) })
        }
    }
    Button({
        val lat = stopLat.trim().replace(',', '.').toDoubleOrNull()
        val lon = stopLon.trim().replace(',', '.').toDoubleOrNull()
        when (val result = Expedition2027.addStop(exp, day.id, stopKind, stopName, "", System.currentTimeMillis(), lat, lon)) {
            is ExpeditionResult.Ok -> { onSave(result.expedition); stopName = ""; stopLat = ""; stopLon = "" }
            is ExpeditionResult.Rejected -> onError(result.messageFr)
        }
    }, Modifier.heightIn(min = 48.dp).testTag("ou-add-stop")) { Text("Ajouter l'arrêt déclaré") }
    day.stops.forEach { stop ->
        val where = if (stop.lat != null && stop.lon != null) "Position enregistrée." else "Sans position."
        val water = if (stop.kind == StopKind.WATER) stop.waterFr else ""
        Text("${Expedition2027.stopFr(stop.kind)} : ${stop.name}", modifier = Modifier.testTag("ou-stop-${stop.id}"))
        Text(listOf(where, water).filter { it.isNotBlank() }.joinToString(" "), modifier = Modifier.testTag("ou-stop-detail-${stop.id}"))
        val lat = stop.lat
        val lon = stop.lon
        if (lat != null && lon != null) {
            OutlinedButton({ onShowPlace(lat, lon) }, Modifier.heightIn(min = 48.dp).testTag("ou-show-stop-${stop.id}")) { Text("Voir cet arrêt sur la carte") }
        }
        OutlinedButton({
            when (val result = Expedition2027.removeStop(exp, day.id, stop.id, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> onSave(result.expedition)
                is ExpeditionResult.Rejected -> onError(result.messageFr)
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-remove-stop-${stop.id}")) { Text("Retirer cet arrêt") }
    }
    OutlinedButton(onBack, Modifier.heightIn(min = 48.dp)) { Text("Retour aux journées") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OsmSearchBlock(
    exp: com.programmesport.experience.outdoor.Expedition,
    day: com.programmesport.experience.outdoor.ExpeditionDay,
    route: RunningRoute?,
    onSearchOsm: (suspend (com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse)?,
    onSave: (com.programmesport.experience.outdoor.Expedition) -> Unit,
    onError: (String) -> Unit,
    onShowPlace: (Double, Double) -> Unit,
) {
    val decision = com.programmesport.OsmPlaces.decide(route?.points.orEmpty())
    Text(
        "Lieux utiles OpenStreetMap : la recherche part seulement si vous la lancez, et n'envoie que la boîte du parcours prévu. Aucune note, photo ou trace enregistrée n'est envoyée. Un échec ne prouve pas qu'un lieu n'existe pas.",
        modifier = Modifier.testTag("ou-osm-consent"),
    )
    when (decision) {
        is com.programmesport.OsmPlaces.BoxDecision.Refused -> Text(decision.messageFr, modifier = Modifier.testTag("ou-osm-refused"))
        is com.programmesport.OsmPlaces.BoxDecision.Ready -> {
            val cached = exp.osmLookups.firstOrNull { it.bboxKey == decision.box.key }
            val freshFailure = cached != null && cached.failureFr.isNotEmpty() && System.currentTimeMillis() - cached.fetchedAt < 30 * 60_000
            if (cached != null && cached.failureFr.isEmpty()) {
                Text("Résultat déjà obtenu pour cette zone. Aucune nouvelle requête.", modifier = Modifier.testTag("ou-osm-cached"))
                Text(cached.licenceFr)
                if (cached.noticeFr.isNotBlank()) Text(cached.noticeFr)
                OsmPlaceList(exp, day, cached.places, onSave, onError, onShowPlace)
            } else if (freshFailure) {
                Text(cached!!.failureFr, modifier = Modifier.testTag("ou-osm-failure"))
            } else if (onSearchOsm == null) {
                Text("Recherche OpenStreetMap non branchée dans cet écran.", modifier = Modifier.testTag("ou-osm-off"))
            } else {
                val scope = rememberCoroutineScope()
                var busy by remember(day.id) { mutableStateOf(false) }
                Button({
                    scope.launch {
                        busy = true
                        try {
                            val parsed = onSearchOsm(decision.box)
                            val lookup = com.programmesport.experience.outdoor.OsmLookup(
                                bboxKey = decision.box.key,
                                fetchedAt = System.currentTimeMillis(),
                                licenceFr = parsed.licenceFr.take(400),
                                places = if (parsed.failed) emptyList() else parsed.places.map { place ->
                                    com.programmesport.experience.outdoor.CachedOsmPlace(
                                        place.name,
                                        Expedition2027.osmKind(place.kind),
                                        place.lat,
                                        place.lon,
                                        place.sourceFr,
                                        place.waterFr,
                                        place.detailFr,
                                    )
                                },
                                failureFr = if (parsed.failed) com.programmesport.OsmPlaces.FAILURE_FR else "",
                                noticeFr = if (parsed.failed) "" else parsed.noticeFr.take(400),
                            )
                            when (val saved = Expedition2027.rememberOsm(exp, lookup, System.currentTimeMillis())) {
                                is com.programmesport.experience.outdoor.ExpeditionResult.Ok -> onSave(saved.expedition)
                                is com.programmesport.experience.outdoor.ExpeditionResult.Rejected -> onError(saved.messageFr)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            onError(com.programmesport.OsmPlaces.FAILURE_FR)
                        } finally {
                            busy = false
                        }
                    }
                }, Modifier.heightIn(min = 48.dp).testTag("ou-osm-search"), enabled = !busy) {
                    Text(if (busy) "Recherche en cours" else "Chercher les lieux utiles (OpenStreetMap)")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OsmPlaceList(
    exp: com.programmesport.experience.outdoor.Expedition,
    day: com.programmesport.experience.outdoor.ExpeditionDay,
    places: List<com.programmesport.experience.outdoor.CachedOsmPlace>,
    onSave: (com.programmesport.experience.outdoor.Expedition) -> Unit,
    onError: (String) -> Unit,
    onShowPlace: (Double, Double) -> Unit,
) {
    var filter by remember { mutableStateOf("ALL") }
    ControlRow {
        listOf("ALL" to "Tous", "WATER" to "Eau", "LODGING" to "Hébergement", "SUPPLY" to "Ravitaillement", "PRACTICAL" to "Pratique").forEach { (key, label) ->
            FilterChip(filter == key, { filter = key }, modifier = Modifier.testTag("ou-osm-filter-$key"), label = { Text(label) })
        }
    }
    val shown = places.filter { filter == "ALL" || it.kind.name == filter }
    if (shown.isEmpty()) Text("Aucun lieu de ce filtre dans le résultat enregistré.", modifier = Modifier.testTag("ou-osm-empty"))
    shown.forEachIndexed { index, place ->
        Text("${Expedition2027.stopFr(place.kind)} : ${place.name}. ${place.detailFr} ${place.waterFr}".trim(), modifier = Modifier.testTag("ou-osm-$index"))
        Text(place.sourceFr, modifier = Modifier.testTag("ou-osm-source-$index"))
        OutlinedButton({
            when (val result = Expedition2027.addStop(exp, day.id, place.kind, place.name, place.detailFr, System.currentTimeMillis(), place.lat, place.lon, place.sourceFr, place.waterFr)) {
                is com.programmesport.experience.outdoor.ExpeditionResult.Ok -> onSave(result.expedition)
                is com.programmesport.experience.outdoor.ExpeditionResult.Rejected -> onError(result.messageFr)
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-osm-attach-$index")) { Text("Rattacher ce lieu à la journée") }
        OutlinedButton({ onShowPlace(place.lat, place.lon) }, Modifier.heightIn(min = 48.dp).testTag("ou-osm-map-$index")) { Text("Voir ce lieu sur la carte") }
    }
}

@Composable
private fun JournalPage(
    index: OutdoorUniverseStore.Index,
    activities: List<Activity>,
    traces: Set<String>,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val scene = AdventureBook2027.timeline(activities, index.adventures, traces, index.expeditions)
    Text("Carnet d'aventures", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("ou-journal-title").semantics { heading() })
    if (scene.lived.isEmpty()) Text("Aucune sortie vécue dans le journal Outdoor.", modifier = Modifier.testTag("ou-journal-empty"))
    scene.lived.forEach { line ->
        OutlinedButton({ onOpen(line.key) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ou-lived-${line.key}")) {
            Text("${line.titleFr}. ${line.noteCount} notes. ${line.photoCount} photos.")
        }
    }
    scene.plannedFr.forEach { Text(it, modifier = Modifier.testTag("ou-planned")) }
    OutlinedButton(onBack, Modifier.heightIn(min = 48.dp)) { Text("Retour") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlRow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun ReliefCanvas(
    model: com.programmesport.experience.outdoor.TerrainModel,
    projected: List<com.programmesport.experience.outdoor.ProjectedPoint>,
    camera: TerrainCamera,
    selectedPart: String?,
    selectedDistance: Double?,
    onCamera: (TerrainCamera) -> Unit,
) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(240.dp).testTag("ou-terrain-canvas").semantics { contentDescription = model.explanationFr }.pointerInput(camera) {
        detectTransformGestures { _, pan, zoom, _ ->
            onCamera(camera.pan(pan.x / 500.0, pan.y / 500.0).zoomBy(zoom.toDouble()))
        }
    }) {
        fun px(index: Int): Offset {
            val point = projected[index]
            return Offset((((point.x + 1.4) / 2.8) * size.width).toFloat(), (((point.y + 1.4) / 2.8) * size.height).toFloat())
        }
        val zs = model.vertices.map { it.zM }
        val zMin = zs.minOrNull() ?: 0.0
        val zMax = zs.maxOrNull() ?: zMin
        val zSpan = (zMax - zMin).takeIf { it > 1.0 } ?: 1.0
        model.triangles.forEach { triangle ->
            val path = Path().apply {
                val a = px(triangle.a); val b = px(triangle.b); val c = px(triangle.c)
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close()
            }
            val height = (model.vertices[triangle.a].zM + model.vertices[triangle.b].zM + model.vertices[triangle.c].zM) / 3.0
            val shade = ((height - zMin) / zSpan).toFloat().coerceIn(0.15f, 1f)
            drawPath(path, color.copy(alpha = shade))
        }
        model.parts.forEach { part ->
            part.trace.forEach { line ->
                val path = Path()
                line.forEachIndexed { index, vertex ->
                    val point = px(vertex)
                    if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
                drawPath(path, color, style = Stroke(4f))
            }
        }
        val marker = selectedPart?.let { part -> selectedDistance?.let { Terrain2027.nearest(model, part, it) } }
        marker?.let { drawCircle(Color.Red, 10f, px(it)) }
    }
}

@Composable
private fun PlanCanvas(
    plan: com.programmesport.experience.outdoor.TerrainPlan,
    selectedPart: String?,
    selectedDistance: Double?,
) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(240.dp).testTag("ou-plan-canvas").semantics { contentDescription = plan.explanationFr }) {
        val points = plan.parts.flatMap { it.lines.flatMap { line -> line.x.zip(line.y) } }
        if (points.isEmpty()) return@Canvas
        val minX = points.minOf { it.first }; val maxX = points.maxOf { it.first }
        val minY = points.minOf { it.second }; val maxY = points.maxOf { it.second }
        val span = maxOf(maxX - minX, maxY - minY).coerceAtLeast(1.0)
        fun px(x: Double, y: Double) = Offset((((x - minX) / span) * size.width * 0.9f + size.width * 0.05f).toFloat(), (((maxY - y) / span) * size.height * 0.9f + size.height * 0.05f).toFloat())
        plan.parts.forEach { part ->
            part.lines.forEach { line ->
                val path = Path()
                line.x.indices.forEach { index ->
                    val point = px(line.x[index], line.y[index])
                    if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
                drawPath(path, color, style = Stroke(4f))
            }
        }
        val target = selectedDistance
        val marker = if (target == null) null else plan.parts.firstOrNull { it.id == selectedPart }?.lines
            ?.flatMap { line -> line.distanceM.zip(line.x.zip(line.y)) }
            ?.minByOrNull { kotlin.math.abs(it.first - target) }
        marker?.let { drawCircle(Color.Red, 10f, px(it.second.first, it.second.second)) }
    }
    Text(plan.explanationFr)
}

@Composable
private fun PlanOfTrace(lines: List<List<GeoPoint>>) {
    Text("Trace enregistrée", modifier = Modifier.testTag("ou-trace-drawn"))
    Text("${lines.sumOf { it.size }} points reçus de la trace. Le parcours prévu ne la remplace pas. Aucune altitude GPS n'est utilisée comme relief.", modifier = Modifier.testTag("ou-lived-trace"))
    val color = MaterialTheme.colorScheme.primary
    if (lines.size > 1) Text("${lines.size} tronçons reçus. Ils ne sont pas reliés entre eux.", modifier = Modifier.testTag("ou-trace-parts"))
    Canvas(Modifier.fillMaxWidth().height(180.dp).testTag("ou-lived-canvas").semantics { contentDescription = "Trace enregistrée, ${lines.sumOf { it.size }} points" }) {
        val points = lines.flatten()
        if (points.size < 2) return@Canvas
        val shifted = lines.map { com.programmesport.experience.outdoor.GeoSpan2027.unwrapped(it) }
        val minLat = points.minOf { it.lat }; val maxLat = points.maxOf { it.lat }
        val minLon = shifted.minOf { it.min() }; val maxLon = shifted.maxOf { it.max() }
        val span = maxOf(maxLat - minLat, maxLon - minLon).coerceAtLeast(0.0001)
        fun px(lat: Double, lon: Double) = Offset((((lon - minLon) / span) * size.width * 0.9f + size.width * 0.05f).toFloat(), (((maxLat - lat) / span) * size.height * 0.9f + size.height * 0.05f).toFloat())
        lines.forEachIndexed { lineIndex, line ->
            val path = Path()
            val lons = shifted[lineIndex]
            line.forEachIndexed { index, point ->
                val at = px(point.lat, lons[index])
                if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
            }
            drawPath(path, color, style = Stroke(4f))
        }
    }
}

@Composable
private fun GearEditor(exp: com.programmesport.experience.outdoor.Expedition, onUpdate: (com.programmesport.experience.outdoor.Expedition) -> Unit) {
    Text("Équipement déclaré : ${exp.gear.size}. Cette liste n'est pas suffisante.", modifier = Modifier.testTag("ou-gear-count"))
    exp.gear.forEach { item ->
        Text("${Expedition2027.slotFr(item.slot)} : ${item.label}" + if (item.packed) " (pris)" else "", modifier = Modifier.testTag("ou-gear-${item.id}"))
        OutlinedButton({
            when (val result = Expedition2027.toggleGear(exp, item.id, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> onUpdate(result.expedition)
                is ExpeditionResult.Rejected -> Unit
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-gear-toggle-${item.id}")) { Text(if (item.packed) "Marquer à prendre" else "Marquer pris") }
        OutlinedButton({
            when (val result = Expedition2027.removeGear(exp, item.id, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> onUpdate(result.expedition)
                is ExpeditionResult.Rejected -> Unit
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-gear-remove-${item.id}")) { Text("Retirer l'objet") }
    }
    var label by remember(exp.id) { mutableStateOf("") }
    OutlinedTextField(label, { label = it }, Modifier.fillMaxWidth().testTag("ou-gear-label"), label = { Text("Objet à ajouter") })
    OutlinedButton({
        when (val result = Expedition2027.addGear(exp, GearSlot.OTHER, label, System.currentTimeMillis())) {
            is ExpeditionResult.Ok -> { onUpdate(result.expedition); label = "" }
            is ExpeditionResult.Rejected -> Unit
        }
    }, Modifier.heightIn(min = 48.dp).testTag("ou-gear-add")) { Text("Ajouter l'objet") }
    OutlinedButton({
        var current = exp
        Expedition2027.suggestions(exp.kind).forEach { (slot, text) ->
            when (val result = Expedition2027.addGear(current, slot, text, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> current = result.expedition
                is ExpeditionResult.Rejected -> Unit
            }
        }
        onUpdate(current)
    }, Modifier.heightIn(min = 48.dp).testTag("ou-gear-suggest")) { Text("Ajouter les suggestions, sans les tenir pour suffisantes") }
}

@Composable
private fun PhotoGallery(
    photos: List<com.programmesport.experience.outdoor.AdventurePhoto>,
    load: (String) -> ByteArray?,
    onDelete: (String) -> Unit,
) {
    var open by remember { mutableStateOf<String?>(null) }
    var page by remember(photos.size) { mutableIntStateOf(0) }
    val pageSize = 12
    val pages = (photos.size + pageSize - 1) / pageSize
    val shownPage = page.coerceIn(0, (pages - 1).coerceAtLeast(0))
    Text("${photos.size} photo(s) du carnet. Miniatures réduites, une photo en grand à la fois.", modifier = Modifier.testTag("ou-photo-count"))
    if (pages > 1) {
        ControlRow {
            OutlinedButton({ page = (shownPage - 1).coerceAtLeast(0) }, Modifier.heightIn(min = 48.dp).testTag("ou-photo-prev"), enabled = shownPage > 0) { Text("Photos précédentes") }
            OutlinedButton({ page = (shownPage + 1).coerceAtMost(pages - 1) }, Modifier.heightIn(min = 48.dp).testTag("ou-photo-next"), enabled = shownPage < pages - 1) { Text("Photos suivantes") }
        }
    }
    photos.drop(shownPage * pageSize).take(pageSize).forEach { photo ->
        var thumb by remember(photo.id) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(photo.id) {
            thumb = withContext(Dispatchers.IO) { load(photo.id)?.let { OutdoorPhotoIntake.thumbnail(it, 160) } }
        }
        val image = thumb
        if (image != null) {
            Image(image.asImageBitmap(), photo.caption.ifBlank { "Photo du carnet" }, Modifier.fillMaxWidth().height(120.dp).testTag("ou-photo-thumb-${photo.id}").clickable { open = photo.id }, contentScale = ContentScale.Fit)
        } else {
            Text(photo.caption.ifBlank { "Photo du carnet" }, modifier = Modifier.testTag("ou-photo-thumb-${photo.id}"))
        }
        OutlinedButton({ onDelete(photo.id) }, Modifier.heightIn(min = 48.dp).testTag("ou-delete-photo-${photo.id}")) { Text("Supprimer la photo") }
    }
    val shown = open
    if (shown != null) {
        var large by remember(shown) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(shown) {
            large = withContext(Dispatchers.IO) { load(shown)?.let { OutdoorPhotoIntake.thumbnail(it, 800) } }
        }
        Dialog(onDismissRequest = { open = null }) {
            Column(Modifier.padding(16.dp)) {
                large?.let { Image(it.asImageBitmap(), "Photo en grand", Modifier.fillMaxWidth().testTag("ou-photo-full"), contentScale = ContentScale.Fit) }
                    ?: Text("Cette photo n'a pas pu être affichée.")
                OutlinedButton({ open = null }, Modifier.heightIn(min = 48.dp).testTag("ou-photo-close")) { Text("Fermer") }
            }
        }
    }
}

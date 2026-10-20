package com.programmesport.adaptive

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import com.programmesport.experience.outdoor.AdventureResult
import com.programmesport.experience.outdoor.AltitudeCorridor2027
import com.programmesport.experience.outdoor.AltitudeGrid
import com.programmesport.experience.outdoor.DayStatus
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
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    val index = remember(revision) { store.index() }
    var page by remember { mutableStateOf(UniversePage.HOME) }
    var expeditionId by remember { mutableStateOf<String?>(null) }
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
    fun now() = System.currentTimeMillis()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        val adventureId = pendingPhotoAdventure
        pendingPhotoAdventure = null
        if (uri == null || adventureId == null) return@rememberLauncherForActivityResult
        scope.launch {
            val copy = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()?.let { OutdoorPhotoIntake.privateCopy(it) }
            }
            val current = store.index().adventures.firstOrNull { it.id == adventureId }
            if (copy == null || current == null) {
                error = "Cette image n'a pas pu être recopiée. Rien n'a été ajouté."
            } else {
                val added = AdventureBook2027.addPhoto(current, "", now())
                if (added is AdventureResult.Ok) {
                    store.savePhoto(added.adventure.photos.last().id, copy)
                    store.saveAdventure(added.adventure)
                    refresh()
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
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching "Lecture impossible. Rien n'a été écrit."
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
            val bytes = withContext(Dispatchers.IO) { runCatching { store.exportEncrypted(chars) }.getOrNull() }
            chars.fill('\u0000')
            if (bytes == null) backupMessage = "Copie impossible. Rien n'a été écrit."
            else {
                backupBytes?.fill(0)
                backupBytes = bytes
                exportDoc.launch("programme-sport-univers.psuniverse")
            }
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
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("ou-error")) }
            when (page) {
                UniversePage.HOME -> HomePage(index, onClose, backupMessage, { name, kind, count ->
                    when (val result = Expedition2027.create(name, kind, count, now())) {
                        is ExpeditionResult.Ok -> { store.saveExpedition(result.expedition); expeditionId = result.expedition.id; page = UniversePage.EXPEDITION; refresh() }
                        is ExpeditionResult.Rejected -> error = result.messageFr
                    }
                }, { id -> expeditionId = id; page = UniversePage.EXPEDITION }, { page = UniversePage.JOURNAL }, ::exportUniverse, ::importUniverse)
                UniversePage.EXPEDITION -> expedition?.let { exp ->
                    ExpeditionPage(exp, routesById, statement, { page = UniversePage.HOME }, { id -> dayId = id; page = UniversePage.DAY }, { id, delta ->
                        when (val moved = Expedition2027.moveDay(exp, id, delta, now())) {
                            is ExpeditionResult.Ok -> { store.saveExpedition(moved.expedition); refresh() }
                            is ExpeditionResult.Rejected -> error = moved.messageFr
                        }
                    }, {
                        val proposal = Expedition2027.propose(exp, routes.map { RouteOffer(it.id, it.name, it.distanceM.takeIf { d -> d.isFinite() && d > 0 }, it.ascentM) }, now())
                        val ok = proposal.result as ExpeditionResult.Ok
                        store.saveExpedition(ok.expedition); statement = proposal.statementFr; refresh()
                    }, { page = UniversePage.ROADBOOK }, {
                        selectedPart = exp.days.firstOrNull()?.id
                        relief = false
                        page = UniversePage.TERRAIN
                    }, {
                        val undone = store.undoExpedition(exp.id)
                        if (undone == null) error = "Aucune modification précédente à annuler." else refresh()
                    })
                } ?: Text("Expédition introuvable.")
                UniversePage.DAY -> if (expedition != null && day != null) DayPage(expedition, day, routes, traces, activities, offline, coverageAreas, storedGrids, outingSignal, onPrepareOffline, onShowOnMap, onBindOffline, { page = UniversePage.EXPEDITION }, { updated ->
                    store.saveExpedition(updated); refresh()
                }, { message -> error = message }, {
                    selectedPart = day.id
                    relief = false
                    page = UniversePage.TERRAIN
                }) else Text("Journée introuvable.")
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
                        view.geometry?.let { lines -> PlanOfTrace(lines) }
                        val adventure = index.adventures.firstOrNull { it.id == line.adventureId }
                        adventure?.notes?.forEach { note ->
                            Text(note.text, modifier = Modifier.testTag("ou-note-${note.id}"))
                            OutlinedButton({
                                store.saveAdventure(AdventureBook2027.deleteNote(adventure, note.id))
                                refresh()
                            }, Modifier.heightIn(min = 48.dp).testTag("ou-delete-note-${note.id}")) { Text("Supprimer la note") }
                        }
                        adventure?.photos?.forEach { photo ->
                            Text(photo.caption.ifBlank { "Photo du carnet" })
                            OutlinedButton({
                                store.deletePhoto(photo.id)
                                store.saveAdventure(AdventureBook2027.deletePhoto(adventure, photo.id))
                                refresh()
                            }, Modifier.heightIn(min = 48.dp).testTag("ou-delete-photo-${photo.id}")) { Text("Supprimer la photo") }
                        }
                        var draft by remember(line.key) { mutableStateOf("") }
                        OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth().testTag("ou-note-draft"), label = { Text("Note") })
                        Button({
                            val base = adventure ?: activities.firstOrNull { it.id == line.activityId }?.let { activity ->
                                (AdventureBook2027.remember(activity, traces.map { it.id }.toSet(), expeditionId, dayId) as? AdventureResult.Ok)?.adventure
                            }
                            if (base == null) error = "Aucune sortie Outdoor à annoter."
                            else when (val added = AdventureBook2027.addNote(base, draft, NoteAnchor(NoteAnchorKind.ADVENTURE), now())) {
                                is AdventureResult.Ok -> { store.saveAdventure(added.adventure); draft = ""; refresh() }
                                is AdventureResult.Rejected -> error = added.messageFr
                            }
                        }, Modifier.heightIn(min = 48.dp).testTag("ou-add-note")) { Text("Ajouter la note") }
                        OutlinedButton({
                            val base = adventure ?: activities.firstOrNull { it.id == line.activityId }?.let { activity ->
                                (AdventureBook2027.remember(activity, traces.map { it.id }.toSet(), null, null) as? AdventureResult.Ok)?.adventure?.also { store.saveAdventure(it); refresh() }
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
    onUndo: () -> Unit,
) {
    Text(exp.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(Expedition2027.kindFr(exp.kind))
    Text("Aucune activité sportive n'est créée parce qu'une journée est planifiée.", modifier = Modifier.testTag("ou-no-activity"))
    statement?.let { Text(it, modifier = Modifier.testTag("ou-proposal")) }
    exp.days.forEachIndexed { index, day ->
        val routeName = day.routeId?.let { routes[it]?.name ?: "Parcours introuvable" } ?: "Sans parcours"
        Text("Journée ${index + 1}. ${day.title}. ${Expedition2027.statusFr(day.status)}. $routeName", modifier = Modifier.testTag("ou-day-${day.id}"))
        ControlRow {
            OutlinedButton({ onDay(day.id) }, Modifier.heightIn(min = 48.dp).testTag("ou-edit-${day.id}")) { Text("Ouvrir") }
            OutlinedButton({ onMove(day.id, -1) }, Modifier.heightIn(min = 48.dp).testTag("ou-earlier-${day.id}")) { Text("Plus tôt") }
            OutlinedButton({ onMove(day.id, 1) }, Modifier.heightIn(min = 48.dp).testTag("ou-later-${day.id}")) { Text("Plus tard") }
        }
    }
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
    var stopName by remember(day.id) { mutableStateOf("") }
    var stopKind by remember(day.id) { mutableStateOf(StopKind.PAUSE) }
    OutlinedTextField(stopName, { stopName = it }, Modifier.fillMaxWidth().testTag("ou-stop-name"), label = { Text("Arrêt déclaré") })
    ControlRow {
        StopKind.entries.forEach { kind ->
            FilterChip(stopKind == kind, { stopKind = kind }, modifier = Modifier.testTag("ou-stop-kind-${kind.name}"), label = { Text(Expedition2027.stopFr(kind)) })
        }
    }
    Button({
        when (val result = Expedition2027.addStop(exp, day.id, stopKind, stopName, "", System.currentTimeMillis())) {
            is ExpeditionResult.Ok -> { onSave(result.expedition); stopName = "" }
            is ExpeditionResult.Rejected -> onError(result.messageFr)
        }
    }, Modifier.heightIn(min = 48.dp).testTag("ou-add-stop")) { Text("Ajouter l'arrêt déclaré") }
    day.stops.forEach { stop ->
        Text("${Expedition2027.stopFr(stop.kind)} : ${stop.name}", modifier = Modifier.testTag("ou-stop-${stop.id}"))
        OutlinedButton({
            when (val result = Expedition2027.removeStop(exp, day.id, stop.id, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> onSave(result.expedition)
                is ExpeditionResult.Rejected -> onError(result.messageFr)
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-remove-stop-${stop.id}")) { Text("Retirer cet arrêt") }
    }
    OutlinedButton(onBack, Modifier.heightIn(min = 48.dp)) { Text("Retour aux journées") }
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
        model.triangles.forEach { triangle ->
            val path = Path().apply {
                val a = px(triangle.a); val b = px(triangle.b); val c = px(triangle.c)
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close()
            }
            drawPath(path, color.copy(alpha = 0.28f))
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
    Text("${lines.sumOf { it.size }} points reçus, sans altitude GPS utilisée comme relief.")
}

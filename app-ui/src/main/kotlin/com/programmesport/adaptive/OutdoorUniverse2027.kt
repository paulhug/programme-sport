package com.programmesport.adaptive

import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ensureActive
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.programmesport.experience.outdoor.AltitudeGrid
import com.programmesport.experience.outdoor.AltitudeCorridor2027
import com.programmesport.experience.outdoor.DayRole
import com.programmesport.experience.outdoor.DayStatus
import com.programmesport.experience.outdoor.GearSlot
import com.programmesport.experience.outdoor.Expedition2027
import com.programmesport.experience.outdoor.ExpeditionCard2027
import com.programmesport.experience.outdoor.ExpeditionKind
import com.programmesport.experience.outdoor.ExpeditionResult
import com.programmesport.experience.outdoor.OfflineHint
import com.programmesport.experience.outdoor.OutdoorUniverseScenes2027
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import com.programmesport.experience.outdoor.OutingSignal
import com.programmesport.experience.outdoor.RouteOffer
import com.programmesport.experience.outdoor.SourcedContour
import com.programmesport.experience.outdoor.StopKind
import com.programmesport.experience.outdoor.TerrainCamera
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Univers Outdoor 2027 : expéditions, relief reçu, carnet d'aventures (N5/N6/N9). L'état et les écritures sont ceux de
 * Codex (`OutdoorUniverseStore`, `Expedition2027`, `AdventureBook2027`, `Terrain2027`) ; cette couche ne décide que de la
 * composition. Une page a une barre qui nomme son retour ; la page défile sous elle. Chaque capacité garde son tag.
 */

internal data class TraceChoice(val id: String, val title: String)

internal fun contoursFrom(features: List<OfflineMapFeature>): List<SourcedContour> =
    features.filter { it.layer == OfflineMapLayer.CONTOURS && it.altitudeM != null && it.paths.any { path -> path.size > 1 } }
        .map { feature ->
            SourcedContour(feature.id, feature.altitudeM!!, feature.paths.flatten(), "Courbe du paquet hors ligne déjà ouvert")
        }

/** Lecture seule des traces. N'ouvre pas le GPS et ne charge pas une sortie dans l'enregistreur. */
internal fun traceChoices(store: com.programmesport.outing.OutingStore): List<TraceChoice> =
    store.ids().mapNotNull { id -> runCatching { store.metadata(id) }.getOrNull() }.map { TraceChoice(it.id, it.title) }

/** Same measured segments as the map and GPX export: pauses and rejected samples remain gaps. */
internal fun traceLines(store: com.programmesport.outing.OutingStore, id: String): List<List<GeoPoint>> =
    com.programmesport.outing.MeasuredTrace.read(store, id).segments

internal enum class UniversePage(val depth: Int) { HOME(0), EXPEDITION(1), JOURNAL(1), DAY(2), ROADBOOK(2), ADVENTURE(2), TERRAIN(3) }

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
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val scope = rememberCoroutineScope()
    val documents: AppModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val context = LocalContext.current.applicationContext
    var revision by documents.outdoorDocumentRevision
    val loadedIndex = remember(revision) { runCatching { store.index() } }
    val index = loadedIndex.getOrNull() ?: OutdoorUniverseStore.Index(emptyList(), emptyList(), 0)
    var page by rememberSaveable { mutableStateOf(UniversePage.HOME) }
    var expeditionId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCreation by remember { mutableStateOf<Expedition?>(null) }
    var dayId by rememberSaveable { mutableStateOf<String?>(null) }
    var adventureKey by rememberSaveable { mutableStateOf<String?>(null) }
    var error by documents.outdoorDocumentError
    var statement by remember { mutableStateOf<String?>(null) }
    var relief by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf(TerrainCamera()) }
    var selectedPart by remember { mutableStateOf<String?>(null) }
    var selectedDistance by remember { mutableStateOf<Double?>(null) }
    var terrainFromDay by remember { mutableStateOf(false) }
    var pendingPhotoAdventure by rememberSaveable { mutableStateOf<String?>(null) }
    var backupMessage by documents.outdoorBackupMessage
    var backupBytes by documents.outdoorBackupBytes
    var pendingBackupPassword by documents.outdoorBackupPassword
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
        documents.viewModelScope.launch {
            val copy = withContext(Dispatchers.IO) {
                try {
                    val owner = kotlinx.coroutines.currentCoroutineContext()
                    context.contentResolver.openInputStream(uri)?.use {
                        com.programmesport.InputLimits.read(it, OutdoorPhotoIntake.MAX_SOURCE_BYTES) { owner.ensureActive() }
                    }?.let { original -> try { OutdoorPhotoIntake.privateCopy(original) } finally { original.fill(0) } }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { null }
            }
            try {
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
                    } else error = (added as AdventureResult.Rejected).messageFr
                }
            } finally { copy?.fill(0) }
        }
    }
    val exportDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val bytes = backupBytes
        backupBytes = null
        if (uri == null || bytes == null) {
            bytes?.fill(0)
            backupMessage = if (uri == null) "Copie annulée. Rien n'a été écrit."
                else "Copie interrompue après la fermeture de l’application. Préparez une nouvelle copie."
            return@rememberLauncherForActivityResult
        }
        documents.viewModelScope.launch {
            val written = try {
                withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes); it.flush() } != null }.getOrDefault(false)
                }
            } finally { bytes.fill(0) }
            backupMessage = if (written) "Copie chiffrée écrite à l'endroit choisi. Le mot de passe n'est pas conservé." else "Écriture interrompue : la destination peut contenir une copie incomplète. Réessayez avant de l’utiliser."
        }
    }
    val importDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val password = pendingBackupPassword
        pendingBackupPassword = CharArray(0)
        if (uri == null || password.isEmpty()) {
            password.fill('\u0000')
            backupMessage = if (uri == null) "Restauration annulée. Rien n'a été écrit."
                else "Restauration interrompue après la fermeture de l’application. Saisissez à nouveau le mot de passe."
            return@rememberLauncherForActivityResult
        }
        documents.viewModelScope.launch {
            val message = try {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { com.programmesport.InputLimits.read(it, com.programmesport.EncryptedBackup.MAX_BYTES) } ?: return@runCatching "Lecture impossible. Rien n'a été écrit."
                        try {
                            val report = store.restoreEncrypted(bytes, password)
                            "Restauration : ${report.added} ajouté(s), ${report.unchanged} inchangé(s), ${report.conflicts.size} conflit(s). Un contenu différent déjà présent est conservé."
                        } finally {
                            bytes.fill(0)
                        }
                    }.getOrElse { "Restauration interrompue ou refusée. L’existant est conservé ; certains ajouts ont pu être enregistrés. Réessayez avec le même fichier : ils ne seront pas ajoutés en double." }
                }
            } finally { password.fill('\u0000') }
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
            val outcome = try {
                withContext(Dispatchers.IO) { runCatching { store.exportEncrypted(chars) } }
            } finally { chars.fill('\u0000') }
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
    fun openTerrain(part: String?, fromDay: Boolean) {
        selectedPart = part
        selectedDistance = null
        relief = false
        terrainFromDay = fromDay
        page = UniversePage.TERRAIN
    }
    fun back() {
        page = when (page) {
            UniversePage.HOME -> { onClose(); UniversePage.HOME }
            UniversePage.DAY, UniversePage.ROADBOOK -> UniversePage.EXPEDITION
            UniversePage.TERRAIN -> if (terrainFromDay && day != null) UniversePage.DAY else UniversePage.EXPEDITION
            UniversePage.ADVENTURE -> UniversePage.JOURNAL
            UniversePage.EXPEDITION, UniversePage.JOURNAL -> UniversePage.HOME
        }
    }
    BackHandler { back() }
    val motion = rememberForegroundMotion()
    val lived = remember(activities, index, traces) { AdventureBook2027.timeline(activities, index.adventures, traces.map { it.id }.toSet(), index.expeditions) }
    Surface(Modifier.fillMaxSize().testTag("ou-host"), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            when (page) {
                UniversePage.HOME -> UniverseTopBar("Fermer", "Fermer les expéditions et le carnet", onClose, "ou-close")
                UniversePage.EXPEDITION -> UniverseTopBar("Expéditions", "Toutes les expéditions", ::back, "ou-back")
                UniversePage.DAY -> UniverseTopBar("Journées", "Retour aux journées", ::back, "ou-back")
                UniversePage.ROADBOOK -> UniverseTopBar("Expédition", "Retour à l'expédition", ::back, "ou-back")
                UniversePage.TERRAIN -> UniverseTopBar(if (terrainFromDay && day != null) "Journée" else "Expédition",
                    if (terrainFromDay && day != null) "Retour à la journée" else "Retour à l'expédition", ::back, "ou-back")
                UniversePage.JOURNAL -> UniverseTopBar("Expéditions", "Retour aux expéditions", ::back, "ou-back")
                UniversePage.ADVENTURE -> UniverseTopBar("Carnet", "Retour au carnet", ::back, "ou-back")
            }
            AnimatedContent(page, Modifier.weight(1f), transitionSpec = {
                depthTransition(motion, if (targetState.depth >= initialState.depth) 1 else -1)
            }, label = "universe-page") { shown ->
                val scroll = rememberScrollState()
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (loadedIndex.isFailure) {
                        Unavailable2027("Le carnet ne peut pas être lu. Aucun document n'a été réinitialisé.", { refresh() }, tag = "ou-unreadable")
                        return@Column
                    }
                    error?.let { UniverseError(it) { refresh() } }
                    when (shown) {
                        UniversePage.HOME -> HomePage(index, lived.lived.size, lived.lived.sumOf { it.photoCount }, backupMessage, { name, kind, count ->
                            when (val result = pendingCreation?.takeIf { it.name == name.trim() && it.kind == kind && it.days.size == count }
                                ?.let { ExpeditionResult.Ok(it) } ?: Expedition2027.create(name, kind, count, now())) {
                                is ExpeditionResult.Ok -> {
                                    pendingCreation = result.expedition
                                    saveExpedition(result.expedition) { expeditionId = result.expedition.id; page = UniversePage.EXPEDITION; pendingCreation = null }
                                }
                                is ExpeditionResult.Rejected -> error = result.messageFr
                            }
                        }, { id -> expeditionId = id; statement = null; page = UniversePage.EXPEDITION }, { page = UniversePage.JOURNAL }, ::exportUniverse, ::importUniverse)
                        UniversePage.EXPEDITION -> expedition?.let { exp ->
                            ExpeditionPage(exp, routesById, statement, { id -> dayId = id; page = UniversePage.DAY }, { id, delta ->
                                when (val moved = Expedition2027.moveDay(exp, id, delta, now())) {
                                    is ExpeditionResult.Ok -> { saveExpedition(moved.expedition) }
                                    is ExpeditionResult.Rejected -> error = moved.messageFr
                                }
                            }, {
                                val proposal = Expedition2027.propose(exp, routes.map { RouteOffer(it.id, it.name, it.distanceM.takeIf { d -> d.isFinite() && d > 0 }, it.ascentM) }, now())
                                val ok = proposal.result as ExpeditionResult.Ok
                                saveExpedition(ok.expedition) { statement = proposal.statementFr }
                            }, { page = UniversePage.ROADBOOK }, { openTerrain(exp.days.firstOrNull()?.id, false) }, { updated ->
                                saveExpedition(updated)
                            }, {
                                writeDocument {
                                    check(store.undoExpedition(exp.id) != null) { "Aucune modification précédente à annuler." }
                                }
                            }, routeChoicesControls)
                        } ?: Unavailable2027("Expédition introuvable. Rien n'a été supprimé par cet écran.", null, tag = "ou-missing")
                        UniversePage.DAY -> if (expedition != null && day != null) DayPage(expedition, day, routes, traces, activities, offline, coverageAreas, storedGrids, outingSignal, onPrepareOffline, onShowOnMap, onBindOffline, { updated ->
                            saveExpedition(updated)
                        }, { message -> error = message }, { openTerrain(day.id, true) }, places, onShowPlace, onSearchOsm, routeChoicesControls, zone)
                        else Unavailable2027("Journée introuvable.", null, tag = "ou-missing")
                        UniversePage.ROADBOOK -> expedition?.let { exp ->
                            RoadbookPage(Expedition2027.roadbook(exp, routesById, coverageAreas, offline), exp)
                        }
                        UniversePage.TERRAIN -> TerrainPage(expedition, routes, routesById, storedGrids, contours, revision, relief, { relief = it }, camera, { camera = it },
                            selectedPart, selectedDistance, { part, distance -> selectedPart = part; selectedDistance = distance })
                        UniversePage.JOURNAL -> JournalPage(lived, zone) { key -> adventureKey = key; page = UniversePage.ADVENTURE }
                        UniversePage.ADVENTURE -> {
                            val line = lived.lived.firstOrNull { it.key == adventureKey || it.adventureId == adventureKey }
                            if (line == null) Unavailable2027("Aventure introuvable.", null, tag = "ou-missing")
                            else AdventurePage(line, index.adventures.firstOrNull { it.id == line.adventureId }, zone, loadTraceLines, onShowTrace,
                                { store.photo(it) },
                                onDeletePhoto = { adventure, id ->
                                    writeDocument {
                                        store.saveAdventure(AdventureBook2027.deletePhoto(adventure, id))
                                        store.deletePhoto(id)
                                    }
                                },
                                onSaveAdventure = { value, after -> saveAdventure(value, after) },
                                onError = { error = it },
                                base = { forPhoto ->
                                    val existing = index.adventures.firstOrNull { it.id == line.adventureId }
                                    existing ?: activities.firstOrNull { it.id == line.activityId }?.let { activity ->
                                        val made = (AdventureBook2027.remember(activity, traces.map { it.id }.toSet(), if (forPhoto) null else expeditionId, if (forPhoto) null else dayId) as? AdventureResult.Ok)?.adventure
                                        if (forPhoto) made?.takeIf { writeDocument { store.saveAdventure(it) } } else made
                                    }
                                },
                                onPickPhoto = { adventureId ->
                                    pendingPhotoAdventure = adventureId
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                })
                        }
                    }
                    if (index.unreadable > 0) QuietNote("${index.unreadable} document(s) illisible(s) conservé(s), non interprété(s).")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.HomePage(
    index: OutdoorUniverseStore.Index,
    livedCount: Int,
    photoCount: Int,
    backupMessage: String?,
    onCreate: (String, ExpeditionKind, Int) -> Unit,
    onOpen: (String) -> Unit,
    onJournal: () -> Unit,
    onExport: (String) -> Unit,
    onImport: (String) -> Unit,
) {
    val home = OutdoorUniverseScenes2027.home(index.expeditions)
    val byId = index.expeditions.associateBy { it.id }
    UniverseHeader("Outdoor", "Expéditions et carnet", "ou-title") {
        Text("Préparer un voyage, consulter le relief reçu, retrouver une sortie déjà au journal.", style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (home.ongoing.isNotEmpty()) UniverseSection("En cours", OutdoorUniverseScenes2027.countFr(home.ongoing.size, "expédition", "expéditions", "")) {
        home.ongoing.forEach { ExpeditionCardView(it, byId[it.id]?.kind, true, onOpen) }
    }
    if (home.preparing.isNotEmpty()) UniverseSection("En préparation", OutdoorUniverseScenes2027.countFr(home.preparing.size, "expédition", "expéditions", "")) {
        home.preparing.forEach { ExpeditionCardView(it, byId[it.id]?.kind, false, onOpen) }
    }
    UniverseCard(Modifier.testTag("ou-journal"), onClick = onJournal, onClickLabel = "Ouvrir le carnet") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(OutdoorTone.lived.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                Icon(OutdoorIcons2027.Book, null, Modifier.size(26.dp), tint = OutdoorTone.lived)
            }
            Column(Modifier.weight(1f)) {
                Text("Carnet d'aventures", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(OutdoorUniverseScenes2027.livedFr(livedCount) + if (photoCount > 0) " · " + OutdoorUniverseScenes2027.countFr(photoCount, "photo", "photos", "") else "",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(SportIcons.ChevronForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (home.ended.isNotEmpty()) UniverseSection("Souvenirs d'expédition", OutdoorUniverseScenes2027.countFr(home.ended.size, "expédition", "expéditions", "")) {
        home.ended.forEach { ExpeditionCardView(it, byId[it.id]?.kind, false, onOpen) }
    }
    NewExpedition(home.isEmpty, onCreate)
    backupMessage?.let { Text(it, modifier = Modifier.testTag("ou-backup-message"), style = MaterialTheme.typography.bodyMedium) }
    Disclosure("Copie chiffrée du carnet", "ou-backup", detailFr = "Expéditions, notes et photos, sans les traces GPS", icon = OutdoorIcons2027.Lock) {
        var password by remember { mutableStateOf("") }
        OutlinedTextField(
            password,
            { password = it },
            Modifier.fillMaxWidth().testTag("ou-backup-password"),
            label = { Text("Mot de passe de la copie") },
            supportingText = { Text("12 caractères au moins. Il n'est pas conservé.") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
        )
        QuietNote("La copie contient les expéditions, les notes et les photos du carnet. Elle ne contient pas les traces GPS. Vous choisissez l'endroit du fichier. Un document différent déjà présent n'est pas écrasé.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({
                val typed = password
                password = ""
                onExport(typed)
            }, Modifier.heightIn(min = 48.dp).testTag("ou-backup-export")) { Text("Enregistrer une copie chiffrée") }
            OutlinedButton({
                val typed = password
                password = ""
                onImport(typed)
            }, Modifier.heightIn(min = 48.dp).testTag("ou-backup-import")) { Text("Restaurer une copie chiffrée") }
        }
    }
}

@Composable
private fun ExpeditionCardView(c: ExpeditionCard2027, kind: ExpeditionKind?, emphasis: Boolean, onOpen: (String) -> Unit) {
    UniverseCard(Modifier.testTag("ou-open-${c.id}"), emphasis = emphasis, onClick = { onOpen(c.id) }, onClickLabel = "Ouvrir l'expédition") {
        LabelAndTrailing(labelShare = .72f, label = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                kind?.let { Icon(OutdoorIcons2027.kind(it), null, Modifier.size(24.dp), tint = phaseColor(c.phase)) }
                Column {
                    Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${c.kindFr} · ${OutdoorUniverseScenes2027.daysFr(c.statuses.size)}", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }, trailing = { UniversePill(c.phaseFr, phaseColor(c.phase)) })
        DayStrip(c.statuses, c.progressFr, Modifier.padding(vertical = 4.dp))
        Text(c.progressFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        c.nextFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
        Text(c.routesFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NewExpedition(startOpen: Boolean, onCreate: (String, ExpeditionKind, Int) -> Unit) {
    var shown by rememberSaveable { mutableStateOf(startOpen) }
    if (!shown) {
        FilledTonalButton({ shown = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("ou-new")) {
            Icon(OutdoorIcons2027.Plus, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Préparer une nouvelle expédition")
        }
        return
    }
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(ExpeditionKind.RANDONNEE) }
    var days by rememberSaveable { mutableStateOf("5") }
    UniverseCard {
        Text(if (startOpen) "Votre première expédition" else "Nouvelle expédition", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (startOpen) QuietNote("Une expédition rassemble des journées : leurs parcours déjà obtenus, leurs arrêts, le matériel, puis les sorties vécues.")
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().testTag("ou-name"), label = { Text("Nom de l'expédition") }, singleLine = true)
        Text("Nature", style = MaterialTheme.typography.labelLarge)
        ChoiceTiles(ExpeditionKind.entries, kind, Expedition2027::kindFr, { "ou-kind-${it.name}" }, OutdoorIcons2027::kind) { kind = it }
        Stepper(days, { days = it }, "Journées", "ou-days", 1..Expedition2027.MAX_DAYS)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button({ onCreate(name, kind, days.toIntOrNull() ?: -1) }, Modifier.heightIn(min = 48.dp).testTag("ou-create")) { Text("Créer l'expédition") }
            if (!startOpen) TextButton({ shown = false }, Modifier.heightIn(min = 48.dp)) { Text("Plus tard") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.ExpeditionPage(
    exp: Expedition,
    routes: Map<String, RunningRoute>,
    statement: String?,
    onDay: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onPropose: () -> Unit,
    onRoadbook: () -> Unit,
    onTerrain: () -> Unit,
    onUpdate: (Expedition) -> Unit,
    onUndo: () -> Unit,
    routeChoicesControls: @Composable () -> Unit,
) {
    val card = OutdoorUniverseScenes2027.card(exp)
    UniverseHeader("${card.kindFr} · ${card.phaseFr}", exp.name) {
        DayStrip(card.statuses, card.progressFr, Modifier.padding(top = 4.dp))
        Text(card.progressFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        QuietNote("Aucune activité sportive n'est créée parce qu'une journée est planifiée.", Modifier.testTag("ou-no-activity"))
    }
    val large = largeText()
    @Composable fun Entry(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String, tag: String, onClick: () -> Unit) {
        UniverseCard(modifier.testTag(tag), onClick = onClick) {
            Icon(icon, null, Modifier.size(26.dp), tint = OutdoorTone.planned)
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (large) {
        Entry(Modifier, OutdoorIcons2027.Book, "Carnet de route", "Toutes les journées, lisibles sans réseau", "ou-roadbook-open", onRoadbook)
        Entry(Modifier, OutdoorIcons2027.Mountain, "Relief des journées", "Altitudes reçues, en plan ou en relief", "ou-terrain-open", onTerrain)
    } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Entry(Modifier.weight(1f).fillMaxHeight(), OutdoorIcons2027.Book, "Carnet de route", "Toutes les journées, lisibles sans réseau", "ou-roadbook-open", onRoadbook)
        Entry(Modifier.weight(1f).fillMaxHeight(), OutdoorIcons2027.Mountain, "Relief des journées", "Altitudes reçues, en plan ou en relief", "ou-terrain-open", onTerrain)
    }
    statement?.let {
        UniverseCard(emphasis = true) {
            Text("Organisation proposée", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(it, modifier = Modifier.testTag("ou-proposal"), style = MaterialTheme.typography.bodyMedium)
        }
    }
    val weeks = (exp.days.size + Expedition2027.WEEK_DAYS - 1) / Expedition2027.WEEK_DAYS
    var week by remember(exp.id) { mutableIntStateOf(0) }
    val shownWeek = week.coerceIn(0, (weeks - 1).coerceAtLeast(0))
    UniverseSection("Journées", OutdoorUniverseScenes2027.daysFr(exp.days.size)) {
        if (weeks > 1) {
            Text("Semaines", modifier = Modifier.testTag("ou-weeks"), style = MaterialTheme.typography.labelLarge)
            ChoiceTiles((0 until weeks).toList(), shownWeek, { "Semaine ${it + 1}" }, { "ou-week-$it" }) { week = it }
        }
        Column {
            val shown = exp.days.withIndex().filter { it.index / Expedition2027.WEEK_DAYS == shownWeek }
            shown.forEachIndexed { pos, (index, day) ->
                DayRow(index, exp.days.size, day, routes, pos == shown.lastIndex, onDay, onMove)
            }
        }
    }
    UniverseSection("Organiser les journées") {
        Text("Vos parcours déjà obtenus vont, dans l'ordre, aux étapes qui n'en ont pas encore. Rien d'autre n'est ajouté.",
            style = MaterialTheme.typography.bodyMedium)
        routeChoicesControls()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onPropose, Modifier.heightIn(min = 48.dp).testTag("ou-propose")) { Text("Proposer une organisation") }
            TextButton(onUndo, Modifier.heightIn(min = 48.dp).testTag("ou-undo")) { Text("Annuler la dernière modification") }
        }
    }
    UniverseSection("Matériel", "${exp.gear.count { it.packed }}/${exp.gear.size}") { GearEditor(exp, onUpdate) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayRow(
    index: Int,
    count: Int,
    day: com.programmesport.experience.outdoor.ExpeditionDay,
    routes: Map<String, RunningRoute>,
    last: Boolean,
    onDay: (String) -> Unit,
    onMove: (String, Int) -> Unit,
) {
    val routeName = day.routeId?.let { routes[it]?.name ?: "Parcours introuvable" } ?: "Sans parcours"
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(36.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(18.dp))
            DayNode(day.status)
            if (!last) Box(Modifier.width(2.dp).weight(1f).background(MaterialTheme.colorScheme.outlineVariant))
        }
        Spacer(Modifier.width(8.dp))
        UniverseCard(Modifier.weight(1f).padding(bottom = 10.dp).testTag("ou-edit-${day.id}"), onClick = { onDay(day.id) }, onClickLabel = "Ouvrir la journée") {
            Column(Modifier.testTag("ou-day-${day.id}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(OutdoorIcons2027.role(day.role), null, Modifier.size(16.dp), tint = OutdoorTone.planned)
                    Text("Journée ${index + 1} · ${Expedition2027.roleFr(day.role)}", style = MaterialTheme.typography.labelMedium, color = OutdoorTone.planned)
                }
                Text(day.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    UniversePill(Expedition2027.statusFr(day.status), statusColor(day.status))
                    day.civilDate?.let { UniversePill(it, MaterialTheme.colorScheme.onSurfaceVariant, icon = OutdoorIcons2027.Calendar) }
                }
                FactLine(OutdoorIcons2027.Trace, routeName, tint = if (day.routeId != null) OutdoorTone.planned else MaterialTheme.colorScheme.outline)
                if (day.stops.isNotEmpty()) FactLine(OutdoorIcons2027.Pin, OutdoorUniverseScenes2027.countFr(day.stops.size, "arrêt déclaré", "arrêts déclarés", ""))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UniverseIconButton(OutdoorIcons2027.ArrowUp, "Plus tôt : journée ${index + 1}", "ou-earlier-${day.id}", enabled = index > 0) { onMove(day.id, -1) }
                Box(Modifier.rotate(180f)) {
                    UniverseIconButton(OutdoorIcons2027.ArrowUp, "Plus tard : journée ${index + 1}", "ou-later-${day.id}", enabled = index < count - 1) { onMove(day.id, 1) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.DayPage(
    exp: Expedition,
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
    onSave: (Expedition) -> Unit,
    onError: (String) -> Unit,
    onTerrain: () -> Unit,
    places: List<OfflineMapFeature> = emptyList(),
    onShowPlace: (Double, Double) -> Unit = { _, _ -> },
    onSearchOsm: (suspend (com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse)? = null,
    routeChoicesControls: @Composable () -> Unit = {},
    zone: ZoneId = ZoneId.systemDefault(),
) {
    fun apply(result: ExpeditionResult, after: () -> Unit = {}) = when (result) {
        is ExpeditionResult.Ok -> { onSave(result.expedition); after() }
        is ExpeditionResult.Rejected -> onError(result.messageFr)
    }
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
    val position = exp.days.indexOfFirst { it.id == day.id }
    val hint = route?.let { offline(it.id) }
    val facts = route?.let { Expedition2027.facts(it, offline(it.id), coverageAreas(it.id)) }
    val stored = route?.let { storedGrids[it.id] }
    val freshGrid = route?.let { AltitudeCorridor2027.matching(it, stored) }
    UniverseHeader("Journée ${position + 1} sur ${exp.days.size} · ${Expedition2027.roleFr(day.role)}", day.title, "ou-day-title") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            UniversePill("État : ${Expedition2027.statusFr(day.status)}", statusColor(day.status), Modifier.testTag("ou-day-status"))
        }
        day.civilDate?.let { FactLine(OutdoorIcons2027.Calendar, "Date civile choisie : $it. Sans heure.", Modifier.testTag("ou-day-date-shown")) }
        if (day.notes.isNotBlank()) Text(day.notes, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("ou-day-notes-shown"))
    }

    UniverseSection("Parcours") {
        if (route != null && facts != null && hint != null) {
            UniverseCard {
                Text(route.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FactLine(OutdoorIcons2027.Trace, facts.distanceFr, tint = OutdoorTone.planned, strong = true)
                FactLine(OutdoorIcons2027.Mountain, facts.ascentFr, tint = OutdoorTone.planned)
                FactLine(OutdoorIcons2027.Watch, facts.durationFr, tint = OutdoorTone.planned)
                QuietNote(facts.provenanceFr, Modifier.padding(start = 30.dp).testTag("ou-provenance"))
                facts.terrainFr.forEach { FactLine(null, it) }
                if (facts.unknownFr.isNotEmpty()) {
                    Text("À vérifier sur place", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                    facts.unknownFr.forEach { FactLine(OutdoorIcons2027.Info, it) }
                }
                FactLine(SportIcons.Download, facts.offlineFr, Modifier.testTag("ou-offline"), tint = offlineColor(hint))
                QuietNote(facts.sectionsFr, Modifier.padding(start = 30.dp).testTag("ou-sections"))
                when {
                    freshGrid != null -> FactLine(OutdoorIcons2027.Mountain, freshGrid.summaryFr, Modifier.testTag("ou-altitude"))
                    stored != null -> FactLine(OutdoorIcons2027.Info, "Une grille d'altitude existe pour un autre tracé. Elle n'est pas affichée.", Modifier.testTag("ou-altitude-stale"))
                    else -> FactLine(OutdoorIcons2027.Info, "Pas de grille d'altitude préparée pour cette journée.", Modifier.testTag("ou-altitude-absent"))
                }
                FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ onShowOnMap(route.id) }, Modifier.heightIn(min = 48.dp).testTag("ou-classic-map")) { Text("Voir sur la carte") }
                    OutlinedButton(onTerrain, Modifier.heightIn(min = 48.dp).testTag("ou-day-terrain")) { Text("Relief de cette journée") }
                    OutlinedButton({ onPrepareOffline(route) }, Modifier.heightIn(min = 48.dp).testTag("ou-prepare-map")) { Text("Préparer la carte hors ligne") }
                }
            }
        } else {
            Text(if (day.routeId == null) "Aucun parcours associé. Choisissez-en un parmi ceux déjà obtenus : aucun n'est calculé ici."
                else "Parcours introuvable. Il n'est pas recréé.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onTerrain, Modifier.heightIn(min = 48.dp).testTag("ou-day-terrain")) { Text("Relief de cette journée") }
        }
        Disclosure(if (route != null) "Changer de parcours" else "Choisir un parcours", "ou-route-choose", initiallyOpen = route == null,
            detailFr = "Parcours déjà obtenus") {
            routeChoicesControls()
            if (routes.isEmpty()) QuietNote("Aucun parcours enregistré pour l'instant. Composez-en un dans le planificateur.")
            routes.forEach { item ->
                val on = item.id == day.routeId
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).heightIn(min = 52.dp)
                    .selectable(on, role = Role.RadioButton) { apply(Expedition2027.attachRoute(exp, day.id, item.id, System.currentTimeMillis())) }
                    .testTag("ou-route-${item.id}").padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (on) OutdoorIcons2027.Check else OutdoorIcons2027.Trace, null, Modifier.size(22.dp), tint = if (on) OutdoorTone.planned else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = if (on) FontWeight.SemiBold else null)
                }
            }
        }
    }

    UniverseSection("Déroulement") {
        ChoiceTiles(DayStatus.entries, day.status, Expedition2027::statusFr, { "ou-status-${it.name}" }) {
            apply(Expedition2027.setStatus(exp, day.id, it, System.currentTimeMillis()))
        }
        Text("Rôle de la journée", style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("ou-role"))
        ChoiceTiles(DayRole.entries, day.role, Expedition2027::roleFr, { "ou-role-${it.name}" }, OutdoorIcons2027::role) {
            apply(Expedition2027.setRole(exp, day.id, it, System.currentTimeMillis()))
        }
    }

    UniverseSection("Sortie vécue") {
        val trace = day.traceId?.let { id -> traces.firstOrNull { it.id == id } }
        val activity = day.activityId?.let { id -> activities.firstOrNull { it.id == id } }
        when {
            day.traceId == null && day.activityId == null -> QuietNote("Aucune trace ni activité rattachée. Une journée prévue ne devient pas une sortie vécue toute seule.")
            else -> UniverseCard {
                if (day.traceId != null) FactLine(OutdoorIcons2027.Trace, "Trace rattachée : ${trace?.title ?: "trace absente de l'appareil"}", tint = OutdoorTone.lived, strong = true)
                if (day.activityId != null) FactLine(OutdoorIcons2027.Check, "Activité du journal : ${activity?.notes ?: activity?.sport ?: "absente du journal"}", tint = OutdoorTone.lived)
                activity?.takeIf { it.zone.isNotBlank() }?.let {
                    QuietNote("Fuseau de l'activité enregistrée : ${it.zone}. La date civile de la journée n'est pas convertie.", Modifier.testTag("ou-zone"))
                }
            }
        }
        val outdoorActivities = activities.filter(AdventureBook2027::isOutdoor)
        Disclosure("Rattacher une trace ou une activité", "ou-lived-attach",
            initiallyOpen = day.traceId == null && day.activityId == null && (traces.isNotEmpty() || outdoorActivities.isNotEmpty())) {
            if (traces.isEmpty() && outdoorActivities.isEmpty()) QuietNote("Aucune trace enregistrée ni sortie Outdoor au journal.")
            if (traces.isNotEmpty()) Text("Traces enregistrées", style = MaterialTheme.typography.labelLarge)
            traces.forEach { item ->
                LinkRow(item.title, item.id == day.traceId, OutdoorIcons2027.Trace, "ou-trace-${item.id}") {
                    apply(Expedition2027.attachTrace(exp, day.id, item.id, System.currentTimeMillis()))
                }
            }
            if (outdoorActivities.isNotEmpty()) Text("Sorties du journal", style = MaterialTheme.typography.labelLarge)
            outdoorActivities.forEach { item ->
                val title = (item.notes ?: item.sport) + (OutdoorUniverseScenes2027.dateFr(item.at, zone)?.let { " · $it" } ?: "")
                LinkRow(title, item.id == day.activityId, OutdoorIcons2027.Check, "ou-activity-${item.id}") {
                    val traceId = AdventureBook2027.traceId(item, traces.map { it.id }.toSet())
                    apply(Expedition2027.attachActivity(exp, day.id, item.id, traceId, System.currentTimeMillis()))
                }
            }
        }
    }

    UniverseSection("Arrêts", OutdoorUniverseScenes2027.countFr(day.stops.size, "arrêt", "arrêts", "Aucun")) {
        day.stops.forEach { stop ->
            val where = if (stop.lat != null && stop.lon != null) "Position enregistrée." else "Sans position."
            val water = if (stop.kind == StopKind.WATER) stop.waterFr.ifBlank { "Potabilité inconnue." } else ""
            UniverseCard {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(OutdoorIcons2027.stop(stop.kind), null, Modifier.size(24.dp), tint = OutdoorTone.planned)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${Expedition2027.stopFr(stop.kind)} : ${stop.name}", modifier = Modifier.testTag("ou-stop-${stop.id}"),
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOf(where, water).filter { it.isNotBlank() }.joinToString(" "), modifier = Modifier.testTag("ou-stop-detail-${stop.id}"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (stop.positionSourceFr.isNotBlank()) QuietNote(stop.positionSourceFr)
                    }
                    IconButton({ apply(Expedition2027.removeStop(exp, day.id, stop.id, System.currentTimeMillis())) },
                        Modifier.size(48.dp).testTag("ou-remove-stop-${stop.id}").semantics { contentDescription = "Retirer cet arrêt : ${stop.name}" }) {
                        Icon(SportIcons.Delete, null)
                    }
                }
                val lat = stop.lat
                val lon = stop.lon
                if (lat != null && lon != null) {
                    TextButton({ onShowPlace(lat, lon) }, Modifier.heightIn(min = 48.dp).testTag("ou-show-stop-${stop.id}")) { Text("Voir cet arrêt sur la carte") }
                }
            }
        }
        Disclosure("Ajouter un arrêt déclaré", "ou-stop-compose", initiallyOpen = day.stops.isEmpty(), icon = OutdoorIcons2027.Plus) {
            var stopName by remember(day.id) { mutableStateOf("") }
            var stopKind by remember(day.id) { mutableStateOf(StopKind.PAUSE) }
            var stopLat by remember(day.id) { mutableStateOf("") }
            var stopLon by remember(day.id) { mutableStateOf("") }
            OutlinedTextField(stopName, { stopName = it }, Modifier.fillMaxWidth().testTag("ou-stop-name"), label = { Text("Arrêt déclaré") }, singleLine = true)
            ChoiceTiles(StopKind.entries, stopKind, Expedition2027::stopFr, { "ou-stop-kind-${it.name}" }, OutdoorIcons2027::stop) { stopKind = it }
            Disclosure("Position précise, facultative", "ou-stop-position", detailFr = "Deux coordonnées choisies, jamais devinées depuis le nom") {
                OutlinedTextField(stopLat, { stopLat = it }, Modifier.fillMaxWidth().testTag("ou-stop-lat"), label = { Text("Latitude choisie, facultative") }, singleLine = true)
                OutlinedTextField(stopLon, { stopLon = it }, Modifier.fillMaxWidth().testTag("ou-stop-lon"), label = { Text("Longitude choisie, facultative") }, singleLine = true)
            }
            QuietNote("Le nom seul ne place pas l'arrêt. Les deux coordonnées viennent d'un choix ou d'une source déjà obtenue. La potabilité d'un point d'eau reste inconnue si elle n'est pas fournie.")
            Button({
                val lat = stopLat.trim().replace(',', '.').toDoubleOrNull()
                val lon = stopLon.trim().replace(',', '.').toDoubleOrNull()
                apply(Expedition2027.addStop(exp, day.id, stopKind, stopName, "", System.currentTimeMillis(), lat, lon)) { stopName = ""; stopLat = ""; stopLon = "" }
            }, Modifier.heightIn(min = 48.dp).testTag("ou-add-stop")) { Text("Ajouter l'arrêt déclaré") }
        }
    }

    UniverseSection("Lieux utiles") {
        val offered = places.mapNotNull { com.programmesport.experience.outdoor.UsefulPlace2027.from(it) }.take(24)
        QuietNote(
            if (offered.isEmpty()) "Aucun lieu du paquet hors ligne ouvert pour cette vue. Un nom ne crée pas de position."
            else "Lieux du paquet hors ligne déjà ouvert. Une pièce jointe reprend la position reçue. Ce n'est pas un détour calculé.",
            Modifier.testTag("ou-places"),
        )
        offered.take(8).forEach { place ->
            PlaceCard(Expedition2027.stopFr(place.kind), place.kind, place.name, place.detailFr, "", null, "ou-place-${place.featureId}",
                attachTag = "ou-attach-place-${place.featureId}", onAttach = {
                    apply(Expedition2027.addStop(exp, day.id, place.kind, place.name, place.detailFr, System.currentTimeMillis(), place.lat, place.lon, place.sourceFr, place.waterFr))
                })
        }
        OsmSearchBlock(exp, day, route, onSearchOsm, onSave, onError, onShowPlace)
    }

    UniverseSection("Titre, date et notes") {
        Disclosure("Modifier la journée", "ou-day-edit", icon = SportIcons.Edit) {
            var titleDraft by remember(day.id, day.title) { mutableStateOf(day.title) }
            OutlinedTextField(titleDraft, { titleDraft = it }, Modifier.fillMaxWidth().testTag("ou-day-title-edit"), label = { Text("Titre de la journée") }, singleLine = true)
            OutlinedButton({ apply(Expedition2027.retitleDay(exp, day.id, titleDraft, System.currentTimeMillis())) },
                Modifier.heightIn(min = 48.dp).testTag("ou-save-title")) { Text("Enregistrer le titre") }
            var dateDraft by remember(day.id, day.civilDate) { mutableStateOf(day.civilDate.orEmpty()) }
            OutlinedTextField(dateDraft, { dateDraft = it }, Modifier.fillMaxWidth().testTag("ou-day-date"), label = { Text("Date civile AAAA-MM-JJ") }, singleLine = true,
                supportingText = { Text("Sans heure : aucun fuseau n'est appliqué.") })
            OutlinedButton({ apply(Expedition2027.setDate(exp, day.id, dateDraft, System.currentTimeMillis())) },
                Modifier.heightIn(min = 48.dp).testTag("ou-save-date")) { Text("Enregistrer la date") }
            var notes by remember(day.id, day.notes) { mutableStateOf(day.notes) }
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth().heightIn(min = 96.dp).testTag("ou-day-notes"), label = { Text("Notes de la journée") })
            OutlinedButton({ apply(Expedition2027.setNotes(exp, day.id, notes, System.currentTimeMillis())) },
                Modifier.heightIn(min = 48.dp).testTag("ou-save-notes")) { Text("Enregistrer les notes") }
        }
    }
}

@Composable
private fun LinkRow(title: String, on: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, tag: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).heightIn(min = 52.dp).selectable(on, role = Role.RadioButton, onClick = onClick)
        .testTag(tag).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (on) OutdoorIcons2027.Check else icon, null, Modifier.size(22.dp), tint = if (on) OutdoorTone.lived else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = if (on) FontWeight.SemiBold else null)
    }
}

/** Un lieu reçu (paquet hors ligne ou OpenStreetMap) : sa nature, son nom, ses précisions et sa source, mot pour mot. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceCard(kindFr: String, kind: StopKind, name: String, detailFr: String, waterFr: String, sourceFr: String?, tag: String,
    sourceTag: String? = null, attachTag: String, onAttach: () -> Unit, mapTag: String? = null, onMap: (() -> Unit)? = null) {
    UniverseCard {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(OutdoorIcons2027.stop(kind), null, Modifier.size(24.dp), tint = OutdoorTone.planned)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("$kindFr : $name. $detailFr $waterFr".trim(), modifier = Modifier.testTag(tag), style = MaterialTheme.typography.bodyMedium)
                sourceFr?.let { QuietNote(it, if (sourceTag != null) Modifier.testTag(sourceTag) else Modifier) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onAttach, Modifier.heightIn(min = 48.dp).testTag(attachTag)) { Text("Rattacher ce lieu à la journée") }
            if (onMap != null && mapTag != null) TextButton(onMap, Modifier.heightIn(min = 48.dp).testTag(mapTag)) { Text("Voir ce lieu sur la carte") }
        }
    }
}

@Composable
private fun OsmSearchBlock(
    exp: Expedition,
    day: com.programmesport.experience.outdoor.ExpeditionDay,
    route: RunningRoute?,
    onSearchOsm: (suspend (com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse)?,
    onSave: (Expedition) -> Unit,
    onError: (String) -> Unit,
    onShowPlace: (Double, Double) -> Unit,
) {
    val decision = com.programmesport.OsmPlaces.decide(route?.points.orEmpty())
    UniverseCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(OutdoorIcons2027.Pin, null, Modifier.size(22.dp), tint = OutdoorTone.planned)
            Text("Lieux OpenStreetMap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            "Lieux utiles OpenStreetMap : la recherche part seulement si vous la lancez, et n'envoie que la boîte du parcours prévu. Aucune note, photo ou trace enregistrée n'est envoyée. Un échec ne prouve pas qu'un lieu n'existe pas.",
            modifier = Modifier.testTag("ou-osm-consent"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (decision) {
            is com.programmesport.OsmPlaces.BoxDecision.Refused -> Text(decision.messageFr, modifier = Modifier.testTag("ou-osm-refused"))
            is com.programmesport.OsmPlaces.BoxDecision.Ready -> {
                val cached = exp.osmLookups.firstOrNull { it.bboxKey == decision.box.key }
                val freshFailure = cached != null && cached.failureFr.isNotEmpty() && System.currentTimeMillis() - cached.fetchedAt < 30 * 60_000
                if (cached != null && cached.failureFr.isEmpty()) {
                    Text("Résultat déjà obtenu pour cette zone. Aucune nouvelle requête.", modifier = Modifier.testTag("ou-osm-cached"), style = MaterialTheme.typography.bodyMedium)
                    QuietNote(cached.licenceFr)
                    if (cached.noticeFr.isNotBlank()) QuietNote(cached.noticeFr)
                } else if (freshFailure) {
                    Text(cached!!.failureFr, modifier = Modifier.testTag("ou-osm-failure"))
                } else if (onSearchOsm == null) {
                    Text("Recherche OpenStreetMap non branchée dans cet écran.", modifier = Modifier.testTag("ou-osm-off"))
                } else {
                    val scope = rememberCoroutineScope()
                    var busy by remember(day.id) { mutableStateOf(false) }
                    FilledTonalButton({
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
                                    is ExpeditionResult.Ok -> onSave(saved.expedition)
                                    is ExpeditionResult.Rejected -> onError(saved.messageFr)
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
                    if (busy) Reading2027("Demande envoyée à OpenStreetMap pour la boîte du parcours…", tag = "ou-osm-reading")
                }
            }
        }
    }
    val cached = (decision as? com.programmesport.OsmPlaces.BoxDecision.Ready)?.let { d -> exp.osmLookups.firstOrNull { it.bboxKey == d.box.key } }
    if (cached != null && cached.failureFr.isEmpty()) OsmPlaceList(exp, day, cached.places, onSave, onError, onShowPlace)
}

@Composable
private fun OsmPlaceList(
    exp: Expedition,
    day: com.programmesport.experience.outdoor.ExpeditionDay,
    places: List<com.programmesport.experience.outdoor.CachedOsmPlace>,
    onSave: (Expedition) -> Unit,
    onError: (String) -> Unit,
    onShowPlace: (Double, Double) -> Unit,
) {
    var filter by remember { mutableStateOf("ALL") }
    val filters = listOf("ALL" to "Tous", "WATER" to "Eau", "LODGING" to "Hébergement", "SUPPLY" to "Ravitaillement", "PRACTICAL" to "Pratique")
    ChoiceTiles(filters.map { it.first }, filter, { key -> filters.first { it.first == key }.second }, { "ou-osm-filter-$it" }) { filter = it }
    val shown = places.filter { filter == "ALL" || it.kind.name == filter }
    if (shown.isEmpty()) QuietNote("Aucun lieu de ce filtre dans le résultat enregistré.", Modifier.testTag("ou-osm-empty"))
    shown.forEachIndexed { index, place ->
        PlaceCard(Expedition2027.stopFr(place.kind), place.kind, place.name, place.detailFr, place.waterFr, place.sourceFr, "ou-osm-$index",
            sourceTag = "ou-osm-source-$index", attachTag = "ou-osm-attach-$index", onAttach = {
                when (val result = Expedition2027.addStop(exp, day.id, place.kind, place.name, place.detailFr, System.currentTimeMillis(), place.lat, place.lon, place.sourceFr, place.waterFr)) {
                    is ExpeditionResult.Ok -> onSave(result.expedition)
                    is ExpeditionResult.Rejected -> onError(result.messageFr)
                }
            }, mapTag = "ou-osm-map-$index", onMap = { onShowPlace(place.lat, place.lon) })
    }
}

@Composable
private fun GearEditor(exp: Expedition, onUpdate: (Expedition) -> Unit) {
    Text(OutdoorUniverseScenes2027.gearFr(exp), modifier = Modifier.testTag("ou-gear-count"), style = MaterialTheme.typography.bodyMedium)
    if (exp.gear.isNotEmpty()) UniverseCard {
        exp.gear.forEach { item ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).heightIn(min = 52.dp)
                .toggleable(item.packed, role = Role.Checkbox) {
                    when (val result = Expedition2027.toggleGear(exp, item.id, System.currentTimeMillis())) {
                        is ExpeditionResult.Ok -> onUpdate(result.expedition)
                        is ExpeditionResult.Rejected -> Unit
                    }
                }.testTag("ou-gear-toggle-${item.id}"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Checkbox(item.packed, null)
                Column(Modifier.weight(1f)) {
                    Text(item.label, modifier = Modifier.testTag("ou-gear-${item.id}"), style = MaterialTheme.typography.bodyLarge)
                    Text(Expedition2027.slotFr(item.slot) + if (item.packed) " · pris" else " · à prendre", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({
                    when (val result = Expedition2027.removeGear(exp, item.id, System.currentTimeMillis())) {
                        is ExpeditionResult.Ok -> onUpdate(result.expedition)
                        is ExpeditionResult.Rejected -> Unit
                    }
                }, Modifier.size(48.dp).testTag("ou-gear-remove-${item.id}").semantics { contentDescription = "Retirer l'objet : ${item.label}" }) {
                    Icon(SportIcons.Delete, null)
                }
            }
        }
    }
    var label by remember(exp.id) { mutableStateOf("") }
    OutlinedTextField(label, { label = it }, Modifier.fillMaxWidth().testTag("ou-gear-label"), label = { Text("Objet à ajouter") }, singleLine = true)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({
            when (val result = Expedition2027.addGear(exp, GearSlot.OTHER, label, System.currentTimeMillis())) {
                is ExpeditionResult.Ok -> { onUpdate(result.expedition); label = "" }
                is ExpeditionResult.Rejected -> Unit
            }
        }, Modifier.heightIn(min = 48.dp).testTag("ou-gear-add")) { Text("Ajouter l'objet") }
        TextButton({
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
}

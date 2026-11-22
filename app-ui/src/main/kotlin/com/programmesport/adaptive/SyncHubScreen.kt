package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.health.connect.client.PermissionController
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.health.ArchiveRead
import com.programmesport.experience.health.BackfillChannel
import com.programmesport.experience.health.HealthSources2027
import com.programmesport.experience.health.HubAction
import com.programmesport.experience.health.SourceKey
import com.programmesport.experience.health.SourceRow
import com.programmesport.experience.health.SourcesFacts
import com.programmesport.experience.health.SourcesHub
import com.programmesport.experience.health.SyncTone
import com.programmesport.healtharchive.HealthImportSource

/**
 * « Données et sources » : d'où viennent les données, ce qui a réellement été lu et quand, ce qui attend, et le geste
 * utile maintenant.
 *
 * ## Bêta 0.46, P1-2 (B28 à B30)
 *
 * La page ouvrait sur un « Retour » pleine largeur, puis deux boutons primaires de même poids (« Samsung Health
 * direct », « Health Connect · archive multi-sources ») sous la synchronisation complète, et cinq blocs empilés. Elle
 * dit maintenant, dans l'ordre : l'état ([HealthSources2027] — dernière lecture réussie, tentative plus récente, une
 * seule action selon l'état), les sources en rangées distinctes avec leur disponibilité réelle (Samsung direct, Health
 * Connect, fichiers TCX/GPX), où consulter et corriger, puis, replié, le diagnostic : les lectures automatiques et
 * leurs trois arrêts, les bilans d'archive, la vérification et ses tentatives, l'origine du journal, le registre.
 *
 * ## Ce qui ne change pas (cycle 0.38)
 *
 * Ce que la vérification a produit vient de [SyncRuns.outcomeOf] — donc de ce qui a été observé — et vit dans le
 * journal, sous `sync_run`. Une actualisation ne peut pas produire [SyncRunOutcome.COMPLETED] : elle regarde, elle
 * n'importe pas. Les écritures, les permissions et le SDK Samsung ne sont pas touchés par cette page : elle lit des
 * faits déjà tenus par l'hôte et ouvre les écrans existants.
 */
@Composable
fun SyncHubScreen(
    vm: AppModel,
    state: Snapshot,
    dismiss: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    onOpenFileImport: () -> Unit,
    /**
     * Les traces GPX. Elles sont importables depuis toujours — dans le planificateur de
     * parcours, où personne venu chercher « importer un fichier » ne va regarder. Le centre
     * de synchronisation est l'endroit où l'on cherche un import ; l'y nommer coûte une
     * ligne et évite de conclure que la fonction n'existe pas.
     */
    onOpenRoutes: () -> Unit,
    onOpenSamsungHealth: (() -> Unit)? = null,
    onOpenHealthArchive: (() -> Unit)? = null,
    /** L'écran de revue de l'aperçu de synchronisation (séances, mesures, distances à confirmer). */
    onOpenPreviewReview: (() -> Unit)? = null,
    /** La bibliothèque Santé en consultation : une mesure, sa source, son original. */
    onOpenHealthLibrary: (() -> Unit)? = null,
    samsungInBuild: Boolean = BuildConfig.SAMSUNG_HEALTH_SDK,
    archiveOverride: com.programmesport.healtharchive.HealthDataStore? = null,
) {
    val scope = rememberCoroutineScope()
    var isSyncing by remember { mutableStateOf(false) }
    var coverage by rememberSaveable { mutableStateOf(false) }
    val diagnostics = rememberSaveable { mutableStateOf(false) }
    if (coverage) {
        HealthDataCoverageScreen(
            dismiss = { coverage = false },
            archive = onOpenHealthArchive ?: onOpenHealthConnect,
            sources = { coverage = false; diagnostics.value = true },
        )
        return
    }
    // Recalculé à chaque nouvelle version du journal : consigner un compte rendu remplace
    // l'entrée de même identifiant, donc le NOMBRE d'entrées, lui, ne bouge pas.
    val now = remember(state, isSyncing) { System.currentTimeMillis() }

    // Même une actualisation d'ouverture passe par la frontière : `LaunchedEffect` lance dans
    // la portée de la composition, et une exception y ferme l'application aussi sûrement que
    // dans un `onClick`.
    LaunchedEffect(Unit) { runGuarded(vm, "l'ouverture du centre") { vm.refreshHealthPreview() } }

    val healthRun = SyncRuns.latest(state.syncRuns, "health_connect")
    // Synchronisation lisible (WC-G46-SYNC-01) : lecture → aperçu → confirmation → journal, et trois arrêts distincts.
    val importState by vm.health.state.collectAsState()
    val autoState by vm.healthAuto.preferences.state.collectAsState()
    val autoAccess by vm.healthAuto.access.collectAsState()
    val autoError by vm.healthAuto.error.collectAsState()
    LaunchedEffect(Unit) { runGuarded(vm, "l'état des lectures automatiques") { vm.healthAuto.refresh() } }
    val baseSyncFacts = remember(importState, autoState, autoAccess, autoError, now) {
        healthSyncFacts(autoAccess ?: importState.access, autoState, importState.review != null, importState.busy, autoError, now)
    }
    var syncRevision by remember { mutableIntStateOf(0) }
    val syncFacts = rememberHealthSyncResult(vm, state, baseSyncFacts, archiveOverride, syncRevision)
    val syncScene = remember(syncFacts) { com.programmesport.experience.health.HealthSync.scene(
        syncFacts.copy(autoEnabled = syncFacts.autoEnabled || syncFacts.openingSync.isNotEmpty())) }
    // Les bilans locaux des deux canaux d'archive : métadonnées seulement, aucune source appelée.
    val archive = rememberHealthArchiveChannels(archiveOverride)
    val fileActivities = remember(state.activities) {
        state.activities.count { a -> a.sources.any { it.dataDomain == SourceDataDomain.USER_FILE } }
    }
    val hub = remember(syncFacts, syncScene, archive.channels, archive.error, samsungInBuild, fileActivities) {
        HealthSources2027.of(SourcesFacts(
            sync = syncFacts,
            scene = syncScene,
            archive = when { archive.error -> ArchiveRead.FAILED; archive.channels == null -> ArchiveRead.LOADING; else -> ArchiveRead.READY },
            samsung = archive.channels?.firstOrNull { it.source == HealthImportSource.SAMSUNG_DIRECT }?.sourcesFacts(),
            healthConnect = archive.channels?.firstOrNull { it.source == HealthImportSource.HEALTH_CONNECT }?.sourcesFacts(),
            samsungInBuild = samsungInBuild,
            fileActivities = fileActivities,
        ))
    }
    val openHealthConnectArchive = onOpenHealthArchive ?: onOpenHealthConnect
    var automaticSettings by rememberSaveable { mutableStateOf(false) }
    if (automaticSettings) { HealthAutoSettings(vm.healthAuto) { automaticSettings = false }; return }
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        scope.launchGuarded(vm, "les autorisations Santé") {
            vm.refreshHealthPreview(); vm.healthAuto.refresh(); syncRevision++
            if (autoState.config.enabled) vm.healthAuto.readNow()
        }
    }
    val authorizeSource: (String) -> Unit = { key ->
        if (key.startsWith("samsung_direct")) scope.launchGuarded(vm, "les autorisations Samsung Health") {
            val granted = requestSamsungSyncPermissions(requireNotNull(context.healthActivity()))
            if (!granted) vm.message.value = "Autorisations partielles : les familles non autorisées restent indiquées."
            else onOpenSamsungHealth?.invoke()
            syncRevision++
        } else try {
            permissionLauncher.launch(com.programmesport.healtharchive.AndroidHealthConnectArchiveTransport.types.keys
                .map { com.programmesport.healtharchive.AndroidHealthConnectArchiveTransport.permission(it) }.toSet())
        } catch (t: Throwable) {
            if (ScreenFailures.fatal(t)) throw t
            vm.message.value = "Impossible d'ouvrir les autorisations Health Connect. Réessaie."
        }
    }
    val pauseSync: () -> Unit = {
        scope.launchGuarded(vm, "la mise en pause Santé") {
            val pausedConfig = autoState.config
            withContext(Dispatchers.IO) {
                val store = archiveOverride ?: com.programmesport.healtharchive.HealthDataFiles.open(context)
                store.pauseHealthOpeningChoices(pausedConfig.enabled)
            }
            vm.healthAuto.configure(pausedConfig.copy(enabled = false))
            syncRevision++
        }
    }
    val resumeSync: () -> Unit = {
        scope.launchGuarded(vm, "la reprise des lectures") {
            val (resumeLegacy, samsungKnown) = withContext(Dispatchers.IO) {
                val store = archiveOverride ?: com.programmesport.healtharchive.HealthDataFiles.open(context)
                val legacy = store.resumeHealthOpeningChoices()
                val opening = healthOpeningFacts(store)
                // Navigation owns local facts, including a choice just restored by
                // this action; the display projection may still be loading.
                val samsung = BackfillChannel.SAMSUNG_DIRECT in opening.channels || opening.samsungDirectActive ||
                    store.importMilestones()[HealthImportSource.SAMSUNG_DIRECT].orEmpty().isNotEmpty() ||
                    store.pendingImports(HealthImportSource.SAMSUNG_DIRECT).isNotEmpty()
                legacy to samsung
            }
            syncRevision++
            val samsung = samsungKnown && onOpenSamsungHealth != null
            // A first legacy opt-in keeps its existing explicit path. Resuming an
            // archive-only pause must not create a legacy Health Connect consent.
            val enableLegacy = resumeLegacy == true || (resumeLegacy == null && !samsung)
            if (enableLegacy && autoState.config.categories.isNotEmpty())
                vm.healthAuto.configure(autoState.config.copy(enabled = true))
            if (samsung) onOpenSamsungHealth?.invoke()
            else if (autoState.config.categories.isEmpty()) onOpenHealthConnect()
        }
    }
    val runSync: (com.programmesport.experience.health.SyncAction) -> Unit = { action ->
        // Vérification finale du S21+ : « 37 à valider » n'ouvrait rien quand les changements attendaient dans l'aperçu de la
        // synchronisation (pont D-61 compris). Ils ouvrent maintenant son écran de revue, celui qui confirme.
        if (action == com.programmesport.experience.health.SyncAction.REVIEW && onOpenPreviewReview != null &&
            vm.health.state.value.review?.let { it.records.isNotEmpty() || it.deletions.isNotEmpty() } == true) onOpenPreviewReview()
        else if (action == com.programmesport.experience.health.SyncAction.REVIEW) when (syncFacts.result?.reviewSource) {
            "health_connect_legacy" -> onOpenHealthConnect()
            "health_connect" -> openHealthConnectArchive()
            "samsung_direct" -> onOpenSamsungHealth?.invoke()
            else -> onOpenHealthConnect()
        }
        else if (action == com.programmesport.experience.health.SyncAction.GRANT) authorizeSource(
            syncFacts.result?.families?.firstOrNull { it.authorized == false }?.key ?: "health_connect")
        else if (action == com.programmesport.experience.health.SyncAction.RESUME) resumeSync()
        else if (syncFacts.result?.sourceFr?.contains("Samsung Health") == true && onOpenSamsungHealth != null) onOpenSamsungHealth()
        else when (action) {
            com.programmesport.experience.health.SyncAction.READ_NOW -> { vm.healthAuto.onVisible(); vm.healthAuto.readNow() }
            else -> onOpenHealthConnect()
        }
    }

    Page(title = "") {
        // Un retour en lien, comme les autres pages 2027 : le système « Retour » fait la même chose (MainActivity).
        TextButton(dismiss, Modifier.heightIn(min = 48.dp).testTag("sync-back"), contentPadding = PaddingValues(horizontal = 0.dp),
            shape = RoundedCornerShape(8.dp)) {
            Icon(SportIcons.Back, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Retour")
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.unit)) {
            FitText("Données et sources", MaterialTheme.typography.headlineMedium, Modifier.semantics { heading() })
            Text("Ton historique, relié à ses origines.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        HealthSyncOverview2027(syncScene, onPrimary = runSync, showCalculation=false,
            onAuthorize = authorizeSource,
            automatic = autoState.config.enabled || syncFacts.openingSync.isNotEmpty(),
            onAutomatic = { enabled ->
                if (!enabled) pauseSync()
                else resumeSync()
            },
            onStop = { kind -> when (kind) {
                com.programmesport.experience.health.StopKind.PAUSE -> pauseSync()
                com.programmesport.experience.health.StopKind.DISCONNECT -> scope.launchGuarded(vm, "la déconnexion") { vm.healthAuto.disable(); vm.health.disconnect() }
                com.programmesport.experience.health.StopKind.ERASE -> Unit
            } },
            advanced = {
                TextButton({ automaticSettings = true }) { Text("Horaires et familles à synchroniser") }
                TextButton(onOpenSamsungHealth ?: openHealthConnectArchive) { Text("Importer aussi l'historique plus ancien") }
        SourcesOverview2027(hub,
            onAction = { action ->
                when (action) {
                    HubAction.SYNC -> hub.syncAction?.let(runSync)
                    HubAction.OPEN_SAMSUNG -> onOpenSamsungHealth?.invoke()
                    HubAction.OPEN_HEALTH_CONNECT_ARCHIVE -> openHealthConnectArchive()
                }
            },
            onOpenSamsung = onOpenSamsungHealth, onOpenHealthConnect = openHealthConnectArchive,
            onOpenFileImport = onOpenFileImport, onOpenRoutes = onOpenRoutes, showCalculation=false)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionHeader("Consulter et corriger")
            ListRow("", "État de mes données", "Ce qui est présent, jour par jour, par source et par catégorie", icon = OutdoorIcons2027.Calendar,
                modifier = Modifier.testTag("health-coverage-entry")) { coverage = true }
            onOpenHealthLibrary?.let {
                ListRow("", "Bibliothèque Santé", "Une mesure, sa source et son original ; corriger ou masquer une valeur", icon = SportIcons.Library,
                    modifier = Modifier.testTag("sources-library"), onClick = it)
            }
            QuietNote("Ton journal sportif : ${plural(state.activities.size, "activité", "activités")} · " +
                "${plural(state.observations.size, "relevé", "relevés")} · ${plural(state.tests.size, "test", "tests")}.",
                Modifier.padding(horizontal = 12.dp).testTag("sources-journal"))
        }

        Disclosure("Sources et diagnostic", tag = "sync-diagnostics",
            detailFr = "Lectures automatiques et arrêts, bilans d’archive, tentatives, registre des sources",
            icon = SportIcons.Settings, openState = diagnostics) {
            Diagnostics(
                vm = vm, state = state, now = now, healthRun = healthRun, isSyncing = isSyncing,
                onSyncing = { isSyncing = it }, scene = syncScene, showScenePrimary = hub.action != HubAction.SYNC,
                runSync = runSync, archive = archive, samsungInBuild = samsungInBuild, onOpenHealthConnect = onOpenHealthConnect,
            )
        }
            })
        HealthSyncCalculation(syncScene) {
            Text(HealthSources2027.RULES_FR)
            HealthArchiveCalculation()
            Text("Le journal sportif complète les données Santé. Le calendrier distingue les enregistrements de chaque source. L’origine de chaque entrée reste conservée ; une donnée inconnue ne devient pas une mesure connue.")
            Text("Vérifier consulte les données disponibles ; rien n’entre dans le journal avant ta vérification.")
        }
    }
}

/** L'état puis les sources, en présentation pure de [SourcesHub] : l'hôte fournit les gestes existants. */
@Composable
internal fun SourcesOverview2027(
    hub: SourcesHub,
    onAction: (HubAction) -> Unit,
    onOpenSamsung: (() -> Unit)?,
    onOpenHealthConnect: () -> Unit,
    onOpenFileImport: () -> Unit,
    onOpenRoutes: () -> Unit,
    showCalculation: Boolean = true,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.pageGap)) {
        SourcesState(hub, onAction)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Tes sources")
            hub.sources.forEach { row ->
                when (row.key) {
                    SourceKey.SAMSUNG_DIRECT -> SourceCard(row, onOpenSamsung)
                    SourceKey.HEALTH_CONNECT -> SourceCard(row, onOpenHealthConnect)
                    SourceKey.FILES -> SourceCard(row, null) {
                        ListRow("", "Importer une activité", "Un fichier TCX de ta montre ou de Strava", icon = SportIcons.Archive, onClick = onOpenFileImport)
                        ListRow("", "Importer une trace GPX", "Un parcours à suivre, pas une activité réalisée · ouvre la carte", icon = SportIcons.Routes, onClick = onOpenRoutes)
                    }
                }
            }
            if (showCalculation) Disclosure("Comment c’est calculé", "sources-calculation") {
                Text(HealthSources2027.RULES_FR, Modifier.testTag("sources-rules"))
            }
        }
    }
}

private fun plural(n: Int, one: String, many: String) = "$n ${if (n > 1) many else one}"

@Composable
private fun SyncTone.dot(): Color = when (this) {
    SyncTone.OK -> MaterialTheme.colorScheme.secondary
    SyncTone.BUSY, SyncTone.ACTION -> MaterialTheme.colorScheme.primary
    SyncTone.PROBLEM -> MaterialTheme.colorScheme.error
    SyncTone.OFF -> MaterialTheme.colorScheme.outline
}

/** L'état en tête : un titre, la dernière lecture réussie, la tentative plus récente s'il y en a une, une action. */
@Composable
private fun SourcesState(hub: SourcesHub, onAction: (HubAction) -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("sources-state")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.padding(top = 8.dp).size(10.dp).background(hub.tone.dot(), CircleShape))
                Text(hub.headlineFr, Modifier.weight(1f).semantics { heading(); liveRegion = LiveRegionMode.Polite }.testTag("sources-headline"),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            StateFact("Dernière lecture réussie", hub.lastSuccessFr ?: when (hub.archiveRead) {
                ArchiveRead.LOADING -> "Vérification de l’état local…"
                ArchiveRead.FAILED -> "État local indisponible : dernière réussite inconnue"
                ArchiveRead.READY -> "Aucune sur cet appareil"
            }, "sources-success", alert = false)
            hub.lastAttemptFr?.let { StateFact("Tentative plus récente", it, "sources-attempt", alert = hub.attemptAlert) }
            if (hub.action != null && hub.actionFr != null)
                Button({ onAction(hub.action!!) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sources-primary")) { Text(hub.actionFr!!) }
        }
    }
}

@Composable
private fun StateFact(label: String, value: String, tag: String, alert: Boolean) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.testTag(tag), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
            color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * Une source : son nom, son état en mots (pastille et couleur ne font que le confirmer), ses faits. Toucher la carte
 * ouvre la source ; les fichiers portent leurs deux imports à la place.
 */
@Composable
private fun SourceCard(row: SourceRow, onOpen: (() -> Unit)?, extra: (@Composable ColumnScope.() -> Unit)? = null) {
    val shape = RoundedCornerShape(20.dp)
    var m = Modifier.fillMaxWidth().clip(shape)
    // Une carte qui s'ouvre est un seul bouton lu en entier ; la carte des fichiers garde ses deux imports atteignables.
    if (onOpen != null) m = m.semantics(mergeDescendants = true) { contentDescription = row.spokenFr }
        .clickable(onClickLabel = "Ouvrir ${row.titleFr}", role = Role.Button, onClick = onOpen)
    Surface(m.testTag("source-${row.key.name.lowercase()}"), shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().then(if (onOpen == null) Modifier.semantics(mergeDescendants = true) { contentDescription = row.spokenFr } else Modifier),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LabelAndTrailing(Modifier.fillMaxWidth(),
                    label = { Text(row.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(8.dp).background(row.tone.dot(), CircleShape))
                            Text(row.stateFr, Modifier.testTag("source-state-${row.key.name.lowercase()}"), style = MaterialTheme.typography.labelLarge,
                                color = if (row.tone == SyncTone.PROBLEM) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            if (onOpen != null) Icon(SportIcons.ChevronForward, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    })
                row.lines.forEach { line ->
                    Text(line.textFr, style = MaterialTheme.typography.bodySmall,
                        color = if (line.alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            extra?.invoke(this)
        }
    }
}

/**
 * Replié par défaut, entier pour TalkBack une fois ouvert : les lectures automatiques (étapes, garanties, trois arrêts),
 * les bilans d'archive de chaque canal avec leur diagnostic, la vérification et ses tentatives, l'origine du journal et
 * le registre des sources. Rien n'y est retiré de l'ancienne page ; seul l'ordre change.
 */
@Composable
private fun ColumnScope.Diagnostics(
    vm: AppModel,
    state: Snapshot,
    now: Long,
    healthRun: SyncRun?,
    isSyncing: Boolean,
    onSyncing: (Boolean) -> Unit,
    scene: com.programmesport.experience.health.SyncScene,
    showScenePrimary: Boolean,
    runSync: (com.programmesport.experience.health.SyncAction) -> Unit,
    archive: HealthArchiveChannels,
    samsungInBuild: Boolean,
    onOpenHealthConnect: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    HealthSyncOverview2027(scene, onPrimary = runSync, showPrimary = showScenePrimary, showCalculation=false,
        onStop = { kind ->
            when (kind) {
                com.programmesport.experience.health.StopKind.PAUSE -> scope.launchGuarded(vm, "la mise en pause") { vm.healthAuto.disable() }
                com.programmesport.experience.health.StopKind.DISCONNECT -> scope.launchGuarded(vm, "le retrait de l'accès") {
                    vm.healthAuto.disable(); vm.health.disconnect()
                }
                // Effacer se fait dans Réglages, avec sa confirmation protégée : la scène le dit, aucun bouton ici.
                com.programmesport.experience.health.StopKind.ERASE -> Unit
            }
        })
    GroupDivider()
    Overline("Bilans d’archive")
    when {
        archive.error -> {
            HealthSourceState("État local indisponible", "Réessaie pour voir le bilan de tes données.", failure = true)
            TextButton(onClick = archive.retry) { Text("Relire l’état local") }
        }
        archive.channels == null -> HealthSourceState("Lecture des derniers bilans locaux…", busy = true)
        else -> archive.channels.filter { samsungInBuild || it.source != HealthImportSource.SAMSUNG_DIRECT }.forEach { HealthArchiveChannelCard(it) }
    }
    GroupDivider()
    Panel(elevated = true) {
        Overline("Health Connect · ancien import simplifié vers le journal")
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                SyncRuns.sentence(healthRun, now),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).testTag("sync-last-run"),
            )
            if (isSyncing) CircularProgressIndicator(Modifier.size(22.dp))
        }
        WideButton(
            if (isSyncing) "Vérification…" else "Vérifier maintenant",
            enabled = !isSyncing,
        ) {
            // `launchGuarded` plutôt que `scope.launch` : c'est ici que la bêta 0.38
            // fermait l'application. Voir [ScreenAction].
            scope.launchGuarded(vm, "la vérification") {
                onSyncing(true)
                try {
                    // `null` = la lecture n'a pas eu lieu, une autre la tenait. Rien n'est
                    // consigné dans ce cas : un compte rendu écrit sans avoir regardé est
                    // une affirmation non mesurée, et « source indisponible » serait un
                    // diagnostic faux. On le dit, et on n'écrit rien.
                    val run = checkHealthConnect(vm)
                    // L'ancien compte rendu n'est pas écrasé, il descend d'un cran :
                    // une source qui échoue une fois sur deux doit rester lisible.
                    if (run != null) vm.recordSyncRun(SyncRuns.record(healthRun, run))
                    else vm.message.value =
                        "Une lecture est déjà en cours. Réessaye dans un instant ; " +
                            "le dernier compte rendu est conservé."
                } finally {
                    onSyncing(false)
                }
            }
        }
        if (healthRun?.outcome == SyncRunOutcome.NEEDS_REVIEW)
            Secondary("Relire les ${healthRun.itemsSeen} changement(s)", onOpenHealthConnect)
        else Secondary("Ouvrir Health Connect", onOpenHealthConnect)
        // « Un historique de synchro compréhensible », demandé par la recette. Une source
        // ne gardait que sa dernière tentative : une intégration qui échoue une fois sur
        // deux était donc indiscernable d'une intégration qui marche.
        val timeline = SyncRuns.timeline(healthRun, now)
        if (timeline.size > 1) {
            GroupDivider()
            Overline("Tentatives précédentes")
            timeline.drop(1).take(5).forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("sync-history"),
                )
            }
            if (timeline.size > 6) Empty("${timeline.size - 6} tentative(s) plus ancienne(s) conservée(s).")
        }
    }

    Panel("Ce que contient ton journal") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Metric("${state.activities.size}", label = "Activités")
            Metric("${state.observations.size}", label = "Relevés")
            Metric("${state.tests.size}", label = "Tests")
        }
        GroupDivider()
        Overline("Origine")
        val manual = state.activities.count { a -> a.sources.any { it.origin == Origin.MANUAL } } +
            state.observations.count { it.source.origin == Origin.MANUAL }
        val files = state.activities.count { a -> a.sources.any { it.dataDomain == SourceDataDomain.USER_FILE } }
        val fromHealth = state.activities.count { a ->
            a.sources.any { it.name.contains("health", ignoreCase = true) }
        } + state.observations.count { it.source.name.contains("health", ignoreCase = true) }
        Provenance("Health Connect", fromHealth)
        Provenance("Fichiers TCX importés", files)
        Provenance("Saisie manuelle", manual)
    }

    // Cycle 0.37, point 4. « Non configuré » était vrai et inutile : une source bloquée par
    // un tiers et une source qui attend un geste de l'utilisateur ne sont pas la même
    // situation, et les confondre fait passer une intégration bloquée pour une intégration
    // inachevée. Le registre nomme le blocage exact et qui peut le lever.
    Panel("Toutes les sources") {
        Overline("Utilisables")
        ConnectorRegistry.usable().forEach { ConnectorLine(it, usable = true) }
        GroupDivider()
        Overline("En attente d'un élément extérieur")
        ConnectorRegistry.blockedExternally().forEach { ConnectorLine(it, usable = false) }
        // Listées, pas supprimées : quelqu'un qui cherche Strava doit trouver la décision
        // et sa raison, au lieu de conclure à un oubli et de la redemander au cycle suivant.
        if (ConnectorRegistry.retired().isNotEmpty()) {
            GroupDivider()
            Overline("Écartées par décision")
            ConnectorRegistry.retired().forEach { ConnectorLine(it, usable = false) }
        }
    }
    var version by rememberSaveable { mutableStateOf(false) }
    TextButton({ version = !version }) { Text(if (version) "Masquer les informations de version" else "Informations de cette version") }
    if (version) Text(RecipeIdentity.label, style = MaterialTheme.typography.bodySmall)
}

/**
 * Regarde ce que Health Connect expose, et rend le compte rendu de ce qui a été observé.
 *
 * Séparé de la composition pour une raison de fond, pas de style : c'est ici que se décide ce
 * que l'application affirme à la personne. Un bloc noyé dans un `onClick` de vingt lignes est
 * précisément la forme sous laquelle « Synchronisation terminée avec succès » avait pu être
 * écrit sans que rien ne soit lu.
 *
 * Ne produit jamais [SyncRunOutcome.COMPLETED] : actualiser regarde, cela n'importe rien. Voir
 * [SyncRuns.outcomeOf].
 */
private suspend fun checkHealthConnect(vm: AppModel): SyncRun? {
    var failure: String? = null
    val outcome = try {
        vm.refreshHealthPreview()
        val state = vm.health.state.value
        // La lecture n'a pas eu lieu : ne rien affirmer. Voir HealthImportState.skipped.
        if (state.skipped) return null
        val access = state.access
        val review = state.review
        SyncRuns.outcomeOf(
            available = access?.availability == HealthAvailability.AVAILABLE,
            granted = access?.granted.orEmpty().isNotEmpty(),
            pendingChanges = review?.let { it.records.size + it.deletions.size } ?: 0,
            // L'importeur absorbe lui-meme les exceptions du fournisseur : il pose son
            // indicateur d'echec et rend la main normalement. Sans le lire, une source qui
            // leve une exception etait consignee « source indisponible » — un diagnostic
            // faux, et le genre d'affirmation non mesuree que le cycle 0.38 a corrigee
            // ailleurs. L'indicateur est fiable depuis qu'une actualisation reussie l'efface.
            failed = state.error,
        )
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (error: Throwable) {
        // `Throwable`, pas `Exception`. Un fournisseur Health Connect absent, périmé ou
        // désactivé se manifeste par une `NoClassDefFoundError` ou une
        // `ExceptionInInitializerError` — des `Error`, qu'un `catch (e: Exception)` laisse
        // passer. L'échec doit produire un compte rendu, pas une fermeture.
        if (ScreenFailures.fatal(error)) throw error
        failure = ScreenFailures.label(error)
        SyncRunOutcome.FAILED
    }
    val review = runCatching { vm.health.state.value.review }.getOrNull()
    return SyncRun(
        connectorId = "health_connect",
        at = System.currentTimeMillis(),
        outcomeName = outcome.name,
        detail = when (outcome) {
            SyncRunOutcome.REFUSED ->
                "aucune catégorie autorisée ; ouvre Health Connect pour en accorder une"
            SyncRunOutcome.UNAVAILABLE -> "Health Connect n'est pas disponible sur cet appareil"
            SyncRunOutcome.FAILED ->
                failure?.let { "la source n'a pas répondu ($it) ; le journal local n'est pas affecté" }
                    ?: "la source n'a pas répondu ; le journal local n'est pas affecté. Réessaye ; " +
                        "tes données restent disponibles hors connexion."
            else -> ""
        },
        itemsSeen = review?.let { it.records.size + it.deletions.size } ?: 0,
    )
}

/** Une origine et son nombre d'entrées, alignés pour être comparés d'un regard. */
@Composable
private fun Provenance(label: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            "$count",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Une source du registre : son nom, son état, ce qu'elle fait, et — si elle ne le fait pas —
 * ce qui manque exactement.
 */
@Composable
private fun ConnectorLine(connector: ConnectorDescriptor, usable: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(connector.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                connector.readiness.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (usable) Text(
            connector.capability,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (connector.blocker.isNotBlank()) Text(
            connector.blocker,
            style = MaterialTheme.typography.bodySmall,
            color = if (usable) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Les mêmes faits que le centre de synchronisation. [com.programmesport.experience.health.SyncFacts.confirmedAt]
 * n'est pas déduit d'une lecture : une date de confirmation absente reste absente.
 */
internal fun healthSyncFacts(
    access: HealthAccess?,
    auto: HealthAutoState,
    manualReview: Boolean,
    readingNow: Boolean,
    error: String?,
    now: Long,
): com.programmesport.experience.health.SyncFacts {
    val zone = java.time.ZoneId.systemDefault()
    return com.programmesport.experience.health.SyncFacts(
        availability = when (access?.availability) {
            HealthAvailability.AVAILABLE -> com.programmesport.experience.health.SyncAvailability.AVAILABLE
            HealthAvailability.UPDATE_REQUIRED -> com.programmesport.experience.health.SyncAvailability.UPDATE_REQUIRED
            else -> com.programmesport.experience.health.SyncAvailability.UNAVAILABLE
        },
        categories = HealthCategory.entries.map { c ->
            com.programmesport.experience.health.SyncCategory(c.title, c in auto.config.categories, c in access?.granted.orEmpty())
        },
        autoEnabled = auto.config.enabled,
        autoStatus = auto.status,
        backgroundWanted = auto.config.background,
        backgroundAvailable = access?.backgroundAvailable == true,
        backgroundGranted = access?.backgroundGranted == true,
        lastAttempt = auto.lastAttempt,
        lastSuccess = auto.lastSuccess,
        pending = auto.pendingCount,
        manualReview = manualReview,
        readingNow = readingNow,
        nextWindow = auto.config.windows.takeIf { auto.config.enabled }?.map { nextHealthWindow(it, now, zone.id) }?.minOrNull(),
        error = error,
        now = now,
        zone = zone,
    )
}

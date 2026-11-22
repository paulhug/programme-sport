package com.programmesport.adaptive

import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.HealthDataService
import com.samsung.android.sdk.health.data.error.ResolvablePlatformException
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.json.*

/** Explicit D-57 permission gesture only. No read, GPS or automatic-consent mutation. */
internal suspend fun requestSamsungSyncPermissions(activity: android.app.Activity): Boolean = coroutineScope {
    val today = LocalDate.now()
    val families = SamsungRecordType.entries.map { "RECORD:${it.name}" } + SamsungAggregateKind.entries.map { "TOTAL:${it.name}" }
    val requested = SamsungImportChoice(today.minusDays(1).toString(), today.plusDays(1).toString(),
        ZoneId.systemDefault().id, families).permissions()
    HealthDataService.getStore(activity.applicationContext, this).requestPermissions(requested, activity).containsAll(requested)
}

/** Normal entry: episodes, durable all-page import, automatic family admission. The SDK recipe stays separate.
 * Overrides are exclusively test seams; production always opens SQLCipher and the official SDK. */
@Composable fun SamsungHealthEntry(dataOverride: HealthDataStore? = null,
    transportOverride: SamsungReadTransport? = null, legacyOverride: ReviewedHealthPages? = null,
    importerOverride: ((HealthDataStore,SamsungReadTransport)->SamsungDataImport)? = null,
    historyCatchUpOnly: Boolean = false, dismiss: ()->Unit) {
    val catchUpTarget=remember { BringIntoViewRequester() }
    var catchUpFocused by rememberSaveable { mutableStateOf(false) }
    val context=LocalContext.current
    val activity=context.samsungActivity()
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    val sdk=remember { lazy { HealthDataService.getStore(context.applicationContext,scope) } }
    val transport=remember { lazy { transportOverride ?: SdkSamsungReadTransport(sdk.value) } }
    var data by remember { mutableStateOf<HealthDataStore?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var openingAttempt by remember { mutableIntStateOf(-1) }
    var localIssue by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf("Ouverture de tes données locales…") }
    var completionMessage by remember { mutableStateOf<String?>(null) }
    var resolution by remember { mutableStateOf<ResolvablePlatformException?>(null) }
    var viewFrom by remember { mutableStateOf<String?>(null) }
    var viewUntil by remember { mutableStateOf<String?>(null) }
    var episodes by remember { mutableStateOf<List<HealthEpisode>>(emptyList()) }
    var runs by remember { mutableStateOf<List<HealthImportRun>>(emptyList()) }
    var activeRun by remember { mutableStateOf<HealthImportRun?>(null) }
    var pendingState by remember { mutableStateOf<HealthPendingState?>(null) }
    var pendingIssue by remember { mutableStateOf<String?>(null) }
    var limited by remember { mutableStateOf(false) }
    var autoEnabled by remember { mutableStateOf(false) }
    var automaticSelection by remember {mutableStateOf<SamsungImportChoice?>(null)}
    var autoAnchor by remember { mutableStateOf<String?>(null) }
    var catchUpChoice by remember { mutableStateOf<String?>(null) }
    var catchUpCursor by remember { mutableStateOf<String?>(null) }
    var catchUpPlan by remember { mutableStateOf<com.programmesport.experience.health.BackfillPlan?>(null) }
    val displayedCatchUpChoice = catchUpChoice
    val displayedCatchUpCursor = catchUpCursor
    val displayedCatchUpZone = remember(displayedCatchUpChoice) { confirmedCatchUpZone(displayedCatchUpChoice) }
    var backfillPhrase by remember { mutableStateOf<String?>(null) }
    var backfillFailures by remember { mutableStateOf<List<com.programmesport.experience.health.BackfillFailure>>(emptyList()) }
    var backfillFrom by remember { mutableStateOf<String?>(null) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var autoAttempt by remember { mutableIntStateOf(-1) }
    var browseDay by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(27).toString()) }
    var browseDays by rememberSaveable { mutableIntStateOf(28) }
    var browseOffset by rememberSaveable { mutableStateOf<Int?>(null) }
    var browseMinutes by rememberSaveable { mutableIntStateOf(60) }
    var archiveBounds by remember { mutableStateOf<Pair<String,String>?>(null) }
    var from by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(27).toString()) }
    var until by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var families by rememberSaveable { mutableStateOf(SamsungRecordType.entries.map { "RECORD:${it.name}" } + SamsungAggregateKind.entries.map { "TOTAL:${it.name}" }) }
    var route by rememberSaveable { mutableStateOf(false) }
    var automatic by rememberSaveable { mutableStateOf(false) }
    var form by rememberSaveable { mutableStateOf(false) }
    var chooseFamilies by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf("ALL") }
    var search by rememberSaveable { mutableStateOf("") }
    var manage by rememberSaveable { mutableStateOf(true) }
    var initialSurfaceChosen by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val episodeState=rememberSaveableStateHolder()
    var selectedEpisode by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSeed by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRevision by rememberSaveable { mutableStateOf<String?>(null) }
    var raw by remember { mutableStateOf<RawHealthRecord?>(null) }
    var history by remember { mutableStateOf<List<String>?>(null) }
    var inspectedRun by remember { mutableStateOf<HealthImportRun?>(null) }
    // Only navigation references go into saved state, never source JSON/GPS/health values.
    var inspectedRunId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRecordIndex by rememberSaveable { mutableIntStateOf(-1) }
    var pendingPage by remember { mutableStateOf<ArchiveBatch?>(null) }
    var pendingIndex by rememberSaveable { mutableIntStateOf(0) }
    var diagnostic by rememberSaveable { mutableStateOf(false) }
    var archivesOnly by rememberSaveable {mutableStateOf(false)}
    var healthConnect by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var backupBusy by remember { mutableStateOf(false) }
    var manualState by remember(data) {mutableStateOf<SamsungManualImportState?>(null)}
    var manualError by remember(data) {mutableStateOf<String?>(null)}
    val manualOverride=remember(data,transportOverride,importerOverride) {
        data?.takeIf {dataOverride!=null || transportOverride!=null || importerOverride!=null}?.let {store->
            SamsungManualImportWork.machine(context,store,transport.value,importerOverride)
        }
    }
    val manualActive=manualState?.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING)
    val busy=job!=null || backupBusy || manualActive
    suspend fun startManual(selected:SamsungImportChoice) {
        manualError=null
        withContext(Dispatchers.IO) {
            if(manualOverride!=null)manualOverride.startManual(selected.copy(automatic=false))
            else SamsungManualImportWork.start(context,selected.copy(automatic=false))
        }
        manualState=withContext(Dispatchers.IO) {data?.let(SamsungDurableImport::latestManual)}
    }
    suspend fun resumeManual(retryTerminal:Boolean=false)=withContext(Dispatchers.IO) {
        if(manualOverride!=null)manualOverride.resumeManual(retryTerminal) else SamsungManualImportWork.resume(context,retryTerminal)
    }
    suspend fun cancelManual()=withContext(Dispatchers.IO) {
        if(manualOverride!=null)manualOverride.cancelManual() else SamsungManualImportWork.cancel(context)
    }
    suspend fun manualControl(block:suspend()->Unit) {
        try {block();manualError=null}
        catch(c:CancellationException) {throw c}
        catch(t:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            manualError="Lecture indisponible. Réessaie ou vérifie les autorisations Samsung Health."
        }
    }
    fun importer()=(importerOverride ?: { d,t -> SamsungDataImport(d,t) })(requireNotNull(data),transport.value)
    fun choice()=SamsungImportChoice(from,until,ZoneId.systemDefault().id,families,route,automatic=false)
    suspend fun refreshPending() {
        val d=data ?: return
        try {
            // This screen no longer computes a page-by-page preview or pauses a worker.
            val loaded=withContext(Dispatchers.IO) {
                val pending=d.pendingImports(HealthImportSource.SAMSUNG_DIRECT)
                val item=pending.firstOrNull()
                var problem=item?.problem
                if(item!=null && problem==null)try {SamsungDataImport.validate(requireNotNull(item.run))}
                catch(t:Exception) {if(t is CancellationException)throw t;problem="INVALID_PENDING_IMPORT"}
                HealthPendingState(item,problem=problem,otherPending=(pending.size-1).coerceAtLeast(0),
                    unknownPending=d.pendingImports(HealthImportSource.UNKNOWN).size)
            }
            pendingState=loaded;activeRun=loaded.item?.run
            pendingIssue=loaded.problem?.let {"Cet import est indisponible. Annule-le puis recommence."}
        } catch(t: Exception) {
            if(t is CancellationException)throw t
            pendingState=null;activeRun=null
            pendingIssue="Les imports en attente ne peuvent pas être vérifiés. Réessaie."
        }
    }
    fun action(block: suspend ()->Unit) {
        if(busy)return
        completionMessage=null;manualError=null
        val task=scope.launch(start=CoroutineStart.LAZY) {
            try { block() }
            catch(c: CancellationException) { completionMessage="Lecture en pause. Les pages et le point de reprise sont conservés chiffrés.";throw c }
            catch(t: Throwable) {
                if(com.programmesport.ScreenFailures.fatal(t))throw t
                resolution=(t as? ResolvablePlatformException)?.takeIf { it.hasResolution }
                completionMessage=when(t.message) {
                    "HEALTH_CONTEXT_POINT_LIMIT"->"Trop de mesures pour cette vue. Réduis la période ; toutes les données source restent conservées."
                    "HEALTH_IMPORT_TASK_LIMIT","HEALTH_IMPORT_PAGE_LIMIT","HEALTH_IMPORT_STORAGE_LIMIT"->"Limite locale atteinte. Import en pause, sans troncature ; réduis la période ou libère de l’espace."
                    "SAMSUNG_PERMISSION_REQUIRED","SAMSUNG_PERMISSION_REVOKED"->"Autorisation absente ou retirée. Import en pause ; données déjà conservées inchangées."
                    else->samsungError(t)
                }
                manualError=completionMessage
            } finally {
                withContext(NonCancellable) { refreshPending() }
                completionMessage?.let { message=it };completionMessage=null
                job=null
            }
        }
        job=task;task.start()
    }
    suspend fun showBackfill(launch: Boolean, phase: com.programmesport.experience.health.BackfillPhase = com.programmesport.experience.health.BackfillPhase.RECENT): HealthBackfillSlice? {
        val d=data ?: return null
        val encoded=withContext(Dispatchers.IO) { d.setting("auto_choice") } ?: run {
            backfillPhrase=null;backfillFrom=null;return null
        }
        val saved=SamsungImportChoice.decode(Json.parseToJsonElement(encoded).jsonObject)
        val zone=ZoneId.of(saved.zone)
        val anchor=com.programmesport.experience.health.HealthSync.automaticAnchor(withContext(Dispatchers.IO) { d.setting("auto_last") }).instant
        val archiveLast=withContext(Dispatchers.IO) { d.sourceBounds(HealthImportSource.SAMSUNG_DIRECT)?.second?.atZone(zone)?.toLocalDate() }
        val slice=d.prepareBackfill(
            com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,
            LocalDate.parse(saved.from),zone,anchor,archiveLast,true,null,launch,
            "${saved.zone}|${saved.families.sorted().joinToString(",")}" + "|${saved.route}", phase = phase,
        )
        backfillFailures=slice.plan.cursor.failures.filter { (it.attempts >= 2 || it.code == "PROVIDER_LIMIT") && it.untilExclusive <= LocalDate.now(zone).minusDays(2) }
        catchUpPlan=slice.plan
        catchUpChoice=encoded
        catchUpCursor=withContext(Dispatchers.IO) { d.setting(com.programmesport.experience.health.HealthSync.backfillSetting(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT)) }
        backfillPhrase=slice.plan.phraseFr
        backfillFrom=slice.from?.toString()
        return slice
    }
    suspend fun refresh() {
        val d=requireNotNull(data)
        refreshPending()
        val zone=ZoneId.systemDefault()
        val (start,end)=com.programmesport.HealthBrowseWindow(browseDay,browseDays,browseOffset,browseMinutes).range(zone)
        require(start<end)
        limited=false
        archiveBounds=withContext(Dispatchers.IO) { d.bounds()?.let { it.first.atZone(zone).toLocalDate().toString() to it.second.atZone(zone).toLocalDate().toString() } }
        try { episodes=HealthDataWorkspace.overview(d,start,end,zone).filter { it.start<end && it.end>start } }
        catch(t:Exception) { if(t is CancellationException || !healthViewLimit(t))throw t;episodes=emptyList();limited=true }
        viewFrom=start.atZone(zone).toString();viewUntil=end.atZone(zone).toString()
        runs=withContext(Dispatchers.IO) { d.runs().filter { HealthImportIdentity.source(it) in setOf(HealthImportSource.SAMSUNG_DIRECT,HealthImportSource.LEGACY_ARCHIVE) } }
        val encodedAutomatic=withContext(Dispatchers.IO) {d.setting("auto_choice")}
        autoEnabled=encodedAutomatic!=null
        automaticSelection=try {encodedAutomatic?.let {SamsungImportChoice.decode(Json.parseToJsonElement(it).jsonObject)}}
            catch(_:Exception) {null}
        autoAnchor=withContext(Dispatchers.IO) { d.setting("auto_last") }
        showBackfill(false)
    }
    suspend fun finish(run: HealthImportRun, automaticConfirmation: Boolean) {
        activeRun=run
        completionMessage=if(run.partial)"Lecture incomplète. Reprends la synchronisation." else "Lecture terminée."
        if(automaticConfirmation && com.programmesport.experience.health.HealthSync.automaticConfirmationAllowed(run.partial) && requireNotNull(data).backfillConsentCurrent(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,run.request)) {
            importer().confirm(run.id)
            val saved=SamsungImportChoice.decode(run.request)
            withContext(Dispatchers.IO) {
                val store=requireNotNull(data)
                val covered=store.confirmBackfillRead(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT, run, LocalDate.parse(saved.from), LocalDate.parse(saved.until), "${saved.zone}|${saved.families.sorted().joinToString(",")}" + "|${saved.route}", ZoneId.of(saved.zone), automaticSlice = true)
                if (covered && LocalDate.parse(saved.until) > LocalDate.now(ZoneId.of(saved.zone)) && run.request["recentSnapshotOnly"]?.jsonPrimitive?.booleanOrNull != true) store.setting("auto_last", com.programmesport.experience.health.HealthSync.confirmedAnchor())
            }
            refresh();completionMessage="Synchronisation terminée."
        } else showBackfill(false)
    }
    suspend fun collect(id: String, auto: Boolean = false) {
        val completed=importer().collect(id) { activeRun=it }
        finish(completed,auto)
    }
    suspend fun launchAutomatic(ignoreQuiet: Boolean, historyOnly: Boolean = false) {
        val d=requireNotNull(data)
        val encoded=withContext(Dispatchers.IO) { d.setting("auto_choice") } ?: return
        val saved=SamsungImportChoice.decode(Json.parseToJsonElement(encoded).jsonObject)
        val selection="${saved.zone}|${saved.families.sorted().joinToString(",")}|${saved.route}"
        val stored=withContext(Dispatchers.IO) { d.setting("auto_last") }
        val quiet=!ignoreQuiet && com.programmesport.experience.health.HealthSync.automaticQuietPeriodActive(stored)
        val pass=HealthBackfillPass()
        val anchor=com.programmesport.experience.health.HealthSync.automaticAnchor(stored).instant
        for(phase in pass.phases(historyOnly,quiet)) {
            val slice=showBackfill(false,phase) ?: return
            val from=slice.from
            val until=slice.untilExclusive
            if(from==null || until==null) {
                if(phase==com.programmesport.experience.health.BackfillPhase.RECENT)continue
                return
            }
            if(!pass.accept(phase,from,until))return
            val recent=saved.copy(from=from.toString(),until=until.toString(),automatic=true)
            if(!d.backfillConsentCurrent(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,recent.json())) return
            val pending=withContext(Dispatchers.IO) { d.pendingImports(HealthImportSource.SAMSUNG_DIRECT) }
            val matching=pending.firstOrNull { it.run?.request?.let { request ->
                val choice=(request["hcChoice"] as? JsonObject) ?: request
                choice["automatic"]?.jsonPrimitive?.booleanOrNull == true && request["backfillSlice"]?.jsonPrimitive?.booleanOrNull == true && HealthRecentRead.sameSelection(request,recent.json()) && choice["from"]?.jsonPrimitive?.content==from.toString() && choice["until"]?.jsonPrimitive?.content==until.toString()
            } == true }
            if(phase == com.programmesport.experience.health.BackfillPhase.HISTORY && pending.isNotEmpty() && matching==null) return
            if(phase == com.programmesport.experience.health.BackfillPhase.RECENT && pending.any { it.id != matching?.id && it.run?.let { run -> HealthRecentRead.allowed(run,recent.json()) } != true }) return
            val launching=showBackfill(true,phase) ?: return
            if(launching.from==null) {
                if(phase==com.programmesport.experience.health.BackfillPhase.RECENT)continue
                return
            }
            check(launching.from==from && launching.untilExclusive==until) { "HEALTH_BACKFILL_WINDOW_CHANGED" }
            try {
                val id=matching?.id ?: importer().begin(recent, anchor, recentRefresh = phase == com.programmesport.experience.health.BackfillPhase.RECENT, backfillSlice = true).id
                collect(id,true)
                val completed=withContext(Dispatchers.IO) { d.run(id) }
                if(completed?.status!=HealthImportStatus.CONFIRMED) {
                    if(completed?.partial == true) d.failBackfill(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,selection,from,until,backfillFailureCode(completed))
                    showBackfill(false)
                    return
                }
            } catch(c: CancellationException) { throw c }
            catch(t: Throwable) {
                if(com.programmesport.ScreenFailures.fatal(t))throw t
                val code=backfillFailureCode(t)
                d.failBackfill(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,selection,from,until,code)
                throw t
            }
        }
    }
    suspend fun initialize() {
        localIssue=null
        try {
            data=withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
        } catch(c: CancellationException) { throw c }
        catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            localIssue="Les imports sont indisponibles. Réessaie ou consulte les données déjà enregistrées."
            completionMessage="Utilise Importer / choisir la période pour ouvrir le lecteur direct."
            return
        }
        try {
            withContext(Dispatchers.IO) {
                if(dataOverride==null || legacyOverride!=null)SamsungLegacyDataBridge.importConfirmed(legacyOverride ?: SamsungArchiveFiles.open(context),requireNotNull(data))
            }
        } catch(c: CancellationException) { throw c }
        catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            localIssue="La copie des anciennes archives est incomplète. Consulte les originaux dans Anciennes archives."
        }
        refresh()
        // Si l'archive existe mais que les 28 derniers jours sont vides, ouvrir directement
        // autour de la dernière mesure conservée : l'utilisateur voit des données au lieu d'un
        // écran vide qui lui ferait croire que l'import a échoué. Seulement au premier accès :
        // une période vide choisie volontairement doit survivre à la recréation.
        if(!initialSurfaceChosen && episodes.isEmpty())archiveBounds?.let { bounds->
            val last=runCatching { LocalDate.parse(bounds.second) }.getOrNull()
            if(last!=null) {
                browseDay=last.minusDays(27).toString();browseDays=28;browseOffset=null;page=0
                refresh()
            }
        }
        initialized=true
        // Une archive déjà remplie s'ouvre sur les données, pas sur la plomberie d'import.
        // Un import en attente ou une archive vide garde au contraire les actions de récupération visibles.
        if(pendingState?.item!=null || pendingIssue!=null) manage=true
        else if(!initialSurfaceChosen) manage=archiveBounds==null
        // Preserve the user's data/source surface across Activity recreation. Recovery still wins.
        initialSurfaceChosen=true
        completionMessage="Tes données sont organisées par épisodes. Les sources originales restent disponibles dans chaque fiche."
    }
    // onStop may cancel the FIRST opening too. A return must retry that opening,
    // not leave data=null and the reader permanently disabled until navigation away.
    LaunchedEffect(resumeTick,busy) {
        if(!initialized && !busy && openingAttempt!=resumeTick && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            openingAttempt=resumeTick;action { initialize() }
        }
    }
    DisposableEffect(lifecycle,activity) {
        val releasePrivacy=HealthWindowPrivacy.acquire(activity?.window)
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_STOP) {
                job?.cancel()
                if(inspectedRun?.status!=HealthImportStatus.CONFIRMED) {
                    pendingPage=null
                    if(selectedRevision==null)raw=null
                }
            }
            if(event==Lifecycle.Event.ON_RESUME)resumeTick++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer);job?.cancel();releasePrivacy() }
    }
    LaunchedEffect(resumeTick,data,initialized,busy) {
        val d=data ?: return@LaunchedEffect
        if(historyCatchUpOnly || manualActive || job!=null || diagnostic || healthConnect || !initialized || autoAttempt==resumeTick || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))return@LaunchedEffect
        autoAttempt=resumeTick
        action { launchAutomatic(false) }
    }
    LaunchedEffect(data,lifecycle,resumeTick) {
        val store=data ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
          manualControl {
            val saved=withContext(Dispatchers.IO) {SamsungDurableImport.latestManual(store)}
            if(saved?.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING))resumeManual()
            manualError=null
            var previous:SamsungManualImportPhase?=null
            store.changes.collect {
                val state=withContext(Dispatchers.IO) {SamsungDurableImport.latestManual(store)}
                manualState=state
                if(state?.phase!=previous && state?.phase in setOf(SamsungManualImportPhase.SUCCEEDED, SamsungManualImportPhase.FAILED, SamsungManualImportPhase.CANCELLED)) {
                    // Change the result surface before IO. A delayed refresh must never
                    // send a later user gesture back out of Sources and imports.
                    if(state?.phase==SamsungManualImportPhase.SUCCEEDED) {form=false;manage=false}
                    refresh()
                }
                previous=state?.phase
            }
          }
        }
    }

    LaunchedEffect(selectedRevision,data) {
        selectedRevision?.let { id -> data?.let { d ->
            try { raw=withContext(Dispatchers.IO) { d.source(id)?.raw } }
            catch(c: CancellationException) { throw c }
            catch(t: Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;message="Cette source est indisponible." }
        } }
    }

    LaunchedEffect(inspectedRunId,pendingIndex,pendingRecordIndex,data,resumeTick) {
        val id=inspectedRunId ?: return@LaunchedEffect
        val d=data ?: return@LaunchedEffect
        try {
            val run=withContext(Dispatchers.IO) { d.run(id) } ?: return@LaunchedEffect
            val batch=withContext(Dispatchers.IO) { d.pendingPage(id,pendingIndex) }
            inspectedRun=run;pendingPage=batch
            if(selectedRevision==null)raw=batch.upserts.getOrNull(pendingRecordIndex)
        } catch(c: CancellationException) { throw c }
        catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            message="Fiche locale indisponible (HEALTH_SOURCE_RESTORE). Les données sont conservées."
        }
    }
    if(diagnostic) {
        SamsungHealthDiagnosticEntry(legacyOverride,archivesOnly=archivesOnly) { diagnostic=false;action { initialize() } }
        return
    }
    if(healthConnect) {
        HealthConnectDataEntry(dataOverride=dataOverride) { healthConnect=false;action { refresh() } }
        return
    }
    Page("Données Samsung Health","Activités, sommeil et mesures conservées localement") {
        Secondary("Retour") { job?.cancel();dismiss() }

        if(data!=null) {
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FilterChip(!manage,{manage=false;form=false},label={Text("Mes données")},modifier=Modifier.testTag("health-tab-data"))
                FilterChip(manage,{manage=true},label={Text("Sources et imports")},modifier=Modifier.testTag("health-tab-sources"))
            }
        }

            Text(manualError ?: manualState?.let(::samsungManualStatusFr) ?: message,Modifier.testTag("samsung-data-status"))
            if (autoEnabled && displayedCatchUpZone != null) catchUpPlan?.let { plan ->
                val zone=displayedCatchUpZone
                val scene=com.programmesport.experience.health.HealthSync.catchUp(com.programmesport.experience.health.CatchUpFacts(
                    com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,plan,LocalDate.now(zone),zone,
                    failures=backfillFailures.maxOfOrNull { it.attempts } ?: 0,
                    pendingPartial=activeRun?.partial == true))
                LaunchedEffect(historyCatchUpOnly,plan) {
                    if(historyCatchUpOnly && !catchUpFocused) {
                        withFrameNanos { }
                        catchUpTarget.bringIntoView();catchUpFocused=true
                    }
                }
                HealthCatchUp2027(scene, modifier=Modifier.bringIntoViewRequester(catchUpTarget), enabled = !busy && pendingState?.item == null && pendingIssue == null, onAction={ wanted -> if (!busy && pendingState?.item == null && pendingIssue == null) action {
                    val confirmedStore=requireNotNull(data)
                    val ledgerKey=com.programmesport.experience.health.HealthSync.backfillSetting(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT)
                    withContext(Dispatchers.IO) {
                        check(confirmedStore.setting("auto_choice") == displayedCatchUpChoice && confirmedStore.setting(ledgerKey) == displayedCatchUpCursor) {
                            "Le rattrapage ou la sélection a changé. Relis les sources avant de continuer."
                        }
                    }
                    when(wanted) {
                        com.programmesport.experience.health.CatchUpAction.READ_ALL_REMAINING -> {
                            val begin=plan.remainingFrom ?: return@action
                            val end=plan.remainingUntilInclusive ?: return@action
                            val raw=withContext(Dispatchers.IO) { confirmedStore.setting("auto_choice") } ?: return@action
                            val selection=SamsungImportChoice.decode(Json.parseToJsonElement(raw).jsonObject)
                            startManual(selection.copy(from=begin.toString(),until=end.plusDays(1).toString(),automatic=false))
                        }
                        com.programmesport.experience.health.CatchUpAction.ALLOW_HISTORY -> { error("L’autorisation d’historique n’est pas proposée par ce canal.") }
                        com.programmesport.experience.health.CatchUpAction.STOP_HERE -> { val store=requireNotNull(data);val raw=withContext(Dispatchers.IO) { store.setting("auto_choice") } ?: return@action
                        val saved=SamsungImportChoice.decode(Json.parseToJsonElement(raw).jsonObject)
                        val edge=plan.cursor.confirmedFrom ?: return@action
                        store.changeCatchUpHorizon(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,
                            requireNotNull(displayedCatchUpChoice), displayedCatchUpCursor, saved.copy(from=edge.toString()).json().toString());refresh() }
                        else -> launchAutomatic(true, historyOnly = wanted != com.programmesport.experience.health.CatchUpAction.READ_RECENT)
                    }
                } })
            } else backfillPhrase?.let { Text(it,style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("health-backfill-status")) }
        backfillFailures.lastOrNull()?.let { failed ->
            TextButton(enabled=!busy,onClick={ action {
                val store=requireNotNull(data)
                val encoded=withContext(Dispatchers.IO) { store.setting("auto_choice") } ?: return@action
                val saved=SamsungImportChoice.decode(Json.parseToJsonElement(encoded).jsonObject)
                store.retryBackfill(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,"${saved.zone}|${saved.families.sorted().joinToString(",")}|${saved.route}",failed.from,failed.untilExclusive)
                launchAutomatic(true,historyOnly=true)
            } }) { Text("Réessayer cette période") }
            TextButton(enabled=!busy,onClick={ action {
                val store=requireNotNull(data)
                val encoded=withContext(Dispatchers.IO) { store.setting("auto_choice") } ?: return@action
                val saved=SamsungImportChoice.decode(Json.parseToJsonElement(encoded).jsonObject)
                store.changeCatchUpHorizon(com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT,
                    requireNotNull(displayedCatchUpChoice), displayedCatchUpCursor,
                    saved.copy(from=failed.untilExclusive.toString(),until=LocalDate.now(ZoneId.of(saved.zone)).plusDays(1).toString()).json().toString())
                refresh()
            } }) { Text("Arrêter le rattrapage au ${failed.untilExclusive}") }
        }
        localIssue?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        if(job!=null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            TextButton(onClick={job?.cancel()}) { Text("Mettre en pause") }
        }
        if(resolution!=null && activity!=null)
            Button(enabled=!busy,onClick={action { resolution?.resolve(activity);resolution=null }}) { Text("Ouvrir la résolution Samsung") }

        if(data!=null && !manage) {
            Text(
                "Retrouve tes données enregistrées.",
                style=MaterialTheme.typography.bodySmall,
            )
            archiveBounds?.let { bounds->
                Text("Données disponibles : ${bounds.first} → ${bounds.second}",style=MaterialTheme.typography.bodySmall)
            }
            runs.filter { it.status==HealthImportStatus.CONFIRMED && HealthImportIdentity.source(it)==HealthImportSource.SAMSUNG_DIRECT }
                .maxByOrNull { it.finishedAt ?: it.startedAt }?.let { last->
                    val now=System.currentTimeMillis()
                    val zone=ZoneId.systemDefault()
                    com.programmesport.experience.health.HealthSync.closureMoments(last.startedAt, last.finishedAt, autoAnchor, now, zone).forEach { line ->
                        Text(line, style=MaterialTheme.typography.bodySmall, modifier=Modifier.testTag("samsung-sync-moment"))
                    }
                }
            HorizontalDivider()
            Text("Mes données",style=MaterialTheme.typography.headlineSmall)
            HealthArchiveNavigation(
                com.programmesport.HealthBrowseWindow(browseDay,browseDays,browseOffset,browseMinutes),
                archiveBounds,busy,limited,
            ) { window->
                action {
                    browseDay=window.day;browseDays=window.days;browseOffset=window.offsetMinutes
                    browseMinutes=window.minutes;page=0;selectedEpisode=null;selectedSeed=null;refresh()
                }
            }
            val shownFrom=viewFrom?.let { runCatching { ZonedDateTime.parse(it).toLocalDate().toString() }.getOrDefault(it) } ?: "non chargée"
            val shownUntil=viewUntil?.let { runCatching { ZonedDateTime.parse(it).toLocalDate().toString() }.getOrDefault(it) } ?: "non chargée"
            Text("Période : $shownFrom → $shownUntil",style=MaterialTheme.typography.bodySmall)

            OutlinedTextField(
                search,
                { search=it;page=0 },
                label={Text("Rechercher dans cette période")},
                placeholder={Text("Vélo, course, sommeil…")},
                singleLine=true,
                modifier=Modifier.fillMaxWidth().testTag("health-search"),
            )
            val sportKinds=setOf(
                HealthEpisodeKind.RUN,HealthEpisodeKind.TRAIL,HealthEpisodeKind.BIKE,
                HealthEpisodeKind.WALK,HealthEpisodeKind.TRAINING,HealthEpisodeKind.SPORT,
            )
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf(
                    "ALL" to "Tout",
                    "SPORT" to "Activités",
                    "SLEEP" to "Sommeil",
                    "OTHER" to "Quotidien",
                ).forEach { (id,label)->
                    FilterChip(filter==id,{filter=id;page=0},label={Text(label)})
                }
            }
            val query=search.trim()
            val visible=episodes.filter { episode->
                val category=when(filter) {
                    "SLEEP"->episode.kind==HealthEpisodeKind.SLEEP
                    "SPORT"->episode.kind in sportKinds
                    "OTHER"->episode.kind in setOf(HealthEpisodeKind.DAILY_ACTIVITY,HealthEpisodeKind.REST,HealthEpisodeKind.UNASSIGNED)
                    else->true
                }
                val matches=query.isBlank() || episode.title.contains(query,ignoreCase=true) ||
                    episode.kind.name.contains(query,ignoreCase=true)
                category && matches
            }
            val sportCount=episodes.count { it.kind in sportKinds }
            val sleepCount=episodes.count { it.kind==HealthEpisodeKind.SLEEP }
            Text("${episodes.size} épisodes sur la période · ${sportCount} activités · ${sleepCount} sommeils")
            if(visible.size!=episodes.size)Text("${visible.size} résultat(s)",style=MaterialTheme.typography.bodySmall)
            if(viewFrom!=null && visible.isEmpty() && !limited)
                Text(if(query.isBlank())"Aucune donnée dans cette période. Change de période ou vérifie les sources."
                    else "Aucun résultat pour « $query » dans cette période.")
            visible.drop(page*20).take(20).forEach { episode->
                OutlinedButton(
                    onClick={
                        selectedEpisode=episode.id
                        selectedSeed=episode.seeds.firstOrNull()?.raw?.key?.let(HealthEpisodes::stableId)
                    },
                    modifier=Modifier.fillMaxWidth().testTag("samsung-episode-${episode.kind}"),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(episode.title)
                        Text(TrustedHealthDisplay.localTime(episode.start.toString(),ZoneId.systemDefault()),style=MaterialTheme.typography.bodySmall)
                        Text(confidenceLabel(episode.confidence),style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if(page>0)TextButton(onClick={page--}) { Text("Résultats précédents") }
            if((page+1)*20<visible.size)TextButton(onClick={page++}) { Text("Résultats suivants") }
            if(!limited && viewFrom!=null && viewUntil!=null)HealthPeriodAnalysis(episodes,viewFrom!!,viewUntil!!)
            Text(
                "Gère les imports dans Sources et imports.",
                style=MaterialTheme.typography.bodySmall,
            )
        } else {
            Text("Tu peux quitter cet écran : la synchronisation continue.")
            TextButton(enabled=!busy,onClick={healthConnect=true}) { Text("Ajouter les sources Health Connect") }
            pendingIssue?.let {
                Text("Import Samsung à recommencer",style=MaterialTheme.typography.titleSmall)
                Text(it,color=MaterialTheme.colorScheme.error)
                TextButton(enabled=!busy,onClick={action { refreshPending() }}) { Text("Réessayer les imports en attente") }
            }
            if(manualActive)TextButton(enabled=job==null,onClick={scope.launch {manualControl {cancelManual()};resumeTick++}}) {Text("Arrêter la synchronisation")}
            if(manualError!=null)TextButton(enabled=job==null,onClick={scope.launch {manualControl {resumeManual(true)};resumeTick++}}) {Text("Réessayer")}
            if(manualState?.phase in setOf(SamsungManualImportPhase.FAILED, SamsungManualImportPhase.CANCELLED))
                TextButton(enabled=job==null,onClick={scope.launch {manualControl {resumeManual(true)};resumeTick++}}) {Text("Reprendre la synchronisation")}
            else if(!manualActive)pendingState?.item?.run?.takeIf {pendingIssue==null}?.let {pending->
                val previous=SamsungImportChoice.decode(pending.request)
                Text("Lecture à reprendre")
                Text("${importDisplayDate(previous.from,ZoneId.of(previous.zone))} → ${importDisplayDate(previous.until,ZoneId.of(previous.zone))}")
                Text(previous.families.map {key->samsungLabels[key.substringAfter(':')] ?: if(key.startsWith("TOTAL:"))"Totaux Samsung Health" else "Données Samsung Health"}.distinct().joinToString(" · "))
                TextButton(enabled=job==null,onClick={action {startManual(SamsungImportChoice.decode(pending.request).copy(automatic=false))}}) {Text("Reprendre la synchronisation")}
            }
            pendingState?.item?.takeIf {item->
                !SamsungManualImports.ownsRun(requireNotNull(data),item.id) &&
                    (item.request["samsungCommittedFamilies"] as? JsonObject)?.isNotEmpty()!=true
            }?.let {item->
                TextButton(enabled=!busy,onClick={action {
                    withContext(Dispatchers.IO) {requireNotNull(data).cancel(item.id,true,HealthImportSource.SAMSUNG_DIRECT)}
                    pendingPage=null;inspectedRunId=null;inspectedRun=null;raw=null;pendingRecordIndex=-1
                    refresh();completionMessage="Import en attente annulé. Données déjà enregistrées conservées."
                }}) {Text("Annuler cet import")}
            }
            if((pendingState?.unknownPending ?: 0)>0)Text("${pendingState!!.unknownPending} import(s) à identifier.")
            OutlinedButton(enabled=!busy,onClick={if(data==null) {archivesOnly=false;diagnostic=true} else form=!form}) {
                Text(if(form)"Fermer les réglages d’import" else "Importer / choisir la période")
            }
            if(form && data!=null) {
                OutlinedTextField(from,{from=it},label={Text("Du (AAAA-MM-JJ)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(until,{until=it},label={Text("Jusqu’au (exclu, AAAA-MM-JJ)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
                TextButton(enabled=!busy,onClick={action {
                    browseDay=LocalDate.parse(from).toString();browseDays=28;browseOffset=null;page=0;refresh();manage=false
                }}) { Text("Consulter les 28 jours depuis cette date") }
                TextButton(enabled=!busy,onClick={chooseFamilies=!chooseFamilies}) { Text("Mesures à autoriser · ${families.size} familles") }
                if(chooseFamilies) {
                    (SamsungRecordType.entries.map { "RECORD:${it.name}" to (samsungLabels[it.name] ?: it.name) }+
                        SamsungAggregateKind.entries.map { "TOTAL:${it.name}" to "Total · ${it.name.replace('_',' ')}" }).forEach { (id,label)->
                        Row(Modifier.fillMaxWidth()) {
                            Checkbox(id in families,{ checked->
                                families=if(checked)(families+id).distinct() else families-id
                                if("RECORD:EXERCISE" !in families)route=false
                            },enabled=!busy,modifier=Modifier.testTag("samsung-import-family-$id"))
                            Text(label,Modifier.weight(1f).padding(top=12.dp))
                        }
                    }
                }
                if("RECORD:EXERCISE" in families)Row {
                    Checkbox(route,{route=it},enabled=!busy,modifier=Modifier.testTag("samsung-import-gps"))
                    Text("Inclure la localisation GPS (autorisation distincte)",Modifier.weight(1f))
                }
                Text("Cette lecture n’active pas la synchronisation automatique.",style=MaterialTheme.typography.bodySmall)
                val thisSelectionAutomatic=automaticSelection?.let {saved->
                    saved.from==from && saved.until==until && ZoneId.of(saved.zone).normalized()==ZoneId.systemDefault().normalized() &&
                        saved.families.toSet()==families.toSet() && saved.route==route
                }==true
                if(autoEnabled && !thisSelectionAutomatic)Text("Une autre sélection est déjà synchronisée automatiquement.",style=MaterialTheme.typography.bodySmall)
                Row {
                    Checkbox(thisSelectionAutomatic,{ enabled->action {
                        val selected=if(enabled)choice().copy(automatic=true).json().toString() else null
                        withContext(Dispatchers.IO) {requireNotNull(data).setting("auto_choice",selected)}
                        autoEnabled=enabled
                        refresh()
                    }},enabled=!busy && data!=null && families.isNotEmpty(),modifier=Modifier.testTag("samsung-auto-choice"))
                    Text("Autoriser la synchronisation automatique de cette sélection à l’ouverture de cet écran (au plus toutes les 15 min).",Modifier.weight(1f))
                }
                Button(enabled=!busy && activity!=null,onClick={action {
                    val selected=choice();val source=data;val epoch=source?.archivePresentationEpoch()
                    val requested=selected.permissions()
                    val granted=sdk.value.requestPermissions(requested,requireNotNull(activity))
                    currentCoroutineContext().ensureActive()
                    if(!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        completionMessage="Reviens sur cet écran pour vérifier les autorisations avant de lire."
                        return@action
                    }
                    if(selected!=choice() || data!==source || source?.archivePresentationEpoch()!=epoch) {
                        completionMessage="La sélection ou les données ont changé. Vérifie la période avant de lire."
                        return@action
                    }
                    completionMessage=if(granted.containsAll(requested))
                        "Sélection autorisée. Tu peux lire la période."
                    else "Autorisation partielle. Les familles autorisées pourront être lues ; les autres seront indiquées comme permission absente."
                }}) { Text("Tout autoriser") }
                Button(
                    enabled=!busy && pendingState!=null && pendingState?.item==null && pendingIssue==null && families.isNotEmpty(),
                    onClick={action {startManual(choice())}},
                ) { Text("Lire toute la période") }
                when {
                    manualActive->Unit
                    busy->Text("Une opération locale est en cours.")
                    pendingIssue!=null->Text("La lecture attend la vérification des imports en attente : utilise Réessayer ci-dessus.")
                    pendingState==null->Text("Vérification des imports Samsung en attente…")
                    pendingState?.item!=null->Text("Une synchronisation Samsung Health peut être reprise au-dessus.")
                    families.isEmpty()->Text("Choisis au moins une famille de mesures avant de lire la période.")
                    else->Text("Aucun import Samsung en attente. Tu peux lire toute la période.")
                }
            }
            if(autoEnabled) {
                if(backfillFrom!=null) TextButton(
                    enabled=!busy && pendingState?.item==null && pendingIssue==null && localIssue==null,
                    onClick={action { launchAutomatic(true) }},
                ) { Text("Compléter cette période") }
                TextButton(enabled=!busy,onClick={action {
                    withContext(Dispatchers.IO) { requireNotNull(data).setting("auto_choice",null) }
                    autoEnabled=false;automatic=false;backfillPhrase=null;backfillFrom=null
                }}) { Text("Désactiver la synchronisation automatique") }
            }
            TextButton(enabled=!busy,onClick={archivesOnly=true;diagnostic=true}) {Text("Anciennes archives")}
            data?.let { d->HealthBackupPanel(d,enabled=!busy,onBusyChange={backupBusy=it},onRestored={refresh()}) }
            TextButton(enabled=!busy && data!=null,onClick={deleting=true}) { Text("Effacer toutes les archives santé locales") }
        }
        Disclosure("Comment c’est calculé", "samsung-data-calculation") {
            if (!manage) Text("Consulter les données enregistrées ne relance pas d’import.")
            Text("Les données restent chiffrées sur cet appareil. Les captures et les applications récentes masquent les données Santé.")
            Text("La lecture Samsung Health peut continuer écran fermé. Une interruption conserve la progression ; la reprise vérifie les autorisations propres à Samsung Health.")
            Text("Les réglages de lecture automatique restent distincts de la période que tu lances ici. Leur disponibilité dépend de Samsung Health.")
            Text("Les familles lues sont enregistrées séparément, sans confirmation supplémentaire. Les pages encore incomplètes restent chiffrées et ne sont pas présentées comme des données complètes.")
        }
    }
    episodes.firstOrNull { it.id==selectedEpisode || selectedSeed!=null && it.seeds.any { seed->HealthEpisodes.stableId(seed.raw.key)==selectedSeed } }?.takeIf { selectedEpisode!=null && selectedRevision==null && inspectedRunId==null && raw==null && history==null }?.let { episode ->
        episodeState.SaveableStateProvider(selectedSeed ?: episode.id) {
            HealthEpisodeBrowser(requireNotNull(data),episode,{selectedRevision=it;history=null},correct={ command->
                withContext(Dispatchers.IO) { requireNotNull(data).correct(command) };refresh()
            }) { selectedEpisode=null;selectedSeed=null }
        }
    }
    raw?.takeIf { history==null && (selectedRevision!=null || pendingRecordIndex>=0) }?.let { record -> SamsungRecordDetail(record,revisions=if(selectedRevision==null)null else { { action {
        history=withContext(Dispatchers.IO) { requireNotNull(data).historyRevisions(record.key) }
    } } },dismiss={raw=null;selectedRevision=null;pendingRecordIndex=-1}) }
    history?.let { versions -> FormDialog("Révisions source conservées",{history=null}) {
        Text("Les 100 versions les plus récentes. Les versions différentes restent conservées.")
        versions.forEachIndexed { i,version -> OutlinedButton(onClick={selectedRevision=version;history=null}) {
            Text("Version ${i+1}")
        } }
    } }
    if(deleting)FormDialog("Effacer les archives santé locales ?",{deleting=false}) {
        Text("Efface les imports Samsung et Health Connect de cette archive, les anciennes archives de recette, les réglages automatiques et leurs clés locales. Les applications source et le journal sportif restent inchangés. Cette suppression locale est irréversible.")
        Button(enabled=!busy,onClick={action { withContext(Dispatchers.IO) { if(dataOverride!=null)dataOverride.clear(true) else SamsungArchiveFiles.purge(context) };deleting=false;dismiss() }}) { Text("Confirmer l’effacement local") }
    }
}

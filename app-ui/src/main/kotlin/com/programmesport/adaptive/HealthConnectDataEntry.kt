package com.programmesport.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.healtharchive.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*

internal fun Context.healthActivity(): Activity?=when(this) { is Activity->this;is ContextWrapper->baseContext.healthActivity();else->null }
internal fun hcLabel(type: String)=com.programmesport.healtharchive.presentation.SamsungPresentation.healthConnectFamilies[type] ?: type

internal fun healthManualStatusFr(state:HealthManualImportState):String {
    val families=state.failedTypes.sorted().map {
        com.programmesport.healtharchive.presentation.SamsungPresentation.healthConnectFamilies[it] ?: "données Santé"
    }.distinct().take(3).joinToString(", ")
    val failed=if(families.isEmpty())"La lecture" else families
    return when(state.phase) {
        HealthManualImportPhase.RUNNING -> "Synchronisation en cours."
        HealthManualImportPhase.RETRYING -> "$failed : nouvel essai automatique."
        HealthManualImportPhase.WAITING_FOREGROUND -> "Lecture en pause : rouvre cet écran ou autorise la lecture en arrière-plan."
        HealthManualImportPhase.SUCCEEDED -> if(state.rawIncomplete)HealthManualDailyProgress.partialStatusFr(state)
            ?: "Lecture partielle : certaines sources brutes restent non lues." else "À jour" + (state.finishedAt?.let { raw ->
            runCatching { Instant.parse(raw).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM · HH 'h' mm",Locale.FRENCH)) }.getOrNull()
        }?.let { " · $it" } ?: "")
        HealthManualImportPhase.FAILED -> (HealthManualDailyProgress.partialStatusFr(state) ?: "$failed : lecture non terminée. Réessaie.")+(state.faultCode?.let { " (code : $it)" } ?: "")
        HealthManualImportPhase.CANCELLED -> "Synchronisation arrêtée."
    }
}

/** A confirmed partial import still owns private pages excluded from the published data. */
internal fun healthConnectPageProvenance(run: HealthImportRun?, batch: ArchiveBatch): String {
    val type = (batch.requestContext?.get("type") as? JsonPrimitive)?.contentOrNull
    if(type!=null && type in ((run?.request?.get("hcCommittedFamilies") as? JsonObject)?.keys ?: emptySet()))return "Sources confirmées."
    if (run?.status != HealthImportStatus.CONFIRMED) return "Sources non enregistrées pour cette famille."
    val family = if (type != null) run.tasks.filter { it.spec["type"]?.jsonPrimitive?.contentOrNull == type }
        else if (!run.partial) run.tasks else emptyList()
    if (family.isEmpty()) return "Confirmation de cette famille non déterminée."
    val confirmed = family.all { it.cursor?.complete == true && !it.failed }
    return if (confirmed) "Sources confirmées."
        else "Famille non confirmée. Ces sources ne sont pas ajoutées à tes données Santé."
}

/** Same opaque route host and private store as Samsung. Only opaque references/filters are saved. */
@Composable fun HealthConnectDataEntry(dataOverride: HealthDataStore?=null,
    transportOverride: HealthConnectArchiveTransport?=null,legacy: (() -> Unit)?=null,
    browseOnly:Boolean=false,onSources:(()->Unit)?=null,onAssistant:(()->Unit)?=null,historyCatchUpOnly:Boolean=false,
    clientOverride:HealthConnectClient?=null,onBackup:(()->Unit)?=null,dismiss: ()->Unit) {
    PrivateSurfaceStateHost("health-connect-data") {
        HealthConnectDataEntryContent(dataOverride,transportOverride,legacy,browseOnly,onSources,onAssistant,
            historyCatchUpOnly,clientOverride,onBackup,dismiss)
    }
}

@Composable private fun HealthConnectDataEntryContent(dataOverride: HealthDataStore?=null,
    transportOverride: HealthConnectArchiveTransport?=null,legacy: (() -> Unit)?=null,
    browseOnly:Boolean=false,onSources:(()->Unit)?=null,onAssistant:(()->Unit)?=null,historyCatchUpOnly:Boolean=false,
    clientOverride:HealthConnectClient?=null,onBackup:(()->Unit)?=null,dismiss: ()->Unit) {
    // Santé follows the device's civil calendar, as the main Health surface does.
    // The sport/Assistant presentation zone never rewrites a confirmed import choice.
    val civil=rememberCivilClock(com.programmesport.Settings())
    val latestZone by rememberUpdatedState(civil.zone)
    val catchUpTarget=remember { BringIntoViewRequester() }
    var catchUpFocused by rememberSaveable { mutableStateOf(false) }
    val context=LocalContext.current;val activity=context.healthActivity();val scope=rememberCoroutineScope()
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val client=remember { lazy { clientOverride ?: HealthConnectClient.getOrCreate(context.applicationContext) } }
    val transport=remember { lazy { transportOverride ?: AndroidHealthConnectArchiveTransport(client.value) } }
    var data by remember { mutableStateOf<HealthDataStore?>(null) }
    val permissionOwner=remember {HealthPermissionRequestOwner<HealthPermissionImportSelection>()}
    var permissionTicket by remember {mutableStateOf<HealthPermissionRequestOwner.Ticket<HealthPermissionImportSelection>?>(null)}
    var permissionReturn by remember {mutableIntStateOf(0)}
    var job by remember { mutableStateOf<Job?>(null) }
    val autoController=remember(context) { (context.applicationContext as? SportApplication)?.healthAuto }
    var backgroundSettings by rememberSaveable { mutableStateOf(false) }
    var backgroundAllowed by remember { mutableStateOf(false) }
    var backgroundTicket by remember { mutableStateOf<HealthArchiveTicket?>(null) }
    var restoredBackgroundToken by remember { mutableStateOf<String?>(null) }
    val backgroundActive=backgroundTicket?.active==true
    var status by remember { mutableStateOf("Ouverture des données locales…") }
    var permissionNotice by remember {mutableStateOf<String?>(null)}
    fun permissionMessage(message:String) {status=message;permissionNotice=message}
    var completionStatus by remember { mutableStateOf<String?>(null) }
    var actionFailure by remember { mutableStateOf(false) }
    var coverageOpen by rememberSaveable { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) };var tried by remember { mutableStateOf<List<Any?>?>(null) }
    var browseDay by rememberSaveable { mutableStateOf(civil.day.minusDays(27).toString()) }
    var browseDays by rememberSaveable { mutableIntStateOf(28) }
    var browseOffset by rememberSaveable { mutableStateOf<Int?>(null) }
    var browseMinutes by rememberSaveable { mutableIntStateOf(60) }
    var archiveBounds by remember { mutableStateOf<Pair<String,String>?>(null) }
    var limited by remember { mutableStateOf(false) }
    var from by rememberSaveable { mutableStateOf(civil.day.minusDays(29).toString()) }
    var until by rememberSaveable { mutableStateOf(civil.day.plusDays(1).toString()) }
    var types by rememberSaveable { mutableStateOf(AndroidHealthConnectArchiveTransport.types.keys.toList()) }
    var automatic by rememberSaveable { mutableStateOf(false) };var historyPermission by rememberSaveable { mutableStateOf(false) }
    var choicesOpen by rememberSaveable { mutableStateOf(false) };var advanced by rememberSaveable { mutableStateOf(false) };var period by rememberSaveable { mutableStateOf("30 jours") };var form by rememberSaveable { mutableStateOf(true) }
    val episodeState=rememberSaveableStateHolder()
    var selectedEpisode by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSeed by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRevision by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf("ALL") }
    var viewFrom by remember { mutableStateOf<String?>(null) }
    var viewUntil by remember { mutableStateOf<String?>(null) }
    var episodes by remember { mutableStateOf<List<HealthEpisode>>(emptyList()) }
    var raw by remember { mutableStateOf<RawHealthRecord?>(null) }
    var run by remember { mutableStateOf<HealthImportRun?>(null) }
    var pendingState by remember { mutableStateOf<HealthPendingState?>(null) }
    var pendingIssue by remember { mutableStateOf<String?>(null) }
    var autoEnabled by remember { mutableStateOf(false) }
    var autoAnchor by remember { mutableStateOf<String?>(null) }
    var catchUpHistoryPermission by remember { mutableStateOf<com.programmesport.experience.health.HistoryPermission2027?>(null) }
    var catchUpChoice by remember { mutableStateOf<String?>(null) }
    var catchUpCursor by remember { mutableStateOf<String?>(null) }
    var catchUpPlan by remember { mutableStateOf<com.programmesport.experience.health.BackfillPlan?>(null) }
    val displayedCatchUpChoice = catchUpChoice
    val displayedCatchUpCursor = catchUpCursor
    val displayedCatchUpZone = remember(displayedCatchUpChoice) { confirmedCatchUpZone(displayedCatchUpChoice) }
    var backfillPhrase by remember { mutableStateOf<String?>(null) }
    var backfillFailures by remember { mutableStateOf<List<com.programmesport.experience.health.BackfillFailure>>(emptyList()) }
    var backfillFrom by remember { mutableStateOf<String?>(null) }
    var diagnostic by rememberSaveable { mutableStateOf(false) }
    var imports by remember { mutableStateOf<List<HealthImportRun>>(emptyList()) }
    var inspectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var inspectedPage by rememberSaveable { mutableIntStateOf(0) }
    var inspectedRecord by rememberSaveable { mutableIntStateOf(-1) }
    var auditPage by remember { mutableStateOf<ArchiveBatch?>(null) }
    var auditRun by remember { mutableStateOf<HealthImportRun?>(null) }
    var history by remember { mutableStateOf<List<String>?>(null) }
    var manualState by remember(data) { mutableStateOf<HealthManualImportState?>(null) }
    var manualDiagnosticRun by remember(data) {mutableStateOf<HealthImportRun?>(null)}
    LaunchedEffect(data,manualState) {
        val store=data
        val id=manualState?.runId
        manualDiagnosticRun=if(store!=null && id!=null)withContext(Dispatchers.IO) {store.run(id)} else null
    }
    val manualOverride=remember(data,transportOverride,autoController) {
        data?.takeIf { !browseOnly && (dataOverride!=null || transportOverride!=null) }?.let { store ->
            requireNotNull(autoController).manualImport(store,transport.value) { _ -> HealthManualAccess.AVAILABLE }
        }
    }
    val manualActive=manualState?.phase in setOf(HealthManualImportPhase.RUNNING,HealthManualImportPhase.RETRYING,HealthManualImportPhase.WAITING_FOREGROUND)
    val busy=job!=null || !browseOnly && (backgroundActive || manualActive)
    suspend fun startManual(selected:HealthConnectImportChoice) {
        permissionOwner.retire();permissionNotice=null
        withContext(Dispatchers.IO) {
            if(BuildConfig.DEBUG)android.util.Log.i("HealthImport","click start from=${selected.from} until=${selected.until}")
            if(manualOverride!=null)manualOverride.startManual(selected) else requireNotNull(autoController).startManual(selected)
        }
        manualState=withContext(Dispatchers.IO) {data?.let(HealthConnectDurableImport::latestManual)}
    }
    suspend fun resumeManual()=withContext(Dispatchers.IO) {
        if(manualOverride!=null)manualOverride.resumeManual() else autoController?.resumeManual()
    }
    suspend fun cancelManual()=withContext(Dispatchers.IO) {
        if(manualOverride!=null)manualOverride.cancelManual() else autoController?.cancelManual()
    }
    suspend fun manualControl(block:suspend()->Unit) {
        try {block();actionFailure=false}
        catch(c:CancellationException) {throw c}
        catch(t:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            actionFailure=true;status="La lecture est indisponible. Réessaie ou vérifie les autorisations."
        }
    }
    fun importer()=HealthConnectDataImport(requireNotNull(data),transport.value)
    fun choice()=HealthConnectImportChoice(from,until,civil.zone.id,types,automatic=false)
    suspend fun refreshPending() {
        if(browseOnly)return
        val d=data ?: return
        try {
            val loaded=loadPendingImport(d,HealthImportSource.HEALTH_CONNECT,HealthConnectDataImport::validate,inspectReview=false)
            pendingState=loaded;run=loaded.item?.run;pendingIssue=null
        } catch(t: Exception) {
            if(t is CancellationException)throw t
            pendingState=null;run=null
            pendingIssue="Les imports en attente ne peuvent pas être vérifiés. Réessaie."
        }
    }
    /** Null : la permission n’a pas pu être lue. Ce n’est pas un refus d’historique. */
    suspend fun historyAccess(zone: ZoneId): Pair<Boolean, LocalDate?>? = try {
        val granted=androidx.health.connect.client.permission.HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in
            client.value.permissionController.getGrantedPermissions()
        if(granted) true to null else false to com.programmesport.experience.health.HealthSync.historyPermissionFloor(Instant.now(), zone)
    } catch(c: CancellationException) { throw c }
    catch(t: Throwable) {
        if(com.programmesport.ScreenFailures.fatal(t))throw t
        null
    }
    suspend fun showBackfill(launch: Boolean, phase: com.programmesport.experience.health.BackfillPhase = com.programmesport.experience.health.BackfillPhase.RECENT): HealthBackfillSlice? {
        // Archive-only navigation must stay local and must not initialise provider IPC.
        if(browseOnly) { backfillPhrase=null;backfillFrom=null;return null }
        val d=data ?: return null
        val encoded=withContext(Dispatchers.IO) { d.setting("hc_auto_choice") } ?: run {
            backfillPhrase=null;backfillFrom=null;return null
        }
        val saved=Json.decodeFromString(HealthConnectImportChoice.serializer(), encoded)
        val zone=ZoneId.of(saved.zone)
        val anchor=com.programmesport.experience.health.HealthSync.automaticAnchor(withContext(Dispatchers.IO) { d.setting("hc_auto_last") }).instant
        val archiveLast=withContext(Dispatchers.IO) { d.sourceBounds(HealthImportSource.HEALTH_CONNECT)?.second?.atZone(zone)?.toLocalDate() }
        val access=historyAccess(zone) ?: run {
            backfillFrom=null
            backfillPhrase="Impossible de vérifier l’autorisation d’historique. Aucune lecture de rattrapage n’est lancée."
            return null
        }
        val (authorized, floor)=access
        catchUpHistoryPermission = if (floor == null) null else if (client.value.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE)
            com.programmesport.experience.health.HistoryPermission2027.AVAILABLE else com.programmesport.experience.health.HistoryPermission2027.UNSUPPORTED
        val slice=d.prepareBackfill(
            com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,
            LocalDate.parse(saved.from),zone,anchor,archiveLast,authorized,floor,launch,
            "${saved.zone}|${saved.types.sorted().joinToString(",")}", phase = phase,
        )
        backfillFailures=slice.plan.cursor.failures.filter { (it.attempts >= 2 || it.code == "PROVIDER_LIMIT") && it.untilExclusive <= LocalDate.now(zone).minusDays(2) }
        catchUpPlan=slice.plan.copy(unreadableBefore = floor?.takeIf { !authorized })
        catchUpChoice=encoded
        catchUpCursor=withContext(Dispatchers.IO) { d.setting(com.programmesport.experience.health.HealthSync.backfillSetting(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT)) }
        backfillPhrase=slice.plan.phraseFr
        backfillFrom=slice.from?.toString()
        return slice
    }
    suspend fun refresh() {
        refreshPending()
        val d=requireNotNull(data);val zone=civil.zone
        val revision=d.changes.value;val epoch=d.presentationEpoch.value
        val (a,b)=com.programmesport.HealthBrowseWindow(browseDay,browseDays,browseOffset,browseMinutes).range(zone)
        limited=false
        archiveBounds=withContext(Dispatchers.IO) { d.bounds()?.let { it.first.atZone(zone).toLocalDate().toString() to it.second.atZone(zone).toLocalDate().toString() } }
        try {
            val reading=HealthDataWorkspace.overview(d,a,b,zone)
            currentCoroutineContext().ensureActive()
            check(latestZone==zone && d.changes.value==revision && d.presentationEpoch.value==epoch) {"HEALTH_VIEW_RETIRED"}
            episodes=reading
        }
        catch(t:Exception) { if(t is CancellationException || !healthViewLimit(t))throw t;episodes=emptyList();limited=true }
        viewFrom=a.atZone(zone).toString();viewUntil=b.atZone(zone).toString()
        autoEnabled=withContext(Dispatchers.IO) { d.setting("hc_auto_choice")!=null }
        autoAnchor=withContext(Dispatchers.IO) { d.setting("hc_auto_last") }
        imports=withContext(Dispatchers.IO) { d.runs().filter { HealthImportIdentity.source(it)==HealthImportSource.HEALTH_CONNECT } }
        // Opening the manual form must not resume the previously confirmed selection.
        if(historyCatchUpOnly)showBackfill(false)
    }
    fun action(block: suspend ()->Unit) {
        if(busy)return
        actionFailure=false
        completionStatus=null
        val task=scope.launch(start=CoroutineStart.LAZY) {
            try { block() }
            catch(c: CancellationException) { completionStatus="Lecture en pause. Tu peux la reprendre.";throw c }
            catch(t: Throwable) {
                if(com.programmesport.ScreenFailures.fatal(t))throw t
                // Frames and class names supplied by a provider are not trusted metadata.
                android.util.Log.w("HealthConnectImport",healthImportUiFailureLog(t))
                actionFailure=true
                completionStatus=when(t.message) {
                    "HEALTH_PERMISSION_REQUIRED","HEALTH_PERMISSION_REVOKED"->"Autorisation manquante ou catégorie indisponible. Vérifie ta sélection."
                    "HEALTH_HISTORY_PERMISSION_REQUIRED","HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED"->"Pour cette période ancienne, active l’autorisation d’historique étendu. La date du premier accord n’étant pas exposée, l’application n’annonce pas une lecture ancienne complète sans cette permission."
                    "HEALTH_IMPORT_NO_COMPLETE_FAMILY"->"Aucune famille n’a pu être vérifiée. Reprends la lecture avant de confirmer."
                    "HEALTH_IMPORT_ALREADY_PENDING"->"Une lecture est déjà en attente. Reprends-la ici ou vérifie Sources et imports avant de choisir une autre période ou sélection."
                    "HEALTH_CHANGE_TOKEN_EXPIRED"->"Le suivi des changements a expiré. Annule l’import en attente puis choisis Relire après expiration. Aucune absence ne sera interprétée comme une suppression."
                    "HEALTH_VIEW_LIMIT","HEALTH_VIEW_BYTE_LIMIT","HEALTH_CONTEXT_POINT_LIMIT","HEALTH_IDENTITY_COMPARISON_LIMIT"->"Trop de données sur cette période. Choisis une période plus courte."
                    "HEALTH_CHANGE_CHECKPOINT_CONFLICT"->"Le suivi a changé. Annule cet import, puis relis la période."
                    else->if(browseOnly)"Tes données sont indisponibles. Réessaie ou ouvre Sources et imports." else "La lecture n’a pas abouti. Vérifie les dates et les autorisations."
                }
            } finally {
                withContext(NonCancellable) { refreshPending() }
                completionStatus?.let { status=it };completionStatus=null
                job=null
            }
        };job=task;task.start()
    }
    suspend fun collect(id: String,auto: Boolean=false) {
        val completed=importer().collect(id) { run=it }
        run=completed
        if(auto && com.programmesport.experience.health.HealthSync.automaticConfirmationAllowed(completed.partial) && requireNotNull(data).backfillConsentCurrent(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,completed.request)) {
            val saved=importer().confirm(id)
            val choice=HealthConnectImportChoice.decode(completed.request)
            withContext(Dispatchers.IO) {
                val store=requireNotNull(data)
                val covered=store.confirmBackfillRead(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT, completed, LocalDate.parse(choice.from), LocalDate.parse(choice.until), "${choice.zone}|${choice.types.sorted().joinToString(",")}", ZoneId.of(choice.zone), automaticSlice = true)
                if (covered && LocalDate.parse(choice.until) > LocalDate.now(ZoneId.of(choice.zone)) && completed.request["recentSnapshotOnly"]?.jsonPrimitive?.booleanOrNull != true) store.setting("hc_auto_last", com.programmesport.experience.health.HealthSync.confirmedAnchor())
            }
            refresh();completionStatus="Synchronisation autorisée : ${saved.newRecords} nouveaux, ${saved.updates} mises à jour, ${saved.alreadyKnown} déjà connus."
        } else if(auto) {
            showBackfill(false)
            completionStatus=if(completed.partial) "Lecture partielle : ${completed.records} enregistrements conservés en attente. Aucune confirmation automatique." else "Lecture conservée en attente : l’autorisation automatique a changé. Confirme cet import explicitement."
        }
        else completionStatus=if(completed.partial)
            "Lecture incomplète. Vérifie le bilan avant de confirmer les familles lues."
        else "Toutes les pages ont été lues. Vérifie le bilan puis confirme une seule fois."
    }
    suspend fun delegateHistory(): Boolean {
        if(dataOverride!=null || transportOverride!=null)return false
        val controller=autoController ?: return false
        val state=controller.preferences.load()
        val access=controller.inspectAccess()
        backgroundAllowed=HealthAutoWork.allowed(state,access)
        if(!backgroundAllowed)return false
        val accepted=controller.archiveBackfill(state.generation).start(state.generation)
        backgroundTicket=withContext(Dispatchers.IO) { data?.let(HealthArchiveBackfill::ticket) }
        if(accepted)completionStatus="Lecture de l’historique programmée avec Android."
        return accepted
    }
    suspend fun launchAutomatic(ignoreQuiet: Boolean, historyOnly: Boolean = false) {
        if(delegateHistory())return
        val d=requireNotNull(data)
        val encoded=withContext(Dispatchers.IO) { d.setting("hc_auto_choice") } ?: return
        val saved=Json.decodeFromString(HealthConnectImportChoice.serializer(), encoded)
        val selection="${saved.zone}|${saved.types.sorted().joinToString(",")}"
        val stored=withContext(Dispatchers.IO) { d.setting("hc_auto_last") }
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
            if(!d.backfillConsentCurrent(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,buildJsonObject { put("hcChoice",recent.json()) })) return
            val pending=withContext(Dispatchers.IO) { d.pendingImports(HealthImportSource.HEALTH_CONNECT) }
            val matching=pending.firstOrNull { it.run?.request?.let { request ->
                val choice=(request["hcChoice"] as? JsonObject) ?: request
                choice["automatic"]?.jsonPrimitive?.booleanOrNull == true && request["backfillSlice"]?.jsonPrimitive?.booleanOrNull == true && HealthRecentRead.sameSelection(request,buildJsonObject { put("hcChoice",recent.json()) }) && choice["from"]?.jsonPrimitive?.content==from.toString() && choice["until"]?.jsonPrimitive?.content==until.toString()
            } == true }
            if(phase == com.programmesport.experience.health.BackfillPhase.HISTORY && pending.isNotEmpty() && matching==null) return
            if(phase == com.programmesport.experience.health.BackfillPhase.RECENT && pending.any { it.id != matching?.id && it.run?.let { run -> HealthRecentRead.allowed(run,buildJsonObject { put("hcChoice",recent.json()) }) } != true }) return
            val launching=showBackfill(true,phase) ?: return
            if(launching.from==null) {
                if(phase==com.programmesport.experience.health.BackfillPhase.RECENT)continue
                return
            }
            check(launching.from==from && launching.untilExclusive==until) { "HEALTH_BACKFILL_WINDOW_CHANGED" }
            try {
                val id=matching?.id ?: importer().begin(recent, recentRefresh = phase == com.programmesport.experience.health.BackfillPhase.RECENT, backfillSlice = true).id
                collect(id,true)
                val completed=withContext(Dispatchers.IO) { d.run(id) }
                if(completed?.status!=HealthImportStatus.CONFIRMED) {
                    if(completed?.partial == true) d.failBackfill(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,selection,from,until,backfillFailureCode(completed))
                    showBackfill(false)
                    return
                }
            } catch(c: CancellationException) { throw c }
            catch(t: Throwable) {
                if(com.programmesport.ScreenFailures.fatal(t))throw t
                val code=backfillFailureCode(t)
                d.failBackfill(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,selection,from,until,code)
                throw t
            }
        }
    }
    fun requestPermissions(required:Set<String>,selected:HealthConnectImportChoice?=null) {
        val store=data ?: return
        val ticket=permissionOwner.begin(store,store.archivePresentationEpoch(),selected?.let {HealthPermissionImportSelection(it,historyPermission)},required)
        if(ticket==null) {
            permissionMessage("Une demande d’autorisation attend encore son retour. Reviens ici avant de réessayer.")
        } else {permissionNotice=null;permissionTicket=ticket}
    }
    // A separate registry key binds each result closure to its exact immutable RAM ticket.
    // Reusing a launcher and reading a mutable pending selection could consume a newer request.
    key(permissionTicket) {
        val renderedTicket=permissionTicket
        val permissions=rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
            if(renderedTicket!=null && permissionOwner.returned(renderedTicket))permissionReturn++
        }
        LaunchedEffect(renderedTicket) {
            if(renderedTicket!=null) {
                try {permissions.launch(renderedTicket.permissions)}
                catch(cancelled:CancellationException) {throw cancelled}
                catch(failure:Exception) {
                    permissionOwner.finish(renderedTicket)
                    if(permissionTicket===renderedTicket)permissionTicket=null
                    permissionMessage("Autorisations indisponibles. Vérifie Health Connect dans les réglages Android.")
                }
            }
        }
    }
    DisposableEffect(permissionOwner) {onDispose {permissionOwner.close()}}
    LaunchedEffect(permissionReturn,busy,civil.resumed,civil.zone,permissionTicket) {
        val ticket=permissionTicket ?: return@LaunchedEffect
        if(busy)return@LaunchedEffect
        val store=data
        val selected=runCatching {HealthPermissionImportSelection(choice(),historyPermission)}.getOrNull()
        val resumed=civil.resumed && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val claim=permissionOwner.claim(ticket,store,store?.archivePresentationEpoch() ?: -1L,selected,resumed)
        when(claim) {
            HealthPermissionRequestOwner.Claim.WAITING->Unit
            HealthPermissionRequestOwner.Claim.STALE->{
                permissionOwner.finish(ticket);if(permissionTicket===ticket)permissionTicket=null
                permissionMessage("La sélection ou les données ont changé. Relis la période puis appuie à nouveau sur Importer.")
                tick++
            }
            HealthPermissionRequestOwner.Claim.REFRESH->{
                permissionOwner.finish(ticket);if(permissionTicket===ticket)permissionTicket=null
                permissionMessage("Les autorisations seront vérifiées pour la sélection actuelle.");tick++
            }
            HealthPermissionRequestOwner.Claim.IMPORT->action {
                try {
                    val granted=client.value.permissionController.getGrantedPermissions()
                    currentCoroutineContext().ensureActive()
                    if(!permissionOwner.current(ticket,data,data?.archivePresentationEpoch() ?: -1L,runCatching {HealthPermissionImportSelection(choice(),historyPermission)}.getOrNull()) ||
                        ticket.selection?.choice?.zone!=ZoneId.systemDefault().id || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        permissionMessage("La sélection ou les données ont changé. Relis la période puis appuie à nouveau sur Importer.")
                        return@action
                    }
                    val readPermissions=requireNotNull(ticket.selection).choice.types.map(AndroidHealthConnectArchiveTransport::permission)
                    if(readPermissions.none {it in granted}) {
                        permissionMessage("Autorisation absente ou refusée. Aucune lecture démarrée.");tick++
                    } else {
                        permissionMessage("Préparation de la lecture…");startManual(requireNotNull(ticket.selection).choice)
                    }
                } finally {
                    permissionOwner.finish(ticket);if(permissionTicket===ticket)permissionTicket=null
                }
            }
        }
    }
    DisposableEffect(lifecycle,activity) {
        val releasePrivacy=HealthWindowPrivacy.acquire(activity?.window)
        val observer=LifecycleEventObserver { _,event->if(event==Lifecycle.Event.ON_STOP)job?.cancel() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer);job?.cancel();releasePrivacy() }
    }
    val archiveRevision=data?.changes?.collectAsStateWithLifecycle()?.value ?: 0L
    val presentationEpoch=data?.presentationEpoch?.collectAsStateWithLifecycle()?.value ?: 0L
    DisposableEffect(civil.zone) {
        onDispose {job?.cancel();episodes=emptyList();viewFrom=null;viewUntil=null}
    }
    LaunchedEffect(tick,busy,civil.zone,civil.day,civil.refresh,civil.resumed,archiveRevision,presentationEpoch) {
        val key=listOf(tick,civil.zone,civil.day,civil.refresh,archiveRevision,presentationEpoch)
        if(!busy && tried!=key && civil.resumed && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            tried=key
            action {
                if(data==null)data=withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
                // This route never imports on resume, but its permission-dependent plan must be current.
                refresh()
                completionStatus="Samsung et Health Connect partagent les mêmes épisodes, avec toutes les sources conservées."
            }
        }
    }
    LaunchedEffect(inspectedId,inspectedPage,inspectedRecord,data,tick) {
        val id=inspectedId ?: return@LaunchedEffect
        val d=data ?: return@LaunchedEffect
        try {
            auditRun=withContext(Dispatchers.IO) { d.run(id) }
            auditPage=withContext(Dispatchers.IO) { d.pendingPage(id,inspectedPage) }
            if(selectedRevision==null)raw=auditPage?.upserts?.getOrNull(inspectedRecord)
        } catch(c: CancellationException) { throw c }
        catch(t: Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;status="Cette page est indisponible. Réessaie." }
    }
    LaunchedEffect(selectedRevision,data) {
        val d=data ?: return@LaunchedEffect
        val id=selectedRevision ?: return@LaunchedEffect
        raw=null
        try { raw=withContext(Dispatchers.IO) { requireNotNull(d.source(id)).raw } }
        catch(c: CancellationException) { throw c }
        catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            currentCoroutineContext().ensureActive()
            raw=null;selectedRevision=null
            status="Cette source est indisponible."
        }
    }

    LaunchedEffect(data,lifecycle,tick) {
        val store=data ?: return@LaunchedEffect
        if(browseOnly)return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
          observeHealthManualImport(store.changes,
            resume={resumeManual();actionFailure=false},
            read={withContext(Dispatchers.IO) {HealthConnectDurableImport.latestManual(store)}},
            publish={manualState=it},
            refreshTerminal={latest->
                refresh()
                if(latest.phase==HealthManualImportPhase.SUCCEEDED)form=false
            },
            failure={error->
                // Archive writes can supersede a view while an import completes. Its
                // known data remain visible; observation continues for the next revision.
                if(error.message!="HEALTH_VIEW_RETIRED") {
                    actionFailure=true
                    status="La lecture est indisponible. Réessaie ou vérifie les autorisations."
                }
            })
        }
    }

    LaunchedEffect(data,tick) {
        val store=data ?: return@LaunchedEffect
        // Ticket restoration belongs to the explicitly opened history catch-up route.
        if(browseOnly || !historyCatchUpOnly)return@LaunchedEffect
        while(isActive && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            if(job==null) {
                backgroundAllowed=try {autoController?.let { HealthAutoWork.allowed(it.preferences.load(),it.inspectAccess()) }==true}
                    catch(c: CancellationException) {throw c} catch(_: Exception) {false}
                backgroundTicket=withContext(Dispatchers.IO) {
                    HealthArchiveBackfill.ticket(store)?.let {
                        if(it.active && (!backgroundAllowed || it.generation!=autoController?.preferences?.load()?.generation || it.choice!=store.setting("hc_auto_choice")))
                            it.copy(state="PAUSED",message="Lecture suspendue : les accords ou la sélection ont changé. Vérifie les réglages avant de reprendre.") else it
                    }
                }
                backgroundTicket?.takeIf { it.active && it.token!=restoredBackgroundToken && backgroundAllowed }?.let { ticket ->
                    autoController?.work?.archive(ticket.token,ticket.generation)
                    restoredBackgroundToken=ticket.token
                }
                if(backgroundTicket!=null) {
                    refreshPending()
                    imports=withContext(Dispatchers.IO) {store.runs().filter {HealthImportIdentity.source(it)==HealthImportSource.HEALTH_CONNECT}}
                    showBackfill(false)
                }
            }
            delay(2000)
        }
    }
    if(backgroundSettings && autoController!=null) {
        HealthAutoSettings(autoController) {backgroundSettings=false;tick++}
        return
    }
    if(coverageOpen) {
        HealthDataCoverageScreen({coverageOpen=false},{coverageOpen=false},{coverageOpen=false;diagnostic=true;form=true},dataOverride=data)
        return
    }
    Page(if(browseOnly)"Santé" else "Health Connect","Retrouve tes activités, tes nuits et tes mesures") {
        Secondary("Retour",dismiss)
        permissionNotice?.let {Text(it,Modifier.testTag("health-permission-result"))}
        if(!browseOnly) {
            Text("La lecture peut continuer écran fermé si tu l’autorises dans Android.", Modifier.testTag("health-background-explanation"))
            if(advanced)autoController?.let { TextButton({backgroundSettings=true},Modifier.testTag("health-background-settings")) {Text("Réglages de synchronisation en arrière-plan")} }
            backgroundTicket?.let { ticket ->
                Text(when(ticket.state) {"QUEUED"->"Lecture programmée avec Android.";"READING"->"Lecture en arrière-plan en cours ; tu peux fermer cet écran.";"DONE"->ticket.message ?: "Périodes demandées confirmées.";else->ticket.message ?: "Rattrapage en pause."},Modifier.testTag("health-background-status"))
                if(!ticket.active && ticket.state!="DONE")TextButton(enabled=!busy,onClick={action {delegateHistory()}}) {Text("Reprendre le rattrapage en arrière-plan")}
            }
        }
        if(browseOnly) {
            Text("Consulte les données déjà archivées, toutes sources réunies. Les imports et sauvegardes sont accessibles depuis leurs espaces dédiés.")
            onSources?.let { Secondary("Sources et imports",it) }
            onAssistant?.let { Secondary("Interroger mes données dans l’Assistant",it) }
        }
        if (autoEnabled && !browseOnly && displayedCatchUpZone != null) catchUpPlan?.let { plan ->
                val zone=displayedCatchUpZone
                val scene=com.programmesport.experience.health.HealthSync.catchUp(com.programmesport.experience.health.CatchUpFacts(
                    com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,plan,LocalDate.now(zone),zone,
                    failures=backfillFailures.maxOfOrNull { it.attempts } ?: 0,
                    pendingPartial=run?.partial == true, historyPermission=catchUpHistoryPermission))
                LaunchedEffect(historyCatchUpOnly,plan) {
                    if(historyCatchUpOnly && !catchUpFocused) {
                        withFrameNanos { }
                        catchUpTarget.bringIntoView();catchUpFocused=true
                    }
                }
                HealthCatchUp2027(scene, background=backgroundAllowed, modifier=Modifier.bringIntoViewRequester(catchUpTarget), enabled = !busy && pendingState?.item == null && pendingIssue == null, onAction={ wanted -> if (!busy && pendingState?.item == null && pendingIssue == null) action {
                    val confirmedStore=requireNotNull(data)
                    val ledgerKey=com.programmesport.experience.health.HealthSync.backfillSetting(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT)
                    withContext(Dispatchers.IO) {
                        check(confirmedStore.setting("hc_auto_choice") == displayedCatchUpChoice && confirmedStore.setting(ledgerKey) == displayedCatchUpCursor) {
                            "Le rattrapage ou la sélection a changé. Relis les sources avant de continuer."
                        }
                    }
                    when(wanted) {
                        com.programmesport.experience.health.CatchUpAction.READ_ALL_REMAINING -> {
                            if(delegateHistory())return@action
                            val begin=plan.remainingFrom ?: return@action
                            val end=plan.remainingUntilInclusive ?: return@action
                            val raw=withContext(Dispatchers.IO) { confirmedStore.setting("hc_auto_choice") } ?: return@action
                            val selection=Json.decodeFromString(HealthConnectImportChoice.serializer(), raw)
                            startManual(selection.copy(from=begin.toString(),until=end.plusDays(1).toString(),automatic=false))
                        }
                        com.programmesport.experience.health.CatchUpAction.ALLOW_HISTORY -> { requestPermissions(setOf(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)) }
                        com.programmesport.experience.health.CatchUpAction.STOP_HERE -> { val store=requireNotNull(data);val raw=withContext(Dispatchers.IO) { store.setting("hc_auto_choice") } ?: return@action
                        val saved=Json.decodeFromString(HealthConnectImportChoice.serializer(), raw)
                        val edge=plan.cursor.confirmedFrom ?: return@action
                        store.changeCatchUpHorizon(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,
                            requireNotNull(displayedCatchUpChoice), displayedCatchUpCursor, saved.copy(from=edge.toString()).json().toString());refresh() }
                        else -> launchAutomatic(true, historyOnly = wanted != com.programmesport.experience.health.CatchUpAction.READ_RECENT)
                    }
                } })
            } else backfillPhrase?.let { Text(it,style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("health-backfill-status")) }
        backfillFailures.lastOrNull()?.let { failed ->
            TextButton(enabled=!busy,onClick={ action {
                val store=requireNotNull(data)
                val encoded=withContext(Dispatchers.IO) { store.setting("hc_auto_choice") } ?: return@action
                val saved=Json.decodeFromString(HealthConnectImportChoice.serializer(), encoded)
                store.retryBackfill(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,"${saved.zone}|${saved.types.sorted().joinToString(",")}",failed.from,failed.untilExclusive)
                launchAutomatic(true,historyOnly=true)
            } }) { Text("Réessayer cette période") }
            TextButton(enabled=!busy,onClick={ action {
                val store=requireNotNull(data)
                val encoded=withContext(Dispatchers.IO) { store.setting("hc_auto_choice") } ?: return@action
                val saved=Json.decodeFromString(HealthConnectImportChoice.serializer(), encoded)
                store.changeCatchUpHorizon(com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT,
                    requireNotNull(displayedCatchUpChoice), displayedCatchUpCursor,
                    saved.copy(from=failed.untilExclusive.toString(),until=LocalDate.now(ZoneId.of(saved.zone)).plusDays(1).toString()).json().toString())
                refresh()
            } }) { Text("Arrêter le rattrapage au ${failed.untilExclusive}") }
        }
        val displayedImportChoice=try {choice()} catch(_:Exception) {null}
        val previousSelection=manualState?.let {saved->displayedImportChoice?.let {healthManualHasDifferentSelection(saved,it)}}==true
        if(previousSelection)Text("Le bilan conservé concerne une autre sélection. Ce nouveau choix n’a pas encore été lu.",
            Modifier.testTag("hc-manual-different-selection"))
        if(manualState!=null) HealthSourceState(if(actionFailure)status else
            (if(previousSelection)"Bilan de la sélection précédente : " else "")+healthManualStatusFr(requireNotNull(manualState)),busy=manualActive && !actionFailure,
            failure=actionFailure || manualState?.phase==HealthManualImportPhase.FAILED,modifier=Modifier.testTag("hc-data-status"))
        else HealthSourceState(if(browseOnly)"Ton archive locale" else "État de la lecture",status,busy=busy,failure=actionFailure,
            retry=if(!busy && actionFailure && (browseOnly || data==null))({action {
                if(data==null)data=withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
                refresh();completionStatus="Archive locale relue ; sources et dates conservées."
            }}) else null,modifier=Modifier.testTag("hc-data-status"))
        manualState?.let {failed->HealthCurrentImportDiagnostic(failed,manualDiagnosticRun,previousSelection) {type->
            com.programmesport.healtharchive.presentation.SamsungPresentation.healthConnectFamilies[type] ?: "Famille Health Connect"
        }}
        if(!browseOnly) {
        if(advanced)HealthDataCoverageEntry({coverageOpen=true},dataOverride=data)
        // Local receipts only: opening diagnostics never requests a provider or an import.
        HealthClosedImportDiagnostics(imports,manualState?.runId,manualState?.dailyFaults.orEmpty(),diagnostic,currentRun=manualDiagnosticRun) {type->
            com.programmesport.healtharchive.presentation.SamsungPresentation.healthConnectFamilies[type] ?: "Famille Health Connect"
        }
        if(job!=null) { LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}) { Text("Mettre en pause") } }
        pendingIssue?.let { HealthSourceState("Import en attente à vérifier",it,failure=true)
            TextButton(enabled=!busy,onClick={action { refreshPending() }}) { Text("Réessayer les imports en attente") }
        }
        if(manualState?.phase==HealthManualImportPhase.FAILED || manualState?.rawIncomplete==true)manualDiagnosticRun?.takeIf {it.id==manualState?.runId}?.let {failedRun->
            HealthImportDiagnosticPanel(failedRun,familyLabel={type->com.programmesport.healtharchive.presentation.SamsungPresentation.healthConnectFamilies[type] ?: "Famille Health Connect"},
                dailyFaults=manualState?.takeIf {it.runId==failedRun.id}?.dailyFaults.orEmpty())
        }
        if(manualActive) TextButton(enabled=job==null,onClick={scope.launch {manualControl {cancelManual()};tick++}}) {Text("Arrêter la synchronisation")}
        if(manualState?.phase==HealthManualImportPhase.WAITING_FOREGROUND)
            TextButton(enabled=job==null,onClick={scope.launch {manualControl {resumeManual()};tick++}}) {Text("Reprendre ici")}
        if(actionFailure && manualActive)
            TextButton(enabled=job==null,onClick={scope.launch {manualControl {resumeManual()};tick++}}) {Text("Réessayer")}
        if(!manualActive)pendingState?.item?.run?.let { pending ->
            // Passe 8 : la reprise relit la période de l'import en attente, pas celle choisie plus haut ; on la montre.
            val resumed=runCatching {HealthConnectImportChoice.decode(pending.request)}.getOrNull()
            TextButton(enabled=job==null && resumed!=null,onClick={action {startManual(requireNotNull(resumed).copy(automatic=false))}}) {
                Text("Reprendre la synchronisation" + (resumed?.let {" · ${importDisplayDate(it.from,civil.zone)} → ${importDisplayDate(it.until,civil.zone)}"} ?: ""))
            }
        }
        if(!form)OutlinedButton(enabled=!busy,onClick={form=true}) { Text("Importer / choisir la période") }
        if(form) {
            SectionHeader("La période à importer")
            Text("Choisis la période. Les données lues seront enregistrées au fil de la synchronisation.")
            Text("Les mises à jour et suppressions de mesures déjà connues peuvent concerner des dates plus anciennes.",style=MaterialTheme.typography.bodySmall)
            Text("Ce bouton n’active pas la synchronisation automatique.",style=MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("7 jours","30 jours","3 mois","1 an","Tout").forEach { label ->
                    FilterChip(period==label,onClick={
                        period=label
                        val today=civil.day
                        permissionOwner.retire()
                        from=when(label) {
                            "7 jours" -> today.minusDays(6)
                            "30 jours" -> today.minusDays(29)
                            "3 mois" -> today.plusDays(1).minusMonths(3)
                            "1 an" -> today.plusDays(1).minusYears(1)
                            else -> LocalDate.of(1970,1,1)
                        }.toString()
                        until=today.plusDays(1).toString()
                        historyPermission=label in listOf("3 mois","1 an","Tout")
                    },enabled=!busy,label={Text(label)})
                }
            }
            Text("${importDisplayDate(from,civil.zone)} → ${importDisplayDate(until,civil.zone)} (fin exclue) · ${civil.zone.id}",style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("health-import-window"))
            if(historyPermission)Text("Cette période demande l’autorisation distincte d’historique étendu. Un refus restera indiqué ; les autres familles autorisées pourront être enregistrées.",style=MaterialTheme.typography.bodySmall)
            // Passe 8 du S21+ : avec un import en attente (run en pause), le bouton était désactivé et le toucher restait muet.
            // Il reste actif : startManual abandonne ou reprend l'import en attente. Chaque sortie anticipée le dit à l'écran.
            // Contrat D-56 : un import en attente encore repris (annulé, ou en échec de lecture) se reprend par « Reprendre » ;
            // « Importer » n'est actif sur lui que s'il est abandonnable (échec de nos contrôles), comme le fait startManual.
            val pendingBlocks=pendingState?.item!=null && !HealthConnectDurableImport.abandonsStalePending(manualState?.phase,manualState?.faultCode)
            Button(enabled=!busy && data!=null && !pendingBlocks && types.isNotEmpty(),onClick={action {
                fun trace(m:String) { if(BuildConfig.DEBUG)android.util.Log.i("HealthImport",m) }
                trace("click Importer pending=${pendingState?.item?.id} issue=${pendingIssue!=null}")
                if(pendingState==null) { trace("exit: état local en lecture");permissionMessage("Lecture de l’état local en cours. Réessaie dans un instant.");return@action }
                if(pendingIssue!=null) trace("pending issue present: startManual will retire it")
                val selected=choice();val wantsHistory=historyPermission;val source=data;val epoch=source?.archivePresentationEpoch()
                status="Préparation de la lecture…"
                if(transportOverride!=null) {
                    startManual(selected)
                } else {
                    val required=withContext(Dispatchers.IO) {
                        selected.types.filter { type ->
                            try { transport.value.allowed(type);true }
                            catch(failure:HealthImportFailure) {
                                if(!failure.fault.stopImport && failure.fault.result==HealthTaskResult.UNAVAILABLE && failure.fault.reason==HealthFailureReason.SDK_UNSUPPORTED_OPERATION)false
                                else throw failure
                            }
                        }.map(AndroidHealthConnectArchiveTransport::permission).toMutableSet()
                    }
                    if(wantsHistory && client.value.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY)==HealthConnectFeatures.FEATURE_STATUS_AVAILABLE)
                        required.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                    if(client.value.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND)==HealthConnectFeatures.FEATURE_STATUS_AVAILABLE)
                        required.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND)
                    val granted=client.value.permissionController.getGrantedPermissions()
                    currentCoroutineContext().ensureActive()
                    if(selected!=choice() || wantsHistory!=historyPermission || source!==data || source?.archivePresentationEpoch()!=epoch ||
                        selected.zone!=ZoneId.systemDefault().id || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        trace("exit: sélection ou données changées")
                        permissionMessage("La sélection ou les données ont changé. Relis la période puis appuie à nouveau sur Importer.")
                        return@action
                    }
                    val missing=required-granted
                    trace("permissions required=${required.size} missing=${missing.size}")
                    if(missing.isEmpty())startManual(selected)
                    else {
                        status="Autorisations Health Connect à accorder : ${missing.size}. La fenêtre de Health Connect s’ouvre."
                        requestPermissions(required,selected)
                    }
                }
            }},modifier=Modifier.fillMaxWidth()) { Text("Importer mes données Santé") }
            TextButton(onClick={advanced=!advanced},enabled=!busy) { Text(if(advanced)"Masquer les réglages avancés" else "Réglages avancés") }
            if(advanced) {
            SectionHeader("1 · La période à lire")
            OutlinedTextField(from,{if(from!=it)permissionOwner.retire();from=it;period="Personnalisée"},label={Text("Du (AAAA-MM-JJ)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(until,{if(until!=it)permissionOwner.retire();until=it;period="Personnalisée"},label={Text("Jusqu’au (exclu, AAAA-MM-JJ)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
            TextButton(enabled=!busy && data!=null,onClick={action { browseDay=LocalDate.parse(from).toString();browseDays=28;browseOffset=null;page=0;refresh() }}) { Text("Consulter les 28 jours depuis cette date") }
            SectionHeader("2 · Les données choisies")
            Text(types.joinToString(" · ",transform=::hcLabel),style=MaterialTheme.typography.bodyMedium)
            TextButton(onClick={choicesOpen=!choicesOpen}) { Text("Choisir les mesures") }
            if(choicesOpen)AndroidHealthConnectArchiveTransport.types.keys.sortedBy(::hcLabel).forEach { type->
                HealthSourceChoice(hcLabel(type),checked=type in types,change={ checked->permissionOwner.retire();types=if(checked)(types+type).distinct() else types-type },enabled=!busy)
            }
            HealthSourceChoice("Demander l’historique au-delà de 30 jours (autorisation distincte, si disponible)",checked=historyPermission,change={if(historyPermission!=it)permissionOwner.retire();historyPermission=it},enabled=!busy)
            Button(enabled=!busy && data!=null && pendingState?.item==null && pendingIssue==null && types.isNotEmpty(),onClick={action { val selected=choice();startManual(selected) }}) { Text("Lire toute la période") }
            }
            when {
                manualActive -> Unit
                busy -> Text("Une opération locale est en cours.")
                data==null || pendingIssue!=null -> Text("Stockage ou imports en attente indisponibles. Réessaye avant de lire la période.")
                pendingState==null -> Text("Vérification des imports Health Connect en attente…")
                pendingState?.item!=null -> Text("Une synchronisation peut être reprise au-dessus des réglages.")
                types.isEmpty() -> Text("Choisis au moins une famille de mesures avant de lire la période.")
                else -> Text("Aucun import Health Connect en attente. Tu peux lire toute la période.")
            }
            if(advanced) {
            TextButton(enabled=!busy && data!=null && pendingState!=null && pendingState?.item==null && pendingIssue==null && types.isNotEmpty(),onClick={action { val selected=choice();status="Préparation de la lecture…";withContext(Dispatchers.IO) {importer().begin(selected,true)};startManual(selected) }}) { Text("Relire après expiration du suivi") }
            Text("Cette relecture réserve un suivi neuf, conserve les anciennes données et signale une lacune possible dans les suppressions passées. Elle ne réinitialise pas la base.",style=MaterialTheme.typography.bodySmall)
            }
        }
        if(autoEnabled) {
            if(backfillFrom!=null) TextButton(
                enabled=!busy && pendingState?.item==null && pendingIssue==null,
                onClick={action { launchAutomatic(true) }},
            ) { Text("Compléter cette période") }
            TextButton(enabled=!busy,onClick={action { withContext(Dispatchers.IO) { requireNotNull(data).setting("hc_auto_choice",null) };automatic=false;autoEnabled=false;backfillPhrase=null;backfillFrom=null }}) { Text("Désactiver la synchronisation automatique Health Connect") }
        }
        }
        SectionHeader("Tes épisodes multi-sources")
        HealthArchiveNavigation(com.programmesport.HealthBrowseWindow(browseDay,browseDays,browseOffset,browseMinutes),archiveBounds,busy,limited) { window->
            action { browseDay=window.day;browseDays=window.days;browseOffset=window.offsetMinutes;browseMinutes=window.minutes;page=0;selectedEpisode=null;selectedSeed=null;refresh() }
        }
        fun displayedTime(value:String?)=value?.let { ZonedDateTime.parse(it).format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm",Locale.FRENCH)) } ?: "non chargée"
        Text("Période affichée : ${displayedTime(viewFrom)} → ${displayedTime(viewUntil)} · ${civil.zone.id}",style=MaterialTheme.typography.labelLarge,modifier=Modifier.testTag("hc-view-window"))
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "Tous","SPORT" to "Activités","SLEEP" to "Nuits").forEach { (id,label)->FilterChip(filter==id,onClick={filter=id;page=0},label={Text(label)}) }
        }
        val visible=episodes.filter { when(filter) { "SLEEP"->it.kind==HealthEpisodeKind.SLEEP;"SPORT"->it.seeds.any { r->r.raw.key.type in setOf("ExerciseType","ExerciseSessionRecord") };else->true } }
        if(viewFrom!=null && visible.isEmpty() && !busy && !limited)EmptyState(SportIcons.Archive,"Aucun épisode enregistré sur cette période", "Choisis une autre période.")
        visible.drop(page*20).take(20).forEach { e->ListRow("",e.title,
            "${e.start.atZone(civil.zone).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy · HH:mm",Locale.FRENCH))} · ${e.seeds.size} observation(s)",
            modifier=Modifier.testTag("hc-episode-${e.kind}"),icon=SportIcons.Archive,
            onClick={selectedEpisode=e.id;selectedSeed=e.seeds.firstOrNull()?.raw?.key?.let(HealthEpisodes::stableId)}) }
        if(!limited && viewFrom!=null && viewUntil!=null)HealthPeriodAnalysis(episodes,viewFrom!!,viewUntil!!)
        if(page>0)TextButton(onClick={page--}) { Text("Épisodes précédents") }
        if((page+1)*20<visible.size)TextButton(onClick={page++}) { Text("Épisodes suivants") }
        if(!browseOnly && data!=null)onBackup?.let { openBackup ->
            TextButton(enabled=!busy,onClick=openBackup) { Text("Sauvegarde et restauration") }
        }
        if(advanced)legacy?.let { TextButton(onClick=it) { Text("Ancien import simplifié vers le journal") } }
        Disclosure("Comment c’est calculé", "health-connect-data-calculation") {
            Text("Les données sont chiffrées sur cet appareil. La sauvegarde Santé est distincte du journal sportif. L’Assistant local peut expliquer les résumés utiles à tes questions. Les captures et les applications récentes masquent les données Santé.")
            Text("Les familles lues sont enregistrées séparément. La synchronisation reprend après une interruption. La lecture écran fermé demande une autorisation Android distincte et n’active pas la synchronisation automatique.")
            Text("Les périodes automatiques couvrent au plus 28 jours. Si la lecture en arrière-plan est autorisée, Android peut les enchaîner écran fermé. Sans autorisation d’historique, les périodes anciennes restent indisponibles. Les dates demandées ne garantissent pas que la source contient toutes les données.")
        }
    }
    episodes.firstOrNull { it.id==selectedEpisode || selectedSeed!=null && it.seeds.any { seed->HealthEpisodes.stableId(seed.raw.key)==selectedSeed } }?.takeIf { selectedEpisode!=null && selectedRevision==null && inspectedId==null && raw==null && history==null }?.let { episode->episodeState.SaveableStateProvider(selectedSeed ?: episode.id) {
        HealthEpisodeBrowser(requireNotNull(data),episode,{raw=null;selectedRevision=it},correct={ command->
            withContext(Dispatchers.IO) { requireNotNull(data).correct(command) };refresh()
        }) { selectedEpisode=null;selectedSeed=null }
    } }
    raw?.takeIf { history==null && (selectedRevision!=null || inspectedRecord>=0) }?.let { record->SamsungRecordDetail(record,revisions=if(selectedRevision==null)null else {{action { history=withContext(Dispatchers.IO) { requireNotNull(data).historyRevisions(record.key) } }}},dismiss={raw=null;selectedRevision=null;inspectedRecord=-1}) }
    history?.let { versions->FormDialog("Révisions source conservées",{history=null}) {
        Text("Les 100 révisions les plus récentes. Les valeurs divergentes restent conservées.")
        versions.forEachIndexed { i,v->OutlinedButton(onClick={if(selectedRevision!=v)raw=null;selectedRevision=v;history=null}) { Text("Version ${i+1}") } }
    } }
}

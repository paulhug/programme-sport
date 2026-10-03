package com.programmesport.adaptive

import android.view.WindowManager
import androidx.compose.foundation.layout.*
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.HealthDataService
import com.samsung.android.sdk.health.data.error.ResolvablePlatformException
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

/** Normal entry: episodes, durable all-page import, one confirmation. The SDK recipe stays separate.
 * Overrides are exclusively test seams; production always opens SQLCipher and the official SDK. */
@Composable fun SamsungHealthEntry(dataOverride: HealthDataStore? = null,
    transportOverride: SamsungReadTransport? = null, legacyOverride: ReviewedHealthPages? = null,
    importerOverride: ((HealthDataStore,SamsungReadTransport)->SamsungDataImport)? = null,
    dismiss: ()->Unit) {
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
    var message by remember { mutableStateOf("Ouverture de vos données locales…") }
    var resolution by remember { mutableStateOf<ResolvablePlatformException?>(null) }
    var viewFrom by remember { mutableStateOf<String?>(null) }
    var viewUntil by remember { mutableStateOf<String?>(null) }
    var episodes by remember { mutableStateOf<List<HealthEpisode>>(emptyList()) }
    var runs by remember { mutableStateOf<List<HealthImportRun>>(emptyList()) }
    var activeRun by remember { mutableStateOf<HealthImportRun?>(null) }
    var report by remember { mutableStateOf<HealthImportReport?>(null) }
    var limited by remember { mutableStateOf(false) }
    var autoEnabled by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var autoAttempt by remember { mutableIntStateOf(-1) }
    var from by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(27).toString()) }
    var until by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var families by rememberSaveable { mutableStateOf(listOf("RECORD:EXERCISE","RECORD:SLEEP","RECORD:HEART_RATE")) }
    var route by rememberSaveable { mutableStateOf(false) }
    var automatic by rememberSaveable { mutableStateOf(false) }
    var form by rememberSaveable { mutableStateOf(false) }
    var chooseFamilies by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf("ALL") }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val episodeState=rememberSaveableStateHolder()
    var selectedEpisode by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSeed by rememberSaveable { mutableStateOf<String?>(null) }
    var detailedEpisode by remember { mutableStateOf<HealthEpisode?>(null) }
    var selectedRevision by rememberSaveable { mutableStateOf<String?>(null) }
    var raw by remember { mutableStateOf<RawHealthRecord?>(null) }
    var history by remember { mutableStateOf<List<VersionedHealthRecord>?>(null) }
    var inspectedRun by remember { mutableStateOf<HealthImportRun?>(null) }
    // Only navigation references go into saved state, never source JSON/GPS/health values.
    var inspectedRunId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRecordIndex by rememberSaveable { mutableIntStateOf(-1) }
    var pendingPage by remember { mutableStateOf<ArchiveBatch?>(null) }
    var pendingIndex by rememberSaveable { mutableIntStateOf(0) }
    var diagnostic by rememberSaveable { mutableStateOf(false) }
    var healthConnect by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val busy=job!=null
    fun importer()=(importerOverride ?: { d,t -> SamsungDataImport(d,t) })(requireNotNull(data),transport.value)
    fun choice()=SamsungImportChoice(from,until,ZoneId.systemDefault().id,families,route,automatic)
    fun action(block: suspend ()->Unit) {
        if(job!=null)return
        val task=scope.launch(start=CoroutineStart.LAZY) {
            try { block() }
            catch(c: CancellationException) { message="Lecture en pause. Les pages et le point de reprise sont conservés chiffrés.";throw c }
            catch(t: Throwable) {
                if(com.programmesport.ScreenFailures.fatal(t))throw t
                resolution=(t as? ResolvablePlatformException)?.takeIf { it.hasResolution }
                message=when(t.message) {
                    "HEALTH_CONTEXT_POINT_LIMIT"->"Trop de mesures pour cette vue. Réduisez la période ; toutes les données source restent conservées."
                    "HEALTH_IMPORT_TASK_LIMIT","HEALTH_IMPORT_PAGE_LIMIT","HEALTH_IMPORT_STORAGE_LIMIT"->"Limite locale atteinte. Import en pause, sans troncature ; réduisez la période ou libérez de l’espace."
                    "SAMSUNG_PERMISSION_REQUIRED","SAMSUNG_PERMISSION_REVOKED"->"Autorisation absente ou retirée. Import en pause ; données déjà conservées inchangées."
                    else->samsungError(t)
                }
            } finally { job=null }
        }
        job=task;task.start()
    }
    suspend fun refresh() {
        val d=requireNotNull(data)
        val zone=ZoneId.systemDefault()
        val start=LocalDate.parse(from).atStartOfDay(zone).toInstant()
        val end=LocalDate.parse(until).atStartOfDay(zone).toInstant()
        require(start<end)
        episodes=HealthDataWorkspace.overview(d,start,end,zone).filter { it.start<end && it.end>start };viewFrom=from;viewUntil=until;limited=false
        runs=withContext(Dispatchers.IO) { d.runs() }
        autoEnabled=withContext(Dispatchers.IO) { d.setting("auto_choice")!=null }
        activeRun=withContext(Dispatchers.IO) { d.pendingRuns().firstOrNull { "families" in it.request } }
        report=activeRun?.takeIf { it.status==HealthImportStatus.REVIEW }?.let { withContext(Dispatchers.IO) { d.review(it.id) } }
    }
    suspend fun finish(run: HealthImportRun, automaticConfirmation: Boolean) {
        activeRun=run
        report=withContext(Dispatchers.IO) { requireNotNull(data).review(run.id) }
        message="${run.records} enregistrements · ${run.pages} pages lues automatiquement. Une confirmation pour l’ensemble."
        if(automaticConfirmation) {
            val receipt=importer().confirm(run.id)
            withContext(Dispatchers.IO) { requireNotNull(data).setting("auto_last",run.startedAt) }
            refresh();message="Synchronisation autorisée terminée : ${receipt.newRecords} nouveaux, ${receipt.updates} mises à jour, ${receipt.alreadyKnown} déjà connus, ${receipt.conflicts} conflits conservés."
        }
    }
    suspend fun collect(id: String, auto: Boolean = false) {
        val completed=importer().collect(id) { activeRun=it }
        finish(completed,auto)
    }
    suspend fun initialize() {
        localIssue=null
        try {
            data=withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
        } catch(c: CancellationException) { throw c }
        catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            localIssue="Stockage des imports indisponible (HEALTH_LOCAL_OPEN). Vos archives confirmées et le lecteur direct restent accessibles. Aucune donnée ni clé n’a été réinitialisée."
            message="Utilisez Importer / choisir la période pour ouvrir le lecteur direct."
            return
        }
        try {
            withContext(Dispatchers.IO) {
                if(dataOverride==null || legacyOverride!=null)SamsungLegacyDataBridge.importConfirmed(legacyOverride ?: SamsungArchiveFiles.open(context),requireNotNull(data))
            }
        } catch(c: CancellationException) { throw c }
        catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            localIssue="Copie des anciennes archives incomplète (HEALTH_LEGACY_COPY). Les originaux sont conservés et restent accessibles dans le lecteur direct."
        }
        refresh();initialized=true
        message="Vos données sont organisées par épisodes. Les sources originales restent disponibles dans chaque fiche."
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
        if(job!=null || diagnostic || healthConnect || !initialized || localIssue!=null || autoAttempt==resumeTick)return@LaunchedEffect
        autoAttempt=resumeTick
        action {
            val encoded=withContext(Dispatchers.IO) { d.setting("auto_choice") } ?: return@action
            if(withContext(Dispatchers.IO) { d.pendingRuns().any { "families" in it.request } })return@action
            val last=withContext(Dispatchers.IO) { d.setting("auto_last") }?.let(Instant::parse)
            if(last!=null && Duration.between(last,Instant.now())<Duration.ofMinutes(15))return@action
            val saved=SamsungImportChoice.decode(Json.parseToJsonElement(encoded).jsonObject)
            val today=LocalDate.now(ZoneId.of(saved.zone))
            val recent=saved.copy(from=today.minusDays(2).toString(),until=today.plusDays(1).toString())
            val run=importer().begin(recent,last);activeRun=run;collect(run.id,true)
        }
    }
    LaunchedEffect(selectedRevision,data) {
        selectedRevision?.let { id -> data?.let { d ->
            try { raw=withContext(Dispatchers.IO) { d.source(id)?.raw } }
            catch(c: CancellationException) { throw c }
            catch(t: Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;message="Source locale indisponible ; aucun remplacement supposé." }
        } }
    }
    LaunchedEffect(selectedEpisode,selectedSeed,episodes,data) {
        if(selectedEpisode==null) { detailedEpisode=null;return@LaunchedEffect }
        if(detailedEpisode?.let { it.id!=selectedEpisode && it.seeds.none { s->HealthEpisodes.stableId(s.raw.key)==selectedSeed } }==true)detailedEpisode=null
        val d=data ?: return@LaunchedEffect
        val e=episodes.firstOrNull { it.id==selectedEpisode || selectedSeed!=null && it.seeds.any { s->HealthEpisodes.stableId(s.raw.key)==selectedSeed } } ?: return@LaunchedEffect
        try { detailedEpisode=HealthDataWorkspace.detail(d,e,ZoneId.systemDefault()) }
        catch(c: CancellationException) { throw c }
        catch(t: Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;message="Détail trop volumineux ou indisponible ; choisissez une activité ou une nuit plus courte. Les sources restent archivées." }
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
        SamsungHealthDiagnosticEntry(legacyOverride) { diagnostic=false;action { initialize() } }
        return
    }
    if(healthConnect) {
        HealthConnectDataEntry(dataOverride=dataOverride) { healthConnect=false;action { refresh() } }
        return
    }
    Page("Samsung Health direct","Sommeil, activités et contexte · données locales") {
        Secondary("Retour") { job?.cancel();dismiss() }
        TextButton(enabled=!busy,onClick={healthConnect=true}) { Text("Ajouter les sources Health Connect") }
        Text(message,Modifier.testTag("samsung-data-status"))
        localIssue?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        Text("Chiffré sur cet appareil, sans envoi à l’Assistant. Les captures et l’aperçu des applications récentes sont protégés. La fiche reste ouverte lors d’un aller-retour dans Samsung Health.",style=MaterialTheme.typography.bodySmall)
        if(busy) { LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}) { Text("Mettre en pause") } }
        if(resolution!=null && activity!=null)Button(enabled=!busy,onClick={action { resolution?.resolve(activity);resolution=null }}) { Text("Ouvrir la résolution Samsung") }
        OutlinedButton(enabled=!busy,onClick={if(data==null)diagnostic=true else form=!form}) { Text(if(form)"Fermer les réglages d’import" else "Importer / choisir la période") }
        if(form && data!=null) {
            OutlinedTextField(from,{from=it},label={Text("Du (AAAA-MM-JJ)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(until,{until=it},label={Text("Jusqu’au (exclu, AAAA-MM-JJ)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
            Text("Heure locale ${ZoneId.systemDefault().id}. L’historique choisi est lu par fenêtres de 28 jours ; sa disponibilité dépend de Samsung.",style=MaterialTheme.typography.bodySmall)
            TextButton(enabled=!busy,onClick={action { page=0;refresh() }}) { Text("Afficher cette période locale") }
            TextButton(enabled=!busy,onClick={chooseFamilies=!chooseFamilies}) { Text("Mesures à autoriser · ${families.size} familles") }
            if(chooseFamilies) {
                (SamsungRecordType.entries.map { "RECORD:${it.name}" to (samsungLabels[it.name] ?: it.name) }+
                    SamsungAggregateKind.entries.map { "TOTAL:${it.name}" to "Total · ${it.name.replace('_',' ')}" }).forEach { (id,label) ->
                    Row(Modifier.fillMaxWidth()) {
                        Checkbox(id in families,{ checked -> families=if(checked)(families+id).distinct() else families-id;if("RECORD:EXERCISE" !in families)route=false },enabled=!busy)
                        Text(label,Modifier.weight(1f).padding(top=12.dp))
                    }
                }
            }
            if("RECORD:EXERCISE" in families)Row { Checkbox(route,{route=it},enabled=!busy);Text("Inclure la localisation GPS (autorisation distincte)",Modifier.weight(1f)) }
            Row { Checkbox(automatic,{automatic=it},enabled=!busy);Text("Après confirmation, autoriser la synchronisation automatique de cette sélection à l’ouverture de cet écran (au plus toutes les 15 min).",Modifier.weight(1f)) }
            Text("Les lectures intermédiaires sont conservées chiffrées pour reprendre. Elles restent séparées de vos données confirmées. Une seule confirmation à la fin ; la synchronisation automatique exige le choix explicite ci-dessus.",style=MaterialTheme.typography.bodySmall)
            Button(enabled=!busy && activity!=null,onClick={action {
                val requested=choice().permissions();val granted=sdk.value.requestPermissions(requested,requireNotNull(activity))
                message=if(granted.containsAll(requested))"Sélection autorisée. Vous pouvez lire la période." else "Autorisation partielle. Ajustez la sélection ou les permissions avant la lecture."
            }}) { Text("Autoriser la sélection") }
            Button(enabled=!busy && activeRun==null,onClick={action { val run=importer().begin(choice());activeRun=run;collect(run.id) }}) { Text("Lire toute la période") }
            if(activeRun!=null)Text("Terminez ou annulez l’import en cours avant une nouvelle lecture.")
        }
        if(autoEnabled) {
            Text("Synchronisation automatique autorisée à l’ouverture de cet écran. Aucun travail en arrière-plan lorsque l’application est fermée.")
            TextButton(enabled=!busy,onClick={action { withContext(Dispatchers.IO) { requireNotNull(data).setting("auto_choice",null) };autoEnabled=false;automatic=false }}) { Text("Désactiver la synchronisation automatique") }
        }
        activeRun?.let { run ->
            HorizontalDivider();Text("Import en cours",style=MaterialTheme.typography.titleLarge)
            Text("${run.records} enregistrements · ${run.pages} pages · ${run.errorCodes.size} erreur(s) consignées")
            run.errorCodes.distinct().forEach { Text("Code : $it",style=MaterialTheme.typography.bodySmall) }
            if(run.status!=HealthImportStatus.REVIEW)Button(enabled=!busy,onClick={action { collect(run.id) }}) { Text("Reprendre toutes les pages restantes") }
            report?.let { r ->
                Text("Bilan : ${r.newRecords} nouveaux · ${r.alreadyKnown} déjà connus · ${r.updates} mises à jour · ${r.conflicts} conflits · ${r.stale} versions anciennes · ${r.deletions} suppressions source établies.")
                Text("Les conflits et anciennes versions restent auditables. Une suppression source établie retire la mesure des vues courantes ; son historique est conservé.",style=MaterialTheme.typography.bodySmall)
                Button(enabled=!busy,onClick={action {
                    val saved=SamsungImportChoice.decode(run.request)
                    val receipt=importer().confirm(run.id)
                    withContext(Dispatchers.IO) { if(saved.automatic) { requireNotNull(data).setting("auto_choice",saved.json().toString());requireNotNull(data).setting("auto_last",run.startedAt) } }
                    refresh();form=false;message="Import conservé : ${receipt.newRecords} nouveaux enregistrements. Épisodes recalculés depuis les sources."
                }}) { Text("Importer et conserver") }
            }
            if(run.pages>0)TextButton(enabled=!busy,onClick={action { inspectedRunId=run.id;pendingIndex=0;pendingRecordIndex=-1 }}) { Text("Voir le détail de l’import") }
            TextButton(enabled=!busy,onClick={action { withContext(Dispatchers.IO) { requireNotNull(data).cancel(run.id,true) };report=null;pendingPage=null;inspectedRunId=null;pendingRecordIndex=-1;refresh();message="Import en attente annulé. Données confirmées conservées." }}) { Text("Annuler cet import en attente") }
        }
        if(data!=null) {
        HorizontalDivider();Text("Vos épisodes",style=MaterialTheme.typography.headlineSmall)
        Text("Période affichée : ${viewFrom ?: "non chargée"} → ${viewUntil ?: "non chargée"} · heure locale ${ZoneId.systemDefault().id}")
        if(limited)Text("Plus de 10 000 records dans cette fenêtre : réduisez la période pour contextualiser sans inventer un contexte à partir d’un extrait.",color=MaterialTheme.colorScheme.error)
        listOf("ALL" to "Tous les épisodes","SLEEP" to "Sommeil","SPORT" to "Activités sportives","OTHER" to "Quotidien / non attribué").forEach { (id,label) ->
            TextButton(onClick={filter=id;page=0}) { Text(if(filter==id)"• $label" else label) }
        }
        val visible=episodes.filter { when(filter) { "SLEEP"->it.kind==HealthEpisodeKind.SLEEP;"SPORT"->it.kind in setOf(HealthEpisodeKind.RUN,HealthEpisodeKind.TRAIL,HealthEpisodeKind.BIKE,HealthEpisodeKind.WALK,HealthEpisodeKind.TRAINING,HealthEpisodeKind.SPORT);"OTHER"->it.kind in setOf(HealthEpisodeKind.DAILY_ACTIVITY,HealthEpisodeKind.REST,HealthEpisodeKind.UNASSIGNED);else->true } }
        Text("${visible.size} épisodes · sources conservées séparément")
        if(viewFrom!=null && visible.isEmpty() && !limited)Text("Aucun épisode dans cette période. Choisissez une autre période ou importez vos données Samsung.")
        visible.drop(page*20).take(20).forEach { episode ->
            OutlinedButton(onClick={selectedEpisode=episode.id;selectedSeed=episode.seeds.firstOrNull()?.raw?.key?.let(HealthEpisodes::stableId)},modifier=Modifier.fillMaxWidth().testTag("samsung-episode-${episode.kind}")) {
                Column(Modifier.fillMaxWidth()) { Text(episode.title);Text(TrustedHealthDisplay.localTime(episode.start.toString(),ZoneId.systemDefault()),style=MaterialTheme.typography.bodySmall);Text(confidenceLabel(episode.confidence),style=MaterialTheme.typography.bodySmall) }
            }
        }
        if(page>0)TextButton(onClick={page--}) { Text("Épisodes précédents") }
        if((page+1)*20<visible.size)TextButton(onClick={page++}) { Text("Épisodes suivants") }
        if(viewFrom!=null && viewUntil!=null)HealthPeriodAnalysis(episodes,viewFrom!!,viewUntil!!)
        if(runs.any { it.status==HealthImportStatus.CONFIRMED }) {
            Text("Derniers imports confirmés",style=MaterialTheme.typography.titleMedium)
            runs.filter { it.status==HealthImportStatus.CONFIRMED }.take(5).forEach { Text("${it.records} records · ${it.pages} pages · ${TrustedHealthDisplay.localTime(it.startedAt,ZoneId.systemDefault())}",style=MaterialTheme.typography.bodySmall)
                TextButton(enabled=!busy,onClick={ action { inspectedRunId=it.id;pendingIndex=0;pendingRecordIndex=-1 } }) { Text("Sources de cet import · ${it.records} records") }
            }
        }
        }
        TextButton(enabled=!busy,onClick={diagnostic=true}) { Text("Mode recette / diagnostic") }
        TextButton(enabled=!busy && data!=null,onClick={deleting=true}) { Text("Effacer toutes les archives santé locales") }
    }
    detailedEpisode?.takeIf { selectedEpisode!=null && selectedRevision==null && inspectedRunId==null && raw==null && history==null }?.let { episode ->
        episodeState.SaveableStateProvider(selectedSeed ?: episode.id) {
            SamsungEpisodeDetail(episode,{selectedRevision=it;history=null}) { selectedEpisode=null;selectedSeed=null }
        }
    }
    pendingPage?.takeIf { inspectedRunId!=null && pendingRecordIndex<0 && raw==null && history==null }?.let { batch -> FormDialog("Détail de l’import",{inspectedRunId=null;pendingPage=null;raw=null;pendingRecordIndex=-1}) {
        Text("Page technique ${pendingIndex+1} / ${inspectedRun?.pages ?: 0}. ${if(inspectedRun?.status==HealthImportStatus.CONFIRMED)"Sources confirmées conservées pour audit." else "Données en attente de confirmation."}")
        SamsungRecordList(batch.upserts) { selectedRevision=null;pendingRecordIndex=batch.upserts.indexOf(it);raw=it }
        if(pendingIndex>0)TextButton(onClick={action { pendingIndex--;pendingRecordIndex=-1 }}) { Text("Page source précédente") }
        if(pendingIndex+1<(inspectedRun?.pages ?: 0))TextButton(onClick={action { pendingIndex++;pendingRecordIndex=-1 }}) { Text("Page source suivante") }
    } }
    raw?.takeIf { history==null && (selectedRevision!=null || pendingRecordIndex>=0) }?.let { record -> SamsungRecordDetail(record,revisions=if(selectedRevision==null)null else { { action {
        history=withContext(Dispatchers.IO) { requireNotNull(data).history(record.key) }
    } } },dismiss={raw=null;selectedRevision=null;pendingRecordIndex=-1}) }
    history?.let { versions -> FormDialog("Révisions source conservées",{history=null}) {
        Text("Les 100 révisions les plus récentes de cet identifiant fournisseur. Les versions divergentes ne remplacent jamais silencieusement la référence.")
        versions.forEachIndexed { i,version -> OutlinedButton(onClick={selectedRevision=version.revision;history=null}) {
            Text("Révision ${i+1} · import ${TrustedHealthDisplay.localTime(version.raw.importedAt,ZoneId.systemDefault())}")
        } }
    } }
    if(deleting)FormDialog("Effacer les archives santé locales ?",{deleting=false}) {
        Text("Efface les imports Samsung et Health Connect de cette archive, les anciennes archives de recette, les réglages automatiques et leurs clés locales. Les applications source et le journal sportif restent inchangés. Cette suppression locale est irréversible.")
        Button(enabled=!busy,onClick={action { withContext(Dispatchers.IO) { if(dataOverride!=null)dataOverride.clear(true) else SamsungArchiveFiles.purge(context) };deleting=false;dismiss() }}) { Text("Confirmer l’effacement local") }
    }
}

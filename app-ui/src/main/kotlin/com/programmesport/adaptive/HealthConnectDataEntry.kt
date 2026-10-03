package com.programmesport.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

internal fun Context.healthActivity(): Activity?=when(this) { is Activity->this;is ContextWrapper->baseContext.healthActivity();else->null }
internal fun hcLabel(type: String)=mapOf(
    "ExerciseSessionRecord" to "Activités sportives","DistanceRecord" to "Distance","HeartRateRecord" to "Fréquence cardiaque",
    "SleepSessionRecord" to "Sommeil et stades","StepsRecord" to "Pas","StepsCadenceRecord" to "Cadence des pas",
    "CyclingPedalingCadenceRecord" to "Cadence de pédalage","SpeedRecord" to "Vitesse","PowerRecord" to "Puissance",
    "ElevationGainedRecord" to "Dénivelé positif","FloorsClimbedRecord" to "Étages","WeightRecord" to "Poids",
    "BodyFatRecord" to "Masse grasse (%)","LeanBodyMassRecord" to "Masse maigre","BodyWaterMassRecord" to "Eau corporelle",
    "BoneMassRecord" to "Masse osseuse","HeightRecord" to "Taille","HeartRateVariabilityRmssdRecord" to "HRV RMSSD",
    "RestingHeartRateRecord" to "Fréquence cardiaque au repos","OxygenSaturationRecord" to "SpO₂",
    "SkinTemperatureRecord" to "Température cutanée","BodyTemperatureRecord" to "Température corporelle",
    "BasalBodyTemperatureRecord" to "Température basale","BloodPressureRecord" to "Tension","BloodGlucoseRecord" to "Glycémie",
    "RespiratoryRateRecord" to "Respiration","Vo2MaxRecord" to "VO₂ max","HydrationRecord" to "Hydratation",
    "NutritionRecord" to "Nutrition","ActiveCaloriesBurnedRecord" to "Calories actives","TotalCaloriesBurnedRecord" to "Calories totales",
    "BasalMetabolicRateRecord" to "Métabolisme basal","WheelchairPushesRecord" to "Poussées de fauteuil",
    "MindfulnessSessionRecord" to "Pleine conscience","MenstruationPeriodRecord" to "Période menstruelle",
    "MenstruationFlowRecord" to "Flux menstruel","IntermenstrualBleedingRecord" to "Saignement intermenstruel",
    "CervicalMucusRecord" to "Glaire cervicale","OvulationTestRecord" to "Test d’ovulation","SexualActivityRecord" to "Activité sexuelle"
)[type] ?: type

/** Same opaque route host and private store as Samsung. Only opaque references/filters are saved. */
@Composable fun HealthConnectDataEntry(dataOverride: HealthDataStore?=null,
    transportOverride: HealthConnectArchiveTransport?=null,legacy: (() -> Unit)?=null,dismiss: ()->Unit) {
    val context=LocalContext.current;val activity=context.healthActivity();val scope=rememberCoroutineScope()
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val client=remember { lazy { HealthConnectClient.getOrCreate(context.applicationContext) } }
    val transport=remember { lazy { transportOverride ?: AndroidHealthConnectArchiveTransport(client.value) } }
    var data by remember { mutableStateOf<HealthDataStore?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf("Ouverture des données locales…") }
    var tick by remember { mutableIntStateOf(0) };var tried by remember { mutableIntStateOf(-1) }
    var autoAttempt by remember { mutableIntStateOf(-1) }
    var from by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(29).toString()) }
    var until by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var types by rememberSaveable { mutableStateOf(listOf("ExerciseSessionRecord","DistanceRecord","HeartRateRecord","SleepSessionRecord")) }
    var automatic by rememberSaveable { mutableStateOf(false) };var historyPermission by rememberSaveable { mutableStateOf(false) }
    var choicesOpen by rememberSaveable { mutableStateOf(false) };var form by rememberSaveable { mutableStateOf(true) }
    var selectedEpisode by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSeed by rememberSaveable { mutableStateOf<String?>(null) }
    var detailedEpisode by remember { mutableStateOf<HealthEpisode?>(null) }
    var selectedRevision by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf("ALL") }
    var episodes by remember { mutableStateOf<List<HealthEpisode>>(emptyList()) }
    var raw by remember { mutableStateOf<RawHealthRecord?>(null) }
    var run by remember { mutableStateOf<HealthImportRun?>(null) }
    var report by remember { mutableStateOf<HealthImportReport?>(null) }
    var autoEnabled by remember { mutableStateOf(false) }
    val busy=job!=null
    fun importer()=HealthConnectDataImport(requireNotNull(data),transport.value)
    fun choice()=HealthConnectImportChoice(from,until,ZoneId.systemDefault().id,types,automatic)
    suspend fun refresh() {
        val d=requireNotNull(data);val (a,b)=choice().bounds()
        val result=HealthDataWorkspace.overview(d,a,b,ZoneId.systemDefault())
        episodes=result;run=withContext(Dispatchers.IO) { d.pendingRuns().firstOrNull { "hcChoice" in it.request } }
        report=run?.takeIf { it.status==HealthImportStatus.REVIEW }?.let { withContext(Dispatchers.IO) { d.review(it.id) } }
        autoEnabled=withContext(Dispatchers.IO) { d.setting("hc_auto_choice")!=null }
    }
    fun action(block: suspend ()->Unit) {
        if(job!=null)return
        val task=scope.launch(start=CoroutineStart.LAZY) {
            try { block() }
            catch(c: CancellationException) { status="Lecture en pause ; reprise chiffrée conservée.";throw c }
            catch(t: Throwable) {
                if(com.programmesport.ScreenFailures.fatal(t))throw t
                status=when(t.message) {
                    "HEALTH_PERMISSION_REQUIRED","HEALTH_PERMISSION_REVOKED"->"Autorisation absente, retirée ou famille non disponible. Ajustez la sélection ; les données existantes restent conservées."
                    "HEALTH_HISTORY_PERMISSION_REQUIRED"->"Pour cette période ancienne, activez l’autorisation d’historique étendu. La date du premier accord n’étant pas exposée, l’application n’annonce pas une lecture ancienne complète sans cette permission."
                    "HEALTH_CHANGE_TOKEN_EXPIRED"->"Le suivi des changements a expiré. Annulez l’import en attente puis choisissez Relire après expiration. Aucune absence ne sera interprétée comme une suppression."
                    "HEALTH_VIEW_LIMIT","HEALTH_VIEW_BYTE_LIMIT","HEALTH_CONTEXT_POINT_LIMIT","HEALTH_IDENTITY_COMPARISON_LIMIT"->"Vue trop volumineuse : réduisez la période. Aucune donnée n’est tronquée ni supprimée."
                    "HEALTH_CHANGE_CHECKPOINT_CONFLICT"->"Le suivi a changé depuis cette lecture. Données conservées ; annulez cet import en attente et relisez la période."
                    else->"Lecture ou stockage indisponible. Données conservées, aucune réinitialisation. Vérifiez les dates et les autorisations Health Connect."
                }
            } finally { job=null }
        };job=task;task.start()
    }
    suspend fun collect(id: String,auto: Boolean=false) {
        run=importer().collect(id) { run=it }
        report=withContext(Dispatchers.IO) { requireNotNull(data).review(id) }
        if(auto) {
            val saved=importer().confirm(id)
            withContext(Dispatchers.IO) { requireNotNull(data).setting("hc_auto_last",requireNotNull(run).startedAt) }
            refresh();status="Synchronisation autorisée : ${saved.newRecords} nouveaux, ${saved.updates} mises à jour, ${saved.alreadyKnown} déjà connus."
        } else status="Toutes les pages ont été lues. Vérifiez le bilan puis confirmez une seule fois."
    }
    val permissions=rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted->
        status="${granted.size} autorisation(s) accordée(s). La lecture vérifiera chaque famille sélectionnée."
    }
    DisposableEffect(lifecycle,activity) {
        val secured=(activity?.window?.attributes?.flags ?: 0).and(WindowManager.LayoutParams.FLAG_SECURE)!=0
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val observer=LifecycleEventObserver { _,event->if(event==Lifecycle.Event.ON_STOP)job?.cancel();if(event==Lifecycle.Event.ON_RESUME)tick++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer);job?.cancel();if(!secured)activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    LaunchedEffect(tick,busy) {
        if(data==null && !busy && tried!=tick && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            tried=tick;action { data=withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) };refresh();status="Samsung et Health Connect partagent les mêmes épisodes, avec toutes les sources conservées." }
        }
    }
    LaunchedEffect(data,tick,busy) {
        val d=data ?: return@LaunchedEffect
        if(busy || autoAttempt==tick)return@LaunchedEffect
        val encoded=withContext(Dispatchers.IO) { d.setting("hc_auto_choice") } ?: return@LaunchedEffect
        if(withContext(Dispatchers.IO) { d.pendingRuns().any { "hcChoice" in it.request } })return@LaunchedEffect
        val last=withContext(Dispatchers.IO) { d.setting("hc_auto_last") }?.let(Instant::parse)
        if(last!=null && Duration.between(last,Instant.now())<Duration.ofMinutes(15))return@LaunchedEffect
        autoAttempt=tick
        action {
            val saved=Json.decodeFromString(HealthConnectImportChoice.serializer(),encoded)
            val today=LocalDate.now(ZoneId.of(saved.zone))
            val recent=saved.copy(from=today.minusDays(2).toString(),until=today.plusDays(1).toString(),changesFrom=saved.from)
            val started=importer().begin(recent);run=started;collect(started.id,true)
        }
    }
    LaunchedEffect(selectedRevision,data) {
        val d=data ?: return@LaunchedEffect
        val id=selectedRevision ?: return@LaunchedEffect
        try { raw=withContext(Dispatchers.IO) { d.source(id)?.raw } }
        catch(c: CancellationException) { throw c }
        catch(t: Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;status="Source locale indisponible, sans remplacement supposé." }
    }
    LaunchedEffect(selectedEpisode,selectedSeed,episodes,data) {
        if(selectedEpisode==null) { detailedEpisode=null;return@LaunchedEffect }
        if(detailedEpisode?.let { it.id!=selectedEpisode && it.seeds.none { s->HealthEpisodes.stableId(s.raw.key)==selectedSeed } }==true)detailedEpisode=null
        val d=data ?: return@LaunchedEffect
        val e=episodes.firstOrNull { it.id==selectedEpisode || selectedSeed!=null && it.seeds.any { s->HealthEpisodes.stableId(s.raw.key)==selectedSeed } } ?: return@LaunchedEffect
        try { detailedEpisode=HealthDataWorkspace.detail(d,e,ZoneId.systemDefault()) }
        catch(c: CancellationException) { throw c }
        catch(t: Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;status="Détail trop volumineux ou indisponible ; choisissez une activité ou une nuit. Les sources sont conservées." }
    }
    Page("Health Connect · données complètes","Activités, nuits et sources complémentaires") {
        Secondary("Retour",dismiss)
        Text(status,Modifier.testTag("hc-data-status"))
        Text("Stockage chiffré sur cet appareil, exclu des sauvegardes générales. Aucun envoi à l’Assistant. Captures et aperçu des applications récentes protégés.",style=MaterialTheme.typography.bodySmall)
        if(busy) { LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}) { Text("Mettre en pause") } }
        OutlinedButton(enabled=!busy,onClick={form=!form}) { Text(if(form)"Masquer les réglages d’import" else "Importer / choisir la période") }
        if(form) {
            OutlinedTextField(from,{from=it},label={Text("Du (AAAA-MM-JJ)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(until,{until=it},label={Text("Jusqu’au (exclu, AAAA-MM-JJ)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
            Text("Heure locale ${ZoneId.systemDefault().id}. Fenêtres automatiques de 28 jours ; historique réel limité par les permissions et les sources.")
            TextButton(enabled=!busy && data!=null,onClick={action { page=0;refresh() }}) { Text("Afficher cette période locale") }
            TextButton(onClick={choicesOpen=!choicesOpen}) { Text("Choisir les mesures · ${types.size} familles") }
            if(choicesOpen)AndroidHealthConnectArchiveTransport.types.keys.sortedBy(::hcLabel).forEach { type->
                Row(Modifier.fillMaxWidth()) { Checkbox(type in types,{ checked->types=if(checked)(types+type).distinct() else types-type },enabled=!busy);Text(hcLabel(type),Modifier.weight(1f).padding(top=12.dp)) }
            }
            Row { Checkbox(historyPermission,{historyPermission=it},enabled=!busy);Text("Demander l’historique au-delà de 30 jours (autorisation distincte, si disponible)",Modifier.weight(1f)) }
            Row { Checkbox(automatic,{automatic=it},enabled=!busy);Text("Après confirmation, synchroniser cette sélection à l’ouverture de cet écran, au plus toutes les 15 min",Modifier.weight(1f)) }
            Button(enabled=!busy && types.isNotEmpty(),onClick={action {
                val required=types.map(AndroidHealthConnectArchiveTransport::permission).toMutableSet()
                if(historyPermission) {
                    check(client.value.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY)==HealthConnectFeatures.FEATURE_STATUS_AVAILABLE) { "HEALTH_PERMISSION_REQUIRED" }
                    required.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                };permissions.launch(required)
            }}) { Text("Autoriser la sélection Health Connect") }
            Button(enabled=!busy && data!=null && run==null && types.isNotEmpty(),onClick={action { val started=importer().begin(choice());run=started;collect(started.id) }}) { Text("Lire toute la période") }
            if(run!=null)Text("Un import est en attente : reprenez-le ou annulez-le avant une nouvelle lecture.")
            TextButton(enabled=!busy && data!=null && run==null && types.isNotEmpty(),onClick={action { val started=importer().begin(choice(),true);run=started;collect(started.id) }}) { Text("Relire après expiration du suivi") }
            Text("Cette relecture réserve un suivi neuf, conserve les anciennes données et signale une lacune possible dans les suppressions passées. Elle ne réinitialise pas la base.",style=MaterialTheme.typography.bodySmall)
        }
        if(autoEnabled)TextButton(enabled=!busy,onClick={action { withContext(Dispatchers.IO) { requireNotNull(data).setting("hc_auto_choice",null) };automatic=false;autoEnabled=false }}) { Text("Désactiver la synchronisation automatique Health Connect") }
        run?.let { pending->
            Text("Import : ${pending.records} enregistrements · ${pending.pages} pages traitées automatiquement")
            if(pending.status!=HealthImportStatus.REVIEW)Button(enabled=!busy,onClick={action { collect(pending.id) }}) { Text("Reprendre l’import Health Connect") }
            report?.let { summary->
                Text("${summary.newRecords} nouveaux · ${summary.alreadyKnown} déjà connus · ${summary.updates} mises à jour · ${summary.conflicts} conflits · ${summary.deletions} suppressions source")
                Button(enabled=!busy,onClick={action {
                    val saved=HealthConnectImportChoice.decode(pending.request);importer().confirm(pending.id)
                    if(saved.automatic)withContext(Dispatchers.IO) { requireNotNull(data).setting("hc_auto_choice",saved.json().toString());requireNotNull(data).setting("hc_auto_last",pending.startedAt) }
                    refresh();form=false;status="Import conservé. Sources et événements recalculés localement."
                }}) { Text("Importer et conserver Health Connect") }
            }
            TextButton(enabled=!busy,onClick={action { withContext(Dispatchers.IO) { requireNotNull(data).cancel(pending.id,true) };refresh();status="Import en attente annulé ; archives confirmées conservées." }}) { Text("Annuler cet import en attente") }
        }
        HorizontalDivider();Text("Vos épisodes multi-sources",style=MaterialTheme.typography.headlineSmall)
        listOf("ALL" to "Tous","SPORT" to "Activités","SLEEP" to "Nuits").forEach { (id,label)->TextButton(onClick={filter=id;page=0}) { Text(if(filter==id)"• $label" else label) } }
        val visible=episodes.filter { when(filter) { "SLEEP"->it.kind==HealthEpisodeKind.SLEEP;"SPORT"->it.seeds.any { r->r.raw.key.type in setOf("ExerciseType","ExerciseSessionRecord") };else->true } }
        if(visible.isEmpty() && !busy)Text("Aucun épisode reçu dans cette période. Cela ne signifie pas absence d’activité.")
        visible.drop(page*20).take(20).forEach { e->OutlinedButton(onClick={selectedEpisode=e.id;selectedSeed=e.seeds.firstOrNull()?.raw?.key?.let(HealthEpisodes::stableId)},modifier=Modifier.fillMaxWidth()) { Text("${e.title} · ${e.start.atZone(ZoneId.systemDefault()).toLocalDate()} · ${e.seeds.size} observation(s)") } }
        if(page>0)TextButton(onClick={page--}) { Text("Épisodes précédents") }
        if((page+1)*20<visible.size)TextButton(onClick={page++}) { Text("Épisodes suivants") }
        legacy?.let { TextButton(onClick=it) { Text("Ancien import simplifié vers le journal") } }
    }
    detailedEpisode?.takeIf { raw==null }?.let { episode->SamsungEpisodeDetail(episode,{selectedRevision=it}) { selectedEpisode=null;selectedSeed=null } }
    raw?.let { SamsungRecordDetail(it,dismiss={raw=null;selectedRevision=null}) }
}

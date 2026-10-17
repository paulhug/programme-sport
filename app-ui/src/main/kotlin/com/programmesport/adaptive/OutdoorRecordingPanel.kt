package com.programmesport.adaptive

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.*

/** Existing Material components only. Commands and state are candidates for Claude's Experience review. */
@Composable
internal fun OutdoorRecordingPanel(runtime:OutdoorRecordingRuntime,route:RunningRoute?,onPrivateLocation:()->Unit, onOpenActivity:(Activity)->Unit = {}) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val repository=(context.applicationContext as SportApplication).repo
    var journalReview by remember {mutableStateOf<OutdoorJournalReview?>(null)}
    var journalBusy by remember {mutableStateOf(false)}
    val view by runtime.state.collectAsStateWithLifecycle()
    val history by runtime.history.collectAsStateWithLifecycle()
    val association=remember(repository,view.metadata?.id) {view.metadata?.id?.let {repository.outdoorAssociation(it)}
        ?: kotlinx.coroutines.flow.flowOf(null)}
    val journalReceipt by association.collectAsStateWithLifecycle(initialValue=null)
    val clockElapsed by produceState<Long?>(null,view.metadata?.id,view.phase) {
        do {value=runtime.elapsedNow();if(view.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED)) break;delay(1000)} while(isActive)
    }
    var dialog by rememberSaveable {mutableStateOf<String?>(null)}
    var prepared by rememberSaveable {mutableStateOf(true)}
    var kind by rememberSaveable {mutableStateOf(OutdoorKind.WALK.name)}
    var hint by remember {mutableStateOf<String?>(null)}
    var pending by remember {mutableStateOf(false)}
    var historyLimit by remember {mutableIntStateOf(5)}
    fun command(action:String) {
        try {
            val selected=route.takeIf {prepared}
            val activityKind=if(selected!=null) when(selected.travel) {TravelMode.BIKE->OutdoorKind.BIKE;TravelMode.WALK->OutdoorKind.HIKE;else->OutdoorKind.RUN} else OutdoorKind.valueOf(kind)
            OutdoorRecordingService.command(context,action,activityKind,selected?.name ?: "Sortie libre",selected?.distanceM,selected?.id)
            pending=true;hint=null
        } catch(_:RuntimeException) {pending=false;hint="Android a refusé le démarrage. Gardez l’application visible et vérifiez la localisation."}
    }
    var permissionAction by remember {mutableStateOf<String?>(null)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val action=permissionAction;permissionAction=null
        if(action!=null && OutdoorRecordingService.permitted(context)) command(action)
        else {pending=false;hint="Localisation refusée : aucun enregistrement n’a démarré."}
    }
    fun authorize(action:String) {
        onPrivateLocation()
        val wanted=buildList {
            if(!OutdoorRecordingService.permitted(context)) {add(Manifest.permission.ACCESS_FINE_LOCATION);add(Manifest.permission.ACCESS_COARSE_LOCATION)}
            if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if(wanted.isEmpty()) command(action)
        else {permissionAction=action;permission.launch(wanted.toTypedArray())}
    }
    val protected=rememberProtectedAction {hint=it}
    var exportId by remember {mutableStateOf<String?>(null)}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")) {uri ->
        val id=exportId;exportId=null
        if(uri!=null && id!=null) protected.request("Exporter la trace GPS réellement enregistrée") {
            scope.launch {
                runCatching {val xml=runtime.export(id);withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use {it.write(xml.toByteArray(Charsets.UTF_8))}
                }}.onSuccess {hint="Trace enregistrée exportée, ruptures conservées."}.onFailure {hint="Export non effectué."}
            }
        }
    }
    var backupId by remember {mutableStateOf<String?>(null)}
    var backupMode by remember {mutableStateOf<String?>(null)}
    var portable by remember {mutableStateOf<ByteArray?>(null)}
    var backupBusy by remember {mutableStateOf(false)}
    DisposableEffect(runtime) {onDispose {portable?.fill(0)}}
    val backupFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {uri ->
        val encrypted=portable;portable=null
        if(uri==null || encrypted==null) {encrypted?.fill(0);if(uri!=null)hint="Sauvegarde non écrite ; recommencez depuis la trace."}
        else protected.request("Écrire la sauvegarde chiffrée de cette trace GPS") {
            scope.launch(start=CoroutineStart.UNDISPATCHED) {
                backupBusy=true
                try {
                    withContext(Dispatchers.IO) {requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use {it.write(encrypted)}}
                    hint="Cette trace seule a été sauvegardée, chiffrée avec votre mot de passe. Le journal sportif se sauvegarde séparément."
                } catch(_:Exception) {hint="Écriture non confirmée : ne considérez pas le fichier comme une sauvegarde complète."}
                finally {encrypted.fill(0);backupBusy=false}
            }
        }
    }
    val restoreFile=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri!=null) protected.request("Ouvrir une sauvegarde chiffrée de trace Outdoor") {
            scope.launch {
                backupBusy=true
                runCatching {withContext(Dispatchers.IO) {requireNotNull(context.contentResolver.openInputStream(uri)).use {
                    InputLimits.read(it,com.programmesport.outing.OutdoorTraceBackup.MAX_FILE_BYTES) {ensureActive()}
                }}}.onSuccess {portable=it;backupMode="restore"}.onFailure {hint="Lecture refusée ou trop volumineuse ; aucune trace modifiée."}
                backupBusy=false
            }
        }
    }
    LaunchedEffect(runtime) {runCatching {runtime.refresh()}.onFailure {hint="Journal illisible : aucune donnée remplacée ou effacée."}}
    LaunchedEffect(view.metadata?.id,view.phase) {journalReview=null}
    LaunchedEffect(view.phase,view.message) {pending=false}
    LaunchedEffect(pending) {if(pending) {delay(10000);pending=false;hint="Commande non confirmée ; vérifiez l’état du service avant de réessayer."}}
    Card(Modifier.fillMaxWidth().testTag("outdoor-recording-panel")) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Enregistrement de la sortie",style=MaterialTheme.typography.titleMedium)
            Text("Trace mesurée indépendante du parcours prévu. Stockage privé chiffré sur cet appareil.",style=MaterialTheme.typography.bodySmall)
            val active=view.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)
            if(!active) {
                if(route!=null) Row {FilterChip(prepared,{prepared=true},label={Text("Sortie préparée")});FilterChip(!prepared,{prepared=false},label={Text("Activité libre")})}
                if(route==null || !prepared) FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    mapOf("WALK" to "Marche","HIKE" to "Randonnée","RUN" to "Course","TRAIL" to "Trail","BIKE" to "Vélo","MTB" to "VTT","LONG_DISTANCE" to "Vélo longue distance").forEach {(id,label)->
                        FilterChip(kind==id,{kind=id},label={Text(label)},modifier=Modifier.testTag("recording-kind-$id"))
                    }
                }
                Button({dialog="start"},enabled=!pending,modifier=Modifier.testTag("recording-start")) {Text("Enregistrer cette sortie")}
            }
            if(view.metadata!=null) {
                Text(view.metadata!!.title)
                Text(when(view.phase) {OutdoorRecordingPhase.RECORDING->"Enregistrement en cours";OutdoorRecordingPhase.PAUSED->"En pause — aucun mètre ajouté";OutdoorRecordingPhase.INTERRUPTED->"Sortie interrompue — reprise volontaire nécessaire";OutdoorRecordingPhase.FINISHED->"Activité terminée";else->"Aucun enregistrement"},Modifier.testTag("recording-phase"))
                val report=view.report
                Text(if(view.samples<2 || report?.movingMs==0L) "Distance mesurée : données insuffisantes" else "Distance mesurée : ${"%.2f".format(java.util.Locale.FRANCE,report!!.distanceM/1000)} km",Modifier.testTag("recording-distance"))
                Text(if(view.samples<2 || report==null || report.movingMs==0L) "Temps entre mesures de déplacement : indisponible" else "Temps entre mesures de déplacement : ${com.programmesport.HumanDuration.seconds(report.movingMs/1000)}")
                if(view.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED)) clockElapsed?.let {
                    Text("Depuis le départ : ${com.programmesport.HumanDuration.seconds(it/1000)}, pauses incluses")
                }
                report?.elapsedMs?.let {Text("Du départ à la fin : ${com.programmesport.HumanDuration.seconds(it/1000)}, pauses et interruptions incluses")}
                view.metadata!!.plannedM?.let {Text("Parcours prévu : ${"%.2f".format(java.util.Locale.FRANCE,it/1000)} km — ne constitue pas une mesure")}
                if(view.incomplete) Text("Trace incomplète : les périodes sans échantillons ne sont pas reconstruites.")
                if(view.rejected>0) Text("${view.rejected} échantillons exclus du calcul")
                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    if(view.phase==OutdoorRecordingPhase.RECORDING) OutlinedButton({command(OutdoorRecordingService.PAUSE)},enabled=!pending,modifier=Modifier.testTag("recording-pause")) {Text("Pause")}
                    if(view.phase in setOf(OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) Button({dialog="resume"},enabled=!pending,modifier=Modifier.testTag("recording-resume")) {Text("Reprendre")}
                    if(active) OutlinedButton({dialog="stop"},enabled=!pending,modifier=Modifier.testTag("recording-stop")) {Text("Terminer")}
                    if(view.phase==OutdoorRecordingPhase.FINISHED) {
                        OutlinedButton({exportId=view.metadata!!.id;export.launch("programme-sport-trace-enregistree.gpx")},modifier=Modifier.testTag("recording-export")) {Text("Exporter la trace GPX")}
                        val receipt=journalReceipt
                        if(receipt==null) OutlinedButton({
                            journalBusy=true
                            scope.launch {runCatching {repository.reviewOutdoor(runtime.publication(view.metadata!!.id))}
                                .onSuccess {journalReview=it}.onFailure {hint="Lecture du journal impossible ; rien n’a été ajouté."}
                                journalBusy=false}
                        },enabled=!journalBusy,modifier=Modifier.testTag("recording-journal-add")) {Text("Ajouter au journal sportif")}
                        else if(receipt.removed) Text("Activité retirée du journal sportif. La trace est conservée.")
                        else TextButton({onOpenActivity(receipt.activity!!)},Modifier.testTag("recording-journal-open")) {Text("Voir l’activité du journal")}
                        OutlinedButton({backupId=view.metadata!!.id;dialog="backup"},enabled=!backupBusy,modifier=Modifier.testTag("recording-trace-backup")) {Text("Sauvegarder cette trace chiffrée")}
                        TextButton({dialog="delete"}) {Text("Supprimer uniquement la trace GPS")}
                    }
                }
            }
            if(!active) TextButton({restoreFile.launch(arrayOf("application/octet-stream","*/*"))},enabled=!backupBusy,modifier=Modifier.testTag("recording-trace-restore")) {Text("Restaurer une trace chiffrée")}
            Text("La sauvegarde du journal sportif ne contient pas les points des traces Outdoor enregistrées. Les traces se sauvegardent une par une, volontairement.",style=MaterialTheme.typography.bodySmall)
            (hint ?: view.message)?.let {Text(it,Modifier.testTag("recording-message"))}
            if(!active && history.isNotEmpty()) {
                Text("Activités enregistrées",style=MaterialTheme.typography.titleSmall)
                history.take(historyLimit).forEach {meta->TextButton({scope.launch {runCatching {runtime.inspect(meta.id)}.onFailure {hint="Lecture impossible ; journal conservé."}}}) {Text(meta.title+" · "+java.time.Instant.ofEpochMilli(meta.consentedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate())}}
                if(history.size>historyLimit) TextButton({historyLimit+=5}) {Text("Afficher plus")}
            }
        }
    }
    if(backupMode!=null) ScopedBackupPasswordDialog(backupMode=="export",backupBusy,
        dismiss={portable?.fill(0);portable=null;backupMode=null},
        restoreExplanation="Cette trace sera vérifiée puis ajoutée sans remplacer les traces ni le journal sportif existants. Une identité identique sera ignorée ; un contenu contradictoire sera refusé. Aucun ajout automatique au journal sportif.",
        submit={password ->
            val mode=backupMode;backupMode=null
            val encrypted=if(mode=="restore") portable.also {portable=null} else null
            scope.launch(start=CoroutineStart.UNDISPATCHED) {
                backupBusy=true
                try {
                    if(mode=="export") {
                        portable=runtime.backupTrace(requireNotNull(backupId),password)
                        backupFile.launch("programme-sport-trace.psoutdoor")
                    } else {
                        val added=runtime.restoreTrace(requireNotNull(encrypted),password,repository)
                        hint=if(added) "Trace restaurée et chiffrée sur cet appareil ; consultez-la dans les activités Outdoor." else "Trace identique déjà présente ; aucune duplication."
                    }
                } catch(_:Exception) {portable?.fill(0);portable=null;hint="Sauvegarde ou restauration non confirmée : mot de passe, intégrité, identité ou limites à vérifier. Aucune trace existante remplacée."}
                finally {password.fill('\u0000');encrypted?.fill(0);backupBusy=false}
            }
        })
    journalReview?.let {review ->
        fun confirm(target:String?=null,separate:Boolean=false) {
            journalBusy=true
            scope.launch {runCatching {
                // Re-read the terminal source under the runtime lock before the central transaction.
                val fresh=runtime.publication(review.publication.recordingId)
                check(fresh.fingerprint==review.publication.fingerprint)
                repository.confirmOutdoor(fresh,target,separate)
            }.onSuccess {journalReview=null;hint=if(it.removed) "Activité déjà retirée ; aucune réapparition." else "Activité enregistrée dans le journal sportif."}
                .onFailure {hint=it.message ?: "Ajout non effectué."}
                journalBusy=false}
        }
        AlertDialog(onDismissRequest={if(!journalBusy)journalReview=null},title={Text("Ajouter cette réalisation au journal ?")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Seules les mesures disponibles sont ajoutées. Le parcours prévu et les coordonnées ne sont pas copiés dans le journal sportif.")
                if(!review.publication.qualified) Text("Trace incomplète ou non qualifiée : consultable, sans repère de progression ni référence pour le Coach.")
                if(review.candidates.isNotEmpty()) Text("Activité(s) proche(s) : l’horaire seul ne prouve pas qu’il s’agit de la même sortie. Choisissez explicitement un rapprochement ou conservez les deux.")
                review.candidates.forEach {a ->
                    val compatible=ActivityFusion.compatible(RawActivityObservation("canonical:${a.id}",a,receivedAt=a.at),review.publication.raw)
                    Text("${java.time.Instant.ofEpochMilli(a.at)} · ${a.sport} · ${a.distanceM?.let {"${it.toInt()} m"} ?: "distance inconnue"} · ${a.sources.joinToString {it.name}}")
                    if(compatible) TextButton({confirm(a.id)},enabled=!journalBusy) {Text("Même sortie : rapprocher les provenances")}
                    else Text("Mesures ou états incompatibles : rapprochez-les depuis la revue du journal après vérification.")
                }
            }
        },confirmButton={TextButton({confirm(separate=review.candidates.isNotEmpty())},enabled=!journalBusy,modifier=Modifier.testTag("recording-journal-confirm")) {Text(if(review.candidates.isEmpty()) "Confirmer l’ajout" else "Conserver comme sortie distincte")}},
            dismissButton={TextButton({journalReview=null},enabled=!journalBusy) {Text("Annuler")}})
    }
    if(dialog!=null) AlertDialog(onDismissRequest={dialog=null},title={Text(when(dialog) {"stop"->"Terminer cette activité ?";"delete"->"Supprimer cette trace ?";"backup"->"Sauvegarder les coordonnées de cette trace ?";else->"Autoriser l’enregistrement GPS ?"})},text={Text(when(dialog) {
        "backup"->"Cette action exporte volontairement les positions et événements de cette seule trace dans un fichier chiffré par mot de passe. Aucune clé Android n’est exportée. Limite : 20 000 événements et 4 Mio de journal source ; au-delà, l’export est refusé intégralement."
        "stop"->"Les mesures déjà persistées seront conservées. Aucun trajet prévu ne complétera la trace."
        "delete"->"Cette suppression retire définitivement les échantillons et événements GPS sur cet appareil. L’activité du journal sportif reste conservée ; son lien indiquera une trace indisponible."
        else->"L’application conservera vos positions dans un journal privé chiffré. Le suivi peut continuer écran fermé avec une notification. Android peut l’interrompre ; aucune mesure manquante ne sera inventée. Vous pouvez mettre en pause ou terminer à tout moment."
    })},confirmButton={TextButton({val action=dialog;dialog=null;when(action) {
        "start","resume"->{authorize(if(action=="start") OutdoorRecordingService.START else OutdoorRecordingService.RESUME)}
        "stop"->command(OutdoorRecordingService.STOP)
        "backup"->{backupMode="export"}
        "delete"->view.metadata?.let {meta->scope.launch {runCatching {runtime.delete(meta.id)}.onFailure {hint="Suppression non effectuée."}}}
    }},Modifier.testTag("recording-confirm")) {Text("Confirmer")}},dismissButton={TextButton({dialog=null}) {Text("Annuler")}})
}

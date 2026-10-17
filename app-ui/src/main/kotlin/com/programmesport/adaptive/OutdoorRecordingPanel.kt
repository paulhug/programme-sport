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
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.*

/** Existing Material components only. Commands and state are candidates for Claude's Experience review. */
@Composable
internal fun OutdoorRecordingPanel(runtime:OutdoorRecordingRuntime,route:RunningRoute?,onPrivateLocation:()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val view by runtime.state.collectAsStateWithLifecycle()
    val history by runtime.history.collectAsStateWithLifecycle()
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
    LaunchedEffect(runtime) {runCatching {runtime.refresh()}.onFailure {hint="Journal illisible : aucune donnée remplacée ou effacée."}}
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
                        TextButton({dialog="delete"}) {Text("Supprimer cette activité")}
                    }
                }
            }
            (hint ?: view.message)?.let {Text(it,Modifier.testTag("recording-message"))}
            if(!active && history.isNotEmpty()) {
                Text("Activités enregistrées",style=MaterialTheme.typography.titleSmall)
                history.take(historyLimit).forEach {meta->TextButton({scope.launch {runCatching {runtime.inspect(meta.id)}.onFailure {hint="Lecture impossible ; journal conservé."}}}) {Text(meta.title+" · "+java.time.Instant.ofEpochMilli(meta.consentedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate())}}
                if(history.size>historyLimit) TextButton({historyLimit+=5}) {Text("Afficher plus")}
            }
        }
    }
    if(dialog!=null) AlertDialog(onDismissRequest={dialog=null},title={Text(when(dialog) {"stop"->"Terminer cette activité ?";"delete"->"Supprimer cette trace ?";else->"Autoriser l’enregistrement GPS ?"})},text={Text(when(dialog) {
        "stop"->"Les mesures déjà persistées seront conservées. Aucun trajet prévu ne complétera la trace."
        "delete"->"Cette suppression retire définitivement les échantillons et événements de cette activité sur cet appareil."
        else->"L’application conservera vos positions dans un journal privé chiffré. Le suivi peut continuer écran fermé avec une notification. Android peut l’interrompre ; aucune mesure manquante ne sera inventée. Vous pouvez mettre en pause ou terminer à tout moment."
    })},confirmButton={TextButton({val action=dialog;dialog=null;when(action) {
        "start","resume"->{authorize(if(action=="start") OutdoorRecordingService.START else OutdoorRecordingService.RESUME)}
        "stop"->command(OutdoorRecordingService.STOP)
        "delete"->view.metadata?.let {meta->scope.launch {runCatching {runtime.delete(meta.id)}.onFailure {hint="Suppression non effectuée."}}}
    }},Modifier.testTag("recording-confirm")) {Text("Confirmer")}},dismissButton={TextButton({dialog=null}) {Text("Annuler")}})
}

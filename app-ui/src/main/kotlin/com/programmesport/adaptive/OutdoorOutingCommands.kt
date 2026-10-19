package com.programmesport.adaptive

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.programmesport.experience.outdoor.OutingCommand2027

/** Barre de la page sortie : les mêmes commandes du service, sans démarrage ni acquisition propre. */
@Composable
internal fun rememberOutingCommand(runtime:OutdoorRecordingRuntime,onPrivate:()->Unit,onFailure:(String)->Unit):(OutingCommand2027)->Unit {
    val context=LocalContext.current
    var resumeId by remember { mutableStateOf<String?>(null) }
    val failed by rememberUpdatedState(onFailure)
    fun send(action:String,id:String) {
        val current=runtime.state.value
        val metadata=current.metadata
        if(metadata?.id!=id) {failed("La sortie ouverte a changé ; aucune commande n’a été envoyée.");return}
        try {OutdoorRecordingService.command(context,action,metadata.kind,metadata.title,metadata.plannedM,metadata.routeId)}
        catch(_:RuntimeException) {failed("Commande non confirmée par Android ; vérifiez la sortie avant de réessayer.")}
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val id=resumeId;resumeId=null
        if(id!=null && OutdoorRecordingService.permitted(context) && runtime.state.value.phase in setOf(OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) send(OutdoorRecordingService.RESUME,id)
        else failed("Reprise non autorisée : aucune nouvelle position n’est enregistrée.")
    }
    return {command ->
        val current=runtime.state.value;val id=current.metadata?.id
        if(id!=null) when(command) {
            OutingCommand2027.PAUSE -> if(current.phase==OutdoorRecordingPhase.RECORDING) send(OutdoorRecordingService.PAUSE,id)
            OutingCommand2027.FINISH -> if(current.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) send(OutdoorRecordingService.STOP,id)
            OutingCommand2027.RESUME -> if(current.phase in setOf(OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
                onPrivate()
                val wanted=buildList {
                    if(!OutdoorRecordingService.permitted(context)) {add(Manifest.permission.ACCESS_FINE_LOCATION);add(Manifest.permission.ACCESS_COARSE_LOCATION)}
                    if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if(wanted.isEmpty()) send(OutdoorRecordingService.RESUME,id)
                else {resumeId=id;permission.launch(wanted.toTypedArray())}
            }
        }
    }
}

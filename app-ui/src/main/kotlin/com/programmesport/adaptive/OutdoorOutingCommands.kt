package com.programmesport.adaptive

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.experience.outdoor.OutingCommand2027
import java.util.concurrent.atomic.AtomicBoolean

/** One visible outing's commands, through the existing service; no map or acquisition dependency. */
@Composable
internal fun rememberOutingCommand(runtime:OutdoorRecordingRuntime,onPrivate:()->Unit,onFailure:(String)->Unit):(OutingCommand2027)->Unit {
    val context=LocalContext.current
    val shown by runtime.state.collectAsStateWithLifecycle()
    val target=runtime.commandTarget(shown.metadata?.id)
    val owner=remember(runtime) {AtomicBoolean(true)}
    var resumeTarget by remember(runtime) {mutableStateOf<OutdoorRecordingCommandTarget?>(null)}
    val failed by rememberUpdatedState(onFailure)
    val makePrivate by rememberUpdatedState(onPrivate)
    DisposableEffect(runtime) {onDispose {owner.set(false);resumeTarget=null}}
    fun send(action:String,expected:OutdoorRecordingCommandTarget) {
        if(!owner.get())return
        val current=runtime.state.value
        val metadata=current.metadata
        if(!runtime.matchesCommandTarget(expected) || metadata?.id!=expected.recordingId) {
            failed("La sortie ouverte a changé ; aucune commande n’a été envoyée.");return
        }
        try {OutdoorRecordingService.command(context,action,metadata.kind,metadata.title,metadata.plannedM,metadata.routeId,expected)}
        catch(_:RuntimeException) {failed("Commande non confirmée par Android ; vérifie la sortie avant de réessayer.")}
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val expected=resumeTarget;resumeTarget=null
        if(!owner.get())return@rememberLauncherForActivityResult
        if(expected!=null && runtime.matchesCommandTarget(expected) && OutdoorRecordingService.permitted(context) &&
            runtime.state.value.phase in setOf(OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) send(OutdoorRecordingService.RESUME,expected)
        else failed("Reprise non effectuée. Vérifie la sortie ouverte et son autorisation de localisation.")
    }
    // Stable for this exact runtime/reset ticket/outing. GPS repainting must not expire a
    // question; replacing the owner or its authority must not retarget an already open one.
    return remember(runtime,target) { command@{command ->
        if(!owner.get())return@command
        val expected=target ?: run {failed("La sortie ouverte a changé ; rouvre ses commandes.");return@command}
        if(!runtime.matchesCommandTarget(expected)) {failed("La sortie ouverte a changé ; aucune commande n’a été envoyée.");return@command}
        val current=runtime.state.value
        when(command) {
            OutingCommand2027.PAUSE -> if(current.phase==OutdoorRecordingPhase.RECORDING) send(OutdoorRecordingService.PAUSE,expected)
            OutingCommand2027.FINISH -> if(current.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) send(OutdoorRecordingService.STOP,expected)
            OutingCommand2027.RESUME -> if(current.phase in setOf(OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
                makePrivate()
                val wanted=buildList {
                    if(!OutdoorRecordingService.permitted(context)) {add(Manifest.permission.ACCESS_FINE_LOCATION);add(Manifest.permission.ACCESS_COARSE_LOCATION)}
                    if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if(wanted.isEmpty()) send(OutdoorRecordingService.RESUME,expected)
                else {
                    resumeTarget=expected
                    try {permission.launch(wanted.toTypedArray())}
                    catch(_:RuntimeException) {resumeTarget=null;failed("Autorisation interrompue. Relance Reprendre depuis la sortie ouverte.")}
                }
            }
        }
    } }
}

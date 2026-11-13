package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.experience.outdoor.*
import com.programmesport.HumanDuration

/** Global commands survive closing/failing the map. This surface never starts an outing or acquires a position. */
@Composable
internal fun OutdoorRecordingAccess2027(runtime:OutdoorRecordingRuntime,badge:OutingBadge2027?,onOpenOuting:(String)->Unit) {
    val view by runtime.state.collectAsStateWithLifecycle()
    val shown=view
    val id=shown.metadata?.id
    var finishingId by rememberSaveable {mutableStateOf<String?>(null)} // Receipt/navigation id, never command authority.
    var message by remember(runtime,id) {mutableStateOf<String?>(null)}
    val command=rememberOutingCommand(runtime,onPrivate={},onFailure={message=it})
    LaunchedEffect(id) {if(id!=null && finishingId!=null && finishingId!=id)finishingId=null}
    val active=shown.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)
    val finishedHere=shown.phase==OutdoorRecordingPhase.FINISHED && id!=null && finishingId==id
    if(id==null || !active && !finishedHere)return
    fun open() {if(runtime.state.value.metadata?.id==id)onOpenOuting(id)}
    Column(Modifier.fillMaxWidth().testTag("outdoor-recording-access"),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        if(active) {
            if(badge!=null) LiveOutingBar(badge,::open)
            else TextButton(::open,Modifier.heightIn(min=48.dp).testTag("recording-access-open")) {
                Text(when(shown.phase) {
                    OutdoorRecordingPhase.PAUSED->"Sortie en pause · ouvrir"
                    OutdoorRecordingPhase.INTERRUPTED->"Sortie interrompue · ouvrir"
                    else->"Sortie en cours · ouvrir"
                })
            }
            val phase=when(shown.phase) {
                OutdoorRecordingPhase.PAUSED->OutdoorRecordingPhase2027.PAUSED
                OutdoorRecordingPhase.INTERRUPTED->OutdoorRecordingPhase2027.INTERRUPTED
                else->OutdoorRecordingPhase2027.RECORDING
            }
            key(id) {OutingCommandBar2027(phase,{action ->
                if(action==OutingCommand2027.FINISH)finishingId=id
                command(action)
            },commandAuthority=command)}
        } else {
            Surface(tonalElevation=4.dp,modifier=Modifier.fillMaxWidth().testTag("recording-access-recap")) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text("Sortie terminée · données conservées",style=MaterialTheme.typography.titleSmall)
                    shown.report?.elapsedMs?.let {Text("Durée enregistrée : ${HumanDuration.seconds(it/1000)}")}
                    Text("Aucune séance n’est validée automatiquement.",style=MaterialTheme.typography.bodySmall)
                    TextButton(::open,Modifier.heightIn(min=48.dp).testTag("recording-access-recap-open")) {Text("Voir le bilan de cette sortie")}
                }
            }
        }
        message?.let {Text(it,Modifier.padding(horizontal=12.dp).testTag("recording-access-error"))}
    }
}

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.*
import java.util.concurrent.atomic.AtomicBoolean

private class OutingCommandQuestion(val command:OutingCommand2027,
    val execute:(OutingCommand2027)->Unit,val delete:(()->Unit)?)

@Composable
internal fun OutingCommandBar2027(phase: OutdoorRecordingPhase2027, onCommand: (OutingCommand2027) -> Unit,
    onDelete: (() -> Unit)? = null) = OutingCommandBar2027(phase,onCommand,onDelete,commandAuthority=onCommand)

@Composable
internal fun OutingCommandBar2027(phase: OutdoorRecordingPhase2027, onCommand: (OutingCommand2027) -> Unit,
    onDelete: (() -> Unit)? = null, commandAuthority:Any) {
    val buttons = OutingRecording.commands(phase)
    if (buttons.isEmpty()) return
    var asking by remember(commandAuthority) {mutableStateOf<OutingCommandQuestion?>(null)}
    val owner=remember(commandAuthority) {AtomicBoolean(true)}
    DisposableEffect(commandAuthority) {onDispose {owner.set(false);asking=null}}
    LaunchedEffect(phase) {
        if(asking?.command==OutingCommand2027.RESUME && phase !in setOf(OutdoorRecordingPhase2027.PAUSED,OutdoorRecordingPhase2027.INTERRUPTED))asking=null
    }
    fun close(request:OutingCommandQuestion):Boolean {
        if(!owner.get() || asking!==request)return false
        asking=null;return true
    }
    Surface(tonalElevation = 6.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth().testTag("outing-commands")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            buttons.forEach { b ->
                val act = { if(owner.get()) {if (b.command == OutingCommand2027.PAUSE) onCommand(b.command) else asking = OutingCommandQuestion(b.command,onCommand,onDelete)} }
                val m = Modifier.weight(1f).heightIn(min = 56.dp).testTag("outing-command-${b.command.name}")
                if (b.primary) Button(act, m) { Text(b.labelFr) } else OutlinedButton(act, m) { Text(b.labelFr) }
            }
        }
    }
    asking?.let { request ->
        val c=request.command
        if (c == OutingCommand2027.FINISH && request.delete!=null) {
            OutdoorFinishDialog({close(request)},{if(close(request))request.execute(c)},{if(close(request))request.delete.invoke()})
        } else {
        val q = if (c == OutingCommand2027.RESUME) OutingRecording.resumeConfirm() else OutingRecording.finishConfirm()
        AlertDialog(onDismissRequest = {close(request)}, title = { Text(q.titleFr) }, text = { Text(q.bodyFr) },
            confirmButton = { TextButton({if(close(request))request.execute(c)}, Modifier.testTag("outing-command-confirm")) { Text(q.confirmFr) } },
            dismissButton = { TextButton({close(request)}, Modifier.testTag("outing-command-cancel")) { Text(q.cancelFr) } })
        }
    }
}

@Composable
internal fun OutdoorFinishDialog(onContinue:()->Unit,onFinish:()->Unit,onDelete:()->Unit,finishTag:String="outing-command-confirm") {
    AlertDialog(onDismissRequest=onContinue,title={Text("Terminer la sortie ?")},
        confirmButton={Column {
            TextButton(onFinish,Modifier.testTag(finishTag)) {Text("Terminer")}
            TextButton(onDelete,Modifier.testTag("outing-command-delete")) {Text("Supprimer")}
        }},dismissButton={TextButton(onContinue,Modifier.testTag("outing-command-cancel")) {Text("Continuer")}})
}

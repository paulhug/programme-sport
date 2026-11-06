package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.*

@Composable
internal fun OutingCommandBar2027(phase: OutdoorRecordingPhase2027, onCommand: (OutingCommand2027) -> Unit, onDelete: (() -> Unit)? = null) {
    val buttons = OutingRecording.commands(phase)
    if (buttons.isEmpty()) return
    var asking by remember(phase) { mutableStateOf<OutingCommand2027?>(null) }
    Surface(tonalElevation = 6.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth().testTag("outing-commands")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            buttons.forEach { b ->
                val act = { if (b.command == OutingCommand2027.PAUSE) onCommand(b.command) else asking = b.command }
                val m = Modifier.weight(1f).heightIn(min = 56.dp).testTag("outing-command-${b.command.name}")
                if (b.primary) Button(act, m) { Text(b.labelFr) } else OutlinedButton(act, m) { Text(b.labelFr) }
            }
        }
    }
    asking?.let { c ->
        if (c == OutingCommand2027.FINISH && onDelete!=null) {
            OutdoorFinishDialog({asking=null},{asking=null;onCommand(c)},{asking=null;onDelete()})
        } else {
        val q = if (c == OutingCommand2027.RESUME) OutingRecording.resumeConfirm() else OutingRecording.finishConfirm()
        AlertDialog(onDismissRequest = { asking = null }, title = { Text(q.titleFr) }, text = { Text(q.bodyFr) },
            confirmButton = { TextButton({ asking = null; onCommand(c) }, Modifier.testTag("outing-command-confirm")) { Text(q.confirmFr) } },
            dismissButton = { TextButton({ asking = null }, Modifier.testTag("outing-command-cancel")) { Text(q.cancelFr) } })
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

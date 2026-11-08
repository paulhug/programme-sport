package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.healtharchive.*

/** Independent of source pages: a failed read may have no page at all. */
@Composable internal fun HealthClosedImportDiagnostics(imports:List<HealthImportRun>,familyLabel:(String)->String) {
    val runs=imports.filter { HealthImportIdentity.source(it)==HealthImportSource.HEALTH_CONNECT &&
        it.tasks.any {task -> task.diagnostic?.fault!=null} }
    if(runs.isEmpty())return
    var expanded by rememberSaveable {mutableStateOf(false)}
    TextButton(onClick={expanded=!expanded},modifier=Modifier.testTag("hc-closed-technical-diagnostics")) {
        Text(if(expanded)"Masquer les causes techniques conservées" else "Causes techniques conservées des lectures Health Connect")
    }
    if(expanded)runs.forEach {run ->
        Text(when(run.status) {
            HealthImportStatus.CONFIRMED -> "Import confirmé"
            HealthImportStatus.CANCELLED -> "Import annulé"
            HealthImportStatus.PAUSED -> "Lecture en pause"
            HealthImportStatus.REVIEW -> "Lecture à vérifier"
            HealthImportStatus.READING -> "Lecture en cours"
        })
        HealthImportDiagnosticContent(run,familyLabel)
    }
}

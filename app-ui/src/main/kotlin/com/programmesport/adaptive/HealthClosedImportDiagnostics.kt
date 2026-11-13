package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.healtharchive.*
import com.programmesport.HealthDiagnosticMetadata

/** Independent of source pages: a failed read may have no page at all. */
@Composable internal fun HealthClosedImportDiagnostics(imports:List<HealthImportRun>,familyLabel:(String)->String) =
    HealthClosedImportDiagnostics(imports,null,emptyMap(),false,familyLabel)

/** Daily faults belong only to their canonical ticket's run. Retried/other runs never inherit them. */
@Composable internal fun HealthClosedImportDiagnostics(imports:List<HealthImportRun>,dailyRunId:String?,
    dailyFaults:Map<String,HealthImportFault>,initiallyExpanded:Boolean,familyLabel:(String)->String) {
    val runs=imports.filter {HealthImportIdentity.source(it)==HealthImportSource.HEALTH_CONNECT &&
        HealthDiagnosticMetadata.rows(it,AndroidHealthConnectArchiveTransport.types.keys,dailyRunId,dailyFaults).isNotEmpty()}
    if(runs.isEmpty())return
    var expanded by rememberSaveable(initiallyExpanded) {mutableStateOf(initiallyExpanded)}
    TextButton(onClick={expanded=!expanded},modifier=Modifier.testTag("hc-closed-technical-diagnostics")) {
        Text(if(expanded)"Masquer les causes techniques conservées" else "Causes techniques conservées des lectures Health Connect")
    }
    if(expanded)runs.forEachIndexed {index,run ->
        Text("Lecture conservée ${index+1} · "+when(run.status) {
            HealthImportStatus.CONFIRMED -> "import confirmé"
            HealthImportStatus.CANCELLED -> "import annulé"
            HealthImportStatus.PAUSED -> "lecture en pause"
            HealthImportStatus.REVIEW -> "lecture à vérifier"
            HealthImportStatus.READING -> "lecture en cours"
        })
        HealthImportDiagnosticContent(run,dailyFaults.takeIf {run.id==dailyRunId}.orEmpty(),familyLabel)
    }
}

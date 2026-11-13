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

/** A previous receipt is not the result of the newly edited import form. */
internal fun healthManualHasDifferentSelection(state:HealthManualImportState,displayed:HealthConnectImportChoice):Boolean {
    val saved=state.choice ?: return false
    fun canonical(value:HealthConnectImportChoice)=value.copy(types=value.types.sorted(),automatic=false)
    return canonical(saved)!=canonical(displayed)
}

/** Daily faults belong only to their canonical ticket's run. Retried/other runs never inherit them. */
@Composable internal fun HealthClosedImportDiagnostics(imports:List<HealthImportRun>,dailyRunId:String?,
    dailyFaults:Map<String,HealthImportFault>,initiallyExpanded:Boolean,familyLabel:(String)->String) =
    HealthClosedImportDiagnostics(imports,dailyRunId,dailyFaults,initiallyExpanded,null,familyLabel)

/** A retired workspace read must not hide the separately loaded canonical manual run. */
internal fun currentHealthDiagnosticRuns(imports:List<HealthImportRun>,currentRun:HealthImportRun?,dailyRunId:String?,
    dailyFaults:Map<String,HealthImportFault>):List<HealthImportRun> {
    val exact=currentRun?.takeIf {it.id==dailyRunId && HealthImportIdentity.source(it)==HealthImportSource.HEALTH_CONNECT}
    val byId=LinkedHashMap<String,HealthImportRun>()
    imports.forEach {byId[it.id]=it}
    exact?.let {byId[it.id]=it}
    return byId.values.filter {HealthImportIdentity.source(it)==HealthImportSource.HEALTH_CONNECT &&
        HealthDiagnosticMetadata.rows(it,AndroidHealthConnectArchiveTransport.types.keys,dailyRunId,dailyFaults).isNotEmpty()}
}

@Composable internal fun HealthClosedImportDiagnostics(imports:List<HealthImportRun>,dailyRunId:String?,
    dailyFaults:Map<String,HealthImportFault>,initiallyExpanded:Boolean,currentRun:HealthImportRun?,familyLabel:(String)->String) {
    val runs=currentHealthDiagnosticRuns(imports,currentRun,dailyRunId,dailyFaults)
    if(runs.isEmpty())return
    var expanded by rememberSaveable(initiallyExpanded) {mutableStateOf(initiallyExpanded)}
    TextButton(onClick={expanded=!expanded},modifier=Modifier.testTag("hc-closed-technical-diagnostics")) {
        Text(if(expanded)"Masquer les causes techniques conservées" else "Causes techniques conservées des lectures Health Connect")
    }
    if(expanded)runs.forEachIndexed {index,run ->
        Text("Lecture conservée ${index+1} · "+when(run.status) {
            HealthImportStatus.CONFIRMED -> if(run.id==dailyRunId && dailyFaults.isNotEmpty())
                "enregistrements confirmés · totaux journaliers incomplets" else "import confirmé"
            HealthImportStatus.CANCELLED -> "import annulé"
            HealthImportStatus.PAUSED -> "lecture en pause"
            HealthImportStatus.REVIEW -> "lecture à vérifier"
            HealthImportStatus.READING -> "lecture en cours"
        })
        HealthImportDiagnosticContent(run,dailyFaults.takeIf {run.id==dailyRunId}.orEmpty(),familyLabel)
    }
}

package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.HealthDiagnosticMetadata
import com.programmesport.healtharchive.*

/** Canonical ticket summaries use a closed grammar. An old/provider string is never a row. */
internal data class HealthManualFailureCode(val source:String,val exception:HealthExceptionClass?=null,
    val stage:HealthImportStage?=null,val reason:HealthFailureReason?=null,val result:HealthTaskResult?=null) {
    fun code():String=when(source) {
        "X"->"X:${requireNotNull(exception).className}"+(stage?.let {"/${it.name}/${requireNotNull(reason).name}"} ?: "")
        else->"$source:"+(stage?.let {"${it.name}/${requireNotNull(reason).name}"} ?: requireNotNull(result).name)
    }
}
internal fun healthManualFailureCodes(raw:String?):List<HealthManualFailureCode> {
    val tokens=raw?.split(' ',limit=3)?.takeIf {it.size in 1..2 && it.none(String::isEmpty)} ?: return emptyList()
    return tokens.map {token->
        val source=token.substringBefore(':');val parts=token.substringAfter(':',"").split('/')
        when {
            source=="X" && parts.size in setOf(1,3)-> {
                val exception=HealthExceptionClass.entries.firstOrNull {it.className==parts[0]} ?: return emptyList()
                val stage=if(parts.size==3)HealthImportStage.entries.firstOrNull {it.name==parts[1]} ?: return emptyList() else null
                val reason=if(parts.size==3)HealthFailureReason.entries.firstOrNull {it.name==parts[2]} ?: return emptyList() else null
                HealthManualFailureCode(source,exception,stage,reason)
            }
            source in setOf("T","R") && parts.size==2-> {
                val stage=HealthImportStage.entries.firstOrNull {it.name==parts[0]} ?: return emptyList()
                val reason=HealthFailureReason.entries.firstOrNull {it.name==parts[1]} ?: return emptyList()
                HealthManualFailureCode(source,stage=stage,reason=reason)
            }
            source=="R" && parts.size==1-> {
                val result=setOf(HealthTaskResult.MISSING_PERMISSION,HealthTaskResult.UNAVAILABLE,
                    HealthTaskResult.SOURCE_ERROR,HealthTaskResult.LOCAL_ERROR).firstOrNull {it.name==parts[0]} ?: return emptyList()
                HealthManualFailureCode(source,result=result)
            }
            else->return emptyList()
        }
    }
}

/** A failure can precede run creation. Its durable ticket still owns an openable diagnostic;
 * never manufacture a run, a permission result or a complete outcome to fill that gap. */
@Composable internal fun HealthCurrentImportDiagnostic(state:HealthManualImportState,run:HealthImportRun?,
    previousSelection:Boolean=false,familyLabel:(String)->String) {
    if(state.phase!=HealthManualImportPhase.FAILED)return
    var expanded by rememberSaveable(state.runId,state.finishedAt,state.faultCode) {mutableStateOf(false)}
    val exact=run?.takeIf {it.id==state.runId && HealthImportIdentity.source(it)==HealthImportSource.HEALTH_CONNECT}
    val known=exact?.let {HealthDiagnosticMetadata.rows(it,AndroidHealthConnectArchiveTransport.types.keys,
        state.runId,state.dailyFaults)}.orEmpty()
    val codes=healthManualFailureCodes(state.faultCode)
    TextButton(onClick={expanded=!expanded},modifier=Modifier.testTag("hc-current-failure-diagnostic")) {
        Text(if(expanded)"Masquer le diagnostic de cet échec" else if(previousSelection)
            "Diagnostic de la sélection précédente" else "Diagnostic de cet échec")
    }
    if(!expanded)return
    Text("Dernier bilan Health Connect : lecture non terminée.",Modifier.testTag("hc-current-failure-diagnostic-content"))
    Text("Ce diagnostic consulte uniquement le bilan local et ne relance aucune lecture.")
    codes.forEach {code->
        Text("Code : ${code.code()}")
        code.exception?.let {Text("Exception : ${it.className}")}
        code.stage?.let {Text("Étape : ${it.name}")}
        code.reason?.let {Text("Raison : ${it.name}")}
        code.result?.let {Text("Résultat : ${it.name}")}
    }
    if(known.isNotEmpty())HealthImportDiagnosticContent(requireNotNull(exact),state.dailyFaults,familyLabel)
    else if(codes.isEmpty())Text("Aucun détail technique n’a été conservé pour cet échec. Cette absence ne signifie pas une lecture complète.")
    else if(exact==null)Text("Aucun détail par famille disponible pour ce bilan. Aucune étape supplémentaire n’est déduite.")
}

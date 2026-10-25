package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.healtharchive.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

internal data class HealthPendingState(val item: PendingHealthImport?,val report: HealthImportReport?=null,
    val problem: String?=null,val otherPending: Int=0,val unknownPending: Int=0)

/** Reload control state separately from episode queries/date fields. Called only when this
 * screen's collector has stopped; a persisted READING is then an interrupted read, not a job. */
internal suspend fun loadPendingImport(data: HealthDataStore,source: HealthImportSource,
    validate: (HealthImportRun)->Unit): HealthPendingState = withContext(Dispatchers.IO) {
    val pending=data.pendingImports(source)
    val unknown=data.pendingImports(HealthImportSource.UNKNOWN).size
    var item=pending.firstOrNull() ?: return@withContext HealthPendingState(null,unknownPending=unknown)
    var problem=item.problem
    if(problem==null)try {
        validate(requireNotNull(item.run))
        if(item.run?.status==HealthImportStatus.READING && HealthArchiveReads.active.value != item.id) {
            data.pause(item.id)
            item=item.copy(run=data.run(item.id),storedStatus=HealthImportStatus.PAUSED.name)
        }
    } catch(t: Exception) { if(t is CancellationException)throw t;problem="INVALID_PENDING_IMPORT" }
    var report: HealthImportReport?=null
    if(problem==null && item.run?.status==HealthImportStatus.REVIEW)try { report=data.review(item.id) }
    catch(t: Exception) { if(t is CancellationException)throw t;problem="PENDING_REVIEW_UNAVAILABLE" }
    HealthPendingState(item,report,problem,pending.size-1,unknown)
}

/** The explanation and recovery actions precede settings, including on a small phone. */
@Composable internal fun HealthPendingImportPanel(state: HealthPendingState?,progress: HealthImportRun?,busy: Boolean,
    sourceLabel: String,resumeLabel: String,confirmLabel: String,
    resume: (String)->Unit,confirm: (HealthImportRun)->Unit,cancel: (String)->Unit,details: (String)->Unit,
    familyLabel: (String)->String = ::hcLabel, background: Boolean = false) {
    if((state?.unknownPending ?: 0)>0)Text("${state!!.unknownPending} import(s) d’origine indéterminée conservé(s). Ils ne bloquent pas cette source ; aucune annulation automatique.")
    val item=state?.item ?: progress?.let { PendingHealthImport(it.id,HealthImportIdentity.source(it),it.request,it,it.status.name,it.pages) } ?: return
    val run=progress?.takeIf { it.id==item.id } ?: item.run
    val problem=state?.problem ?: item.problem
    val reading=busy && run?.status==HealthImportStatus.READING && problem==null
    val title=when {
        problem!=null -> "Import $sourceLabel obsolète ou endommagé"
        reading -> "Import $sourceLabel en cours"
        run?.status==HealthImportStatus.REVIEW && run.partial -> "Import $sourceLabel partiel · confirmation attendue"
        run?.status==HealthImportStatus.REVIEW -> "Import $sourceLabel terminé · confirmation attendue"
        else -> "Import $sourceLabel en pause"
    }
    val request=(item.request["hcChoice"] as? JsonObject) ?: item.request
    fun text(key: String)=(request[key] as? JsonPrimitive)?.contentOrNull ?: "indisponible"
    val zone=importDisplayZone(request)
    var diagnostic by rememberSaveable(item.id) {mutableStateOf(false)}
    SignatureSurface(SignatureTone.CALM) {
    Text(title,Modifier.testTag("health-pending-state"),style=MaterialTheme.typography.titleLarge)
    Text("Période : ${importDisplayDate(text("from"),zone)} → ${importDisplayDate(text("until"),zone)} (fin exclue)",style=MaterialTheme.typography.bodyMedium)
    val families=(request["families"] ?: request["types"]) as? JsonArray
    Text("Familles : "+(families?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.joinToString(transform=familyLabel) ?: "indisponibles"),style=MaterialTheme.typography.bodyMedium)
    Text("${run?.records?.toString() ?: "Nombre inconnu d’"} enregistrements lus",style=MaterialTheme.typography.headlineSmall)
    run?.let { current ->
        val complete=current.tasks.count { it.cursor?.complete == true }
        Text("$complete / ${current.tasks.size} périodes et familles lues · ${current.pages} pages conservées",
            modifier=Modifier.testTag("health-import-progress"))
        if(current.status==HealthImportStatus.PAUSED)Text("La reprise conserve les pages déjà lues et repart de la première page manquante.")
    }
    if(reading) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(if(background) "Vous pouvez fermer cet écran. Android poursuit les tranches autorisées ; les pages déjà lues sont conservées en cas d’interruption." else "La lecture s’arrête si vous quittez cet écran. Les pages déjà lues sont conservées pour la reprise.")
    }
    if(problem!=null)Text("Cet import ne peut pas être repris ou confirmé en sécurité. Annulez uniquement cet import en attente, puis relancez une lecture. Les données déjà confirmées restent conservées.",color=MaterialTheme.colorScheme.error)
    else if(!reading && run?.status!=HealthImportStatus.REVIEW)Button(enabled=!busy,onClick={resume(item.id)}) { Text(resumeLabel) }
    if(problem==null && run?.status==HealthImportStatus.REVIEW && run.partial)Button(enabled=!busy,onClick={resume(item.id)}) { Text("Réessayer les tâches en échec") }
    state?.report?.takeIf { problem==null && run?.status==HealthImportStatus.REVIEW }?.let { r->
        Text("Bilan : ${r.newRecords} nouveaux · ${r.alreadyKnown} déjà connus · ${r.updates} mises à jour · ${r.conflicts} conflits · ${r.stale} versions anciennes · ${r.deletions} suppressions source établies.")
        Text("Les conflits et anciennes versions restent auditables. Aucune confirmation automatique.",style=MaterialTheme.typography.bodySmall)
        val reviewRun=requireNotNull(run)
        if(reviewRun.pages>0)Button(enabled=!busy,onClick={confirm(reviewRun)}) { Text(if(reviewRun.partial)"Conserver cet import partiel" else confirmLabel) }
        else Text("Aucune page conservée : réessayez les tâches en échec ou annulez cet import.")
    }
    if(item.pages>0 && problem==null)TextButton(enabled=!busy,onClick={details(item.id)}) { Text(if(sourceLabel=="Samsung")"Voir le détail de l’import" else "Diagnostic · pages de cet import") }
    TextButton(enabled=!busy,onClick={cancel(item.id)}) { Text("Annuler cet import en attente") }
    Text("L’annulation retire seulement les pages non confirmées de cet import $sourceLabel. Les autres imports et les archives confirmées restent intacts.",style=MaterialTheme.typography.bodySmall)
    if((state?.otherPending ?: 0)>0)Text("${state!!.otherPending} autre(s) import(s) de cette source attendent ; ils seront présentés ensuite.")
    TextButton({diagnostic=!diagnostic},Modifier.testTag("health-pending-diagnostic")) {Text(if(diagnostic)"Masquer les sources et le diagnostic" else "Sources et diagnostic de cet import")}
    if(diagnostic) {
        Text("Période (ISO) : ${text("from")} → ${text("until")} (fin exclue) · ${text("zone")}",style=MaterialTheme.typography.bodySmall)
        Text("${run?.records?.toString() ?: "Nombre inconnu d’"} enregistrements · ${run?.pages ?: item.pages} pages conservées")
        if(run?.diagnostic==null)run?.errorCodes?.distinct()?.forEach {Text("Code : $it",style=MaterialTheme.typography.bodySmall)}
        if(problem==null && run!=null)HealthImportDiagnosticContent(run,familyLabel)
    }
    }
}

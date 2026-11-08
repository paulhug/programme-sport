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
    validate: (HealthImportRun)->Unit,inspectReview:Boolean=true): HealthPendingState = withContext(Dispatchers.IO) {
    val pending=data.pendingImports(source)
    val unknown=data.pendingImports(HealthImportSource.UNKNOWN).size
    var item=pending.firstOrNull() ?: return@withContext HealthPendingState(null,unknownPending=unknown)
    var problem=item.problem
    if(problem==null)try {
        validate(requireNotNull(item.run))
        if(item.run?.status==HealthImportStatus.READING && HealthArchiveReads.active.value != item.id &&
            !HealthConnectDurableImport.ownsRun(data,item.id)) {
            data.pause(item.id)
            item=item.copy(run=data.run(item.id),storedStatus=HealthImportStatus.PAUSED.name)
        }
    } catch(t: Exception) { if(t is CancellationException)throw t;problem="INVALID_PENDING_IMPORT" }
    var report: HealthImportReport?=null
    if(inspectReview && problem==null && item.run?.status==HealthImportStatus.REVIEW)try { report=data.review(item.id) }
    catch(t: Exception) { if(t is CancellationException)throw t;problem="PENDING_REVIEW_UNAVAILABLE" }
    HealthPendingState(item,report,problem,pending.size-1,unknown)
}

/** The explanation and recovery actions precede settings, including on a small phone. */
@Composable internal fun HealthPendingImportPanel(state: HealthPendingState?,progress: HealthImportRun?,busy: Boolean,
    sourceLabel: String,resumeLabel: String,confirmLabel: String,
    resume: (String)->Unit,confirm: (HealthImportRun)->Unit,cancel: (String)->Unit,details: (String)->Unit,
    familyLabel: (String)->String = ::hcLabel, background: Boolean = false, showDetails:Boolean=true) {
    if((state?.unknownPending ?: 0)>0)Text("${state!!.unknownPending} import(s) à identifier.")
    val item=state?.item ?: progress?.let { PendingHealthImport(it.id,HealthImportIdentity.source(it),it.request,it,it.status.name,it.pages) } ?: return
    val run=progress?.takeIf { it.id==item.id } ?: item.run
    val problem=state?.problem ?: item.problem
    val reading=busy && run?.status==HealthImportStatus.READING && problem==null
    val completeFamily=item.source!=HealthImportSource.HEALTH_CONNECT || run?.tasks.orEmpty()
        .groupBy { (it.spec["type"] as? JsonPrimitive)?.contentOrNull }
        .any { (type,tasks) -> !type.isNullOrBlank() && tasks.all { it.cursor?.complete==true && !it.failed } }
    val title=when {
        problem!=null -> "Import $sourceLabel à recommencer"
        reading -> "Import $sourceLabel en cours"
        run?.status==HealthImportStatus.REVIEW && !completeFamily -> "Import $sourceLabel incomplet · à reprendre"
        run?.status==HealthImportStatus.REVIEW && run.partial -> "Import $sourceLabel partiel · à confirmer"
        run?.status==HealthImportStatus.REVIEW -> "Import $sourceLabel terminé · à confirmer"
        else -> "Import $sourceLabel en pause"
    }
    val request=(item.request["hcChoice"] as? JsonObject) ?: item.request
    fun text(key: String)=(request[key] as? JsonPrimitive)?.contentOrNull ?: "indisponible"
    val zone=importDisplayZone(request)
    val diagnostic = rememberSaveable(item.id) { mutableStateOf(false) }
    SignatureSurface(SignatureTone.CALM) {
    Text(title,Modifier.testTag("health-pending-state"),style=MaterialTheme.typography.titleLarge)
    Text("${importDisplayDate(text("from"),zone)} → ${importDisplayDate(text("until"),zone)}",style=MaterialTheme.typography.bodyMedium)
    val families=(request["families"] ?: request["types"]) as? JsonArray
    if(item.source!=HealthImportSource.HEALTH_CONNECT)
        Text("Catégories : "+(families?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.joinToString(transform=familyLabel) ?: "indisponibles"),style=MaterialTheme.typography.bodyMedium)
    val recordLabel=if(item.source==HealthImportSource.HEALTH_CONNECT) { if(run?.records==1)"donnée lue" else "données lues" } else "éléments"
    if(showDetails)Text("${run?.records?.toString() ?: "—"} $recordLabel",style=MaterialTheme.typography.headlineSmall)
    run?.let { current ->
        if(showDetails && item.source==HealthImportSource.HEALTH_CONNECT) {
            val grouped=current.tasks.groupBy { it.spec["type"]?.jsonPrimitive?.content.orEmpty() }
            Text("${grouped.values.count { tasks -> tasks.all { it.settled } }} / ${grouped.size} familles vérifiées",
                modifier=Modifier.testTag("health-import-progress"))
            current.tasks.firstOrNull { !it.settled }?.let { task ->
                Text("Lecture : ${familyLabel(task.spec["type"]?.jsonPrimitive?.content.orEmpty())}",style=MaterialTheme.typography.bodySmall)
            }
        } else if(showDetails) {
            val complete=current.tasks.count { it.cursor?.complete == true }
            Text("$complete / ${current.tasks.size} étapes terminées",modifier=Modifier.testTag("health-import-progress"))
        }
        if(current.status==HealthImportStatus.PAUSED)Text("Tu peux reprendre cet import.")
    }
    if(reading) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(if(background) "Tu peux fermer cet écran. L’import continue." else "Reste sur cet écran pendant l’import.")
    }
    if(problem!=null)Text("Annule cet import, puis recommence. Tes données actuelles sont conservées.",color=MaterialTheme.colorScheme.error)
    else if(!reading && run?.status!=HealthImportStatus.REVIEW)Button(enabled=!busy,onClick={resume(item.id)}) { Text(resumeLabel) }
    if(problem==null && run?.status==HealthImportStatus.REVIEW && run.partial)Button(enabled=!busy,onClick={resume(item.id)}) { Text("Réessayer les étapes incomplètes") }
    state?.report?.takeIf { problem==null && run?.status==HealthImportStatus.REVIEW }?.let { r->
        if(showDetails)Text("${r.newRecords} nouveaux éléments · ${r.updates} mises à jour · ${r.deletions} suppressions")
        if(completeFamily)Text("Vérifie ce bilan avant de confirmer.",style=MaterialTheme.typography.bodySmall)
        val reviewRun=requireNotNull(run)
        if(!completeFamily)Text("Aucune famille n’a terminé sa lecture. Réessaie les étapes incomplètes avant de confirmer.")
        else if(reviewRun.pages>0)Button(enabled=!busy,onClick={confirm(reviewRun)}) { Text(if(reviewRun.partial)"Conserver cet import partiel" else confirmLabel) }
        else Text("Aucun élément importé. Réessaie ou annule.")
    }
    if(showDetails && item.pages>0 && problem==null)TextButton(enabled=!busy,onClick={details(item.id)}) { Text(if(sourceLabel=="Samsung")"Voir le détail de l’import" else "Voir le détail de l’import") }
    TextButton(enabled=!busy,onClick={cancel(item.id)}) { Text("Annuler cet import") }
    if((state?.otherPending ?: 0)>0)Text("${state!!.otherPending} autre(s) import(s) en attente.")
    Disclosure("Comment c’est calculé", "health-pending-diagnostic", openState=diagnostic) {
        Text(if(showDetails)"La date de fin est exclue de la période. Fuseau : ${text("zone")}." else "La date de fin est exclue de la période.",style=MaterialTheme.typography.bodySmall)
        if(showDetails)Text("${run?.records?.toString() ?: "—"} éléments · ${run?.pages ?: item.pages} pages conservées")
        Text("Une reprise garde ce qui a déjà été importé. Une annulation retire seulement les éléments non confirmés de cet import ; tes autres données restent intactes.")
        state?.report?.takeIf { showDetails && problem==null && run?.status==HealthImportStatus.REVIEW }?.let { r -> Text("${r.alreadyKnown} éléments déjà présents · ${r.conflicts} différences · ${r.stale} versions antérieures. Ces versions restent consultables ; les données ne sont ajoutées qu’après ta confirmation.") }
        if(!showDetails && state?.report!=null)Text("Les différences et les versions antérieures restent consultables. Les données ne sont ajoutées qu’après ta confirmation.")
        if(run?.diagnostic==null && run?.errorCodes?.isNotEmpty()==true)Text("Une partie de l’import n’a pas pu aboutir.",style=MaterialTheme.typography.bodySmall)
        if(showDetails && problem==null && run!=null)HealthImportDiagnosticContent(run,familyLabel)
    }
    }
}

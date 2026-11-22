package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import com.programmesport.HealthDiagnosticMetadata
import kotlinx.serialization.json.*
import java.time.*
import kotlinx.coroutines.ensureActive

internal fun taskResultLabel(result: HealthTaskResult)=when(result) {
    HealthTaskResult.PENDING -> "à reprendre"
    HealthTaskResult.SUCCESS -> "terminée"
    HealthTaskResult.EMPTY -> "aucun élément"
    HealthTaskResult.MISSING_PERMISSION -> "autorisation manquante"
    HealthTaskResult.UNAVAILABLE -> "non disponible"
    HealthTaskResult.SOURCE_ERROR -> "lecture impossible"
    HealthTaskResult.LOCAL_ERROR -> "enregistrement impossible"
}
internal fun importStageLabel(stage: HealthImportStage)=when(stage) {
    HealthImportStage.PREPARATION -> "préparation"
    HealthImportStage.PERMISSION -> "vérification des autorisations"
    HealthImportStage.REQUEST -> "préparation de la lecture"
    HealthImportStage.SDK_READ -> "lecture Samsung Health"
    HealthImportStage.SDK_RESPONSE -> "vérification des données"
    HealthImportStage.MAPPING -> "préparation des données"
    HealthImportStage.PAGE_VALIDATION -> "vérification des données"
    HealthImportStage.PAGE_ENCODING -> "préparation de l’enregistrement"
    HealthImportStage.STORAGE_READ -> "lecture du stockage local"
    HealthImportStage.STORAGE_QUOTA -> "vérification de l’espace disponible"
    HealthImportStage.STORAGE_APPEND -> "enregistrement"
    HealthImportStage.STORAGE_CHUNKS -> "enregistrement"
    HealthImportStage.STORAGE_CURSOR -> "enregistrement de la progression"
    HealthImportStage.PUBLISH_STATE -> "mise à jour de l’écran"
}
internal fun samsungTaskContext(task: HealthImportTask,label: (String)->String): String {
    fun text(key: String)=(task.spec[key] as? JsonPrimitive)?.contentOrNull
    val kind=text("kind").orEmpty()
    val mode=kind.substringBefore(':')
    val family=if(mode=="ASSOCIATED_SLEEP")text("child").orEmpty() else kind.substringAfter(':')
    val operation=when(mode) { "RECORD"->"Mesures";"TOTAL"->"Totaux";"CHANGES"->"Mises à jour";"ASSOCIATED_SLEEP"->"Détails du sommeil";else->"Données" }
    val dates=try {
        val a=LocalDate.parse(text("from"));val b=LocalDate.parse(text("until"));val zone=ZoneId.of(text("zone"))
        val instant=mode=="CHANGES" || mode=="RECORD" && family!="ENERGY_SCORE"
        "$a → $b (fin exclue) · $zone" + when {
            instant -> "\n${a.atStartOfDay(zone).toInstant()} → ${b.atStartOfDay(zone).toInstant()}"
            mode=="ASSOCIATED_SLEEP" -> " · détails liés à la nuit"
            else -> " · dates locales"
        }
    } catch(_: Exception) { "Période non disponible pour cet ancien import." }
    return "${label(family)} · $operation\n$dates"
}

/** Local, protected screen. Only validated task context and the closed diagnostic vocabulary. */
@Composable internal fun HealthImportDiagnosticPanel(run: HealthImportRun,familyLabel: (String)->String) =
    HealthImportDiagnosticPanel(run,emptyMap(),familyLabel)

@Composable internal fun HealthImportDiagnosticPanel(run:HealthImportRun,dailyFaults:Map<String,HealthImportFault>,familyLabel:(String)->String) {
    val source=HealthImportIdentity.source(run)
    if(source !in setOf(HealthImportSource.SAMSUNG_DIRECT,HealthImportSource.HEALTH_CONNECT))return
    var expanded by rememberSaveable(run.id) { mutableStateOf(false) }
    val failures=run.tasks.count {it.failed}
    if(source==HealthImportSource.SAMSUNG_DIRECT && run.partial)Text("Import partiel · $failures étape(s) à reprendre.",style=MaterialTheme.typography.bodyMedium)
    TextButton(onClick={expanded=!expanded},modifier=Modifier.testTag("health-import-diagnostic")) {
        Text(if(expanded)"Masquer le détail" else "Détail de cet import${if(run.partial)" partiel" else ""}")
    }
    if(expanded)SignatureSurface(SignatureTone.CALM) {HealthImportDiagnosticContent(run,dailyFaults,familyLabel)}
}

/** Kept behind Sources and diagnostic, including when embedded in pending-import recovery. */
@Composable internal fun HealthImportDiagnosticContent(run:HealthImportRun,familyLabel:(String)->String) =
    HealthImportDiagnosticContent(run,emptyMap(),familyLabel)

@Composable internal fun HealthImportDiagnosticContent(run:HealthImportRun,dailyFaults:Map<String,HealthImportFault>,familyLabel:(String)->String) {
    if(HealthImportIdentity.source(run)==HealthImportSource.HEALTH_CONNECT) {
        HealthConnectTechnicalFaults(run,familyLabel,dailyFaults)
        return
    }
    if(HealthImportIdentity.source(run)!=HealthImportSource.SAMSUNG_DIRECT)return
    HealthClosedTechnicalFaultRows(run,emptyMap(),familyLabel)
    var page by rememberSaveable(run.id) { mutableIntStateOf(0) }
    Text("Bilan de l’import",style=MaterialTheme.typography.titleMedium)
    run.firstTaskId?.let { id -> run.tasks.indexOfFirst { it.id==id }.takeIf { it>=0 }?.let { index ->
        Text("Première étape : ${index+1}\n${samsungTaskContext(run.tasks[index],familyLabel)}",style=MaterialTheme.typography.bodySmall)
    } }
    val failures=run.tasks.filter { it.failed }
    Text("${run.tasks.sumOf { it.requests }} lectures · ${run.tasks.sumOf { it.responses }} réponses enregistrées.",style=MaterialTheme.typography.bodySmall)
    Text("Les données sont enregistrées ensemble, même lorsqu’elles occupent plusieurs pages.",style=MaterialTheme.typography.bodySmall)
    if(run.partial)Text("Import partiel · ${failures.size} étape(s) incomplète(s).",color=MaterialTheme.colorScheme.error)
    val focused=run.diagnostic?.takeIf { it.fault!=null } ?: failures.firstOrNull()?.diagnostic ?: run.diagnostic
    focused?.let { diagnostic ->
        val index=run.tasks.indexOfFirst { it.id==diagnostic.taskId }
        if(index>=0) {
            Text("${if(diagnostic.fault!=null)"Étape interrompue" else "Dernière étape"} : ${index+1}\n${samsungTaskContext(run.tasks[index],familyLabel)}")
            Text("Étape : ${importStageLabel(diagnostic.stage)}",style=MaterialTheme.typography.bodySmall)
            Text(if(diagnostic.responseReceived)"Samsung Health a répondu${diagnostic.responseRecords?.let { " : $it élément(s)" }.orEmpty()}." else "Aucune réponse enregistrée pour cette étape.",style=MaterialTheme.typography.bodySmall)
            diagnostic.mappingIndex?.let { Text("Préparation de l’élément ${it+1} de cette page.",style=MaterialTheme.typography.bodySmall) }
            diagnostic.fault?.let { fault -> Text("L’import s’est arrêté pendant cette étape.",style=MaterialTheme.typography.bodySmall) }
        }
    }
    Text("Bilan des étapes (${run.tasks.size})",style=MaterialTheme.typography.titleMedium,modifier=Modifier.testTag("health-import-tasks"))
        Text("Chaque étape couvre une catégorie et une période. Une étape sans élément est une lecture terminée, pas une erreur ignorée. Les lectures anciennes ou interrompues avant l’enregistrement du bilan ne sont pas comptées.",style=MaterialTheme.typography.bodySmall)
        run.tasks.groupBy { it.spec["kind"]?.jsonPrimitive?.content.orEmpty()+":"+(it.spec["child"]?.jsonPrimitive?.content.orEmpty()) }.values.forEach { tasks ->
            val counts=tasks.groupingBy { it.effectiveResult }.eachCount()
            Text(samsungTaskContext(tasks.first(),familyLabel).substringBefore('\n')+" : "+counts.entries.joinToString { "${it.value} ${taskResultLabel(it.key)}" },style=MaterialTheme.typography.bodySmall)
        }
        run.tasks.drop(page*20).take(20).forEachIndexed { offset,task ->
            Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceContainerLow,modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("Étape ${page*20+offset+1} · ${taskResultLabel(task.effectiveResult)} · ${task.cursor?.page ?: 0} page(s) conservée(s)")
            Text(samsungTaskContext(task,familyLabel),style=MaterialTheme.typography.bodySmall)
            task.diagnostic?.fault?.let { Text("Interruption pendant : ${importStageLabel(it.stage)}",style=MaterialTheme.typography.bodySmall) }
            }
            }
        }
        if(page>0)TextButton(onClick={page--}) { Text("Étapes précédentes") }
        if((page+1)*20<run.tasks.size)TextButton(onClick={page++}) { Text("Étapes suivantes") }
}

/** No request context or raw exception is rendered, even for closed imports with no pages. */
@Composable private fun HealthConnectTechnicalFaults(run:HealthImportRun,familyLabel:(String)->String,dailyFaults:Map<String,HealthImportFault>) {
    Text("Diagnostic technique Health Connect",style=MaterialTheme.typography.titleMedium)
    HealthClosedTechnicalFaultRows(run,dailyFaults,familyLabel)
}

/** Closed metadata only; shared by Samsung and Health Connect without rendering task JSON. */
@Composable private fun HealthClosedTechnicalFaultRows(run:HealthImportRun,dailyFaults:Map<String,HealthImportFault>,familyLabel:(String)->String) {
    val faults=HealthDiagnosticMetadata.rows(run,AndroidHealthConnectArchiveTransport.types.keys,run.id,dailyFaults)
    if(faults.isEmpty())Text("Aucune cause technique conservée pour cet import.")
    faults.forEach {row->
        Column(Modifier.padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(row.family?.let(familyLabel) ?: "Famille de données",style=MaterialTheme.typography.titleSmall)
            if(row.attempt==HealthDiagnosticMetadata.Attempt.PREVIOUS)
                Text("Cause conservée d’un essai précédent",style=MaterialTheme.typography.bodySmall)
            Text("Lecture : ${if(row.reading==HealthDiagnosticMetadata.Reading.DAILY_TOTALS)"Totaux journaliers" else "Enregistrements"}",style=MaterialTheme.typography.bodySmall)
            Text("Étape : ${row.stage.name}",style=MaterialTheme.typography.bodySmall)
            Text("Code : ${row.code.name}",style=MaterialTheme.typography.bodySmall)
            Text("Raison : ${row.reason.name}",style=MaterialTheme.typography.bodySmall)
            Text("Exception : ${row.exception?.className ?: "non conservée pour cet ancien import"}",style=MaterialTheme.typography.bodySmall)
        }
    }
}

/** Read-only summary of the actual archive pages; never substitutes the requested end date. */
@Composable internal fun HealthConnectImportSummary(run: HealthImportRun,data: HealthDataStore) {
    val families=remember(HealthImportReadOwner(run)) {run.tasks.groupBy { it.spec["type"]?.jsonPrimitive?.content.orEmpty() }}
    val familyTypes=families.keys.toSet()
    val runId=run.id
    val pageCount=run.pages
    val revision by data.changes.collectAsState()
    val presentation by data.presentationEpoch.collectAsState()
    val reader=remember(data,runId,familyTypes,presentation) {HealthImportDateReading(familyTypes)}
    val readable=run.status in setOf(HealthImportStatus.REVIEW,HealthImportStatus.CONFIRMED,HealthImportStatus.PAUSED)
    var latest by remember(data,run.id,run.pages,revision,presentation,readable) { mutableStateOf<Map<String,Instant>>(emptyMap()) }
    var datesReady by remember(data,run.id,run.pages,revision,presentation,readable) { mutableStateOf(false) }
    LaunchedEffect(data,run.id,run.pages,revision,presentation,readable) {
        if(readable) {
            val owner=kotlinx.coroutines.currentCoroutineContext()
            latest=try { reader.read(pageCount,
                stamp={prefix->data.importPageStamp(runId,pageCount,prefix) {owner.ensureActive()}},
                page={ordinal->data.pendingPage(runId,ordinal,pageCount) {owner.ensureActive()}})
            } catch(c:kotlinx.coroutines.CancellationException) { throw c }
            catch(t:Throwable) {
                if(t is ThreadDeath || com.programmesport.ScreenFailures.fatal(t))throw t
                emptyMap()
            }
            datesReady=true
        }
    }
    val finished=families.values.count { tasks -> tasks.all { it.settled } }
    Text(if(run.status==HealthImportStatus.CONFIRMED)"Bilan de l’import confirmé" else "Bilan de la lecture",style=MaterialTheme.typography.titleMedium)
    Text("$finished / ${families.size} familles vérifiées",modifier=Modifier.testTag("hc-family-progress"))
    if(run.status!=HealthImportStatus.CONFIRMED)Text("Les éléments lus restent en attente de ta confirmation.",style=MaterialTheme.typography.bodySmall)
    families.forEach { (type,tasks) ->
        fun unsupported(task:HealthImportTask)=task.effectiveResult==HealthTaskResult.UNAVAILABLE && task.diagnostic?.fault?.reason==HealthFailureReason.SDK_UNSUPPORTED_OPERATION
        val permanentlyUnavailable=tasks.isNotEmpty() && tasks.all(::unsupported)
        val failure=tasks.firstOrNull { it.failed && !unsupported(it) } ?: tasks.firstOrNull { it.failed }
        val complete=tasks.all { it.cursor?.complete==true && !it.failed }
        val count=tasks.sumOf { it.records ?: 0 }
        val detail=when {
            failure?.diagnostic?.fault?.code==HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED -> "historique étendu non autorisé"
            failure?.effectiveResult==HealthTaskResult.MISSING_PERMISSION -> "autorisation manquante"
            permanentlyUnavailable -> "non disponible sur ce téléphone"
            failure!=null && unsupported(failure) -> "lecture incomplète · à reprendre"
            failure?.effectiveResult==HealthTaskResult.UNAVAILABLE -> "source indisponible · à réessayer"
            failure!=null -> "lecture incomplète · à réessayer"
            !complete -> if(run.status==HealthImportStatus.PAUSED)"lecture en pause" else "lecture en cours"
            tasks.any { it.records==null } -> "comptage non disponible pour cet ancien import"
            count==0 -> "aucune donnée sur cette période"
            else -> (if(count==1)"1 donnée lue" else "$count données lues") + (latest[type]?.let {
                " jusqu’au "+it.atZone(importDisplayZone(run.request["hcChoice"] as? JsonObject ?: run.request))
                    .format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy",java.util.Locale.FRENCH))
            } ?: if(datesReady)" · date non disponible" else " · vérification de la dernière date…")
        }
        Text("${hcLabel(type)} : $detail",style=MaterialTheme.typography.bodyMedium,
            modifier=Modifier.testTag("hc-family-summary-$type"))
    }
}

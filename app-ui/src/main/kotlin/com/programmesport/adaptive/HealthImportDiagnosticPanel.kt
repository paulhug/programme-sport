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
import kotlinx.serialization.json.*
import java.time.*

internal fun taskResultLabel(result: HealthTaskResult)=when(result) {
    HealthTaskResult.PENDING -> "à lire / interrompue"
    HealthTaskResult.SUCCESS -> "réussie"
    HealthTaskResult.EMPTY -> "vide"
    HealthTaskResult.MISSING_PERMISSION -> "permission absente"
    HealthTaskResult.UNAVAILABLE -> "non disponible"
    HealthTaskResult.SOURCE_ERROR -> "erreur source"
    HealthTaskResult.LOCAL_ERROR -> "erreur locale"
}
internal fun importStageLabel(stage: HealthImportStage)=when(stage) {
    HealthImportStage.PREPARATION -> "préparation de la tâche"
    HealthImportStage.PERMISSION -> "vérification des permissions"
    HealthImportStage.REQUEST -> "construction de la requête Samsung"
    HealthImportStage.SDK_READ -> "appel au SDK"
    HealthImportStage.SDK_RESPONSE -> "contrôle de la réponse SDK"
    HealthImportStage.MAPPING -> "conversion Samsung → archive brute"
    HealthImportStage.PAGE_VALIDATION -> "validation de la page et du curseur"
    HealthImportStage.PAGE_ENCODING -> "encodage de la page"
    HealthImportStage.STORAGE_READ -> "lecture du stockage local"
    HealthImportStage.STORAGE_QUOTA -> "contrôle du quota local"
    HealthImportStage.STORAGE_APPEND -> "transaction SQLCipher"
    HealthImportStage.STORAGE_CHUNKS -> "écriture des blocs chiffrés"
    HealthImportStage.STORAGE_CURSOR -> "écriture de l’état et du curseur"
    HealthImportStage.PUBLISH_STATE -> "actualisation de l’interface"
}
internal fun samsungTaskContext(task: HealthImportTask,label: (String)->String): String {
    fun text(key: String)=(task.spec[key] as? JsonPrimitive)?.contentOrNull
    val kind=text("kind").orEmpty()
    val mode=kind.substringBefore(':')
    val family=if(mode=="ASSOCIATED_SLEEP")text("child").orEmpty() else kind.substringAfter(':')
    val operation=when(mode) { "RECORD"->"readData";"TOTAL"->"aggregateData";"CHANGES"->"readChanges";"ASSOCIATED_SLEEP"->"readAssociatedData";else->"inconnue" }
    val dates=try {
        val a=LocalDate.parse(text("from"));val b=LocalDate.parse(text("until"));val zone=ZoneId.of(text("zone"))
        val instant=mode=="CHANGES" || mode=="RECORD" && family!="ENERGY_SCORE"
        "$a → $b (fin exclue) · $zone" + when {
            instant -> "\n${a.atStartOfDay(zone).toInstant()} → ${b.atStartOfDay(zone).toInstant()}"
            mode=="ASSOCIATED_SLEEP" -> " · contexte du sommeil parent ; requête par association sans filtre temporel"
            else -> " · filtre local"
        }
    } catch(_: Exception) { "Fenêtre héritée de l’ancien import ; non enregistrée dans cette tâche." }
    return "${label(family)} · $mode / $operation\n$dates"
}

/** Local, protected screen. Only validated task context and the closed diagnostic vocabulary. */
@Composable internal fun HealthImportDiagnosticPanel(run: HealthImportRun,familyLabel: (String)->String) {
    if(HealthImportIdentity.source(run)!=HealthImportSource.SAMSUNG_DIRECT)return
    var expanded by rememberSaveable(run.id) { mutableStateOf(false) }
    val failures=run.tasks.count {it.failed}
    if(run.partial)Text("Import partiel · $failures tâche(s) à examiner. Les données conservées ne couvrent pas toute la sélection.",style=MaterialTheme.typography.bodyMedium)
    TextButton(onClick={expanded=!expanded},modifier=Modifier.testTag("health-import-diagnostic")) {
        Text(if(expanded)"Masquer les sources et le diagnostic" else "Sources et diagnostic de cet import${if(run.partial)" partiel" else ""}")
    }
    if(expanded)SignatureSurface(SignatureTone.CALM) {HealthImportDiagnosticContent(run,familyLabel)}
}

/** Kept behind Sources and diagnostic, including when embedded in pending-import recovery. */
@Composable internal fun HealthImportDiagnosticContent(run:HealthImportRun,familyLabel:(String)->String) {
    if(HealthImportIdentity.source(run)!=HealthImportSource.SAMSUNG_DIRECT)return
    var page by rememberSaveable(run.id) { mutableIntStateOf(0) }
    Text("Bilan du traitement",style=MaterialTheme.typography.titleMedium)
    run.firstTaskId?.let { id -> run.tasks.indexOfFirst { it.id==id }.takeIf { it>=0 }?.let { index ->
        Text("Première tâche observée : n°${index+1}\n${samsungTaskContext(run.tasks[index],familyLabel)}",style=MaterialTheme.typography.bodySmall)
    } }
    val failures=run.tasks.filter { it.failed }
    Text("Appels SDK tracés : ${run.tasks.sumOf { it.requests }} · réponses tracées : ${run.tasks.sumOf { it.responses }}. Les appels anciens ou interrompus avant enregistrement du diagnostic ne sont pas comptabilisés.",style=MaterialTheme.typography.bodySmall)
    Text("Une réponse SDK volumineuse peut être conservée en plusieurs pages locales, dans une seule transaction.",style=MaterialTheme.typography.bodySmall)
    if(run.partial)Text("Import partiel : ${failures.size} tâche(s) en échec. Les données conservées ne couvrent pas toute la sélection.",color=MaterialTheme.colorScheme.error)
    val focused=run.diagnostic?.takeIf { it.fault!=null } ?: failures.firstOrNull()?.diagnostic ?: run.diagnostic
    focused?.let { diagnostic ->
        val index=run.tasks.indexOfFirst { it.id==diagnostic.taskId }
        if(index>=0) {
            Text("${if(diagnostic.fault!=null)"Échec" else "Dernière tâche"} n°${index+1} · réf. ${diagnostic.taskId.takeLast(12)} · prochaine page locale ${diagnostic.page}\n${samsungTaskContext(run.tasks[index],familyLabel)}")
            Text("Étape : ${importStageLabel(diagnostic.stage)} (${diagnostic.stage})",style=MaterialTheme.typography.bodySmall)
            Text(if(diagnostic.responseReceived)"Réponse SDK reçue${diagnostic.responseRecords?.let { " : $it élément(s)" }.orEmpty()}." else "Aucune réponse SDK enregistrée dans ce diagnostic.",style=MaterialTheme.typography.bodySmall)
            diagnostic.mappingIndex?.let { Text("Conversion de l’élément n°${it+1} de la page ; identifiant masqué.",style=MaterialTheme.typography.bodySmall) }
            diagnostic.fault?.let { fault -> Text("${fault.code} · ${fault.reason}${fault.sdkCode?.let { " · code SDK $it" }.orEmpty()}",style=MaterialTheme.typography.bodySmall) }
        }
    }
    Text("Bilan des tâches (${run.tasks.size})",style=MaterialTheme.typography.titleMedium,modifier=Modifier.testTag("health-import-tasks"))
        Text("${RecipeIdentity.label}\n${BuildConfig.SOURCE_REVISION}",style=MaterialTheme.typography.bodySmall)
        Text("Une tâche correspond à une famille, un mode et une fenêtre. « Vide » signifie lecture réussie sans élément, jamais erreur ignorée.",style=MaterialTheme.typography.bodySmall)
        run.tasks.groupBy { it.spec["kind"]?.jsonPrimitive?.content.orEmpty()+":"+(it.spec["child"]?.jsonPrimitive?.content.orEmpty()) }.values.forEach { tasks ->
            val counts=tasks.groupingBy { it.effectiveResult }.eachCount()
            Text(samsungTaskContext(tasks.first(),familyLabel).substringBefore('\n')+" : "+counts.entries.joinToString { "${it.value} ${taskResultLabel(it.key)}" },style=MaterialTheme.typography.bodySmall)
        }
        run.tasks.drop(page*20).take(20).forEachIndexed { offset,task ->
            Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceContainerLow,modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("Tâche ${page*20+offset+1} · ${taskResultLabel(task.effectiveResult)} · ${task.cursor?.page ?: 0} page(s) conservée(s)")
            Text(samsungTaskContext(task,familyLabel),style=MaterialTheme.typography.bodySmall)
            task.diagnostic?.fault?.let { Text("${it.code} · ${importStageLabel(it.stage)} · ${it.reason}",style=MaterialTheme.typography.bodySmall) }
            }
            }
        }
        if(page>0)TextButton(onClick={page--}) { Text("Tâches précédentes") }
        if((page+1)*20<run.tasks.size)TextButton(onClick={page++}) { Text("Tâches suivantes") }
}

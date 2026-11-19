package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.healtharchive.*
import kotlinx.serialization.json.*
import java.time.Instant
import java.time.ZoneId

internal fun healthPeriodState(run: HealthImportRun, task: HealthImportTask, busy: Boolean): String = when {
    task.failed -> "Erreur"
    task.cursor?.complete == true -> if(run.status==HealthImportStatus.CONFIRMED) "Chargé" else "Lu · confirmation attendue"
    busy && run.status==HealthImportStatus.READING && run.diagnostic?.taskId==task.id -> "En cours"
    else -> "Manquant · à reprendre"
}

/** Reading metadata only; source measurements never enter saved instance state. */
@Composable internal fun HealthPeriodStatus(runs: List<HealthImportRun>, active: HealthImportRun?, busy: Boolean,
    resume: (String)->Unit, familyLabel: (String)->String = ::hcLabel, background: Boolean = false) {
    var opened by rememberSaveable { mutableStateOf(false) }
    var limit by rememberSaveable { mutableIntStateOf(20) }
    val confirmed=runs.filter { it.status==HealthImportStatus.CONFIRMED }.maxByOrNull { it.finishedAt ?: it.startedAt }
    val current=active?.takeIf { it.status!=HealthImportStatus.CANCELLED } ?: confirmed
    val visibleRuns=(listOfNotNull(active)+runs).distinctBy {it.id}.filter {it.status!=HealthImportStatus.CANCELLED}
    val periods=visibleRuns.flatMap { r -> r.tasks.map { r to it } }
    fun date(value: String?): String = value?.let {
        runCatching { Instant.parse(it).atZone(ZoneId.systemDefault()).toLocalDateTime().withNano(0).toString().replace('T',' ') }.getOrDefault(it)
    } ?: "Aucune synchronisation confirmée"
    OutlinedButton({opened=true}, Modifier.fillMaxWidth().testTag("health-period-status-open")) { Text("État par période") }
    Text("Dernière synchronisation : ${date(confirmed?.finishedAt ?: confirmed?.startedAt)}",style=MaterialTheme.typography.bodySmall)
    if(opened) Dialog({opened=false}, DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                TextButton({opened=false}) {Text("Revenir à la synchronisation")}
                Text("État par période",style=MaterialTheme.typography.headlineMedium)
                Text("Dernière synchronisation : ${date(confirmed?.finishedAt ?: confirmed?.startedAt)}")
                Text(if(background) "Android poursuit la sélection autorisée écran fermé." else "Reste sur cet écran pour poursuivre la lecture.")
                if(current==null)Text("Choisis une période et une source pour commencer.")
                current?.let { run ->
                    // Same durable counts as HealthPendingImport, never an estimated percentage.
                    Text("${run.tasks.count { it.cursor?.complete==true }} / ${run.tasks.size} périodes et familles lues · ${run.pages} pages conservées")
                    if(!busy && run.status==HealthImportStatus.PAUSED)Button({opened=false;resume(run.id)},Modifier.fillMaxWidth().testTag("health-period-resume")) {Text("Reprendre")}
                    Text("Périodes des ${visibleRuns.size} derniers imports.",style=MaterialTheme.typography.bodySmall)
                    periods.take(limit).forEach { (periodRun,task) ->
                        Surface(color=MaterialTheme.colorScheme.surfaceContainerLow,shape=MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                Text(healthPeriodState(periodRun,task,busy && periodRun.id==active?.id),style=MaterialTheme.typography.titleMedium)
                                val family=(task.spec["type"] ?: task.spec["kind"])?.jsonPrimitive?.contentOrNull
                                family?.let { Text(familyLabel(it)) }
                                val from=task.spec["from"]?.jsonPrimitive?.contentOrNull
                                val until=task.spec["until"]?.jsonPrimitive?.contentOrNull
                                Text(if(from!=null && until!=null) "${date(from)} → ${date(until)} (fin exclue)" else "Suivi des changements de la source")
                            }
                        }
                    }
                    if(periods.size>limit)TextButton({limit+=20}) {Text("Voir les périodes suivantes")}
                }
                Disclosure("Comment c’est calculé", "health-period-calculation") {
                    Text("Chaque état vient des étapes enregistrées ; il n’est pas déduit du nombre de mesures. Les pages déjà lues sont conservées pour reprendre. La date de fin demandée est exclue de la période.")
                }
            }
        }
    }
}

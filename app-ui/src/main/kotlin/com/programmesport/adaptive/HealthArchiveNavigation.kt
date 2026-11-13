package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*

internal fun healthViewLimit(t:Throwable)=t.message in setOf("HEALTH_VIEW_LIMIT","HEALTH_VIEW_BYTE_LIMIT",
    "HEALTH_CONTEXT_POINT_LIMIT","HEALTH_IDENTITY_COMPARISON_LIMIT","HEALTH_VIEW_SESSION_LIMIT",
    "HEALTH_VIEW_SUMMARY_LIMIT","HEALTH_DETAIL_ELEMENT_LIMIT")

/** Browsing is deliberately independent of import scope. Only dates, never health values, are saved. */
@Composable internal fun HealthArchiveNavigation(window:com.programmesport.HealthBrowseWindow,bounds:Pair<String,String>?,busy:Boolean,
    limited:Boolean,change:(com.programmesport.HealthBrowseWindow)->Unit) {
    var date by rememberSaveable(window.day) { mutableStateOf(window.day) }
    val parsed=runCatching { LocalDate.parse(date) }.getOrNull()
    val zone=ZoneId.systemDefault()
    Text("Parcourir l’archive",style=MaterialTheme.typography.titleMedium)
    bounds?.let { bounds->
        Text("Dates de mesure conservées : ${bounds.first} → ${bounds.second}",style=MaterialTheme.typography.bodySmall)
        TextButton(enabled=!busy,onClick={
            val last=runCatching { LocalDate.parse(bounds.second) }.getOrNull()
            if(last!=null) {
                val start=last.minusDays((window.days.coerceAtLeast(1)-1).toLong())
                date=start.toString()
                change(window.copy(day=start.toString(),offsetMinutes=null))
            }
        }) { Text("Aller aux dernières données") }
    }
    Text("La consultation par fenêtres ne change pas la période importée ni les années conservées.",style=MaterialTheme.typography.bodySmall)
    OutlinedTextField(date,{date=it},label={Text("Consulter à partir du (AAAA-MM-JJ)")},isError=parsed==null,
        enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("health-browse-date"))
    FlowRow {
        listOf(1,7,28).forEach { count->
            TextButton(enabled=!busy && parsed!=null,onClick={change(window.copy(day=date,days=count,offsetMinutes=null))}) {
                Text(if(count==window.days && window.offsetMinutes==null)"• $count j" else "$count j")
            }
        }
        listOf(60,15).forEach { m->
            TextButton(enabled=!busy && parsed!=null,onClick={change(window.copy(day=date,days=1,offsetMinutes=0,minutes=m))},modifier=Modifier.testTag("health-browse-$m-min")) {
                Text((if(window.offsetMinutes!=null && window.minutes==m)"• " else "")+if(m==60)"1 h" else "15 min")
            }
        }
    }
    if(window.offsetMinutes!=null) {
        val (start,end)=window.range(zone)
        Text("Fenêtre : ${start.atZone(zone)} → ${end.atZone(zone)}",Modifier.testTag("health-browse-window"))
        Text("Les heures répétées au changement d’heure restent deux fenêtres distinctes.",style=MaterialTheme.typography.bodySmall)
    }
    Row {
        TextButton(enabled=!busy,onClick={change(window.move(-1,zone))}) { Text("Période précédente") }
        TextButton(enabled=!busy,onClick={change(window.move(1,zone))}) { Text("Période suivante") }
    }
    if(limited)Text("Cette fenêtre dépasse la capacité d’affichage. Choisis 1 h ou 15 min, puis avance dans la journée. Aucun total partiel n’est présenté ; toutes les sources restent conservées.",color=MaterialTheme.colorScheme.error)
}

/** The dialog remains navigable when a detail window exceeds its budget. */
@Composable internal fun HealthEpisodeBrowser(data:HealthDataStore,overview:HealthEpisode,
    source:(String)->Unit,correct:suspend (HealthCorrection)->Unit,dismiss:()->Unit) {
    var offset by rememberSaveable(overview.id) { mutableLongStateOf(0L) }
    var minutes by rememberSaveable(overview.id) { mutableIntStateOf(1440) }
    val start=overview.start.plusSeconds(offset).coerceAtMost(overview.end.minusNanos(1))
    val end=minOf(start.plusSeconds(minutes*60L),overview.end)
    var detail by remember(data,overview,start,end) { mutableStateOf<HealthEpisode?>(null) }
    var failure by remember(data,overview,start,end) { mutableStateOf<String?>(null) }
    LaunchedEffect(overview,start,end,data) {
        try { detail=HealthDataWorkspace.detail(data,overview,ZoneId.systemDefault(),start,end) }
        catch(c:CancellationException) { throw c }
        catch(t:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            detail=null
            failure=if(t.message=="HEALTH_EVENT_CHANGED")
                "Cet événement a changé ou n’est plus présent dans cette archive. Fermez le détail et rouvrez-le depuis l’historique actualisé. Aucune ancienne mesure n’est présentée comme actuelle."
            else "Détail indisponible ou trop volumineux. Essayez une fenêtre de 15 min ou avancez dans l’épisode. Aucun point n’a été supprimé."
        }
    }
    val navigation:@Composable ()->Unit = {
        val zone=ZoneId.systemDefault()
        Text("${if(detail==null) "Fenêtre demandée" else "Détail chargé"} : ${start.atZone(zone).toLocalDateTime()} → ${end.atZone(zone).toLocalDateTime()}",style=MaterialTheme.typography.bodySmall)
        Text("Les résumés source portent sur l’épisode entier ; les courbes portent sur cette fenêtre.",style=MaterialTheme.typography.bodySmall)
        Row { listOf(15,60,360,1440).forEach { n->TextButton(onClick={minutes=n}) { Text((if(minutes==n)"• " else "")+(if(n<60)"$n min" else "${n/60} h")) } } }
        Row {
            TextButton(enabled=offset>0,onClick={offset=maxOf(0,offset-minutes*60L)}) { Text("Détail précédent") }
            TextButton(enabled=end<overview.end,onClick={offset=Duration.between(overview.start,end).seconds}) { Text("Détail suivant") }
        }
    }
    // Un choix enregistré relit la fiche : le panneau de corrections garde son ouverture et sa confirmation.
    val corrections=rememberHealthCorrectionPanel(overview.id)
    val loaded=detail
    if(loaded!=null)SamsungEpisodeDetail(loaded,source,correct,navigation,corrections,dismiss)
    else FormDialog(overview.title,dismiss) {
        navigation()
        if(failure!=null) {
            Text(failure!!,color=MaterialTheme.colorScheme.error)
            (overview.sourceRevisions+overview.seeds.map {it.revision}).distinct().forEach { revision ->
                TextButton(onClick={source(revision)}) {Text("Vérifier les dates et la source")}
            }
        } else { LinearProgressIndicator(Modifier.fillMaxWidth());Text("Chargement du détail…") }
    }
}

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

/** Ouverture, dernier retour et enregistrement du panneau. L'hôte de la fiche les porte : un choix enregistré relit
 *  la fiche entière, et l'enregistrement comme sa confirmation doivent survivre à la reconstruction du panneau. */
@Stable internal class HealthCorrectionPanel(open: Boolean=false,feedback: String?=null) {
    var open by mutableStateOf(open)
    var feedback by mutableStateOf(feedback)
    internal var scope: CoroutineScope?=null
    companion object {
        val Saver=listSaver<HealthCorrectionPanel,Any?>({ listOf(it.open,it.feedback) }) { HealthCorrectionPanel(it[0] as Boolean,it[1] as String?) }
    }
}

@Composable internal fun rememberHealthCorrectionPanel(episodeId: String): HealthCorrectionPanel {
    val scope=rememberCoroutineScope()
    return rememberSaveable(episodeId,saver=HealthCorrectionPanel.Saver) { HealthCorrectionPanel() }.also { it.scope=scope }
}

@Composable internal fun HealthEpisodeCorrections(episode: HealthEpisode,save: suspend (HealthCorrection)->Unit,
    panel: HealthCorrectionPanel=rememberHealthCorrectionPanel(episode.id)) {
    var open by panel::open
    var page by rememberSaveable { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<Pair<HealthCorrection,String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var feedback by panel::feedback
    val scope=requireNotNull(panel.scope)
    val anchors=episode.seeds.map { HealthEpisodes.stableId(it.raw.key) }
    TextButton(onClick={open=!open},modifier=Modifier.testTag("health-corrections-open")) { Text("Mes corrections · ${episode.corrections.size} décisions enregistrées") }
    if(!open)return
    Text("Vos décisions restent locales et réversibles. Elles modifient la lecture de cet événement, sans réécrire les valeurs reçues ni donner une priorité globale à un fournisseur.",style=MaterialTheme.typography.bodySmall)
    feedback?.let { Text(it,Modifier.testTag("health-correction-feedback")) }
    pending?.let { (command,description)->
        Text(description,style=MaterialTheme.typography.titleMedium)
        Text("Ce choix sera enregistré dans les données chiffrées. Vous pourrez revenir au calcul automatique ici.")
        Button(enabled=!busy,onClick={busy=true;scope.launch {
            try { save(command);pending=null;feedback="Correction enregistrée ; fiche reconstruite à partir des sources conservées." }
            catch(c: CancellationException) { throw c }
            catch(t: Throwable) {
                if(com.programmesport.ScreenFailures.fatal(t))throw t
                feedback=if(t.message=="HEALTH_CORRECTION_LIMIT")"Historique des corrections plein ; aucun choix précédent supprimé."
                    else "Impossible de terminer l’enregistrement ou la relecture. Rouvrez la fiche pour vérifier le choix conservé ; aucune source effacée."
            } finally { busy=false }
        }},modifier=Modifier.testTag("health-correction-confirm")) { Text(if(busy)"Enregistrement…" else "Confirmer ce choix") }
        TextButton(enabled=!busy,onClick={pending=null}) { Text("Annuler ce choix") }
    }
    if(anchors.isNotEmpty() && episode.kind in HealthCorrection.PERSONAL_ACTIVITIES) {
        Text("Type d’activité personnel",style=MaterialTheme.typography.titleMedium)
        Text("Ce choix concerne cet événement et ses filtres/analyses. Il ne change ni le type déclaré par le fournisseur ni les règles de rapprochement.",style=MaterialTheme.typography.bodySmall)
        HealthCorrection.PERSONAL_ACTIVITIES.forEach { kind->
            TextButton(enabled=!busy,onClick={pending=HealthCorrection(kind=HealthCorrectionKind.ACTIVITY_TYPE,anchors=anchors,activity=kind) to
                "Préciser ${HealthEpisodes.activityTitle(kind)} pour cet événement ?"}) { Text("Type : ${HealthEpisodes.activityTitle(kind)}") }
        }
        if(episode.corrections.any { it.kind==HealthCorrectionKind.ACTIVITY_TYPE })TextButton(enabled=!busy,onClick={
            pending=HealthCorrection(kind=HealthCorrectionKind.AUTOMATIC_ACTIVITY,anchors=anchors) to "Rétablir le type calculé à partir des sources ?"
        }) { Text("Rétablir le type source") }
    }
    episode.canonicalMetrics.forEach { metric->
        HorizontalDivider(Modifier.padding(vertical=8.dp))
        Text(metricLabel(metric.metric),style=MaterialTheme.typography.titleMedium)
        Text(metric.reason,style=MaterialTheme.typography.bodySmall)
        (listOfNotNull(metric.canonical)+metric.alternatives).forEach { observation->
            val key=episode.seeds.firstOrNull { it.revision==observation.revision }?.raw?.key
                ?: episode.attachments.firstOrNull { it.point.revision==observation.revision }?.point?.key
            if(key!=null && EventMetricResolver.eligible(observation)) {
                val label="${observation.evidence.provenance.application ?: key.provider} · ${observation.evidence.text}"
                OutlinedButton(enabled=!busy,onClick={pending=HealthCorrection(kind=HealthCorrectionKind.METRIC_SOURCE,
                    anchors=anchors,target=HealthEpisodes.stableId(key),metric=metric.metric,path=observation.evidence.path) to
                    "Utiliser $label pour ${metricLabel(metric.metric)} dans cet événement ?"},modifier=Modifier.fillMaxWidth()) { Text("Choisir $label") }
            }
        }
        if(episode.corrections.any { it.metric==metric.metric && it.kind in setOf(HealthCorrectionKind.METRIC_SOURCE,HealthCorrectionKind.AUTOMATIC_METRIC) })TextButton(enabled=!busy,onClick={
            pending=HealthCorrection(kind=HealthCorrectionKind.AUTOMATIC_METRIC,anchors=anchors,metric=metric.metric) to "Revenir au choix automatique pour ${metricLabel(metric.metric)} ?"
        }) { Text("Revenir au choix automatique") }
    }
    Text("Identité de l’événement",style=MaterialTheme.typography.titleMedium)
    Text("Rapprochements limités aux observations qui se chevauchent. Toutes les paires d’un groupe doivent concorder ; un choix ne fusionne pas automatiquement des voisins incompatibles.",style=MaterialTheme.typography.bodySmall)
    if(episode.identityOptions.isEmpty())Text("Aucune autre observation temporelle à rapprocher dans cette fenêtre.")
    episode.identityOptions.drop(page*10).take(10).forEach { option->
        fun label(id: String): String {
            val o=episode.identitySources.first { it.id==id }
            return "${o.lineage.producer ?: "Application inconnue"} · ${o.lineage.channel} · ${o.activity} · ${TrustedHealthDisplay.localTime(o.start.toString(),ZoneId.systemDefault())}"
        }
        Text(label(option.left));Text(label(option.right))
        Text("Décision actuelle : ${when(option.kind) {
            EventIdentityKind.SAME_SOURCE_DUPLICATE->"copie de la même source"
            EventIdentityKind.SAME_REAL_EVENT_HIGH_CONFIDENCE->"même événement, forte concordance"
            EventIdentityKind.SAME_REAL_EVENT_CONFIRMED->"même événement déclaré par vous"
            EventIdentityKind.SAME_REAL_EVENT_PROBABLE->"même événement probable"
            EventIdentityKind.AMBIGUOUS->"identité ambiguë"
            EventIdentityKind.DISTINCT->"événements distincts"
        }}",style=MaterialTheme.typography.bodySmall)
        listOf(HealthCorrectionKind.SAME_EVENT to "Même événement",HealthCorrectionKind.DISTINCT_EVENTS to "Événements distincts",
            HealthCorrectionKind.AUTOMATIC_IDENTITY to "Rapprochement automatique").forEach { (kind,title)->
            TextButton(enabled=!busy,onClick={pending=HealthCorrection(kind=kind,anchors=listOf(option.left,option.right)) to
                "$title pour ces deux observations ?\n${label(option.left)}\n${label(option.right)}"}) { Text(title) }
        }
    }
    if(page>0)TextButton(onClick={page--}) { Text("Rapprochements précédents") }
    if((page+1)*10<episode.identityOptions.size)TextButton(onClick={page++}) { Text("Rapprochements suivants") }
    if(episode.corrections.isNotEmpty()) {
        Text("Historique personnel · ${episode.corrections.size} décisions",style=MaterialTheme.typography.titleMedium)
        Text("Les 20 dernières décisions concernant ces observations sont affichées ; les précédentes restent conservées.",style=MaterialTheme.typography.bodySmall)
        episode.corrections.takeLast(20).reversed().forEach { c->
            Text("${TrustedHealthDisplay.localTime(c.at,ZoneId.systemDefault())} · ${when(c.kind) {
                HealthCorrectionKind.SAME_EVENT->"Même événement déclaré"
                HealthCorrectionKind.DISTINCT_EVENTS->"Événements distincts déclarés"
                HealthCorrectionKind.METRIC_SOURCE->"Source choisie : ${metricLabel(c.metric!!)}"
                HealthCorrectionKind.AUTOMATIC_IDENTITY->"Rapprochement automatique rétabli"
                HealthCorrectionKind.AUTOMATIC_METRIC->"Source automatique rétablie : ${metricLabel(c.metric!!)}"
                HealthCorrectionKind.ACTIVITY_TYPE->"Type personnel : ${HealthEpisodes.activityTitle(c.activity!!)}"
                HealthCorrectionKind.AUTOMATIC_ACTIVITY->"Type source rétabli"
                HealthCorrectionKind.EXCLUDE_POINT->"Point exclu des calculs locaux : ${metricLabel(c.metric!!)}"
                HealthCorrectionKind.RESTORE_POINT->"Point réintégré aux calculs locaux : ${metricLabel(c.metric!!)}"
            }}",style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable internal fun HealthMetricTable(series: EpisodeMetricSeries,zone: ZoneId,source: (String)->Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf("TIME_ASC") }
    TextButton(onClick={open=!open}) { Text(if(open)"Masquer le tableau" else "Tableau exact · ${series.points.size} observations") }
    if(!open)return
    var sorted by remember(series,sort) { mutableStateOf<List<EpisodeMetricPoint>?>(null) }
    LaunchedEffect(series,sort) {
        sorted=withContext(Dispatchers.Default) { when(sort) {
            "VALUE_ASC"->series.points.sortedWith(compareBy({it.evidence.normalizedValue},{it.start},{it.id}))
            "VALUE_DESC"->series.points.sortedWith(compareByDescending<EpisodeMetricPoint> { it.evidence.normalizedValue }.thenBy { it.start }.thenBy { it.id })
            "TIME_DESC"->series.points.reversed()
            else->series.points
        } }
    }
    val points=sorted
    Text("Heure locale ($zone), valeur et unité lisibles (conversion exacte si nécessaire). Touchez une valeur pour vérifier son original. 25 observations par page ; aucun point retiré de l’archive.",style=MaterialTheme.typography.bodySmall)
    Row(Modifier.fillMaxWidth()) {
        TextButton(onClick={sort=if(sort=="TIME_ASC")"TIME_DESC" else "TIME_ASC";page=0},modifier=Modifier.weight(1f)) { Text("Heure ${if(sort=="TIME_ASC")"↑" else if(sort=="TIME_DESC")"↓" else ""}") }
        TextButton(onClick={sort=if(sort=="VALUE_ASC")"VALUE_DESC" else "VALUE_ASC";page=0},modifier=Modifier.weight(1f)) { Text("Valeur ${if(sort=="VALUE_ASC")"↑" else if(sort=="VALUE_DESC")"↓" else ""}") }
    }
    if(points==null) { LinearProgressIndicator(Modifier.fillMaxWidth());Text("Préparation du tableau…");return }
    points.drop(page*25).take(25).forEach { point->
        Row(Modifier.fillMaxWidth().padding(vertical=4.dp)) {
            val time=point.start.atZone(zone)
            Text("${time.toLocalDate()}\n${time.toLocalTime()}\nUTC${time.offset.id.replace("Z","+00:00")}",Modifier.weight(1.4f),style=MaterialTheme.typography.bodySmall)
            TextButton(onClick={source(point.revision)},modifier=Modifier.weight(1f)) { Text(point.evidence.text) }
        }
    }
    Text("Page ${page+1} / ${(series.points.size+24)/25}",style=MaterialTheme.typography.bodySmall)
    if(page>0)TextButton(onClick={page--}) { Text("25 observations précédentes") }
    if((page+1)*25<series.points.size)TextButton(onClick={page++}) { Text("25 observations suivantes") }
}

/** Exclusion is an auditable personal decision, not deletion of a provider observation. */
@Composable internal fun HealthPointDecision(point:EpisodeMetricPoint,save:suspend (HealthCorrection)->Unit) {
    var confirming by remember(point.id) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember(point.id) { mutableStateOf<String?>(null) }
    val scope=rememberCoroutineScope()
    val restore=point.excludedByUser
    TextButton(enabled=!busy,onClick={confirming=!confirming},modifier=Modifier.testTag("health-point-decision")) {
        Text(if(restore)"Réintégrer ce point aux calculs" else "Exclure ce point des calculs")
    }
    if(confirming) {
        Text("${point.start.atZone(ZoneId.systemDefault()).toOffsetDateTime()} · ${point.evidence.text}")
        Text(if(restore)"Réintégrer cette observation source aux calculs locaux ?" else
            "Exclure cette observation des séries, moyennes et inférences locales ? Son original et les résumés fournis restent conservés. Une valeur corrigée par le fournisseur ne sera pas exclue automatiquement.",style=MaterialTheme.typography.bodySmall)
        Button(enabled=!busy,onClick={busy=true;scope.launch {
            try { save(HealthCorrection.exclude(point,restore));confirming=false;feedback="Décision enregistrée." }
            catch(c:CancellationException) { throw c }
            catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;feedback="Décision ou actualisation non terminée. Rouvrez la fiche pour vérifier l’état conservé." }
            finally { busy=false }
        }},modifier=Modifier.testTag("health-point-confirm")) { Text("Confirmer la décision sur ce point") }
        TextButton(enabled=!busy,onClick={confirming=false}) { Text("Annuler la décision sur ce point") }
    }
    feedback?.let { Text(it) }
}

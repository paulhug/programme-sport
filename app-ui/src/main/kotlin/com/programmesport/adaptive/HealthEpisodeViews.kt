package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import kotlinx.serialization.json.*
import kotlinx.coroutines.*

internal fun confidenceLabel(confidence: ContextConfidence)=when(confidence) {
    ContextConfidence.OBSERVED->"Contexte observé"
    ContextConfidence.STRONG_CONCORDANCE->"Contexte déduit · forte concordance"
    ContextConfidence.PERSONAL_DECISION->"Rapprochement avec décision personnelle"
    ContextConfidence.PROBABLE->"Contexte probable"
    ContextConfidence.UNKNOWN->"Contexte inconnu"
}
internal fun metricLabel(metric: String)=when(metric) {
    "heart_rate"->"Fréquence cardiaque";"resting_heart_rate"->"Fréquence cardiaque au repos"
    "spo2"->"Oxygène sanguin";"hrv_rmssd"->"Variabilité cardiaque";"skin_temperature"->"Température cutanée"
    "body_temperature"->"Température corporelle";"skin_temperature_delta"->"Écart de température cutanée"
    "respiratory_rate"->"Fréquence respiratoire";"speed"->"Vitesse";"cadence"->"Cadence"
    "power"->"Puissance";"altitude"->"Altitude";"distance"->"Distance";"elevation"->"Dénivelé / étages"
    "calories"->"Énergie";"duration"->"Durée";"max_heart_rate"->"Fréquence cardiaque maximale";"max_speed"->"Vitesse maximale"
    "max_cadence"->"Cadence maximale";"max_power"->"Puissance maximale";"descent"->"Dénivelé négatif"
    "min_altitude"->"Altitude minimale";"max_altitude"->"Altitude maximale"
    "steps"->"Pas";else->"Mesure"
}
private fun phaseLabel(stage: String)=when(stage) { "AWAKE"->"Éveil";"REM"->"Paradoxal";"LIGHT"->"Léger";"DEEP"->"Profond";"SLEEPING"->"Sommeil non précisé";"OUT_OF_BED"->"Hors du lit";else->"Phase non précisée" }
private fun phaseColor(stage: String)=when(stage) {
    "AWAKE"->Color(0xFFEA7EAA);"REM"->Color(0xFFC9B5F8);"LIGHT"->Color(0xFF9279EE);"DEEP"->Color(0xFF5843AC);else->Color.Gray
}

@Composable internal fun SamsungEpisodeDetail(episode: HealthEpisode,
    source: (String)->Unit, correct: (suspend (HealthCorrection)->Unit)? = null, navigation: @Composable ()->Unit = {},
    corrections: HealthCorrectionPanel? = null, dismiss: ()->Unit) {
    var sourcesPage by rememberSaveable(episode.id) { mutableIntStateOf(0) }
    var showSources by rememberSaveable(episode.id) { mutableStateOf(false) }
    var showAlternatives by rememberSaveable(episode.id) { mutableStateOf(false) }
    var selectedTime by remember(episode.id) { mutableStateOf<Instant?>(null) }
    val zone=ZoneId.systemDefault()
    var prepared by remember(episode) { mutableStateOf<EpisodeDisplayData?>(null) }
    var preparationError by remember(episode) { mutableStateOf(false) }
    LaunchedEffect(episode) {
        try { prepared=withContext(Dispatchers.Default) { EpisodeDisplayData.of(episode) } }
        catch(c:CancellationException) { throw c }
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;preparationError=true }
    }
    val series=prepared?.series.orEmpty()
    FormDialog(episode.title,dismiss) {
        SignatureSurface(SignatureTone.CALM) {
            Overline(if (episode.kind == HealthEpisodeKind.SLEEP) "Ta nuit" else "Événement observé")
            Metric(TrustedHealthDisplay.duration(HealthEpisodes.seconds(episode.start,episode.end)), label = "Du début à la fin")
            Text(confidenceLabel(episode.confidence),style=MaterialTheme.typography.labelLarge)
            Text(TrustedHealthDisplay.localTime(episode.start.toString(),zone))
            Text("Fin : ${TrustedHealthDisplay.localTime(episode.end.toString(),zone)}", style = MaterialTheme.typography.bodySmall)
        }
        navigation()
        if(episode.sourceTimeIssues.isNotEmpty())Text("Dates contradictoires : ouvre la source pour les vérifier. Cet épisode ne peut pas être comparé dans le temps.",color=MaterialTheme.colorScheme.error)
        if(episode.kind==HealthEpisodeKind.SLEEP) prepared?.sleep?.let { SleepEpisodeOverview(episode,it,source) }
        else {
            Text("Durée totale : ${TrustedHealthDisplay.duration(HealthEpisodes.seconds(episode.start,episode.end))} (temps écoulé, pauses comprises)")
            episode.canonicalMetrics.forEach { metric->
                val observation = metric.canonical
                if (observation != null) Card(onClick = { source(observation.revision) }, modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${metricLabel(metric.metric)} : ${observation.evidence.text}",style=MaterialTheme.typography.titleMedium)
                        Text("Ouvrir la mesure et sa source", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                } else Text("${metricLabel(metric.metric)} : valeurs à vérifier",style=MaterialTheme.typography.titleMedium)
                if(metric.conflicting)Text("Valeurs différentes selon les sources",color=MaterialTheme.colorScheme.error)
            }
            if(episode.canonicalMetrics.any { it.alternatives.isNotEmpty() })TextButton(onClick={showAlternatives=!showAlternatives}) { Text("Comparer les valeurs des sources") }
            if(showAlternatives)episode.canonicalMetrics.forEach { metric->
                Text(metricLabel(metric.metric),style=MaterialTheme.typography.titleMedium)
                Text(metric.reason,style=MaterialTheme.typography.bodySmall)
                (listOfNotNull(metric.canonical)+metric.alternatives).forEach { observation->
                    Text("${observation.evidence.provenance.application ?: "Source non renseignée"} · ${observation.evidence.text}")
                    TextButton(onClick={source(observation.revision)}) { Text("Vérifier cette valeur") }
                }
            }
        }
        if(episode.identityCandidates.isNotEmpty())Text("Plusieurs observations pourraient décrire le même épisode. Vérifie leurs sources.")
        if(correct!=null && (episode.seeds.isNotEmpty() || episode.corrections.isNotEmpty()))HealthEpisodeCorrections(episode,correct,corrections ?: rememberHealthCorrectionPanel(episode.id))
        prepared?.excluded?.takeIf { it.isNotEmpty() }?.let { excluded->
            var showExcluded by rememberSaveable(episode.id) { mutableStateOf(false) }
            var excludedPage by rememberSaveable(episode.id) { mutableIntStateOf(0) }
            TextButton(onClick={showExcluded=!showExcluded}) { Text("Mesures écartées · ${excluded.size}") }
            if(showExcluded) {
                excluded.drop(excludedPage*20).take(20).forEach { point->
                    Text("${point.start.atZone(zone).toOffsetDateTime()} · ${point.evidence.text}")
                    TextButton(onClick={source(point.revision)}) { Text("Voir l’original exclu") }
                    if(correct!=null)HealthPointDecision(point,correct)
                }
                if(excludedPage>0)TextButton(onClick={excludedPage--}) { Text("Exclusions précédentes") }
                if((excludedPage+1)*20<excluded.size)TextButton(onClick={excludedPage++}) { Text("Exclusions suivantes") }
            }
        }
        EpisodeProgrammeContext(episode, showCalculation=false)
        Text("Mesures réunies",style=MaterialTheme.typography.titleLarge)
        if(preparationError)Text("Les courbes sont indisponibles. Tu peux consulter les sources.")
        else if(prepared==null) { LinearProgressIndicator(Modifier.fillMaxWidth());Text("Ouverture des courbes…") }
        else if(series.isEmpty())Text("Aucune courbe disponible pour cet épisode.")
        series.forEachIndexed { index,s ->
            HorizontalDivider()
            Text(metricLabel(s.metric),style=MaterialTheme.typography.titleMedium)
            Text("${s.points.size} observations · ${s.unit}")
            Text("Min ${TrustedHealthDisplay.decimal(s.minimum)} · moyenne ${TrustedHealthDisplay.decimal(s.mean)} · max ${TrustedHealthDisplay.decimal(s.maximum)} ${s.unit}")
            if(s.points.size>=2)MetricTimeline(s,prepared!!.vertices[index],episode,index,selectedTime) { selectedTime=it } else { Text("Une seule mesure disponible.",style=MaterialTheme.typography.bodySmall);if(correct!=null)HealthPointDecision(s.points.single(),correct) }
            selectedTime?.let { selected->
                val point=nearestMetricPoint(s,selected)
                if(Duration.between(point.start,selected).abs()>Duration.ofMinutes(5))Text("Aucune mesure à moins de cinq minutes.",style=MaterialTheme.typography.bodySmall)
                else {
                    val local=point.start.atZone(zone)
                    Text("Point inspecté : ${local.toLocalDate()}\n${local.toLocalTime()}\nUTC${local.offset.id.replace("Z","+00:00")} · ${point.evidence.text}",Modifier.testTag("health-exact-point-$index"))
                    if(point.end>point.start)Text("Fin de l’intervalle : ${point.end.atZone(zone).toOffsetDateTime()}",style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick={source(point.revision)}) { Text("Source du point inspecté") }
                    if(correct!=null)HealthPointDecision(point,correct)
                }
            }
            Text(s.source,style=MaterialTheme.typography.bodySmall)
            TextButton(onClick={source(s.points.first().revision)}) { Text("Vérifier la source · ${metricLabel(s.metric)}") }
            HealthMetricTable(s,zone,source)
        }
        if(episode.attachments.any { it.candidates.size>1 })Text("Certaines mesures correspondent à plusieurs épisodes.")
        TextButton(onClick={showSources=!showSources}) { Text("Enregistrements sources · ${episode.sourceRevisions.size}") }
        if(showSources) {
            Text("Les valeurs originales de chaque source restent consultables.")
            episode.seeds.forEach { seed->val lineage=SourceLineage.of(seed.raw)
                Text(lineage.producer?.let { HealthProducerLabels.known(it) ?: "Autre application" } ?: "Application non renseignée", style=MaterialTheme.typography.bodySmall)
                Text("Appareil : ${seed.raw.provenance.model ?: "non renseigné"}",style=MaterialTheme.typography.bodySmall)
            }
            episode.sourceRevisions.drop(sourcesPage*20).take(20).forEachIndexed { i,id ->
                OutlinedButton(onClick={source(id)},modifier=Modifier.fillMaxWidth()) { Text("Ouvrir l’enregistrement ${sourcesPage*20+i+1}") }
            }
            if(sourcesPage>0)TextButton(onClick={sourcesPage--}) { Text("Sources précédentes") }
            if((sourcesPage+1)*20<episode.sourceRevisions.size)TextButton(onClick={sourcesPage++}) { Text("Sources suivantes") }
        }
        Disclosure("Comment c’est calculé", "health-episode-calculation") {
            Text(episode.explanation,style=MaterialTheme.typography.bodySmall)
            Text("Les graphiques et calculs locaux omettent les mesures écartées. Leurs originaux restent conservés et les résumés de la source ne sont pas réécrits.")
            (episode.identity+episode.identityCandidates).forEach { decision->
                Text("Rapprochement des observations : ${decision.score}/100",style=MaterialTheme.typography.bodySmall)
                decision.factors.forEach { Text("${it.detail} (+${it.points})",style=MaterialTheme.typography.bodySmall) }
                decision.contradictions.forEach { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
            }
            Text("Les éléments prévus, observés, estimés et confirmés des chronologies restent distincts. Une absence de clic ne signifie pas une absence d’effort. Si les données Santé sont indisponibles, le suivi de séance reste conservé. Aucun programme n’est associé sans donnée correspondante.")
            Text("La durée totale inclut les pauses. Les moyennes locales utilisent les observations disponibles, sans pondération par le temps, et sont arrondies à six décimales. Les valeurs manquantes ne sont pas remplacées.")
            Text("Les courbes partagent la même période et le même instant inspecté. Le temps va de gauche à droite ; l’axe vertical va du minimum au maximum. Une coupure marque plus de cinq minutes sans mesure. Quand la courbe est réduite, son enveloppe garde les minima et maxima ; les mesures originales restent conservées dans le tableau. Une concordance temporelle n’établit pas de causalité.")
            Text("Les phases de sommeil et leurs proportions utilisent seulement les données disponibles. Les périodes sans phase restent inconnues ; les arrondis peuvent ne pas totaliser exactement 100 %. Les intervalles source restent distincts, même lorsqu’ils se chevauchent. Variabilité cardiaque, respiration et composants du score ne sont pas reconstitués.")
        }
    }
}

@Composable private fun SleepEpisodeOverview(episode: HealthEpisode,sleep:SleepOverview,source:(String)->Unit) {
    var showTable by rememberSaveable { mutableStateOf(false) }
    var phasePage by rememberSaveable { mutableIntStateOf(0) }
    var selectedPhase by rememberSaveable(episode.id) { mutableStateOf<String?>(null) }
    var inspectedGap by rememberSaveable(episode.id) { mutableStateOf(false) }
    val haptic=LocalHapticFeedback.current
    val allowHaptic=LocalSportHaptics.current
    Text("Ta nuit",style=MaterialTheme.typography.headlineSmall)
    Text("Du coucher au réveil : ${TrustedHealthDisplay.duration(sleep.windowSeconds)}")
    episode.seeds.forEach { s ->
        listOf("DURATION" to "Durée de sommeil Samsung","SLEEP_SCORE" to "Score Samsung").forEach { (field,label) ->
            (s.raw.fields[field] as? JsonObject)?.let { raw -> TrustedHealthDisplay.quantity(s.raw,"fields.$field",raw)?.let { Text("$label : ${it.text}") } }
        }
    }
    sleep.asleepSeconds?.let { Text("Sommeil dans les phases : ${TrustedHealthDisplay.duration(it)}") }
    sleep.awakeSeconds?.let { Text("Éveil dans les phases : ${TrustedHealthDisplay.duration(it)}") }
    sleep.awakenings?.let { Text("Réveils observés : $it") }
    Text("Chronologie des phases",style=MaterialTheme.typography.titleMedium)
    if(sleep.phases.isEmpty())Text("Phases indisponibles pour cette nuit.")
    else {
        val names=(listOf("AWAKE","REM","LIGHT","DEEP")+sleep.phases.map { it.stage }).distinct()
        val chartHeight=(names.size*34).dp
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(90.dp).height(chartHeight),verticalArrangement=Arrangement.SpaceAround) { names.forEach { Text(phaseLabel(it),style=MaterialTheme.typography.bodySmall) } }
            Canvas(Modifier.weight(1f).height(chartHeight).testTag("samsung-sleep-timeline")
                .pointerInput(sleep.phases,episode.start,episode.end,allowHaptic) { detectTapGestures { tap ->
                    val at=episode.start.plusMillis((Duration.between(episode.start,episode.end).toMillis()*(tap.x/size.width).coerceIn(0f,1f)).toLong())
                    val stage=names.getOrNull((tap.y/size.height*names.size).toInt())
                    val phase=sleep.phases.firstOrNull { it.stage==stage && at>=it.start && at<it.end }
                    val next=phase?.let { "${it.revision}:${it.path}" }
                    if(next!=selectedPhase && next!=null && allowHaptic)haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedPhase=next;inspectedGap=phase==null
                } }
                .semantics { contentDescription="Chronologie des phases de sommeil ; intervalles sans couleur non renseignés" }) {
                val total=HealthEpisodes.seconds(episode.start,episode.end).toDouble().coerceAtLeast(.001)
                sleep.phases.forEach { phase ->
                    val row=names.indexOf(phase.stage).takeIf { it>=0 } ?: return@forEach
                    val x=HealthEpisodes.seconds(episode.start,phase.start).toDouble()/total*size.width
                    val w=HealthEpisodes.seconds(phase.start,phase.end).toDouble()/total*size.width
                    drawRoundRect(phaseColor(phase.stage),Offset(x.toFloat(),row*size.height/names.size+4),Size(w.toFloat().coerceAtLeast(1f),size.height/names.size-8),CornerRadius(6.dp.toPx()))
                    if("${phase.revision}:${phase.path}"==selectedPhase)drawLine(Color.White.copy(alpha=.8f),Offset(x.toFloat(),row*size.height/names.size+4),Offset((x+w).toFloat(),row*size.height/names.size+4),2.dp.toPx())
                }
            }
        }
        if(inspectedGap)Text("Phase indisponible à cet instant.",style=MaterialTheme.typography.bodySmall)
        sleep.phases.firstOrNull { "${it.revision}:${it.path}"==selectedPhase }?.let { phase ->
            SignatureSurface(SignatureTone.CALM) {
                Overline("Phase inspectée")
                Text(phaseLabel(phase.stage),style=MaterialTheme.typography.titleLarge)
                Text("${phase.start.atZone(ZoneId.systemDefault()).format(healthExactDate)} → ${phase.end.atZone(ZoneId.systemDefault()).format(healthExactDate)}",style=MaterialTheme.typography.bodySmall)
                Text(TrustedHealthDisplay.duration(HealthEpisodes.seconds(phase.start,phase.end)),style=MaterialTheme.typography.titleMedium)
                TextButton({source(phase.revision)}) {Text("Source de cette phase")}
            }
        }
        sleep.secondsByStage.forEach { (stage,duration) ->
            val percentage=sleep.coveredSeconds?.takeIf { it.signum()>0 }?.let { duration.multiply(BigDecimal(100)).divide(it,1,RoundingMode.HALF_UP) }
            Text("${phaseLabel(stage)} : ${TrustedHealthDisplay.duration(duration)}${percentage?.let { " · ${TrustedHealthDisplay.decimal(it)} % du temps couvert" } ?: ""}")
        }
        TextButton(onClick={showTable=!showTable}) { Text(if(showTable)"Masquer le tableau des phases" else "Tableau des phases · ${sleep.phases.size} intervalles") }
        if(showTable) {
            Text("Début → fin · ${ZoneId.systemDefault()}",style=MaterialTheme.typography.bodySmall)
            sleep.phases.drop(phasePage*20).take(20).forEach { phase->
                Text(phaseLabel(phase.stage),style=MaterialTheme.typography.titleSmall)
                Text("${phase.start.atZone(ZoneId.systemDefault()).toOffsetDateTime()} → ${phase.end.atZone(ZoneId.systemDefault()).toOffsetDateTime()}",style=MaterialTheme.typography.bodySmall)
            }
            if(phasePage>0)TextButton(onClick={phasePage--}) { Text("Phases précédentes") }
            if((phasePage+1)*20<sleep.phases.size)TextButton(onClick={phasePage++}) { Text("Phases suivantes") }
        }
    }
    sleep.warnings.forEach { Text(it,color=MaterialTheme.colorScheme.error) }
}

/** Display-only min/max envelope, at most 400 vertices; original samples remain untouched. */
internal fun nearestMetricPoint(series: EpisodeMetricSeries,at: Instant): EpisodeMetricPoint {
    val points=series.points
    val match=points.binarySearchBy(at) { it.start }
    if(match>=0)return points[match]
    val next=(-match-1).coerceAtMost(points.lastIndex);val previous=(next-1).coerceAtLeast(0)
    return if(Duration.between(points[previous].start,at).abs()<=Duration.between(points[next].start,at).abs())points[previous] else points[next]
}

/** Pure preparation stays on Default; recomposition only reads a bounded drawing envelope. */
internal data class EpisodeDisplayData(val series:List<EpisodeMetricSeries>,val vertices:List<List<EpisodeMetricPoint>>,val sleep:SleepOverview?,val excluded:List<EpisodeMetricPoint>) {
    companion object {
        fun of(episode:HealthEpisode):EpisodeDisplayData {
            val series=HealthEpisodes.series(episode)
            return EpisodeDisplayData(series,series.map { s->
                val all=s.points
                if(all.size<=400)all else all.chunked((all.size+199)/200).flatMap { bucket->
                    listOf(bucket.minBy { it.evidence.normalizedValue!! },bucket.maxBy { it.evidence.normalizedValue!! })
                        .distinctBy { it.id }.sortedBy { it.start }
                }
            },if(episode.kind==HealthEpisodeKind.SLEEP)HealthEpisodes.sleep(episode) else null,episode.attachments.map { it.point }.filter { it.excludedByUser }.distinctBy { it.id }.sortedBy { it.start })
        }
    }
}

@Composable private fun MetricTimeline(series: EpisodeMetricSeries,points:List<EpisodeMetricPoint>,episode: HealthEpisode, index: Int,
    selected: Instant?,select: (Instant)->Unit) {
    val color=MaterialTheme.colorScheme.primary
    val grid=MaterialTheme.colorScheme.outlineVariant
    val haptic=LocalHapticFeedback.current
    val allowHaptic=LocalSportHaptics.current
    var lastPoint by remember(series) { mutableStateOf<String?>(null) }
    fun inspect(fraction: Double) {
        val at=episode.start.plusMillis((Duration.between(episode.start,episode.end).toMillis()*fraction.coerceIn(0.0,1.0)).toLong())
        val point=nearestMetricPoint(series,at)
        if(point.id!=lastPoint) {
            lastPoint=point.id
            if(allowHaptic)haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        select(point.start)
    }
    Canvas(Modifier.fillMaxWidth().height(164.dp).clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.surfaceContainer).testTag("samsung-metric-chart-$index")
        .pointerInput(series,episode.start,episode.end,allowHaptic) { detectTapGestures { tap->
            inspect((tap.x/size.width.coerceAtLeast(1)).toDouble())
        } }
        .pointerInput(series,episode.start,episode.end,allowHaptic) { detectHorizontalDragGestures(onDragStart={ at->inspect((at.x/size.width.coerceAtLeast(1)).toDouble()) }) { change,_->
            change.consume();inspect((change.position.x/size.width.coerceAtLeast(1)).toDouble())
        } }
        .semantics { contentDescription="${metricLabel(series.metric)} dans cet épisode, ${series.points.size} observations, minimum ${series.minimum}, maximum ${series.maximum} ${series.unit}" }) {
        val duration=HealthEpisodes.seconds(episode.start,episode.end).toDouble().coerceAtLeast(.001)
        val min=series.minimum.toDouble();val span=(series.maximum-series.minimum).toDouble().takeIf { it>0 } ?: 1.0
        fun position(p: EpisodeMetricPoint)=Offset((HealthEpisodes.seconds(episode.start,p.start).toDouble()/duration*size.width).toFloat(),
            (size.height-8-((p.evidence.normalizedValue!!.toDouble()-min)/span)*(size.height-16)).toFloat())
        repeat(3) { row -> val y=8f+row*(size.height-16)/2;drawLine(grid.copy(alpha=.5f),Offset(0f,y),Offset(size.width,y),1f) }
        points.forEach { drawCircle(color,2.5.dp.toPx(),position(it)) }
        points.zipWithNext().forEach { (a,b) -> if(Duration.between(a.start,b.start)<=Duration.ofMinutes(5)) drawLine(color,position(a),position(b),3.dp.toPx(),cap=StrokeCap.Round) }
        selected?.let { at->
            val x=(HealthEpisodes.seconds(episode.start,at).toDouble()/duration*size.width).toFloat()
            drawLine(color.copy(alpha=0.5f),Offset(x,0f),Offset(x,size.height),1.dp.toPx())
            val point=nearestMetricPoint(series,at)
            if(Duration.between(point.start,at).abs()<=Duration.ofMinutes(5)) {
                drawCircle(color.copy(alpha=.14f),11.dp.toPx(),position(point));drawCircle(color,5.dp.toPx(),position(point))
            }
        }
    }
    Text("Touche la courbe pour lire une mesure.",style=MaterialTheme.typography.bodySmall)
}

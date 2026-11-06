package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.programmesport.*
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.*
import kotlinx.coroutines.*

private fun interruptionLabel(kind: SessionInterruptionKind)=when(kind) {
    SessionInterruptionKind.TOILETS->"Toilettes";SessionInterruptionKind.WATER->"Remplir la gourde"
    SessionInterruptionKind.MACHINE_WAIT->"Attente machine";SessionInterruptionKind.DISCUSSION->"Discussion / interruption"
    SessionInterruptionKind.TRAVEL->"Déplacement";SessionInterruptionKind.OTHER->"Autre"
}
@Composable internal fun SessionContextControls(vm: AppModel,session: Session,busy: Boolean) {
    var annotate by rememberSaveable(session.id) { mutableStateOf(false) }
    var timeline by rememberSaveable(session.id) { mutableStateOf(false) }
    TextButton(onClick={annotate=true},enabled=!busy) { Text("Noter une interruption (facultatif)") }
    TextButton(onClick={timeline=true}) { Text("Chronologie de cette séance") }
    if(annotate)FormDialog("Noter une interruption",{annotate=false}) {
        Text("Choisis ce qui a interrompu ta séance, si tu le souhaites.")
        SessionInterruptionKind.entries.forEach { kind->OutlinedButton(onClick={vm.annotateInterruption(session.id,kind);annotate=false},enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text(interruptionLabel(kind)) } }
        Disclosure("Comment c’est calculé", "session-interruption-calculation") {
            Text("Cette note distingue une interruption ordinaire d’une cause physiologique. Elle ne valide aucune série.")
        }
    }
    if(timeline) {
        val window=LocalContext.current.healthActivity()?.window
        DisposableEffect(window) {
            val releasePrivacy=HealthWindowPrivacy.acquire(window)
            onDispose { releasePrivacy() }
        }
        val context=remember(session) { SessionHealthContext.of(session,"session:${session.id}",vm.pack.exercises.associate { it.id to it.fr },vm.pack.exercises.associate { it.id to it.type }) }
        val app=LocalContext.current
        val lifecycle=LocalLifecycleOwner.current.lifecycle
        var resume by remember { mutableIntStateOf(0) }
        var observed by remember(context,resume) { mutableStateOf<List<HealthEpisode>>(emptyList()) }
        var error by remember(context,resume) { mutableStateOf<String?>(null) }
        var reading by remember(context,resume) { mutableStateOf(true) }
        DisposableEffect(lifecycle) {
            val observer=LifecycleEventObserver { _,event->if(event==Lifecycle.Event.ON_RESUME)resume++ }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }
        LaunchedEffect(context,resume) {
            try {
                val data=withContext(Dispatchers.IO) { HealthDataFiles.open(app) }
                observed=HealthDataWorkspace.sessionObservations(data,context.start,(context.end ?: Instant.now()).plusNanos(1),ZoneId.systemDefault())
                reading=false
            } catch(c: CancellationException) { throw c }
            catch(t: Throwable) {
                if(ScreenFailures.fatal(t))throw t
                ensureActive();reading=false
                error="Les données Santé sont indisponibles. Ferme puis rouvre la chronologie."
            }
        }
        FormDialog("Chronologie prévu / réalisé",{timeline=false}) {
            if(reading) {LinearProgressIndicator(Modifier.fillMaxWidth());Text("Ouverture de ta chronologie…")}
            error?.let { Text(it) }
            HealthTimelineContent(ActivityTimeline.build(context,observed,Instant.now()))
        }
    }
}
@Composable internal fun HealthTimelineContent(timeline: HealthTimeline, showCalculation: Boolean = true) {
    var showPlan by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val zone=ZoneId.systemDefault()
    SignatureSurface(SignatureTone.CALM) {
        Overline("Chronologie personnelle")
        Text("Le fil de ta séance", style = MaterialTheme.typography.headlineSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TimelineNature.entries.filter { nature -> timeline.items.any { it.nature == nature } }.forEach { nature ->
                val label = when (nature) { TimelineNature.PLANNED -> "Prévu"; TimelineNature.OBSERVED -> "Observé"; TimelineNature.INFERRED -> "Estimé"; TimelineNature.CONFIRMED -> "Confirmé" }
                Text("$label · ${timeline.items.count { it.nature == nature }}", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    timeline.warnings.forEach { Text(it,style=MaterialTheme.typography.bodySmall) }
    TextButton(onClick={showPlan=!showPlan;page=0}) { Text(if(showPlan)"Voir les événements datés" else "Voir les prescriptions prévues") }
    val items=timeline.items.filter { (it.nature==TimelineNature.PLANNED)==showPlan }.let { if(showPlan)it else it.sortedBy { row->row.at } }
    items.drop(page*30).take(30).forEach { row->
        val accent = when (row.nature) {
            TimelineNature.PLANNED -> MaterialTheme.colorScheme.outline
            TimelineNature.OBSERVED -> MaterialTheme.colorScheme.tertiary
            TimelineNature.INFERRED -> MaterialTheme.colorScheme.secondary
            TimelineNature.CONFIRMED -> MaterialTheme.colorScheme.primary
        }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = .22f), MaterialTheme.shapes.large)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when(row.nature) { TimelineNature.PLANNED->"Prévu";TimelineNature.OBSERVED->"Observé";TimelineNature.INFERRED->"Estimé · ${confidenceLabel(row.confidence)}";TimelineNature.CONFIRMED->"Confirmé par toi" },style=MaterialTheme.typography.labelLarge, color = accent)
                Text(row.label, style = MaterialTheme.typography.titleMedium)
                row.at?.let { Text(TrustedHealthDisplay.localTime(it.toString(),zone),style=MaterialTheme.typography.bodySmall) }
                row.end?.let { Text("Jusqu’à ${TrustedHealthDisplay.localTime(it.toString(),zone)}",style=MaterialTheme.typography.bodySmall) }
        row.quantities.forEach { (metric,value)->Text("${when(metric) { "planned_rest"->"Repos prévu";"observed_interval"->"Durée observée";"rest"->"Repos";"sets"->"Séries";"repetitions"->"Répétitions";"load"->"Charge";"pace_low"->"Allure basse prévue";"pace_high"->"Allure haute prévue";"rpe"->"Effort ressenti";else->metricLabel(metric) }} : ${if(value.unit=="s")TrustedHealthDisplay.duration(value.value.toBigDecimal()) else if(value.unit=="s/km")TrustedHealthDisplay.duration(value.value.toBigDecimal())+" / km" else if(value.unit=="count")value.value.replace('.',',') else "${value.value.replace('.',',')} ${value.unit}"}") }
            }
        }
    }
    if(page>0)TextButton(onClick={page--}) { Text("Événements précédents") }
    if((page+1)*30<items.size)TextButton(onClick={page++}) { Text("Événements suivants") }
    if(showCalculation) HealthTimelineCalculation()
}
@Composable private fun HealthTimelineCalculation() {
    Disclosure("Comment c’est calculé", "health-timeline-calculation") {
        Text("Les éléments prévus, observés, estimés et confirmés restent distincts. Une absence de clic ne signifie pas une absence d’effort.")
        Text("Si les données Santé sont indisponibles, le suivi de séance reste conservé dans ton journal. Aucun programme n’est associé sans donnée correspondante.")
    }
}

@Composable internal fun EpisodeProgrammeContext(episode: HealthEpisode, showCalculation: Boolean = true) {
    val app=LocalContext.current.applicationContext as? SportApplication
    var timelines by remember(episode.id) { mutableStateOf<List<HealthTimeline>>(emptyList()) }
    var status by remember(episode.id) { mutableStateOf<String?>(null) }
    var open by rememberSaveable(episode.id) { mutableStateOf(false) }
    LaunchedEffect(episode.id,episode.sourceRevisions) {
        if(app==null)return@LaunchedEffect
        try {
            timelines=withContext(Dispatchers.Default) {
                val rows=withContext(Dispatchers.IO) { app.repo.healthSessionEntries(episode.start.toEpochMilli(),episode.end.toEpochMilli()) }
                val pack=ContentPack.load()
                rows.map { row->SessionHealthContext.of(Codec.json.decodeFromString<Session>(row.payload),row.id,pack.exercises.associate { it.id to it.fr },pack.exercises.associate { it.id to it.type }) }
                    .map { ActivityTimeline.build(it,listOf(episode),Instant.now()) }
            }
        } catch(c: CancellationException) { throw c }
        catch(t: Throwable) { if(ScreenFailures.fatal(t))throw t;status="La chronologie est indisponible." }
    }
    status?.let { Text(it) }
    if(timelines.isNotEmpty()) {
        TextButton(onClick={open=!open}) { Text("Chronologies de séances · ${timelines.size}") }
        if(open) {
            timelines.forEach { timeline->HealthTimelineContent(timeline, showCalculation=false) }
            if(showCalculation) HealthTimelineCalculation()
        }
    }
}

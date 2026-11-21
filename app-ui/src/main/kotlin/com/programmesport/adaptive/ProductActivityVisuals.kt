package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.programmesport.*
import com.programmesport.experience.journal.ActivityOutcome
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.*
import kotlin.math.*

/** The canonical date-only context is explicit; an actual midnight remains a known time. */
internal fun activityDateLabel(activity: Activity): String = com.programmesport.experience.progress.ActivityWhen.label(activity)

/** Canonical contradictions remain visible as activities, but their unresolved values are not totals. */
internal fun activityNeedsReview(activity: Activity) =
    activity.reviewState == ReviewState.TO_REVIEW || activity.conflicts.isNotEmpty()

@Composable internal fun ProductActivityRing(activeDays:Int,totalDays:Int) {
    val color=MaterialTheme.colorScheme.primary;val track=MaterialTheme.colorScheme.outlineVariant
    val motion = rememberSportMotion()
    val portion by animateFloatAsState(activeDays.coerceIn(0, totalDays.coerceAtLeast(0)).toFloat() / totalDays.coerceAtLeast(1),
        animationSpec = if (motion) tween(280) else snap(), label = "activity-ring")
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        Box(contentAlignment=Alignment.Center,modifier=Modifier.size(88.dp).semantics { contentDescription="$activeDays jours avec activité enregistrée sur $totalDays" }) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke=8.dp.toPx();val inset=stroke/2;val diameter=Size(size.width-stroke,size.height-stroke)
                drawArc(track,-90f,360f,false,Offset(inset,inset),diameter,style=Stroke(stroke))
                drawArc(color,-90f,360f*portion,false,Offset(inset,inset),diameter,style=Stroke(stroke, cap = StrokeCap.Round))
            }
            Text("$activeDays/$totalDays",style=MaterialTheme.typography.titleLarge)
        }
        Text("Jours avec une activité\nenregistrée",style=MaterialTheme.typography.bodyMedium)
    }
}

/** Calendar density is a view of journal entries, never an assertion about unrecorded exercise. */
@Composable internal fun ProductActivityCalendar(activities:List<Activity>,from:LocalDate,through:LocalDate) {
    val zone=ZoneId.systemDefault();val first=maxOf(from,through.minusDays(89))
    val counts=remember(activities,zone) { activities.groupingBy { ActivityCivilTime.day(it, zone) }.eachCount() }
    val days=(0..java.time.temporal.ChronoUnit.DAYS.between(first,through)).map(first::plusDays)
    val leading=first.dayOfWeek.value-1;val rows=(leading+days.size+6)/7
    var selected by rememberSaveable(first.toString(),through.toString()) { mutableStateOf(through.toString()) }
    var details by rememberSaveable { mutableStateOf(false) }
    var selectedActivity by rememberSaveable { mutableStateOf<String?>(null) }
    var detailLimit by rememberSaveable(selected) { mutableIntStateOf(20) }
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val color=MaterialTheme.colorScheme.primary;val empty=MaterialTheme.colorScheme.surfaceContainerHighest
    Text("${frDay(first)} → ${frDay(through)} · activités enregistrées",style=MaterialTheme.typography.labelMedium)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceAround) { listOf("L","M","M","J","V","S","D").forEach { Text(it,style=MaterialTheme.typography.labelSmall) } }
    Canvas(Modifier.fillMaxWidth().height((rows*26).dp).testTag("progress-calendar")
        .semantics { contentDescription="Calendrier du ${frDay(first)} au ${frDay(through)}. Parcourir les jours avec les boutons sous le graphique." }
        .pointerInput(first,through) { detectTapGestures { point->
            val column=(point.x/(size.width/7f)).toInt().coerceIn(0,6)
            val row=(point.y/(size.height/rows.toFloat())).toInt().coerceIn(0,rows-1)
            days.getOrNull(row*7+column-leading)?.let {
                if (selected != it.toString() && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selected=it.toString()
            }
        } }) {
        val width=size.width/7;val height=size.height/rows
        days.forEachIndexed { i,day->
            val slot=leading+i;val count=counts[day] ?: 0
            val top=Offset(slot%7*width+3,slot/7*height+3);val cell=Size(width-6,height-6)
            drawRoundRect(if(count==0)empty else color.copy(alpha=(.35f+count*.16f).coerceAtMost(1f)),top,cell,androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
            if(day.toString()==selected)drawRoundRect(color,top,cell,androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),style=Stroke(2.dp.toPx()))
        }
    }
    val day=LocalDate.parse(selected)
    Text("${frDay(day)} · ${recorded(counts[day] ?: 0)}",style=MaterialTheme.typography.bodyMedium,modifier=Modifier.testTag("calendar-exact-day"))
    Row {
        TextButton({selected=day.minusDays(1).toString()},enabled=day>first) { Text("Jour précédent") }
        TextButton({selected=day.plusDays(1).toString()},enabled=day<through) { Text("Jour suivant") }
    }
    val dayActivities = remember(activities, selected, zone) { activities.filter { ActivityCivilTime.day(it, zone) == day }.sortedByDescending { it.at } }
    TextButton({ details = true }, enabled = dayActivities.isNotEmpty(), modifier = Modifier.testTag("calendar-day-details")) { Text("Explorer cette journée") }
    if(first>from)Text("Le calendrier montre les 90 derniers jours de cette période. Les totaux ci-dessus portent sur toute la période.",style=MaterialTheme.typography.bodySmall)
    if (details) FormDialog("Activités du ${frDay(day)}", { details = false }) {
        Text(recorded(dayActivities.size), style = MaterialTheme.typography.titleMedium)
        dayActivities.take(detailLimit).forEach { activity ->
            Surface(onClick = { selectedActivity = activity.id }, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().testTag("calendar-activity-${activity.id}")) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(sportName(activity.sport), style = MaterialTheme.typography.titleLarge)
                    Text(activityDateLabel(activity), Modifier.testTag("calendar-activity-time-${activity.id}"), style = MaterialTheme.typography.bodySmall)
                    Text(listOfNotNull(activity.duration?.let { "${HumanDuration.seconds(it.toLong())}" }, activity.distanceM?.let { "${number(it / 1000)} km" },
                        activity.rpe?.let { "RPE ${number(it)}" }).joinToString(" · ").ifBlank { "Durée, distance et RPE non renseignés" })
                    Text(contextLabel(activity.context), style = MaterialTheme.typography.labelLarge)
                    activity.notes?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text(activity.sources.joinToString(" · ") { it.name }.ifBlank { "Source non renseignée" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (detailLimit < dayActivities.size) TextButton({ detailLimit += 20 }) { Text("Afficher 20 activités de plus") }
    }
    selectedActivity?.let { id -> activities.firstOrNull { it.id == id }?.let { activity ->
        ActivityRecordDetails(activity, dismiss = { selectedActivity = null })
    } }
}

@Composable internal fun ProductSportDistribution(activities: List<Activity>) {
    val counts = activities.groupingBy { it.sport }.eachCount().entries.sortedByDescending { it.value }
    val maximum = counts.maxOfOrNull { it.value } ?: return
    var inspected by rememberSaveable { mutableStateOf<String?>(null) }
    counts.forEach { (sport, count) ->
        Card(onClick = { inspected = if (inspected == sport) null else sport }, shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(sportName(sport), style = MaterialTheme.typography.titleMedium)
                    Text(if (count > 1) "$count activités" else "$count activité", style = MaterialTheme.typography.labelLarge)
                }
                LinearProgressIndicator(progress = { count.toFloat() / maximum }, modifier = Modifier.fillMaxWidth(), drawStopIndicator = {})
                if (inspected == sport) {
                    val records = activities.filter { it.sport == sport }
                    val durations = records.filterNot(::activityNeedsReview).mapNotNull { it.duration }
                    val missingDurations = records.count { !activityNeedsReview(it) && it.duration == null }
                    val toReview = records.count(::activityNeedsReview)
                    Text("${number(count * 100.0 / activities.size)} % des activités enregistrées", style = MaterialTheme.typography.bodyMedium)
                    Text(if (durations.isEmpty()) {
                        if (toReview > 0) "Volume indisponible · durées à relire" else "Durée non renseignée"
                    } else "${HumanDuration.seconds(durations.sumOf { it.toLong() })} renseignées", style = MaterialTheme.typography.bodyMedium)
                    if (missingDurations > 0) Text("$missingDurations activité${if (missingDurations > 1) "s" else ""} sans durée", style = MaterialTheme.typography.bodySmall)
                    if (toReview > 0) Text("$toReview activité${if (toReview > 1) "s" else ""} à relire · durées exclues du volume",
                        Modifier.testTag("sport-distribution-review-$sport"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                    records.maxByOrNull { it.at }?.let { Text("Dernière activité · ${activityDateLabel(it)}", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
    Text("Touche un sport pour son détail. La répartition compte les activités enregistrées, indépendamment de leur durée et de leur intensité.", style = MaterialTheme.typography.bodySmall)
}


@Composable
internal fun ActivityCourseSummary(activity: Activity) {
    val ref = activity.course ?: return
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as SportApplication
    val label by produceState<String?>(null, ref) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            app.repo.sportSnapshot(app.sessionPack).engagements.firstOrNull { it.id == ref.engagementId }?.let {
                "${it.label} · ${java.time.Instant.ofEpochMilli(ref.occurrenceDay).atZone(java.time.ZoneId.of(it.zoneId)).toLocalDate()}"
            } ?: "Cours conservé dans le journal"
        }
    }
    Text("Cours associé : ${label ?: "lecture…"}", Modifier.testTag("activity-course-summary"), style = MaterialTheme.typography.bodyMedium)
}

/** Read the existing journal fact. No imported, declared or calculated field is completed. */
@Composable internal fun ActivityRecordDetails(activity: Activity, pack: Pack? = null,
    onCorrect: ((Activity) -> Unit)? = null, onRemove: (() -> Unit)? = null,
    onOpenTrace: ((String) -> Unit)? = null, onRestoreTrace: (() -> Unit)? = null,
    onStartPlanned: (() -> Unit)? = null, dismiss: () -> Unit) {
    if(activity.sources.any { it.recordId?.startsWith("outdoor:")==true }) {
        val navigation=LocalActivityRecordNavigation.current
        OutdoorActivityRecordHost(activity,
            onCorrect ?: navigation?.let { owner -> {fresh:Activity -> dismiss();owner.correct(fresh)} },
            onRemove ?: navigation?.let { owner -> {owner.remove(activity,dismiss)} },
            onOpenTrace ?: navigation?.let { owner -> {id:String -> owner.openTrace(activity,id,dismiss)} },
            onRestoreTrace ?: navigation?.let { owner -> {dismiss();owner.restoreTrace(activity)} },dismiss,
            onGhostReplay=navigation?.ghostReplay?.let { open -> {plan:GhostReplayPlan -> open(activity,plan,dismiss)} })
        return
    }
    val navigation=LocalActivityRecordNavigation.current
    val remove=onRemove ?: navigation?.let { owner -> { owner.remove(activity,dismiss) } }
    var confirmingRemove by rememberSaveable(activity.id) { mutableStateOf(false) }
    var seriesLimit by rememberSaveable(activity.id) { mutableIntStateOf(30) }
    var diagnostic by rememberSaveable(activity.id) { mutableStateOf(false) }
    val stamp = activityDateLabel(activity)
    FormDialog("Séance et sources", dismiss) {
        ActivityCourseSummary(activity)
        SignatureSurface(SignatureTone.CALM, Modifier.testTag("activity-record-details")) {
            if(activity.state==ActivityState.PLANNED && activity.targets.isNotEmpty() && onStartPlanned!=null) {
                Text("Cette séance est prévue, pas réalisée. L’aperçu conserve ses charges et ses repos.")
                Button(onStartPlanned,Modifier.fillMaxWidth().testTag("activity-start-planned")) { Text("Voir la séance prévue") }
            }
            Overline("Activité " + (ActivityOutcome.of(activity.state.name)?.labelFr ?: ActivityFacts.sentenceFr(activity.state)))
            if (activity.corrected) Text("Corrigée après enregistrement", Modifier.testTag("activity-record-corrected"), style = MaterialTheme.typography.labelLarge)
            Text(sportName(activity.sport), style=MaterialTheme.typography.headlineLarge)
            Text(stamp, Modifier.testTag("activity-record-time"), style=MaterialTheme.typography.titleMedium)
            Text(listOf(contextLabel(activity.context), ActivityCivilTime.context(activity)).filter { it.isNotBlank() }.joinToString(" · "), style=MaterialTheme.typography.bodyMedium)
        }
        remove?.let {
            OutlinedButton({confirmingRemove=true},Modifier.fillMaxWidth().testTag("activity-record-delete")) {Text("Supprimer cette séance")}
        }
        val facts = listOf(
            (if (activity.activeDuration != null || activity.effortContinuity != EffortContinuity.PAR_DEFAULT) "Temps écoulé · pauses comprises" else "Durée") to (activity.duration?.let { "${HumanDuration.seconds(it.toLong())} · $it secondes" } ?: "Non renseignée"),
            "Distance" to (activity.distanceM?.let { "${number(it/1000)} km · ${number(it)} m" } ?: "Non renseignée"),
            "Effort déclaré" to (activity.rpe?.let { "RPE ${number(it)} / 10" } ?: "Non renseigné"),
            "Charge portée" to (activity.carriedKg?.let { "${number(it)} kg" } ?: "Non renseignée"),
        )
        // Inspiration Samsung Health (recette S21+) : grille de cartes, étiquette colorée par famille, valeur en avant.
        val scheme = MaterialTheme.colorScheme
        val tones = listOf(scheme.primary, scheme.tertiary, scheme.error, scheme.secondary)
        facts.withIndex().chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (index, fact) ->
                    val (label, value) = fact
                    Surface(Modifier.weight(1f).testTag("activity-record-fact-$index"), shape = RoundedCornerShape(20.dp), color = scheme.surfaceContainerLow) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = tones[index % tones.size])
                            Text(value, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        val paceSeconds = activity.distanceM?.takeIf { it >= 200 }?.let { d -> (activity.activeDuration?.toDouble() ?: activity.duration?.toDouble())?.let { it / (d / 1000) } }
        if (paceSeconds != null && paceSeconds in 120.0..1800.0) {
            Surface(Modifier.fillMaxWidth().testTag("activity-record-pace"), shape = RoundedCornerShape(20.dp), color = scheme.surfaceContainerLow) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Allure moyenne", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                    Text("${paceSeconds.toInt() / 60}'${"%02d".format(paceSeconds.toInt() % 60)}\" /km", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        if (activity.activeDuration != null || activity.effortContinuity != EffortContinuity.PAR_DEFAULT) {
            Column(Modifier.testTag("activity-record-active-duration"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Durée active mesurée", style = MaterialTheme.typography.labelMedium)
                Text(activity.activeDuration?.let { HumanDuration.seconds(it) } ?: "Non documentée")
                Text(ActiveDuration.verdict(activity).reason, style = MaterialTheme.typography.bodySmall)
            }
        }
        if(activity.reviewState==ReviewState.TO_REVIEW || activity.conflicts.isNotEmpty()) Text("Activité à relire : certaines données demandent une vérification.",color=MaterialTheme.colorScheme.tertiary)
        activity.notes?.takeIf { it.isNotBlank() }?.let { SectionHeader("Ta note"); Text(it) }
        if (activity.sets.isNotEmpty()) {
            SectionHeader("${activity.sets.size} séries enregistrées")
            activity.sets.take(seriesLimit).forEach { set ->
                Surface(Modifier.fillMaxWidth().testTag("activity-record-set-${set.id}"), shape=RoundedCornerShape(22.dp), color=MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                        val exercise = pack?.exercises?.firstOrNull { it.id==set.exercise }
                        Text(exercise?.fr ?: "Mouvement enregistré",style=MaterialTheme.typography.titleMedium)
                        Text("Série ${set.ordinal} · ${when(set.block) { Block.WARMUP -> "Échauffement"; Block.MAIN -> "Travail principal"; Block.CORE -> "Tronc"; Block.MOBILITY -> "Mobilité"; Block.COOLDOWN -> "Retour au calme" }}",style=MaterialTheme.typography.labelLarge)
                        Text(set.load.label() + if(set.perSide) " · par côté" else "")
                        Text(listOfNotNull(set.reps?.let { "$it rép." },set.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },set.distanceM?.let { "${number(it)} m" }).joinToString(" · ").ifBlank { "Résultat non renseigné" },style=MaterialTheme.typography.bodyLarge)
                        Text("RIR : ${set.rir?.toString() ?: "inconnu"} · RPE : ${set.rpe?.let(::number) ?: "inconnu"}",style=MaterialTheme.typography.bodySmall)
                        Text("Repos réel : ${set.realRest?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SPORT_REST) } ?: "inconnu"} · technique : ${when(set.techniqueOk) { true -> "confirmée"; false -> "non confirmée"; null -> "inconnue" }}",style=MaterialTheme.typography.bodySmall)
                        Text(contextLabel(set.context),style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if(seriesLimit<activity.sets.size) Secondary("Afficher 30 séries de plus") {seriesLimit+=30}
        }
        SectionHeader("Provenance")
        if(activity.sources.isEmpty()) Empty("Source non renseignée dans cette activité.")
        activity.sources.forEach { source ->
            Text(source.name,style=MaterialTheme.typography.titleMedium)
            Text(when(source.origin) { Origin.MEASURED -> "Mesuré"; Origin.MANUAL -> "Déclaré"; Origin.ASSISTANT -> "Déclaré via l’Assistant"; Origin.IMPORTED -> "Importé"; Origin.ESTIMATED -> "Estimé"; Origin.CALCULATED -> "Calculé" },style=MaterialTheme.typography.labelLarge)
            Empty("Datation de la source : ${date(source.at)}")
        }
        if(activity.fieldSources.isNotEmpty()) {
            SectionHeader("Source par donnée")
            activity.fieldSources.forEach { (field, source) ->
                Text("${when(field) { "duration" -> "Temps écoulé"; "activeDuration" -> "Durée active mesurée"; "effortContinuity" -> "Continuité documentée"; "distanceM" -> "Distance"; "rpe" -> "Effort"; "carriedKg" -> "Charge portée"; else -> "Donnée enregistrée" }} · ${source.name}")
            }
        }
        TextButton({diagnostic=!diagnostic},Modifier.testTag("activity-record-diagnostic")) {Text(if(diagnostic) "Masquer Sources et diagnostic" else "Sources et diagnostic")}
        if(diagnostic) {
            Empty("Référence locale : ${activity.id}")
            activity.sources.forEach { source -> source.recordId?.let { Empty("${source.name} · $it") } }
            activity.fieldSources.forEach { (field,source) -> Empty("Champ $field · ${source.name} · ${source.origin}") }
            activity.rawObservationIds.forEach { Empty("Observation d’origine : $it") }
            activity.conflicts.forEach { (field,values) -> Empty("Valeurs en conflit pour $field : ${values.joinToString { number(it) }}") }
        }
    }
    if(confirmingRemove && remove!=null)Confirm("Supprimer cette séance ?",
        "Elle quitte l’historique affiché et les calculs. Les autres séances et les objectifs restent conservés.",
        "Supprimer", {confirmingRemove=false}) {confirmingRemove=false;remove()}
}

private val FR_DAY = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.FRANCE)
/** « 17 juil. 2026 », jamais « 2026-07-17 ». */
internal fun frDay(d: LocalDate): String = FR_DAY.format(d)
/** « aucune activité enregistrée », « 1 activité enregistrée », « 3 activités enregistrées ». */
internal fun recorded(n: Int): String = when (n) { 0 -> "aucune activité enregistrée"; 1 -> "1 activité enregistrée"; else -> "$n activités enregistrées" }

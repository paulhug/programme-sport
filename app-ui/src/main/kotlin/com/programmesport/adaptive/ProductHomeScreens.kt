package com.programmesport.adaptive

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.programmesport.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.encodeToString

@Composable internal fun ActivityWeekSummary(activities: List<Activity>, open: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val week = remember(activities, today) {
        activities.filter { it.state == ActivityState.COMPLETED &&
            Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() in today.minusDays(6)..today }
    }
    val verified = week.filterNot(::activityNeedsReview)
    val known = verified.mapNotNull { it.duration }
    val toReview = week.size - verified.size
    ProductHero("Vos 7 derniers jours", if (week.isEmpty()) "Chaque mouvement compte" else "${week.size} activités réalisées") {
        val activeDays=week.map { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.distinct().size
        if(week.isNotEmpty()) SignatureWeekMetrics(known.takeIf { it.isNotEmpty() }?.sum()?.div(60), activeDays, expanded)
        else Text("Vos activités enregistrées apparaîtront ici.",style=MaterialTheme.typography.bodyMedium)
        val points = (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val records = week.filter { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() == day }
            val durations = records.filterNot(::activityNeedsReview).mapNotNull { it.duration }
            val uncertain = records.count(::activityNeedsReview)
            ProductChartPoint(day.toString(), day.format(DateTimeFormatter.ofPattern("EEE d", Locale.FRENCH)),
                durations.takeIf { it.isNotEmpty() }?.sum()?.div(60.0),
                (if (durations.isEmpty()) "Aucune durée vérifiable renseignée" else "${HumanDuration.seconds(durations.sumOf { it.toLong() })} · ${records.size} activités") +
                    if (uncertain > 0) " · $uncertain à relire, exclues du volume" else "")
        }
        if(expanded && week.isNotEmpty()) {
            if(known.isNotEmpty()) ProductChart(points,"min",bars=true,tag="week-activity-chart")
        }
        if (toReview > 0) Text("$toReview activités à relire ; leurs durées sont exclues du volume. Les sources restent dans le journal.", style = MaterialTheme.typography.bodySmall)
        if (known.size != verified.size) Text("${verified.size - known.size} activités sans durée ; elles restent dans le journal.", style = MaterialTheme.typography.bodySmall)
        Row {
            if(week.isNotEmpty()) TextButton({expanded=!expanded},Modifier.testTag("today-week-expand")) { Text(if(expanded)"Replier la semaine" else "Voir les 7 jours") }
            TextButton(open,Modifier.testTag("today-week-details")) { Text("Explorer mes progrès") }
        }
    }
}

@Composable internal fun TodayContext(state: Snapshot, navigate: (String) -> Unit, assistant: (String) -> Unit) {
    val latest = state.activities.filter { it.state == ActivityState.COMPLETED }.maxByOrNull { it.at }
    if ("recent" in state.settings.homeSections && latest != null) {
        SectionHeader("Dernière activité")
        val duration = if (activityNeedsReview(latest)) "données à relire" else
            latest.duration?.let { "${HumanDuration.seconds(it.toLong())}" } ?: "durée non renseignée"
        ListRow("", sports[latest.sport] ?: latest.sport, "${activityDateLabel(latest)} · $duration",
            icon = SportIcons.Progress) { navigate("progress") }
    }
    if ("trajectory" in state.settings.homeSections) {
        val goals = state.goals.filter(Coach::active)
        SectionHeader("Votre cap")
        ListRow("", goals.firstOrNull()?.name ?: "Construire ma trajectoire",
            if (goals.isEmpty()) "Des objectifs adaptés à votre point de départ" else "${goals.size} objectifs suivis ensemble",
            icon = SportIcons.Goals) { navigate("coach") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TrainingDestination("Entraînement", "Programmes, exercices et Outdoor", SportIcons.Programs, Modifier.weight(1f)) { navigate("training") }
        TrainingDestination("Santé", "Tendances et historique", SportIcons.Body, Modifier.weight(1f)) { navigate("health") }
    }
    TextButton({ assistant("Pourquoi cette séance aujourd’hui ?") }) { Text("Comprendre ma prochaine séance") }
}

/** Session first, then its trajectory; discovery remains a separate, compact visual atlas. */
@Composable internal fun TrainingHomeScreen(vm: AppModel, state: Snapshot, preview: (Plan) -> Unit,
    navigate: (String) -> Unit, history: () -> Unit, activity: () -> Unit, calibration: () -> Unit) {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60000); tick = System.currentTimeMillis() } }
    val calculation = computed(state.entries, tick / 60000) { Coach.build(vm.pack, state.input(vm.pack), state.tests, tick, false) }
    val report = calculation.value
    var why by rememberSaveable { mutableStateOf(false) }
    val motion = rememberSportMotion()
    Page("Entraînement", "Une trajectoire vivante. À votre rythme.") {
        val next = report?.sessions?.firstOrNull()
        SignatureSurface(SignatureTone.WARM, Modifier.testTag("training-next-session")) {
            Overline("PROCHAINE SÉANCE")
            Text(next?.plan?.name ?: "Votre point de départ", style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold)
            if (next != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Metric(next.estimatedMinutes.toString(), "min")
                    IntensityBadge(next.intensity)
                }
                Text(next.goals.joinToString { it.name }.ifBlank { "Entretien général" }, style = MaterialTheme.typography.bodyLarge)
                WideButton("Voir et commencer la séance") { preview(next.plan) }
                TextButton({ why = !why }, Modifier.testTag("training-why")) { Text("Pourquoi cette séance ?") }
                AnimatedVisibility(why,
                    enter = if (motion) fadeIn() + expandVertically() else EnterTransition.None,
                    exit = if (motion) fadeOut() + shrinkVertically() else ExitTransition.None) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        next.plan.reasons.forEach { reason ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("•", style = MaterialTheme.typography.bodyMedium)
                                Text(reason, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else if (calculation.error != null) {
                Text(calculation.error!!, style = MaterialTheme.typography.bodyMedium)
                TextButton({ tick = System.currentTimeMillis() + 60000 }) { Text("Réessayer le calcul") }
            } else if (report == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else {
                Text("Vos objectifs et vos repères construisent les premières séances.", style = MaterialTheme.typography.bodyLarge)
                WideButton("Choisir mes objectifs") { navigate("coach") }
            }
        }
        if ((report?.sessions?.size ?: 0) > 1) {
            SectionHeader("Votre trajectoire", trailing = { TextButton({ navigate("coach") }) { Text("Tout voir") } })
            Text("L’ordre évolue avec le réalisé et votre récupération.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.fillMaxWidth().then(if (motion) Modifier.animateContentSize() else Modifier), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report!!.sessions.drop(1).take(4).forEachIndexed { index, session ->
                    Card(onClick = { preview(session.plan) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text("${index + 2}", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.titleMedium)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(session.plan.name, style = MaterialTheme.typography.titleMedium)
                                Text("${HumanDuration.minutes(session.estimatedMinutes.toLong())} · ${session.intensity}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("→", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
        SectionHeader("Explorer l’entraînement")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TrainingDestination("Programmes", "Adaptatif, course et objectifs", SportIcons.Programs, Modifier.weight(1f)) { navigate("programs") }
            TrainingDestination("Outdoor", "Boucle, A → B et trek", SportIcons.Routes, Modifier.weight(1f)) { navigate("routes") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TrainingDestination("Bibliothèque d’exercices", "Technique, repères et matériel", SportIcons.Library, Modifier.weight(1f)) { navigate("exercises") }
            TrainingDestination("Composer une séance", "Exercices, séries, charges et repos", SportIcons.Edit, Modifier.weight(1f)) { navigate("builder") }
        }
        ListRow("", "Programme de course adaptatif", "Une progression guidée, sans semaine à rattraper", icon = SportIcons.Programs) { navigate("running-program") }
        ListRow("", "Enregistrer une activité libre", "Garder aussi les séances partielles", icon = SportIcons.Today, onClick = activity)
        SectionHeader("Votre espace sportif")
        ListRow("", "Historique des séances", "Résultats, corrections et séances à reprendre", icon = SportIcons.Archive, onClick = history)
        ListRow("", "Objectifs et trajectoire", "Plusieurs objectifs, une même progression", icon = SportIcons.Goals) { navigate("coach") }
        ListRow("", "Tests physiques", "Course, force et qualités", icon = SportIcons.Tests) { navigate("tests") }
        ListRow("", "Prendre des repères sur un exercice", "Une séance sous-maximale guidée", icon = SportIcons.Tests, onClick = calibration)
        ListRow("", "Matériel et charges", "Vos équipements disponibles", icon = SportIcons.Settings) { navigate("equipment") }
        ListRow("", "Douleurs et restrictions", "Carte corporelle et adaptations", icon = SportIcons.Body) { navigate("body") }
    }
}

@Composable
internal fun TrainingDestination(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Icon(icon, null, Modifier.padding(10.dp).size(24.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable internal fun HomePersonalization(vm: AppModel, state: Snapshot) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton({ open = !open }, Modifier.testTag("home-personalize")) { Text("Personnaliser Aujourd’hui") }
    if (open) {
        Text("La prochaine séance reste accessible. Choisissez vos autres repères.", style = MaterialTheme.typography.bodySmall)
        listOf("week" to "Ma semaine", "recent" to "Dernière activité", "trajectory" to "Mes objectifs").forEach { (id, label) ->
            val enabled = id in state.settings.homeSections
            Row {
                Checkbox(enabled, { checked ->
                    val sections = if (checked) (state.settings.homeSections + id).distinct() else state.settings.homeSections - id
                    vm.save("settings", "preferences", Codec.json.encodeToString(state.settings.copy(homeSections = sections)))
                })
                Text(label, Modifier.padding(top = 12.dp))
            }
        }
    }
}

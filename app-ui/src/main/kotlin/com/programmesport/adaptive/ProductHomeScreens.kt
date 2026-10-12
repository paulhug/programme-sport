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

private fun weekHeadline(week: List<Activity>): String {
    val completed = week.count { ActivityFacts.isCompleted(it) }
    if (completed == week.size) return "${week.size} activités réalisées"
    val partial = week.size - completed
    return if (completed == 0) "$partial partielle${if (partial > 1) "s" else ""}"
    else "$completed réalisée${if (completed > 1) "s" else ""} · $partial partielle${if (partial > 1) "s" else ""}"
}

@Composable internal fun ActivityWeekSummary(activities: List<Activity>, open: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val week = remember(activities, today) {
        activities.filter { ActivityFacts.isObserved(it) &&
            Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() in today.minusDays(6)..today }
    }
    val verified = week.filterNot(::activityNeedsReview)
    val known = verified.mapNotNull { it.duration }
    val toReview = week.size - verified.size
        ProductHero("Vos 7 derniers jours", if (week.isEmpty()) "Chaque mouvement compte" else weekHeadline(week)) {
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
    val latest = state.activities.filter { ActivityFacts.isObserved(it) }.maxByOrNull { it.at }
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

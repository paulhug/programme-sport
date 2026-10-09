package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Overview reflects recorded work, then opens the existing analytical domain for each card. */
@Composable internal fun ProgressHomeScreen(state: Snapshot, pack: Pack, history: () -> Unit,
    section: (String) -> Unit, exercise: (String) -> Unit, newGoal: () -> Unit, editGoal: (Goal) -> Unit,
    tests: () -> Unit) {
    var period by rememberSaveable { mutableStateOf(ProductPeriod.MONTH) }
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val today = LocalDate.now(zone)
    val first = state.activities.minOfOrNull { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
    val start = period.start(today, first)
    val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
    val completed = state.activities.filter { it.state == ActivityState.COMPLETED && it.at in from..now }
    val knownDurations = completed.filterNot(::activityNeedsReview).mapNotNull { it.duration }
    val missingDurations = completed.count { !activityNeedsReview(it) && it.duration == null }
    val toReview = completed.count(::activityNeedsReview)
    val minutes = knownDurations.sumOf { it.toLong() } / 60
    val days = completed.map { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.distinct().size
    val run = remember(state.activities) { EnduranceProgress.build(state.activities, "run", now) }
    val strength = completed.flatMap { it.sets }.filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
    val ids = strength.map { it.exercise }.distinct()
    Page("Progrès", "Lire le chemin parcouru. Choisir la suite.") {
        ProductPeriods(period) { period = it }
        SignatureSurface(SignatureTone.AURORA) {
            Overline("${start.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH))} → ${today.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH))}")
            Text(if (completed.isEmpty()) "Votre histoire commence ici." else "${completed.size} activités réalisées",
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                if (knownDurations.isNotEmpty()) Metric(HumanDuration.seconds(knownDurations.sumOf { it.toLong() }), "renseignées", modifier = Modifier.weight(1f))
                Metric(days.toString(), "jours actifs", modifier = Modifier.weight(1f))
            }
            if (missingDurations > 0) Text("$missingDurations activité${if (missingDurations > 1) "s" else ""} sans durée renseignée.",
                style = MaterialTheme.typography.bodySmall)
            if (toReview > 0) Text("$toReview activité${if (toReview > 1) "s" else ""} à relire · durées exclues du volume.",
                Modifier.testTag("progress-volume-review"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            TextButton(history, Modifier.testTag("progress-history")) { Text("Explorer tout l’historique →") }
        }
        SectionHeader("Endurance", trailing = { TextButton({ section("endurance") }, Modifier.testTag("endurance-progress")) { Text("Comparer") } })
        if (run.latest == null) {
            ListRow("", "Votre prochain repère de course", "Distance, allure et comparaisons après une activité enregistrée", icon = SportIcons.Progress) { section("endurance") }
        } else {
            val latest = run.latest!!
            Card(onClick = { section("endurance") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Dernière course", style = MaterialTheme.typography.titleMedium)
                        Text("→", style = MaterialTheme.typography.titleLarge)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Metric(latest.distanceM?.let { number(it / 1000) } ?: "—", "km", modifier = Modifier.weight(1f))
                        Metric(endurancePace(latest.paceSecondsPerKm), "allure", modifier = Modifier.weight(1f))
                    }
                    state.activities.firstOrNull { it.id == latest.activity }?.let {
                        Text(activityDateLabel(it), Modifier.testTag("progress-latest-activity-time"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (latest.reviewRequired) Text("Activité à relire · valeurs exclues des comparaisons", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.testTag("progress-latest-activity-review"))
                    HorizontalDivider()
                    Text("Meilleure comparable", style = MaterialTheme.typography.labelLarge)
                    Text(run.fastestHistorical?.paceSecondsPerKm?.let(::endurancePace) ?: "Aucune comparaison disponible",
                        style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text("Même distance ±5 %, contexte comparable", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        SectionHeader("Force et technique", trailing = { TextButton({ section("exercise") }, Modifier.testTag("exercise-progress")) { Text("Par exercice") } })
        if (ids.isEmpty()) ListRow("", "Historique par exercice", "Charges, répétitions, marge et contexte", icon = SportIcons.Library) { section("exercise") }
        ids.take(4).forEach { id ->
            val title = pack.exercises.firstOrNull { it.id == id }?.fr ?: id
            ListRow("", title, "${strength.count { it.exercise == id }} séries sur la période", icon = SportIcons.Library) { exercise(id) }
        }
        SectionHeader("Vos objectifs", trailing = { TextButton(newGoal) { Text("Ajouter") } })
        val goals = state.goals.filter(Coach::active).sortedByDescending { it.priority }
        if (goals.isEmpty()) EmptyState(SportIcons.Goals, "Choisir ce qui compte", "Un cap donne du sens à vos prochains repères.", "Ajouter un objectif", newGoal)
        goals.take(3).forEach { goal ->
            ListRow("", goal.name,
                listOfNotNull(goal.target?.let { "Cible ${number(it)} ${goal.unit}" }, goal.deadline?.let { "Échéance ${date(it).substringBefore(" ·")}" }).joinToString(" · "),
                icon = SportIcons.Goals) { editGoal(goal) }
        }
        ListRow("", "Tous mes objectifs et mesures", "Historique, projections et corrections", icon = SportIcons.Goals) { section("overview") }
        SectionHeader("Explorer vos dimensions")
        ListRow("", "Forme et capacités", "Corps · cardio · force · endurance · souplesse", icon = SportIcons.Progress,
            modifier = Modifier.testTag("capacities-progress")) { section("capacities") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TrainingDestination("Évolution corporelle", "Mesures déclarées et corrections", SportIcons.Body, Modifier.weight(1f)) { section("body") }
            TrainingDestination("Tests et records", "Protocoles et résultats mesurés", SportIcons.Tests, Modifier.weight(1f), tests)
        }
        ListRow("", "Qualités et équilibre", "Expositions, historique et modèle explicable", modifier = Modifier.testTag("quality-progress"), icon = SportIcons.Progress) { section("quality") }
        if (completed.isNotEmpty()) {
            SectionHeader("Votre rythme")
            Text("Les jours enregistrés, sans objectif de série ni séance à rattraper.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            ProductActivityCalendar(completed, start, today)
            SectionHeader("Vos sports sur la période")
            ProductSportDistribution(completed)
            SectionHeader("Activités par semaine")
            val byWeek = completed.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate().with(java.time.DayOfWeek.MONDAY) }
            // Une semaine sans activité enregistrée compte zéro : elle reste dans le graphe et le tableau.
            val weeks = generateSequence(byWeek.keys.min()) { it.plusWeeks(1) }.takeWhile { it <= byWeek.keys.max() }.toList()
            ProductChart(weeks.map { week -> val count = byWeek[week].orEmpty().size
                ProductChartPoint(week.toString(), week.format(DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)),
                count.toDouble(), if (count == 1) "1 activité enregistrée" else "$count activités enregistrées", week.atStartOfDay(zone).toInstant().toEpochMilli()) },
                "activités / semaine", bars = true, tag = "progress-consistency")
        }
    }
}

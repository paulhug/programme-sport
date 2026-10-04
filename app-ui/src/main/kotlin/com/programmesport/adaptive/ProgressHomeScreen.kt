package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    val minutes = completed.mapNotNull { it.duration?.takeIf { seconds -> seconds > 0 } }.sum() / 60
    val days = completed.map { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.distinct().size
    Page("Progrès", "Ce qui évolue, à partir de votre réalisé") {
        ProductPeriods(period) { period = it }
        ProductHero("$start → $today", "${completed.size} activités réalisées") {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Metric(minutes.toString(), "min renseignées")
                Metric(days.toString(), "jours actifs")
            }
            Text("Le journal sportif et les archives Santé gardent leurs sources distinctes.", style = MaterialTheme.typography.bodySmall)
            TextButton(history, Modifier.testTag("progress-history")) { Text("Explorer tout l’historique") }
        }
        val run = remember(state.activities) { EnduranceProgress.build(state.activities, "run", now) }
        SectionHeader("Endurance", trailing = { TextButton({ section("endurance") }, Modifier.testTag("endurance-progress")) { Text("Comparer") } })
        if (run.latest == null) Empty("Votre prochaine course enregistrée donnera un premier repère.")
        else {
            val latest = run.latest!!
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryTile("Dernière course", latest.distanceM?.let { number(it / 1000) } ?: "—", "km",
                    "${date(latest.at)} · ${endurancePace(latest.paceSecondsPerKm)}", Modifier.weight(1f)) { section("endurance") }
                SummaryTile("Meilleure comparable", run.fastestHistorical?.paceSecondsPerKm?.let(::endurancePace) ?: "—", null,
                    "Même distance ±5 %, contexte comparable", Modifier.weight(1f)) { section("endurance") }
            }
        }
        val strength = completed.flatMap { it.sets }.filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
        SectionHeader("Force et technique", trailing = { TextButton({ section("exercise") }, Modifier.testTag("exercise-progress")) { Text("Par exercice") } })
        val ids = strength.map { it.exercise }.distinct()
        if (ids.isEmpty()) ListRow("", "Historique par exercice", "Charges, répétitions, marge et contexte", icon = SportIcons.Library) { section("exercise") }
        ids.take(4).forEach { id ->
            val title = pack.exercises.firstOrNull { it.id == id }?.fr ?: id
            ListRow("", title, "${strength.count { it.exercise == id }} séries sur la période", icon = SportIcons.Library) { exercise(id) }
        }
        SectionHeader("Vos objectifs", trailing = { TextButton(newGoal) { Text("Ajouter") } })
        val goals = state.goals.filter(Coach::active).sortedByDescending { it.priority }
        if (goals.isEmpty()) Empty("Choisissez un cap pour suivre des progrès qui comptent pour vous.")
        goals.take(3).forEach { goal ->
            ListRow("", goal.name,
                listOfNotNull(goal.target?.let { "Cible ${number(it)} ${goal.unit}" }, goal.deadline?.let { "Échéance ${date(it).substringBefore(" ·")}" }).joinToString(" · "),
                icon = SportIcons.Goals) { editGoal(goal) }
        }
        ListRow("", "Tous mes objectifs et mesures", "Historique, projections et corrections", icon = SportIcons.Goals) { section("overview") }
        SectionHeader("Explorer")
        ListRow("", "Évolution corporelle", "Mesures déclarées et corrections", icon = SportIcons.Body) { section("body") }
        ListRow("", "Tests et records", "Vos protocoles et résultats mesurés", icon = SportIcons.Tests, onClick = tests)
        ListRow("", "Qualités et équilibre", "Expositions, historique et modèle explicable", modifier = Modifier.testTag("quality-progress"), icon = SportIcons.Progress) { section("quality") }
        if (completed.isNotEmpty()) {
            SectionHeader("Régularité")
            ProductActivityCalendar(completed,start,today)
            SectionHeader("Vos sports sur la période")
            ProductSportDistribution(completed)
            SectionHeader("Activités par semaine")
            // Weeks retain their real time axis; do not pretend missing durations are zero.
            val buckets = completed.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate().with(java.time.DayOfWeek.MONDAY) }.toSortedMap()
            ProductChart(buckets.map { (week, records) -> ProductChartPoint(week.toString(), week.format(DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)),
                records.size.toDouble(), "${records.size} activités enregistrées",week.atStartOfDay(zone).toInstant().toEpochMilli()) }, "activités / semaine", bars = true, tag = "progress-consistency")
        }
    }
}

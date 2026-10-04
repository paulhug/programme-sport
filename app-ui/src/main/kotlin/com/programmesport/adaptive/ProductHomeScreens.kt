package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
    val known = week.mapNotNull { it.duration }
    ProductHero("Vos 7 derniers jours", if (week.isEmpty()) "Chaque mouvement compte" else "${week.size} activités réalisées") {
        val activeDays=week.map { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.distinct().size
        if(week.isNotEmpty()) Row(horizontalArrangement=Arrangement.spacedBy(20.dp)) {
            if(known.isNotEmpty()) Metric("${known.sum()/60}","min",modifier=Modifier.weight(1f))
            Metric(activeDays.toString(),"jours actifs",modifier=Modifier.weight(1f))
        } else Text("Vos activités enregistrées apparaîtront ici.",style=MaterialTheme.typography.bodyMedium)
        val points = (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val records = week.filter { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() == day }
            val durations = records.mapNotNull { it.duration }
            ProductChartPoint(day.toString(), day.format(DateTimeFormatter.ofPattern("EEE d", Locale.FRENCH)),
                durations.takeIf { it.isNotEmpty() }?.sum()?.div(60.0),
                if (durations.isEmpty()) "Aucune durée renseignée" else "${number(durations.sum() / 60.0)} min · ${records.size} activités")
        }
        if(expanded && week.isNotEmpty()) {
            ProductActivityRing(activeDays,7)
            if(known.isNotEmpty()) ProductChart(points,"min",bars=true,tag="week-activity-chart")
        }
        if (known.size != week.size && week.isNotEmpty()) Text("${week.size - known.size} activités sans durée ; elles restent dans le journal.", style = MaterialTheme.typography.bodySmall)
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
        ListRow("", sports[latest.sport] ?: latest.sport, "${date(latest.at)} · ${latest.duration?.let { "${it / 60} min" } ?: "durée non renseignée"}",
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
        SummaryTile("Entraînement", "→", null, "Programmes, exercices et Outdoor", Modifier.weight(1f)) { navigate("training") }
        SummaryTile("Santé", "→", null, "Tendances et historique", Modifier.weight(1f)) { navigate("health") }
    }
    TextButton({ assistant("Pourquoi cette séance aujourd’hui ?") }) { Text("Comprendre ma prochaine séance") }
}

@Composable internal fun TrainingHomeScreen(vm: AppModel, state: Snapshot, preview: (Plan) -> Unit,
    navigate: (String) -> Unit, history: () -> Unit, activity: () -> Unit, calibration: () -> Unit) {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60000); tick = System.currentTimeMillis() } }
    val calculation = computed(state.entries, tick / 60000) { Coach.build(vm.pack, state.input(vm.pack), state.tests, tick, false) }
    val report = calculation.value
    var why by rememberSaveable { mutableStateOf(false) }
    Page("Entraînement", "Votre prochaine séance, puis la suite") {
        val next = report?.sessions?.firstOrNull()
        ProductHero("Prochaine séance", next?.plan?.name ?: "Préparer votre point de départ") {
            if (next != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Metric(next.estimatedMinutes.toString(), "min")
                    IntensityBadge(next.intensity)
                }
                Text(next.goals.joinToString { it.name }.ifBlank { "Entretien général" }, style = MaterialTheme.typography.bodyMedium)
                WideButton("Voir et commencer la séance") { preview(next.plan) }
                TextButton({ why = !why }, Modifier.testTag("training-why")) { Text("Pourquoi cette séance ?") }
                if (why) next.plan.reasons.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            } else if (calculation.error != null) {
                Text(calculation.error!!)
                TextButton({ tick = System.currentTimeMillis() + 60000 }) { Text("Réessayer le calcul") }
            } else if (report == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else WideButton("Choisir mes objectifs") { navigate("coach") }
        }
        if ((report?.sessions?.size ?: 0) > 1) {
            SectionHeader("Les prochaines étapes", trailing = { TextButton({ navigate("coach") }) { Text("Tout voir") } })
            Text("L’ordre évolue avec le réalisé et votre récupération.", style = MaterialTheme.typography.bodySmall)
            report!!.sessions.drop(1).take(4).forEachIndexed { index, session ->
                ListRow("${index + 2}", session.plan.name, "${session.estimatedMinutes} min · ${session.intensity}") { preview(session.plan) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryTile("Programmes", "→", null, "Adaptatif, course et objectifs", Modifier.weight(1f)) { navigate("programs") }
            SummaryTile("Outdoor", "→", null, "Boucle, A → B et trek", Modifier.weight(1f)) { navigate("routes") }
        }
        SectionHeader("À votre façon")
        ListRow("", "Composer une séance", "Exercices, séries, charges et repos", icon = SportIcons.Edit) { navigate("builder") }
        ListRow("", "Bibliothèque d’exercices", "Technique, repères et matériel", icon = SportIcons.Library) { navigate("exercises") }
        ListRow("", "Programme de course adaptatif", "Une progression guidée, sans semaine à rattraper", icon = SportIcons.Programs) { navigate("running-program") }
        ListRow("", "Enregistrer une activité libre", "Garder aussi les séances partielles", icon = SportIcons.Today, onClick = activity)
        SectionHeader("Repères et historique")
        ListRow("", "Historique des séances", "Résultats, corrections et séances à reprendre", icon = SportIcons.Archive, onClick = history)
        ListRow("", "Objectifs et trajectoire", "Plusieurs objectifs, une même progression", icon = SportIcons.Goals) { navigate("coach") }
        ListRow("", "Tests physiques", "Course, force et qualités", icon = SportIcons.Tests) { navigate("tests") }
        ListRow("", "Prendre des repères sur un exercice", "Une séance sous-maximale guidée", icon = SportIcons.Tests, onClick = calibration)
        ListRow("", "Matériel et charges", "Vos équipements disponibles", icon = SportIcons.Settings) { navigate("equipment") }
        ListRow("", "Douleurs et restrictions", "Carte corporelle et adaptations", icon = SportIcons.Body) { navigate("body") }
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

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.progress.BodyMeasure
import com.programmesport.experience.progress.BodyProgressFacts
import com.programmesport.experience.progress.ChartPoint
import com.programmesport.experience.progress.PointKind
import com.programmesport.experience.progress.ProgressCharts
import com.programmesport.experience.progress.ProgressPeriod
import com.programmesport.healtharchive.HealthDataFiles
import com.programmesport.healtharchive.HealthDataStore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Évolution corporelle (PROGRESS-2027 §8) : les mesures déclarées du journal et les mesures de
 * poids/composition reçues de l'archive Santé, au même graphe-instrument que les performances
 * sportives (`ProgressChart2027` : toucher, glisser, lecture exacte, lacunes dites). Chaque point
 * dit sa valeur, sa date, sa source et sa nature ; une unité différente reste visible, hors série,
 * avec sa raison ; aucune moyenne entre producteurs, aucune interpolation. Les mesures Santé
 * restent dans leur archive (jamais dupliquées dans le journal) ; le panneau de mesures déclarées
 * et ses corrections sont conservés tels quels.
 */
@Composable
internal fun BodyProgress2027(
    observations: List<Observation>,
    measure: () -> Unit,
    editMeasure: (Observation) -> Unit,
    deleteMeasure: (Observation) -> Unit,
    openHealth: () -> Unit,
    dataOverride: HealthDataStore? = null,
    now: Long = System.currentTimeMillis(),
) {
    PrivateSurfaceStateHost("body-progress") {
        BodyProgress2027Content(observations,measure,editMeasure,deleteMeasure,openHealth,dataOverride,now)
    }
}

@Composable
private fun BodyProgress2027Content(
    observations: List<Observation>,
    measure: () -> Unit,
    editMeasure: (Observation) -> Unit,
    deleteMeasure: (Observation) -> Unit,
    openHealth: () -> Unit,
    dataOverride: HealthDataStore? = null,
    now: Long = System.currentTimeMillis(),
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    var period by rememberSaveable { mutableStateOf(ProgressPeriod.MONTHS3) }
    var metricKey by rememberSaveable { mutableStateOf("weight") }
    var unitChoice by rememberSaveable { mutableStateOf("") }
    var sourceChoice by rememberSaveable { mutableStateOf("") }

    val context = LocalContext.current
    val window = context.healthActivity()?.window
    DisposableEffect(window) { val release = HealthWindowPrivacy.acquire(window); onDispose { release() } }
    var health by remember { mutableStateOf<List<BodyMeasure>?>(null) }
    var healthUnavailable by remember { mutableStateOf(false) }
    var healthLimited by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val from = today.minusDays((period.days ?: 365L) - 1)
    LaunchedEffect(dataOverride, period, retry) {
        healthUnavailable = false; healthLimited = false; health = null
        try {
            val data = withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
            val read = readDashboard(data, from, today, zone)
            // A refusal leaves the journal side fully usable, and says so — never a partial extract.
            healthLimited = read.limited
            health = if (read.limited) emptyList() else read.values
                .filter { it.metric in BodyProgressFacts.HEALTH_METRICS }
                .mapNotNull { v -> BodyProgressFacts.fromHealth(v.id, v.at.toEpochMilli(), v.metric, v.unit,
                    v.value.toDouble(), v.source, v.revisionInfo?.providerRevised) }
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; healthUnavailable = true }
    }

    val journal = remember(observations) { observations.mapNotNull(BodyProgressFacts::fromJournal) }
    val all = remember(journal, health) { journal + (health ?: emptyList()) }
    val metrics = remember(all) { BodyProgressFacts.available(all) }
    // Une sélection reste tant que les données complètes sont connues : pendant une relecture Santé
    // (health null), ne pas écraser une sélection valide — elle revient avec ses mesures.
    LaunchedEffect(metrics, health, healthUnavailable, healthLimited) {
        if (health != null && !healthLimited && !healthUnavailable && metrics.none { it.key == metricKey }) {
            metricKey = metrics.firstOrNull()?.key ?: ""; unitChoice = ""; sourceChoice = ""
        }
    }
    val metric = metrics.firstOrNull { it.key == metricKey }
    val inPeriod = remember(all, period) {
        val fromMs = from.atStartOfDay(zone).toInstant().toEpochMilli()
        all.filter { it.at >= fromMs && it.at <= now }
    }
    val metricRows = inPeriod.filter { it.key == metricKey }
    val units = metricRows.map { it.unit }.distinct().sorted()
    val chosenUnit = units.firstOrNull { it == unitChoice } ?: units.firstOrNull() ?: metric?.units?.firstOrNull().orEmpty()
    val sources = metricRows.map { it.sourceFr }.distinct().sorted()
    val chosenSource = sources.firstOrNull { it == sourceChoice } ?: ""
    val shown = metricRows.filter { (chosenSource.isBlank() || it.sourceFr == chosenSource) }
    val points = shown.map { m ->
        val valueFr = "${number(m.value)} ${m.unit}"
        ChartPoint(m.id, Instant.ofEpochMilli(m.at), m.value, valueFr,
            BodyProgressFacts.dateFr(m.at, zone),
            listOfNotNull(m.natureFr, m.sourceFr.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { null },
            comparable = m.unit == chosenUnit && (chosenUnit.isNotBlank()),
            kind = when { m.estimated -> PointKind.ESTIMATED; m.calculated -> PointKind.CALCULATED; else -> PointKind.MEASURED })
    }
    var selected by remember(metricKey, chosenUnit, chosenSource) { mutableStateOf<String?>(null) }

    Page("Évolution corporelle", "Mesures déclarées et mesures Santé, chaque source à sa place.") {
        WideButton("Ajouter une mesure", onClick = measure)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("body-progress-periods")) {
            items(listOf(ProgressPeriod.WEEKS4, ProgressPeriod.MONTHS3, ProgressPeriod.YEAR)) { p ->
                FilterChip(selected = p == period, onClick = { period = p }, label = { Text(p.labelFr) },
                    modifier = Modifier.testTag("body-progress-period-${p.name}"))
            }
        }
        // Reading refused or unfinished is not evidence of an empty archive, even without journal measures.
        when {
            healthLimited -> {
                Text("Période trop dense", style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("body-progress-dense"))
                Text("Trop de mesures Santé à lire d'un coup : essaie 4 semaines ou 3 mois. Les mesures de ton journal restent disponibles.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            healthUnavailable -> Text("Les mesures Santé n'ont pas pu être lues. Tes mesures déclarées restent disponibles.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("body-progress-unavailable"))
            health == null -> Text("Lecture des mesures Santé…", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            health?.isEmpty() == true -> Text("Mesures Santé : aucune reçue ici. Leurs sources restent disponibles dans Santé.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("body-progress-no-health"))
        }
        if (metrics.isEmpty()) {
            if (health != null && !healthLimited && !healthUnavailable)
                Text("Aucune mesure corporelle sur cette période. Ajoute-en une, ou ouvre Santé pour recevoir poids et composition.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("body-progress-empty"))
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("body-progress-metrics")) {
                items(metrics) { m ->
                    FilterChip(selected = m.key == metricKey, onClick = { metricKey = m.key; unitChoice = ""; sourceChoice = "" },
                        label = { Text(m.labelFr) }, modifier = Modifier.testTag("body-progress-metric-${m.key}"))
                }
            }
            metric?.let { m ->
                Text(m.labelFr + (if (units.size > 1) " · unité ${chosenUnit.ifBlank { "inconnue" }}" else " · ${chosenUnit.ifBlank { "" }}".trim()),
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("body-progress-title"))
                if (units.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(units) { u ->
                            FilterChip(selected = u == chosenUnit, onClick = { unitChoice = u }, label = { Text(u) })
                        }
                    }
                    Text("Les points creux sont dans une autre unité : ils ne sont pas reliés à la courbe.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (sources.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("body-progress-sources")) {
                        items(listOf("") + sources) { s ->
                            FilterChip(selected = s == chosenSource, onClick = { sourceChoice = s },
                                label = { Text(s.ifBlank { "Toutes les sources" }) })
                        }
                    }
                }
                val scene = remember(points, chosenUnit) {
                    ProgressCharts.scene(points, { v -> "$v $chosenUnit" }, zone)
                }
                val currentSelected = selected ?: scene?.points?.lastOrNull()?.point?.id
                scene?.let { chart ->
                    ProgressChart2027(chart, currentSelected) { selected = it.point.id }
                    chart.points.firstOrNull { it.point.id == currentSelected }?.let { p ->
                        Column {
                            Text(p.point.readingFr, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.testTag("body-progress-readout"))
                            if (!p.point.comparable) Text("Autre unité : gardée à part, pas reliée à la courbe.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                } ?: Text("Pas encore de valeur à tracer sur cette période.", style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("body-progress-no-points"))
                Text("Chaque point garde sa source et sa nature (mesure d'appareil, saisie personnelle, import Santé, calcul, estimation). Les mesures Santé restent dans leur archive ; rien n'est copié dans le journal.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(openHealth) { Text("Ouvrir Santé →") }
        HorizontalDivider()
        // Le panneau des mesures déclarées du journal : corrections et suppressions conservées.
        SectionHeader("Mesures déclarées du journal")
        ObservationProgressPanel(observations, editMeasure, deleteMeasure, now, zone.id)
    }
}

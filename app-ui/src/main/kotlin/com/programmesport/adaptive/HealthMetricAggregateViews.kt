package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Daily objects are explicitly calculated. Tapping one returns to original, source-timed points. */
@Composable internal fun HealthMetricAggregatedDetails(descriptor: HealthMetricDescriptor,
    read: HealthMetricAggregationRead, previous: HealthMetricAggregationRead?, comparisonBusy: Boolean,
    range: HealthMetricRange, openExact: (LocalDate, HealthDashboardValue?) -> Unit,
    source: (String) -> Unit, archive: () -> Unit, sources: () -> Unit, assistant: () -> Unit) {
    var statistics by remember(read) { mutableStateOf<HealthMetricAggregateStatistics?>(null) }
    var baseline by remember(previous) { mutableStateOf<HealthMetricAggregateStatistics?>(null) }
    LaunchedEffect(read, previous) {
        statistics = withContext(Dispatchers.Default) { HealthMetricAggregates.statistics(read.days) }
        baseline = withContext(Dispatchers.Default) { previous?.takeUnless { it.limited }?.let { HealthMetricAggregates.statistics(it.days) } }
    }
    val zone = ZoneId.systemDefault()
    val summary = statistics
    if (summary == null && read.days.isNotEmpty()) { LinearProgressIndicator(Modifier.fillMaxWidth()); return }
    SignatureSurface(SignatureTone.CALM, Modifier.testTag("health-metric-aggregate-summary")) {
        Overline("Mesures observées · synthèse calculée")
        Text(descriptor.label, style = MaterialTheme.typography.headlineLarge)
        if (summary == null) Text("Aucune mesure reçue dans cette fenêtre", style = MaterialTheme.typography.titleLarge)
        else {
            Metric(healthCalculatedMetricValue(summary.mean, descriptor.unit), descriptor.unit, "Moyenne des mesures reçues")
            Text("${summary.observations} mesures · ${summary.daysObserved} ${if (summary.daysObserved == 1) "jour représenté" else "jours représentés"}", style = MaterialTheme.typography.labelLarge)
        }
        Text(descriptor.source, style = MaterialTheme.typography.bodySmall)
        Text("Calcul pondéré par le nombre d’échantillons, sans pondération temporelle. Les heures et jours absents restent inconnus.", style = MaterialTheme.typography.bodySmall)
    }
    if (summary != null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HealthStatistic("Minimum observé", healthMetricValue(summary.minimum.value, descriptor.unit), descriptor.unit) {
                openExact(summary.minimum.at.atZone(zone).toLocalDate(), summary.minimum)
            }
            HealthStatistic("Maximum observé", healthMetricValue(summary.maximum.value, descriptor.unit), descriptor.unit) {
                openExact(summary.maximum.at.atZone(zone).toLocalDate(), summary.maximum)
            }
        }
        Text("Touchez un extrême pour sa mesure originale ; touchez un jour pour toutes ses valeurs exactes.", style = MaterialTheme.typography.bodySmall)
        val chart = remember(read.days) {
            val ordered = read.days.sortedBy { it.day }
            buildList {
                ordered.forEachIndexed { index, day ->
                    val prior = ordered.getOrNull(index - 1)
                    if (prior != null && day.day > prior.day.plusDays(1)) add(ProductChartPoint("gap:${day.day}", "Intervalle sans mesure reçue", null,
                        "Les jours manquants restent inconnus", prior.until.toEpochMilli()))
                    add(ProductChartPoint(day.day.toString(), day.day.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)), day.mean.toDouble(),
                        "Moyenne calculée ${healthMetricValue(day.mean, descriptor.unit)} ${descriptor.unit} · ${day.count} mesures", day.from.toEpochMilli()))
                }
            }
        }
        Overline("Moyennes journalières calculées · ${descriptor.unit}")
        Text("Les extrêmes de ce graphe portent sur les moyennes journalières. Les cartes au-dessus indiquent les extrêmes des mesures originales.", style = MaterialTheme.typography.bodySmall)
        ProductChart(chart, descriptor.unit, tag = "health-metric-daily-chart") { point ->
            if (!point.id.startsWith("gap:")) openExact(LocalDate.parse(point.id), null)
        }
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Overline("Dernière mesure originale")
                Text("${healthMetricValue(summary.latest.value, descriptor.unit)} ${descriptor.unit}", style = MaterialTheme.typography.titleLarge)
                Text(summary.latest.at.atZone(zone).format(healthExactDate), style = MaterialTheme.typography.bodyMedium)
                TextButton({ openExact(summary.latest.at.atZone(zone).toLocalDate(), summary.latest) }) { Text("Ouvrir cette mesure") }
                TextButton({ source(summary.latest.revision) }) { Text("Source de cette mesure") }
            }
        }
        if (comparisonBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        else baseline?.let { reference ->
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Overline("Évolution observée")
                    Text("${healthCalculatedMetricValue(summary.mean.subtract(reference.mean), descriptor.unit)} ${descriptor.unit}", style = MaterialTheme.typography.headlineMedium)
                    Text("Écart des moyennes pondérées à la fenêtre précédente", style = MaterialTheme.typography.bodyMedium)
                    Text("${summary.observations} mesures contre ${reference.observations}. Même provenance déclarée et unité ; durée réelle identique. Un appareil non identifié ne prouve pas un capteur identique. Aucune conclusion médicale.", style = MaterialTheme.typography.bodySmall)
                    val lower = reference.dayLowerQuartile; val upper = reference.dayUpperQuartile
                    if (lower != null && upper != null) {
                        Text("Plage habituelle des moyennes journalières : ${healthMetricValue(lower, descriptor.unit)} – ${healthMetricValue(upper, descriptor.unit)} ${descriptor.unit}", Modifier.testTag("health-metric-daily-baseline"), style = MaterialTheme.typography.titleMedium)
                        Text("Les 50 % centraux de ${reference.daysObserved} moyennes journalières observées précédemment ; chaque jour est une référence. Ce n’est pas la distribution de tous les échantillons.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } ?: Text("Référence précédente indisponible : aucune mesure comparable ou fenêtre limitée.", style = MaterialTheme.typography.bodySmall)
    }
    Text("Fenêtre consultée : ${range.from.atZone(zone).format(healthExactDate)} → ${range.until.atZone(zone).format(healthExactDate)}", style = MaterialTheme.typography.bodySmall)
    TextButton(assistant) { Text("Comprendre avec l’Assistant") }
    ListRow("", "Toutes mes données", "Mesures originales et corrections", icon = SportIcons.Archive, onClick = archive)
    ListRow("", "Sources et diagnostic", "Provenance, appareils et audit", icon = SportIcons.Sync, onClick = sources)
    summary?.let { HealthMeanCalculationDetails(it.mean, descriptor.unit) }
}

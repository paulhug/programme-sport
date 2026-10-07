package com.programmesport.adaptive

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun healthMetricValue(value: BigDecimal, unit: String): String =
    if (unit == "s") (if (value.signum() < 0) "−" else "") + TrustedHealthDisplay.duration(value.abs()) else TrustedHealthDisplay.decimal(value)
/** Presentation of a calculated mean only. Original observations keep all their source precision. */
internal fun healthCalculatedMetricValue(value: BigDecimal, unit: String): String {
    val rounded = value.setScale(2, RoundingMode.HALF_UP)
    return (if (rounded.compareTo(value) != 0) "≈ " else "") + healthMetricValue(rounded, unit)
}

@Composable internal fun HealthMeanCalculationDetails(value: BigDecimal, unit: String) {
    var expanded by rememberSaveable(value.toPlainString(), unit) { mutableStateOf(false) }
    TextButton({ expanded = !expanded }) { Text(if (expanded) "Masquer le calcul et la précision" else "Calcul et précision") }
    if (expanded) SignatureSurface(SignatureTone.CALM) {
        Overline("Calcul local · moyenne")
        Text("${TrustedHealthDisplay.decimal(value)} $unit", style = MaterialTheme.typography.titleMedium)
        Text("Somme des valeurs normalisées divisée par le nombre d’observations. Le résultat du calcul est arrondi à six décimales avec HALF_UP ; il n’est pas présenté comme une mesure source exacte.", style = MaterialTheme.typography.bodySmall)
        Text("Pour la lecture, la moyenne est arrondie à deux décimales au maximum. ≈ indique une différence avec le résultat du calcul. Les mesures originales, extrêmes et horodatages conservent leur précision source.", style = MaterialTheme.typography.bodySmall)
    }
}
internal val healthExactDate: DateTimeFormatter = DateTimeFormatterBuilder().appendPattern("d MMM yyyy · HH:mm:ss")
    .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true).appendPattern(" XXX").toFormatter(Locale.FRENCH)

@Composable internal fun HealthMetricPeriods(period: HealthMetricPeriod, includeHours: Boolean = true, change: (HealthMetricPeriod) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HealthMetricPeriod.entries.filter { includeHours || it != HealthMetricPeriod.HOUR }.forEach { item -> FilterChip(period == item, { change(item) },
            label = { Text(item.label) }, modifier = Modifier.testTag("period-${item.name}")) }
    }
}

/** One shared metric universe: evidence first, temporal context second, source tooling last. */
@Composable internal fun HealthMetricDetails(descriptor: HealthMetricDescriptor,
    values: List<HealthDashboardValue>, episodes: List<HealthEpisode>, previous: List<HealthDashboardValue>,
    comparisonBusy: Boolean, range: HealthMetricRange, period: HealthMetricPeriod,
    fine: Boolean, source: (String) -> Unit, openEvent: (HealthEpisode) -> Unit,
    inspect: (String) -> Unit, archive: () -> Unit, sources: () -> Unit, initialInspectedId: String? = null, assistant: () -> Unit) {
    val zone = ZoneId.systemDefault()
    var contextFilter by rememberSaveable(descriptor.key) { mutableStateOf("Tout") }
    var inspectedId by rememberSaveable(descriptor.key, range.from.toString(), range.until.toString()) { mutableStateOf<String?>(null) }
    LaunchedEffect(initialInspectedId, values) {
        if (initialInspectedId != null && values.any { it.id == initialInspectedId }) {
            contextFilter = "Tout"
            inspectedId = initialInspectedId
        }
    }
    LaunchedEffect(episodes, contextFilter) {
        val available = when (contextFilter) {
            "Sommeil" -> episodes.any { it.kind == HealthEpisodeKind.SLEEP }
            "Course" -> episodes.any { it.kind in setOf(HealthEpisodeKind.RUN, HealthEpisodeKind.TRAIL) }
            "Activité" -> episodes.any { it.kind != HealthEpisodeKind.SLEEP }
            else -> true
        }
        if (!available) contextFilter = "Tout"
    }
    var associations by remember(values, episodes) { mutableStateOf<Map<String, List<HealthEpisode>>>(emptyMap()) }
    var contextLimited by remember(values, episodes) { mutableStateOf(false) }
    LaunchedEffect(values, episodes) {
        try { associations = withContext(Dispatchers.Default) { HealthMetricExplorer.contextIndex(values, episodes) } }
        catch (failure: IllegalStateException) {
            if (failure.message != "HEALTH_METRIC_CONTEXT_LIMIT") throw failure
            associations = emptyMap(); contextLimited = true; contextFilter = "Tout"
        }
    }
    fun matches(value: HealthDashboardValue): Boolean = when (contextFilter) {
        "Sommeil" -> associations[value.id].orEmpty().any { it.kind == HealthEpisodeKind.SLEEP }
        "Course" -> associations[value.id].orEmpty().any { it.kind in setOf(HealthEpisodeKind.RUN, HealthEpisodeKind.TRAIL) }
        "Activité" -> associations[value.id].orEmpty().any { it.kind != HealthEpisodeKind.SLEEP }
        else -> true
    }
    val visible = remember(values, associations, contextFilter) { values.filter(::matches).sortedBy { it.at } }
    val statistics = remember(visible, zone) { HealthMetricExplorer.statistics(visible, zone) }
    val latest = visible.lastOrNull()
    val date = range.from.atZone(zone).format(healthExactDate)
    val until = range.until.atZone(zone).format(healthExactDate)
    SignatureSurface(SignatureTone.CALM) {
        Overline(if (fine) "Mesures exactes" else "Observations fournies par la source")
        Text(descriptor.label, style = MaterialTheme.typography.headlineLarge)
        if (latest != null) {
            Metric(healthMetricValue(latest.value, latest.unit), latest.unit.takeUnless { it == "s" })
            Text(latest.at.atZone(zone).format(healthExactDate), style = MaterialTheme.typography.bodyMedium)
            if (descriptor.metric == "resting_heart_rate") Text("Repos déclaré par la source", style = MaterialTheme.typography.labelLarge)
        } else Text("Aucune valeur dans cette fenêtre", style = MaterialTheme.typography.titleLarge)
        Text(descriptor.source, style = MaterialTheme.typography.bodySmall)
        if (descriptor.metric == "sleep_window") Text("Calcul exact entre les horaires de coucher et de réveil reçus. Les réveils sont inclus ; cette fenêtre ne représente pas une durée réelle de sommeil.", style = MaterialTheme.typography.bodySmall)
    }
    if (contextLimited) Text("Le contexte de cette fenêtre est trop dense. Les mesures restent lisibles ; ouvrez les événements dans l’archive pour leurs associations.", style = MaterialTheme.typography.bodySmall)
    if (episodes.isNotEmpty() && !contextLimited) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val choices = listOf("Tout") + listOfNotNull(
            "Sommeil".takeIf { episodes.any { it.kind == HealthEpisodeKind.SLEEP } },
            "Course".takeIf { episodes.any { it.kind in setOf(HealthEpisodeKind.RUN, HealthEpisodeKind.TRAIL) } },
            "Activité".takeIf { episodes.any { it.kind != HealthEpisodeKind.SLEEP } })
        choices.forEach { item -> FilterChip(contextFilter == item, { contextFilter = item }, label = { Text(item) }, modifier = Modifier.testTag("health-context-$item")) }
    }
    if (statistics != null) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HealthStatistic("Minimum observé", healthMetricValue(statistics.minimum.value, descriptor.unit), descriptor.unit) { inspectedId = statistics.minimum.id; inspect(statistics.minimum.id) }
            HealthStatistic("Moyenne observée", healthCalculatedMetricValue(statistics.mean, descriptor.unit), descriptor.unit)
            HealthStatistic("Maximum observé", healthMetricValue(statistics.maximum.value, descriptor.unit), descriptor.unit) { inspectedId = statistics.maximum.id; inspect(statistics.maximum.id) }
        }
        Text("${statistics.observations} observations · ${statistics.daysObserved} ${if (statistics.daysObserved == 1) "jour représenté" else "jours représentés"}. Moyenne descriptive non pondérée ; les intervalles manquants restent inconnus.",
            style = MaterialTheme.typography.bodySmall)
        val chart = visible.map { value -> ProductChartPoint(value.id,
            value.at.atZone(zone).format(healthExactDate), value.value.toDouble(),
            healthMetricValue(value.value, value.unit) + if (value.unit == "s") "" else " ${value.unit}", value.at.toEpochMilli()) }
        ProductChart(chart, descriptor.unit, bars = descriptor.metric in setOf("steps", "water"), tag = "health-metric-chart", inspectedId = inspectedId) {
            inspectedId = it.id; inspect(it.id)
        }
        val point = visible.firstOrNull { it.id == inspectedId }
        if (point != null) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().testTag("health-point-evidence")) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Overline("Point inspecté")
                    Text(healthMetricValue(point.value, point.unit) + if (point.unit == "s") "" else " ${point.unit}", style = MaterialTheme.typography.headlineMedium)
                    Text(point.at.atZone(zone).format(healthExactDate), style = MaterialTheme.typography.bodyMedium)
                    Text(point.source, style = MaterialTheme.typography.bodySmall)
                    val linked = associations[point.id].orEmpty()
                    if (linked.isEmpty()) Text(if (contextLimited) "Contexte limité dans cette fenêtre ; consultez les événements dans l’archive." else if (point.metric == "resting_heart_rate") "Repos déclaré par la source." else
                        "Contexte non établi. Cette mesure seule ne permet pas de conclure au repos ou à une activité.", style = MaterialTheme.typography.bodySmall)
                    else {
                        Text("Événements simultanés · association temporelle", style = MaterialTheme.typography.labelLarge)
                        linked.take(8).forEach { event -> TextButton({ openEvent(event) }) { Text(event.title) } }
                    }
                    TextButton({ source(point.revision) }) { Text("Source du point inspecté") }
                }
            }
        }
        val previousStats = remember(previous, contextFilter) { if (contextFilter == "Tout") HealthMetricExplorer.statistics(previous, zone) else null }
        if (comparisonBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (previousStats != null) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Overline("Évolution observée")
                    Text(healthCalculatedMetricValue(statistics.mean.subtract(previousStats.mean), descriptor.unit) + if (descriptor.unit == "s") "" else " ${descriptor.unit}",
                        style = MaterialTheme.typography.headlineMedium)
                    Text("Écart des moyennes à la fenêtre précédente", style = MaterialTheme.typography.bodyMedium)
                    Text("${statistics.observations} observations contre ${previousStats.observations}. Même provenance déclarée et unité ; durée réelle identique. Un appareil non identifié ne prouve pas un même capteur. Une différence ne prouve pas une amélioration clinique.", style = MaterialTheme.typography.bodySmall)
                    val lowerQuartile = previousStats.lowerQuartile
                    val upperQuartile = previousStats.upperQuartile
                    if (lowerQuartile != null && upperQuartile != null) {
                        Text("Plage habituelle observée : ${healthMetricValue(lowerQuartile, descriptor.unit)} – ${healthMetricValue(upperQuartile, descriptor.unit)} ${descriptor.unit}",
                            modifier = Modifier.testTag("health-observed-baseline"), style = MaterialTheme.typography.titleMedium)
                        Text("Les 50 % centraux des observations précédentes. Une référence personnelle, sans seuil médical ni donnée extrapolée.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else if (contextFilter != "Tout") Text("La comparaison exige le même contexte dans les deux fenêtres ; elle reste disponible dans la vue Tout.", style = MaterialTheme.typography.bodySmall)
        else if (period != HealthMetricPeriod.ALL) Text("Référence précédente indisponible : aucune observation comparable ou lecture limitée.", style = MaterialTheme.typography.bodySmall)
        val eventIds = visible.flatMap { associations[it.id].orEmpty() }.distinctBy { it.id }.sortedByDescending { it.start }
        if (eventIds.isNotEmpty()) {
            SectionHeader("Événements associés")
            eventIds.take(20).forEach { event -> ListRow("", event.title, event.start.atZone(zone).format(healthExactDate), icon = SportIcons.Archive) { openEvent(event) } }
            if (eventIds.size > 20) TextButton(archive) { Text("Voir les ${eventIds.size} événements dans l’archive") }
        }
        TextButton({ source(latest!!.revision) }) { Text("Source de la dernière observation") }
    } else {
        EmptyState(SportIcons.Progress, "Fenêtre sans mesure", "Le graphe et les statistiques apparaissent seulement lorsque des valeurs existent.")
    }
    Text("Fenêtre réellement consultée : $date → $until", style = MaterialTheme.typography.bodySmall)
    TextButton(assistant) { Text("Comprendre avec l’Assistant") }
    ListRow("", "Toutes mes données", "Mesures originales, détails et corrections", icon = SportIcons.Archive, onClick = archive)
    ListRow("", "Sources et diagnostic", "Provenance, appareils et audit", icon = SportIcons.Sync, onClick = sources)
    statistics?.let { HealthMeanCalculationDetails(it.mean, descriptor.unit) }
}

@Composable internal fun HealthStatistic(label: String, value: String, unit: String, open: (() -> Unit)? = null) {
    Column(Modifier.widthIn(min = 98.dp).then(if (open != null) Modifier.clickable(onClick = open) else Modifier).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge)
        if (unit != "s") Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

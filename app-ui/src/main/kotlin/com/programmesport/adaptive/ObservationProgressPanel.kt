package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2

private val chartStyles =
    linkedMapOf(
        "line" to "Courbe",
        "bars" to "Barres",
        "dots" to "Points",
        "range" to "Min–max",
        "distribution" to "Répartition",
        "pie" to "Camembert",
    )
private val groupingLabels =
    linkedMapOf(
        MeasureGrouping.RAW.name to "Chaque mesure",
        MeasureGrouping.DAY.name to "Par jour",
        MeasureGrouping.WEEK.name to "Par semaine",
        MeasureGrouping.MONTH.name to "Par mois",
    )
private val statisticLabels =
    linkedMapOf(
        MeasureStatistic.MEAN.name to "Moyenne",
        MeasureStatistic.MINIMUM.name to "Minimum",
        MeasureStatistic.MAXIMUM.name to "Maximum",
        MeasureStatistic.MEDIAN.name to "Médiane",
        MeasureStatistic.LAST.name to "Dernière valeur",
    )
private val originLabels =
    linkedMapOf(
        "" to "Toutes les provenances",
        "MEASURED" to "Mesures d’appareil",
        "MANUAL" to "Saisies manuelles",
        "ASSISTANT" to "Déclaré via l’Assistant",
        "CALCULATED" to "Valeurs calculées",
        "IMPORTED" to "Données importées",
        "ESTIMATED" to "Estimations",
    )

private fun measureNumber(value: Double): String =
    if (abs(value) >= 1_000_000 || (value != 0.0 && abs(value) < .01))
        java.text
            .DecimalFormat("0.###E0", java.text.DecimalFormatSymbols(Locale.FRANCE))
            .format(value)
    else number(value)

private fun measures(n: Int) = if (n > 1) "$n mesures" else "$n mesure"
private fun atMidnight(at: Long, zone: String) = Instant.ofEpochMilli(at).atZone(ZoneId.of(zone)).toLocalTime() == java.time.LocalTime.MIDNIGHT

private fun measureDate(at: Long, zone: String, time: Boolean = false): String =
    DateTimeFormatter.ofPattern(if (time) "dd MMM yyyy · HH:mm" else "dd MMM yy", Locale.FRANCE)
        .format(Instant.ofEpochMilli(at).atZone(ZoneId.of(zone)))

@Composable
fun ObservationProgressPanel(
    observations: List<Observation>,
    /**
     * Corriger une mesure. Nul quand l'écran appelant n'a pas de quoi le faire — la liste
     * reste alors consultable, ce qu'elle était avant ce cycle.
     */
    onEdit: ((Observation) -> Unit)? = null,
    /** Supprimer une mesure, après confirmation portée par [ObservationActionsSheet]. */
    onDelete: ((Observation) -> Unit)? = null,
    now: Long = System.currentTimeMillis(),
    zone: String = ZoneId.systemDefault().id,
) {
    var chosen by remember { mutableStateOf<Observation?>(null) }
    var metric by rememberSaveable { mutableStateOf("weight") }
    var chosenUnit by rememberSaveable { mutableStateOf("kg") }
    var period by rememberSaveable { mutableStateOf("90") }
    var origin by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("") }
    var grouping by rememberSaveable { mutableStateOf(MeasureGrouping.DAY.name) }
    var statistic by rememberSaveable { mutableStateOf(MeasureStatistic.MEAN.name) }
    var style by rememberSaveable { mutableStateOf("line") }
    var options by rememberSaveable { mutableStateOf(false) }
    var rawOpen by rememberSaveable { mutableStateOf(false) }
    val metricOptions =
        remember(observations) {
            metrics.mapValues { it.value.first } +
                observations
                    .map { it.metric }
                    .distinct()
                    .filter { it !in metrics }
                    .sorted()
                    .associateWith { it }
        }
    val units =
        remember(observations, metric) {
            (listOfNotNull(metrics[metric]?.second) +
                    observations.filter { it.metric == metric }.map { it.unit })
                .distinct()
        }
    val unit = chosenUnit.takeIf { it in units } ?: units.firstOrNull().orEmpty()
    val from =
        period.toLongOrNull()?.let { days ->
            Instant.ofEpochMilli(now)
                .atZone(ZoneId.of(zone))
                .toLocalDate()
                .minusDays(days - 1)
                .atStartOfDay(ZoneId.of(zone))
                .toInstant()
                .toEpochMilli()
        } ?: Long.MIN_VALUE
    val series =
        remember(observations, metric, unit, from, now, zone, grouping, origin, source) {
            ObservationAnalytics.series(
                observations,
                metric,
                unit,
                from,
                now,
                zone,
                MeasureGrouping.valueOf(grouping),
                origin.takeIf { it.isNotBlank() }?.let(Origin::valueOf),
                source.takeIf { it.isNotBlank() },
            )
        }
    val periodComparison = remember(observations, metric, unit, from, now, zone, origin, source) {
        ObservationComparison.build(observations, metric, unit, from, now, zone,
            origin.takeIf {it.isNotBlank()}?.let(Origin::valueOf), source.takeIf {it.isNotBlank()})
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        SectionHeader("Mesures dans le temps")
        Choose("Mesure", metric, metricOptions) {
            metric = it
            chosenUnit = metrics[it]?.second.orEmpty()
            source = ""
        }
        if (units.size > 1)
            Choose("Unité · séries séparées", unit, units.associateWith { it }) { chosenUnit = it }
        Choose(
            "Période",
            period,
            linkedMapOf(
                "7" to "7 jours",
                "28" to "28 jours",
                "90" to "90 jours",
                "180" to "6 mois",
                "365" to "1 an",
                "all" to "Tout l’historique",
            ),
        ) {
            period = it
        }
        TextButton({ options = !options }, Modifier.testTag("measure-options")) {
            Text(if (options) "Masquer les filtres" else "Sources et calculs du graphique")
        }
        if (options) {
            Choose("Provenance", origin, originLabels) { origin = it }
            val sources =
                observations
                    .filter { it.metric == metric && it.unit == unit }
                    .map { it.source.name }
                    .distinct()
                    .sorted()
            Choose(
                "Source ou appareil",
                source,
                linkedMapOf("" to "Toutes les sources") + sources.associateWith { it },
            ) {
                source = it
            }
            Choose("Regroupement", grouping, groupingLabels) { grouping = it }
            if (grouping != MeasureGrouping.RAW.name)
                Choose("Valeur représentée", statistic, statisticLabels) { statistic = it }
            Empty(
                "Les jours sans mesure restent vides. La moyenne globale porte sur toutes les mesures retenues, pas sur les seules moyennes des groupes."
            )
        }
        if (series.raw.isEmpty()) {
            EmptyState(SportIcons.Progress, "Aucune mesure dans cette vue",
                "Aucune mesure sur cette période avec ces filtres. Une absence de donnée ne vaut pas zéro.",
                "Élargir la période", { period="all"; source=""; origin="" })
        } else {
            val last = series.raw.last()
            SignatureSurface(SignatureTone.CALM) {
                Overline("${metricOptions[metric] ?: metric} · dernière mesure")
                Text("Dernière mesure · ${measureNumber(last.value)} $unit",
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.testTag("measure-last"))
                Text(measureDate(last.at, zone, true), style = MaterialTheme.typography.bodyLarge)
                Text("${last.source.name} · ${originLabels.getValue(last.source.origin.name)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chartStyles.forEach { (id, title) ->
                    FilterChip(
                        style == id,
                        { style = id },
                        label = { Text(title) },
                        modifier = Modifier.testTag("measure-style-$id"),
                    )
                }
            }
            val stat =
                if (grouping == MeasureGrouping.RAW.name) MeasureStatistic.LAST
                else MeasureStatistic.valueOf(statistic)
            Text(
                when (style) {
                    "distribution" -> "Répartition des mesures brutes"
                    "pie" -> "Part des mesures par intervalle de valeurs"
                    "range" ->
                        "Minimum, maximum et moyenne · ${groupingLabels.getValue(grouping).lowercase()}"
                    else ->
                        "${if (grouping == MeasureGrouping.RAW.name) "Valeurs brutes" else statisticLabels.getValue(statistic)} · ${groupingLabels.getValue(grouping).lowercase()}"
                },
                style = MaterialTheme.typography.titleSmall,
            )
            if (style == "pie") MeasurePieChart(series, unit)
            else MeasureChart(series, unit, zone, style, stat)
            Empty(
                "${series.raw.size} mesures · ${source.ifBlank { "toutes les sources" }} · ${originLabels.getValue(origin).lowercase()} · $zone"
            )
            if (style == "line")
                Empty(
                    "Les lignes relient les points disponibles ; elles n’ajoutent pas de mesure entre deux dates."
                )
            if (style == "bars")
                Empty("Les barres partent de zéro. Leur hauteur ne représente pas un cumul.")
            if (style == "range")
                Empty(
                    "Chaque trait va du minimum au maximum ; le point indique la moyenne du groupe."
                )
            if (style == "distribution")
                Empty(
                    "Chaque barre compte les mesures dans un intervalle de valeurs. Le dernier intervalle inclut sa borne supérieure."
                )
            val s = requireNotNull(series.summary)
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Text("Statistiques de la période", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MeasureStat("Moyenne", s.mean, unit, Modifier.weight(1f).testTag("measure-mean"))
                        MeasureStat("Médiane", s.median, unit, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MeasureStat("Minimum", s.minimum, unit, Modifier.weight(1f).testTag("measure-min"))
                        MeasureStat("Maximum", s.maximum, unit, Modifier.weight(1f).testTag("measure-max"))
                    }
                }
            }
            s.change?.let {
                Text(
                    "Variation : ${measureNumber(it)} ${if (unit == "%") "points de pourcentage" else unit}",
                    Modifier.testTag("measure-change"),
                )
                Text(
                    "Variation relative : " +
                        (s.relativeChangePercent?.let { value -> "${measureNumber(value)} %" }
                            ?: "non calculable depuis une valeur initiale nulle"),
                    Modifier.testTag("measure-relative"),
                )
                Empty(
                    "Variation entre la première et la dernière mesure retenues ; ce n’est pas une vitesse de progression."
                )
            }
            if (series.raw.size == 1) Empty("Une seule mesure : évolution non calculable.")
            if (metric in biaMetrics)
                Empty(
                    "Estimation de composition corporelle par appareil. Masse en kg et taux en % sont enregistrés séparément, sans conversion automatique."
                )
            Secondary("Consulter les valeurs brutes (${series.raw.size})") { rawOpen = true }
        }
        MeasurePeriodContext(periodComparison, unit, zone) {period="28"}
    }
    if (rawOpen)
        FormDialog("Valeurs brutes", { rawOpen = false }) {
            var visible by remember(metric, unit, period, origin, source) { mutableIntStateOf(30) }
            Empty(
                "${metricOptions[metric]} · $unit · $zone · ${series.raw.size} mesures. Les exports complets restent accessibles dans le Profil."
            )
            val editable = onEdit != null && onDelete != null
            if (editable) Empty("Touchez une mesure pour la corriger ou la supprimer.")
            series.raw.asReversed().take(visible).forEach { o ->
                val detail = measureDate(o.at, zone, true) +
                    " · ${o.source.name} · ${originLabels.getValue(o.source.origin.name)}" +
                    (if (o.zone != zone) " · fuseau ${o.zone}" else "") +
                    (o.context?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                if (editable) {
                    ListRow(
                        "",
                        "${o.value.toString().replace('.', ',')} ${o.unit}",
                        detail,
                        Modifier.testTag("measure-${o.id}"),
                        SportIcons.Edit,
                    ) { chosen = o }
                } else {
                    Text(
                        "${o.value.toString().replace('.', ',')} ${o.unit}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(detail)
                    HorizontalDivider()
                }
            }
            if (visible < series.raw.size)
                Secondary("Afficher 30 mesures de plus") { visible += 30 }
        }
    chosen?.let { target ->
        ObservationActionsSheet(
            target,
            metricOptions[target.metric] ?: target.metric,
            { chosen = null },
            onEdit = { onEdit?.invoke(target) },
            onDelete = { onDelete?.invoke(target) },
        )
    }
}

/** A personal reference from complete, same-source records; no clinical range is inferred. */
@Composable
private fun MeasurePeriodContext(comparison: ObservationPeriodComparison, unit: String, zone: String, choosePeriod: () -> Unit) {
    var visible by rememberSaveable(comparison.previousFrom, comparison.previousUntil, unit) {mutableIntStateOf(10)}
    SectionHeader("Votre évolution par source")
    val previousFrom=comparison.previousFrom
    val previousUntil=comparison.previousUntil
    if(previousFrom==null || previousUntil==null) {
        Empty("Tout l’historique n’a pas de période précédente comparable. Choisissez une fenêtre datée pour comparer les moyennes et établir une plage habituelle personnelle.")
        Secondary("Comparer les 28 derniers jours",choosePeriod)
        return
    }
    Text("Fenêtre précédente de même durée : ${measureDate(previousFrom,zone,true)} → ${measureDate(previousUntil,zone,true)}",
        style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.testTag("measure-previous-period"))
    if(comparison.sources.isEmpty()) {
        Empty("Aucune mesure dans ces deux périodes avec les filtres choisis. Comparaison et plage habituelle restent inconnues.")
        return
    }
    comparison.sources.take(visible).forEachIndexed { index, row ->
        Surface(Modifier.fillMaxWidth().testTag("measure-period-source-$index"),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(row.sourceName,style=MaterialTheme.typography.titleMedium)
                Text(originLabels.getValue(row.origin.name),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${row.currentCount} mesures ici · ${row.previousCount} précédemment",style=MaterialTheme.typography.bodySmall)
                Text("Moyenne de cette période : ${row.currentMean?.let {"${measureNumber(it)} $unit"} ?: "inconnue"}",
                    style=MaterialTheme.typography.bodyLarge,modifier=Modifier.testTag("measure-current-mean-$index"))
                Text("Moyenne précédente : ${row.previousMean?.let {"${measureNumber(it)} $unit"} ?: "inconnue"}",
                    style=MaterialTheme.typography.bodyLarge,modifier=Modifier.testTag("measure-previous-mean-$index"))
                val delta=row.meanDelta
                if(delta!=null) {
                    Text("Écart des moyennes : ${if(delta>0) "+" else ""}${measureNumber(delta)} ${if(unit=="%") "points de pourcentage" else unit}",
                        style=MaterialTheme.typography.titleMedium,modifier=Modifier.testTag("measure-period-delta-$index"))
                    Text("Écart relatif : ${row.relativeMeanDeltaPercent?.let {"${if(it>0) "+" else ""}${measureNumber(it)} %"} ?: if(row.previousMean==0.0) "non calculable depuis une moyenne précédente nulle" else "non calculable pour ces valeurs"}",style=MaterialTheme.typography.bodySmall)
                } else Empty("Comparaison de moyennes indisponible : une des périodes n’a pas de mesure.")
                HorizontalDivider()
                val range=row.habitualRange
                if(range!=null) {
                    Text("Plage habituelle observée",style=MaterialTheme.typography.labelLarge)
                    Text("${measureNumber(range.lowerQuartile)} à ${measureNumber(range.upperQuartile)} $unit",
                        style=MaterialTheme.typography.titleLarge,modifier=Modifier.testTag("measure-habitual-range-$index"))
                    Empty("La moitié centrale des ${range.count} valeurs de cette source dans la période précédente : quartiles 25 % à 75 %.")
                } else {
                    Text("Plage habituelle non établie",style=MaterialTheme.typography.labelLarge,modifier=Modifier.testTag("measure-habitual-unavailable-$index"))
                    Empty(if(row.origin in setOf(Origin.ESTIMATED,Origin.CALCULATED))
                        "Une source estimée ou calculée ne suffit pas à établir une plage de mesures observées."
                    else "Il faut au moins ${ObservationComparison.MIN_BASELINE_OBSERVATIONS} observations de cette source dans la période précédente ; ${row.previousCount} sont disponibles.")
                }
            }
        }
    }
    if(visible<comparison.sources.size) Secondary("Afficher 10 sources de plus") {visible+=10}
    Empty("Même mesure, même unité, même source et même provenance. Ces repères décrivent les valeurs enregistrées, sans norme clinique ni conclusion automatique de progrès. Les jours absents restent absents.")
}

@Composable
private fun MeasurePieChart(series: MeasureSeries, unit: String) {
    val bins = series.distribution.withIndex().filter { it.value.count > 0 }
    val total = series.raw.size
    var selected by rememberSaveable(series.distribution) { mutableIntStateOf(0) }
    val index = selected.coerceIn(0, bins.lastIndex)
    val colors = listOf(
        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary, Color(0xFF9583DD),
        Color(0xFFCB897B), Color(0xFF599F95), Color(0xFF789FC5), Color(0xFFC29864),
    )
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val outline = MaterialTheme.colorScheme.onSurface
    fun label(i: Int): String {
        val (originalIndex, bin) = bins[i]
        val interval =
            if (bin.lower == bin.upper) "${measureNumber(bin.lower)} $unit"
            else
                "[${measureNumber(bin.lower)} ; ${measureNumber(bin.upper)}${if (originalIndex == series.distribution.lastIndex) "]" else "["} $unit"
        val percent = bin.count * 100.0 / total
        return "$interval · ${measures(bin.count)} · ${measureNumber(percent)} %"
    }
    Empty(
        "Chaque part représente la proportion des mesures dans un intervalle de valeurs, sur la période et les sources choisies. Les parts totalisent 100 % des mesures ; elles ne représentent pas la composition du corps. Les pourcentages affichés sont arrondis."
    )
    Canvas(
        Modifier.fillMaxWidth()
            .height(230.dp)
            .testTag("measure-chart")
            .semantics {
                contentDescription =
                    "Camembert : $total mesures, ${bins.size} parts. Détails et sélection accessibles dans la légende."
            }
            .pointerInput(series.distribution) {
                detectTapGestures { point ->
                    val radius = minOf(size.width, size.height) * .44f
                    val dx = point.x - size.width / 2f
                    val dy = point.y - size.height / 2f
                    if (dx * dx + dy * dy > radius * radius) return@detectTapGestures
                    val angle = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 450) % 360
                    var end = 0.0
                    val next = bins.indices.firstOrNull { i ->
                            end += bins[i].value.count * 360.0 / total
                            angle < end
                        } ?: bins.lastIndex
                    if (next != selected && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selected = next
                }
            }
    ) {
        val diameter = minOf(size.width, size.height) * .88f
        val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
        var start = -90f
        bins.forEachIndexed { i, entry ->
            val sweep = entry.value.count * 360f / total
            drawArc(colors[i], start, sweep, true, topLeft, Size(diameter, diameter))
            if (i == index)
                drawArc(
                    outline,
                    start,
                    sweep,
                    true,
                    topLeft,
                    Size(diameter, diameter),
                    style = Stroke(3.dp.toPx()),
                )
            start += sweep
        }
    }
    Text(
        label(index),
        Modifier.testTag("measure-selected"),
        style = MaterialTheme.typography.bodySmall,
    )
    Text("Légende · intervalles en $unit", style = MaterialTheme.typography.labelLarge)
    bins.forEachIndexed { i, _ ->
        OutlinedButton({
            if (selected != i && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selected = i
        }, Modifier.fillMaxWidth().testTag("measure-pie-part-$i")) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(Modifier.size(12.dp)) { drawCircle(colors[i]) }
                Text("${i + 1}. ${label(i)}${if (index == i) " ✓" else ""}")
            }
        }
    }
}

@Composable
private fun MeasureStat(label: String, value: Double, unit: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text("${measureNumber(value)} $unit", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun MeasureChart(
    series: MeasureSeries,
    unit: String,
    zone: String,
    style: String,
    stat: MeasureStatistic,
) {
    val buckets = series.buckets.takeLast(180)
    val distribution = series.distribution
    val histogram = style == "distribution"
    val count = if (histogram) distribution.size else buckets.size
    var chosen by
        rememberSaveable(
            style,
            series.raw.firstOrNull()?.id,
            series.raw.lastOrNull()?.id,
            count,
            stat.name,
        ) {
            mutableIntStateOf(count - 1)
        }
    val index = chosen.coerceIn(0, count - 1)
    val allValues =
        if (histogram) distribution.map { it.count.toDouble() }
        else if (style == "range")
            buckets.flatMap { listOf(it.summary.minimum, it.summary.maximum) }
        else buckets.map { it.value(stat) }
    val maxValue = allValues.max()
    val minimum = if (histogram || style == "bars") 0.0 else allValues.min()
    val low = if (minimum == maxValue && minimum > 0) minimum * .95 else minimum
    val high =
        if (maxValue == 0.0) 1.0
        else if (minimum == maxValue) (maxValue * 1.05).takeIf { it.isFinite() } ?: maxValue
        else maxValue
    val span = (high - low).takeIf { it > 0 } ?: 1.0
    val color = MaterialTheme.colorScheme.primary
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val selectedColor = MaterialTheme.colorScheme.tertiary
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val desc =
        "${chartStyles.getValue(style)}, ${count} ${if (histogram) "intervalles" else "points"}. Axe vertical : ${if (histogram) "nombre de mesures" else unit}. Valeurs accessibles avec les boutons précédent et suivant."
    fun xFraction(i: Int): Float =
        if (histogram) (i + .5f) / count
        else {
            val first = buckets.first().at
            val last = buckets.last().at
            if (first == last) .5f
            else ((buckets[i].at - first).toDouble() / (last - first)).toFloat()
        }
    if (!histogram && series.buckets.size > buckets.size)
        Empty(
            "Graphique limité aux 180 derniers points. Les statistiques et valeurs brutes couvrent toute la période filtrée."
        )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            if (histogram) "Nombre de mesures" else unit,
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            "${measureNumber(low)} → ${measureNumber(high)}",
            style = MaterialTheme.typography.labelMedium,
        )
    }
    Canvas(
        Modifier.fillMaxWidth()
            .height(210.dp)
            .testTag("measure-chart")
            .semantics { contentDescription = desc }
            .pointerInput(buckets, distribution, style, haptics) {
                detectTapGestures { position ->
                    val margin = 12.dp.toPx()
                    val fraction = ((position.x - margin) / (size.width - 2 * margin).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val next = (0 until count).minBy { abs(xFraction(it) - fraction) }
                    if (next != chosen && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    chosen = next
                }
            }
            .pointerInput(buckets, distribution, style, haptics) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val margin = 12.dp.toPx()
                    val fraction = ((change.position.x - margin) / (size.width - 2 * margin).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val next = (0 until count).minBy { abs(xFraction(it) - fraction) }
                    if (next != chosen && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    chosen = next
                }
            }
    ) {
        val margin = 12.dp.toPx()
        val width = (size.width - 2 * margin).coerceAtLeast(1f)
        val height = size.height - 2 * margin
        fun x(i: Int) = margin + width * xFraction(i)
        fun y(v: Double) = margin + height * (1 - (v - low) / span).toFloat()
        drawLine(selectedColor.copy(alpha = .35f), Offset(x(index), margin), Offset(x(index), size.height - margin), 1.dp.toPx())
        for (step in 0..4) {
            val yy = margin + height * step / 4
            drawLine(lineColor, Offset(margin, yy), Offset(size.width - margin, yy), 1.dp.toPx())
        }
        drawLine(
            lineColor,
            Offset(margin, margin),
            Offset(margin, size.height - margin),
            1.dp.toPx(),
        )
        if (histogram) {
            val barWidth = width / count * .75f
            distribution.forEachIndexed { i, bin ->
                val top = y(bin.count.toDouble())
                drawRect(
                    if (i == index) selectedColor else color.copy(alpha = .75f),
                    Offset(x(i) - barWidth / 2, top),
                    Size(barWidth, (size.height - margin - top).coerceAtLeast(0f)),
                )
            }
        } else {
            if (style == "line" && count > 1) {
                val path = Path()
                buckets.forEachIndexed { i, b ->
                    if (i == 0) path.moveTo(x(i), y(b.value(stat)))
                    else path.lineTo(x(i), y(b.value(stat)))
                }
                drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            buckets.forEachIndexed { i, b ->
                val c = if (i == index) selectedColor else color
                when (style) {
                    "bars" -> {
                        val gap =
                            (listOfNotNull(
                                    if (i > 0) x(i) - x(i - 1) else null,
                                    if (i < count - 1) x(i + 1) - x(i) else null,
                                )
                                .minOrNull() ?: 24.dp.toPx())
                        val barWidth = (gap * .65f).coerceIn(1.dp.toPx(), 24.dp.toPx())
                        drawRect(
                            c.copy(alpha = .8f),
                            Offset(x(i) - barWidth / 2, y(b.value(stat))),
                            Size(barWidth, (y(0.0) - y(b.value(stat))).coerceAtLeast(0f)),
                        )
                    }
                    "range" -> {
                        drawLine(
                            c,
                            Offset(x(i), y(b.summary.minimum)),
                            Offset(x(i), y(b.summary.maximum)),
                            3.dp.toPx(),
                        )
                        listOf(b.summary.minimum, b.summary.maximum).forEach { v ->
                            drawLine(
                                c,
                                Offset(x(i) - 4.dp.toPx(), y(v)),
                                Offset(x(i) + 4.dp.toPx(), y(v)),
                                2.dp.toPx(),
                            )
                        }
                        drawCircle(c, 4.dp.toPx(), Offset(x(i), y(b.summary.mean)))
                    }
                    else ->
                        drawCircle(
                            c,
                            (if (i == index) 5 else 3).dp.toPx(),
                            Offset(x(i), y(b.value(stat))),
                        )
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            if (histogram) "${measureNumber(distribution.first().lower)} $unit"
            else measureDate(buckets.first().at, zone),
            style = MaterialTheme.typography.labelSmall,
        )
        Text(
            if (histogram) "${measureNumber(distribution.last().upper)} $unit"
            else measureDate(buckets.last().at, zone),
            style = MaterialTheme.typography.labelSmall,
        )
    }
    Text(
        if (histogram) {
            val d = distribution[index]
            "${measureNumber(d.lower)} à ${measureNumber(d.upper)} $unit : ${d.count} mesures"
        } else {
            val b = buckets[index]
            // Bêta 0.46 : « 03 oct. 2026 · 00:00 · 1 mesure(s) » ; une heure n'est dite que si le regroupement en a une.
            "${measureDate(b.at, zone, !atMidnight(b.at, zone))} · ${measures(b.summary.count)} · " +
                (if (style == "range")
                    "${measureNumber(b.summary.minimum)} à ${measureNumber(b.summary.maximum)} $unit · moyenne ${measureNumber(b.summary.mean)} $unit"
                else "${measureNumber(b.value(stat))} $unit")
        },
        Modifier.testTag("measure-selected"),
        style = MaterialTheme.typography.bodyLarge,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton({
            if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            chosen = index - 1
        }, enabled = index > 0) { Text("Précédent") }
        TextButton({
            if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            chosen = index + 1
        }, enabled = index < count - 1) { Text("Suivant") }
    }
}

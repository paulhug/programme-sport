package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

/** Display only. The domain owns comparability, trends and conditional forecasts. */
internal data class AmbitionProgressPoint(val id: String, val at: Long, val value: Double,
    val readingFr: String, val estimated: Boolean, val comparisonKey: String, val source: ProgressSource? = null)
internal data class AmbitionProgressReading(val key: String, val titleFr: String,
    val points: List<AmbitionProgressPoint>, val trendFr: String, val forecastFr: String,
    val explanationFr: List<String>, val rangeFr: String, val health: Boolean = false,
    val reviewRecommended: Boolean = false, val reviewReasonFr: String? = null,
    val lowerIsBetter: Boolean = false) {
    val narrationScene: com.programmesport.FactNarrator.Scene get() =
        if (health) com.programmesport.FactNarrator.Scene.HEALTH else com.programmesport.FactNarrator.Scene.PROGRAM
}

@Composable
internal fun AmbitionProgress2027(readings: List<AmbitionProgressReading>,
    selectionMemory: ProgressPointSelectionMemory? = null,
    onOpenSource: ((ProgressSource) -> Unit)? = null,
    onAskSource: ((ProgressSource) -> Unit)? = null) {
    if (readings.isEmpty()) return
    val reviewProgramme = LocalWeekReview.current
    val memory = selectionMemory ?: remember { ProgressPointSelectionMemory() }
    val selections by memory.state.collectAsState()
    Column(Modifier.fillMaxWidth().testTag("ambition-progress"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Ta progression", style = MaterialTheme.typography.titleLarge)
        readings.forEach { reading ->
            key(reading.key) {
            val selected = selections[reading.key]
            val selectedPoint = ProgressPointSelection.resolve(reading, selected)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(reading.titleFr, style = MaterialTheme.typography.titleMedium)
                Text(reading.rangeFr, style = MaterialTheme.typography.bodySmall)
                if (reading.points.size >= 2) {
                    AmbitionProgressCurve(reading, selectedPoint?.id) { memory.select(reading.key, it) }
                    if (reading.lowerIsBetter) Text("Une valeur plus faible va vers le haut de cette courbe.",
                        Modifier.testTag("ambition-progress-direction"),style=MaterialTheme.typography.bodySmall)
                }
                if (selected != null && selectedPoint == null) {
                    Text("Le repère choisi ne figure plus dans cette lecture : il a été corrigé, retiré ou se trouve hors de la fenêtre affichée.",
                        Modifier.testTag("ambition-progress-selection-missing").semantics { liveRegion = LiveRegionMode.Polite })
                }
                selectedPoint?.let { point ->
                    val position = reading.points.indexOfFirst { it.id == point.id } + 1
                    Text("Repère $position sur ${reading.points.size} · ${point.readingFr}",
                        Modifier.testTag("ambition-progress-readout").semantics { liveRegion = LiveRegionMode.Polite })
                    point.source?.let { source ->
                        onOpenSource?.let { open -> OutlinedButton({ open(source) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .testTag("ambition-progress-open-source")) { Text("Ouvrir la source de ce repère") } }
                        if (source !is ProgressSource.RecordedObservation) onAskSource?.let { ask ->
                            TextButton({ ask(source) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-progress-ask-source")) {
                                Text("Demander sur cette source")
                            }
                        }
                    }
                }
                if (reading.points.size > 1) {
                    val previous = ProgressPointSelection.neighbor(reading, selected, -1)
                    val next = ProgressPointSelection.neighbor(reading, selected, 1)
                    ActionPair(Modifier.fillMaxWidth(), start = {
                        TextButton({ previous?.let { memory.select(reading.key, it.id) } }, enabled = previous != null,
                            modifier = Modifier.heightIn(min = 48.dp)) { Text("Repère précédent") }
                    }, end = {
                        TextButton({ next?.let { memory.select(reading.key, it.id) } }, enabled = next != null,
                            modifier = Modifier.heightIn(min = 48.dp)) { Text("Repère suivant") }
                    })
                }
                if (selected != null && reading.points.isNotEmpty()) TextButton({ memory.select(reading.key, null) },
                    Modifier.heightIn(min = 48.dp).testTag("ambition-progress-follow-latest")) { Text("Lire le dernier repère") }
                Text(reading.trendFr, Modifier.testTag("ambition-progress-trend"))
                Text(reading.forecastFr, Modifier.testTag("ambition-progress-forecast"))
                if (reading.reviewRecommended && reading.reviewReasonFr != null) {
                    Text(reading.reviewReasonFr, Modifier.testTag("ambition-progress-review-reason"))
                    reviewProgramme?.let { review ->
                        OutlinedButton(review, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-progress-review")) {
                            Text("Revoir la semaine proposée")
                        }
                    }
                }
                val facts = remember(reading) { listOf(reading.titleFr, reading.trendFr, reading.forecastFr) + reading.explanationFr }
                rememberScopedNarration(reading.narrationScene, facts, "Comprendre ta progression")?.let {
                    Text(it, Modifier.testTag("ambition-progress-ai"), style = MaterialTheme.typography.bodyMedium)
                }
                reading.explanationFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                var factsOpen by remember(reading.key) { mutableStateOf(false) }
                TextButton({ factsOpen = !factsOpen }, Modifier.heightIn(min = 48.dp)) {
                    Text(if (factsOpen) "Replier les mesures" else "Lire les mesures et leurs sources")
                }
                if (factsOpen) reading.points.takeLast(32).forEach { point ->
                    TextButton({ memory.select(reading.key, point.id) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(point.readingFr) }
                }
                HorizontalDivider()
            }
            }
        }
    }
}

@Composable
private fun AmbitionProgressCurve(reading: AmbitionProgressReading, selected: String?, onSelect: (String) -> Unit) {
    val measured = MaterialTheme.colorScheme.primary
    val estimated = MaterialTheme.colorScheme.tertiary
    val selectedColor = MaterialTheme.colorScheme.onSurface
    val points = reading.points
    val low = points.minOf { it.value }; val high = points.maxOf { it.value }
    val first = points.minOf { it.at }; val last = points.maxOf { it.at }
    Canvas(Modifier.fillMaxWidth().height(120.dp).testTag("ambition-progress-curve")
        .semantics {
            contentDescription = "${reading.titleFr}. ${reading.trendFr}. Points pleins : repères enregistrés ; points creux : estimations. Les mesures datées et leurs sources sont accessibles dessous."
            customActions = listOf(-1 to "Repère précédent", 1 to "Repère suivant").map { (offset, label) ->
                CustomAccessibilityAction(label) {
                    val point = if (selected == null) null else ProgressPointSelection.neighbor(reading, selected, offset)
                    if (point == null) false else { onSelect(point.id); true }
                }
            }
        }) {
        val margin = 8.dp.toPx()
        fun position(p: AmbitionProgressPoint): Offset = Offset(
            margin + ((p.at - first).toDouble() / (last - first).coerceAtLeast(1)).toFloat() * (size.width - margin * 2),
            margin + requireNotNull(ProgressReadingRules.pointY(p.value,low,high,reading.lowerIsBetter)) * (size.height - margin * 2))
        points.zipWithNext().forEach { (a, b) ->
            // Separate comparable series and long gaps; an unobserved period has no invented line.
            if (a.comparisonKey == b.comparisonKey && b.at - a.at <= 35L * 86_400_000 && a.estimated == b.estimated)
                drawLine(if (a.estimated) estimated else measured, position(a), position(b), 2.dp.toPx(),
                    pathEffect = if (a.estimated) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())) else null)
        }
        points.forEach { p ->
            val center = position(p)
            if (p.estimated) drawCircle(estimated, 4.dp.toPx(), center, style = Stroke(2.dp.toPx()))
            else drawCircle(measured, 4.dp.toPx(), center)
            if (p.id == selected) drawCircle(selectedColor, 7.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
        }
    }
}

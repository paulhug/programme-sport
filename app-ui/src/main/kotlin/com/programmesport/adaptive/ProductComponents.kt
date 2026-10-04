package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Three visual levels: one hero, summary tiles, then compact destination rows. */
@Composable internal fun ProductHero(eyebrow: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.background(Brush.linearGradient(listOf(colors.primaryContainer, colors.surfaceContainer)))
            .padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Overline(eyebrow)
            Text(title, style = MaterialTheme.typography.headlineLarge)
            content()
        }
    }
}

@Composable internal fun SummaryTile(label: String, value: String, unit: String?, detail: String,
    modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Metric(value, unit)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal data class ProductChartPoint(val id: String, val label: String, val value: Double?, val exact: String, val epochMillis: Long? = null)

/** Null is a gap, never zero. Exact observations stay available to TalkBack and in a paged table. */
@Composable internal fun ProductChart(points: List<ProductChartPoint>, unit: String, bars: Boolean = false,
    tag: String = "product-chart", onInspect: (ProductChartPoint) -> Unit = {}) {
    var selected by rememberSaveable(points.map { it.id }) { mutableStateOf<String?>(null) }
    var table by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable(points.map { it.id }) { mutableIntStateOf(0) }
    val actual = remember(points) { points.filter { it.value?.isFinite() == true } }
    val displayed = remember(points) { com.programmesport.ChartSampling.indices(points.map { it.value }) }
    val missing = remember(points) { IntArray(points.size + 1).also { counts -> points.forEachIndexed { i, p -> counts[i + 1] = counts[i] + if (p.value?.isFinite() == true) 0 else 1 } } }
    val timeAxis = points.isNotEmpty() && points.all { it.epochMillis != null } && points.zipWithNext().all { (a, b) -> a.epochMillis!! <= b.epochMillis!! }
    val firstTime = points.firstOrNull()?.epochMillis ?: 0L
    val lastTime = points.lastOrNull()?.epochMillis ?: 0L
    fun fraction(index: Int): Float = if (timeAxis && lastTime > firstTime) ((points[index].epochMillis!! - firstTime).toDouble() / (lastTime - firstTime)).toFloat()
        else if (points.size == 1) .5f else index.toFloat() / (points.size - 1)

    if (actual.isEmpty()) { Empty("Aucune valeur disponible sur cette période."); return }
    val low = if (bars) minOf(0.0, actual.minOf { it.value!! }) else actual.minOf { it.value!! }
    val high = actual.maxOf { it.value!! }
    val spread = (high - low).takeIf { it > 0.0 } ?: 1.0
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val inspected = points.firstOrNull { it.id == selected }
    Text(inspected?.let { "${it.label} · ${it.exact}" } ?: "Touchez un point pour sa valeur exacte · $unit",
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("$tag-inspected"))
    Canvas(Modifier.fillMaxWidth().height(152.dp).testTag(tag)
        .semantics { contentDescription = "Graphique de ${actual.size} observations en $unit. Valeurs exactes dans le tableau." }
        .pointerInput(points) { detectTapGestures { at ->
            val touch = ((at.x - 8f) / (size.width - 16f).coerceAtLeast(1f)).coerceIn(0f, 1f)
            val index = points.indices.minByOrNull { kotlin.math.abs(fraction(it) - touch) } ?: 0
            selected = points[index].id; onInspect(points[index])
        } }) {
        fun x(i: Int) = 8f + fraction(i) * (size.width - 16f)
        fun y(value: Double) = size.height - 8f - ((value - low) / spread * (size.height - 16f)).toFloat()
        repeat(3) { i -> val top = 8f + i * (size.height - 16f) / 2; drawLine(grid, Offset(0f, top), Offset(size.width, top), 1f) }
        displayed.forEachIndexed { position, i ->
            val point = points[i]
            val value = point.value?.takeIf(Double::isFinite) ?: return@forEachIndexed
            val at = Offset(x(i), y(value))
            if (bars) {
                val width = minOf(26f, size.width / points.size * .65f)
                val zero = y(0.0)
                drawRect(color, Offset(at.x - width / 2, minOf(at.y, zero)), Size(width, kotlin.math.abs(zero - at.y).coerceAtLeast(2f)))
            } else {
                val previous = displayed.getOrNull(position - 1)
                if (previous != null && missing[i + 1] == missing[previous]) points[previous].value?.takeIf(Double::isFinite)?.let { before ->
                    drawLine(color, Offset(x(previous), y(before)), at, 3.dp.toPx())
                }
                drawCircle(color, if (point.id == selected) 6.dp.toPx() else 3.dp.toPx(), at)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(points.first().label, style = MaterialTheme.typography.labelSmall)
        Text(points.last().label, style = MaterialTheme.typography.labelSmall)
    }
    if (displayed.size < points.size) Text("Courbe simplifiée : extrêmes et lacunes conservés. Le tableau contient les ${points.size} observations.", style = MaterialTheme.typography.bodySmall)
    TextButton({ table = !table }, Modifier.testTag("$tag-table")) { Text(if (table) "Masquer les valeurs" else "Toutes les valeurs exactes") }
    if (table) {
        points.drop(page * 20).take(20).forEach { point ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(point.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(point.exact, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            }
        }
        Row {
            TextButton({ page-- }, enabled = page > 0) { Text("Précédentes") }
            TextButton({ page++ }, enabled = (page + 1) * 20 < points.size) { Text("Suivantes") }
        }
    }
}

internal enum class ProductPeriod(val label: String, val days: Long?) {
    DAY("Jour", 1), WEEK("Semaine", 7), MONTH("Mois", 30), QUARTER("3 mois", 90), YEAR("Année", 365), ALL("Tout", null);
    fun start(end: LocalDate, first: LocalDate?) = days?.let { end.minusDays(it - 1) } ?: first ?: end.minusDays(29)
}

@Composable internal fun ProductPeriods(selected: ProductPeriod, change: (ProductPeriod) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProductPeriod.entries.forEach { period ->
            FilterChip(selected == period, { change(period) }, label = { Text(period.label) },
                modifier = Modifier.testTag("period-${period.name}"))
        }
    }
}

package com.programmesport.adaptive

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.number
import java.time.LocalDate
import com.programmesport.experience.chart.TimeGaps

/** Three visual levels: one hero, summary tiles, then compact destination rows. */
@Composable internal fun ProductHero(eyebrow: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    SignatureSurface(SignatureTone.CALM) {
        Overline(eyebrow)
        Text(title, style = MaterialTheme.typography.displaySmall)
        content()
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
    tag: String = "product-chart", inspectedId: String? = null, onInspect: (ProductChartPoint) -> Unit = {}) {
    var selected by rememberSaveable(points.map { it.id }) { mutableStateOf<String?>(null) }
    LaunchedEffect(inspectedId, points.map { it.id }) {
        if (inspectedId != null) selected = inspectedId.takeIf { id -> points.any { it.id == id } }
    }
    var table by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable(points.map { it.id }) { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val motion = rememberSportMotion()
    var revealed by remember(points.map { it.id }) { mutableStateOf(false) }
    LaunchedEffect(points.map { it.id }) { revealed = true }
    val reveal by animateFloatAsState(if (revealed) 1f else 0f,
        animationSpec = if (motion) spring(dampingRatio = 1f, stiffness = 180f) else snap(), label = "chart-reveal")
    val actual = remember(points) { points.filter { it.value?.isFinite() == true } }
    val displayed = remember(points) { com.programmesport.ChartSampling.indices(points.map { it.value }) }
    val missing = remember(points) { IntArray(points.size + 1).also { counts -> points.forEachIndexed { i, p -> counts[i + 1] = counts[i] + if (p.value?.isFinite() == true) 0 else 1 } } }
    val timeAxis = points.isNotEmpty() && points.all { it.epochMillis != null } && points.zipWithNext().all { (a, b) -> a.epochMillis!! <= b.epochMillis!! }
    // Lacunes (EXPERIENCE-2027) : ni ligne ni aire à travers une absence de mesure ; elles sont montrées et dites.
    val gaps = remember(points) { if (timeAxis) TimeGaps.of(points.map { it.epochMillis!! }) else emptyList() }
    val segment = remember(points) { if (timeAxis) TimeGaps.segments(points.map { it.epochMillis!! }) else IntArray(points.size) }
    val isolated = remember(points) { BooleanArray(points.size) { i -> segment.getOrNull(i - 1) != segment[i] && segment.getOrNull(i + 1) != segment[i] } }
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
    fun inspect(position: Float, width: Int) {
        val touch = ((position - 8f) / (width - 16f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        val index = points.indices.minByOrNull { kotlin.math.abs(fraction(it) - touch) } ?: return
        val point = points[index]
        if (point.id != selected) {
            selected = point.id
            if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onInspect(point)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Min ${number(actual.minOf { it.value!! })}", style = MaterialTheme.typography.labelSmall)
        Text("Max ${number(high)} $unit", style = MaterialTheme.typography.labelSmall)
    }
    Text(inspected?.let { "${it.label} · ${it.exact}" } ?: "Touchez un point pour sa valeur exacte · $unit",
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("$tag-inspected"))
    Canvas(Modifier.fillMaxWidth().height(152.dp).testTag(tag)
        .semantics { contentDescription = "Graphique de ${actual.size} observations en $unit. ${TimeGaps.summaryFr(gaps)?.let { "$it " } ?: ""}Valeurs exactes dans le tableau." }
        .pointerInput(points, haptics) { detectTapGestures { at -> inspect(at.x, size.width) } }
        .pointerInput(points, haptics) {
            detectHorizontalDragGestures(onDragStart = { inspect(it.x, size.width) }) { change, _ ->
                inspect(change.position.x, size.width)
            }
        }) {
        fun x(i: Int) = 8f + fraction(i) * (size.width - 16f)
        fun y(value: Double) = if (high == low && !bars) size.height / 2f
            else size.height - 8f - ((value - low) / spread * (size.height - 16f)).toFloat()
        repeat(3) { i -> val top = 8f + i * (size.height - 16f) / 2; drawLine(grid, Offset(0f, top), Offset(size.width, top), 1f) }
        gaps.forEach { gap -> drawRect(grid.copy(alpha = .28f), Offset(x(gap.afterIndex), 0f), Size((x(gap.afterIndex + 1) - x(gap.afterIndex)).coerceAtLeast(1f), size.height)) }
        clipRect(right = size.width * reveal.coerceIn(0f, 1f)) {
        if (!bars) {
            var run = mutableListOf<Int>()
            fun fillRun() {
                if (run.size < 2) return
                val area = Path().apply {
                    moveTo(x(run.first()), size.height - 8f)
                    run.forEach { i -> lineTo(x(i), y(points[i].value!!)) }
                    lineTo(x(run.last()), size.height - 8f); close()
                }
                drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = .22f), color.copy(alpha = .01f))))
            }
            displayed.forEach { i ->
                if (points[i].value?.isFinite() != true || run.lastOrNull()?.let { missing[i + 1] != missing[it] || segment[i] != segment[it] } == true) {
                    fillRun(); run = mutableListOf()
                }
                if (points[i].value?.isFinite() == true) run.add(i)
            }
            fillRun()
        }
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
                if (previous != null && missing[i + 1] == missing[previous] && segment[i] == segment[previous]) points[previous].value?.takeIf(Double::isFinite)?.let { before ->
                    drawLine(color, Offset(x(previous), y(before)), at, 3.dp.toPx(), cap = StrokeCap.Round)
                }
                if (displayed.size <= 16 || point.id == selected || isolated[i]) drawCircle(color, if (point.id == selected) 6.dp.toPx() else 3.dp.toPx(), at)
            }
        }
        points.indexOfFirst { it.id == selected }.takeIf { it >= 0 }?.let { i ->
            drawLine(color.copy(alpha = .5f), Offset(x(i), 0f), Offset(x(i), size.height), 1.dp.toPx())
            points[i].value?.takeIf(Double::isFinite)?.let { value ->
                drawCircle(color.copy(alpha = .18f), 12.dp.toPx(), Offset(x(i), y(value)))
                drawCircle(color, 5.dp.toPx(), Offset(x(i), y(value)))
            }
        }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(points.first().label, style = MaterialTheme.typography.labelSmall)
        Text(points.last().label, style = MaterialTheme.typography.labelSmall)
    }
    TimeGaps.summaryFr(gaps)?.let { Text("$it La ligne s'interrompt : rien n'est tracé entre les mesures.", Modifier.testTag("$tag-gaps"), style = MaterialTheme.typography.bodySmall) }
    if (displayed.size < points.size) Text("Courbe simplifiée : extrêmes et lacunes conservés. Le tableau contient les ${points.size} observations.", style = MaterialTheme.typography.bodySmall)
    Row {
        val selectedIndex = points.indexOfFirst { it.id == selected }
        TextButton({ val i = (selectedIndex - 1).coerceAtLeast(0); selected = points[i].id; onInspect(points[i]) }, enabled = selectedIndex > 0) { Text("Point précédent") }
        TextButton({ val i = (selectedIndex + 1).coerceAtLeast(0); selected = points[i].id; onInspect(points[i]) }, enabled = selectedIndex < points.lastIndex) { Text("Point suivant") }
    }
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

/** Keep this before horizontalScroll: only the viewport's right edge fades, until the end is reached.
 * An alpha mask lets the actual page show through, in either theme, without covering touch targets. */
internal fun Modifier.rightOverflowFade(scrollState: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (scrollState.canScrollForward) {
                val width = minOf(24.dp.toPx(), size.width)
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.White, Color.Transparent),
                        startX = size.width - width, endX = size.width),
                    topLeft = Offset(size.width - width, 0f), size = Size(width, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

internal enum class ProductPeriod(val label: String, val days: Long?) {
    DAY("Jour", 1), WEEK("Semaine", 7), MONTH("Mois", 30), QUARTER("3 mois", 90), YEAR("Année", 365), ALL("Tout", null);
    fun start(end: LocalDate, first: LocalDate?) = days?.let { end.minusDays(it - 1) } ?: first?.coerceAtMost(end) ?: end.minusDays(29)
}

@Composable internal fun ProductPeriods(selected: ProductPeriod, change: (ProductPeriod) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProductPeriod.entries.forEach { period ->
            FilterChip(selected == period, { change(period) }, label = { Text(period.label) },
                modifier = Modifier.testTag("period-${period.name}"))
        }
    }
}

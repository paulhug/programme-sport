package com.programmesport.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.experience.health.*

/**
 * Graphes Santé 2027 : ils ne calculent rien, ils rejouent les scènes du moteur pur (positions,
 * lacunes, plages, marques) avec la grammaire HEALTH-2027 §3. Le toucher et le glissé désignent
 * toujours une observation réelle de la scène ; TalkBack lit la description et peut parcourir les
 * mesures par actions. La couleur n'est jamais seule : forme, contour et hachures disent l'état.
 */
internal object HealthHues {
    /** Teinte de famille (clair, sombre) ; « Autres mesures » prend la couleur neutre du thème. */
    private val HUES = mapOf(
        HealthFamily.SLEEP to (Color(0xFF5558C4) to Color(0xFFA2A5F6)),
        HealthFamily.CARDIO to (Color(0xFFB8436A) to Color(0xFFEE7C9F)),
        HealthFamily.ACTIVITY to (Color(0xFF3B7F55) to Color(0xFF74C28F)),
        HealthFamily.BODY to (Color(0xFF2A7480) to Color(0xFF63C4CF)),
        HealthFamily.RECOVERY to (Color(0xFF9A6A12) to Color(0xFFE3B45C)),
        HealthFamily.NUTRITION to (Color(0xFF6F6430) to Color(0xFFC9BB7C)),
    )

    @Composable fun of(family: HealthFamily): Color {
        val dark = MaterialTheme.colorScheme.background.luminance() < .2f
        return HUES[family]?.let { if (dark) it.second else it.first } ?: MaterialTheme.colorScheme.onSurfaceVariant
    }

    @Composable fun stage(stage: String): Color {
        val base = of(HealthFamily.SLEEP)
        return when (stage) {
            "DEEP" -> base
            "REM", "SLEEPING" -> base.copy(alpha = .62f)
            "LIGHT" -> base.copy(alpha = .38f)
            "AWAKE", "OUT_OF_BED" -> base.copy(alpha = .16f)
            else -> MaterialTheme.colorScheme.outline
        }
    }
}

/**
 * Marges des graphes en pixels de l'écran courant (jamais des pixels bruts, qui rognent les étiquettes en haute densité).
 * Le haut et la bande des dates suivent la hauteur réelle des étiquettes d'axe ([line]) : avec un texte agrandi, la
 * dernière valeur, centrée sur le bas du tracé, touchait la date posée dessous. [extra] : ce dont le graphe grandit
 * pour garder sa zone tracée (nul à 100 %).
 */
private class ChartPx(val right: Float, val top: Float, val bottom: Float, val gutter: Float, val line: Float, val extra: Dp)

@Composable private fun chartPx(style: TextStyle, measurer: TextMeasurer): ChartPx = with(LocalDensity.current) {
    val line = remember(style, measurer) { measurer.measure("0 h", style).size.height.toFloat() }
    val top = maxOf(8.dp.toPx(), line / 2 + 1.dp.toPx()); val bottom = maxOf(22.dp.toPx(), line * 1.5f + 3.dp.toPx())
    ChartPx(8.dp.toPx(), top, bottom, 6.dp.toPx(), line, (top - 8.dp.toPx() + bottom - 22.dp.toPx()).toDp())
}

/** Marge gauche = l'étiquette d'axe la plus large réellement mesurée, plus une gouttière. */
@Composable private fun axisLeft(ticks: List<AxisTick>, style: TextStyle, measurer: TextMeasurer, px: ChartPx): Float =
    remember(ticks, style, px.gutter) { (ticks.maxOfOrNull { measurer.measure(it.labelFr, style).size.width } ?: 0) + px.gutter * 2 }

/** Révélation à l'ouverture (une fois) ; état final immédiat en mouvement réduit ou hors premier plan. */
@Composable private fun reveal(key: Any?): Float {
    val motion = rememberForegroundMotion()
    val progress = remember(key) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(key, motion) { if (motion) progress.animateTo(1f, tween(520)) else progress.snapTo(1f) }
    return progress.value
}

/**
 * Une étiquette de l'axe horizontal, centrée sous son repère et posée en bas du tracé. Si elle chevaucherait la
 * précédente ([free] : premier x libre), elle est omise : avec un texte agrandi sur un écran étroit, les dates
 * se marchaient dessus. Retourne le nouveau premier x libre.
 */
private fun DrawScope.drawXLabel(m: TextLayoutResult, cx: Float, free: Float): Float {
    val x = (cx - m.size.width / 2).coerceIn(0f, (size.width - m.size.width).coerceAtLeast(0f))
    if (x < free) return free
    drawText(m, topLeft = Offset(x, size.height - m.size.height))
    return x + m.size.width + 6.dp.toPx()
}

private fun DrawScope.hatch(x0: Float, x1: Float, top: Float, bottom: Float, color: Color) {
    if (x1 - x0 < .5f) return
    clipRect(x0, top, x1, bottom) {
        var x = x0 - (bottom - top)
        while (x < x1) { drawLine(color, Offset(x, bottom), Offset(x + (bottom - top), top), 1.4f); x += 6.dp.toPx() }
    }
}

@Composable
internal fun HealthSeriesChart(scene: SeriesScene, color: Color, selectedId: String?, onSelect: (SeriesPoint) -> Unit,
                               modifier: Modifier = Modifier, height: Dp = 170.dp, tag: String = "health-series-chart",
                               context: List<ContextBand> = emptyList()) {
    val sleepTint = HealthHues.of(HealthFamily.SLEEP); val moveTint = HealthHues.of(HealthFamily.ACTIVITY)
    val ink = MaterialTheme.colorScheme.onSurface; val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant; val surface = MaterialTheme.colorScheme.surface
    val measurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current; val haptics = LocalSportHaptics.current
    val shown = reveal(scene.key to scene.window)
    val current by rememberUpdatedState(selectedId)
    val label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = muted)
    val px = chartPx(label, measurer); val left = axisLeft(scene.yTicks, label, measurer, px); val right = px.right; val top = px.top; val bottom = px.bottom
    fun pick(x: Float, width: Float) {
        val f = ((x - left) / (width - left - right)).coerceIn(0f, 1f)
        val p = SeriesComposer.inspect(scene, f) ?: return
        if (p.obs.id != current) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(p) }
    }
    Canvas(modifier.fillMaxWidth().height(height + px.extra).testTag(tag)
        .semantics {
            contentDescription = scene.descriptionFr
            customActions = listOf(
                CustomAccessibilityAction("Mesure précédente") { SeriesComposer.step(scene, current, -1)?.let(onSelect); true },
                CustomAccessibilityAction("Mesure suivante") { SeriesComposer.step(scene, current, 1)?.let(onSelect); true },
            )
        }
        .pointerInput(scene) { detectTapGestures { pick(it.x, size.width.toFloat()) } }
        .pointerInput(scene) { detectHorizontalDragGestures(onDragStart = { pick(it.x, size.width.toFloat()) }) { c, _ -> c.consume(); pick(c.position.x, size.width.toFloat()) } }) {
        val w = size.width - left - right; val h = size.height - top - bottom
        fun X(x: Float) = left + x * w
        fun Y(y: Float) = top + y * h
        scene.yTicks.forEach { t ->
            drawLine(grid, Offset(left, Y(t.position)), Offset(size.width - right, Y(t.position)), 1f)
            val m = measurer.measure(t.labelFr, label); drawText(m, topLeft = Offset(left - 4.dp.toPx() - m.size.width, Y(t.position) - m.size.height / 2))
        }
        var free = 0f
        scene.xTicks.forEach { t -> free = drawXLabel(measurer.measure(t.labelFr, label), X(t.position), free) }
        // Contexte reçu (nuit, séance) : un fond et un liseré, jamais une cause ; le détail est dans la liste sous le graphe.
        context.forEach { c ->
            val tint = if (c.sleep) sleepTint else moveTint
            val x0 = X(c.x0); val width = (X(c.x1) - x0).coerceAtLeast(1f)
            drawRect(tint.copy(alpha = .10f), Offset(x0, top), Size(width, h))
            drawRect(tint.copy(alpha = .7f), Offset(x0, top), Size(width, 3.dp.toPx()))
            val m = measurer.measure(if (c.sleep) "nuit" else "séance", label.copy(color = tint))
            if (m.size.width + 6.dp.toPx() < width) drawText(m, topLeft = Offset(x0 + 3.dp.toPx(), top + 4.dp.toPx()))
        }
        // Après maintenant : rien n'a pu être mesuré ; aucun fond, pour ne pas ressembler à un contexte.
        scene.nowX?.let { nx ->
            drawLine(muted, Offset(X(nx), top), Offset(X(nx), top + h), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
            val m = measurer.measure("maintenant", label)
            if (X(nx) + 3.dp.toPx() + m.size.width < size.width - right) drawText(m, topLeft = Offset(X(nx) + 3.dp.toPx(), top + 4.dp.toPx()))
        }
        scene.gaps.forEach { g -> hatch(X(g.x0), X(g.x1), top, top + h, grid) }
        scene.usual?.let { u -> drawRect(color.copy(alpha = .10f), Offset(left, Y(u.y0)), Size(w, (Y(u.y1) - Y(u.y0)).coerceAtLeast(1f))) }
        clipRect(right = left + w * shown) {
            scene.envelopes.forEach { e -> drawLine(color.copy(alpha = .55f), Offset(X((e.x0 + e.x1) / 2), Y(e.high.y)), Offset(X((e.x0 + e.x1) / 2), Y(e.low.y)), 2.4.dp.toPx(), StrokeCap.Round) }
            val pts = scene.points
            val path = Path()
            pts.forEachIndexed { i, p -> if (i > 0 && pts[i - 1].segment == p.segment) path.lineTo(X(p.x), Y(p.y)) else path.moveTo(X(p.x), Y(p.y)) }
            if (pts.size > 1) drawPath(path, color.copy(alpha = if (scene.dense) .5f else 1f), style = Stroke(if (scene.dense) 1.dp.toPx() else 2.dp.toPx()))
            pts.forEachIndexed { i, p ->
                val isolated = (i == 0 || pts[i - 1].segment != p.segment) && (i == pts.lastIndex || pts[i + 1].segment != p.segment)
                if (pts.size <= 40 || isolated) drawCircle(color, if (isolated) 3.4.dp.toPx() else 2.6.dp.toPx(), Offset(X(p.x), Y(p.y)))
            }
        }
        scene.points.firstOrNull { it.obs.id == selectedId }?.let { p ->
            drawLine(ink, Offset(X(p.x), top), Offset(X(p.x), top + h), 1f)
            drawCircle(color.copy(alpha = .18f), 10.dp.toPx(), Offset(X(p.x), Y(p.y)))
            drawCircle(surface, 6.dp.toPx(), Offset(X(p.x), Y(p.y))); drawCircle(color, 4.5.dp.toPx(), Offset(X(p.x), Y(p.y)))
        }
    }
}

@Composable
internal fun HealthDaysChart(scene: DailyScene, color: Color, selectedDay: java.time.LocalDate?, onSelect: (DaySlot.Present) -> Unit,
                             modifier: Modifier = Modifier, height: Dp = 150.dp, tag: String = "health-days-chart") {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant; val grid = MaterialTheme.colorScheme.outlineVariant; val ink = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val measurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current; val haptics = LocalSportHaptics.current
    val shown = reveal(scene.key to scene.from)
    val present = remember(scene) { scene.slots.filterIsInstance<DaySlot.Present>() }
    val current by rememberUpdatedState(selectedDay)
    val label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = muted)
    val px = chartPx(label, measurer); val left = axisLeft(scene.yTicks, label, measurer, px); val right = px.right; val top = px.top; val bottom = px.bottom
    // Longues périodes : un repère par mois (« oct. ») ; sinon le jour du mois, un sur n.
    val dayLabels = remember(scene) {
        val long = scene.slots.size > 62
        val every = maxOf(1, (scene.slots.size + 6) / 7)
        scene.slots.mapIndexedNotNull { i, s ->
            when {
                long -> if (s.day.dayOfMonth == 1) i to java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.FRENCH).format(s.day).trimEnd('.') else null
                i % every == 0 || i == scene.slots.lastIndex -> i to "%02d".format(s.day.dayOfMonth)
                else -> null
            }
        }.toMap()
    }
    fun pick(x: Float, width: Float) {
        val f = ((x - left) / (width - left - right)).coerceIn(0f, 1f)
        val s = present.minByOrNull { kotlin.math.abs((it.x0 + it.x1) / 2 - f) } ?: return
        if (s.day != current) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(s) }
    }
    fun step(d: Int) { val i = present.indexOfFirst { it.day == current }; present.getOrNull(if (i < 0) present.lastIndex else (i + d).coerceIn(0, present.lastIndex))?.let(onSelect) }
    Canvas(modifier.fillMaxWidth().height(height + px.extra).testTag(tag)
        .semantics {
            contentDescription = scene.descriptionFr + " " + scene.captionFr
            customActions = listOf(CustomAccessibilityAction("Jour précédent avec mesure") { step(-1); true }, CustomAccessibilityAction("Jour suivant avec mesure") { step(1); true })
        }
        .pointerInput(scene) { detectTapGestures { pick(it.x, size.width.toFloat()) } }
        .pointerInput(scene) { detectHorizontalDragGestures(onDragStart = { pick(it.x, size.width.toFloat()) }) { c, _ -> c.consume(); pick(c.position.x, size.width.toFloat()) } }) {
        val w = size.width - left - right; val h = size.height - top - bottom
        fun X(x: Float) = left + x * w
        fun Y(y: Float) = top + y * h
        scene.yTicks.forEach { t ->
            drawLine(grid, Offset(left, Y(t.position)), Offset(size.width - right, Y(t.position)), 1f)
            val m = measurer.measure(t.labelFr, label); drawText(m, topLeft = Offset(left - 4.dp.toPx() - m.size.width, Y(t.position) - m.size.height / 2))
        }
        scene.usual?.let { u -> drawRect(color.copy(alpha = .10f), Offset(left, Y(u.y0)), Size(w, (Y(u.y1) - Y(u.y0)).coerceAtLeast(1f))) }
        var free = 0f
        scene.slots.forEachIndexed { i, s ->
            val x0 = X(s.x0); val x1 = X(s.x1); val cx = (x0 + x1) / 2; val bw = ((x1 - x0) * .68f).coerceAtLeast(1.5f)
            dayLabels[i]?.let { text -> free = drawXLabel(measurer.measure(text, label), cx, free) }
            when (s) {
                is DaySlot.Absent -> if (scene.expectsDaily) hatch(x0 + .5f, x1 - .5f, top, top + h, grid)
                // Avant l'archive : rien n'a jamais été reçu ; ni barre, ni hachure.
                is DaySlot.BeforeHistory, is DaySlot.Future -> Unit
                is DaySlot.Present -> {
                    val selected = s.day == selectedDay
                    if (scene.bars) {
                        // La barre part de la ligne du zéro (bas du tracé) et monte jusqu'à sa valeur.
                        val barTop = Y(s.y); val base = top + h; val full = base - barTop; val hh = (full * shown).coerceAtLeast(1.5f)
                        if (s.partial) drawRoundRect(color, Offset(cx - bw / 2, base - hh), Size(bw, hh), CornerRadius(3f), style = Stroke(1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
                        else drawRoundRect(color, Offset(cx - bw / 2, base - hh), Size(bw, hh), CornerRadius(3f))
                        if (selected) drawRoundRect(ink, Offset(cx - bw / 2 - 2, barTop - 2), Size(bw + 4, full + 2), CornerRadius(4f), style = Stroke(1.5.dp.toPx()))
                    } else {
                        val c = Offset(cx, Y(s.y))
                        if (selected) drawCircle(color.copy(alpha = .18f), 10.dp.toPx(), c)
                        if (s.partial) { drawCircle(surface, 3.6.dp.toPx(), c); drawCircle(color, 3.6.dp.toPx(), c, style = Stroke(1.6.dp.toPx())) }
                        else drawCircle(color, (if (selected) 4.6.dp else 3.4.dp).toPx() * shown.coerceAtLeast(.2f), c)
                    }
                }
            }
        }
    }
}

@Composable
internal fun HealthHypnogram(night: NightView, mini: Boolean, modifier: Modifier = Modifier, onBand: (SleepStageBand) -> Unit = {}) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant; val grid = MaterialTheme.colorScheme.outlineVariant
    val measurer = rememberTextMeasurer()
    val label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = muted)
    // Texte agrandi : chaque couloir garde la hauteur de son nom, la marge gauche sa largeur (au plus 45 % du graphe),
    // la bande des heures la hauteur de ses repères.
    val density = LocalDensity.current
    val names = remember(night.lanes, label, measurer) { night.lanes.map { measurer.measure(it.labelFr, label).size } }
    val nameW = names.maxOfOrNull { it.width } ?: 0; val nameH = names.maxOfOrNull { it.height } ?: 0
    val laneH = if (mini) 9.dp else with(density) { maxOf(24.dp, nameH.toDp() + 6.dp) }
    val band = if (mini) 2.dp else with(density) { maxOf(22.dp, (nameH * 1.15f).toDp() + 4.dp) }
    fun laneLeft(width: Float) = if (mini) 0f else with(density) { minOf(maxOf(72.dp.toPx(), nameW + 8.dp.toPx()), width * .45f) }
    val colors = night.lanes.associate { it.stage to HealthHues.stage(it.stage) }
    val shown = reveal(night.id)
    Canvas(modifier.fillMaxWidth().height(laneH * night.lanes.size.coerceAtLeast(1) + band).testTag(if (mini) "health-hypnogram-mini" else "health-hypnogram")
        .semantics { contentDescription = night.descriptionFr + " " + night.stageTotalsFr.joinToString(", ") { "${it.first} ${it.second}" } }
        .pointerInput(night, laneH) { detectTapGestures { p ->
            val left = laneLeft(size.width.toFloat()); val f = (p.x - left) / (size.width - left)
            val lane = (p.y / laneH.toPx()).toInt()
            night.bands.firstOrNull { it.lane == lane && f >= it.x0 && f <= it.x1 }?.let(onBand)
        } }) {
        val left = laneLeft(size.width); val w = size.width - left; val lh = laneH.toPx()
        if (!mini) night.lanes.forEachIndexed { i, ln ->
            val m = measurer.measure(ln.labelFr, label); drawText(m, topLeft = Offset(0f, i * lh + (lh - m.size.height) / 2))
            drawLine(grid, Offset(left, (i + 1) * lh), Offset(size.width, (i + 1) * lh), 1f)
        }
        clipRect(right = left + w * shown) {
            night.bands.forEach { b ->
                drawRoundRect(colors[b.stage] ?: muted, Offset(left + b.x0 * w, b.lane * lh + 2f), Size(((b.x1 - b.x0) * w).coerceAtLeast(1f), lh - 4f), CornerRadius(if (mini) 2f else 4f))
            }
        }
        var free = 0f
        if (!mini) night.hourTicks.forEach { t -> free = drawXLabel(measurer.measure(t.labelFr, label), left + t.position * w, free) }
    }
}

/** Repères de jours sous un graphe nuit par nuit : le jour du mois du réveil, un sur n. */
private fun nightDayLabels(days: List<java.time.LocalDate>): Map<Int, String> {
    val every = maxOf(1, (days.size + 6) / 7)
    return days.mapIndexedNotNull { i, d -> if (i % every == 0 || i == days.lastIndex) i to "%02d".format(d.dayOfMonth) else null }.toMap()
}

/**
 * Coucher et réveil reçus, nuit par nuit. Toucher ou glisser choisit une nuit (lecture exacte sous le
 * graphe) ; les actions d'accessibilité passent d'une nuit reçue à l'autre.
 */
@Composable
internal fun HealthRegularityChart(r: Regularity, selected: java.time.LocalDate?, onSelect: (RegularitySlot) -> Unit, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant; val grid = MaterialTheme.colorScheme.outlineVariant; val ink = MaterialTheme.colorScheme.onSurface
    val color = HealthHues.of(HealthFamily.SLEEP); val measurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current; val haptics = LocalSportHaptics.current
    val label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = muted)
    val labels = remember(r) { nightDayLabels(r.slots.map { it.wakeDay }) }
    val received = remember(r) { r.slots.filter { it.nightId != null } }
    val current by rememberUpdatedState(selected)
    fun pick(x: Float, left: Float, width: Float) {
        val n = r.slots.size.coerceAtLeast(1)
        val s = r.slots.getOrNull((((x - left) / (width - left)) * n).toInt().coerceIn(0, n - 1)) ?: return
        if (s.wakeDay != current) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(s) }
    }
    fun step(d: Int) { val i = received.indexOfFirst { it.wakeDay == current }; received.getOrNull(if (i < 0) received.lastIndex else (i + d).coerceIn(0, received.lastIndex))?.let(onSelect) }
    // Marge gauche mesurée (« 18 h » ne se coupe plus) ; zone tracée assez haute pour que les heures ne se chevauchent pas.
    val px = chartPx(label, measurer); val left = axisLeft(r.ticks, label, measurer, px)
    val plot = with(LocalDensity.current) { maxOf(150.dp, ((r.ticks.size - 1).coerceAtLeast(1) * (px.line + 2.dp.toPx())).toDp()) }
    Canvas(modifier.fillMaxWidth().height(plot + 30.dp + px.extra).testTag("health-sleep-regularity")
        .semantics {
            contentDescription = "Régularité : coucher et réveil de ${r.nights} nuits enregistrées. " + listOfNotNull(r.bedSpreadFr, r.wakeSpreadFr).joinToString(" ")
            customActions = listOf(CustomAccessibilityAction("Nuit précédente") { step(-1); true }, CustomAccessibilityAction("Nuit suivante") { step(1); true })
        }
        .pointerInput(r, left) { detectTapGestures { pick(it.x, left, size.width.toFloat()) } }
        .pointerInput(r, left) { detectHorizontalDragGestures(onDragStart = { pick(it.x, left, size.width.toFloat()) }) { c, _ -> c.consume(); pick(c.position.x, left, size.width.toFloat()) } }) {
        val top = px.top; val h = size.height - top - px.bottom; val w = size.width - left; val n = r.slots.size.coerceAtLeast(1)
        r.ticks.forEach { t -> drawLine(grid, Offset(left, top + t.position * h), Offset(size.width, top + t.position * h), 1f); val m = measurer.measure(t.labelFr, label); drawText(m, topLeft = Offset(left - 4.dp.toPx() - m.size.width, top + t.position * h - m.size.height / 2)) }
        var free = 0f
        r.slots.forEachIndexed { i, s ->
            val cx = left + (i + .5f) / n * w
            labels[i]?.let { text -> free = drawXLabel(measurer.measure(text, label), cx, free) }
            if (s.wakeDay == selected) drawRect(ink.copy(alpha = .08f), Offset(left + i.toFloat() / n * w, top), Size(w / n, h))
            if (s.bedX != null && s.wakeX != null) drawLine(if (s.wakeDay == selected) ink else color, Offset(cx, top + s.bedX!! * h), Offset(cx, top + s.wakeX!! * h), (w / n * .55f).coerceAtLeast(2f), StrokeCap.Round)
            else if (s.nightId == null) drawCircle(grid, 2f, Offset(cx, top + h - 3f))
        }
    }
}

/**
 * Durées nuit par nuit : barre = durée fournie par la source, trait = fenêtre coucher → réveil. Même
 * manipulation que la régularité ; un jour sans nuit reçue est hachuré, jamais une barre nulle.
 */
@Composable
internal fun HealthNightTrendChart(t: NightTrend, selected: java.time.LocalDate?, onSelect: (NightTrendSlot) -> Unit, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant; val grid = MaterialTheme.colorScheme.outlineVariant; val ink = MaterialTheme.colorScheme.onSurface
    val color = HealthHues.of(HealthFamily.SLEEP); val measurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current; val haptics = LocalSportHaptics.current
    val label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = muted)
    val shown = reveal(t.slots.firstOrNull()?.wakeDay)
    val labels = remember(t) { nightDayLabels(t.slots.map { it.wakeDay }) }
    val received = remember(t) { t.slots.filter { it.nightId != null } }
    val current by rememberUpdatedState(selected)
    val px = chartPx(label, measurer); val left = axisLeft(t.yTicks, label, measurer, px); val right = px.right; val top = px.top; val bottom = px.bottom
    fun pick(x: Float, width: Float) {
        val f = ((x - left) / (width - left - right)).coerceIn(0f, 1f)
        val s = t.slots.minByOrNull { kotlin.math.abs((it.x0 + it.x1) / 2 - f) } ?: return
        if (s.wakeDay != current) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(s) }
    }
    fun step(d: Int) { val i = received.indexOfFirst { it.wakeDay == current }; received.getOrNull(if (i < 0) received.lastIndex else (i + d).coerceIn(0, received.lastIndex))?.let(onSelect) }
    Canvas(modifier.fillMaxWidth().height(150.dp + px.extra).testTag("health-sleep-trend")
        .semantics {
            contentDescription = t.captionFr + (t.unusual?.let { " " + it.textFr } ?: "")
            customActions = listOf(CustomAccessibilityAction("Nuit précédente") { step(-1); true }, CustomAccessibilityAction("Nuit suivante") { step(1); true })
        }
        .pointerInput(t) { detectTapGestures { pick(it.x, size.width.toFloat()) } }
        .pointerInput(t) { detectHorizontalDragGestures(onDragStart = { pick(it.x, size.width.toFloat()) }) { c, _ -> c.consume(); pick(c.position.x, size.width.toFloat()) } }) {
        val w = size.width - left - right; val h = size.height - top - bottom
        t.yTicks.forEach { k -> drawLine(grid, Offset(left, top + k.position * h), Offset(size.width - right, top + k.position * h), 1f); val m = measurer.measure(k.labelFr, label); drawText(m, topLeft = Offset(left - 4.dp.toPx() - m.size.width, top + k.position * h - m.size.height / 2)) }
        var free = 0f
        t.slots.forEachIndexed { i, s ->
            val x0 = left + s.x0 * w; val x1 = left + s.x1 * w; val cx = (x0 + x1) / 2; val bw = ((x1 - x0) * .6f).coerceAtLeast(1.5f)
            labels[i]?.let { text -> free = drawXLabel(measurer.measure(text, label), cx, free) }
            if (s.wakeDay == selected) drawRect(ink.copy(alpha = .08f), Offset(x0, top), Size(x1 - x0, h))
            if (s.nightId == null) { hatch(x0, x1, top, top + h, grid); return@forEachIndexed }
            s.providedY?.let { y -> val hh = (top + h - (top + y * h)) * shown; drawRoundRect(color.copy(alpha = .85f), Offset(cx - bw / 2, top + h - hh), Size(bw, hh), CornerRadius(3f)) }
            s.windowY?.let { y -> drawLine(ink, Offset(cx - bw / 2 - 1, top + y * h), Offset(cx + bw / 2 + 1, top + y * h), 1.4.dp.toPx()) }
        }
    }
}

@Composable
internal fun HealthDistributionChart(d: Distribution, color: Color, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant; val measurer = rememberTextMeasurer()
    val label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = muted)
    val max = d.bins.maxOf { it.count }.coerceAtLeast(1)
    val shown = reveal(d.observations)
    Canvas(modifier.fillMaxWidth().height((d.bins.size * 18 + 4).dp).testTag("health-distribution").semantics { contentDescription = d.descriptionFr + " " + d.captionFr }) {
        val left = 84.dp.toPx(); val w = size.width - left - 36.dp.toPx(); val row = 18.dp.toPx()
        d.bins.forEachIndexed { i, b ->
            val y = i * row
            val m = measurer.measure(b.labelFr.substringBefore(" :"), label); drawText(m, topLeft = Offset(left - 6.dp.toPx() - m.size.width, y + (row - m.size.height) / 2))
            val bw = (b.count.toFloat() / max * w * shown).let { if (b.count > 0) it.coerceAtLeast(1f) else 0f }
            drawRoundRect(color.copy(alpha = .8f), Offset(left, y + 4f), Size(bw, row - 8f), CornerRadius(3f))
            val c = measurer.measure("${b.count}", label); drawText(c, topLeft = Offset(left + bw + 4.dp.toPx(), y + (row - c.size.height) / 2))
        }
    }
}

@Composable
internal fun HealthPressureChart(p: PressureScene, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant; val grid = MaterialTheme.colorScheme.outlineVariant; val surface = MaterialTheme.colorScheme.surface
    val color = HealthHues.of(HealthFamily.CARDIO); val measurer = rememberTextMeasurer()
    val label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = muted)
    val px = chartPx(label, measurer); val left = axisLeft(p.yTicks, label, measurer, px); val right = px.right; val top = px.top; val bottom = px.bottom
    Canvas(modifier.fillMaxWidth().height(160.dp + px.extra).testTag("health-pressure").semantics { contentDescription = p.descriptionFr }) {
        val w = size.width - left - right; val h = size.height - top - bottom
        p.yTicks.forEach { t -> drawLine(grid, Offset(left, top + t.position * h), Offset(size.width - right, top + t.position * h), 1f); val m = measurer.measure(t.labelFr, label); drawText(m, topLeft = Offset(left - 4.dp.toPx() - m.size.width, top + t.position * h - m.size.height / 2)) }
        var free = 0f
        p.xTicks.forEach { t -> free = drawXLabel(measurer.measure(t.labelFr, label), left + t.position * w, free) }
        p.pairs.forEach { q ->
            val x = left + q.x * w; val ys = top + q.ySys * h; val yd = top + q.yDia * h
            drawLine(color, Offset(x, ys), Offset(x, yd), 3.dp.toPx(), StrokeCap.Round)
            drawCircle(color, 3.6.dp.toPx(), Offset(x, ys))
            drawCircle(surface, 3.6.dp.toPx(), Offset(x, yd)); drawCircle(color, 3.6.dp.toPx(), Offset(x, yd), style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
internal fun HealthWeeksChart(a: ActivityScene, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant; val grid = MaterialTheme.colorScheme.outlineVariant
    val color = HealthHues.of(HealthFamily.ACTIVITY); val measurer = rememberTextMeasurer()
    val label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = muted)
    val shown = reveal(a.weeks.firstOrNull()?.monday)
    val px = chartPx(label, measurer); val top = px.top; val bottom = px.bottom
    Canvas(modifier.fillMaxWidth().height(110.dp + px.extra).testTag("health-weeks").semantics {
        contentDescription = a.weeks.joinToString(". ") { "${it.weekFr} : ${it.sessions} séance${if (it.sessions > 1) "s" else ""}" }
    }) {
        val w = size.width - 8f; val h = size.height - bottom - top
        drawLine(grid, Offset(0f, top + h), Offset(size.width, top + h), 1f)
        a.weeks.forEach { wk ->
            val x0 = wk.x0 * w; val x1 = wk.x1 * w; val bw = (x1 - x0) * .6f; val cx = (x0 + x1) / 2
            val hh = (h - wk.y * h) * shown
            if (wk.sessions > 0) drawRoundRect(color, Offset(cx - bw / 2, top + h - hh), Size(bw, hh.coerceAtLeast(2f)), CornerRadius(3f))
        }
        var free = 0f
        a.weekTicks.forEach { t -> free = drawXLabel(measurer.measure(t.labelFr, label), t.position * w, free) }
    }
}


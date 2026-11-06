@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import com.programmesport.UserTrajectoryFacts

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.Plan
import com.programmesport.experience.timeline.*
import com.programmesport.experience.ambition.AmbitionPathFeedScene
import com.programmesport.experience.ambition.AmbitionPathTimeline
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * P5 — LE FIL DU TEMPS (écran). Une rivière horizontale : le passé à gauche en couleurs pleines (faits du journal),
 * la ligne « Maintenant » qui brille, puis le futur en contours (intentions du planning) qui se perd dans le brouillard
 * au-delà de l'horizon. Le fil lumineux relie les hauteurs, plein dans le passé, pointillé dans le futur.
 *
 * On traverse sa vie en faisant glisser la rivière sous le curseur central : la lentille, dessous, lit la période
 * visée et ouvre chaque évènement à sa source (bilan, fiche, aperçu de séance, planning, objectif). Le pincement change
 * d'échelle (jours → années) ; les puces font de même sans geste. TalkBack lit chaque période et dispose des actions
 * « période précédente / suivante / maintenant ».
 */
private val RIVER_BG = Color(0xFF0C0810)
private val GOLD = Color(0xFFE9B865)
private val EMBER = Color(0xFFFF5A3F)
private val SCAN = Color(0xFF8C7BFF)

internal fun laneColor(l: Lane): Color = when (l) {
    Lane.STRENGTH -> Color(0xFFFF5A3F); Lane.RUN -> Color(0xFFFF9446); Lane.WALK -> Color(0xFFE9B865)
    Lane.BIKE -> Color(0xFF4FD1C5); Lane.SWIM -> Color(0xFF3FA9FF); Lane.CLIMB -> Color(0xFF9BE564)
    Lane.COMBAT -> Color(0xFFB04BFF); Lane.MOBILITY -> Color(0xFF8C7BFF); Lane.OTHER -> Color(0xFF9A9AA8)
}

private fun bucketWidthDp(s: TimeScale) = when (s) { TimeScale.DAYS -> 20f; TimeScale.WEEKS -> 24f; TimeScale.MONTHS -> 34f; TimeScale.YEARS -> 13f }

internal data class LifeThreadData(val scenes: Map<TimeScale, LifeTimelineScene>, val plans: Map<String, Plan>, val planningReadable: Boolean,
    val conditions: List<ConditionalLine> = emptyList(),
    /** Lectures P6 (actuelle d'abord, puis hypothèses), remplies par l'adaptateur de Codex ; vide tant qu'il n'est pas relié. */
    val arms: List<FutureArm> = emptyList())

/** Hôte : lit le journal et le planning réels, calcule les quatre échelles hors du fil principal. */
@Composable
internal fun LifeThread2027(
    vm: AppModel,
    state: Snapshot,
    openActivity: (String) -> Unit,
    resumeLive: () -> Unit,
    preview: (Plan) -> Unit,
    openGoal: (String) -> Unit,
    nowMillis: () -> Long = System::currentTimeMillis,
    focusRequest: String? = null,
    consumeFocus: () -> Unit = {},
    pathFeed: AmbitionPathFeedScene = AmbitionPathFeedScene(),
    onReviewPath: ((String) -> Unit)? = null,
) {
    val sport by vm.sportState.collectAsState()
    val simulation by vm.trajectoryState.collectAsState()
    var planningOpen by rememberSaveable { mutableStateOf(false) }
    // Échelle et période lue vivent au-dessus du calcul : un recalcul (minute qui passe, écriture) ne les perd pas.
    var scaleName by rememberSaveable { mutableStateOf(TimeScale.WEEKS.name) }
    var focusDay by rememberSaveable { mutableStateOf<String?>(null) }
    // Une lentille ou le brief peut demander une date : le Fil s'y place (en jours), une seule fois.
    LaunchedEffect(focusRequest) { focusRequest?.let { focusDay = it; scaleName = TimeScale.DAYS.name; consumeFocus() } }
    if (planningOpen) {
        BackHandler { planningOpen = false }
        SportPlanningScreen(vm, { planningOpen = false }, preview, openGoal = { planningOpen = false; openGoal(it) })
        return
    }
    var now by remember { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); now = nowMillis() } }
    val zoneId = AmbitionPathFeedClock.presentationZone(state.settings).id
    // D-10 : avec l'accès Santé, l'archive seule étend le Fil (date d'index uniquement, aucune activité déduite).
    val healthOrigin = rememberTimelineHealthOrigin(state.settings.assistantHealthAccess, ZoneId.of(zoneId))
    val data = computed(state.entries, sport?.revision, now / 60_000, zoneId, healthOrigin, pathFeed.events) {
        if (sport == null || actionVisibleHeads(sport!!.entries) != actionVisibleHeads(state.entries)) return@computed null
        val zone = ZoneId.of(zoneId)
        val planning = sport?.let { s -> runCatching { SportPlanningBinding.input(vm.pack, s, now, zoneId) }.getOrNull() }
        val names = vm.pack.tests.associate { it.id to it.name }
        val live = state.live
        val commitments=sport?.let { s -> runCatching { SportPlanningBinding.commitments(vm.pack,s,now,zoneId) }.getOrNull() }
        val input = TimelineInput(state.activities, state.tests, state.pain, state.goals, planning?.first,
            live?.let { it.id to it.started }, live?.plan?.name, now, zone, { names[it] ?: it }, commitments=commitments,
            healthOrigin = healthOrigin)
        val events = LifeTimeline.events(input)
        val plans = planning?.second?.proposals.orEmpty().mapNotNull { p -> p.proposal.plan?.plan?.let { it.id to it } }.toMap()
        LifeThreadData(TimeScale.entries.associateWith { AmbitionPathTimeline.scene(input, it, pathFeed.events, events) }, plans, planning != null,
            runCatching { LifeTimeline.conditions(planning?.first) }.getOrDefault(emptyList()))
    }
    // Never retain proposed events from a previous journal revision during recomputation.
    val ready = data.value?.copy(arms=simulation.reading?.takeIf {reading->sport?.let {vm.trajectoryController.current(it,now)}===reading}?.arms.orEmpty())
    if (ready == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(data.error ?: "Le fil se tisse…", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("timeline-loading"))
        }
        return
    }
    LifeThreadScreen(ready, TimeScale.valueOf(scaleName), focusDay, { scaleName = it.name }, { focusDay = it }, healthBand = { bucket ->
        val zone = ZoneId.of(zoneId)
        val day = bucket.end.minusDays(1)
        TimelineHealthBand(state.settings.assistantHealthAccess,day,zone,state.entries,java.time.Instant.ofEpochMilli(now),from=bucket.start)
    },simulationContent={
        val currentSport=sport?.takeIf {actionVisibleHeads(it.entries)==actionVisibleHeads(state.entries)}
        if(currentSport!=null) TrajectorySimulationPanel(vm,currentSport,now,ready.arms)
        else Text("Lecture du journal pour la simulation…")
    }, pathFeed = pathFeed, onReviewPath = onReviewPath) { ref ->
        when (ref) {
            is TimelineRef.ActivityRef -> openActivity(ref.id)
            is TimelineRef.LiveRef -> resumeLive()
            is TimelineRef.ProposalRef -> ref.planId?.let(ready.plans::get)?.let(preview) ?: run { planningOpen = true }
            is TimelineRef.PlannedRef -> planningOpen = true
            is TimelineRef.GoalRef -> openGoal(ref.id)
            is TimelineRef.TestRef, is TimelineRef.PainRef -> Unit
        }
    }
}

@Composable
internal fun LifeThreadScreen(data: LifeThreadData, scale: TimeScale, focusDay: String?, setScale: (TimeScale) -> Unit,
    setFocus: (String) -> Unit, healthBand: (@Composable (Bucket) -> Unit)? = null, simulationContent:(@Composable ()->Unit)?=null,
    pathFeed: AmbitionPathFeedScene = AmbitionPathFeedScene(), onReviewPath: ((String) -> Unit)? = null,
    open: (TimelineRef) -> Unit) {
    val scene = data.scenes.getValue(scale)
    // La période lue garde sa date au changement d'échelle.
    val focusIndex = (focusDay?.let { scene.bucketOf(java.time.LocalDate.parse(it)) } ?: -1).takeIf { it >= 0 } ?: scene.nowIndex.coerceAtLeast(0)
    val motion = rememberSportMotion()
    val u = universe(Universe.TODAY)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("timeline"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ThreadHeader(scene.summary, u)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeScale.entries.forEach { s ->
                FilterChip(s == scale, { setScale(s) }, { Text(s.labelFr) }, Modifier.testTag("timeline-scale-${s.name}"))
            }
        }
        val pathCounts = if (onReviewPath == null) emptyMap() else pathFeed.events
            .groupingBy { scene.bucketOf(it.day) }.eachCount().filterKeys { it >= 0 }
        River(scene, focusIndex, motion, { i -> setFocus(scene.buckets[i].start.toString()) }, setScale, pathCounts)
        val selected = scene.buckets[focusIndex]
        val decisions = if (onReviewPath == null) emptyList() else pathFeed.events.filter { selected.contains(it.day) }
        Lens(scene, selected, data.planningReadable, open, data.conditions, decisions.isNotEmpty())
        // Path decisions remain documentary rows: never inject them into sporting buckets, totals or AI narration.
        if (onReviewPath != null) {
            if (decisions.isNotEmpty()) Column(Modifier.padding(horizontal = 16.dp).testTag("timeline-path-decisions"),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Décisions du chemin", style = MaterialTheme.typography.titleMedium)
                AmbitionPathDecisions2027(decisions, onReviewPath)
            }
            if (pathFeed.unavailable.any { it.visibleInFeed }) AmbitionPathDay2027(
                pathFeed.copy(events = emptyList(), notices = emptyList()), onReviewPath, Modifier.padding(horizontal = 16.dp))
        }
        healthBand?.invoke(scene.buckets[focusIndex])
        Futures(scene, data.conditions, data.arms,simulationContent)
        Legend(scene.summary)
        if (pathCounts.isNotEmpty()) Text("Cercle creux : une décision sur ton chemin.",
            Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ThreadHeader(summary: TimelineSummary, u: UniversePalette) {
    Surface(shape = RoundedCornerShape(32.dp), color = Color.Transparent, modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
        .semantics(mergeDescendants = true) {}.testTag("timeline-header")) {
        HeroBackground(u) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("LE FIL DU TEMPS", style = SportType.overline, color = u.onHeroMuted)
                val years = summary.yearsFr
                if (years != null) {
                    val n = years.substringBefore(" ")
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(n, style = SportType.hero.copy(fontSize = 76.sp, lineHeight = 72.sp), color = u.onHero)
                        Text(years.substringAfter(" "), style = MaterialTheme.typography.titleMedium, color = u.onHero, modifier = Modifier.padding(bottom = 12.dp))
                    }
                } else Text("Ta vie sportive", style = MaterialTheme.typography.headlineMedium, color = u.onHero)
                Text(summary.headlineFr, style = MaterialTheme.typography.bodyMedium, color = u.onHeroMuted)
                if (summary.lanes.isNotEmpty()) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    summary.lanes.take(9).forEach { Box(Modifier.size(12.dp).clip(CircleShape).background(laneColor(it))) }
                }
            }
        }
    }
}

@Composable
private fun River(scene: LifeTimelineScene, focus: Int, motion: Boolean, select: (Int) -> Unit, rescale: (TimeScale) -> Unit,
    pathCounts: Map<Int, Int> = emptyMap()) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val bw = with(density) { bucketWidthDp(scene.scale).dp.toPx() }
    val n = scene.buckets.size
    // A refreshed calendar can keep the same scale/count while its dates move.
    // Running pointer handlers must select from that calendar, like accessibility actions.
    val currentSelect by rememberUpdatedState(select)
    val scope = rememberCoroutineScope()
    // Décalage = position (px) du centre du seau lu ; le curseur reste au milieu, la rivière glisse dessous.
    val offset = remember(scene.scale) { Animatable(focus * bw + bw / 2) }
    LaunchedEffect(scene.scale, focus) { if (abs(offset.value - (focus * bw + bw / 2)) > bw) offset.snapTo(focus * bw + bw / 2) }
    fun indexAt(px: Float) = (px / bw).toInt().coerceIn(0, n - 1)
    fun settle(i: Int) { scope.launch { val target = i * bw + bw / 2; if (motion) offset.animateTo(target, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) else offset.snapTo(target) } }
    var lastTick by remember { mutableIntStateOf(focus) }
    val measurer = rememberTextMeasurer()
    // Étiquettes du dessin à taille graphique fixe : en grand texte, la lentille et TalkBack portent la lecture ;
    // des graduations agrandies se chevaucheraient dans la rivière.
    val px12 = with(density) { 12.dp.toSp() }; val px11 = with(density) { 11.dp.toSp() }
    val tickStyle = TextStyle(fontFamily = Numerals2027, fontSize = px12, color = Color.White.copy(alpha = .62f))
    val nowStyle = TextStyle(fontFamily = Display2027, fontSize = px11, color = GOLD, letterSpacing = 1.2.sp)
    val fogStyle = TextStyle(fontFamily = Display2027, fontSize = px11, color = Color.White.copy(alpha = .55f), letterSpacing = 1.2.sp)
    val focused = scene.buckets[focus]
    val actions = listOf(
        CustomAccessibilityAction("Période précédente") { if (focus > 0) { select(focus - 1); settle(focus - 1) }; true },
        CustomAccessibilityAction("Période suivante") { if (focus < n - 1) { select(focus + 1); settle(focus + 1) }; true },
        CustomAccessibilityAction("Revenir à maintenant") { if (scene.nowIndex >= 0) { select(scene.nowIndex); settle(scene.nowIndex) }; true },
    )
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(248.dp).clip(RoundedCornerShape(28.dp)).background(RIVER_BG)
        .semantics {
            val paths = pathCounts[focus] ?: 0
            val pathLabel = if (paths == 1) "1 décision de chemin" else "$paths décisions de chemin"
            val description = if (focused.isEmpty && paths > 0) "${focused.labelFr}, $pathLabel, aucune activité sportive enregistrée."
                else LifeTimeline.describeFr(focused) + if (paths > 0) ", $pathLabel" else ""
            contentDescription = "Le fil du temps, échelle ${scene.scale.labelFr.lowercase()}. $description"
            customActions = actions
        }
        .testTag("timeline-river")
        .pointerInput(scene.scale, n) {
            detectHorizontalDragGestures(onDragEnd = { settle(indexAt(offset.value)) }) { change, dx ->
                change.consume()
                scope.launch { offset.snapTo((offset.value - dx).coerceIn(0f, n * bw - 1f)) }
                val i = indexAt(offset.value - dx)
                if (i != lastTick) { lastTick = i; currentSelect(i); haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            }
        }
        .pointerInput(scene.scale) {
            // Pincement à deux doigts : seulement quand deux pointeurs sont posés, le défilement vertical reste libre.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                var zoom = 1f
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } >= 2) {
                        zoom *= event.calculateZoom()
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
                val i = scene.scale.ordinal
                if (zoom > 1.5f && i > 0) rescale(TimeScale.entries[i - 1])
                if (zoom < .67f && i < TimeScale.entries.size - 1) rescale(TimeScale.entries[i + 1])
            }
        }
        .pointerInput(scene.scale, n) {
            detectTapGestures { p ->
                val i = indexAt(offset.value + (p.x - size.width / 2f))
                currentSelect(i); settle(i); haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val left = offset.value - cx
            val first = (left / bw).toInt().coerceAtLeast(0)
            val last = ((left + size.width) / bw).toInt().coerceAtMost(n - 1)
            val base = size.height * .68f
            val top = 34.dp.toPx()
            val usable = base - top
            fun x(i: Int) = i * bw - left
            fun h(seconds: Long) = (usable * (seconds.toFloat() / scene.peakSeconds)).coerceAtMost(usable)
            // Brouillard : au-delà de l'horizon du planning.
            val fogStart = scene.buckets.indexOfFirst { it.temporal == Temporal.FOG }
            if (fogStart in 0..last) {
                val fx = x(fogStart).coerceAtLeast(0f)
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF2A2340).copy(alpha = .85f)), fx, fx + 120.dp.toPx()),
                    Offset(fx, 0f), Size(size.width - fx, size.height))
                // Sous la ligne de base : jamais sur « Maintenant », même quand l'horizon est proche.
                drawText(measurer, "BROUILLARD", Offset(fx + 8.dp.toPx(), base + 34.dp.toPx()), fogStyle, softWrap = false)
            }
            // Ligne de base.
            drawLine(Color.White.copy(alpha = .14f), Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
            val gap = (bw * .18f).coerceAtLeast(1.5f)
            val r = CornerRadius(minOf(bw * .3f, 6.dp.toPx()))
            val points = ArrayList<Pair<Offset, Boolean>>()
            var tickEnd = Float.NEGATIVE_INFINITY
            for (i in first..last) {
                val b = scene.buckets[i]
                val bx = x(i) + gap / 2; val w = bw - gap
                // Faits : piles pleines par famille.
                var y = base
                scene.lanes.forEach { l ->
                    val s = b.doneSeconds[l] ?: 0L
                    if (s > 0) { val hh = h(s); drawRoundRect(laneColor(l), Offset(bx, y - hh), Size(w, hh), r); y -= hh }
                }
                // Activité sans durée connue : une perle posée, jamais une hauteur inventée.
                if (b.unknownDuration > 0) drawCircle(Color.White.copy(alpha = .8f), minOf(w / 2, 3.dp.toPx()), Offset(bx + w / 2, y - 6.dp.toPx()))
                // Intentions : contours pointillés, à côté des faits (le jour même, les deux coexistent).
                if (b.intendedTotalSeconds > 0) {
                    // Prévu (engagement) : contour plein ; proposé (Coach) : contour pointillé, posé au-dessus.
                    var iy = base
                    listOf(b.plannedSeconds to false, b.proposedSeconds to true).forEach { (part, dashed) ->
                        scene.lanes.forEach { l ->
                            val s = part[l] ?: 0L
                            if (s > 0) {
                                val hh = h(s)
                                drawRoundRect(laneColor(l).copy(alpha = if (dashed) .1f else .2f), Offset(bx, iy - hh), Size(w, hh), r)
                                drawRoundRect(laneColor(l).copy(alpha = .9f), Offset(bx, iy - hh), Size(w, hh), r,
                                    style = Stroke(1.4.dp.toPx(), pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5f, 4f)) else null))
                                iy -= hh
                            }
                        }
                    }
                } else if (b.plannedCount + b.proposedCount > 0) drawCircle(GOLD.copy(alpha = .8f), 3.dp.toPx(), Offset(bx + w / 2, base - 6.dp.toPx()), style = Stroke(1.5f))
                val height = maxOf(b.doneTotalSeconds, b.intendedTotalSeconds)
                points += Offset(bx + w / 2, base - h(height) - 4.dp.toPx()) to (b.temporal == Temporal.PAST || b.temporal == Temporal.NOW)
                // Repères sous la ligne : tests (losange or), douleurs (braise), échéances (drapeau).
                var my = base + 12.dp.toPx()
                if (b.tests > 0) { diamond(Offset(bx + w / 2, my), 4.5.dp.toPx(), GOLD); my += 11.dp.toPx() }
                if (b.pains > 0) { drawCircle(EMBER, 3.5.dp.toPx(), Offset(bx + w / 2, my)); my += 11.dp.toPx() }
                if ((pathCounts[i] ?: 0) > 0) drawCircle(GOLD, 3.5.dp.toPx(), Offset(bx + w / 2, my), style = Stroke(1.5.dp.toPx()))
                if (b.deadlines > 0) {
                    drawLine(GOLD.copy(alpha = .7f), Offset(bx + w / 2, top - 10.dp.toPx()), Offset(bx + w / 2, base), 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    diamond(Offset(bx + w / 2, top - 12.dp.toPx()), 6.dp.toPx(), GOLD)
                }
                b.tickFr?.let { t ->
                    val layout = measurer.measure(t, tickStyle, softWrap = false)
                    if (x(i) > tickEnd + 6.dp.toPx()) {
                        drawText(layout, topLeft = Offset(x(i), size.height - layout.size.height - 10.dp.toPx()))
                        tickEnd = x(i) + layout.size.width
                    }
                }
            }
            // Le fil : une courbe douce sur les hauteurs, pleine dans le passé, pointillée dans le futur.
            if (points.size > 1) {
                fun path(range: List<Pair<Offset, Boolean>>) = Path().apply {
                    moveTo(range.first().first.x, range.first().first.y)
                    for (k in 1 until range.size) {
                        val a = range[k - 1].first; val b = range[k].first; val mx = (a.x + b.x) / 2
                        cubicTo(mx, a.y, mx, b.y, b.x, b.y)
                    }
                }
                val split = points.indexOfLast { it.second }
                val past = if (split >= 0) points.subList(0, split + 1) else emptyList()
                val future = points.subList((split).coerceAtLeast(0), points.size)
                if (past.size > 1) {
                    drawPath(path(past), GOLD.copy(alpha = .25f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(path(past), GOLD, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                }
                if (future.size > 1) drawPath(path(future), GOLD.copy(alpha = .7f),
                    style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
            }
            // Maintenant.
            if (scene.nowIndex in first..last) {
                val nx = x(scene.nowIndex) + bw / 2
                drawLine(Brush.verticalGradient(listOf(Color.Transparent, GOLD, GOLD.copy(alpha = .2f))), Offset(nx, 8.dp.toPx()), Offset(nx, size.height - 30.dp.toPx()), 2.dp.toPx())
                drawCircle(GOLD.copy(alpha = .25f), 9.dp.toPx(), Offset(nx, base)); drawCircle(GOLD, 4.dp.toPx(), Offset(nx, base))
                drawText(measurer, "MAINTENANT", Offset(nx + 6.dp.toPx(), 10.dp.toPx()), nowStyle, softWrap = false)
            }
            // Le curseur de lecture : une colonne de verre au centre.
            drawRoundRect(Color.White.copy(alpha = .07f), Offset(cx - bw / 2, 0f), Size(bw, size.height), CornerRadius(bw / 2))
            drawLine(SCAN.copy(alpha = .9f), Offset(cx, size.height - 26.dp.toPx()), Offset(cx, size.height - 4.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

private fun DrawScope.diamond(c: Offset, r: Float, color: Color) {
    drawPath(Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close() }, color)
}

@Composable
private fun Lens(scene: LifeTimelineScene, b: Bucket, planningReadable: Boolean, open: (TimelineRef) -> Unit, conditions: List<ConditionalLine> = emptyList(),
    hasPathDecisions: Boolean = false) {
    val (tag, chip) = when (b.temporal) {
        Temporal.PAST -> "past" to "Faits du journal"; Temporal.NOW -> "now" to "Maintenant"
        Temporal.KNOWN_FUTURE -> "future" to "Intentions"; Temporal.FOG -> "fog" to "Au-delà du planning"
    }
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("timeline-lens")) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(b.labelFr, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).testTag("timeline-lens-title"))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip({}, { Text(chip) }, Modifier.testTag("timeline-lens-$tag"), enabled = false)
                LocalAsk.current?.let { ask ->
                    TextButton({ ask(com.programmesport.experience.copilot.SelfNode.Period(b.start, b.end)) }, modifier = Modifier.testTag("timeline-lens-ask")) { Text("Demander") }
                }
            }
            // IA-6 : le récit d'une période passée, rédigé par l'IA en ligne sur les faits ci-dessous (aucune intention, aucun futur).
            if (b.temporal == Temporal.PAST && !b.isEmpty) PeriodStory(b)
            val figures = LifeTimeline.lensFiguresFr(b)
            if (figures.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {}) {
                figures.forEach { (v, label) ->
                    Column {
                        Text(v, style = SportType.metric.copy(fontSize = 34.sp, lineHeight = 34.sp))
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (b.doneSeconds.isNotEmpty()) LaneBar(scene, b)
            if (b.isEmpty) Text(if (hasPathDecisions) "Aucune activité sportive enregistrée sur cette période."
                else LifeTimeline.emptyLensFr(b, scene), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("timeline-lens-empty"))
            if (!planningReadable && b.temporal != Temporal.PAST)
                Text("Une partie du planning n'a pas pu être lue : aucun créneau inconnu n'est inventé, tes données sont intactes.", style = MaterialTheme.typography.bodySmall)
            val shown = b.events.sortedWith(compareBy<TimelineEvent> { !it.nature.isFact }.thenByDescending { it.at }).take(30)
            shown.forEach { EventCard(it, open) }
            if (conditions.isNotEmpty() && (b.temporal == Temporal.NOW || b.temporal == Temporal.KNOWN_FUTURE)) Column(
                Modifier.testTag("timeline-lens-conditions"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SOUS CONDITIONS", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                conditions.forEach { c ->
                    Text(c.titleFr, style = MaterialTheme.typography.titleSmall)
                    Text(c.whyFr, style = MaterialTheme.typography.bodySmall)
                    c.reasonsFr.take(3).forEach { Text("· $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (b.events.size > shown.size) Text("Et ${b.events.size - shown.size} autres : resserre l'échelle pour les voir.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LaneBar(scene: LifeTimelineScene, b: Bucket) {
    val total = b.doneTotalSeconds.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
            scene.lanes.forEach { l -> b.doneSeconds[l]?.let { s -> Box(Modifier.weight(s.toFloat() / total).fillMaxHeight().background(laneColor(l))) } }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            scene.lanes.forEach { l -> b.doneSeconds[l]?.let { s ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(laneColor(l)))
                    Text("${l.labelFr} ${LifeTimeline.durationFr(s)}", style = MaterialTheme.typography.labelMedium)
                }
            } }
        }
    }
}

@Composable
private fun EventCard(e: TimelineEvent, open: (TimelineRef) -> Unit) {
    val clickable = e.ref !is TimelineRef.TestRef && e.ref !is TimelineRef.PainRef
    val fact = e.nature.isFact
    val accent = e.lane?.let(::laneColor) ?: when (e.nature) { Nature.TEST, Nature.DEADLINE -> GOLD; Nature.PAIN -> EMBER; else -> SCAN }
    val shape = RoundedCornerShape(20.dp)
    val body: @Composable () -> Unit = {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(if (fact) accent else Color.Transparent)) {
                if (!fact) Canvas(Modifier.fillMaxSize()) { drawCircle(accent, size.minDimension / 2 - 1f, style = Stroke(2f)) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(e.titleFr, style = MaterialTheme.typography.titleSmall)
                Text(e.detailFr, style = MaterialTheme.typography.bodySmall)
                Text("${e.nature.labelFr} · ${e.sourceFr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                e.caveatFr?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    val world = LocalSelfWorld.current
    val node: com.programmesport.experience.copilot.SelfNode? = when (val r = e.ref) {
        is TimelineRef.ActivityRef -> world?.let { com.programmesport.experience.copilot.MorningBrief.nodeOf(r.id, it) } ?: com.programmesport.experience.copilot.SelfNode.Activity(r.id)
        is TimelineRef.TestRef -> com.programmesport.experience.copilot.SelfNode.Test(r.id)
        is TimelineRef.GoalRef -> com.programmesport.experience.copilot.SelfNode.Goal(r.id)
        else -> null
    }
    val modifier = Modifier.fillMaxWidth().askable(node, e.titleFr).testTag("timeline-event-${e.id}")
    if (clickable) Surface(onClick = { open(e.ref) }, shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) { body() }
    else Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier.semantics(mergeDescendants = true) {}) { body() }
}

/**
 * Les avenirs : la trajectoire telle qu'elle est (prévu, proposé, sous conditions, sur l'horizon réel du planning) et
 * la place de l'hypothèse. Sans simulateur relié, la colonne « Et si » le dit, sans tracer aucune courbe.
 */
@Composable
private fun Futures(scene: LifeTimelineScene, conditions: List<ConditionalLine>, arms: List<FutureArm> = emptyList(),simulationContent:(@Composable ()->Unit)?=null) {
    val colors = MaterialTheme.colorScheme
    val ahead = scene.buckets.filter { it.temporal == Temporal.NOW || it.temporal == Temporal.KNOWN_FUTURE }.flatMap { it.events }
        .filter { !it.nature.isFact && it.nature != Nature.DEADLINE && !it.day.isAfter(scene.horizon) }
    val planned = ahead.filter { it.nature == Nature.PLANNED }; val proposed = ahead.filter { it.nature == Nature.PROPOSED }
    fun minutes(l: List<TimelineEvent>) = l.mapNotNull { it.seconds }.sum()
    Surface(shape = RoundedCornerShape(28.dp), color = colors.surfaceContainerLow, modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("timeline-futures")) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("AVENIRS", style = SportType.overline, color = colors.onSurfaceVariant)
            Text("Tel qu'il est, jusqu'au ${java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.FRENCH).format(scene.horizon)}",
                style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("timeline-futures-current")) {
                FutureFigure("${planned.size}", "prévu" + if (planned.size > 1) "s" else "", minutes(planned))
                FutureFigure("${proposed.size}", "proposé" + if (proposed.size > 1) "s" else "", minutes(proposed))
                FutureFigure("${conditions.size}", "sous conditions", null)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                StateSwatch(filled = true, dashed = false); Text("accompli", style = MaterialTheme.typography.labelMedium)
                StateSwatch(filled = false, dashed = false); Text("prévu", style = MaterialTheme.typography.labelMedium)
                StateSwatch(filled = false, dashed = true); Text("proposé", style = MaterialTheme.typography.labelMedium)
            }
            HorizontalDivider()
            Text("Et si…", style = MaterialTheme.typography.titleMedium)
            if(simulationContent!=null) simulationContent()
            else if (arms.size >= 2) FuturesCompare2027(arms)
            else if (scene.projections.isEmpty()) Text(LifeTimeline.P6_PENDING_FR, style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant, modifier = Modifier.testTag("timeline-futures-pending"))
            Text("Une hypothèse se lira à côté de la trajectoire actuelle, en fantôme, avec ses écarts expliqués (suspendre un cours, décaler une échéance, restriction temporaire, semaine de voyage, autre budget hebdomadaire). L'adopter passera par une validation.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun FutureFigure(value: String, label: String, minutes: Long?) {
    Column {
        Text(value, style = SportType.metric.copy(fontSize = 30.sp, lineHeight = 32.sp))
        Text(label + (minutes?.takeIf { it > 0 }?.let { " · ${LifeTimeline.durationFr(it)}" } ?: ""), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StateSwatch(filled: Boolean, dashed: Boolean) {
    val c = Color(0xFFFF9446)
    Canvas(Modifier.size(width = 14.dp, height = 18.dp)) {
        val r = CornerRadius(3.dp.toPx())
        if (filled) drawRoundRect(c, cornerRadius = r)
        else drawRoundRect(c, cornerRadius = r, style = Stroke(1.5.dp.toPx(), pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4f, 3f)) else null))
    }
}

@Composable
private fun Legend(summary: TimelineSummary? = null) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        summary?.beforeSportFr?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("timeline-legend-before-sport"))
        }
        Text("Plein : un fait du journal. Contour plein : un engagement prévu. Contour pointillé : une séance proposée par le Coach. Perle blanche : une activité sans durée connue, jamais comptée zéro. Losange or : un test. Point braise : une douleur déclarée. Drapeau : une échéance.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("La bande Santé lit les mesures reçues sur la période visée, avec ton autorisation et leurs sources séparées. Un jour sans mesure reste inconnu.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PeriodStory(b: Bucket) {
    val facts = remember(b) {
        LifeTimeline.lensFiguresFr(b).map { (v, label) -> "$v $label" } +
            b.events.filter { it.nature.isFact }.sortedBy { it.at }.take(12).map { "${it.titleFr} · ${it.detailFr} (${it.sourceFr})" }
    }
    val told = rememberNarration(com.programmesport.FactNarrator.Scene.PERIOD, facts, b.labelFr)
    told?.let {
        Column(Modifier.testTag("timeline-lens-story"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(it, style = MaterialTheme.typography.bodyLarge)
            Text("Récit rédigé par l'IA en ligne à partir des faits ci-dessous.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

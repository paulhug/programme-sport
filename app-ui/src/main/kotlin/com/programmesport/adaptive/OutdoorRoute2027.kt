@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.*
import kotlin.math.roundToInt

/**
 * Le parcours choisi, Outdoor 2027 (contrat OUTDOOR-2027) : ce qu'il est (faits vrais, inconnus dits),
 * où il en est (calcul, tronçons, hors ligne, suivi), et un profil-instrument dont le curseur est
 * partagé avec la carte. La carte native et le détail du terrain restent ceux de la plateforme.
 */
@Composable
internal fun OutdoorRoute2027(
    scene: OutdoorRouteScene,
    cursor: ProfileSample?,
    onCursor: (ProfileSample) -> Unit,
    onSelectLeg: (Int) -> Unit,
    onRevisitSteps: () -> Unit,
    onSave: (() -> Unit)?,
    onExport: (() -> Unit)?,
    terrain: @Composable () -> Unit = {},
    extras: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().testTag("outdoor-route"), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline(scene.subtitleFr)
            Text(scene.titleFr, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }.testTag("outdoor-route-title"))
        }
        if (scene.facts.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().testTag("outdoor-route-facts"),
            horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            scene.facts.forEach { f ->
                Column(Modifier.semantics(mergeDescendants = true) { }.widthIn(min = 120.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(f.labelFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(f.valueFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    f.noteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        if (scene.statuses.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            scene.statuses.forEach { s -> StatusRow(s) }
        }
        scene.live?.let { l ->
            Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = if (l.reliable) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().testTag("outdoor-live")
                    .semantics { liveRegion = LiveRegionMode.Polite }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(l.textFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    l.detailFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        scene.profile?.let { p ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Profil", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                RouteProfile2027(p, cursor, onCursor = onCursor)
                // Alternative visible au geste : passer d'un point à l'autre sans glisser.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({ OutdoorScenes.step(p, cursor, -1)?.let(onCursor) }, enabled = cursor == null || cursor != p.samples.first(),
                        modifier = Modifier.testTag("outdoor-profile-previous")) { Text("‹ Point précédent") }
                    TextButton({ OutdoorScenes.step(p, cursor, 1)?.let(onCursor) }, enabled = cursor == null || cursor != p.samples.last(),
                        modifier = Modifier.testTag("outdoor-profile-next")) { Text("Point suivant ›") }
                }
                val multi = p.runs.map { it.samples.first().leg }.distinct().size > 1 || p.gaps.isNotEmpty()
                Text(cursor?.let { OutdoorScenes.readingFr(it, multi) } ?: "Touchez ou glissez sur le profil : la carte montre le même point.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("outdoor-profile-reading"))
                p.gaps.forEach { Text(it.labelFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
            }
        }
        if (scene.legs.isNotEmpty()) Column(Modifier.testTag("outdoor-legs"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tronçon par tronçon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            scene.legs.forEach { leg ->
                Surface(shape = RoundedCornerShape(18.dp), color = when {
                    leg.failed -> MaterialTheme.colorScheme.errorContainer
                    leg.ready -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .6f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)
                }, modifier = Modifier.fillMaxWidth().testTag("route-segment-${leg.index}")) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(leg.titleFr, style = MaterialTheme.typography.titleSmall)
                            Text(leg.stateFr, style = MaterialTheme.typography.bodySmall)
                        }
                        if (leg.ready) TextButton({ onSelectLeg(leg.index) }) { Text("Voir") }
                        else if (leg.failed) TextButton(onRevisitSteps) { Text("Revoir les étapes") }
                    }
                }
            }
        }
        terrain()
        Text(scene.cautionFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onSave != null || onExport != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            onSave?.let { Button(it, Modifier.weight(1f).heightIn(min = 48.dp).testTag("outdoor-save")) { Text("Enregistrer") } }
            onExport?.let { OutlinedButton(it, Modifier.weight(1f).heightIn(min = 48.dp).testTag("outdoor-export")) { Text("Exporter le tracé GPX") } }
        }
        extras()
        scene.sourceFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("outdoor-source")) }
    }
}

@Composable
private fun StatusRow(s: OutdoorStatus) {
    val color = when (s.tone) {
        StatusTone.WARNING -> MaterialTheme.colorScheme.tertiary
        StatusTone.DONE -> MaterialTheme.colorScheme.primary
        StatusTone.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(Modifier.fillMaxWidth().testTag("outdoor-status-${s.key}"), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Canvas(Modifier.padding(top = 7.dp).size(8.dp)) { drawCircle(color) }
        Text(s.textFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Profil-instrument : suites de relief jamais reliées entre elles, lacunes dites, curseur partagé avec
 * la carte. [hereM] marque la position fiable de la personne sur l'axe — un trait, jamais une altitude
 * déduite du GPS.
 */
@Composable
internal fun RouteProfile2027(scene: RouteProfileScene, cursor: ProfileSample?, hereM: Double? = null, height: Dp = 170.dp,
    onCursor: (ProfileSample) -> Unit) {
    val line = MaterialTheme.colorScheme.primary
    val fill = MaterialTheme.colorScheme.primary.copy(alpha = .14f)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = muted)
    val current by rememberUpdatedState(scene)
    val selected by rememberUpdatedState(cursor)
    val span = (scene.maxM - scene.minM).coerceAtLeast(20.0)
    val lo = scene.minM - span * .08; val hi = scene.maxM + span * .08
    val left = 44.dp; val bottom = 20.dp
    // Dessin décimé (≤ 400 points par suite) ; le curseur et la lecture restent sur les échantillons exacts.
    val drawn = remember(scene) {
        scene.runs.map { r -> r.samples.let { s -> if (s.size <= 400) s else (s.size / 400 + 1).let { k -> s.filterIndexed { i, _ -> i % k == 0 || i == s.lastIndex } } } }
    }
    val here = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.fillMaxWidth().height(height).testTag("outdoor-profile")
        .semantics {
            contentDescription = scene.descriptionFr + (hereM?.let { " Vous êtes à ${OutdoorScenes.km(it)} du départ." } ?: "")
            customActions = listOf(
                CustomAccessibilityAction("Point précédent") { OutdoorScenes.step(current, selected, -1)?.let(onCursor); true },
                CustomAccessibilityAction("Point suivant") { OutdoorScenes.step(current, selected, 1)?.let(onCursor); true },
            )
        }
        .pointerInput(scene) {
            fun pick(x: Float) {
                val w = size.width - left.toPx()
                OutdoorScenes.nearest(current, ((x - left.toPx()) / w).coerceIn(0f, 1f) * current.totalM)?.let(onCursor)
            }
            detectTapGestures { pick(it.x) }
        }
        .pointerInput(scene) {
            detectHorizontalDragGestures { change, _ ->
                val w = size.width - left.toPx()
                OutdoorScenes.nearest(current, ((change.position.x - left.toPx()) / w).coerceIn(0f, 1f) * current.totalM)?.let(onCursor)
            }
        }) {
        val l = left.toPx(); val h = size.height - bottom.toPx(); val w = size.width - l
        fun X(d: Double) = l + (d / scene.totalM).toFloat().coerceIn(0f, 1f) * w
        fun Y(z: Double) = ((hi - z) / (hi - lo)).toFloat() * h
        listOf(scene.minM, scene.maxM).forEach { z ->
            drawLine(grid, Offset(l, Y(z)), Offset(size.width, Y(z)), 1f)
            val t = measurer.measure("${z.roundToInt()} m", label)
            drawText(t, topLeft = Offset(0f, Y(z) - t.size.height / 2))
        }
        scene.gaps.forEach { g -> drawRect(grid.copy(alpha = .35f), Offset(X(g.fromM), 0f), Size(X(g.toM) - X(g.fromM), h)) }
        drawn.filter { it.size > 1 }.forEach { run ->
            val path = Path(); val area = Path()
            run.forEachIndexed { i, s -> if (i == 0) path.moveTo(X(s.distanceM), Y(s.elevationM)) else path.lineTo(X(s.distanceM), Y(s.elevationM)) }
            area.addPath(path); area.lineTo(X(run.last().distanceM), h); area.lineTo(X(run.first().distanceM), h); area.close()
            drawPath(area, fill)
            drawPath(path, line, style = Stroke(2.5.dp.toPx()))
        }
        val endLabel = measurer.measure(OutdoorScenes.km(scene.totalM), label)
        drawText(endLabel, topLeft = Offset(size.width - endLabel.size.width, h + 4.dp.toPx()))
        drawText(measurer.measure("0", label), topLeft = Offset(l, h + 4.dp.toPx()))
        hereM?.let { m ->
            drawLine(here, Offset(X(m), 0f), Offset(X(m), h), 2.5.dp.toPx())
            val t = measurer.measure("vous", label.copy(color = here, fontWeight = FontWeight.Bold))
            drawText(t, topLeft = Offset((X(m) + 4.dp.toPx()).coerceAtMost(size.width - t.size.width), 0f))
        }
        cursor?.let { c ->
            drawLine(ink.copy(alpha = .55f), Offset(X(c.distanceM), 0f), Offset(X(c.distanceM), h), 1.5f)
            drawCircle(ink, 5.dp.toPx(), Offset(X(c.distanceM), Y(c.elevationM)), style = Stroke(2.dp.toPx()))
        }
    }
}

/**
 * La sortie en cours, plein écran (OUTDOOR-2027 §6) : la carte de la plateforme en haut ([map], slot —
 * son instance native, ses gestes et son suivi de caméra restent ceux de Work), puis ce qui reste, où
 * l'on en est et ce qui vient, seulement si la position le permet ; sinon la raison, en titre.
 */
@Composable
internal fun OutdoorOuting2027(
    scene: OutingScene,
    onStop: () -> Unit,
    onShowRoute: () -> Unit,
    map: @Composable (Modifier) -> Unit,
) {
    var cursor by remember(scene.profile) { mutableStateOf<ProfileSample?>(null) }
    Column(Modifier.fillMaxSize().testTag("outing")) {
        Box(Modifier.weight(1f).fillMaxWidth().testTag("outing-map")) { map(Modifier.fillMaxSize()) }
        Surface(shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Overline(scene.titleFr)
                    Text(scene.headlineFr, style = if (scene.reliable) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }.testTag("outing-headline"))
                    scene.detailFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("outing-detail")) }
                }
                scene.doneFraction?.let { f ->
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(f.toFloat(), 0f..1f) }.testTag("outing-progress")) {
                        Box(Modifier.fillMaxWidth(f.toFloat()).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                    }
                }
                if (scene.metrics.isNotEmpty()) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    scene.metrics.forEach { m ->
                        Column(Modifier.semantics(mergeDescendants = true) { }) {
                            Text(m.labelFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(m.valueFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                scene.aheadFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("outing-ahead")) }
                scene.profile?.let { p ->
                    RouteProfile2027(p, cursor, hereM = scene.hereM, height = 110.dp) { cursor = it }
                    cursor?.let { c ->
                        val multi = p.runs.map { it.samples.first().leg }.distinct().size > 1 || p.gaps.isNotEmpty()
                        Text(OutdoorScenes.readingFr(c, multi), style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("outing-profile-reading"))
                    }
                }
                scene.warnings.forEach { StatusRow(it) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onStop, Modifier.weight(1f).heightIn(min = 48.dp).testTag("outing-stop")) { Text("Arrêter le suivi") }
                    OutlinedButton(onShowRoute, Modifier.weight(1f).heightIn(min = 48.dp).testTag("outing-route")) { Text("Voir le parcours") }
                }
                Text(scene.cautionFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

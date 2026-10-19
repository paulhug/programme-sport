@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.graphics.drawscope.clipRect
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
    /** Praticabilité par segment (route-safety-v2), calculée hors du fil principal par l'hôte. */
    confidence: ConfidenceScene? = null,
    relief: ReliefScene? = null,
    preparation: PreparationScene? = null,
    onPrepare: (PrepItem) -> Unit = {},
    /** Montrer une distance quand le profil manque : l'hôte place le point sur la carte. */
    onShowAt: (Double) -> Unit = {},
) {
    var window by remember(scene.profile) { mutableStateOf<ClosedFloatingPointRange<Double>?>(null) }
    // Un passage ou une montée montrés : même point sur le profil et sur la carte (curseur partagé).
    fun showAt(m: Double) {
        val p = scene.profile
        val sample = p?.let { OutdoorScenes.nearest(it, m) }
        if (sample != null) { window?.let { w -> if (m !in w) window = null }; onCursor(sample) } else onShowAt(m)
    }
    Column(Modifier.fillMaxWidth().testTag("outdoor-route"), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline(scene.subtitleFr)
            FitText(scene.titleFr, MaterialTheme.typography.headlineMedium, Modifier.semantics { heading() }.testTag("outdoor-route-title"), fontWeight = FontWeight.Bold)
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
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Relief et passages", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (window != null) TextButton({ window = null }, Modifier.testTag("outdoor-profile-all")) { Text("Tout le parcours") }
                }
                RouteProfile2027(p, cursor, confidence = confidence, climbs = relief?.climbs.orEmpty(), window = window, onWindow = { window = it }, onCursor = onCursor)
                if (confidence?.placed == true) ToneLegend(confidence)
                // Alternative visible au geste : passer d'un point à l'autre sans glisser.
                ActionPair(Modifier.fillMaxWidth(),
                    start = { TextButton({ OutdoorScenes.step(p, cursor, -1)?.let(onCursor) }, enabled = cursor == null || cursor != p.samples.first(),
                        modifier = Modifier.testTag("outdoor-profile-previous")) { Text("‹ Point précédent") } },
                    end = { TextButton({ OutdoorScenes.step(p, cursor, 1)?.let(onCursor) }, enabled = cursor == null || cursor != p.samples.last(),
                        modifier = Modifier.testTag("outdoor-profile-next")) { Text("Point suivant ›") } })
                val multi = p.runs.map { it.samples.first().leg }.distinct().size > 1 || p.gaps.isNotEmpty()
                Text(cursor?.let { c -> OutdoorScenes.readingFr(c, multi) + (confidence?.at(c.distanceM)?.let { " · ${it.labelFr.lowercase()}" } ?: "") }
                    ?: "Touchez ou glissez sur le profil : la carte montre le même point. Pincez pour agrandir une portion.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("outdoor-profile-reading"))
                p.gaps.forEach { Text(it.labelFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
                relief?.let { r ->
                    Text(r.summaryFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("outdoor-relief-summary"))
                    if (r.climbs.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        r.climbs.forEach { c ->
                            val range = climbWindow(c, p.totalM)
                            FilterChip(window == range, {
                                if (window == range) window = null
                                else { window = range; OutdoorScenes.nearest(p, c.toM)?.let(onCursor) }
                            }, label = { Text("Montée\u00A0${c.index + 1} · +${c.gainM.roundToInt()}\u00A0m") },
                                modifier = Modifier.semantics { contentDescription = "Montée ${c.index + 1}, ${c.labelFr}" }.testTag("outdoor-climb-${c.index}"))
                        }
                    }
                    window?.let { w -> r.climbs.firstOrNull { climbWindow(it, p.totalM) == w }?.let { c ->
                        Text(c.labelFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("outdoor-climb-reading"))
                    } }
                    r.resolutionFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        confidence?.let { c -> RouteConfidence2027(c) { passage -> showAt(passage.midM) } }
        preparation?.let { prep -> RoutePreparation2027(prep) { item -> if (item.action == PrepAction.SHOW_AT) item.atM?.let(::showAt) else onPrepare(item) } }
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
 * déduite du GPS. [confidence] trace sous l'axe le ruban de praticabilité (hachuré là où l'on ne sait
 * pas) ; [climbs] marque les montées qui comptent ; [window] agrandit une portion (pincer, ou l'hôte).
 */
@Composable
internal fun RouteProfile2027(scene: RouteProfileScene, cursor: ProfileSample?, hereM: Double? = null, height: Dp = 170.dp,
    confidence: ConfidenceScene? = null, climbs: List<Climb> = emptyList(),
    window: ClosedFloatingPointRange<Double>? = null, onWindow: ((ClosedFloatingPointRange<Double>?) -> Unit)? = null,
    onCursor: (ProfileSample) -> Unit) {
    val line = MaterialTheme.colorScheme.primary
    val fill = MaterialTheme.colorScheme.primary.copy(alpha = .14f)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val climbTint = MaterialTheme.colorScheme.tertiary
    val tones = toneColors()
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = muted)
    val current by rememberUpdatedState(scene)
    val selected by rememberUpdatedState(cursor)
    val view by rememberUpdatedState(window)
    val zoom by rememberUpdatedState(onWindow)
    val w0 = window?.start ?: 0.0
    val w1 = window?.endInclusive ?: scene.totalM
    // Agrandi : l'échelle verticale suit la portion visible, pour lire une montée de près.
    val visible = remember(scene, window) { if (window == null) emptyList() else scene.samples.filter { it.distanceM in window } }
    val zMin = visible.minOfOrNull { it.elevationM } ?: scene.minM
    val zMax = visible.maxOfOrNull { it.elevationM } ?: scene.maxM
    val span = (zMax - zMin).coerceAtLeast(20.0)
    val lo = zMin - span * .08; val hi = zMax + span * .08
    val ribbon = confidence?.takeIf { it.placed && it.bands.isNotEmpty() }
    // Gouttière d'altitude à la largeur réelle de ses étiquettes : rien ne vient s'y coller.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val left = remember(zMin, zMax, label, density) {
        with(density) { maxOf(44.dp, (maxOf(measurer.measure("${zMin.roundToInt()} m", label).size.width, measurer.measure("${zMax.roundToInt()} m", label).size.width)).toDp() + 8.dp) }
    }
    // Dessin décimé (≤ 400 points par suite) ; le curseur et la lecture restent sur les échantillons exacts.
    val drawn = remember(scene) {
        scene.runs.map { r -> r.samples.let { s -> if (s.size <= 400) s else (s.size / 400 + 1).let { k -> s.filterIndexed { i, _ -> i % k == 0 || i == s.lastIndex } } } }
    }
    val here = MaterialTheme.colorScheme.tertiary
    fun km(m: Double) = String.format(java.util.Locale.FRANCE, "%.1f", m / 1000).removeSuffix(",0") + " km"
    // Pied du graphe (ruban, puis distances) : il grandit avec le texte des distances, la zone tracée garde sa hauteur.
    val foot = remember(label, density, ribbon != null) {
        val axis = with(density) { measurer.measure("0 km", label).size.height.toDp() }
        if (ribbon != null) maxOf(34.dp, 18.dp + axis + 2.dp) else maxOf(20.dp, 4.dp + axis + 2.dp)
    }
    Canvas(Modifier.fillMaxWidth().height(height - 20.dp + foot).testTag("outdoor-profile")
        .semantics {
            contentDescription = scene.descriptionFr + (hereM?.let { " Vous êtes à ${OutdoorScenes.km(it)} du départ." } ?: "") +
                (ribbon?.let { " Praticabilité : ${it.shares.joinToString(", ") { s -> "${s.labelFr.lowercase()} ${OutdoorScenes.km(s.lengthM)}" }}." } ?: "") +
                (window?.let { " Portion agrandie de ${km(it.start)} à ${km(it.endInclusive)}." } ?: "")
            customActions = listOfNotNull(
                CustomAccessibilityAction("Point précédent") { OutdoorScenes.step(current, selected, -1)?.let(onCursor); true },
                CustomAccessibilityAction("Point suivant") { OutdoorScenes.step(current, selected, 1)?.let(onCursor); true },
                ribbon?.passages?.takeIf { it.isNotEmpty() }?.let { ps ->
                    CustomAccessibilityAction("Passage suivant à regarder") {
                        val from = selected?.distanceM ?: -1.0
                        (ps.firstOrNull { it.midM > from + 1 } ?: ps.first()).let { p -> OutdoorScenes.nearest(current, p.midM)?.let(onCursor) }; true
                    }
                },
                window?.let { CustomAccessibilityAction("Voir tout le parcours") { zoom?.invoke(null); true } },
            )
        }
        .pointerInput(scene, left) {
            fun pick(x: Float) {
                val w = size.width - left.toPx()
                val a = view?.start ?: 0.0; val b = view?.endInclusive ?: current.totalM
                OutdoorScenes.nearest(current, a + ((x - left.toPx()) / w).coerceIn(0f, 1f) * (b - a))?.let(onCursor)
            }
            detectTapGestures { pick(it.x) }
        }
        .pointerInput(scene, left) {
            detectHorizontalDragGestures { change, _ ->
                val w = size.width - left.toPx()
                val a = view?.start ?: 0.0; val b = view?.endInclusive ?: current.totalM
                OutdoorScenes.nearest(current, a + ((change.position.x - left.toPx()) / w).coerceIn(0f, 1f) * (b - a))?.let(onCursor)
            }
        }
        .pointerInput(scene, left) {
            // Pincer : écarter agrandit la portion sous les doigts (×2), resserrer revient vers tout le parcours.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                var factor = 1f
                var centerX = 0f
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.size >= 2) {
                        factor *= event.calculateZoom()
                        centerX = event.changes.map { it.position.x }.average().toFloat()
                        if (event.changes.any { it.positionChanged() }) event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
                val apply = zoom ?: return@awaitEachGesture
                val total = current.totalM
                val a = view?.start ?: 0.0; val b = view?.endInclusive ?: total
                val w = size.width - left.toPx()
                val c = a + ((centerX - left.toPx()) / w).coerceIn(0f, 1f) * (b - a)
                when {
                    factor > 1.25f -> {
                        val half = ((b - a) / 4).coerceAtLeast(200.0)
                        val s = (c - half).coerceIn(0.0, (total - 2 * half).coerceAtLeast(0.0))
                        apply(s..minOf(total, s + 2 * half))
                    }
                    factor < 0.8f -> {
                        val half = (b - a)
                        if (2 * half >= total * .95) apply(null)
                        else { val s = (c - half).coerceIn(0.0, total - 2 * half); apply(s..s + 2 * half) }
                    }
                }
            }
        }) {
        val l = left.toPx(); val h = height.toPx() - 20.dp.toPx(); val w = size.width - l
        fun X(d: Double) = l + ((d - w0) / (w1 - w0).coerceAtLeast(1.0)).toFloat() * w
        fun Y(z: Double) = ((hi - z) / (hi - lo)).toFloat() * h
        listOf(zMin, zMax).forEach { z ->
            drawLine(grid, Offset(l, Y(z)), Offset(size.width, Y(z)), 1f)
            val t = measurer.measure("${z.roundToInt()} m", label)
            drawText(t, topLeft = Offset(0f, (Y(z) - t.size.height / 2).coerceIn(0f, (h - t.size.height).coerceAtLeast(0f))))
        }
        clipRect(l, 0f, size.width, size.height) {
            climbs.filterNot { it.descending }.forEach { c ->
                if (c.toM < w0 || c.fromM > w1) return@forEach
                drawRect(climbTint.copy(alpha = .08f), Offset(X(c.fromM), 0f), Size(X(c.toM) - X(c.fromM), h))
                val t = measurer.measure("+${c.gainM.roundToInt()} m", label.copy(color = climbTint, fontWeight = FontWeight.Bold))
                // Étiquette en pied de bande : le haut appartient à l'échelle d'altitude.
                if (X(c.toM) - X(c.fromM) > t.size.width + 6.dp.toPx()) drawText(t, topLeft = Offset(maxOf(X(c.fromM), l) + 3.dp.toPx(), h - t.size.height - 3.dp.toPx()))
            }
            scene.gaps.forEach { g -> drawRect(grid.copy(alpha = .35f), Offset(X(g.fromM), 0f), Size(X(g.toM) - X(g.fromM), h)) }
            drawn.filter { it.size > 1 }.forEach { run ->
                val path = Path(); val area = Path()
                run.forEachIndexed { i, s -> if (i == 0) path.moveTo(X(s.distanceM), Y(s.elevationM)) else path.lineTo(X(s.distanceM), Y(s.elevationM)) }
                area.addPath(path); area.lineTo(X(run.last().distanceM), h); area.lineTo(X(run.first().distanceM), h); area.close()
                drawPath(area, fill)
                drawPath(path, line, style = Stroke(2.5.dp.toPx()))
            }
            ribbon?.let { c ->
                val top = h + 6.dp.toPx(); val bh = 8.dp.toPx()
                // Bandes voisines de même ton dessinées d'un seul trait (la lecture, elle, garde chaque segment et ses raisons).
                c.bands.fold(mutableListOf<ConfidenceBand>()) { acc, b ->
                    val last = acc.lastOrNull()
                    if (last != null && last.tone == b.tone) acc[acc.lastIndex] = last.copy(toM = b.toM) else acc += b; acc
                }.forEach { b ->
                    if (b.toM < w0 || b.fromM > w1) return@forEach
                    val x0 = X(b.fromM); val x1 = X(b.toM)
                    val color = tones.getValue(b.tone)
                    if (b.tone == ConfidenceTone.UNKNOWN) {
                        // Hachures : on ne sait pas — ni vert, ni rouge.
                        drawRect(color.copy(alpha = .18f), Offset(x0, top), Size(x1 - x0, bh))
                        clipRect(x0, top, x1, top + bh) {
                            var x = x0 - bh
                            while (x < x1) { drawLine(color.copy(alpha = .7f), Offset(x, top + bh), Offset(x + bh, top), 1.dp.toPx()); x += 4.dp.toPx() }
                        }
                    } else drawRect(color.copy(alpha = if (b.tone == ConfidenceTone.CLEAR) .75f else 1f), Offset(x0, top), Size((x1 - x0).coerceAtLeast(2f), bh))
                }
            }
        }
        val axisY = h + (if (ribbon != null) 18.dp else 4.dp).toPx()
        val endLabel = measurer.measure(if (window == null) OutdoorScenes.km(scene.totalM) else km(w1), label)
        drawText(endLabel, topLeft = Offset(size.width - endLabel.size.width, axisY))
        drawText(measurer.measure(if (window == null) "0" else km(w0), label), topLeft = Offset(l, axisY))
        hereM?.takeIf { it in w0..w1 }?.let { m ->
            drawLine(here, Offset(X(m), 0f), Offset(X(m), h), 2.5.dp.toPx())
            val t = measurer.measure("vous", label.copy(color = here, fontWeight = FontWeight.Bold))
            drawText(t, topLeft = Offset((X(m) + 4.dp.toPx()).coerceAtMost(size.width - t.size.width), 0f))
        }
        cursor?.takeIf { it.distanceM in w0..w1 }?.let { c ->
            drawLine(ink.copy(alpha = .55f), Offset(X(c.distanceM), 0f), Offset(X(c.distanceM), h), 1.5f)
            drawCircle(ink, 5.dp.toPx(), Offset(X(c.distanceM), Y(c.elevationM)), style = Stroke(2.dp.toPx()))
        }
    }
}

/** Couleurs du ruban : vert prudent, gris hachuré (inconnu), terre (difficile), rouge (restreint). */
@Composable
internal fun toneColors(): Map<ConfidenceTone, androidx.compose.ui.graphics.Color> = mapOf(
    ConfidenceTone.CLEAR to MaterialTheme.colorScheme.secondary,
    ConfidenceTone.UNKNOWN to MaterialTheme.colorScheme.outline,
    ConfidenceTone.CAUTION to MaterialTheme.colorScheme.tertiary,
    ConfidenceTone.BLOCKED to MaterialTheme.colorScheme.error,
)

/** La portion d'une montée, avec un peu de marge pour la voir arriver. */
internal fun climbWindow(c: Climb, totalM: Double): ClosedFloatingPointRange<Double> {
    val pad = ((c.toM - c.fromM) * .25).coerceAtLeast(150.0)
    return (c.fromM - pad).coerceAtLeast(0.0)..(c.toM + pad).coerceAtMost(totalM)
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
    /** Ruban de praticabilité sous le profil, et le prochain passage à regarder depuis une position fiable. */
    confidence: ConfidenceScene? = null,
    /**
     * Ligne de guidage du moteur (D3), traduite par son adaptateur : prochaine manœuvre, arrivée estimée, hors tracé.
     * Null : pas de guidage, panneau inchangé. Elle doit venir de la même position que [scene].
     */
    guidance: GuidanceLine? = null,
    /** « Revenir au départ » hors tracé, quand le moteur le recommande et que l'hôte sait le lancer. */
    returnToStart: (() -> Unit)? = null,
    /**
     * L'enregistrement de la sortie (CV-OUTDOOR-2) : sa ligne d'état sous le titre (`OutingRecording.line`) et la barre
     * fixe de ses commandes, hors du défilement. Null : la sortie n'est pas enregistrée, la page le dit et propose
     * [onRecord]. Signatures fusionnées : `recordingControls` de Work devient [onCommand] ; `guidance` et
     * `returnToStart` (D3) restent.
     */
    recording: OutingRecordingLine? = null,
    /** Pause, reprise, fin : l'hôte appelle le service d'enregistrement, après la question de confirmation affichée ici. */
    onCommand: ((OutingCommand2027) -> Unit)? = null,
    /** « Enregistrer » quand la sortie n'est pas enregistrée ; ouvre la feuille « Commencer la sortie » (CV-OUTDOOR-1). */
    onRecord: (() -> Unit)? = null,
    map: @Composable (Modifier) -> Unit,
) {
    var cursor by remember(scene.profile) { mutableStateOf<ProfileSample?>(null) }
    val off = guidance?.offRoute
    Column(Modifier.fillMaxSize().testTag("outing")) {
        Box(Modifier.weight(1f).fillMaxWidth().testTag("outing-map")) { map(Modifier.fillMaxSize()) }
        Surface(shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Overline(scene.titleFr)
                    recording?.let { OutingRecordingLine2027(it, Modifier.padding(vertical = 4.dp)) }
                    if (off != null) OffRouteBanner(off, returnToStart)
                    else {
                        guidance?.let { g -> g.nextFr?.let { NextManeuver(it, g.toNextFr) } }
                        Text(scene.headlineFr, style = if (scene.reliable) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }.testTag("outing-headline"))
                        scene.detailFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("outing-detail")) }
                    }
                    guidance?.let { g ->
                        g.etaFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("outing-eta")) }
                        g.etaWhyNotFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("outing-eta")) }
                    }
                    BackOnRoute(guidance?.let { it.offRoute != null })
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
                val passage = confidence?.let { c -> scene.hereM?.let { OutdoorConfidence.ahead(c, it) } }
                passage?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.testTag("outing-passage")) }
                scene.profile?.let { p ->
                    RouteProfile2027(p, cursor, hereM = scene.hereM, height = 110.dp, confidence = confidence) { cursor = it }
                    cursor?.let { c ->
                        val multi = p.runs.map { it.samples.first().leg }.distinct().size > 1 || p.gaps.isNotEmpty()
                        Text(OutdoorScenes.readingFr(c, multi), style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("outing-profile-reading"))
                    }
                }
                scene.warnings.forEach { StatusRow(it) }
                if (recording == null) {
                    Text(OUTING_NOT_RECORDED_FR, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("outing-not-recorded"))
                    onRecord?.let { Button(it, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("outing-record")) { Text("Enregistrer") } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Pendant un enregistrement, ne plus suivre le tracé ne termine pas la sortie : la barre fixe le fait.
                    val stopFr = if (recording != null) "Ne plus suivre le tracé" else "Arrêter le suivi"
                    if (recording != null) OutlinedButton(onStop, Modifier.weight(1f).heightIn(min = 48.dp).testTag("outing-stop")) { Text(stopFr) }
                    else Button(onStop, Modifier.weight(1f).heightIn(min = 48.dp).testTag("outing-stop")) { Text(stopFr) }
                    OutlinedButton(onShowRoute, Modifier.weight(1f).heightIn(min = 48.dp).testTag("outing-route")) { Text("Voir le parcours") }
                }
                if (recording != null) Text("L'enregistrement continue.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("outing-stop-note"))
                Text(scene.cautionFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        recording?.let { r -> onCommand?.let { OutingCommandBar2027(r.phase, it) } }
    }
}

const val OUTING_NOT_RECORDED_FR = "Cette sortie n'est pas enregistrée."

/**
 * La barre fixe de l'enregistrement, toujours visible sous le panneau (CV-OUTDOOR-2) : en cours, « Pause » puis
 * « Terminer » ; en pause ou interrompue, « Reprendre » puis « Terminer ». Reprendre et terminer passent par leur
 * question (`OutingRecording.resumeConfirm`, `finishConfirm`) ; la pause est immédiate et réversible.
 */
@Composable
internal fun OutingCommandBar2027(phase: OutdoorRecordingPhase2027, onCommand: (OutingCommand2027) -> Unit) {
    val buttons = OutingRecording.commands(phase)
    if (buttons.isEmpty()) return
    var asking by remember { mutableStateOf<OutingCommand2027?>(null) }
    Surface(tonalElevation = 6.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth().testTag("outing-commands")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            buttons.forEach { b ->
                val act = { if (b.command == OutingCommand2027.PAUSE) onCommand(b.command) else asking = b.command }
                val m = Modifier.weight(1f).heightIn(min = 56.dp).testTag("outing-command-${b.command.name}")
                if (b.primary) Button(act, m) { Text(b.labelFr) } else OutlinedButton(act, m) { Text(b.labelFr) }
            }
        }
    }
    asking?.let { c ->
        val q = if (c == OutingCommand2027.RESUME) OutingRecording.resumeConfirm() else OutingRecording.finishConfirm()
        AlertDialog(onDismissRequest = { asking = null }, title = { Text(q.titleFr) }, text = { Text(q.bodyFr) },
            confirmButton = { TextButton({ asking = null; onCommand(c) }, Modifier.testTag("outing-command-confirm")) { Text(q.confirmFr) } },
            dismissButton = { TextButton({ asking = null }, Modifier.testTag("outing-command-cancel")) { Text(q.cancelFr) } })
    }
}

/**
 * Prochaine manœuvre franche, telle que le moteur la dit (géométrie et distance, jamais un nom de rue). Annoncée
 * poliment quand elle change ; la distance qui décroît ne s'annonce pas à chaque pas.
 */
@Composable
private fun NextManeuver(nextFr: String, toNextFr: String?) {
    LabelAndTrailing(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.testTag("outing-next"), stackedEnd = false, label = {
        Text(nextFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }) {
        toNextFr?.let { Text("dans $it", style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), modifier = Modifier.testTag("outing-next-distance")) }
    }
}

/**
 * Hors tracé (D3 §3) : une prudence, pas une erreur — `tertiaryContainer`, jamais le rouge. Le titre fixe « Hors tracé »
 * s'annonce une fois à l'entrée (région assertive) ; l'écart qui change ne s'annonce pas. La direction est à vol
 * d'oiseau : aucun chemin n'est proposé. « Revenir au départ » reprend la recommandation du moteur.
 */
@Composable
private fun OffRouteBanner(off: OffRouteLine, returnToStart: (() -> Unit)?) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("outing-off-route")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(OutdoorGuidance.OFF_ROUTE_FR, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Assertive }.testTag("outing-off-route-title"))
            Text(off.offsetFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("outing-off-route-offset"))
            OutdoorGuidance.directionFr(off)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("outing-off-route-direction")) }
            Text(OutdoorGuidance.NO_PATH_FR, style = MaterialTheme.typography.bodySmall)
            off.returnToStartFr?.let { r ->
                Text(r, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("outing-return-text"))
                returnToStart?.let { OutlinedButton(it, Modifier.heightIn(min = 48.dp).testTag("outing-return")) { Text("Revenir au départ") } }
            }
        }
    }
}

/**
 * Retour sur le tracé après un hors-tracé : une phrase brève, annoncée, qui s'efface d'elle-même. [offRoute] null : pas
 * de guidage, rien à dire.
 */
@Composable
private fun BackOnRoute(offRoute: Boolean?) {
    var wasOff by remember { mutableStateOf(false) }
    var back by remember { mutableStateOf(false) }
    LaunchedEffect(offRoute) {
        when (offRoute) {
            true -> { wasOff = true; back = false }
            false -> if (wasOff) { wasOff = false; back = true; kotlinx.coroutines.delay(5_000); back = false }
            null -> { wasOff = false; back = false }
        }
    }
    if (back) Text(OutdoorGuidance.BACK_ON_ROUTE_FR, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("outing-back-on-route"))
}

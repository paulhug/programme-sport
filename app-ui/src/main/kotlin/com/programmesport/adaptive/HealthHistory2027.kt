@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.programmesport.experience.health.BackfillChannel
import com.programmesport.experience.health.Crumb
import com.programmesport.experience.health.HistoryResolution
import com.programmesport.experience.health.HistoryScene
import com.programmesport.experience.health.UnreadKind
import java.time.LocalDate
import kotlinx.serialization.json.*
import com.programmesport.experience.health.SourceChip

/**
 * Historique long d'une mesure (WC-G46-HEALTH-02) : des années aux jours, une source à la fois,
 * sans « fenêtre trop dense » ni faux zéro. Présentation pure de `HealthHistory` ; l'hôte (Work)
 * lit la synthèse multirésolution et garde la période, l'échelle et la source choisies.
 *
 * Gestes : toucher ou glisser une colonne la lit ; « Ouvrir » ou pincer pour agrandir descend d'une
 * échelle (année → mois → jours → la journée) ; pincer pour réduire remonte d'un cran. Chaque geste a
 * son bouton visible et son action d'accessibilité.
 */
@Composable
internal fun HealthHistory2027(
    scene: HistoryScene,
    focus: Int?,
    onFocus: (Int?) -> Unit,
    onResolution: (HistoryResolution) -> Unit,
    onCrumb: (Crumb) -> Unit,
    onSource: (String) -> Unit,
    onDrill: (Crumb) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    /** « Rattraper cette période » (CV-SANTE-5) : l'hôte ouvre « Sources et imports » sur le bloc du canal ; null : pas de bouton. */
    onCatchUp: ((BackfillChannel) -> Unit)? = null,
    onExplain: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val up = scene.breadcrumb.dropLast(1).lastOrNull()
    fun open(i: Int) {
        val c = scene.columns.getOrNull(i) ?: return
        if (c.count == 0L) return
        c.drill?.let(onDrill) ?: onOpenDay(c.from)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.pageMargin, vertical = 12.dp)
        .testTag("health-history"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onBack, Modifier.heightIn(min = 48.dp).testTag("health-history-back"), contentPadding = PaddingValues(horizontal = 0.dp)) {
                Icon(SportIcons.Back, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Retour")
            }
        }
        CalmLabel("Historique")
        FitText(scene.titleFr, MaterialTheme.typography.headlineMedium, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold)
        // Fil d'Ariane : tout l'historique › 2024 › mars 2024.
        FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("health-history-crumbs")) {
            scene.breadcrumb.forEachIndexed { i, c ->
                if (i > 0) Icon(SportIcons.ChevronForward, null, Modifier.align(Alignment.CenterVertically), tint = colors.onSurfaceVariant)
                val last = i == scene.breadcrumb.lastIndex
                TextButton({ if (!last) onCrumb(c) }, enabled = !last, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(c.labelFr, fontWeight = if (last) FontWeight.Bold else FontWeight.Normal, color = if (last) colors.onSurface else colors.primary)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            scene.resolutions.forEach { r ->
                FilterChip(selected = r.selected, onClick = { onResolution(r.resolution) }, enabled = r.enabled,
                    label = { Text(r.resolution.labelFr) }, modifier = Modifier.testTag("health-history-res-${r.resolution.name.lowercase()}"))
            }
        }
        scene.resolutions.firstOrNull { !it.enabled }?.whyNotFr?.let {
            Text("${it.replaceFirstChar { c -> c.uppercase() }}.", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        val sourceLabels = remember(scene.sources) { healthHistorySourceLabels(scene.sources) }
        if (scene.sources.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            scene.sources.forEach { s ->
                FilterChip(s.selected, { onSource(s.key) }, label = { Text("${sourceLabels.getValue(s.key)} · ${s.count}") }, modifier = Modifier.testTag("health-history-source-${s.key}"))
            }
        }
        scene.statusFr?.let { status ->
            Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("health-history-status"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status.startsWith("Lecture de l'archive")) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(status, style = MaterialTheme.typography.bodyMedium)
                // Une seule action qui aboutit : lire en entier ailleurs (trop dense), sinon réessayer (archive modifiée).
                scene.fallback?.let { f -> Button({ onCrumb(f) }, Modifier.heightIn(min = 48.dp).testTag("health-history-fallback")) { Text(scene.fallbackFr ?: f.labelFr) } }
                if (scene.retry) OutlinedButton(onRetry, Modifier.heightIn(min = 48.dp).testTag("health-history-retry")) { Text("Réessayer") }
                // Rien reçu, mais une période en attente : les plages, et le rattrapage.
                if (scene.columns.isEmpty()) {
                    UnreadLines(scene.unreadFr)
                    CatchUpButton(scene, onCatchUp)
                }
            }
        }
        if (scene.columns.isNotEmpty()) {
            HistoryChart(scene, focus, onFocus, ::open) { up?.let(onCrumb) }
            val f = focus?.let { scene.columns.getOrNull(it) } ?: scene.columns.lastOrNull { it.count > 0 }
            f?.let { c ->
                Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceVariant.copy(alpha = .5f), modifier = Modifier.fillMaxWidth().testTag("health-history-detail")) {
                    // Grand texte : la lecture garde toute la largeur, « Ouvrir » passe dessous (jamais un paragraphe en colonne étroite).
                    LabelAndTrailing(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp), labelShare = .72f, stackedEnd = true, label = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(c.detailFr, style = MaterialTheme.typography.bodyMedium)
                            c.compareFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("health-history-compare")) }
                        }
                    }) {
                        if (c.count > 0) TextButton({ open(scene.columns.indexOf(c)) }, Modifier.heightIn(min = 48.dp).testTag("health-history-open")) {
                            Text(if (c.drill != null) "Ouvrir" else "La journée")
                        } else if (c.unread == UnreadKind.PENDING) CatchUpButton(scene, onCatchUp)
                    }
                }
            }

        }
        scene.coverageFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("health-history-coverage")) }
        if (scene.columns.isNotEmpty()) UnreadLines(scene.unreadFr)
        scene.readingEvidenceFr?.let { Text(it, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("health-history-reading-evidence")) }
        if (scene.readingEvidenceFr != null && scene.unreadFr.isEmpty()) CatchUpButton(scene,onCatchUp)
        scene.summaryFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        onExplain?.let { explain ->
            OutlinedButton(explain, Modifier.testTag("health-history-explain")) { Text("Comprendre cette période avec l’Assistant") }
        }
        Disclosure("Comment c’est calculé", "health-history-calculation") {
            Text(scene.legendFr + (if (scene.columns.any { it.partialFr != null }) ". Colonne pâle : période incomplète." else "") +
                unreadLegend(scene),
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("health-history-legend"))
            Text("La source et la période affichées sont proposées à l’Assistant. Les mesures sont relues seulement à l’envoi, si l’accès aux archives est autorisé.")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HistoryChart(scene: HistoryScene, focus: Int?, onFocus: (Int?) -> Unit, open: (Int) -> Unit, zoomOut: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val n = scene.columns.size
    val latestFocus by rememberUpdatedState(focus)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(220.dp)) {
            Canvas(Modifier.fillMaxSize().testTag("health-history-chart")
                .semantics {
                    contentDescription = scene.descriptionFr
                    customActions = scene.columns.mapIndexedNotNull { i, c -> CustomAccessibilityAction(c.detailFr) { onFocus(i); true } } +
                        listOfNotNull(focus?.takeIf { scene.columns.getOrNull(it)?.count ?: 0 > 0 }?.let { CustomAccessibilityAction("Ouvrir la période lue") { open(it); true } })
                }
                .pointerInput(scene.columns) {
                    detectTapGestures(onDoubleTap = { p -> open((p.x / size.width * n).toInt().coerceIn(0, n - 1)) }) { p -> onFocus((p.x / size.width * n).toInt().coerceIn(0, n - 1)) }
                }
                .pointerInput(scene.columns) {
                    detectHorizontalDragGestures { change, _ -> onFocus((change.position.x / size.width * n).toInt().coerceIn(0, n - 1)) }
                }
                .pointerInput(scene.columns) {
                    // Pincer : agrandir descend dans la colonne lue (ou la plus proche des doigts), réduire remonte d'un cran.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var zoom = 1f
                        var centerX = 0f
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.size >= 2) {
                                zoom *= event.calculateZoom()
                                centerX = event.changes.map { it.position.x }.average().toFloat()
                                if (event.changes.any { it.positionChanged() }) event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        when {
                            zoom > 1.3f -> open(latestFocus ?: (centerX / size.width * n).toInt().coerceIn(0, n - 1))
                            zoom < 0.75f -> zoomOut()
                        }
                    }
                }) {
                val w = size.width; val h = size.height
                scene.yTicks.forEach { t -> drawLine(colors.outlineVariant.copy(alpha = .6f), Offset(0f, t.position * h), Offset(w, t.position * h), 1f) }
                scene.columns.forEachIndexed { i, c ->
                    val x0 = c.x0 * w; val x1 = c.x1 * w; val cx = (x0 + x1) / 2
                    val bw = ((x1 - x0) * .6f).coerceIn(2f, 26.dp.toPx())
                    if (focus == i) drawRoundRect(colors.primary.copy(alpha = .10f), Offset(x0, 0f), Size(x1 - x0, h), CornerRadius(8f, 8f))
                    when {
                        // Pas encore relue ou non lisible (CV-SANTE-5) : un contour pointillé sur la hauteur, jamais le tiret d'un vide lu.
                        c.count == 0L && c.unread != null -> drawRoundRect(colors.outline, Offset(cx - bw / 2, 4f), Size(bw, (h - 8f).coerceAtLeast(3f)),
                            CornerRadius(bw / 2, bw / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
                        c.count == 0L -> drawLine(colors.outline, Offset(cx - bw / 2, h - 3f), Offset(cx + bw / 2, h - 3f), 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
                        c.low != null && c.high != null -> {
                            // Période incomplète : plus pâle, moyenne en cercle creux (elle peut encore bouger).
                            val partial = c.partialFr != null
                            val top = h * (1 - c.high!!); val bottom = h * (1 - c.low!!)
                            drawRoundRect(colors.primary.copy(alpha = (if (focus == i) .55f else .32f) * (if (partial) .5f else 1f)), Offset(cx - bw / 2, top),
                                Size(bw, (bottom - top).coerceAtLeast(3f)), CornerRadius(bw / 2, bw / 2))
                            c.mid?.let { m -> val r = (bw / 2).coerceIn(2.5f, 6f)
                                if (partial) drawCircle(colors.primary, r - 1f, Offset(cx, h * (1 - m)), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                                else drawCircle(colors.primary, r, Offset(cx, h * (1 - m))) }
                        }
                        c.mid != null -> {
                            val top = h * (1 - c.mid!!)
                            drawRoundRect(colors.primary.copy(alpha = (if (focus == i) 1f else .75f) * (if (c.partialFr != null) .45f else 1f)),
                                Offset(cx - bw / 2, top), Size(bw, h - top), CornerRadius(5f, 5f))
                        }
                        else -> drawLine(colors.tertiary, Offset(cx - bw / 2, h - 3f), Offset(cx + bw / 2, h - 3f), 3f)
                    }
                }
            }
            // Graduations lisibles, alignées sur les lignes.
            // Au-dessus de leur ligne, jamais sous le graphique (à 200 %, « 50 » recouvrait « janv »).
            val tickH = with(androidx.compose.ui.platform.LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
            // Une graduation qui chevaucherait la précédente (grand texte, graduations serrées) est omise ; sa ligne reste.
            var below = (-1).dp
            scene.yTicks.sortedBy { it.position }.forEach { t ->
                val y = (220.dp * t.position - tickH).coerceAtLeast(0.dp)
                if (y < below) return@forEach
                below = y + tickH
                Text(t.labelFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp).offset(y = y).testTag("health-history-tick"))
            }
        }
        // Étiquettes de temps : au plus huit, entières, centrées sur leur colonne ; une étiquette qui chevaucherait la
        // précédente (texte agrandi, années, mois) est omise plutôt que coupée ou superposée. La colonne lue garde la sienne.
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelSmall
        val every = ((n + 7) / 8).coerceAtLeast(1)
        val bandH = with(androidx.compose.ui.platform.LocalDensity.current) { measurer.measure("Mg", labelStyle).size.height.toDp() }
        Canvas(Modifier.fillMaxWidth().height(bandH + 2.dp)) {
            val cell = size.width / n.coerceAtLeast(1)
            fun place(i: Int) = measurer.measure(scene.columns[i].labelFr, labelStyle.copy(color = if (focus == i) colors.primary else colors.onSurfaceVariant))
                .let { l -> l to ((i + .5f) * cell - l.size.width / 2f).coerceIn(0f, (size.width - l.size.width).coerceAtLeast(0f)) }
            val focused = focus?.takeIf { it in scene.columns.indices }?.let(::place)
            var free = 0f
            scene.columns.indices.filter { it % every == 0 }.forEach { i ->
                val (l, x) = place(i)
                val clashesFocus = focused != null && i != focus && x < focused.second + focused.first.size.width + 4f && focused.second < x + l.size.width + 4f
                if (x >= free && !clashesFocus) { drawText(l, topLeft = Offset(x, 0f)); free = x + l.size.width + 6.dp.toPx() }
            }
            focused?.let { (l, x) -> drawText(l, topLeft = Offset(x, 0f)) }
        }
    }
}

/** Ce que dit le contour pointillé, seulement quand une colonne le montre. */
private fun unreadLegend(scene: HistoryScene): String {
    val pending = scene.columns.any { it.unread == UnreadKind.PENDING }
    val locked = scene.columns.any { it.unread == UnreadKind.NOT_AUTHORIZED }
    return when {
        pending && locked -> ". Contour pointillé : période pas encore relue ou non lisible."
        pending -> ". Contour pointillé : période pas encore relue."
        locked -> ". Contour pointillé : période non lisible."
        else -> ""
    }
}

/** Les périodes pas encore relues ou non lisibles, une ligne chacune (CV-SANTE-5). */
@Composable
private fun UnreadLines(lines: List<String>) {
    if (lines.isEmpty()) return
    Column(Modifier.fillMaxWidth().testTag("health-history-unread"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { Text("$it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** « Rattraper cette période » : seulement si la scène en propose un et si l'hôte sait ouvrir le bloc du canal. */
@Composable
private fun CatchUpButton(scene: HistoryScene, onCatchUp: ((BackfillChannel) -> Unit)?) {
    val channel = scene.catchUp ?: return
    val label = scene.catchUpFr ?: return
    if (onCatchUp == null) return
    TextButton({ onCatchUp(channel) }, Modifier.heightIn(min = 48.dp).testTag("health-history-catch-up")) { Text(label) }
}

/** Disambiguate equal friendly names using received provenance, only on the protected Health screen.
 * These identifiers never enter the Assistant's textual facts or model prompt. */
internal fun healthHistorySourceLabels(sources:List<SourceChip>):Map<String,String> = buildMap {
    sources.groupBy {it.labelFr}.forEach { (label, group) ->
        val identities=group.associate { source -> source.key to runCatching {
            Json.parseToJsonElement(source.key).jsonArray.map { (it as? JsonPrimitive)?.contentOrNull }
        }.getOrDefault(emptyList()) }
        val fields=listOf(2 to "appareil",1 to "application",3 to "fabricant",4 to "modèle",0 to "canal")
            .filter { (index,_) -> identities.values.map {it.getOrNull(index)}.distinct().size>1 }
        val distinguishing=fields.firstOrNull { (index,_) -> identities.values.map {it.getOrNull(index)}.distinct().size==group.size }
            ?.let {listOf(it)} ?: fields
        group.forEach { source ->
            val details=distinguishing.joinToString(" · ") { (index,name) ->
                "$name : ${identities.getValue(source.key).getOrNull(index) ?: "non renseigné"}"
            }
            put(source.key,if(details.isBlank())label else "$label · $details")
        }
    }
}

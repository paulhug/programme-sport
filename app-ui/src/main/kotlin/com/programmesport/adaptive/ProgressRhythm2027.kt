@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.programmesport.experience.progress.RhythmKind
import com.programmesport.experience.progress.RhythmScene
import java.time.LocalDate

/** Couleur d'une nature d'activité, la même dans la grille et sa légende. */
@Composable
internal fun rhythmColor(kind: RhythmKind): Color = when (kind) {
    RhythmKind.ENDURANCE -> MaterialTheme.colorScheme.primary
    RhythmKind.STRENGTH -> MaterialTheme.colorScheme.tertiary
    RhythmKind.MOBILITY -> MaterialTheme.colorScheme.secondary
    RhythmKind.OTHER -> MaterialTheme.colorScheme.outline
}

/**
 * La régularité dessinée (Progrès 2027) : une colonne par semaine, une case par jour (lundi en haut),
 * pleine aux couleurs de ce qui a été fait, vide sans activité enregistrée — jamais « repos ».
 * Toucher un jour le lit ; TalkBack passe d'un jour actif à l'autre.
 */
@Composable
internal fun ProgressRhythm2027(scene: RhythmScene, modifier: Modifier = Modifier) {
    val active = scene.activeDays
    var selected by rememberSaveable(scene.weeks.firstOrNull()?.monday, scene.weeks.size) {
        mutableStateOf(active.lastOrNull()?.date?.toString())
    }
    val day = scene.weeks.flatMap { it.days }.firstOrNull { it.date.toString() == selected }
    val colors = scene.legend.associateWith { rhythmColor(it) }
    val allColors = RhythmKind.entries.associateWith { rhythmColor(it) }
    val empty = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f)
    val ink = MaterialTheme.colorScheme.onSurface
    val onLabel = MaterialTheme.colorScheme.onSurfaceVariant
    val text = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = onLabel)
    // Lu à l'appel (jamais une instance capturée d'une composition antérieure).
    val step = { forward: Boolean ->
        val current = selected?.let(LocalDate::parse)
        val next = if (forward) active.firstOrNull { current == null || it.date.isAfter(current) } else active.lastOrNull { current == null || it.date.isBefore(current) }
        next?.let { selected = it.date.toString() }
        Unit
    }

    Column(modifier.fillMaxWidth().testTag("progress-rhythm"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Overline("Régularité, semaine par semaine")
        val weeks = scene.weeks
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = if (weeks.size > 20) 2.dp else 3.dp
            val labelW = 14.dp
            val cell = ((maxWidth - labelW - gap * (weeks.size - 1)) / weeks.size).coerceIn(5.dp, 26.dp)
            val height = cell * 7 + gap * 6 + 18.dp
            Canvas(Modifier.width(labelW + (cell + gap) * weeks.size).height(height)
                .semantics {
                    contentDescription = scene.descriptionFr
                    stateDescription = day?.let { d -> d.dayFr + " : " + (d.itemsFr.joinToString(" ; ").ifEmpty { "aucune activité enregistrée" }) } ?: ""
                    customActions = listOf(
                        CustomAccessibilityAction("Jour actif suivant") { step(true); true },
                        CustomAccessibilityAction("Jour actif précédent") { step(false); true },
                    )
                }
                .pointerInput(scene) {
                    detectTapGestures { at ->
                        val c = cell.toPx(); val g = gap.toPx(); val top = 18.dp.toPx(); val left = labelW.toPx()
                        val col = ((at.x - left) / (c + g)).toInt(); val row = ((at.y - top) / (c + g)).toInt()
                        weeks.getOrNull(col)?.days?.getOrNull(row)?.takeIf { it.shown }?.let { selected = it.date.toString() }
                    }
                }
                .testTag("progress-rhythm-grid")) {
                val c = cell.toPx(); val g = gap.toPx(); val top = 18.dp.toPx(); val left = labelW.toPx()
                val r = minOf(c * 0.28f, 4.dp.toPx())
                weeks.forEachIndexed { w, week ->
                    val x = left + w * (c + g)
                    week.monthFr?.let { m -> drawText(text.measure(m, labelStyle), topLeft = Offset(x, 0f)) }
                    week.days.forEachIndexed { d, rd ->
                        if (!rd.shown) return@forEachIndexed
                        val y = top + d * (c + g)
                        if (rd.kinds.isEmpty()) drawRoundRect(empty, Offset(x, y), Size(c, c), CornerRadius(r))
                        else {
                            // Deux natures le même jour : la case se partage, chaque part à sa couleur.
                            val share = c / rd.kinds.size
                            rd.kinds.forEachIndexed { i, k ->
                                drawRoundRect(allColors.getValue(k), Offset(x, y + i * share), Size(c, share), CornerRadius(r))
                            }
                        }
                        if (rd.date.toString() == selected) drawRoundRect(ink, Offset(x - 1.5f, y - 1.5f), Size(c + 3f, c + 3f), CornerRadius(r + 1.5f), style = Stroke(2.dp.toPx()))
                    }
                }
                // Lundi, mercredi, vendredi : repères discrets à gauche.
                if (c >= 9.dp.toPx()) listOf(0 to "L", 2 to "M", 4 to "V").forEach { (d, s) ->
                    val l = text.measure(s, labelStyle)
                    drawText(l, topLeft = Offset(0f, top + d * (c + g) + (c - l.size.height) / 2))
                }
            }
        }
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("progress-rhythm-day"),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(day?.dayFr?.replaceFirstChar { it.uppercase() } ?: "Touchez un jour", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (day != null) {
                    if (day.itemsFr.isEmpty()) Text("Aucune activité enregistrée ce jour-là.", style = MaterialTheme.typography.bodySmall, color = onLabel)
                    day.itemsFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton({ step(false) }, Modifier.heightIn(min = 48.dp).testTag("progress-rhythm-previous")) { Text("‹ Jour actif précédent") }
            Spacer(Modifier.weight(1f))
            TextButton({ step(true) }, Modifier.heightIn(min = 48.dp).testTag("progress-rhythm-next")) { Text("Suivant ›") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            scene.legend.forEach { k ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colors.getValue(k)))
                    Text(k.labelFr, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(empty))
                Text("Rien d'enregistré", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(scene.summaryFr.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = onLabel,
            modifier = Modifier.testTag("progress-rhythm-summary"))
        scene.scopeFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = onLabel) }
    }
}

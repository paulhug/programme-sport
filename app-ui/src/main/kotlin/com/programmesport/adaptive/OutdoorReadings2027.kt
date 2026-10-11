@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.*
import kotlin.math.roundToInt

/**
 * Outdoor 2027 — lire avant de partir (recette Galaxy 0.46) : la praticabilité par segment telle
 * que les données la fondent, et la préparation de la sortie. Présentation pure : les scènes viennent
 * de `OutdoorConfidence` et `OutdoorPreparation` ; toucher un passage montre le même point sur le
 * profil et la carte (l'hôte décide). Rien ici n'est une garantie, et l'écran le dit.
 */

/** Légende du ruban, seulement pour les tons présents. */
@Composable
internal fun ToneLegend(scene: ConfidenceScene) {
    val colors = toneColors()
    FlowRow(Modifier.fillMaxWidth().testTag("outdoor-tone-legend"), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        scene.shares.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToneSwatch(s.tone, colors.getValue(s.tone))
                Text(s.labelFr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ToneSwatch(tone: ConfidenceTone, color: Color, width: androidx.compose.ui.unit.Dp = 14.dp) {
    Canvas(Modifier.size(width, 8.dp)) {
        if (tone == ConfidenceTone.UNKNOWN) {
            drawRect(color.copy(alpha = .18f))
            clipRect { var x = -size.height; while (x < size.width) { drawLine(color.copy(alpha = .7f), Offset(x, size.height), Offset(x + size.height, 0f), 1.dp.toPx()); x += 4.dp.toPx() } }
        } else drawRoundRect(color.copy(alpha = if (tone == ConfidenceTone.CLEAR) .75f else 1f), cornerRadius = CornerRadius(2.dp.toPx()))
    }
}

/**
 * Praticabilité : une phrase honnête, la répartition (barre et longueurs), les passages à regarder
 * — où, pourquoi, quoi vérifier sur place, d'après quoi — et ce que les données ne disent pas.
 */
@Composable
internal fun RouteConfidence2027(scene: ConfidenceScene, show: (Passage) -> Unit) {
    val colors = toneColors()
    var all by rememberSaveable(scene.passages.size) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().testTag("outdoor-confidence"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Overline("Praticabilité ${scene.modeFr}")
            Text(scene.headlineFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }.testTag("outdoor-confidence-headline"))
            Text(scene.bodyFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Répartition par longueur : une barre, puis les longueurs exactes (la barre seule ne suffit pas).
        if (scene.shares.isNotEmpty()) {
            Canvas(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).testTag("outdoor-confidence-bar")
                .semantics { contentDescription = scene.shares.joinToString(", ") { "${it.labelFr} ${OutdoorScenes.km(it.lengthM)}, ${(it.fraction * 100).roundToInt()} %" } }) {
                var x = 0f
                scene.shares.sortedBy { it.tone.ordinal }.forEach { s ->
                    val w = (s.fraction * size.width).toFloat()
                    val c = colors.getValue(s.tone)
                    if (s.tone == ConfidenceTone.UNKNOWN) {
                        drawRect(c.copy(alpha = .18f), Offset(x, 0f), Size(w, size.height))
                        val x0 = x
                        clipRect(x0, 0f, x0 + w, size.height) { var h = x0 - size.height; while (h < x0 + w) { drawLine(c.copy(alpha = .7f), Offset(h, size.height), Offset(h + size.height, 0f), 1.dp.toPx()); h += 4.dp.toPx() } }
                    } else drawRect(c.copy(alpha = if (s.tone == ConfidenceTone.CLEAR) .75f else 1f), Offset(x, 0f), Size(w, size.height))
                    x += w
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                scene.shares.sortedBy { it.tone.ordinal }.forEach { s ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToneSwatch(s.tone, colors.getValue(s.tone))
                        LabelAndTrailing(Modifier.weight(1f), label = { Text(s.labelFr, style = MaterialTheme.typography.bodyMedium) }) {
                            Text("${OutdoorScenes.km(s.lengthM)} · ${(s.fraction * 100).roundToInt()} %", style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (scene.passages.isNotEmpty()) {
            Overline("Passages à regarder · ${scene.passages.size}")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    val shown = if (all) scene.passages else scene.passages.take(3)
                    shown.forEachIndexed { i, p ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 28.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                        PassageRow(p, colors.getValue(p.tone)) { show(p) }
                    }
                    if (scene.passages.size > 3) TextButton({ all = !all }, Modifier.padding(start = 16.dp).testTag("outdoor-passages-all")) {
                        Text(if (all) "Moins de passages" else "Voir les ${scene.passages.size} passages")
                    }
                }
            }
        }
        if (scene.unknowns.isNotEmpty()) Column(Modifier.testTag("outdoor-unknowns"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Overline("Ce que les données ne disent pas")
            scene.unknowns.take(4).forEach { u ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.outline, fontWeight = FontWeight.Bold)
                    LabelAndTrailing(Modifier.weight(1f), labelShare = .6f, label = { Text(u.textFr, style = MaterialTheme.typography.bodySmall) }) {
                        Text(OutdoorScenes.km(u.lengthM), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        scene.geometryFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
        Text(scene.disclaimerFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("outdoor-confidence-disclaimer"))
    }
}

@Composable
private fun PassageRow(p: Passage, color: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = listOfNotNull(p.titleFr, p.whereFr, p.whyFr.joinToString(" ; "), p.checkFr?.let { "Sur place : $it" }, "Toucher pour le voir sur le profil et la carte").joinToString(". ")
        }.testTag("outdoor-passage-${p.index}")) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.padding(top = 3.dp).width(4.dp).height(40.dp).background(color, RoundedCornerShape(2.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LabelAndTrailing(Modifier.fillMaxWidth(), label = { Text(p.titleFr, style = MaterialTheme.typography.titleSmall, color = color) }) {
                    Text(p.whereFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                p.whyFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                p.checkFr?.let { Text("Sur place : $it", style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic)) }
                Text(p.evidenceFr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * « Avant de partir » : chaque ligne dit son état (prêt, à faire, attention, inconnu) par un signe
 * ET des mots ; l'action proposée est celle que l'application sait vraiment faire.
 */
@Composable
internal fun RoutePreparation2027(scene: PreparationScene, act: (PrepItem) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("outdoor-preparation"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Overline("Avant de partir")
            Text(scene.headlineFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }.testTag("outdoor-preparation-headline"))
        }
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 6.dp)) {
                scene.items.forEachIndexed { i, item ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 52.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp).testTag("outdoor-prep-${item.key}"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        StateMark(item.state)
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.titleFr, style = MaterialTheme.typography.titleSmall)
                            Text(item.detailFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            item.actionFr?.takeIf { item.action != PrepAction.NONE }?.let { label ->
                                TextButton({ act(item) }, Modifier.offset(x = (-12).dp).testTag("outdoor-prep-action-${item.key}")) { Text(label) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StateMark(state: PrepState) {
    val (glyph, color, word) = when (state) {
        PrepState.READY -> Triple("✓", MaterialTheme.colorScheme.secondary, "vérifié")
        PrepState.TODO -> Triple("", MaterialTheme.colorScheme.onSurfaceVariant, "à faire")
        PrepState.ATTENTION -> Triple("!", MaterialTheme.colorScheme.tertiary, "attention")
        PrepState.UNKNOWN -> Triple("?", MaterialTheme.colorScheme.outline, "inconnu")
    }
    Box(Modifier.padding(top = 2.dp).size(24.dp).then(
        if (state == PrepState.READY || state == PrepState.ATTENTION) Modifier.background(color, CircleShape) else Modifier.border(1.5.dp, color, CircleShape))
        .semantics { contentDescription = word }, contentAlignment = Alignment.Center) {
        if (glyph.isNotEmpty()) Text(glyph, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = if (state == PrepState.READY || state == PrepState.ATTENTION) MaterialTheme.colorScheme.surface else color)
    }
}

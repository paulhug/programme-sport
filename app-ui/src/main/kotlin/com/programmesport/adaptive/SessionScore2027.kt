package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.training.BeatKind
import com.programmesport.experience.training.ScoreBeat
import com.programmesport.experience.training.SessionScore

/**
 * La partition d'une séance prévue (Entraînement 2027) : une barre par série, un silence par repos
 * prescrit, un temps court d'installation, aux couleurs des blocs. On la parcourt au doigt (toucher ou
 * glisser à l'horizontale ; un glissé vertical reste à la page) ou par série, et une phrase dit ce
 * qu'on ferait à ce moment. Tout est prévu ; l'estimation est dite sous la partition.
 */
@Composable
internal fun SessionScore2027(score: SessionScore, modifier: Modifier = Modifier, compact: Boolean = false, tag: String = "session-score") {
    var cursor by rememberSaveable(score.totalS, score.beats.size) { mutableIntStateOf(0) }
    val moment = score.at(cursor)
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val colors = MaterialTheme.colorScheme
    val blockColors = score.steps.map { blockColor(it.block) }
    val work = score.work
    // Lus à l'appel, jamais capturés : un rappel gardé d'une composition antérieure resterait juste.
    val nextSet = { score.at(cursor).beat.let { now -> work.firstOrNull { it.startS > now.startS } }?.let { cursor = it.startS }; Unit }
    val previousSet = { score.at(cursor).beat.let { now -> work.lastOrNull { it.startS < now.startS } }?.let { cursor = it.startS }; Unit }
    val nextStep = { score.at(cursor).beat.let { now -> score.beats.firstOrNull { it.step > now.step } }?.let { cursor = it.startS }; Unit }

    Column(modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(if (compact) 56.dp else 84.dp)
            .semantics {
                contentDescription = score.descriptionFr
                stateDescription = "${moment.clockFr} : ${moment.textFr}"
                customActions = listOf(
                    CustomAccessibilityAction("Série suivante") { nextSet(); true },
                    CustomAccessibilityAction("Série précédente") { previousSet(); true },
                    CustomAccessibilityAction("Exercice suivant") { nextStep(); true },
                )
            }
            .pointerInput(score) {
                detectTapGestures { at -> cursor = (at.x / size.width * score.totalS).toInt().coerceIn(0, score.totalS - 1) }
            }
            .pointerInput(score) {
                var last: ScoreBeat? = null
                detectHorizontalDragGestures(onDragStart = { last = null }) { change, _ ->
                    change.consume()
                    cursor = (change.position.x / size.width * score.totalS).toInt().coerceIn(0, score.totalS - 1)
                    val b = score.at(cursor).beat
                    // Une accroche discrète quand on change de série, jamais à chaque pixel.
                    if (b != last && b.kind == BeatKind.WORK && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    last = b
                }
            }
            .testTag("$tag-canvas")) {
            val w = size.width; val h = size.height
            fun x(s: Int) = s.toFloat() / score.totalS * w
            val base = h * 0.86f
            val barH = h * 0.72f
            // Le fil du temps : pointillé sous les repos, plein sous le travail.
            drawLine(colors.outlineVariant, Offset(0f, base), Offset(w, base), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            score.beats.forEach { b ->
                val c = blockColors[b.step]
                val x0 = x(b.startS); val x1 = maxOf(x(b.endS) - 1.dp.toPx(), x0 + 1.5.dp.toPx())
                val on = b == moment.beat
                when (b.kind) {
                    BeatKind.WORK -> drawRoundRect(c.copy(alpha = if (on) 1f else 0.82f), Offset(x0, base - barH), Size(x1 - x0, barH),
                        CornerRadius(2.5.dp.toPx()))
                    BeatKind.SETUP -> drawRoundRect(c.copy(alpha = 0.28f), Offset(x0, base - barH * 0.32f), Size(x1 - x0, barH * 0.32f),
                        CornerRadius(2.dp.toPx()))
                    BeatKind.REST -> if (on) drawLine(c, Offset(x0, base), Offset(x1, base), 3.dp.toPx())
                }
            }
            // Début de chaque étape : un repère fin au-dessus de la partition.
            score.steps.forEach { s -> drawLine(colors.outline.copy(alpha = .5f), Offset(x(s.startS), 0f), Offset(x(s.startS), h * 0.1f), 1.dp.toPx()) }
            // Le curseur.
            val cx = x(cursor)
            drawLine(colors.onSurface, Offset(cx, 0f), Offset(cx, h), 2.dp.toPx())
            drawCircle(colors.onSurface, 4.5.dp.toPx(), Offset(cx, 4.5.dp.toPx()))
            drawCircle(colors.surface, 2.dp.toPx(), Offset(cx, 4.5.dp.toPx()))
            if (moment.beat.kind == BeatKind.WORK) drawRoundRect(colors.onSurface, Offset(x(moment.beat.startS) - 1.dp.toPx(), base - barH - 1.dp.toPx()),
                Size(x(moment.beat.endS) - x(moment.beat.startS) + 1.dp.toPx(), barH + 2.dp.toPx()), CornerRadius(3.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        }
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("$tag-moment")) {
            Text(moment.clockFr, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.primary,
                modifier = Modifier.widthIn(min = 64.dp))
            Text(moment.textFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(previousSet, Modifier.heightIn(min = 48.dp).testTag("$tag-previous"), enabled = work.any { it.startS < moment.beat.startS }) { Text("‹ Série précédente") }
            Spacer(Modifier.weight(1f))
            TextButton(nextSet, Modifier.heightIn(min = 48.dp).testTag("$tag-next"), enabled = work.any { it.startS > moment.beat.startS }) { Text("Série suivante ›") }
        }
        if (!compact) {
            Text(score.shareFr.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("$tag-share"))
            Text(score.noteFr, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

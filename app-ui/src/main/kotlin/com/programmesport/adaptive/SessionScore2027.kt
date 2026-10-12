@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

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
/**
 * Position des battements sur la largeur [w] : le temps à l'échelle, sauf une transition de durée inconnue (D1), qui
 * reçoit une encoche fixe [notch] **hors échelle** — on la voit, on ne lui prête aucune durée.
 */
private class ScoreLayout(score: SessionScore, w: Float, notch: Float) {
    val start = FloatArray(score.beats.size)
    val width = FloatArray(score.beats.size)
    private val beats = score.beats
    init {
        val unknown = score.unknownTransitions
        val timeW = (w - unknown * notch).coerceAtLeast(w * .5f)
        var x = 0f
        beats.forEachIndexed { i, b ->
            start[i] = x
            width[i] = if (b.kind == BeatKind.TRANSITION && b.seconds == 0) notch else b.seconds.toFloat() / score.totalS.coerceAtLeast(1) * timeW
            x += width[i]
        }
    }
    /** Abscisse de l'instant [s] (secondes), dans son battement. */
    fun x(s: Int): Float {
        val i = beats.indexOfLast { it.startS <= s && !(it.kind == BeatKind.TRANSITION && it.seconds == 0) }.coerceAtLeast(0)
        val b = beats[i]
        return start[i] + if (b.seconds > 0) (s - b.startS).coerceIn(0, b.seconds).toFloat() / b.seconds * width[i] else 0f
    }
    /** Instant (secondes) sous l'abscisse [px]. */
    fun seconds(px: Float, total: Int): Int {
        val i = (beats.indices.lastOrNull { start[it] <= px } ?: 0)
        val b = beats[i]
        val inside = if (width[i] > 0 && b.seconds > 0) ((px - start[i]) / width[i] * b.seconds).toInt() else 0
        return (b.startS + inside).coerceIn(0, (total - 1).coerceAtLeast(0))
    }
}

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
    val nextPhase = { score.at(cursor).beat.let { now -> score.phases.firstOrNull { it.startS > now.startS } }?.let { cursor = it.startS }; Unit }

    Column(modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(if (compact) 56.dp else 84.dp)
            .semantics {
                contentDescription = score.descriptionFr
                stateDescription = "${moment.clockFr} : ${moment.textFr}"
                customActions = listOfNotNull(
                    CustomAccessibilityAction("Série suivante") { nextSet(); true },
                    CustomAccessibilityAction("Série précédente") { previousSet(); true },
                    CustomAccessibilityAction("Exercice suivant") { nextStep(); true },
                    if (score.phases.isNotEmpty()) CustomAccessibilityAction("Phase suivante") { nextPhase(); true } else null,
                )
            }
            .pointerInput(score) {
                detectTapGestures { at -> cursor = ScoreLayout(score, size.width.toFloat(), 10.dp.toPx()).seconds(at.x, score.totalS) }
            }
            .pointerInput(score) {
                var last: ScoreBeat? = null
                detectHorizontalDragGestures(onDragStart = { last = null }) { change, _ ->
                    change.consume()
                    cursor = ScoreLayout(score, size.width.toFloat(), 10.dp.toPx()).seconds(change.position.x, score.totalS)
                    val b = score.at(cursor).beat
                    // Une accroche discrète quand on change de série, jamais à chaque pixel.
                    if (b != last && b.kind == BeatKind.WORK && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    last = b
                }
            }
            .testTag("$tag-canvas")) {
            val w = size.width; val h = size.height
            val layout = ScoreLayout(score, w, 10.dp.toPx())
            fun x(s: Int) = layout.x(s)
            val base = h * 0.86f
            val barH = h * 0.72f
            // Phases (D1) : tons alternés de la couleur de bloc, plein puis 70 %.
            val tone = score.beats.map { b -> if ((score.phaseAt(b)?.order ?: 1) % 2 == 0) .7f else 1f }
            // Le fil du temps : pointillé sous les repos, plein sous le travail.
            drawLine(colors.outlineVariant, Offset(0f, base), Offset(w, base), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            score.beats.forEachIndexed { i, b ->
                val c = blockColors[b.step]
                val x0 = layout.start[i]; val x1 = maxOf(layout.start[i] + layout.width[i] - 1.dp.toPx(), x0 + 1.5.dp.toPx())
                val on = b == moment.beat
                when (b.kind) {
                    BeatKind.WORK -> drawRoundRect(c.copy(alpha = (if (on) 1f else 0.82f) * tone[i]), Offset(x0, base - barH), Size(x1 - x0, barH),
                        CornerRadius(2.5.dp.toPx()))
                    BeatKind.SETUP -> drawRoundRect(c.copy(alpha = 0.28f * tone[i]), Offset(x0, base - barH * 0.32f), Size(x1 - x0, barH * 0.32f),
                        CornerRadius(2.dp.toPx()))
                    BeatKind.REST -> if (on) drawLine(c, Offset(x0, base), Offset(x1, base), 3.dp.toPx())
                    BeatKind.TRANSITION -> {
                        val top = base - barH * 0.5f
                        val ink = colors.onSurfaceVariant
                        if (b.seconds == 0) {
                            // Durée inconnue : une encoche en pointillé, hors échelle.
                            drawRoundRect(ink, Offset(x0 + 2.dp.toPx(), top), Size(x1 - x0 - 3.dp.toPx(), barH * 0.5f), CornerRadius(2.dp.toPx()),
                                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))))
                        } else {
                            // Durée fondée : hachures fines sur sa vraie largeur.
                            drawRoundRect(ink.copy(alpha = .5f), Offset(x0, top), Size(x1 - x0, barH * 0.5f), CornerRadius(2.dp.toPx()), style = Stroke(1.dp.toPx()))
                            var hx = x0
                            while (hx < x1) { drawLine(ink.copy(alpha = .45f), Offset(hx, base), Offset(minOf(hx + barH * 0.5f, x1), top), 1.dp.toPx()); hx += 5.dp.toPx() }
                        }
                    }
                }
            }
            // Début de chaque phase : un repère sur toute la hauteur.
            score.phases.drop(1).forEach { p -> drawLine(colors.outline, Offset(x(p.startS), 0f), Offset(x(p.startS), base), 1.5.dp.toPx()) }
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
        // L'instant lu : l'heure à gauche ; au grand texte, au-dessus (côte à côte, la phrase n'aurait plus qu'une colonne
        // et les mots se couperaient).
        val clock: @Composable () -> Unit = {
            Text(moment.clockFr, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.primary,
                modifier = Modifier.widthIn(min = 64.dp))
        }
        val said: @Composable () -> Unit = {
            Column {
                moment.phaseFr?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.testTag("$tag-phase")) }
                Text(moment.textFr, style = MaterialTheme.typography.bodyMedium)
            }
        }
        val momentModifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("$tag-moment")
        if (largeText()) Column(momentModifier, verticalArrangement = Arrangement.spacedBy(2.dp)) { clock(); said() }
        else Row(momentModifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            clock(); Box(Modifier.weight(1f)) { said() }
        }
        // Phases (D1) : nommées sous la partition, et chacune y ramène d'un toucher.
        if (score.phases.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().testTag("$tag-phases")) {
            val here = score.phaseAt(moment.beat)?.id
            score.phases.forEach { p ->
                FilterChip(selected = p.id == here, onClick = { cursor = p.startS }, label = { Text("${p.order} · ${p.titleFr}") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("$tag-phase-${p.id}"))
            }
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

package com.programmesport.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.experience.training.TempoView
import kotlin.math.cos
import kotlin.math.sin

/**
 * Métronome de tempo (voiture du futur, 26/10) : quand la prescription chiffre chaque phase (« 2-1-2 »), un anneau
 * découpé en phases fait tourner un point lumineux au rythme prescrit, nomme la phase en cours et vibre à chaque
 * changement. Il se lance à la demande, ne compte rien dans le journal (le compteur de répétitions est un guide) et
 * s'arrête dès qu'on le touche. Sans durée pour une phase, il n'est pas proposé : jamais de rythme inventé.
 */
@Composable
internal fun TempoMetronome2027(tempo: TempoView, key: String) {
    val phases = tempo.phases
    val total = tempo.secondsPerRep ?: return
    if (phases.isEmpty() || total <= 0.0) return
    var running by remember(key) { mutableStateOf(false) }
    var phase by remember(key) { mutableIntStateOf(0) }
    var rep by remember(key) { mutableIntStateOf(0) }
    val progress = remember(key) { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val hapticsOn = LocalSportHaptics.current
    val motion = rememberForegroundMotion()
    LaunchedEffect(running, key) {
        if (!running) { progress.snapTo(0f); phase = 0; rep = 0; return@LaunchedEffect }
        rep = 1
        while (true) {
            for (i in phases.indices) {
                phase = i
                if (hapticsOn) haptics.performHapticFeedback(if (i == 0) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                progress.snapTo(0f)
                progress.animateTo(1f, tween(((phases[i].seconds ?: 0.0) * 1000).toInt().coerceAtLeast(120), easing = LinearEasing))
            }
            rep++
        }
    }
    val u = universe(Universe.TRAINING)
    val starts = phases.runningFold(0.0) { acc, p -> acc + (p.seconds ?: 0.0) }
    val current = phases.getOrNull(phase)
    val spoken = if (running && current != null) "${current.labelFr}, répétition $rep" else "Métronome du tempo ${tempo.shortFr}, arrêté"
    Surface(onClick = { running = !running }, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite }.testTag("training-tempo")) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 10.dp.toPx()
                    val inset = stroke / 2 + 4.dp.toPx()
                    val arc = Size(size.width - 2 * inset, size.height - 2 * inset)
                    val gap = 6f
                    phases.forEachIndexed { i, p ->
                        val start = -90f + 360f * (starts[i] / total).toFloat()
                        val sweep = (360f * ((p.seconds ?: 0.0) / total).toFloat() - gap).coerceAtLeast(2f)
                        val active = running && i == phase
                        val color = if (p.explosive) u.hero[1] else u.hero[if (i % 2 == 0) 0 else 2]
                        drawArc(color.copy(alpha = if (active) 1f else .32f), start + gap / 2, sweep, false, Offset(inset, inset), arc,
                            style = Stroke(if (active) stroke * 1.25f else stroke, cap = StrokeCap.Round))
                    }
                    if (running) {
                        // Le point parcourt l'anneau au rythme prescrit ; immobile au début de la phase si les animations sont réduites.
                        val t = ((starts[phase] + (phases[phase].seconds ?: 0.0) * (if (motion) progress.value else 0f)) / total).toFloat()
                        val a = Math.toRadians((-90.0 + 360.0 * t))
                        val r = arc.width / 2
                        val c = Offset(size.width / 2 + (r * cos(a)).toFloat(), size.height / 2 + (r * sin(a)).toFloat())
                        drawCircle(Brush.radialGradient(listOf(Color.White, u.hero[0].copy(alpha = 0f)), c, 14.dp.toPx()), 14.dp.toPx(), c)
                        drawCircle(Color.White, 4.dp.toPx(), c)
                    }
                }
                Text(tempo.raw.ifBlank { tempo.shortFr.removePrefix("tempo ").trim() }, style = SportType.metric.copy(fontSize = 22.sp, lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("MÉTRONOME DU TEMPO", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (running && current != null) {
                    Text(current.labelFr, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("répétition $rep · guide, rien n'est enregistré", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Toucher pour arrêter", style = MaterialTheme.typography.labelLarge, color = u.accent)
                } else {
                    Text(tempo.textFr, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                    Text("Toucher pour suivre le rythme", style = MaterialTheme.typography.labelLarge, color = u.accent)
                }
            }
        }
    }
}

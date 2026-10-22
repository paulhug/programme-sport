package com.programmesport.adaptive

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.OutingRecordingLine
import com.programmesport.experience.outdoor.RecordingTone2027

/**
 * La ligne d'état de l'enregistrement, sous le titre de la page sortie (décision CV-OUTDOOR-2) : « Enregistrement ·
 * 2,4 km mesurés · 18 min écoulées », « En pause · rien n'est mesuré » ou « Enregistrement interrompu · dernière mesure
 * à 10:42 » ; puis le signal qui manque et ce qui n'est pas gardé. Composant réutilisable : la page sortie le pose sous
 * son titre dès qu'une sortie est enregistrée (raccord de la page au lot suivant, avec la fusion des signatures).
 *
 * Un point bat pendant l'enregistrement (immobile si l'animation est réduite), creux en pause ; le ton d'attention est
 * celui d'une prudence (`tertiary`), jamais le rouge d'une erreur. TalkBack lit la ligne entière en une fois.
 */
@Composable
internal fun OutingRecordingLine2027(line: OutingRecordingLine, modifier: Modifier = Modifier, onAction: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val accent = when (line.tone) {
        RecordingTone2027.LIVE, RecordingTone2027.DONE -> c.primary
        RecordingTone2027.PAUSED -> c.onSurfaceVariant
        RecordingTone2027.ATTENTION -> c.tertiary
    }
    val beating = rememberForegroundMotion() && line.tone == RecordingTone2027.LIVE
    val pulse = if (beating) {
        val t = rememberInfiniteTransition(label = "recording-pulse")
        t.animateFloat(.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "recording-pulse-alpha").value
    } else 1f
    Column(modifier.fillMaxWidth().testTag("outing-recording"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = line.accessibilityFr },
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Canvas(Modifier.size(10.dp)) {
                    if (line.tone == RecordingTone2027.PAUSED) drawCircle(accent, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                    else drawCircle(accent.copy(alpha = pulse))
                }
                Text(line.textFr, Modifier.weight(1f).testTag("outing-recording-text"), style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold, color = if (line.tone == RecordingTone2027.ATTENTION) c.tertiary else c.onSurface)
            }
            line.signalFr?.let { Text(it, Modifier.padding(start = 20.dp).testTag("outing-recording-signal"), style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium, color = if (line.tone == RecordingTone2027.ATTENTION) c.tertiary else c.onSurfaceVariant) }
            line.detailFr?.let { Text(it, Modifier.padding(start = 20.dp).testTag("outing-recording-detail"), style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant) }
        }
        val action = line.actionFr
        if (action != null && onAction != null) OutlinedButton(onAction, Modifier.padding(start = 20.dp).heightIn(min = 48.dp).testTag("outing-recording-action")) {
            Text(action)
        }
    }
}

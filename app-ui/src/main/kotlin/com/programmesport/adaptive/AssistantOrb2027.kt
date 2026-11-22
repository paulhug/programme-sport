package com.programmesport.adaptive

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * L'orbe de l'Assistant (voiture du futur, 26/10) : une sphère de lumière vivante — trois nappes de couleur qui
 * orbitent les unes autour des autres, comme un liquide derrière du verre. Au repos elle respire lentement ; quand
 * l'Assistant prépare une réponse, elle s'anime plus vite et s'intensifie. Animations réduites : une sphère fixe.
 */
@Composable
internal fun AssistantOrb2027(modifier: Modifier = Modifier, thinking: Boolean = false, description: String? = null) {
    // Recette 18/11 : un disque plein de la couleur de l'Assistant, sans nappes en dégradé. Seule la rédaction pulse, et la
    // pulsation n'est lue qu'au dessin : l'orbe ne recompose jamais son parent à chaque image.
    val motion = rememberSportMotion()
    val color = universe(Universe.ASSISTANT).accent
    val pulse = if (motion && thinking) rememberInfiniteTransition(label = "assistant-orb")
        .animateFloat(.86f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "orb-pulse") else null
    Canvas(modifier.clip(CircleShape).then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)) {
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(color, r * (pulse?.value ?: 1f), c)
        drawCircle(Color.White.copy(alpha = .9f), r * .22f, Offset(c.x - r * .28f, c.y - r * .28f))
    }
}

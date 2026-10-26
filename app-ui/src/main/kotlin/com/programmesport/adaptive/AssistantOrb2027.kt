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
    val motion = rememberSportMotion()
    val period = if (thinking) 2600 else 7000
    val t = rememberInfiniteTransition(label = "assistant-orb")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(period, easing = LinearEasing)), label = "orb-phase")
    val pulse by t.animateFloat(.94f, 1f, infiniteRepeatable(tween(if (thinking) 700 else 2200), RepeatMode.Reverse), label = "orb-pulse")
    val a = if (motion) phase else .12f
    val p = if (motion) pulse else 1f
    val indigo = Color(0xFF5B4BFF); val violet = Color(0xFFB04BFF); val cyan = Color(0xFF3FD6FF); val ember = Color(0xFFFF7A59)
    Canvas(modifier.clip(CircleShape).then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)) {
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        fun blob(color: Color, k: Float, offset: Float, radius: Float, alpha: Float) {
            val ang = 2 * PI * (a * k + offset)
            val o = Offset(c.x + (cos(ang) * r * .38f).toFloat(), c.y + (sin(ang * 1.3) * r * .34f).toFloat())
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), o, r * radius), r * radius, o)
        }
        drawCircle(Brush.radialGradient(listOf(Color(0xFF231A55), Color(0xFF0D0A20)), c, r), r * p, c)
        blob(indigo, 1f, 0f, 1.05f, .95f)
        blob(violet, -1f, .33f, .9f, .85f)
        blob(cyan, 2f, .66f, .7f, if (thinking) .9f else .65f)
        if (thinking) blob(ember, -2f, .15f, .55f, .7f)
        // Reflet de verre en haut à gauche, puis un liseré clair.
        val g = Offset(c.x - r * .35f, c.y - r * .4f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .45f), Color.Transparent), g, r * .55f), r * .55f, g)
        drawCircle(Color.White.copy(alpha = .22f), r * p - 1f, c, style = Stroke(1.5f))
    }
}

package com.programmesport.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.experience.training.LineStatus
import com.programmesport.experience.training.SessionReport
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signature de la séance (voiture du futur, 26/10) : une œuvre unique, dessinée par ce qui a réellement été fait.
 * Un rayon par exercice, dans l'ordre de la séance et à la couleur de son bloc ; sa longueur suit les séries réalisées ;
 * un exercice non fait reste un fil pointillé ; chaque série réalisée ajoute un anneau. L'identifiant de la séance fixe
 * l'orientation : deux séances identiques sur le papier n'ont pas la même signature, et rien n'y est inventé.
 */
@Composable
internal fun SessionSignature2027(report: SessionReport, modifier: Modifier = Modifier) {
    val lines = report.lines.filter { it.status != LineStatus.RETIRED }
    if (lines.isEmpty()) return
    val doneSets = report.totals.setsDone
    val description = "Signature de la séance : ${lines.size} exercice${if (lines.size > 1) "s" else ""}, $doneSets série${if (doneSets > 1) "s" else ""} réalisée${if (doneSets > 1) "s" else ""}."
    Surface(shape = RoundedCornerShape(32.dp), color = Color(0xFF0C0810), contentColor = Color.White,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = description }.testTag("training-signature")) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("SIGNATURE DE LA SÉANCE", style = SportType.overline, color = Color.White.copy(alpha = .6f))
            SignatureArt(report, Modifier.fillMaxWidth())
            Text("Dessinée par ta séance : un rayon par exercice, une perle par série réalisée, un fil pour ce qui n'a pas été fait.",
                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .62f))
        }
    }
}

/**
 * L'œuvre seule, réutilisée par le bilan et par la Galerie (P10). [animate] faux : dessinée d'emblée (vignettes d'un mur,
 * mouvement réduit). Rien n'y est inventé : mêmes rayons, perles et fils que dans le bilan.
 */
@Composable
internal fun SignatureArt(report: SessionReport, modifier: Modifier = Modifier, animate: Boolean = true, rings: Boolean = true) {
    val lines = report.lines.filter { it.status != LineStatus.RETIRED }
    if (lines.isEmpty()) return
    val motion = rememberSportMotion() && animate
    val grow = remember(report.sessionId, motion) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(report.sessionId, motion) { if (motion) grow.animateTo(1f, tween(1600, 200, FastOutSlowInEasing)) }
    val colors = lines.map { blockColor(it.block) }
    val maxSets = lines.maxOf { it.sets.size }.coerceAtLeast(1)
    val doneSets = if (rings) report.totals.setsDone else 0
    val seed = (report.sessionId.hashCode() and 0x7fffffff) % 360
    val ember = universe(Universe.TRAINING).hero
    Canvas(modifier.aspectRatio(1f)) {
        val c = Offset(size.width / 2, size.height / 2)
        val rMax = size.minDimension * .46f
        val rMin = size.minDimension * .12f
        // Les traits suivent la taille : la vignette de la Galerie garde les proportions du bilan.
        val u = (size.minDimension / 800f).coerceIn(.3f, 1f)
        val t = grow.value
        // Halo central et anneaux des séries réalisées (un par série, du centre vers l'extérieur).
        drawCircle(Brush.radialGradient(listOf(ember[0].copy(alpha = .35f), Color.Transparent), c, rMax), rMax, c)
        val ringStep = (rMax - rMin) / (doneSets + 1).coerceAtLeast(2)
        for (k in 1..doneSets) {
            val rr = rMin + ringStep * k
            if (rr / rMax > t) break
            drawCircle(Color.White.copy(alpha = .05f + .05f * (k % 2)), rr, c, style = Stroke(1f * u))
        }
        lines.forEachIndexed { i, line ->
            val angle = Math.toRadians(seed + 360.0 * i / lines.size - 90.0)
            val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            val done = line.sets.size
            val len = if (done == 0) rMax else rMin + (rMax - rMin) * done / maxSets
            val start = c + dir * rMin
            val end = c + dir * (rMin + (len - rMin) * t)
            val color = colors[i]
            when {
                done == 0 -> drawLine(color.copy(alpha = .35f), start, c + dir * (rMin + (rMax - rMin) * t), 2f * u,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f * u, 8f * u)))
                else -> {
                    drawLine(color.copy(alpha = .25f), start, end, 18f * u, StrokeCap.Round)
                    drawLine(Brush.linearGradient(listOf(color.copy(alpha = .4f), color), start, end), start, end, 6f * u, StrokeCap.Round)
                    // Une perle par série réalisée le long du rayon, la dernière brille.
                    for (k in 1..done) {
                        val p = c + dir * (rMin + (len - rMin) * k / done * t)
                        drawCircle(color, (if (k == done) 7f else 4f) * u, p)
                        if (k == done) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .8f), Color.Transparent), p, 18f * u), 18f * u, p)
                    }
                }
            }
        }
        drawCircle(Color(0xFF0C0810), rMin * .8f, c)
        drawCircle(Brush.sweepGradient(ember + ember.first(), c), rMin * .8f, c, style = Stroke(3f * u))
    }
}

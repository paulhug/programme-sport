package demo2027

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import com.programmesport.adaptive.Fit3D
import com.programmesport.adaptive.Scene3DPainter
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath

/**
 * Peintre de BANC (outil de test, jamais en production) : rejoue les opérations neutres d'une scène 3D
 * avec Compose desktop pour les captures. En production, c'est `NativeDrawOps` (Canvas Android).
 */
internal val DeskScenePainter = Scene3DPainter { scope, scene ->
    val fit = Fit3D.of(scene, scope.size.width, scope.size.height)
    fun color(a: Argb, alpha: Float = 1f) = Color(a.value.toInt()).copy(alpha = alpha)
    fun path(v: VectorPath) = Path().apply { v.commands.forEach { c -> when (c) {
        is PathCommand.MoveTo -> moveTo(c.x, c.y); is PathCommand.LineTo -> lineTo(c.x, c.y)
        is PathCommand.CubicTo -> cubicTo(c.x1, c.y1, c.x2, c.y2, c.x, c.y); PathCommand.Close -> close() } } }
    fun brush(f: Fill): Brush = when (f) {
        is Fill.Solid -> Brush.linearGradient(listOf(color(f.color), color(f.color)))
        is Fill.Radial -> Brush.radialGradient(*f.stops.map { it.first to color(it.second) }.toTypedArray(), center = Offset(f.cx, f.cy), radius = f.radius)
        is Fill.Linear -> Brush.linearGradient(*f.stops.mapIndexed { i, s -> s.first to color(s.second, f.stopAlphas.getOrElse(i) { 1f }) }.toTypedArray(),
            start = Offset(f.x0, f.y0), end = Offset(f.x1, f.y1))
    }
    with(scope) {
        translate(fit.tx, fit.ty) { scale(fit.scale, fit.scale, pivot = Offset.Zero) {
            scene.ops.forEach { op -> when (op) {
                is DrawOp.FillPath -> if (op.fill is Fill.Solid) drawPath(path(op.path), color((op.fill as Fill.Solid).color), alpha = op.alpha)
                    else drawPath(path(op.path), brush(op.fill), alpha = op.alpha)
                is DrawOp.StrokePath -> drawPath(path(op.path), color(op.color), alpha = op.alpha, style = Stroke(op.width, cap = StrokeCap.Round, join = StrokeJoin.Round,
                    pathEffect = op.dash?.let { PathEffect.dashPathEffect(it.toFloatArray()) }))
                is DrawOp.Glow -> drawPath(path(op.path), color(op.color), alpha = op.alpha * 0.35f, style = Stroke(op.radius, cap = StrokeCap.Round))
                is DrawOp.GroundShadow -> drawOval(color(op.color), Offset(op.cx - op.rx, op.cy - op.ry), androidx.compose.ui.geometry.Size(op.rx * 2, op.ry * 2), alpha = op.alpha)
            } }
        } }
    }
}

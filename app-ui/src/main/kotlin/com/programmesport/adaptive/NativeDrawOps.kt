package com.programmesport.adaptive

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath

/**
 * Rejoue sur un Canvas Android natif les opérations de dessin neutres des modules 2027 (atlas,
 * visuels d'exercice). Chemins et pinceaux sont compilés **une fois** ([compile], hors fil
 * principal) ; une image ne fait ensuite que les rejouer. Même contrat que la sonde de Work
 * (`tools/platform-2027`), ici en code de production.
 */
internal class NativeDrawOps private constructor(private val replay: List<(Canvas) -> Unit>, val viewBox: Bounds) {

    /** Dessine l'ensemble mis à l'échelle dans [width] × [height] (centré, proportions gardées). */
    fun draw(canvas: Canvas, width: Float, height: Float, zoom: Float = 1f, panX: Float = 0f, panY: Float = 0f) {
        val viewport = AndroidSceneViewport.create(viewBox.left, viewBox.top, viewBox.right, viewBox.bottom,
            width, height, zoom, panX, panY) ?: return
        draw(canvas, viewport)
    }

    /** Dessine avec une transformation donnée : celle que le toucher inverse (explorateur, cadre stable). */
    fun draw(canvas: Canvas, viewport: AndroidSceneViewport, overlay: ((Canvas) -> Unit)? = null) {
        val saved = canvas.save()
        try {
            canvas.translate(viewport.tx, viewport.ty)
            canvas.scale(viewport.scale, viewport.scale)
            replay.forEach { it(canvas) }
            overlay?.invoke(canvas)
        } finally { canvas.restoreToCount(saved) }
    }

    companion object {
        /** Plusieurs couches côte à côte (vue de face et de dos), décalées en unités de dessin. */
        fun compile(layers: List<List<DrawOp>>, offsets: List<Pair<Float, Float>>, viewBox: Bounds): NativeDrawOps {
            requireNativeScene(layers, offsets, viewBox)
            // Atlas fills, edges and fibres share immutable geometry. Compile each exact source
            // once for this picture; Android paths are only read while replaying the picture.
            val paths = java.util.IdentityHashMap<VectorPath, Path>()
            fun pathFor(source: VectorPath): Path = paths.getOrPut(source) { path(source) }
            val replay: List<(Canvas) -> Unit> = layers.zip(offsets).map { (ops, offset) ->
                val compiled = ops.map { op(it, ::pathFor) }
                val layer: (Canvas) -> Unit = { c -> val saved = c.save(); try { c.translate(offset.first, offset.second); compiled.forEach { it(c) } } finally { c.restoreToCount(saved) } }
                layer
            }
            return NativeDrawOps(replay, viewBox)
        }

        private fun path(source: VectorPath) = Path().apply {
            source.commands.forEach { command ->
                when (command) {
                    is PathCommand.MoveTo -> moveTo(command.x, command.y)
                    is PathCommand.LineTo -> lineTo(command.x, command.y)
                    is PathCommand.CubicTo -> cubicTo(command.x1, command.y1, command.x2, command.y2, command.x, command.y)
                    PathCommand.Close -> close()
                }
            }
        }

        private fun argb(value: Long, alpha: Float = 1f): Int {
            val a = (((value shr 24) and 0xFF) * alpha).toInt().coerceIn(0, 255)
            return (a shl 24) or (value and 0xFFFFFF).toInt()
        }

        private fun paint(fill: Fill, alpha: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            when (fill) {
                is Fill.Solid -> color = argb(fill.color.value, alpha)
                is Fill.Radial -> shader = RadialGradient(fill.cx, fill.cy, fill.radius.coerceAtLeast(0.01f),
                    fill.stops.map { argb(it.second.value, alpha) }.toIntArray(), fill.stops.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
                is Fill.Linear -> shader = LinearGradient(fill.x0, fill.y0, fill.x1, fill.y1,
                    fill.stops.mapIndexed { i, s -> argb(s.second.value, alpha * (fill.stopAlphas.getOrNull(i) ?: 1f)) }.toIntArray(),
                    fill.stops.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
            }
        }

        private fun op(op: DrawOp, pathFor: (VectorPath) -> Path): (Canvas) -> Unit = when (op) {
            is DrawOp.FillPath -> {
                val p = pathFor(op.path); val brush = paint(op.fill, op.alpha); val clip = op.clip?.let(pathFor)
                val replay: (Canvas) -> Unit = { c -> if (clip != null) { c.save(); c.clipPath(clip); c.drawPath(p, brush); c.restore() } else c.drawPath(p, brush) }
                replay
            }
            is DrawOp.StrokePath -> {
                val p = pathFor(op.path); val clip = op.clip?.let(pathFor)
                val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = argb(op.color.value, op.alpha); style = Paint.Style.STROKE; strokeWidth = op.width
                    strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                    op.dash?.let { pathEffect = DashPathEffect(it.toFloatArray(), 0f) }
                }
                val replay: (Canvas) -> Unit = { c -> if (clip != null) { c.save(); c.clipPath(clip); c.drawPath(p, brush); c.restore() } else c.drawPath(p, brush) }
                replay
            }
            is DrawOp.Glow -> {
                val p = pathFor(op.path)
                val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb(op.color.value, op.alpha); maskFilter = BlurMaskFilter(op.radius.coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL) }
                val replay: (Canvas) -> Unit = { c -> c.drawPath(p, brush) }
                replay
            }
            is DrawOp.GroundShadow -> {
                val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb(op.color.value, op.alpha); maskFilter = BlurMaskFilter(op.ry.coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL) }
                val replay: (Canvas) -> Unit = { c -> c.drawOval(op.cx - op.rx, op.cy - op.ry, op.cx + op.rx, op.cy + op.ry, brush) }
                replay
            }
        }
    }
}

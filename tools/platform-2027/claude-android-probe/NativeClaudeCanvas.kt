package com.programmesport.adaptive

import android.graphics.*
import com.programmesport.anatomy.*

/** Test-only compiled DrawOps. No renderer changes, native CPU Skia, no GPU claim. */
internal object NativeClaudeCanvas {
    private fun path(source:VectorPath)=Path().apply { source.commands.forEach { command -> when(command) {
        is PathCommand.MoveTo -> moveTo(command.x,command.y)
        is PathCommand.LineTo -> lineTo(command.x,command.y)
        is PathCommand.CubicTo -> cubicTo(command.x1,command.y1,command.x2,command.y2,command.x,command.y)
        PathCommand.Close -> close()
    } } }
    private fun fill(source:Fill):Paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { when(source) {
        is Fill.Solid -> color=source.color.value.toInt()
        is Fill.Radial -> shader=RadialGradient(source.cx,source.cy,source.radius,
            source.stops.map { it.second.value.toInt() }.toIntArray(),source.stops.map { it.first }.toFloatArray(),Shader.TileMode.CLAMP)
        is Fill.Linear -> shader=LinearGradient(source.x0,source.y0,source.x1,source.y1,
            source.stops.mapIndexed { i, entry ->
                val color=entry.second.value.toInt()
                val alpha=(Color.alpha(color)*(source.stopAlphas.getOrNull(i) ?: 1f)).toInt().coerceIn(0,255)
                Color.argb(alpha,Color.red(color),Color.green(color),Color.blue(color))
            }.toIntArray(),source.stops.map { it.first }.toFloatArray(),Shader.TileMode.CLAMP)
    } }
    fun compile(op:DrawOp):(Canvas)->Unit = when(op) {
        is DrawOp.FillPath -> { val p=path(op.path);val brush=fill(op.fill).apply { alpha=(alpha*op.alpha).toInt().coerceIn(0,255) };val clip=op.clip?.let(::path)
            val replay: (Canvas)->Unit = { canvas -> canvas.save();if(clip!=null)canvas.clipPath(clip);canvas.drawPath(p,brush);canvas.restore();Unit }; replay }
        is DrawOp.StrokePath -> { val p=path(op.path);val clip=op.clip?.let(::path)
            val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=op.color.value.toInt();alpha=(Color.alpha(color)*op.alpha).toInt();style=Paint.Style.STROKE;strokeWidth=op.width
                op.dash?.let { pathEffect=DashPathEffect(it.toFloatArray(),0f) } }
            val replay: (Canvas)->Unit = { canvas -> canvas.save();if(clip!=null)canvas.clipPath(clip);canvas.drawPath(p,brush);canvas.restore();Unit }; replay }
        is DrawOp.Glow -> { val p=path(op.path);val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=op.color.value.toInt();alpha=(Color.alpha(color)*op.alpha).toInt();maskFilter=BlurMaskFilter(op.radius,BlurMaskFilter.Blur.NORMAL)}
            val replay: (Canvas)->Unit = { canvas -> canvas.drawPath(p,brush);Unit }; replay }
        is DrawOp.GroundShadow -> {val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=op.color.value.toInt();alpha=(Color.alpha(color)*op.alpha).toInt();maskFilter=BlurMaskFilter(op.ry,BlurMaskFilter.Blur.NORMAL)}
            val replay: (Canvas)->Unit = { canvas -> canvas.drawOval(op.cx-op.rx,op.cy-op.ry,op.cx+op.rx,op.cy+op.ry,brush);Unit }; replay }
    }
}

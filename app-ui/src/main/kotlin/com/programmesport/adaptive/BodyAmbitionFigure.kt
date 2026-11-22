package com.programmesport.adaptive

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import com.programmesport.anatomy.*
import com.programmesport.experience.body.BodyAmbitionMark

/** Broad region silhouettes from the existing atlas + taxonomy. Never a capacity → muscle transfer. */
internal class BodyAmbitionFigure private constructor(
    private val base: NativeDrawOps,
    private val regions: List<Pair<Path, BodyAmbitionMark>>,
    val missingRegions: Set<String>,
) {
    fun draw(canvas: Canvas, width: Float, height: Float) {
        base.draw(canvas, width, height)
        val box = base.viewBox
        val viewport = AndroidSceneViewport.create(box.left, box.top, box.right, box.bottom, width, height, 1f, 0f, 0f) ?: return
        val saved = canvas.save()
        try {
            canvas.translate(viewport.tx, viewport.ty)
            canvas.scale(viewport.scale, viewport.scale)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9B865.toInt(); strokeWidth = 2f }
            regions.forEach { (path, mark) ->
                paint.pathEffect = null
                paint.style = Paint.Style.FILL
                paint.alpha = if (mark == BodyAmbitionMark.DEMONSTRATED) 150 else 30
                canvas.drawPath(path, paint)
                if (mark == BodyAmbitionMark.ESTIMATED) {
                    val clip = canvas.save()
                    try {
                        canvas.clipPath(path)
                        paint.alpha = 190; paint.strokeWidth = 1.5f
                        var x = -box.height
                        while (x < box.width) { canvas.drawLine(x, box.bottom, x + box.height, box.top, paint); x += 8f }
                    } finally { canvas.restoreToCount(clip) }
                }
                paint.style = Paint.Style.STROKE; paint.alpha = 235; paint.strokeWidth = 2f
                paint.pathEffect = if (mark == BodyAmbitionMark.UNKNOWN) DashPathEffect(floatArrayOf(2f, 5f), 0f) else null
                canvas.drawPath(path, paint)
            }
        } finally { canvas.restoreToCount(saved) }
    }

    companion object {
        fun compile(marks: Map<String, BodyAmbitionMark>): BodyAmbitionFigure {
            val taxonomy = AnatomyV2.default.taxonomy
            val atlas = TodayAnatomy.shared.renderer.atlas
            val paths = mutableMapOf<String, Path>()
            listOf(BodyView.ANTERIOR, BodyView.POSTERIOR).forEachIndexed { index, view ->
                atlas[view].shapes.forEach { shape ->
                    val region = taxonomy.broadRegionOf(shape.site.structure).value
                    if (region in marks) {
                        val path = nativePath(shape.hit).apply { offset(index * 420f, 0f) }
                        val union = paths.getOrPut(region) { Path() }
                        check(union.op(path, Path.Op.UNION)) { "Region geometry unavailable" }
                    }
                }
            }
            return BodyAmbitionFigure(compileHolo(emptyList()), paths.map { it.value to marks.getValue(it.key) }, marks.keys - paths.keys)
        }

        private fun nativePath(source: VectorPath) = Path().apply {
            source.commands.forEach { command -> when (command) {
                is PathCommand.MoveTo -> moveTo(command.x, command.y)
                is PathCommand.LineTo -> lineTo(command.x, command.y)
                is PathCommand.CubicTo -> cubicTo(command.x1, command.y1, command.x2, command.y2, command.x, command.y)
                PathCommand.Close -> close()
            } }
        }
    }
}

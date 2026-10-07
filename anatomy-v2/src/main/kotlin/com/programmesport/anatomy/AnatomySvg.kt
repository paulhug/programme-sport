package com.programmesport.anatomy

import java.util.Locale

/**
 * Export SVG d'une figure et de ses surbrillances : aperçus, documentation, outillage, et média
 * « carte musculaire » de repli pour EXERCISE-MEDIA-V2. Les couleurs sont une PROPOSITION
 * remplaçable par les jetons du design system de Work.
 */
object AnatomySvg {
    data class Palette(
        val background: String?,
        val body: String,
        val muscle: String,
        val region: String,
        val separator: String,
        val detail: String,
        val roles: Map<HighlightRole, String>,
    )

    val DARK = Palette(
        background = "#0d1120", body = "#2d3550", muscle = "#46507a", region = "#343c5a", separator = "#0d1120", detail = "#8e9bc4",
        roles = mapOf(
            HighlightRole.SELECTED to "#7ee0c3", HighlightRole.SYMPTOM_ACTIVE to "#ff6f7d", HighlightRole.PRIMARY to "#ff8a5c",
            HighlightRole.SECONDARY to "#ffc46b", HighlightRole.STABILIZER to "#8fb4ff", HighlightRole.JOINT to "#c9a7ff",
            HighlightRole.SYMPTOM_HISTORY to "#ffb3bb", HighlightRole.LOAD to "#ffd28a",
        ),
    )

    val LIGHT = Palette(
        background = "#f6f4fc", body = "#dde1ee", muscle = "#eef0f8", region = "#e3e7f3", separator = "#ffffff", detail = "#9aa3c2",
        roles = mapOf(
            HighlightRole.SELECTED to "#22a786", HighlightRole.SYMPTOM_ACTIVE to "#e5485a", HighlightRole.PRIMARY to "#f2643a",
            HighlightRole.SECONDARY to "#f5a83c", HighlightRole.STABILIZER to "#5f84d9", HighlightRole.JOINT to "#9b6fe0",
            HighlightRole.SYMPTOM_HISTORY to "#f29aa4", HighlightRole.LOAD to "#e9b45a",
        ),
    )

    fun pathData(path: VectorPath): String {
        val sb = StringBuilder()
        path.replay(object : PathSink {
            override fun moveTo(x: Float, y: Float) { sb.append('M').append(f(x)).append(' ').append(f(y)) }
            override fun lineTo(x: Float, y: Float) { sb.append('L').append(f(x)).append(' ').append(f(y)) }
            override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) {
                sb.append('C').append(f(x1)).append(' ').append(f(y1)).append(' ').append(f(x2)).append(' ').append(f(y2))
                    .append(' ').append(f(x)).append(' ').append(f(y))
            }
            override fun close() { sb.append('Z') }
        })
        return sb.toString()
    }

    /**
     * @param title libellé accessible (`<title>` + `aria-label`), par exemple « Squat arrière : muscles sollicités ».
     */
    fun render(figure: BodyFigure, paints: List<ShapePaint>, palette: Palette, title: String, widthPx: Int = 400): String {
        val box = figure.viewBox
        val heightPx = (widthPx * box.height / box.width).toInt()
        val byShape = paints.associateBy { it.shapeId }
        val sb = StringBuilder()
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="${f(box.left)} ${f(box.top)} ${f(box.width)} ${f(box.height)}" width="$widthPx" height="$heightPx" role="img" aria-label="${xml(title)}">""")
        sb.append("<title>").append(xml(title)).append("</title>")
        palette.background?.let { sb.append("""<rect x="${f(box.left)}" y="${f(box.top)}" width="${f(box.width)}" height="${f(box.height)}" fill="$it"/>""") }
        sb.append("""<path d="${pathData(figure.silhouette)}" fill="${palette.body}" fill-rule="${figure.silhouetteFillRule}"/>""")
        figure.shapes.forEach { shape ->
            val paint = byShape[shape.id]
            val base = if (shape.site.structure.kind == StructureKind.REGION) palette.region else palette.muscle
            val fill = paint?.let { palette.roles.getValue(it.role) } ?: base
            val opacity = paint?.let { 0.35f + 0.65f * it.intensity } ?: 1f
            sb.append("""<path d="${pathData(shape.path)}" fill="$fill" fill-opacity="${f(opacity)}" stroke="${palette.separator}" stroke-width="1.1" stroke-linejoin="round"/>""")
            if (paint?.via != null) sb.append("""<path d="${pathData(shape.path)}" fill="none" stroke="${palette.separator}" stroke-width="0.6" stroke-dasharray="2 3"/>""")
        }
        figure.details.forEach { sb.append("""<path d="${pathData(it)}" fill="none" stroke="${palette.detail}" stroke-opacity="0.45" stroke-width="0.9" stroke-linecap="round"/>""") }
        sb.append("</svg>")
        return sb.toString()
    }

    private fun f(v: Float) = String.format(Locale.ROOT, "%.1f", v).removeSuffix(".0")
    private fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}

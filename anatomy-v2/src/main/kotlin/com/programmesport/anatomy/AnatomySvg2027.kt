package com.programmesport.anatomy

import java.util.Locale

/**
 * Écrit une [AnatomyScene] en SVG autonome (aperçus, documentation, tests visuels, média de repli).
 * Une opération = un élément ; aucun script, lien externe ni contenu embarqué.
 */
object AnatomySvg2027 {
    fun write(scene: AnatomyScene, widthPx: Int = 400, title: String = scene.contentDescriptionFr, withBackground: Boolean = true): String =
        group(listOf(scene), listOf(0f to 0f), widthPx, (widthPx * scene.viewBox.height / scene.viewBox.width).toInt(), title, withBackground)

    /** Plusieurs scènes côte à côte (planches de comparaison) ; positions en unités de l'atlas. */
    fun group(scenes: List<AnatomyScene>, offsets: List<Pair<Float, Float>>, widthPx: Int, heightPx: Int, title: String, withBackground: Boolean = true): String {
        require(scenes.size == offsets.size && scenes.isNotEmpty())
        val defs = StringBuilder()
        val body = StringBuilder()
        var n = 0
        val vbW = offsets.maxOf { it.first } + scenes.first().viewBox.width
        val vbH = offsets.maxOf { it.second } + scenes.first().viewBox.height
        if (withBackground) body.append("""<rect x="-2000" y="-2000" width="6000" height="6000" fill="${scenes.first().background.hex}"/>""")
        scenes.zip(offsets).forEach { (scene, off) ->
            body.append("""<g transform="translate(${f(off.first)} ${f(off.second)})">""")
            scene.ops.forEach { op ->
                n++
                when (op) {
                    is DrawOp.GroundShadow -> {
                        defs.append("""<filter id="b$n" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="6"/></filter>""")
                        body.append("""<ellipse cx="${f(op.cx)}" cy="${f(op.cy)}" rx="${f(op.rx)}" ry="${f(op.ry)}" fill="${op.color.hex}" opacity="${f(op.alpha)}" filter="url(#b$n)"/>""")
                    }
                    is DrawOp.Glow -> {
                        defs.append("""<filter id="b$n" x="-40%" y="-40%" width="180%" height="180%"><feGaussianBlur stdDeviation="${f(op.radius / 2)}"/></filter>""")
                        body.append("""<path d="${AnatomySvg.pathData(op.path)}" fill="${op.color.hex}" opacity="${f(op.alpha)}" filter="url(#b$n)"/>""")
                    }
                    is DrawOp.FillPath -> {
                        val fill = paint(op.fill, "g$n", defs)
                        val clip = op.clip?.let { c -> defs.append("""<clipPath id="c$n"><path d="${AnatomySvg.pathData(c)}"/></clipPath>"""); """ clip-path="url(#c$n)"""" } ?: ""
                        val a = if (op.alpha < 1f) """ opacity="${f(op.alpha)}"""" else ""
                        body.append("""<path d="${AnatomySvg.pathData(op.path)}" fill="$fill"$a$clip/>""")
                    }
                    is DrawOp.StrokePath -> {
                        val clip = op.clip?.let { c -> defs.append("""<clipPath id="c$n"><path d="${AnatomySvg.pathData(c)}"/></clipPath>"""); """ clip-path="url(#c$n)"""" } ?: ""
                        val dash = op.dash?.let { """ stroke-dasharray="${it.joinToString(" ") { v -> f(v) }}"""" } ?: ""
                        body.append("""<path d="${AnatomySvg.pathData(op.path)}" fill="none" stroke="${op.color.hex}" stroke-opacity="${f(op.alpha)}" stroke-width="${f(op.width)}" stroke-linecap="round" stroke-linejoin="round"$dash$clip/>""")
                    }
                }
            }
            body.append("</g>")
        }
        val esc = title.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
        return """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${f(vbW)} ${f(vbH)}" width="$widthPx" height="$heightPx" role="img" aria-label="$esc"><title>$esc</title><defs>$defs</defs>$body</svg>"""
    }

    private fun paint(fill: Fill, id: String, defs: StringBuilder): String = when (fill) {
        is Fill.Solid -> fill.color.hex
        is Fill.Radial -> {
            defs.append("""<radialGradient id="$id" gradientUnits="userSpaceOnUse" cx="${f(fill.cx)}" cy="${f(fill.cy)}" r="${f(fill.radius)}">""")
            fill.stops.forEach { (o, c) -> defs.append("""<stop offset="${f(o)}" stop-color="${c.hex}"/>""") }
            defs.append("</radialGradient>")
            "url(#$id)"
        }
        is Fill.Linear -> {
            defs.append("""<linearGradient id="$id" gradientUnits="userSpaceOnUse" x1="${f(fill.x0)}" y1="${f(fill.y0)}" x2="${f(fill.x1)}" y2="${f(fill.y1)}">""")
            fill.stops.forEachIndexed { i, (o, c) -> defs.append("""<stop offset="${f(o)}" stop-color="${c.hex}" stop-opacity="${f(fill.stopAlphas[i])}"/>""") }
            defs.append("</linearGradient>")
            "url(#$id)"
        }
    }

    private fun f(v: Float): String {
        val s = String.format(Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.')
        return if (s == "-0") "0" else s
    }
}

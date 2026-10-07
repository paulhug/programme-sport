package com.programmesport.media.figure

import com.programmesport.anatomy.AnatomySvg
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.ExerciseAnatomy
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.Point
import java.util.Locale
import kotlin.math.hypot

/**
 * Illustration d'exercice en SVG : posture de départ en transparence, posture d'arrivée pleine,
 * flèche de trajectoire du point suivi, muscles en surbrillance. Sert d'aperçu, de documentation
 * et de média généré `media-v2/posed-figure`. Les couleurs reprennent les rôles du schéma de couleurs
 * V2 de Work (tertiaire = principal, primaire = secondaire, secondaire = stabilisateur) ; Work peut
 * les remplacer par ses jetons sans toucher à la géométrie.
 */
object FigureSvg {
    data class Palette(val background: String?, val near: String, val far: String, val outline: String, val ghost: String, val floor: String, val arrow: String, val roles: Map<HighlightRole, String>)

    val DARK = Palette(
        background = "#0A0D16", near = "#4A5277", far = "#2A3048", outline = "#0A0D16", ghost = "#B7BED0", floor = "#30364B", arrow = "#84DCCA",
        roles = mapOf(HighlightRole.PRIMARY to "#FFBB9E", HighlightRole.SECONDARY to "#C3B2FF", HighlightRole.STABILIZER to "#84DCCA"),
    )
    val LIGHT = Palette(
        background = "#F7F7FC", near = "#DCDDEA", far = "#C5C7D8", outline = "#F7F7FC", ghost = "#646577", floor = "#DADAE7", arrow = "#276B5F",
        roles = mapOf(HighlightRole.PRIMARY to "#E07A52", HighlightRole.SECONDARY to "#6750B7", HighlightRole.STABILIZER to "#2E8C7B"),
    )

    fun render(
        anatomy: AnatomyV2,
        start: Pose2D,
        end: Pose2D,
        exercise: ExerciseAnatomy?,
        palette: Palette,
        title: String,
        widthPx: Int = 480,
        floorY: Float? = 0.885f,
    ): String {
        val a = PosedFigure.build(start)
        val b = PosedFigure.build(end)
        val paints = PosedFigure.paint(b, anatomy, exercise)
        val u = PosedFigure.UNIT
        val sb = StringBuilder()
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${f(u)} ${f(u)}" width="$widthPx" height="$widthPx" role="img" aria-label="${xml(title)}"><title>${xml(title)}</title>""")
        sb.append("<defs><linearGradient id=\"lit\" x1=\"0\" y1=\"0\" x2=\"0.6\" y2=\"1\"><stop offset=\"0\" stop-color=\"#ffffff\" stop-opacity=\"0.10\"/><stop offset=\"1\" stop-color=\"#000000\" stop-opacity=\"0.12\"/></linearGradient></defs>")
        palette.background?.let { sb.append("""<rect width="${f(u)}" height="${f(u)}" fill="$it"/>""") }
        floorY?.let { y -> sb.append("""<ellipse cx="${f(u / 2)}" cy="${f(y * u + 4)}" rx="${f(u * 0.42f)}" ry="10" fill="${palette.floor}" opacity="0.8"/>""") }
        // Départ : silhouette en transparence, sans surbrillance.
        a.parts.forEach { sb.append("""<path d="${AnatomySvg.pathData(it.path)}" fill="${palette.ghost}" fill-opacity="0.13"/>""") }
        b.parts.forEachIndexed { i, part ->
            val base = if (part.side == FigureSide.FAR) palette.far else palette.near
            val paint = paints[i]
            val fill = paint?.let { palette.roles[it.role] } ?: base
            val opacity = paint?.let { 0.45f + 0.55f * it.intensity } ?: 1f
            sb.append("""<path d="${AnatomySvg.pathData(part.path)}" fill="$base"/>""")
            if (paint != null) sb.append("""<path d="${AnatomySvg.pathData(part.path)}" fill="$fill" fill-opacity="${f(opacity)}"/>""")
            sb.append("""<path d="${AnatomySvg.pathData(part.path)}" fill="url(#lit)" stroke="${palette.outline}" stroke-opacity="0.55" stroke-width="2.2" stroke-linejoin="round"/>""")
        }
        val from = PosedFigure.trackedPoint(exercise?.pattern, start).let { Point(it.x * u, it.y * u) }
        val to = PosedFigure.trackedPoint(exercise?.pattern, end).let { Point(it.x * u, it.y * u) }
        arrow(from, to, b.torsoLength)?.let { sb.append(it.replace("ARROW", palette.arrow)) }
        sb.append("</svg>")
        return sb.toString()
    }

    /** Flèche courbe du départ à l'arrivée ; rien si le point ne bouge presque pas. */
    private fun arrow(from: Point, to: Point, torso: Float): String? {
        val dx = to.x - from.x; val dy = to.y - from.y
        val len = hypot(dx, dy)
        if (len < torso * 0.12f) return null
        val offset = (from.x - 500f).let { if (it > 0) -1f else 1f } * len * 0.18f
        val c = Point((from.x + to.x) / 2 + -dy / len * offset, (from.y + to.y) / 2 + dx / len * offset)
        val tx = to.x - c.x; val ty = to.y - c.y; val tl = hypot(tx, ty).coerceAtLeast(1e-3f)
        val ux = tx / tl; val uy = ty / tl
        val head = 22f
        val p1 = Point(to.x - ux * head - uy * head * 0.55f, to.y - uy * head + ux * head * 0.55f)
        val p2 = Point(to.x - ux * head + uy * head * 0.55f, to.y - uy * head - ux * head * 0.55f)
        return """<path d="M${f(from.x)} ${f(from.y)} Q${f(c.x)} ${f(c.y)} ${f(to.x)} ${f(to.y)}" fill="none" stroke="ARROW" stroke-width="5" stroke-linecap="round" stroke-dasharray="1 12"/>""" +
            """<path d="M${f(p1.x)} ${f(p1.y)} L${f(to.x)} ${f(to.y)} L${f(p2.x)} ${f(p2.y)}" fill="none" stroke="ARROW" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>"""
    }

    private fun f(v: Float) = String.format(Locale.ROOT, "%.1f", v).removeSuffix(".0")
    private fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}

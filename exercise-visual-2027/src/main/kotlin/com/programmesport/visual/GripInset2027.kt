package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.Point
import com.programmesport.anatomy.VectorPath

/**
 * Loupe de prise (atelier L-CL-24). De profil, le poing ne mesure que ≈ 14 px sur la fiche : pronation et supination y
 * sont indiscernables (relecture du curl en pronation, refusé). La loupe agrandit la main proche autour de la barre, dans
 * la même orientation que la figure, et la relie à la main par un trait :
 * - pronation : vue côté auriculaire, dos de la main et jointures du côté où la paume ne regarde pas ;
 * - supination : vue côté pouce, le pouce referme la prise par-dessus les doigts.
 * Elle n'est dessinée que si la spec déclare sa prise ([AuthoredSpec.grip]) : aucune image admise n'en change.
 */
object GripInset2027 {
    const val R = 96f
    private const val ZOOM = 2.7f
    private const val MARK_R = 22f
    private const val DIST = 175f
    /** Point de la main (repère local) au centre de la loupe : la main entière y tient, avant-bras compris. */
    private val VIEW = Vec(-9f, -5f)

    // Main vue de chant : centre de la barre à l'origine, x vers les doigts, y vers la paume (unités du gréement).
    // Dos de la main plat, jointure arrondie, doigts qui enroulent la barre par l'avant puis par-dessous, bout des doigts
    // rentré contre le talon de la main ; la paume ferme la prise au-dessus de la barre ; l'avant-bras sort de la loupe.
    private val HAND = listOf(
        Vec(-66f, -27f), Vec(-38f, -26f), Vec(-14f, -26.5f), Vec(2f, -25.5f), Vec(9.5f, -22.5f), Vec(14f, -16.5f),
        Vec(15.5f, -8f), Vec(15.5f, 1f), Vec(14f, 7.5f), Vec(9.5f, 12.5f), Vec(2f, 15.5f), Vec(-5f, 15f),
        Vec(-10.5f, 11.5f), Vec(-12.5f, 6f), Vec(-12.5f, 0f), Vec(-16f, -5f), Vec(-25f, -6.5f), Vec(-38f, -6f), Vec(-66f, -5f),
    )
    private val HAND_DETAILS = listOf(
        listOf(Vec(9.5f, -22f), Vec(7f, -17.5f), Vec(5.5f, -13f)), // pli de la jointure
        listOf(Vec(11.5f, -19f), Vec(13f, -9f), Vec(12.5f, 2f), Vec(8f, 9.5f)), // doigt voisin, derrière
        listOf(Vec(14f, 7f), Vec(8.5f, 5.5f)), // pli de la deuxième phalange
        listOf(Vec(-5f, 15f), Vec(-4.5f, 9.5f)), // pli de la dernière phalange
        listOf(Vec(-12.5f, 1f), Vec(-11.5f, -5f), Vec(-7f, -9.5f)), // bout des doigts contre la paume
        listOf(Vec(-38f, -6.5f), Vec(-37f, -13f)), // pli du poignet
    )
    // Pouce (supination, vu de son côté) : part de l'éminence thénar près du poignet, contourne la barre côté poignet
    // puis passe dessous, par-dessus les doigts repliés ; son ongle est au bout.
    private val THUMB = listOf(
        Vec(-38f, -6.5f), Vec(-31f, 1.5f), Vec(-22f, 8.5f), Vec(-13f, 14f), Vec(-3f, 18.5f), Vec(6f, 18.5f), Vec(11f, 15f),
        Vec(9f, 11.5f), Vec(1f, 11.5f), Vec(-7f, 8.5f), Vec(-12f, 3f), Vec(-14.5f, -4f), Vec(-22f, -7.5f), Vec(-32f, -8.5f),
    )
    private val THUMB_DETAILS = listOf(listOf(Vec(-12f, 14f), Vec(-8.5f, 8.5f)))
    private val NAIL = listOf(Vec(1.5f, 16.5f), Vec(7f, 16.3f), Vec(9.3f, 14.5f), Vec(7.5f, 13f), Vec(2f, 13.5f))

    /** Le centre de la barre dans la main proche, et les axes de la main (vers les doigts, vers la paume) de [pose]. */
    private fun frame(pose: Pose): Triple<Vec, Vec, Vec> {
        val axis = Vec.dir(pose.hand.getValue(Near.NEAR))
        val down = axis.rot(deg(90f) * pose.facing * (if (pose.supinated) -1 else 1))
        return Triple(pose.wrist(Near.NEAR) + axis * ProfileBody.GRIP_BAR, axis, down)
    }

    /**
     * Le centre de la loupe : à [DIST] de la main, dans la direction où elle recouvre le moins le corps et le matériel
     * ([obstacles], contours remplis) et sort le moins du cadre [l]–[r], au-dessus de [t] ; jamais sous le sol.
     */
    fun place(pose: Pose, obstacles: List<List<Point>>, l: Float, t: Float, r: Float, floorY: Float): Vec {
        val hand = frame(pose).first
        val boxes = obstacles.filter { it.size >= 3 }.map { poly -> Triple(poly, Vec(poly.minOf { it.x }, poly.minOf { it.y }), Vec(poly.maxOf { it.x }, poly.maxOf { it.y })) }
        fun inside(p: Vec) = boxes.any { (poly, lo, hi) -> p.x in lo.x..hi.x && p.y in lo.y..hi.y && contains(poly, p) }
        val samples = (-3..3).flatMap { i -> (-3..3).map { j -> Vec(i / 3f, j / 3f) } }.filter { it.length <= 1f }
        // Vers le haut et l'avant d'abord, à égalité.
        val candidates = (0 until 16).map { k -> deg(-90f + 22.5f * k * pose.facing) }
        return candidates.map { a -> hand + Vec.dir(a) * DIST }
            .filter { it.y + R + 12f <= floorY }
            .minBy { c ->
                val covered = samples.count { inside(c + it * (R + 8f)) }
                val out = maxOf(0f, l - (c.x - R)) + maxOf(0f, (c.x + R) - r) + maxOf(0f, t - (c.y - R))
                covered * 10f + out * 0.15f
            }
    }

    fun draw(pose: Pose, center: Vec, grip: String, palette: AnatomyPalette2027, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val (hand, axis, down) = frame(pose)
        fun map(ps: List<Vec>) = ps.map { center + (axis * (it.x - VIEW.x) + down * (it.y - VIEW.y)) * ZOOM }
        val bar = map(listOf(Vec(0f, 0f))).first()
        val disc = Smooth.circle(center, R)
        // Repère sur la main et trait de rappel, sur un liseré de la couleur du fond : sur le disque de la barre, un trait
        // seul se lisait comme un rayon du disque (relecture de la loupe).
        val dir = (center - hand).let { it * (1f / it.length) }
        val mark = Smooth.circle(hand, MARK_R)
        val lead = VectorPath.of(listOf((hand + dir * MARK_R).let { PathCommand.MoveTo(it.x, it.y) }, (center - dir * R).let { PathCommand.LineTo(it.x, it.y) }))
        listOf(mark, lead).forEach { ops += DrawOp.StrokePath(it, palette.background, 5f, 0.9f) }
        listOf(mark, lead).forEach { ops += DrawOp.StrokePath(it, palette.edge, 1.8f, 0.9f) }
        ops += DrawOp.FillPath(disc, Fill.Solid(palette.background))
        // Main (et pouce en supination), puis le bout de la barre qui traverse le poing.
        val skin = palette.skin
        fun part(shape: List<Vec>, details: List<List<Vec>>) {
            val path = Smooth.closed(map(shape))
            val b = path.bounds
            ops += DrawOp.FillPath(path, Fill.Radial(b.center.x - 0.1f * b.width, b.top + 0.3f * b.height, maxOf(b.width, b.height) * 0.8f,
                listOf(0f to skin.light, 0.55f to skin.base, 1f to skin.shadow)), clip = disc)
            Smooth.lines(details.map(::map))?.let { ops += DrawOp.StrokePath(it, palette.edge, 2f, 0.72f, clip = path) }
            ops += DrawOp.StrokePath(path, palette.edge, 1.5f, 0.75f, clip = disc)
        }
        part(HAND, HAND_DETAILS)
        val barR = Equipment2027.BAR_R * ZOOM
        ops += DrawOp.FillPath(Smooth.circle(bar, barR), Fill.Radial(bar.x - 0.3f * barR, bar.y - 0.35f * barR, barR * 1.5f,
            listOf(0f to c.chrome.first, 0.5f to c.chrome.second, 1f to c.chrome.third)))
        ops += DrawOp.StrokePath(Smooth.circle(bar, barR), c.rim, 1.2f, 0.9f)
        if (grip == "supinated") {
            part(THUMB, THUMB_DETAILS)
            ops += DrawOp.FillPath(Smooth.closed(map(NAIL)), Fill.Solid(skin.light), 0.9f)
            ops += DrawOp.StrokePath(Smooth.closed(map(NAIL)), palette.edge, 1f, 0.55f)
        }
        ops += DrawOp.StrokePath(disc, palette.edge, 1.6f, 0.7f)
    }

    private fun contains(poly: List<Point>, p: Vec): Boolean {
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val a = poly[i]; val b = poly[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
            j = i
        }
        return inside
    }
}

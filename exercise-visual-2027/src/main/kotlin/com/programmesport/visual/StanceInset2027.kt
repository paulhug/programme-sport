package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.Point
import com.programmesport.anatomy.Tone
import com.programmesport.anatomy.VectorPath
import kotlinx.serialization.Serializable
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Appui du départ vu de dessus ([StanceInset2027]), en centimètres ; les pieds ne bougent pas pendant l'exercice. */
@Serializable
data class StanceSpec(
    /** Écart des pieds, du milieu de l'un au milieu de l'autre : largeur de hanches ≈ 30, d'épaules ≈ 45, sumo ≈ 70–90. */
    val feet: Float,
    /** Ouverture de chaque pointe vers l'extérieur, en degrés (0 : pieds parallèles). */
    val toesOut: Float = 0f,
    /**
     * Écart des mains sur la barre, du milieu de l'une au milieu de l'autre. Plus étroit que les pieds, les mains sont
     * entre les genoux : la jambe proche est alors dessinée devant le bras proche ([FrameSpec.armsInside]).
     */
    val hands: Float? = null,
) {
    val handsInside get() = hands != null && hands < feet
}

/**
 * Loupe d'appui (atelier L-CL-24). De profil, le pied lointain est caché derrière le pied proche : l'écart des pieds, les
 * pointes ouvertes et les mains entre les genoux du soulevé sumo ne se voient pas (relecture du lot 2 : « un soulevé
 * conventionnel sous le nom sumo »). La loupe montre le sol vu de dessus dans le sens de la figure (l'avant du côté où
 * elle regarde, le côté proche en bas, le côté lointain plus sombre comme sur la figure) : les deux pieds, la barre du
 * départ et les mains. Elle est reliée au sol sous les pieds par un trait et reste à la même place à chaque étape. Elle
 * n'est dessinée que si la spec déclare son appui ([AuthoredSpec.stance]) : aucune image admise n'en change.
 */
object StanceInset2027 {
    const val R = 120f
    private val DISTS = listOf(230f, 280f, 330f)
    /** Unités du gréement par centimètre (disque de 45 cm : 2 × [Equipment2027.PLATE_R]). */
    private const val CM = Equipment2027.PLATE_R / 22.5f
    /** Repère au sol : ellipse autour des pieds (demi-axes, unités du gréement). */
    private val MARK = Vec(84f, 13f)

    // Pied nu vu de dessus, en cm : x vers la pointe depuis le milieu du pied, y vers le bord externe. Talon rond, voûte
    // creusée côté interne, gros orteil côté interne.
    private val FOOT = listOf(
        Vec(-11f, 0f), Vec(-10.3f, 2.4f), Vec(-8.5f, 3.4f), Vec(-5f, 3.6f), Vec(0f, 3.9f), Vec(5f, 4.4f), Vec(9f, 4.6f),
        Vec(11.5f, 4f), Vec(13f, 2.8f), Vec(14.3f, 1f), Vec(15f, -1f), Vec(15f, -3f), Vec(14f, -4.6f), Vec(11.5f, -5.3f),
        Vec(8f, -5f), Vec(4f, -3.6f), Vec(0f, -2.4f), Vec(-4f, -2.6f), Vec(-8f, -3.2f), Vec(-10.3f, -2.4f),
    )
    /** Séparations des orteils. */
    private val TOES = listOf(
        listOf(Vec(12.3f, 3.4f), Vec(11.2f, 2.6f)), listOf(Vec(13.6f, 1.9f), Vec(12.3f, 1.3f)),
        listOf(Vec(14.6f, 0f), Vec(13.2f, -0.3f)), listOf(Vec(15f, -2f), Vec(13.4f, -2.1f)),
    )

    /** Centimètres → unités de la loupe : les deux pieds occupent ≈ 80 % du disque. */
    private fun scale(s: StanceSpec) = minOf(2.6f, 0.8f * R / (s.feet / 2f + 4f))

    /** Le sol sous les pieds : entre le milieu du pied proche et celui du pied lointain. */
    fun anchor(pose: Pose): Vec {
        val a = AuthoredWorld2027.midfoot(pose, Near.NEAR); val b = AuthoredWorld2027.midfoot(pose, Near.FAR)
        return Vec((a.x + b.x) / 2, FigureScene2027.FLOOR_Y)
    }

    /**
     * Le centre de la loupe, commun à toutes les images : au-dessus du sol, dans la direction où elle recouvre le moins
     * le corps, le matériel et la loupe de prise de chaque image ([obstacles]) et sort le moins du cadre [l]–[r].
     */
    fun place(pose: Pose, obstacles: List<List<Point>>, l: Float, t: Float, r: Float, floorY: Float): Vec =
        Insets2027.place(anchor(pose), pose.facing, DISTS, R, obstacles, l, t, r, floorY)

    /** La barre du départ en avant du milieu des pieds, en cm (null : pas de barre tenue). */
    fun barForward(pose: Pose, held: List<HeldPlacement>): Float? =
        held.firstOrNull { (it.kind == "barbell" || it.kind == "ez_bar") && !it.far }?.let { (it.center.x - anchor(pose).x) * pose.facing / CM }

    /** Ce que dit la loupe, lu par TalkBack. */
    fun describeFr(s: StanceSpec): String {
        val toes = if (s.toesOut >= 10f) ", pointes ouvertes vers l'extérieur" else ", pieds parallèles"
        val hands = s.hands?.let { if (s.handsInside) ", mains sur la barre entre les jambes" else ", mains à l'extérieur des jambes" } ?: ""
        return "Loupe d'appui vue de dessus : pieds écartés d'environ ${s.feet.toInt()} cm$toes$hands."
    }

    /** [barForward] : la barre du départ en avant du milieu des pieds, en cm (null : pas de barre). */
    fun draw(pose: Pose, center: Vec, spec: StanceSpec, barForward: Float?, palette: AnatomyPalette2027, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val k = scale(spec)
        val f = pose.facing
        // Repère du plan : x vers l'avant de la figure, y vers le côté proche (en bas).
        fun map(p: Vec) = Vec(center.x + p.x * k * f, center.y + p.y * k)
        val disc = Smooth.circle(center, R)
        // Repère au sol et trait de rappel, sur un liseré de la couleur du fond (comme la loupe de prise).
        val at = anchor(pose)
        val dir = (center - at).let { it * (1f / it.length) }
        val onMark = at + dir * (1f / sqrt((dir.x / MARK.x) * (dir.x / MARK.x) + (dir.y / MARK.y) * (dir.y / MARK.y)))
        val mark = Smooth.closed((0 until 24).map { i -> val a = 2 * Math.PI * i / 24; Vec(at.x + MARK.x * cos(a).toFloat(), at.y + MARK.y * sin(a).toFloat()) })
        val lead = VectorPath.of(listOf(PathCommand.MoveTo(onMark.x, onMark.y), (center - dir * R).let { PathCommand.LineTo(it.x, it.y) }))
        listOf(mark, lead).forEach { ops += DrawOp.StrokePath(it, palette.background, 5f, 0.9f) }
        listOf(mark, lead).forEach { ops += DrawOp.StrokePath(it, palette.edge, 1.8f, 0.9f) }
        ops += DrawOp.FillPath(disc, Fill.Solid(palette.background))
        fun skin(path: VectorPath, far: Boolean, details: List<List<Vec>> = emptyList()) {
            val t = if (far) palette.skin.mix(Tone(palette.deep, palette.deep, palette.deep), 0.28f) else palette.skin
            val b = path.bounds
            ops += DrawOp.FillPath(path, Fill.Radial(b.center.x - 0.1f * b.width, b.top + 0.3f * b.height, maxOf(b.width, b.height) * 0.8f,
                listOf(0f to t.light, 0.55f to t.base, 1f to t.shadow)), clip = disc)
            Smooth.lines(details)?.let { ops += DrawOp.StrokePath(it, palette.edge, 1.2f, 0.6f, clip = path) }
            ops += DrawOp.StrokePath(path, palette.edge, 1.4f, 0.75f, clip = disc)
        }
        // Pieds : pointes ouvertes vers l'extérieur de [StanceSpec.toesOut] ; le lointain d'abord (en haut, plus sombre).
        listOf(-1f, 1f).forEach { side ->
            val a = Math.toRadians((spec.toesOut * side).toDouble())
            fun plan(p: Vec): Vec { val y = p.y * side; return Vec((p.x * cos(a) - y * sin(a)).toFloat(), (p.x * sin(a) + y * cos(a)).toFloat() + side * spec.feet / 2f) }
            skin(Smooth.closed(FOOT.map { map(plan(it)) }), side < 0, TOES.map { line -> line.map { map(plan(it)) } })
        }
        // Barre du départ, vue de dessus : une tige qui traverse le disque, puis les mains posées dessus.
        barForward?.let { x ->
            val half = maxOf(1.6f, 1.4f * k) / k
            val bar = Smooth.closed(listOf(Vec(x - half, -R / k), Vec(x + half, -R / k), Vec(x + half, R / k), Vec(x - half, R / k)).map(::map))
            val lo = map(Vec(x - half, 0f)); val hi = map(Vec(x + half, 0f))
            ops += DrawOp.FillPath(bar, Fill.Linear(lo.x, lo.y, hi.x, hi.y, listOf(0f to c.chrome.first, 0.5f to c.chrome.second, 1f to c.chrome.third), listOf(1f, 1f, 1f)), clip = disc)
            ops += DrawOp.StrokePath(bar, c.rim, 1f, 0.8f, clip = disc)
            spec.hands?.let { w ->
                listOf(-1f, 1f).forEach { side ->
                    // Poing vu de dessus : dos de la main et jointures, un peu en avant de la barre.
                    val hand = (0 until 20).map { i -> val t = 2 * Math.PI * i / 20; map(Vec(x + 1f + 4.8f * cos(t).toFloat(), side * w / 2f + 4.4f * sin(t).toFloat())) }
                    skin(Smooth.closed(hand), side < 0)
                }
            }
        }
        ops += DrawOp.StrokePath(disc, palette.edge, 1.6f, 0.7f)
    }
}

/** Placement commun des loupes (prise, appui) : le vide le plus proche de leur point d'attache. */
internal object Insets2027 {
    /**
     * Le centre d'une loupe de rayon [radius] à l'une des distances [dists] de [anchor] : dans la direction où elle
     * recouvre le moins [obstacles] (contours remplis) et sort le moins du cadre [l]–[r], au-dessus de [t] ; jamais sous
     * le sol. Vers le haut et l'avant d'abord, à égalité ; la plus proche d'abord.
     */
    fun place(anchor: Vec, facing: Int, dists: List<Float>, radius: Float, obstacles: List<List<Point>>, l: Float, t: Float, r: Float, floorY: Float): Vec {
        val boxes = obstacles.filter { it.size >= 3 }.map { poly -> Triple(poly, Vec(poly.minOf { it.x }, poly.minOf { it.y }), Vec(poly.maxOf { it.x }, poly.maxOf { it.y })) }
        fun inside(p: Vec) = boxes.any { (poly, lo, hi) -> p.x in lo.x..hi.x && p.y in lo.y..hi.y && contains(poly, p) }
        val samples = (-3..3).flatMap { i -> (-3..3).map { j -> Vec(i / 3f, j / 3f) } }.filter { it.length <= 1f }
        val candidates = dists.flatMap { d -> (0 until 16).map { k -> anchor + Vec.dir(deg(-90f + 22.5f * k * facing)) * d } }
        return candidates.filter { it.y + radius + 12f <= floorY }
            .minBy { c ->
                val covered = samples.count { inside(c + it * (radius + 8f)) }
                val out = maxOf(0f, l - (c.x - radius)) + maxOf(0f, (c.x + radius) - r) + maxOf(0f, t - (c.y - radius))
                covered * 10f + out * 0.15f
            }
    }

    fun contains(poly: List<Point>, p: Vec): Boolean {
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

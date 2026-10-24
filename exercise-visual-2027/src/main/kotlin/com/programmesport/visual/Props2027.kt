package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/*
 * Accessoires dessinés (illustrations 2027, lot D) : le matériel qui n'a pas de modèle dans l'atelier (landmine, traîneau,
 * cordes, ergomètres, banc d'appui ventral…), décrit par des formes simples accrochées à des points nommés du corps
 * (main, hanche, milieu du pied…) ou fixées au sol à la première image. Ce sont des SCHÉMAS : ils ne portent aucune
 * physique, sauf l'appui déclaré `partie@accessoire`, dont l'écart est mesuré comme celui d'un support (`pelvis@…` : la
 * hanche elle-même, pour un bassin fixé sur une selle). La revue décide.
 */

/**
 * Un point d'accessoire : un point nommé de l'image ([AuthoredWorld2027.point], plus `between_feet`), décalé de [dx]/[dy]
 * unités ; [fixed] : lu à la première image et gardé ensuite (un ancrage au sol) ; [floor] : posé au sol (y du sol + dy).
 * `prop:<id>` : la fin d'un accessoire déclaré avant (`prop:<id>.start` : son début), pour enchaîner les formes.
 */
@Serializable
data class PropRef(val point: String, val dx: Float = 0f, val dy: Float = 0f, val fixed: Boolean = false, val floor: Boolean = false,
                   /** Pour `prop:<id>` : recul de [along] unités le long de la forme, de sa fin vers son début (disques sur le manchon). */
                   val along: Float = 0f)

/**
 * Un accessoire. [kind] : line (trait de [from] à [to], prolongé de [beyond]), curve (de [from] à [to] par [via]), wave
 * (corde ondulée de [from] à [to], [amplitude] par image), plate (disque chargé en [at]), disc (disque plein), box
 * (bloc posé en [at], [w] × [h]), poly (polygone fermé par [points]), path (tracé ouvert lissé par [points]), handle
 * (poignée en [at]), edge (disque vu par la tranche en [at], perpendiculaire à la barre qui vient de [from], [w] d'épaisseur,
 * [radius] de rayon : les disques d'une landmine). [tone] : frame, chrome, plate, pad, rope, mat. [frames] : images où il est dessiné (toutes par
 * défaut). [rigid] : une barre (line) garde sa longueur de la première image (± tolérance d'appui), sinon l'écart est
 * rapporté. [onFloor] : images où la forme pose au sol (son point le plus bas au sol, ± tolérance). [labelFr] : nom dans la description.
 */
@Serializable
data class PropSpec(
    val id: String,
    val kind: String,
    val from: PropRef? = null,
    val to: PropRef? = null,
    val via: PropRef? = null,
    val at: PropRef? = null,
    val points: List<PropRef> = emptyList(),
    val width: Float = 10f,
    val radius: Float = 30f,
    val w: Float = 80f,
    val h: Float = 40f,
    val tone: String = "frame",
    val front: Boolean = false,
    val alpha: Float = 1f,
    val frames: List<Int>? = null,
    val beyond: Float = 0f,
    val amplitude: List<Float>? = null,
    val waves: Float = 2.5f,
    val rigid: Boolean = false,
    val onFloor: List<Int> = emptyList(),
    val labelFr: String? = null,
)

/** Un accessoire résolu dans une image : ses points à l'écran. */
data class PropShape(val id: String, val kind: String, val pts: List<Vec>, val width: Float, val radius: Float, val w: Float, val h: Float,
                     val tone: String, val front: Boolean, val alpha: Float)

object Props2027 {
    val KINDS = setOf("line", "curve", "wave", "plate", "disc", "box", "poly", "path", "handle", "edge")
    val TONES = setOf("frame", "chrome", "plate", "pad", "rope", "mat")

    fun declarationIssues(spec: AuthoredSpec): List<PoseIssue> = buildList {
        spec.props.forEach { p ->
            if (p.kind !in KINDS) add(PoseIssue(-1, "DECLARATION", "accessoire ${p.id} : forme inconnue ${p.kind}", true))
            p.onFloor.forEach { if (it !in spec.frames.indices) add(PoseIssue(-1, "DECLARATION", "accessoire ${p.id} au sol dans une image absente ($it)", true)) }
            if (p.tone !in TONES) add(PoseIssue(-1, "DECLARATION", "accessoire ${p.id} : teinte inconnue ${p.tone}", true))
            val refs = listOfNotNull(p.from, p.to, p.via, p.at) + p.points
            val needed = when (p.kind) { "line", "wave" -> p.from != null && p.to != null; "curve" -> p.from != null && p.to != null && p.via != null
                "poly" -> p.points.size >= 3; "path" -> p.points.size >= 2; "edge" -> p.from != null && p.at != null; else -> p.at != null }
            if (!needed) add(PoseIssue(-1, "DECLARATION", "accessoire ${p.id} : points manquants pour ${p.kind}", true))
            val earlier = spec.props.takeWhile { it !== p }.map { it.id }.toSet()
            refs.forEach { r -> if (r.point !in POINTS && r.point.removePrefix("prop:").removeSuffix(".start").let { it == r.point || it !in earlier })
                add(PoseIssue(-1, "DECLARATION", "accessoire ${p.id} : point inconnu ${r.point}", true)) }
        }
        if (spec.props.map { it.id }.toSet().size != spec.props.size) add(PoseIssue(-1, "DECLARATION", "accessoires : identifiants en double", true))
    }

    /** Points nommés acceptés (ceux de [AuthoredWorld2027.point], plus le milieu des deux pieds). */
    private val POINTS = setOf("hip", "shoulder", "neck_base", "head", "chin", "head_top", "com", "midfoot", "near_midfoot", "far_midfoot",
        "floor", "near_toe", "far_toe", "near_heel", "far_heel", "chest", "near_knee", "far_knee", "near_ankle", "far_ankle", "near_elbow",
        "far_elbow", "near_wrist", "far_wrist", "near_hand", "far_hand", "between_feet") + AuthoredWorld2027.HELD_KINDS +
        AuthoredWorld2027.BARS + AuthoredWorld2027.SURFACES

    private fun ref(r: PropRef, i: Int, poses: List<Pose>, world: AuthoredWorld, done: List<List<PropShape>> = emptyList()): Vec? {
        val k = if (r.fixed) 0 else i
        val p = poses.getOrNull(k) ?: return null
        val held = world.held.getOrNull(k).orEmpty()
        val base = if (r.point.startsWith("prop:")) {
            val id = r.point.removePrefix("prop:").removeSuffix(".start")
            val shape = done.getOrNull(k)?.firstOrNull { it.id == id } ?: return null
            val end = if (r.point.endsWith(".start")) shape.pts.first() else shape.pts.last()
            val other = if (r.point.endsWith(".start")) shape.pts.last() else shape.pts.first()
            (other - end).let { d -> if (d.length < 1e-3f) end else end + d * (r.along / d.length) }
        } else if (r.point == "between_feet") (AuthoredWorld2027.midfoot(p, Near.NEAR) + AuthoredWorld2027.midfoot(p, Near.FAR)) * 0.5f
            else AuthoredWorld2027.point(r.point, p, held, world.supports) ?: return null
        return if (r.floor) Vec(base.x + r.dx, AuthoredPose2027.FLOOR_Y + r.dy) else Vec(base.x + r.dx, base.y + r.dy)
    }

    /** Les accessoires de chaque image (dans l'ordre déclaré : une forme peut partir de la fin d'une précédente). */
    fun resolve(spec: AuthoredSpec, poses: List<Pose>, world: AuthoredWorld): List<List<PropShape>> {
        val done = mutableListOf<MutableList<PropShape>>()
        poses.indices.forEach { i ->
            val frame = mutableListOf<PropShape>()
            done += frame
            spec.props.forEach { p -> shape(p, i, poses, world, done)?.let { frame += it } }
        }
        // Une forme absente de cette image ([PropSpec.frames]) reste résolue pour celles qui en partent, mais n'est pas montrée.
        return done.mapIndexed { i, shapes -> shapes.filter { s -> spec.props.first { it.id == s.id }.frames?.contains(i) ?: true } }
    }

    private fun shape(p: PropSpec, i: Int, poses: List<Pose>, world: AuthoredWorld, done: List<List<PropShape>>): PropShape? {
        fun r(x: PropRef?) = x?.let { ref(it, i, poses, world, done) }
        val pts: List<Vec> = when (p.kind) {
            "line" -> { val a = r(p.from) ?: return null; val b = r(p.to) ?: return null
                val d = (b - a).let { if (it.length < 1e-3f) Vec(0f, 0f) else it * (1f / it.length) }
                listOf(a, b + d * p.beyond) }
            "curve" -> listOf(r(p.from) ?: return null, r(p.via) ?: return null, r(p.to) ?: return null)
            "wave" -> {
                val a = r(p.from) ?: return null; val b = r(p.to) ?: return null
                val amp = p.amplitude?.getOrNull(i) ?: p.amplitude?.lastOrNull() ?: 30f
                val d = b - a; val n = Vec(-d.y, d.x).let { if (it.length < 1e-3f) Vec(0f, 0f) else it * (1f / it.length) }
                // L'onde s'éteint vers l'ancrage : la corde est tenue par les mains, fixée au point d'ancrage.
                (0..40).map { k -> val t = k / 40f; a + d * t + n * (amp * (1f - t) * sin(2f * PI.toFloat() * p.waves * t)) }
            }
            "poly", "path" -> p.points.map { r(it) ?: return null }
            "edge" -> {
                val c = r(p.at) ?: return null; val a = r(p.from) ?: return null
                val u = (c - a).let { if (it.length < 1e-3f) Vec(1f, 0f) else it * (1f / it.length) }; val n = Vec(-u.y, u.x)
                listOf(c - u * (p.w / 2) - n * p.radius, c + u * (p.w / 2) - n * p.radius, c + u * (p.w / 2) + n * p.radius, c - u * (p.w / 2) + n * p.radius)
            }
            else -> listOf(r(p.at) ?: return null)
        }
        return PropShape(p.id, p.kind, pts, p.width, p.radius, p.w, p.h, p.tone, p.front, p.alpha)
    }

    private fun segDist(q: Vec, a: Vec, b: Vec): Float {
        val d = b - a; val l2 = d.x * d.x + d.y * d.y
        val t = if (l2 < 1e-6f) 0f else (((q.x - a.x) * d.x + (q.y - a.y) * d.y) / l2).coerceIn(0f, 1f)
        return (q - (a + d * t)).length
    }

    /** Distance d'un point au contour de la forme (0 à l'intérieur d'un bloc ou d'un polygone). */
    private fun distance(q: Vec, s: PropShape): Float = when (s.kind) {
        "box" -> { val c = s.pts.first(); val x0 = c.x - s.w / 2; val x1 = c.x + s.w / 2; val y1 = c.y; val y0 = c.y - s.h
            val dx = maxOf(x0 - q.x, 0f, q.x - x1); val dy = maxOf(y0 - q.y, 0f, q.y - y1); kotlin.math.sqrt(dx * dx + dy * dy) }
        "poly", "edge" -> if (inside(q, s.pts)) 0f else s.pts.indices.minOf { k -> segDist(q, s.pts[k], s.pts[(k + 1) % s.pts.size]) }
        "plate", "disc", "handle" -> ((q - s.pts.first()).length - s.radius).coerceAtLeast(0f)
        else -> s.pts.zipWithNext().minOfOrNull { (a, b) -> segDist(q, a, b) - s.width / 2 }?.coerceAtLeast(0f) ?: Float.MAX_VALUE
    }

    private fun inside(q: Vec, poly: List<Vec>): Boolean {
        var c = false
        poly.indices.forEach { k -> val a = poly[k]; val b = poly[(k + 1) % poly.size]
            if ((a.y > q.y) != (b.y > q.y) && q.x < (b.x - a.x) * (q.y - a.y) / (b.y - a.y) + a.x) c = !c }
        return c
    }

    /** Appuis déclarés `partie@accessoire` : la partie doit toucher la forme (± tolérance), image par image. */
    fun issues(spec: AuthoredSpec, poses: List<Pose>, shapes: List<List<PropShape>>): List<PoseIssue> = buildList {
        val ids = spec.props.map { it.id }.toSet()
        spec.frames.forEachIndexed { i, f ->
            f.contacts.map { AuthoredWorld2027.parse(it) }.filter { it.target in ids }.forEach { c ->
                val s = shapes.getOrNull(i)?.firstOrNull { it.id == c.target }
                if (s == null) { add(PoseIssue(i, "CONTACT_GAP", "${c.part} : accessoire ${c.target} absent de cette image", true, 100f)); return@forEach }
                // « pelvis » : l'articulation de la hanche elle-même (assis sur une selle, le bassin ne monte ni ne descend).
                val pts = if (c.part == "pelvis") listOf(poses[i].hip) else AuthoredWorld2027.points(poses[i], c.part)
                val gap = pts.minOf { distance(it, s) }
                if (gap > AuthoredPose2027.CONTACT_TOLERANCE) add(PoseIssue(i, "CONTACT_GAP", "${c.part} n'atteint pas ${c.target} (${gap.toInt()} unités)", true, gap - AuthoredPose2027.CONTACT_TOLERANCE))
            }
        }
        // Ce qui pose au sol y touche (disques d'une barre au départ d'un soulevé).
        spec.props.filter { it.onFloor.isNotEmpty() }.forEach { p -> p.onFloor.forEach { i ->
            val s = shapes.getOrNull(i)?.firstOrNull { it.id == p.id } ?: return@forEach
            val low = extent(s).maxOf { it.y }
            val gap = AuthoredPose2027.FLOOR_Y - low
            if (abs(gap) > AuthoredPose2027.CONTACT_TOLERANCE) add(PoseIssue(i, "CONTACT_GAP", "${p.id} ${if (gap > 0) "flotte de" else "s'enfonce de"} ${abs(gap).toInt()} unités ${if (gap > 0) "au-dessus du" else "dans le"} sol", true, abs(gap) - AuthoredPose2027.CONTACT_TOLERANCE))
        } }
        // Une barre rigide (landmine, T-bar) ne s'allonge pas : la main décrit un arc autour de l'ancrage.
        spec.props.filter { it.rigid && it.kind == "line" }.forEach { p ->
            val lengths = shapes.map { f -> f.firstOrNull { it.id == p.id }?.let { (it.pts[1] - it.pts[0]).length - p.beyond } }
            val ref = lengths.firstOrNull() ?: return@forEach
            lengths.forEachIndexed { i, l -> if (l != null && abs(l - ref) > AuthoredPose2027.CONTACT_TOLERANCE)
                add(PoseIssue(i, "RIGID", "la barre ${p.id} changerait de longueur de ${(l - ref).toInt()} unités", true, abs(l - ref) - AuthoredPose2027.CONTACT_TOLERANCE)) }
        }
    }

    private fun tone(t: String, c: Equipment2027.Colors) = when (t) {
        "chrome" -> c.chrome.second; "plate" -> c.plate.second; "pad" -> c.pad.second; "rope" -> c.ink; "mat" -> c.mat; else -> c.frame
    }

    private fun radial(cn: Vec, r: Float, t: Triple<com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb>) =
        Fill.Radial(cn.x - 0.3f * r, cn.y - 0.35f * r, r * 1.5f, listOf(0f to t.first, 0.5f to t.second, 1f to t.third))

    fun draw(shapes: List<PropShape>, front: Boolean, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        shapes.filter { it.front == front }.forEach { s ->
            val a = s.alpha * alpha
            when (s.kind) {
                "line" -> ops += DrawOp.StrokePath(VectorPath.of(listOf(PathCommand.MoveTo(s.pts[0].x, s.pts[0].y), PathCommand.LineTo(s.pts[1].x, s.pts[1].y))), tone(s.tone, c), s.width, a)
                "curve" -> ops += DrawOp.StrokePath(VectorPath.of(Smooth.open((0..24).map { k -> val t = k / 24f
                    s.pts[0] * ((1 - t) * (1 - t)) + s.pts[1] * (2 * t * (1 - t)) + s.pts[2] * (t * t) })), tone(s.tone, c), s.width, a)
                "wave", "path" -> ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(s.pts)), tone(s.tone, c), s.width, a)
                "plate" -> {
                    ops += DrawOp.FillPath(Smooth.circle(s.pts[0], s.radius), radial(s.pts[0], s.radius, c.plate), a)
                    ops += DrawOp.StrokePath(Smooth.circle(s.pts[0], s.radius), c.rim, 1.4f, 0.9f * a)
                    ops += DrawOp.FillPath(Smooth.circle(s.pts[0], 10f), radial(s.pts[0], 10f, c.chrome), a)
                }
                "disc" -> {
                    ops += DrawOp.FillPath(Smooth.circle(s.pts[0], s.radius), Fill.Solid(tone(s.tone, c)), a)
                    ops += DrawOp.StrokePath(Smooth.circle(s.pts[0], s.radius), c.rim, 1.2f, 0.8f * a)
                }
                "handle" -> {
                    ops += DrawOp.FillPath(Smooth.circle(s.pts[0], s.radius.coerceAtMost(14f)), radial(s.pts[0], 14f, c.chrome), a)
                    ops += DrawOp.StrokePath(Smooth.circle(s.pts[0], s.radius.coerceAtMost(14f)), c.rim, 1.2f, 0.9f * a)
                }
                "box" -> {
                    val cn = s.pts[0]
                    val r = Smooth.roundRect(Vec(cn.x, cn.y - s.h / 2), s.w, s.h, minOf(8f, s.h / 4))
                    ops += DrawOp.FillPath(r, Fill.Solid(tone(s.tone, c)), a)
                    ops += DrawOp.StrokePath(r, c.rim, 1.2f, 0.8f * a)
                }
                "poly", "edge" -> {
                    ops += DrawOp.FillPath(Smooth.polygon(s.pts), Fill.Solid(tone(s.tone, c)), a)
                    ops += DrawOp.StrokePath(Smooth.polygon(s.pts), c.rim, 1.2f, 0.8f * a)
                }
            }
        }
    }

    /** Encombrement (cadre de la scène). */
    fun extent(s: PropShape): List<Vec> = when (s.kind) {
        "box" -> listOf(Vec(s.pts[0].x - s.w / 2, s.pts[0].y - s.h), Vec(s.pts[0].x + s.w / 2, s.pts[0].y))
        "plate", "disc", "handle" -> listOf(s.pts[0] - Vec(s.radius, s.radius), s.pts[0] + Vec(s.radius, s.radius))
        "poly", "edge" -> s.pts
        else -> s.pts.flatMap { listOf(it - Vec(s.width, s.width), it + Vec(s.width, s.width)) }
    }

    fun labelsFr(spec: AuthoredSpec): List<String> = spec.props.mapNotNull { it.labelFr }.distinct()

}

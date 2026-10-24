package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath
import kotlin.math.abs

/**
 * Kit machines de l'atelier (L-CL-24) : les pièces qui manquent aux machines guidées, dessinées de profil et placées par
 * la posture comme le reste du matériel. L'assise et le dossier sont le banc et le banc incliné ([EquipmentKit2027]).
 * - `pad` : coussin fixe contre un segment du corps (cuisses sous le coussin du tirage vertical, hanches sur le banc à
 *   45°), placé par la première image ; ensuite le segment doit le toucher sans s'y enfoncer.
 * - `roller` : rouleau au bout d'un levier qui tourne autour d'un pivot fixe (extension et flexion de jambes) ; il suit
 *   le segment et le levier garde sa longueur, mais l'articulation doit rester sur l'axe de la machine.
 * - `pulley` : poulie d'une colonne à charges guidées, câble tendu jusqu'aux mains (barre de tirage, corde) ou à la
 *   cheville (sangle).
 * - `rail` : glissière d'une machine guidée (presse à cuisses, hack squat, Smith, développés à la machine), dessinée
 *   simplement (niveau 1 de l'atelier) : le point guidé (`to`) doit rester sur la droite de la glissière à chaque
 *   image (contrôle `RAIL`) ; plateau sous la plante des pieds, dossier et coussins d'épaules, ou poignée.
 * Les contrôles ne valident pas l'usage de la machine : la revue décide.
 */
object MachineKit2027 {
    val KINDS = setOf("pad", "roller", "pulley", "rail")
    const val PAD_R = 24f
    const val ROLLER_R = 22f
    private const val PIVOT_TOLERANCE = 14f
    private const val STACK_W = 70f
    private const val RAIL_TOLERANCE = 14f
    /** Dossier guidé : décalage de la glissière derrière l'axe de l'épaule (≈ demi-épaisseur du tronc, unités). */
    private const val BACK_SHIFT = 62f

    /** Une pièce placée : point fixe (centre du coussin, poulie, pivot) et, image par image, le point mobile. */
    data class Part(val id: String, val kind: String, val fixed: Vec, val moving: List<Vec?>, val radius: Float, val toward: Float)

    fun id(s: SupportSpec) = s.id ?: s.kind

    /** Bout de segment et contour dessiné, pour [segment] = near_thigh, far_shank, near_upper_arm, near_forearm, trunk. */
    private fun segment(p: Pose, name: String): Triple<Vec, Vec, List<Vec>>? {
        val s = if (name.startsWith("far")) Near.FAR else Near.NEAR
        return when (name.substringAfter('_', name)) {
            "thigh" -> Triple(p.hipOf(s), p.knee(s), SegmentFrame(p.hipOf(s), p.thigh.getValue(s), p.thighLength(s), ProfileBody.THIGH, p.facing).outline())
            "shank" -> Triple(p.knee(s), p.ankle(s), SegmentFrame(p.knee(s), p.shank.getValue(s), p.shankLength(s), ProfileBody.SHANK, p.facing).outline())
            "upper_arm" -> Triple(p.shoulderOf(s), p.elbow(s), SegmentFrame(p.shoulderOf(s), p.upperArm.getValue(s), p.upperArmLength(s), ProfileBody.UPPER_ARM, p.facing).outline())
            "forearm" -> Triple(p.elbow(s), p.wrist(s), SegmentFrame(p.elbow(s), p.forearm.getValue(s), p.forearmLength(s), ProfileBody.FOREARM, p.facing).outline())
            "trunk" -> Triple(p.hip, p.shoulder, SegmentFrame(p.hip, p.trunk, Bones.TRUNK, ProfileBody.TORSO, -p.facing).outline())
            else -> null
        }
    }

    /** Direction du côté demandé : above, below, front, back (devant = sens du regard). */
    private fun side(p: Pose, side: String) = when (side) {
        "above" -> Vec(0f, -1f); "below" -> Vec(0f, 1f); "back" -> Vec(-p.facing.toFloat(), 0f); else -> Vec(p.facing.toFloat(), 0f)
    }

    /** Le centre d'un coussin de rayon [r] posé au contact du segment, au point [t] (0 : racine, 1 : bout), du côté [side]. */
    fun onSegment(p: Pose, name: String, t: Float, side: String, r: Float): Vec? = onSegment(p, name, t, side(p, side), r)

    private fun onSegment(p: Pose, name: String, t: Float, n: Vec, r: Float): Vec? {
        val (a, b, outline) = segment(p, name) ?: return null
        val at = a + (b - a) * t
        var d = 0f
        while (d < 200f && AuthoredWorld2027.signedDistance(at + n * d, outline) < r) d += 0.5f
        return at + n * d
    }

    private fun point(p: Pose, name: String): Vec? = when (name) {
        "hands" -> AuthoredWorld2027.grip(p, Near.NEAR)
        "near_sole" -> sole(p)
        "shoulder" -> p.shoulder
        "near_ankle" -> p.ankle(Near.NEAR); "far_ankle" -> p.ankle(Near.FAR)
        "near_knee" -> p.knee(Near.NEAR); "far_knee" -> p.knee(Near.FAR)
        "near_elbow" -> p.elbow(Near.NEAR); "near_hip", "hip" -> p.hip
        else -> null
    }

    /** Les pièces de la spec, placées sur les postures. */
    fun place(spec: AuthoredSpec, poses: List<Pose>): List<Part> = spec.supports.filter { it.kind in KINDS }.mapNotNull { s ->
        val p0 = poses.firstOrNull() ?: return@mapNotNull null
        when (s.kind) {
            "pad" -> onSegment(p0, s.at ?: "near_thigh", s.t, s.side, s.radius ?: PAD_R)?.let { c ->
                Part(id(s), s.kind, c + Vec(s.offset, 0f), poses.map { null }, s.radius ?: PAD_R, s.angle ?: 90f)
            }
            "roller" -> point(p0, s.pivot ?: "near_knee")?.let { pivot ->
                val name = s.at ?: "near_shank"
                // Côté suivi : la normale du segment choisie à la première image tourne avec lui.
                val normal = if (!s.follow) null else segment(p0, name)?.let { (a, b, _) ->
                    val n0 = side(p0, s.side); val u = b - a; val perp = Vec(-u.y, u.x)
                    if (perp.x * n0.x + perp.y * n0.y >= 0f) 1f else -1f
                }
                Part(id(s), s.kind, pivot, poses.map { p ->
                    val n = normal?.let { k -> segment(p, name)?.let { (a, b, _) -> (b - a).let { u -> Vec(-u.y, u.x) * (k / u.length) } } } ?: side(p, s.side)
                    onSegment(p, name, s.t, n, s.radius ?: ROLLER_R)
                }, s.radius ?: ROLLER_R, 0f)
            }
            "rail" -> point(p0, s.to ?: "hands")?.let { a ->
                Part(id(s), s.kind, a + Vec(s.offset * p0.facing, 0f), poses.map { p -> point(p, s.to ?: "hands")?.let { it + Vec(s.offset * p.facing, 0f) } }, 0f,
                    // Direction de l'image (degrés) : `angle` au-dessus de l'horizontale, vers l'avant de la figure.
                    Math.toDegrees(kotlin.math.atan2(-kotlin.math.sin(Math.toRadians((s.angle ?: 45f).toDouble())), kotlin.math.cos(Math.toRadians((s.angle ?: 45f).toDouble())) * p0.facing)).toFloat())
            }
            "pulley" -> point(p0, s.to ?: "hands")?.let { a ->
                Part(id(s), s.kind, Vec(a.x + s.offset * p0.facing, AuthoredPose2027.FLOOR_Y - (s.height ?: 400f)), poses.map { point(it, s.to ?: "hands") }, 14f, 0f)
            }
            else -> null
        }
    }

    /** Appuis contre un coussin, articulation sur l'axe d'un rouleau. */
    fun issues(spec: AuthoredSpec, poses: List<Pose>, parts: List<Part>): List<PoseIssue> = buildList {
        val byId = parts.associateBy { it.id }
        spec.frames.forEachIndexed { i, f ->
            val p = poses.getOrNull(i) ?: return@forEachIndexed
            f.contacts.map { AuthoredWorld2027.parse(it) }.forEach { c ->
                val part = byId[c.target]?.takeIf { it.kind == "pad" } ?: return@forEach
                val outline = segment(p, c.part)?.third ?: AuthoredWorld2027.points(p, c.part)
                val gap = AuthoredWorld2027.signedDistance(part.fixed, outline) - part.radius
                if (gap > AuthoredPose2027.CONTACT_TOLERANCE) add(PoseIssue(i, "CONTACT_GAP", "${c.part} ne touche pas le coussin ${part.id} (${gap.toInt()} unités)", true, gap - AuthoredPose2027.CONTACT_TOLERANCE))
                if (gap < -AuthoredPose2027.PENETRATION_TOLERANCE - 4f) add(PoseIssue(i, "PENETRATION", "${c.part} s'enfonce de ${(-gap).toInt()} unités dans le coussin ${part.id}", true, -gap - AuthoredPose2027.PENETRATION_TOLERANCE - 4f))
            }
            spec.supports.filter { it.kind == "roller" }.forEach { s ->
                val part = byId[id(s)] ?: return@forEach
                val joint = point(p, s.pivot ?: "near_knee") ?: return@forEach
                val off = (joint - part.fixed).length
                if (off > PIVOT_TOLERANCE) add(PoseIssue(i, "PIVOT", "${s.pivot ?: "near_knee"} quitte l'axe du levier ${part.id} de ${off.toInt()} unités", true, off - PIVOT_TOLERANCE))
                if (part.moving.getOrNull(i) == null) add(PoseIssue(i, "PIVOT", "le rouleau ${part.id} ne trouve pas son segment", true, 50f))
            }
            parts.filter { it.kind == "rail" }.forEach { part ->
                val m = part.moving.getOrNull(i) ?: return@forEach
                val u = railDir(part)
                val off = abs((m.x - part.fixed.x) * u.y - (m.y - part.fixed.y) * u.x)
                if (off > RAIL_TOLERANCE) add(PoseIssue(i, "RAIL", "le point guidé quitte la glissière ${part.id} de ${off.toInt()} unités", true, off - RAIL_TOLERANCE))
            }
        }
    }

    /** Direction de la glissière dans l'image. */
    private fun railDir(part: Part) = Vec.dir(deg(part.toward))

    /** Milieu de la plante du pied proche (là où il pousse un plateau), quelle que soit l'inclinaison du pied. */
    private fun sole(p: Pose): Vec {
        val axis = Vec.dir(p.foot.getValue(Near.NEAR)); val down = axis.rot(deg(90f) * p.facing)
        val pts = AuthoredPose2027.outline(p, "near_foot")
        val far = pts.maxOf { it.x * down.x + it.y * down.y }
        val sole = pts.filter { it.x * down.x + it.y * down.y > far - 4f }
        return Vec(sole.map { it.x }.average().toFloat(), sole.map { it.y }.average().toFloat())
    }

    /** Les deux bouts de la glissière : la course des images, prolongée, sans passer sous le sol. */
    private fun railEnds(part: Part): Pair<Vec, Vec> {
        val u = railDir(part)
        val t = part.moving.filterNotNull().map { (it.x - part.fixed.x) * u.x + (it.y - part.fixed.y) * u.y }
        var a = part.fixed + u * ((t.minOrNull() ?: 0f) - 140f); var b = part.fixed + u * ((t.maxOrNull() ?: 0f) + 140f)
        fun clip(v: Vec) = if (v.y <= AuthoredPose2027.FLOOR_Y - 8f || abs(u.y) < 1e-3f) v else part.fixed + u * ((AuthoredPose2027.FLOOR_Y - 8f - part.fixed.y) / u.y)
        a = clip(a); b = clip(b)
        return a to b
    }

    private fun line(a: Vec, b: Vec) = VectorPath.of(listOf(PathCommand.MoveTo(a.x, a.y), PathCommand.LineTo(b.x, b.y)))
    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = Smooth.polygon(listOf(Vec(x0, y0), Vec(x1, y0), Vec(x1, y1), Vec(x0, y1)))
    private fun radial(c: Vec, r: Float, t: Triple<com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb>) =
        Fill.Radial(c.x - 0.3f * r, c.y - 0.35f * r, r * 1.5f, listOf(0f to t.first, 0.5f to t.second, 1f to t.third))

    /**
     * Les pièces à l'image [frame] : [front] = false, ce qui est derrière le corps (colonne, pile de charges, bras de
     * coussin) ; true, ce qui est devant (coussins, levier en transparence, câble, poignée).
     */
    fun draw(parts: List<Part>, spec: AuthoredSpec, frame: Int, front: Boolean, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val floorY = AuthoredPose2027.FLOOR_Y
        parts.forEach { part ->
            when (part.kind) {
                "pad" -> if (!front) {
                    // Bras du coussin vers le bâti (vers le bas par défaut, ou selon l'angle déclaré) ; un bras qui descend va
                    // jusqu'au sol (montant du coussin), sinon il est court.
                    val dir = Vec.dir(deg(part.toward))
                    val len = if (dir.y > 0.3f) (floorY - 8f - part.fixed.y) / dir.y else 120f
                    ops += DrawOp.StrokePath(line(part.fixed, part.fixed + dir * len), c.frame, 10f, 0.9f)
                    if (dir.y > 0.3f) ops += DrawOp.FillPath(Smooth.roundRect(Vec((part.fixed + dir * len).x, floorY - 5f), 90f, 10f, 4f), Fill.Solid(c.frame), 0.9f)
                } else {
                    ops += DrawOp.FillPath(Smooth.circle(part.fixed, part.radius), radial(part.fixed, part.radius, c.pad))
                    ops += DrawOp.StrokePath(Smooth.circle(part.fixed, part.radius), c.rim, 1.2f, 0.8f)
                    ops += DrawOp.FillPath(Smooth.circle(part.fixed, 5f), Fill.Solid(c.chrome.second), 0.9f)
                }
                "roller" -> part.moving.getOrNull(frame)?.let { r ->
                    if (!front) {
                        // Bâti sous le pivot, jusqu'au sol.
                        ops += DrawOp.FillPath(rect(part.fixed.x - 9f, part.fixed.y, part.fixed.x + 9f, floorY - 8f), Fill.Solid(c.frame), 0.85f)
                        ops += DrawOp.FillPath(Smooth.roundRect(Vec(part.fixed.x, floorY - 5f), 140f, 10f, 4f), Fill.Solid(c.frame), 0.9f)
                    } else {
                        // Levier sur le côté de la jambe : devant, en transparence, du pivot (sur le genou) au rouleau.
                        ops += DrawOp.StrokePath(line(part.fixed, r), c.frame, 9f, 0.45f)
                        ops += DrawOp.FillPath(Smooth.circle(part.fixed, 10f), Fill.Solid(c.frame), 0.55f)
                        ops += DrawOp.StrokePath(Smooth.circle(part.fixed, 10f), c.rim, 1.2f, 0.7f)
                        ops += DrawOp.FillPath(Smooth.circle(r, part.radius), radial(r, part.radius, c.pad))
                        ops += DrawOp.StrokePath(Smooth.circle(r, part.radius), c.rim, 1.2f, 0.8f)
                    }
                }
                "rail" -> {
                    val s = spec.supports.first { it.kind == "rail" && id(it) == part.id }
                    val at = part.moving.getOrNull(frame)
                    val u = railDir(part)
                    // Dossier guidé (hack squat) : la glissière passe par l'épaule, donc dans la silhouette du tronc ; dossier et
                    // glissière sont dessinés derrière le dos (la figure regarde vers la droite), sinon le corps les cache.
                    val behind = if ((s.to ?: "hands") == "shoulder") Vec(-u.y, u.x).let { n -> if (n.x > 0f) n * -BACK_SHIFT else n * BACK_SHIFT } else Vec(0f, 0f)
                    val (a0, b0) = railEnds(part)
                    val a = a0 + behind; val b = b0 + behind
                    if (!front) {
                        // Glissière et son pied jusqu'au sol, derrière le corps.
                        ops += DrawOp.StrokePath(line(a, b), c.frame, 12f, 0.9f)
                        val low = if (a.y > b.y) a else b
                        if (low.y < AuthoredPose2027.FLOOR_Y - 12f) ops += DrawOp.FillPath(rect(low.x - 8f, low.y, low.x + 8f, AuthoredPose2027.FLOOR_Y - 8f), Fill.Solid(c.frame), 0.9f)
                        ops += DrawOp.FillPath(Smooth.roundRect(Vec(low.x, AuthoredPose2027.FLOOR_Y - 5f), 120f, 10f, 4f), Fill.Solid(c.frame), 0.9f)
                        if (at != null) when (s.to ?: "hands") {
                            // Plateau des pieds, perpendiculaire à la glissière, juste au-delà de la plante.
                            "near_sole" -> {
                                val n = Vec(-u.y, u.x); val cpt = at + u * 9f
                                ops += DrawOp.FillPath(Smooth.polygon(listOf(cpt + n * 120f - u * 7f, cpt + n * 120f + u * 7f, cpt - n * 110f + u * 7f, cpt - n * 110f - u * 7f)), Fill.Solid(c.frame), 0.95f)
                            }
                            // Dossier mobile le long de la glissière, derrière le dos.
                            "shoulder" -> {
                                val top = at + behind * 0.8f
                                ops += DrawOp.StrokePath(line(top + u * 20f, top - u * 300f), c.pad.second, 30f, 0.95f)
                                ops += DrawOp.StrokePath(line(top + u * 20f, top - u * 300f), c.rim, 1.2f, 0.8f)
                            }
                        }
                    } else if (at != null) when (s.to ?: "hands") {
                        "shoulder" -> { // coussin d'épaule, au-dessus de l'épaule
                            val pad = at + u * 34f
                            ops += DrawOp.FillPath(Smooth.circle(pad, 20f), radial(pad, 20f, c.pad))
                            ops += DrawOp.StrokePath(Smooth.circle(pad, 20f), c.rim, 1.2f, 0.8f)
                        }
                        "hands" -> if (spec.held.none { it.kind == "barbell" }) {
                            ops += DrawOp.FillPath(Smooth.circle(at, 10f), radial(at, 10f, c.chrome))
                            ops += DrawOp.StrokePath(Smooth.circle(at, 10f), c.rim, 1.2f, 0.9f)
                        }
                    }
                }
                "pulley" -> {
                    val s = spec.supports.first { it.kind == "pulley" && id(it) == part.id }
                    val handle = part.moving.getOrNull(frame)
                    val colX = part.fixed.x + (s.angle ?: 70f) * (if (handle != null && handle.x < part.fixed.x) 1f else -1f).let { if (s.column == "back") -it else it }
                    if (!front) {
                        // Colonne, potence jusqu'à la poulie, pile de charges guidée.
                        val top = minOf(part.fixed.y - 30f, floorY - 300f)
                        ops += DrawOp.FillPath(rect(colX - 11f, top, colX + 11f, floorY - 6f), Fill.Solid(c.frame), 0.9f)
                        if (abs(colX - part.fixed.x) > 12f) ops += DrawOp.StrokePath(line(Vec(colX, part.fixed.y), part.fixed), c.frame, 8f, 0.9f)
                        val sx = colX + (if (colX > part.fixed.x) 1f else -1f) * (STACK_W / 2 + 14f)
                        ops += DrawOp.FillPath(rect(sx - STACK_W / 2, floorY - 230f, sx + STACK_W / 2, floorY - 8f), radial(Vec(sx, floorY - 120f), 120f, c.plate), 0.85f)
                        (1..9).forEach { k -> ops += DrawOp.StrokePath(line(Vec(sx - STACK_W / 2, floorY - 8f - 24f * k), Vec(sx + STACK_W / 2, floorY - 8f - 24f * k)), c.rim, 1f, 0.6f) }
                        ops += DrawOp.FillPath(Smooth.roundRect(Vec(sx, floorY - 5f), STACK_W + 60f, 10f, 4f), Fill.Solid(c.frame), 0.9f)
                    } else {
                        ops += DrawOp.FillPath(Smooth.circle(part.fixed, part.radius), radial(part.fixed, part.radius, c.chrome))
                        ops += DrawOp.StrokePath(Smooth.circle(part.fixed, part.radius), c.rim, 1.2f, 0.9f)
                        if (handle != null) {
                            ops += DrawOp.StrokePath(line(part.fixed, handle), c.ink, 2.2f, 0.85f)
                            handleOf(spec)?.let { kind -> handleDraw(kind, handle, part.fixed, c, ops) }
                        }
                    }
                }
            }
        }
    }

    private fun handleOf(spec: AuthoredSpec) = spec.held.firstOrNull { it.kind in setOf("cable_bar", "rope", "ankle_strap") }?.kind

    /** La poignée au bout du câble : barre vue en bout, corde à deux brins, ou sangle de cheville. */
    private fun handleDraw(kind: String, at: Vec, pulley: Vec, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val up = (pulley - at).let { it * (1f / it.length) }
        when (kind) {
            "cable_bar" -> {
                ops += DrawOp.FillPath(Smooth.circle(at, 10f), radial(at, 10f, c.chrome))
                ops += DrawOp.StrokePath(Smooth.circle(at, 10f), c.rim, 1.2f, 0.9f)
            }
            "rope" -> {
                val n = up.rot(deg(90f))
                listOf(-1f, 1f).forEach { sg ->
                    val end = at + n * (sg * 7f)
                    ops += DrawOp.StrokePath(line(at + up * 34f, end), c.pad.second, 7f, 0.95f)
                    ops += DrawOp.FillPath(Smooth.circle(end, 6.5f), Fill.Solid(c.pad.third), 0.95f)
                }
            }
            "ankle_strap" -> ops += DrawOp.StrokePath(Smooth.circle(at, 15f), c.pad.second, 6f, 0.9f)
        }
    }

    /** Encombrement des pièces (cadre de la scène). */
    fun extent(parts: List<Part>, spec: AuthoredSpec): List<Vec> = parts.flatMap { part ->
        when (part.kind) {
            "pulley" -> {
                val s = spec.supports.first { it.kind == "pulley" && id(it) == part.id }
                val arm = (s.angle ?: 70f) + STACK_W + 40f
                listOf(part.fixed + Vec(-arm, -40f), Vec(part.fixed.x + arm, AuthoredPose2027.FLOOR_Y))
            }
            "roller" -> part.moving.filterNotNull().flatMap { listOf(it - Vec(part.radius, part.radius), it + Vec(part.radius, part.radius)) } + listOf(part.fixed)
            "rail" -> railEnds(part).toList() + part.moving.filterNotNull().flatMap { listOf(it - Vec(130f, 130f), it + Vec(130f, 130f)) }
            else -> listOf(part.fixed - Vec(part.radius, part.radius), part.fixed + Vec(part.radius, part.radius))
        }
    }
}

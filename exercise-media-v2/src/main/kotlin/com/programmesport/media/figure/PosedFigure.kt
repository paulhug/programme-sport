package com.programmesport.media.figure

import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.ExerciseAnatomy
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.MovementPattern
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.Point
import com.programmesport.anatomy.StructureId
import com.programmesport.anatomy.VectorPath
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Figure posée volumique : remplace le « bonhomme bâton » des séquences de postures sans changer
 * leurs données. Elle lit EXACTEMENT les onze points des poses de Work (`SketchPose` : tête,
 * épaule, hanche, coude, main, genou, pied, puis coude/main/genou/pied du côté éloigné), dans le
 * même repère normalisé 0–1, vue de profil, sujet tourné vers la droite.
 *
 * Chaque segment est un volume galbé (rayons avant/arrière distincts, proportionnés à la longueur
 * du tronc), découpé en face avant et face arrière pour recevoir la surbrillance des muscles
 * (ANATOMY-V2). Le côté éloigné est dessiné derrière, plus sombre. Aucun visage, aucun détail
 * réaliste : un mannequin anatomique élégant, pas une caricature.
 */
data class Pose2D(
    val head: Point,
    val shoulder: Point,
    val hip: Point,
    val elbow: Point,
    val hand: Point,
    val knee: Point,
    val foot: Point,
    val otherElbow: Point = elbow,
    val otherHand: Point = hand,
    val otherKnee: Point = knee,
    val otherFoot: Point = foot,
) {
    fun all() = listOf(head, shoulder, hip, elbow, hand, knee, foot, otherElbow, otherHand, otherKnee, otherFoot)

    companion object {
        /** Lecture du format de Work : pourcentages entiers `p(x, y)` → repère 0–1. */
        fun percent(vararg xy: Int): Pose2D {
            require(xy.size == 14 || xy.size == 22) { "7 ou 11 points attendus" }
            val p = xy.toList().chunked(2).map { Point(it[0] / 100f, it[1] / 100f) }
            return if (p.size == 7) Pose2D(p[0], p[1], p[2], p[3], p[4], p[5], p[6])
            else Pose2D(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10])
        }
    }
}

enum class FigureSide { FAR, NEAR, CENTRE }
enum class SegmentFace { ANTERIOR, POSTERIOR, WHOLE }
enum class Segment { HEAD, NECK, TORSO_UPPER, TORSO_LOWER, PELVIS, SHOULDER_CAP, UPPER_ARM, FOREARM, HAND, THIGH, SHANK, FOOT }

data class FigurePart(
    val segment: Segment,
    val side: FigureSide,
    val face: SegmentFace,
    val path: VectorPath,
    /** Muscles que cette face représente, pour la surbrillance. */
    val muscles: Set<StructureId>,
)

data class FigureScene(val parts: List<FigurePart>, val bounds: Bounds, val torsoLength: Float)

/** Rôle à peindre sur une partie (null = couleur de base). */
data class PartPaint(val role: HighlightRole, val intensity: Float)

object PosedFigure {
    /** Repère de travail : 0–1000 (le repère 0–1 de Work × 1000). */
    const val UNIT = 1000f

    private fun m(vararg keys: String) = keys.map { StructureId.muscle(it) }.toSet()
    private val MUSCLES: Map<Pair<Segment, SegmentFace>, Set<StructureId>> = mapOf(
        (Segment.TORSO_UPPER to SegmentFace.ANTERIOR) to m("pectoralis_major", "pectoralis_major_clavicular", "pectoralis_major_sternal", "pectoralis_minor", "serratus_anterior"),
        (Segment.TORSO_UPPER to SegmentFace.POSTERIOR) to m("trapezius", "trapezius_middle", "trapezius_lower", "rhomboids", "latissimus_dorsi", "teres_major", "infraspinatus", "teres_minor"),
        (Segment.TORSO_LOWER to SegmentFace.ANTERIOR) to m("rectus_abdominis", "external_oblique", "internal_oblique", "transversus_abdominis", "diaphragm"),
        (Segment.TORSO_LOWER to SegmentFace.POSTERIOR) to m("erector_spinae", "multifidus", "quadratus_lumborum"),
        (Segment.PELVIS to SegmentFace.ANTERIOR) to m("iliopsoas", "tensor_fasciae_latae"),
        (Segment.PELVIS to SegmentFace.POSTERIOR) to m("gluteus_maximus", "gluteus_medius", "gluteus_minimus", "deep_hip_rotators"),
        (Segment.NECK to SegmentFace.ANTERIOR) to m("sternocleidomastoid", "scalenes"),
        (Segment.NECK to SegmentFace.POSTERIOR) to m("neck_extensors", "trapezius_upper", "levator_scapulae"),
        (Segment.SHOULDER_CAP to SegmentFace.WHOLE) to m("deltoid", "deltoid_anterior", "deltoid_lateral", "deltoid_posterior", "rotator_cuff", "supraspinatus"),
        (Segment.UPPER_ARM to SegmentFace.ANTERIOR) to m("biceps_brachii", "brachialis"),
        (Segment.UPPER_ARM to SegmentFace.POSTERIOR) to m("triceps_brachii"),
        (Segment.FOREARM to SegmentFace.ANTERIOR) to m("forearm_flexors", "brachioradialis"),
        (Segment.FOREARM to SegmentFace.POSTERIOR) to m("forearm_extensors"),
        (Segment.HAND to SegmentFace.WHOLE) to m("hand_intrinsics"),
        (Segment.THIGH to SegmentFace.ANTERIOR) to m("quadriceps", "rectus_femoris", "vastus_lateralis", "vastus_medialis", "vastus_intermedius", "sartorius"),
        (Segment.THIGH to SegmentFace.POSTERIOR) to m("hamstrings", "biceps_femoris", "medial_hamstrings", "adductors"),
        (Segment.SHANK to SegmentFace.ANTERIOR) to m("tibialis_anterior", "fibularis"),
        (Segment.SHANK to SegmentFace.POSTERIOR) to m("gastrocnemius", "gastrocnemius_medial", "gastrocnemius_lateral", "soleus", "tibialis_posterior"),
        (Segment.FOOT to SegmentFace.WHOLE) to m("foot_intrinsics"),
    )

    /** Profils de rayon (t, avant, arrière) en fraction de la longueur du tronc. */
    private val TORSO = listOf(-0.08f to (0.10f to 0.12f), 0.12f to (0.20f to 0.17f), 0.35f to (0.20f to 0.15f), 0.55f to (0.15f to 0.12f), 0.80f to (0.16f to 0.15f), 1.0f to (0.15f to 0.20f), 1.12f to (0.09f to 0.16f))
    private val UPPER_ARM = listOf(0f to (0.12f to 0.13f), 0.35f to (0.125f to 0.13f), 0.75f to (0.095f to 0.10f), 1f to (0.08f to 0.08f))
    private val FOREARM = listOf(0f to (0.088f to 0.088f), 0.22f to (0.105f to 0.097f), 0.7f to (0.072f to 0.066f), 1f to (0.055f to 0.052f))
    private val THIGH = listOf(-0.05f to (0.165f to 0.175f), 0.3f to (0.17f to 0.155f), 0.7f to (0.13f to 0.12f), 1f to (0.095f to 0.095f))
    private val SHANK = listOf(0f to (0.092f to 0.092f), 0.25f to (0.082f to 0.13f), 0.55f to (0.068f to 0.092f), 1f to (0.052f to 0.055f))
    private val NECK = listOf(0f to (0.075f to 0.085f), 1f to (0.065f to 0.07f))
    /** De face : largeur d'épaules et de bassin plutôt que profondeur du thorax. */
    private val TORSO_FRONT = listOf(-0.08f to (0.20f to 0.20f), 0.10f to (0.31f to 0.31f), 0.35f to (0.27f to 0.27f), 0.6f to (0.22f to 0.22f), 0.85f to (0.25f to 0.25f), 1.0f to (0.27f to 0.27f), 1.12f to (0.22f to 0.22f))
    private val NECK_FRONT = listOf(0f to (0.09f to 0.09f), 1f to (0.075f to 0.075f))

    /** Vue des poses de Work : « Vue de profil » (défaut) ou « Vue de face ». */
    enum class View { PROFILE, FRONT }

    fun build(pose: Pose2D, view: View = View.PROFILE): FigureScene {
        val p = pose.all().map { Point(it.x * UNIT, it.y * UNIT) }
        val head = p[0]; val shoulder = p[1]; val hip = p[2]; val elbow = p[3]; val hand = p[4]; val knee = p[5]; val foot = p[6]
        val elbow2 = p[7]; val hand2 = p[8]; val knee2 = p[9]; val foot2 = p[10]
        val L = hypot(hip.x - shoulder.x, hip.y - shoulder.y).coerceAtLeast(1f)
        val parts = mutableListOf<FigurePart>()
        val front = view == View.FRONT
        fun musclesOf(seg: Segment, face: SegmentFace) =
            if (front) MUSCLES[seg to SegmentFace.ANTERIOR].orEmpty() + MUSCLES[seg to SegmentFace.POSTERIOR].orEmpty() + MUSCLES[seg to SegmentFace.WHOLE].orEmpty()
            else MUSCLES[seg to face].orEmpty()
        fun limb(seg: Segment, side: FigureSide, a: Point, b: Point, profile: List<Pair<Float, Pair<Float, Float>>>, cap: Boolean = true) =
            capsule(a, b, profile, L, cap).forEach { (face, path) -> parts += FigurePart(seg, side, face, path, musclesOf(seg, face)) }
        fun whole(seg: Segment, side: FigureSide, path: VectorPath) { parts += FigurePart(seg, side, SegmentFace.WHOLE, path, musclesOf(seg, SegmentFace.WHOLE)) }
        val facing = facingVector(shoulder, hip)
        // De face, les membres partent des articulations latérales, pas de l'axe du tronc.
        val across = Point((hip.y - shoulder.y) / L, -(hip.x - shoulder.x) / L)
        fun lateral(c: Point, k: Float, sign: Float) = if (front) Point(c.x - across.x * k * L * sign, c.y - across.y * k * L * sign) else c
        val sh1 = lateral(shoulder, 0.27f, if (elbow.x <= shoulder.x) 1f else -1f)
        val sh2 = lateral(shoulder, 0.27f, if (elbow2.x <= shoulder.x) 1f else -1f)
        val hip1 = lateral(hip, 0.12f, if (knee.x <= hip.x) 1f else -1f)
        val hip2 = lateral(hip, 0.12f, if (knee2.x <= hip.x) 1f else -1f)
        val farScale = if (front) 1f else 0.93f
        val farSide = if (front) FigureSide.NEAR else FigureSide.FAR

        // Côté éloigné, derrière tout le reste.
        limb(Segment.THIGH, farSide, hip2, knee2, THIGH.scaled(farScale))
        limb(Segment.SHANK, farSide, knee2, foot2, SHANK.scaled(farScale))
        whole(Segment.FOOT, farSide, foot(knee2, foot2, facing, L * farScale, front))
        limb(Segment.UPPER_ARM, farSide, sh2, elbow2, UPPER_ARM.scaled(farScale))
        limb(Segment.FOREARM, farSide, elbow2, hand2, FOREARM.scaled(farScale))
        whole(Segment.HAND, farSide, handShape(elbow2, hand2, L * farScale))
        if (front) whole(Segment.SHOULDER_CAP, farSide, shoulderCap(sh2, elbow2, L))
        // Tronc en trois bandes, faces avant/arrière (de face : moitiés gauche/droite, mêmes muscles).
        val torso = if (front) TORSO_FRONT else TORSO
        val bands = listOf(Segment.TORSO_UPPER to (-0.08f to 0.45f), Segment.TORSO_LOWER to (0.45f to 0.85f), Segment.PELVIS to (0.85f to 1.12f))
        bands.forEach { (seg, range) -> band(shoulder, hip, torso, L, range.first, range.second).forEach { (face, path) -> parts += FigurePart(seg, FigureSide.CENTRE, face, path, musclesOf(seg, face)) } }
        limb(Segment.NECK, FigureSide.CENTRE, shoulder, along(shoulder, head, 0.55f), if (front) NECK_FRONT else NECK, cap = false)
        whole(Segment.HEAD, FigureSide.CENTRE, headShape(shoulder, head, L, front))
        // Côté proche, devant.
        limb(Segment.THIGH, FigureSide.NEAR, hip1, knee, THIGH)
        limb(Segment.SHANK, FigureSide.NEAR, knee, foot, SHANK)
        whole(Segment.FOOT, FigureSide.NEAR, foot(knee, foot, facing, L, front))
        limb(Segment.UPPER_ARM, FigureSide.NEAR, sh1, elbow, UPPER_ARM)
        whole(Segment.SHOULDER_CAP, FigureSide.NEAR, shoulderCap(sh1, elbow, L))
        limb(Segment.FOREARM, FigureSide.NEAR, elbow, hand, FOREARM)
        whole(Segment.HAND, FigureSide.NEAR, handShape(elbow, hand, L))
        val all = parts.flatMap { it.path.polygons.flatten() }
        return FigureScene(parts, Bounds(all.minOf { it.x }, all.minOf { it.y }, all.maxOf { it.x }, all.maxOf { it.y }), L)
    }

    /** Peinture de chaque partie selon l'anatomie d'un exercice ; le côté éloigné est atténué. */
    fun paint(scene: FigureScene, anatomy: AnatomyV2, exercise: ExerciseAnatomy?): Map<Int, PartPaint> {
        if (exercise == null) return emptyMap()
        val roleOf = exercise.muscles.flatMap { (id, role) -> anatomy.exercises.related(id).map { it to role } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.min() }
        return scene.parts.withIndex().mapNotNull { (i, part) ->
            val role = part.muscles.mapNotNull { roleOf[it] }.minOrNull() ?: return@mapNotNull null
            val base = when (role) { MuscleRole.PRIMARY -> 1f; MuscleRole.SECONDARY -> 0.7f; MuscleRole.STABILIZER -> 0.45f }
            val hl = when (role) { MuscleRole.PRIMARY -> HighlightRole.PRIMARY; MuscleRole.SECONDARY -> HighlightRole.SECONDARY; MuscleRole.STABILIZER -> HighlightRole.STABILIZER }
            i to PartPaint(hl, if (part.side == FigureSide.FAR) base * 0.6f else base)
        }.toMap()
    }

    /** Point suivi par la flèche de trajectoire, selon le schéma moteur. */
    fun trackedPoint(pattern: MovementPattern?, pose: Pose2D): Point = when (pattern) {
        MovementPattern.SQUAT, MovementPattern.HINGE, MovementPattern.LUNGE, MovementPattern.STEP_UP, MovementPattern.HIP_EXTENSION,
        MovementPattern.JUMP, MovementPattern.CORE_FLEXION, MovementPattern.CORE_EXTENSION -> pose.hip
        MovementPattern.KNEE_FLEXION, MovementPattern.KNEE_EXTENSION, MovementPattern.HIP_ABDUCTION, MovementPattern.HIP_ADDUCTION -> pose.foot
        MovementPattern.CALF_RAISE -> pose.head
        else -> pose.hand
    }

    // ── Géométrie ──────────────────────────────────────────────────────────────────────────────
    private fun List<Pair<Float, Pair<Float, Float>>>.scaled(k: Float) = map { (t, r) -> t to (r.first * k to r.second * k) }

    private fun along(a: Point, b: Point, t: Float) = Point(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    /**
     * Direction « avant » du sujet : la normale (dy, −dx) de l'axe épaule → hanche. Debout et tourné
     * vers la droite : (1, 0). Allongé sur le dos, tête à gauche : vers le haut. En appui facial
     * (pompe) : vers le sol. C'est la convention des poses de Work (profil, sujet vers la droite).
     */
    private fun facingVector(shoulder: Point, hip: Point): Point {
        val dx = hip.x - shoulder.x; val dy = hip.y - shoulder.y
        val n = hypot(dx, dy).coerceAtLeast(1e-3f)
        return Point(dy / n, -dx / n)
    }

    private fun profileAt(profile: List<Pair<Float, Pair<Float, Float>>>, t: Float): Pair<Float, Float> {
        if (t <= profile.first().first) return profile.first().second
        if (t >= profile.last().first) return profile.last().second
        val i = profile.indexOfLast { it.first <= t }
        val (t0, r0) = profile[i]; val (t1, r1) = profile[i + 1]
        val f = (t - t0) / (t1 - t0)
        val s = f * f * (3 - 2 * f) // transition douce entre deux rayons
        return (r0.first + (r1.first - r0.first) * s) to (r0.second + (r1.second - r0.second) * s)
    }

    /** Points latéraux (avant, arrière) le long de l'axe a→b sur [t0, t1]. */
    private fun sides(a: Point, b: Point, profile: List<Pair<Float, Pair<Float, Float>>>, L: Float, t0: Float, t1: Float, steps: Int): Triple<List<Point>, List<Point>, List<Point>> {
        val dx = b.x - a.x; val dy = b.y - a.y
        val len = hypot(dx, dy).coerceAtLeast(1e-3f)
        val nx = dy / len; val ny = -dx / len // normale « avant »
        val front = mutableListOf<Point>(); val back = mutableListOf<Point>(); val axis = mutableListOf<Point>()
        for (k in 0..steps) {
            val t = t0 + (t1 - t0) * k / steps
            val c = Point(a.x + dx * t, a.y + dy * t)
            val (ra, rp) = profileAt(profile, t)
            axis += c
            front += Point(c.x + nx * ra * L, c.y + ny * ra * L)
            back += Point(c.x - nx * rp * L, c.y - ny * rp * L)
        }
        return Triple(front, back, axis)
    }

    /** Segment de membre : deux moitiés (avant, arrière) dont l'union forme une gélule galbée. */
    private fun capsule(a: Point, b: Point, profile: List<Pair<Float, Pair<Float, Float>>>, L: Float, cap: Boolean): List<Pair<SegmentFace, VectorPath>> {
        val (front, back, axis) = sides(a, b, profile, L, profile.first().first, profile.last().first, 14)
        val dx = b.x - a.x; val dy = b.y - a.y
        val len = hypot(dx, dy).coerceAtLeast(1e-3f)
        val ux = dx / len; val uy = dy / len
        fun arc(center: Point, from: Point, outward: Float): List<Point> {
            // Demi-arrondi d'extrémité : du point latéral vers l'axe prolongé.
            val r = hypot(from.x - center.x, from.y - center.y)
            val a0 = atan2(from.y - center.y, from.x - center.x)
            val tip = atan2(uy * outward, ux * outward)
            var delta = tip - a0
            while (delta > Math.PI) delta -= (2 * Math.PI).toFloat()
            while (delta < -Math.PI) delta += (2 * Math.PI).toFloat()
            return (1..4).map { k -> val ang = a0 + delta * k / 4; Point(center.x + r * cos(ang), center.y + r * sin(ang)) }
        }
        val startC = axis.first(); val endC = axis.last()
        val frontPoly = if (cap) arc(startC, front.first(), -1f).reversed() + front + arc(endC, front.last(), 1f) else front
        val backPoly = if (cap) arc(startC, back.first(), -1f).reversed() + back + arc(endC, back.last(), 1f) else back
        // Chaque moitié se ferme sur l'axe : les deux moitiés partagent exactement la ligne médiane.
        val frontHalf = listOf(axis.first()) + frontPoly + listOf(axis.last()) + axis.reversed().drop(1).dropLast(1)
        val backHalf = listOf(axis.first()) + backPoly + listOf(axis.last()) + axis.reversed().drop(1).dropLast(1)
        return listOf(SegmentFace.POSTERIOR to polygon(backHalf), SegmentFace.ANTERIOR to polygon(frontHalf))
    }

    private fun band(a: Point, b: Point, profile: List<Pair<Float, Pair<Float, Float>>>, L: Float, t0: Float, t1: Float): List<Pair<SegmentFace, VectorPath>> {
        val (front, back, axis) = sides(a, b, profile, L, t0, t1, 10)
        val frontHalf = axis + front.reversed()
        val backHalf = axis + back.reversed()
        return listOf(SegmentFace.POSTERIOR to polygon(backHalf, smooth = false), SegmentFace.ANTERIOR to polygon(frontHalf, smooth = false))
    }

    private fun ellipse(c: Point, rx: Float, ry: Float, angle: Float, n: Int = 18): List<Point> =
        (0 until n).map { k ->
            val t = 2 * Math.PI * k / n
            val x = rx * cos(t).toFloat(); val y = ry * sin(t).toFloat()
            Point(c.x + x * cos(angle) - y * sin(angle), c.y + x * sin(angle) + y * cos(angle))
        }

    private fun headShape(shoulder: Point, head: Point, L: Float, front: Boolean): VectorPath {
        val angle = atan2(head.y - shoulder.y, head.x - shoulder.x)
        return polygon(ellipse(head, 0.23f * L, if (front) 0.175f * L else 0.19f * L, angle))
    }

    private fun shoulderCap(shoulder: Point, elbow: Point, L: Float): VectorPath {
        val c = along(shoulder, elbow, 0.16f)
        val angle = atan2(elbow.y - shoulder.y, elbow.x - shoulder.x)
        return polygon(ellipse(c, 0.17f * L, 0.125f * L, angle))
    }

    private fun handShape(elbow: Point, hand: Point, L: Float): VectorPath {
        val dx = hand.x - elbow.x; val dy = hand.y - elbow.y
        val len = hypot(dx, dy).coerceAtLeast(1e-3f)
        val c = Point(hand.x + dx / len * 0.06f * L, hand.y + dy / len * 0.06f * L)
        return polygon(ellipse(c, 0.085f * L, 0.05f * L, atan2(dy, dx)))
    }

    /** Pied : talon sous la cheville, orteils vers l'avant ; vers le sol si la jambe est presque horizontale. */
    private fun foot(knee: Point, ankle: Point, facing: Point, L: Float, front: Boolean): VectorPath {
        if (front) return polygon(ellipse(Point(ankle.x, ankle.y + 0.03f * L), 0.07f * L, 0.05f * L, 0f))
        val sx = ankle.x - knee.x; val sy = ankle.y - knee.y
        val sl = hypot(sx, sy).coerceAtLeast(1e-3f)
        val forward = if (facing.x >= 0) 1f else -1f
        val horizontalLeg = abs(sx / sl) > 0.7f
        val dir = if (horizontalLeg) Point(0f, 1f) else Point(forward, 0f)
        val up = Point(-dir.y * forward, dir.x * forward).let { if (horizontalLeg) Point(-forward, 0f) else Point(0f, -1f) }
        fun at(f: Float, h: Float) = Point(ankle.x + dir.x * f * L + up.x * h * L, ankle.y + dir.y * f * L + up.y * h * L)
        return polygon(listOf(at(-0.07f, 0.02f), at(-0.075f, -0.03f), at(0.0f, -0.045f), at(0.22f, -0.04f), at(0.30f, -0.015f), at(0.30f, 0.01f), at(0.18f, 0.035f), at(0.05f, 0.07f), at(-0.03f, 0.075f)))
    }

    /** Contour fermé, lissé (Catmull-Rom) ou polygonal. */
    private fun polygon(pts: List<Point>, smooth: Boolean = true): VectorPath {
        val cmds = mutableListOf<PathCommand>(PathCommand.MoveTo(pts[0].x, pts[0].y))
        val n = pts.size
        if (!smooth) {
            pts.drop(1).forEach { cmds += PathCommand.LineTo(it.x, it.y) }
        } else {
            for (i in 0 until n) {
                val p0 = pts[(i - 1 + n) % n]; val p1 = pts[i]; val p2 = pts[(i + 1) % n]; val p3 = pts[(i + 2) % n]
                cmds += PathCommand.CubicTo(
                    p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6,
                    p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6,
                    p2.x, p2.y,
                )
            }
        }
        cmds += PathCommand.Close
        return VectorPath.of(cmds)
    }
}

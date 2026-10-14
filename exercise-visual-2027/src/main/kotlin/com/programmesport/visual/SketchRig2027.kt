package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.MuscleRole
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Généralisation du langage visuel 2027 (redressement après la bêta 0.46) : les 196 exercices sans guide gardent leur
 * planche de poses (11 points par image, coordonnées 0–1, repère écran), mais sont **redessinés avec le personnage
 * 2027** — mêmes os canoniques, même corps, mêmes mains et pieds, même sol, mêmes teintes de muscles que les cinq
 * guides. Ce n'est pas un guide : aucune amplitude, aucun repère mesuré, aucun conseil n'est ajouté ; la planche dit
 * ce qu'elle disait, dans la même langue que les guides (contrat EXERCISE-VISUALS-2027 §5 : « convertir les poses des
 * planches en angles et les redessiner avec ce gréement »).
 *
 * Méthode : l'échelle vient de la longueur de jambe de la planche ; le bassin et l'inclinaison du tronc sont repris ;
 * pieds et mains sont des **cibles** (cinématique inverse à deux os) — un pied au sol reste au sol, une main au mur
 * reste au mur, l'os ne s'allonge jamais ; le genou et le coude plient du côté où la planche les plie.
 */
data class SketchPoints(
    val head: Vec, val shoulder: Vec, val hip: Vec,
    val elbow: Vec, val hand: Vec, val knee: Vec, val foot: Vec,
    val otherElbow: Vec = elbow, val otherHand: Vec = hand, val otherKnee: Vec = knee, val otherFoot: Vec = foot,
) {
    fun mirrored() = SketchPoints(m(head), m(shoulder), m(hip), m(elbow), m(hand), m(knee), m(foot), m(otherElbow), m(otherHand), m(otherKnee), m(otherFoot))
    private fun m(v: Vec) = Vec(1f - v.x, v.y)
    val all get() = listOf(head, shoulder, hip, elbow, hand, knee, foot, otherElbow, otherHand, otherKnee, otherFoot)
}

/** Décor de la planche, ramené à ce que le langage 2027 sait dessiner ; le reste vit dans la planche d'origine. */
enum class SketchSetting { FLOOR, MAT, WALL }

/**
 * Posture de la planche. Une planche ne dit pas où regarde le visage d'un corps couché : SUPINE (dos au sol) est
 * **déclaré** exercice par exercice ; un corps couché non déclaré est PRONE (face au sol, appuis mains ou avant-bras).
 * INVERTED (tête en bas) et SEATED (assis au sol) ne sont pas convertis au premier lot : ils gardent leur planche.
 */
enum class SketchPosture { UPRIGHT, PRONE, SUPINE, SEATED, INVERTED }

object SketchRig2027 {
    const val FLOOR_Y = 930f
    /** Tolérance (unités de planche) pour dire qu'un pied ou une main touche le sol. */
    private const val CONTACT = 0.025f

    /** Les décors convertis (premier lot) ; une planche à un autre décor reste dessinée par l'ancien système. */
    fun settingOf(backdrop: String): SketchSetting? = when (backdrop) {
        "floor" -> SketchSetting.FLOOR
        "mat" -> SketchSetting.MAT
        "wall", "wall_pushup", "wall_slide" -> SketchSetting.WALL
        else -> null
    }

    /**
     * Sens du regard dans la planche : tête devant le bassin si le corps est incliné, sinon genoux devant les pieds,
     * sinon mains devant les épaules ; le personnage 2027 regarde toujours vers la droite (planche miroir sinon).
     */
    fun facesRight(frames: List<SketchPoints>): Boolean {
        val p = frames.first()
        val lean = p.head.x - p.hip.x
        val knees = (p.knee.x + p.otherKnee.x) / 2 - (p.foot.x + p.otherFoot.x) / 2
        val hands = (p.hand.x + p.otherHand.x) / 2 - p.shoulder.x
        return when {
            abs(lean) > 0.08f -> lean > 0
            abs(knees) > 0.02f -> knees > 0
            abs(hands) > 0.04f -> hands > 0
            else -> true
        }
    }

    private fun len(a: Vec, b: Vec) = hypot(b.x - a.x, b.y - a.y)

    /** Posture dominante de la planche ; [supine] : déclaré par le catalogue (dos au sol). */
    fun posture(frames: List<SketchPoints>, supine: Boolean): SketchPosture {
        val floor = frames.maxOf { f -> maxOf(f.foot.y, f.otherFoot.y) }
        val leg = frames.maxOf { p -> maxOf(len(p.hip, p.knee) + len(p.knee, p.foot), len(p.hip, p.otherKnee) + len(p.otherKnee, p.otherFoot)) }
        val highest = frames.minBy { it.hip.y }
        fun vertical(f: SketchPoints) = abs(sin(angle(f.hip, f.shoulder))) > 0.6f
        return when {
            // Tête sous le bassin et pieds au-dessus : équilibre sur les mains.
            frames.any { f -> f.head.y > f.hip.y + 0.05f && minOf(f.foot.y, f.otherFoot.y) < f.hip.y - 0.05f } -> SketchPosture.INVERTED
            // Debout : tronc plutôt vertical quand le bassin est le plus haut (un corps à quatre pattes a le tronc à plat).
            vertical(highest) && floor - highest.hip.y > 0.45f * leg -> SketchPosture.UPRIGHT
            supine -> SketchPosture.SUPINE
            frames.any { f -> floor - f.hip.y < 0.12f && vertical(f) } -> SketchPosture.SEATED
            else -> SketchPosture.PRONE
        }
    }

    /** Postures converties au premier lot. */
    val CONVERTED = setOf(SketchPosture.UPRIGHT, SketchPosture.PRONE, SketchPosture.SUPINE)
    private fun angle(a: Vec, b: Vec) = atan2(b.y - a.y, b.x - a.x)

    /**
     * Unités du gréement par unité de planche. Corps debout : le bassin le plus haut de la planche = jambe presque
     * tendue (les planches dessinent des cuisses courtes ; à l'échelle de la jambe, un genou fléchi tombait au sol).
     * Corps couché ou assis : la plus longue jambe de la planche = cuisse + jambe canoniques.
     */
    fun scale(frames: List<SketchPoints>): Float {
        val leg = frames.maxOf { p -> maxOf(len(p.hip, p.knee) + len(p.knee, p.foot), len(p.hip, p.otherKnee) + len(p.otherKnee, p.otherFoot)) }
            .coerceAtLeast(0.05f)
        val floor = frames.maxOf { f -> maxOf(f.foot.y, f.otherFoot.y) }
        val hipHeight = frames.maxOf { floor - it.hip.y }
        val highest = frames.minBy { it.hip.y }
        // À genoux (un genou au sol) : l'échelle de la jambe, sinon le bassin monterait et le genou quitterait le sol.
        val kneeling = frames.any { f -> floor - maxOf(f.knee.y, f.otherKnee.y) < CONTACT * 2 }
        val upright = !kneeling && abs(sin(angle(highest.hip, highest.shoulder))) > 0.6f && hipHeight > 0.45f * leg
        // Plus grande échelle où chaque pied au sol reste à portée de la jambe (97 %) : bassin → cheville, cheville à
        // ANKLE_HEIGHT au-dessus du sol ; un corps incliné (pompe au mur) atteint encore le sol.
        val r = 0.97f * STRAIGHT_LEG; val a = Bones.ANKLE_HEIGHT
        val reachable = frames.flatMap { f -> listOf(f.foot, f.otherFoot).filter { floor - it.y < CONTACT }.map { foot ->
            val dx = foot.x - f.hip.x; val dy = foot.y - f.hip.y; val q = dx * dx + dy * dy
            (a * dy + kotlin.math.sqrt((a * a * dy * dy - q * (a * a - r * r)).coerceAtLeast(0f))) / q
        } }
        return if (upright && reachable.isNotEmpty()) reachable.min()
        else (Bones.THIGH + Bones.SHANK + Bones.ANKLE_HEIGHT * 0.5f) / leg
    }

    private fun twoBone(root: Vec, target: Vec, l1: Float, l2: Float, toward: Vec): Pair<Float, Float> {
        val a = IK.twoBone(root, target, l1, l2, 1)
        val b = IK.twoBone(root, target, l1, l2, -1)
        val ma = root + Vec.dir(a.first) * l1
        val mb = root + Vec.dir(b.first) * l1
        return if ((ma - toward).length <= (mb - toward).length) a else b
    }

    /** Une image de la planche → une posture 2027 (planche déjà orientée vers la droite). */
    fun pose(p: SketchPoints, s: Float, floorSketch: Float, setting: SketchSetting, posture: SketchPosture = SketchPosture.UPRIGHT,
             wallX: Float? = null): Pose {
        fun rig(v: Vec) = Vec(v.x * s, FLOOR_Y - (floorSketch - v.y) * s)
        val trunk = angle(p.hip, p.shoulder)
        val axis0 = Vec.dir(trunk)
        // Un corps couché a une épaisseur : bassin et épaules au-dessus du sol, jamais dedans.
        val hip = rig(p.hip).let { h ->
            if (abs(sin(trunk)) >= 0.5f) h else {
                val sh = h + axis0 * Bones.SHOULDER.y + axis0.rot(deg(90f)) * Bones.SHOULDER.x
                Vec(h.x, h.y - maxOf(0f, h.y - (FLOOR_Y - 72f), sh.y - (FLOOR_Y - 78f)))
            }
        }
        val neck = angle(p.shoulder, p.head)
        val lying = abs(sin(trunk)) < 0.5f
        val supine = posture == SketchPosture.SUPINE
        fun ankleOf(foot: Vec): Vec = rig(foot).let { f -> if (floorSketch - foot.y < CONTACT) Vec(f.x, FLOOR_Y - if (lying && !supine) 100f else Bones.ANKLE_HEIGHT) else f }
        val legs = mapOf(
            Near.NEAR to twoBone(hip, ankleOf(p.foot), Bones.THIGH, Bones.SHANK, rig(p.knee)),
            Near.FAR to twoBone(hip, ankleOf(p.otherFoot), Bones.THIGH, Bones.SHANK, rig(p.otherKnee)),
        )
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val handOnFloor = floorSketch - maxOf(p.hand.y, p.otherHand.y) < CONTACT
        fun wristOf(hand: Vec): Vec = rig(hand).let { h ->
            when {
                wallX != null -> Vec(wallX, h.y)
                handOnFloor && floorSketch - hand.y < CONTACT -> Vec(h.x, FLOOR_Y - 16f)
                else -> h
            }
        }
        val arms = mapOf(
            Near.NEAR to twoBone(shoulder, wristOf(p.hand), Bones.UPPER_ARM, Bones.FOREARM, rig(p.elbow)),
            Near.FAR to twoBone(shoulder, wristOf(p.otherHand), Bones.UPPER_ARM, Bones.FOREARM, rig(p.otherElbow)),
        )
        val flat = (handOnFloor && !supine) || setting == SketchSetting.WALL
        return Pose(
            hip = hip, trunk = trunk, neck = neck, head = neck,
            thigh = legs.mapValues { it.value.first }, shank = legs.mapValues { it.value.second },
            // Planche, pompe : orteils retournés ; dos au sol, pied à plat (genou fléchi) ou pointe vers le haut ; debout : à plat.
            foot = mapOf(Near.NEAR to p.foot, Near.FAR to p.otherFoot).mapValues { (_, f) ->
                when {
                    supine -> if (floorSketch - f.y < CONTACT) 0f else deg(-80f)
                    lying -> deg(70f)
                    else -> 0f
                }
            },
            upperArm = arms.mapValues { it.value.first }, forearm = arms.mapValues { it.value.second },
            hand = arms.mapValues { (_, a) -> if (setting == SketchSetting.WALL) deg(-90f) else if (handOnFloor) 0f else a.second },
            grip = if (flat) Pose.Grip.FLAT else Pose.Grip.FIST, tucked = lying && !supine,
        )
    }

    /** Toutes les images d'une planche, orientées et à la même échelle. */
    fun poses(frames: List<SketchPoints>, setting: SketchSetting, posture: SketchPosture = SketchPosture.UPRIGHT): List<Pose> {
        // Dos au sol : tête à gauche, poitrine vers le haut (repère du développé couché) ; sinon le regard vers la droite.
        val mirror = if (posture == SketchPosture.SUPINE) frames.first().head.x > frames.first().hip.x else !facesRight(frames)
        val oriented = if (mirror) frames.map { it.mirrored() } else frames
        val s = scale(oriented)
        val floor = oriented.maxOf { f -> maxOf(f.foot.y, f.otherFoot.y) }
        val first = oriented.map { pose(it, s, floor, setting, posture) }
        if (setting != SketchSetting.WALL) return first
        // Mur : là où les mains l'atteignent dans TOUTES les images (le plus proche des contacts atteignables), puis
        // chaque main visée sur ce mur — les coudes plient davantage là où la planche allait plus loin.
        val wall = first.minOf { p -> Near.entries.maxOf { p.wrist(it).x } }
        return oriented.map { pose(it, s, floor, setting, posture, wallX = wall) }
    }

    /**
     * La scène : image [focus] pleine, les autres en fantômes (comme les guides), sol, tapis ou mur placé **au contact
     * réel** des mains converties ; muscles colorés depuis le catalogue d'anatomie (rôle principal seul en vignette).
     */
    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, exerciseId: String, nameFr: String, frames: List<SketchPoints>,
              setting: SketchSetting, theme: AnatomyTheme, focus: Int = frames.lastIndex, thumbnail: Boolean = false,
              posture: SketchPosture = SketchPosture.UPRIGHT): ExerciseScene {
        val poses = poses(frames, setting, posture)
        val palette = AnatomyPalette2027.of(theme)
        val colors = Equipment2027.colors(theme)
        val roles = if (thumbnail) setOf(MuscleRole.PRIMARY) else MuscleRole.entries.toSet()
        val shown = roles.map { visual.roleOf(it) }.toSet()
        val emphasis = runCatching { visual.emphasis(exerciseId) }.getOrDefault(emptyMap()).filterValues { it.role in shown }
        val resolved = painter.resolve(emphasis)
        val bounds = poses.map { BodyBounds.of(it) }
        var l = bounds.minOf { it.left } - 40f; val t = bounds.minOf { it.top } - 40f
        var r = bounds.maxOf { it.right } + 40f; val b = FLOOR_Y + 60f
        val wallX = if (setting == SketchSetting.WALL) poses.maxOf { p -> Near.entries.maxOf { p.wrist(it).x } } + 18f else null
        wallX?.let { r = maxOf(r, it + 60f) }
        val ops = mutableListOf<DrawOp>()
        val focusPose = poses[focus.coerceIn(poses.indices)]
        BodyBounds.of(focusPose).let { fb -> ops += DrawOp.GroundShadow((fb.left + fb.right) / 2, FLOOR_Y + 2f, (fb.width / 2).coerceAtMost(330f), 10f, palette.shadow, 0.22f) }
        Equipment2027.floor(FLOOR_Y, l + 20f, r - 20f, colors, ops)
        if (setting == SketchSetting.MAT || poses.any { abs(sin(it.trunk)) < 0.5f }) Equipment2027.mat(FLOOR_Y, l + 40f, (wallX ?: r) - 40f, colors, ops)
        wallX?.let { Equipment2027.wall(it, t, FLOOR_Y, colors, ops) }
        // Un seul fantôme, la position de départ (comme les guides) : plusieurs superposés brouillaient le geste.
        if (!thumbnail && focus != 0) painter.paint(poses.first(), emptyMap(), FigureStyle(alpha = 0.34f, ghost = true, fibers = false), ops)
        painter.paint(focusPose, resolved, FigureStyle(fibers = !thumbnail, innerEdges = !thumbnail), ops)
        // Cadre 4:3 (fiche) ou carré (vignette), centré.
        val w = r - l; val h = b - t
        val vb = if (thumbnail) {
            val side = maxOf(w, h); Bounds((l + r) / 2 - side / 2, b - side, (l + r) / 2 + side / 2, b)
        } else if (w / h < 4f / 3f) { val nw = h * 4f / 3f; l -= (nw - w) / 2; r += (nw - w) / 2; Bounds(l, t, r, b) }
        else { val nh = w * 3f / 4f; Bounds(l, b - nh, r, b) }
        val primary = runCatching { visual.primaryNamesFr(exerciseId) }.getOrDefault(emptyList())
        val description = "$nameFr, vue de profil." + (if (primary.isNotEmpty()) " Muscles principaux : ${primary.joinToString(", ")}." else "") +
            " Illustration synthétique, redessinée depuis la planche de poses, non relue par un professionnel."
        return ExerciseScene(exerciseId, vb, palette.background, ops, emptyList(), emptyList(), emptyList(), description)
    }
}

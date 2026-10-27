package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Machines guidées (L-CL-41) : presse à cuisses à 45° et tirage vertical, résolues dans le plan de profil pour que le
 * gréement 3D les complète (`rig3d.Machines3D`).
 *
 * **Candidats** : enregistrés dans [ExerciseMotions.CANDIDATES] et [com.programmesport.visual.rig3d.Motions3D.CANDIDATES]
 * (pas dans `ALL` / `Guides.IDS` — admission Codex). Guides JSON avec consignes mesurables (`check`) et faute
 * dessinable (`fault`) ; l'audit 2D des candidats s'applique.
 *
 * Géométrie reprise des planches auteur (`poses2027/leg_press.json`, `poses2027/lat_pulldown.json`) : presse à 45°, dos
 * et bassin au dossier, genoux de souples à ≈ 90° ; tirage assis, cuisses sous les cales, buste à peine incliné, barre
 * de bras tendus au haut de la poitrine. SYNTHESIS_UNREVIEWED — non relu professionnellement.
 */
private const val FLOOR = 930f

/** Flexion de charnière → distance racine–extrémité de deux os (cosinus de l'angle intérieur). */
private fun chord(flexDeg: Float, l1: Float, l2: Float): Float {
    val inner = deg(180f - flexDeg)
    return sqrt(l1 * l1 + l2 * l2 - 2 * l1 * l2 * cos(inner))
}

// ─── leg_press ───────────────────────────────────────────────────────────────

object LegPress : ExerciseMotion {
    override val exerciseId = "leg_press"
    override val nameFr = "Presse à cuisses 45°"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "plateau"
    override val floorY = FLOOR
    override val phases = listOf(
        Phase(0f, "Départ", "Dos et bassin au dossier, jambes presque allongées sans verrouiller."),
        Phase(0.5f, "Descente", "Le plateau descend sur sa glissière, genoux dans l'axe des pieds."),
        Phase(1f, "Bas", "Genoux pliés jusqu'à la limite où le bassin reste posé."),
    )

    /** Hanche posée sur l'assise ; dossier incliné de 45° (tronc à 135° de l'horizontale, vers l'arrière). */
    val hip = Vec(330f, 700f)
    val trunk = deg(-135f)
    /** Glissière à 45° vers le haut et l'avant ; la cheville la suit, dans l'axe de la hanche. */
    val rail: Vec = Vec.dir(deg(-45f))
    /** Pointes vers le haut du plateau ; la sole est plaquée sur le plateau (sa normale est la glissière). */
    val foot = deg(-135f)
    /** Genoux souples en haut (≤ 20° : la planche auteur dit « sans verrouiller »), ≈ 90° en bas. */
    const val TOP_KNEE = 22f
    const val BOTTOM_KNEE = 90f
    /** Poignées latérales de l'assise, tenues mains basses. */
    val handle = hip + Vec(26f, -6f)

    /**
     * Pieds placés un peu haut sur le plateau (vers le haut de la sole) : la cheville reste sous 45° de flexion dorsale en
     * bas ; placés dans l'axe de la hanche, elle atteignait 48° (relevé moteur 3D, « pieds trop bas »).
     */
    const val FEET_HIGH = 30f

    fun ankleAt(phase: Float): Vec {
        val d = chord(lerp(TOP_KNEE, BOTTOM_KNEE, ease(phase)), Bones.THIGH, Bones.SHANK)
        return hip + Vec.dir(foot) * FEET_HIGH + rail * sqrt(d * d - FEET_HIGH * FEET_HIGH)
    }
    /** Plateau : sous la sole, dans le plan perpendiculaire à la glissière. */
    fun platformAt(phase: Float): Vec = ankleAt(phase) + rail * Bones.ANKLE_HEIGHT

    override fun sagittal(phase: Float): Pose = solvePose(
        hip = hip, trunk = trunk, neck = trunk + deg(18f), head = trunk + deg(30f),
        ankle = ankleAt(phase), footAngle = foot, knee = { -it.y },
        wrist = handle, handAngle = null, elbow = { it.y },
    )


    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Bassin qui décolle / s'arrondit : hanche avance sur la glissière, tronc se plie vers les cuisses.
        FaultKind.ROUNDED_BACK -> {
            val lifted = hip + rail * 55f
            val rounded = trunk - deg(28f)
            solvePose(
                hip = lifted, trunk = rounded, neck = rounded + deg(28f), head = rounded + deg(42f),
                ankle = ankleAt(phase), footAngle = foot, knee = { -it.y },
                wrist = handle + rail * 55f, handAngle = null, elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.ankle(Near.NEAR) + rail * Bones.ANKLE_HEIGHT
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(hip.x, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 60f, 960f, c, ops)
        val axis = Vec.dir(trunk); val back = axis.rot(deg(-90f))
        // Dossier : un pan le long du dos, à une demi-épaisseur de tronc derrière l'axe ; assise sous le bassin.
        val backC = hip + axis * 150f + back * 70f
        ops += DrawOp.FillPath(Smooth.roundRect(backC, 330f, 40f, 12f, trunk), Fill.Solid(c.pad.second))
        ops += DrawOp.FillPath(Smooth.roundRect(hip + Vec(10f, 62f), 170f, 34f, 10f), Fill.Solid(c.pad.second))
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(hip.x - 20f, (hip.y + 79f + FLOOR) / 2), 26f, FLOOR - hip.y - 79f, 4f), Fill.Solid(c.frame))
        // Glissière : de sous l'assise au-delà du haut de course.
        val a = platformAt(1f) - rail * 60f; val b = platformAt(0f) + rail * 120f
        ops += DrawOp.StrokePath(Smooth.lines(listOf(listOf(a, b)))!!, c.frame, 10f, 0.9f)
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(b.x, (b.y + FLOOR) / 2), 18f, FLOOR - b.y, 4f), Fill.Solid(c.frame), 0.8f)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        // Plateau perpendiculaire à la glissière, sous les soles.
        val pc = tracked(pose) + Vec.dir(foot) * 36f + rail * 10f
        ops += DrawOp.FillPath(Smooth.roundRect(pc, 230f, 20f, 6f, foot), Fill.Solid(c.frame), alpha)
    }
}

// ─── lat_pulldown ────────────────────────────────────────────────────────────

object LatPulldown : ExerciseMotion {
    override val exerciseId = "lat_pulldown"
    override val nameFr = "Tirage vertical"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "barre"
    override val floorY = FLOOR
    override val phases = listOf(
        Phase(0f, "Bras hauts", "Bras allongés, omoplates déjà un peu basses, cuisses sous les cales."),
        Phase(0.5f, "Tirage", "Barre vers la poitrine, devant le visage, coudes vers le bas."),
        Phase(1f, "Bas", "Barre au haut de la poitrine, buste à peine incliné."),
    )

    /** Pieds à plat, tibias verticaux, cuisses horizontales : l'assise est réglée à la personne. */
    val ankle = Vec(656f, FLOOR - Bones.ANKLE_HEIGHT)
    val hip = Vec(ankle.x - Bones.THIGH, ankle.y - Bones.SHANK)
    /** Haut de l'assise : sous l'ischion, à une demi-épaisseur de cuisse sous l'axe de la hanche. */
    val seatTop = hip.y + 44f
    /** Buste : 8° en arrière bras hauts, 15° en bas (la planche : « un léger angle suffit »). */
    fun trunkAt(phase: Float) = deg(-90f - lerp(8f, 15f, ease(phase)))
    /** Cale de cuisse : rouleau posé sur la cuisse proche du genou. */
    const val PAD_AT = 0.82f
    /** Rayon du dessus de la cuisse à la cale (enveloppe du gréement : 44 → 28 de la hanche au genou). */
    val thighTop = 44f + (28f - 44f) * PAD_AT
    val pad = hip + Vec(Bones.THIGH * PAD_AT, -(thighTop + MachineKit2027.PAD_R))
    /** Poulie haute, à l'aplomb de la barre tenue bras tendus. */
    val pulley = Vec(hip.x + 40f, -40f)

    private fun shoulder(trunk: Float): Vec {
        val axis = Vec.dir(trunk)
        return hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
    }

    /** Poignets : bras tendus au-dessus de l'épaule, puis la barre devant le haut de la poitrine. */
    fun wristAt(phase: Float): Vec {
        val t = trunkAt(phase); val sh = shoulder(t); val axis = Vec.dir(t); val front = axis.rot(deg(90f))
        val top = Vec(sh.x + 30f, sh.y - (Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK) * 0.99f)
        val bottom = sh + front * 85f - axis * 30f
        return lerp(top, bottom, ease(phase))
    }

    override fun sagittal(phase: Float): Pose {
        val t = trunkAt(phase)
        return solvePose(
            hip = hip, trunk = t, neck = t + deg(lerp(0f, -4f, ease(phase))), head = t + deg(lerp(-4f, -8f, ease(phase))),
            ankle = ankle, footAngle = 0f, knee = { -it.y },
            wrist = wristAt(phase), handAngle = null, elbow = { it.y },
        )
    }

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Grand basculement arrière (élan du buste) : tronc trop incliné, barre tirée avec le corps.
        FaultKind.TORSO_COLLAPSE -> {
            val t = deg(-90f - lerp(28f, 48f, ease(phase)))
            val sh = shoulder(t); val axis = Vec.dir(t); val front = axis.rot(deg(90f))
            // Poignets un peu plus bas / avant : l'élan « arrache » la barre.
            val w = sh + front * 110f - axis * 20f
            solvePose(
                hip = hip, trunk = t, neck = t + deg(-12f), head = t + deg(-18f),
                ankle = ankle, footAngle = 0f, knee = { -it.y },
                wrist = w, handAngle = null, elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR) - Vec(0f, 18f)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> tracked(pose)
        Anchor.FLOOR -> Vec(ankle.x + 32f, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 120f, 900f, c, ops)
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(hip.x + 10f, seatTop + 14f), 190f, 28f, 10f), Fill.Solid(c.pad.second))
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(hip.x, (seatTop + 28f + FLOOR) / 2), 26f, FLOOR - seatTop - 28f, 4f), Fill.Solid(c.frame))
        // Colonne derrière la personne, poulie haute sur sa potence, cale de cuisse sur son bras.
        val column = hip.x - 170f
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(column, (pulley.y + FLOOR) / 2), 30f, FLOOR - pulley.y, 4f), Fill.Solid(c.frame), 0.85f)
        ops += DrawOp.StrokePath(Smooth.lines(listOf(listOf(Vec(column, pulley.y - 20f), pulley + Vec(0f, -20f))))!!, c.frame, 12f, 0.85f)
        ops += DrawOp.FillPath(Smooth.circle(pulley, 20f), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(Smooth.circle(pad, MachineKit2027.PAD_R), Fill.Solid(c.pad.second))
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        ops += DrawOp.StrokePath(Smooth.lines(listOf(listOf(pulley, tracked(pose))))!!, c.ink, 2f, 0.7f * alpha)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        ops += DrawOp.FillPath(Smooth.circle(tracked(pose), 9f), Fill.Solid(c.chrome.second), alpha)
    }
}

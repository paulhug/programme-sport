package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mouvements L-CL-51 — lot 6 des guides animés : `db_press`, `good_morning`, `triceps_pushdown`.
 * Deux reprises du lot 5 (`bird_dog`, `db_lunge`) ont été reprises dans `Lcl49GuideMotions.kt` :
 * elles n'ajoutent rien ici.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L51_FLOOR = 930f

// ─── db_press : développé haltères debout ─────────────────────────────────────

/**
 * Développé aux haltères debout : l'avant-bras reste vertical, le bras monte de la hauteur des
 * épaules jusqu'au-dessus de la tête. Le coude est porté par l'épaule, l'avant-bras par le coude.
 */
object DbPress : ExerciseMotion {
    override val exerciseId = "db_press"
    override val nameFr = "Développé haltères debout"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.SHOULDER
    override val trackedFr = "haltère"
    override val floorY = L51_FLOOR

    private val ankle = Vec(560f, L51_FLOOR - Bones.ANKLE_HEIGHT)
    private val hip = Vec(540f, ankle.y - STRAIGHT_LEG)
    private val trunk = deg(-90f)

    override val phases = listOf(
        Phase(0f, "Départ", "Haltères à hauteur d'épaule, avant-bras verticaux, gainage."),
        Phase(0.35f, "Montée", "Les haltères montent, la tête passe entre les bras."),
        Phase(0.7f, "Au-dessus", "Les bras sont tendus au-dessus de la tête."),
        Phase(1f, "Descente", "Les haltères redescendent à hauteur d'épaule."),
    )

    private fun solve(phase: Float, armDeg: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // La phase 0.7 est le sommet ; la phase 1 ramene au depart.
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Même construction que le développé militaire (L-CL-37) : le rack est devant les
        // épaules, le verrouillage au-dessus de la tête, et le bras se raccourcit au rack —
        // sans cela le coude n'a pas de position stable.
        val start = shoulder + axis.rot(deg(90f)) * 28f + Vec(0f, -10f)
        val lock = if (armDeg.isNaN()) Vec(shoulder.x + 6f, shoulder.y - (Bones.UPPER_ARM + Bones.FOREARM - 2f))
        else Vec(shoulder.x + 6f, shoulder.y - (Bones.UPPER_ARM + Bones.FOREARM - 90f))
        val hand = lerp(start, lock, t)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = hand + Vec(0f, 18f), handAngle = null, elbow = { it.x },
            armScale = lerp(0.78f, 1f, t),
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste se couche en arriere pour aider la poussee.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-104f), neck = deg(-100f), head = deg(-98f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Les coudes s'ecartent sur le cote.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR) + Vec(90f, 0f), handAngle = deg(90f), elbow = { it.y + 40f },
            )
        }
        // Demi-repetition : les halteres s'arretent a mi-course.
        FaultKind.HALF_REP_PULL -> solve(phase, armDeg = 45f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L51_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L51_FLOOR, 60f, 900f, c, ops)
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val h = HeldPlacement("dumbbell", pose.wrist(Near.FAR), deg(90f), far = true, grip = "neutral")
        EquipmentKit2027.held(h, front = false, c = c, alpha = alpha, ops = ops)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val h = HeldPlacement("dumbbell", pose.wrist(Near.NEAR), deg(90f), far = false, grip = "neutral")
        EquipmentKit2027.held(h, front = true, c = c, alpha = alpha, ops = ops, head = pose.headPivot)
    }
}

// ─── good_morning : inclinaison du buste barre sur le dos ───────────────────

/**
 * Inclinaison du buste avec la barre sur les épaules : le bassin recule, le buste descend devant,
 * le dos reste plat. La barre est dessinée sur les épaules.
 */
object GoodMorning : ExerciseMotion {
    override val exerciseId = "good_morning"
    override val nameFr = "Inclinaison du buste à la barre"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "barre"
    override val floorY = L51_FLOOR

    private val ankle = Vec(560f, L51_FLOOR - Bones.ANKLE_HEIGHT)
    private const val BACK_SET = 104f

    override val phases = listOf(
        Phase(0f, "Debout", "Barre sur les trapèzes, buste vertical, pieds stables."),
        Phase(0.4f, "Descente", "Le bassin recule, le buste descend devant."),
        Phase(0.75f, "Incliné", "Le tronc est incliné, le dos plat, les genoux souples."),
        Phase(1f, "Remontée", "Les hanches repoussent le buste à la verticale."),
    )

    private fun solve(phase: Float, trunkDeg: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Le bas est a 0.75 ; la phase 1 ramene debout.
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val trunk = if (trunkDeg.isNaN()) deg(lerp(-90f, -50f, t)) else deg(trunkDeg)
        val hip = Vec(ankle.x - BACK_SET * t, ankle.y - STRAIGHT_LEG + 24f * t)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Les mains tiennent la barre sur les trapèzes.
        val wrist = shoulder + Vec.dir(trunk + 180f) * (Bones.UPPER_ARM + Bones.FOREARM - 20f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(3f), head = trunk + deg(5f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le dos s'arrondit : la charniere se fait dans le bas du dos.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-30f), neck = deg(-22f), head = deg(-18f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Le buste descend tout droit, les hanches ne reculent pas.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            val axis = Vec.dir(base.trunk)
            val shoulder = base.hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
            solvePose(
                hip = base.hip + Vec(BACK_SET, 0f), trunk = base.trunk, neck = base.trunk + deg(3f), head = base.trunk + deg(5f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = shoulder + Vec.dir(base.trunk + 180f) * (Bones.UPPER_ARM + Bones.FOREARM - 20f),
                handAngle = deg(90f), elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> {
            val axis = Vec.dir(pose.trunk)
            pose.hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        }
        Anchor.FLOOR -> Vec(ankle.x + 32f, L51_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L51_FLOOR, 60f, 900f, c, ops)
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val axis = Vec.dir(pose.trunk)
        val bar = pose.hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val h = HeldPlacement("barbell", bar, 0f, far = false, grip = "pronation", pad = true)
        EquipmentKit2027.held(h, front = false, c = c, alpha = alpha, ops = ops)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val axis = Vec.dir(pose.trunk)
        val bar = pose.hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val h = HeldPlacement("barbell", bar, 0f, far = false, grip = "pronation", pad = true)
        EquipmentKit2027.held(h, front = true, c = c, alpha = alpha, ops = ops, head = pose.headPivot)
    }
}

// ─── triceps_pushdown : extension des triceps à la poulie ───────────────────

/**
 * Extension des triceps à la poulie : les coudes restent au buste, l'avant-bras pivote de
 * l'horizontale vers le bas, la poignée descend devant le corps jusqu'aux cuisses.
 */
object TricepsPushdown : ExerciseMotion {
    override val exerciseId = "triceps_pushdown"
    override val nameFr = "Extension des triceps à la poulie"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "poignée"
    override val floorY = L51_FLOOR

    private val ankle = Vec(560f, L51_FLOOR - Bones.ANKLE_HEIGHT)
    private val hip = Vec(540f, ankle.y - STRAIGHT_LEG)
    private val trunk = deg(-90f)

    override val phases = listOf(
        Phase(0f, "Départ", "Poignée à hauteur de poitrine, coudes au buste."),
        Phase(0.35f, "Extension", "Les coudes se tendent, la poignée descend."),
        Phase(0.7f, "Bas", "Coudes tendus, poignée à hauteur des cuisses."),
        Phase(1f, "Retour", "Les avant-bras remontent, les coudes restent au buste."),
    )

    private fun solve(phase: Float, foreDeg: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // La phase 0.7 est le bas ; la phase 1 ramene au depart.
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        // Angle de l'avant-bras : 0° (devant) → +90° (vers le bas).
        val fore = if (foreDeg.isNaN()) deg(lerp(0f, 90f, t)) else deg(foreDeg)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Le coude pend le long du buste.
        val elbowPt = shoulder + Vec(0f, Bones.UPPER_ARM)
        val wrist = elbowPt + Vec.dir(fore) * (Bones.FOREARM - 15f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les coudes s'ecartent sur le cote.
        FaultKind.KIPPING -> solve(phase).let { base ->
            val axis = Vec.dir(trunk)
            val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
            val elbowPt = shoulder + Vec(0f, Bones.UPPER_ARM)
            solvePose(
                hip = base.hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = elbowPt + Vec(120f, 60f), handAngle = deg(90f), elbow = { it.y - 40f },
            )
        }
        // Le buste se penche en arriere.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-104f), neck = deg(-100f), head = deg(-98f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Extension partielle : la poignee s'arrete a mi-course.
        FaultKind.HALF_REP_PULL -> solve(phase, foreDeg = 45f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L51_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L51_FLOOR, 60f, 900f, c, ops)
    }
}

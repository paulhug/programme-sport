package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-50 — lot 5 des guides animés : `bar_curl`, `biceps_curl`, `box_squat`,
 * `front_raise`. Chaque mouvement reprend le modèle du même type (curl à la barre, curl aux
 * haltères, squat sur boîte, élévation frontale) et en change la géométrie propre à l'exercice.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L50_FLOOR = 930f

// ─── bar_curl : curl biceps à la barre ───────────────────────────────────────

/**
 * Curl debout à la barre : le haut du bras reste vertical, l'avant-bras pivote de la position
 * basse (barre devant les cuisses) à la position haute (barre devant les épaules).
 */
object BarCurl : ExerciseMotion {
    override val exerciseId = "bar_curl"
    override val nameFr = "Curl biceps à la barre"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "barre"
    override val floorY = L50_FLOOR

    private val ankle = Vec(560f, L50_FLOOR - Bones.ANKLE_HEIGHT)
    private val hip = Vec(540f, ankle.y - STRAIGHT_LEG)
    private val trunk = deg(-90f)
    /** Longueur de bras : la barre ne touche jamais l'avant-bras. */
    private val armReach = Bones.UPPER_ARM + Bones.FOREARM - 6f

    override val phases = listOf(
        Phase(0f, "Départ", "Barre devant les cuisses, bras tendus, coudes au corps."),
        Phase(0.35f, "Montée", "Les coudes plient, la barre monte devant le corps."),
        Phase(0.7f, "Haut", "Avant-bras presque verticaux, barre devant les épaules."),
        Phase(1f, "Descente", "La barre redescend lentement devant les cuisses."),
    )

    /** Angle de l'avant-bras : -88° (bras tendus) → +22° (barre haute). */
    private fun solve(phase: Float, forearmDeg: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // La phase 0.7 est le sommet de la montee ; la phase 1 ramene au depart.
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        val fore = if (forearmDeg.isNaN()) deg(lerp(88f, -22f, t)) else deg(forearmDeg)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Le coude reste sous l'épaule ; l'avant-bras pivote autour du coude.
        val elbowPt = shoulder + Vec(0f, Bones.UPPER_ARM)
        val wrist = elbowPt + Vec.dir(fore) * (Bones.FOREARM - 18f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = fore, elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les coudes partent en avant : la barre s'éloigne des cuisses.
        FaultKind.BAR_AWAY_FROM_LEGS -> solve(phase).let { base ->
            val axis = Vec.dir(trunk)
            val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
            val wrist = base.wrist(Near.NEAR) + Vec(70f, 0f)
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = wrist, handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Le buste part en arrière pour aider la montée.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = hip, trunk = deg(-104f), neck = deg(-100f), head = deg(-98f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Demi-répétition : la barre s'arrête à mi-hauteur.
        FaultKind.HALF_REP_PULL -> solve(phase, forearmDeg = -32f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L50_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L50_FLOOR, 60f, 900f, c, ops)
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val h = HeldPlacement("barbell", pose.wrist(Near.NEAR), 0f, far = false, grip = "pronation", pad = true)
        EquipmentKit2027.held(h, front = false, c = c, alpha = alpha, ops = ops)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val h = HeldPlacement("barbell", pose.wrist(Near.NEAR), 0f, far = false, grip = "pronation", pad = true)
        EquipmentKit2027.held(h, front = true, c = c, alpha = alpha, ops = ops, head = pose.headPivot)
    }
}

// ─── biceps_curl : curl aux haltères ─────────────────────────────────────────

/**
 * Même cinématique que le curl à la barre, avec un haltère par main : la charge est dessinée
 * aux deux extrémités du corps, la trajectoire du poignet est identique.
 */
object BicepsCurl : ExerciseMotion {
    override val exerciseId = "biceps_curl"
    override val nameFr = "Flexion des coudes avec haltères"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haltère"
    override val floorY = L50_FLOOR

    private val ankle = Vec(560f, L50_FLOOR - Bones.ANKLE_HEIGHT)
    private val hip = Vec(540f, ankle.y - STRAIGHT_LEG)
    private val trunk = deg(-90f)
    private val armReach = Bones.UPPER_ARM + Bones.FOREARM - 6f

    override val phases = listOf(
        Phase(0f, "Départ", "Haltères le long du corps, bras tendus, coudes au buste."),
        Phase(0.35f, "Montée", "Les coudes plient, les haltères montent devant."),
        Phase(0.7f, "Haut", "Avant-bras presque verticaux, haltères devant les épaules."),
        Phase(1f, "Descente", "Les haltères redescendent lentement le long du corps."),
    )

    private fun solve(phase: Float, forearmDeg: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // La phase 0.7 est le sommet de la montee ; la phase 1 ramene au depart.
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        val fore = if (forearmDeg.isNaN()) deg(lerp(88f, -22f, t)) else deg(forearmDeg)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val elbowPt = shoulder + Vec(0f, Bones.UPPER_ARM)
        val wrist = elbowPt + Vec.dir(fore) * (Bones.FOREARM - 18f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = fore, elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.BAR_AWAY_FROM_LEGS -> solve(phase).let { base ->
            val axis = Vec.dir(trunk)
            val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
            val wrist = base.wrist(Near.NEAR) + Vec(70f, 0f)
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = wrist, handAngle = deg(90f), elbow = { it.y },
            )
        }
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = hip, trunk = deg(-104f), neck = deg(-100f), head = deg(-98f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        FaultKind.HALF_REP_PULL -> solve(phase, forearmDeg = -32f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L50_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L50_FLOOR, 60f, 900f, c, ops)
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val h = HeldPlacement("dumbbell", pose.wrist(Near.FAR), deg(90f), far = true, grip = "pronation")
        EquipmentKit2027.held(h, front = false, c = c, alpha = alpha, ops = ops)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val h = HeldPlacement("dumbbell", pose.wrist(Near.NEAR), deg(90f), far = false, grip = "pronation")
        EquipmentKit2027.held(h, front = true, c = c, alpha = alpha, ops = ops, head = pose.headPivot)
    }
}

// ─── box_squat : squat sur boîte ─────────────────────────────────────────────

/**
 * Squate sur une boîte : le bassin descend jusqu'à la hauteur de la boîte, le buste reste
 * vertical, les talons au sol. La boîte est dessinée derrière le corps.
 */
object BoxSquat : ExerciseMotion {
    override val exerciseId = "box_squat"
    override val nameFr = "Squate sur boîte"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "bassin"
    override val floorY = L50_FLOOR

    private val ankle = Vec(540f, L50_FLOOR - Bones.ANKLE_HEIGHT)
    private val midfoot = ankle.x + 32f
    /** Hauteur de la boîte : 45 cm, à hauteur de mollet. */
    private val boxTop = L50_FLOOR - 250f
    private val boxX0 = 250f
    private val boxX1 = 430f
    /** Profondeur : le bassin descend à 60 unités au-dessus des genoux. */
    private const val PELVIS_ABOVE_KNEE = 60f
    private const val SHIN_TILT_DEG = 40f

    private val bottomHip: Vec = run {
        val t = deg(SHIN_TILT_DEG)
        val knee = ankle + Vec(Bones.SHANK * sin(t), -Bones.SHANK * cos(t))
        Vec(knee.x - sqrt(Bones.THIGH * Bones.THIGH - PELVIS_ABOVE_KNEE * PELVIS_ABOVE_KNEE), knee.y - PELVIS_ABOVE_KNEE)
    }
    private val standHipX = midfoot - 30f

    override val phases = listOf(
        Phase(0f, "Debout", "Pieds à largeur d'épaules, buste vertical, boîte derrière."),
        Phase(0.4f, "Descente", "Les hanches reculent, le buste reste droit."),
        Phase(0.75f, "Sur la boîte", "Le bassin touche la boîte, la poitrine reste ouverte."),
        Phase(1f, "Remontée", "Poussée dans les talons, le buste se redresse."),
    )

    private fun hipAt(p: Float): Vec {
        val x = lerp(standHipX, bottomHip.x, p)
        val standY = ankle.y - sqrt(STRAIGHT_LEG * STRAIGHT_LEG - (ankle.x - x).let { it * it }.coerceAtMost(STRAIGHT_LEG * STRAIGHT_LEG - 1f))
        return Vec(x, lerp(standY, bottomHip.y, p))
    }

    private fun solve(phase: Float, hipOverride: Vec? = null): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Le bas est a 0.75 ; la phase 1 ramene debout.
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val hip = hipOverride ?: hipAt(t)
        val trunk = deg(lerp(-90f, -80f, t))
        val axis = Vec.dir(trunk)
        // Les bras restent le long du corps, comme sur la version sans charge.
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val wrist = shoulder + Vec(0f, 292f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste plonge en avant.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-58f), neck = deg(-54f), head = deg(-52f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Les talons décollent.
        FaultKind.HEELS_UP -> solve(phase).let { base ->
            val a = deg(34f)
            val lifted = ankle + Vec(0f, 40f)
            solvePose(
                hip = base.hip + Vec(-30f, 30f), trunk = base.trunk, neck = base.trunk + deg(2f), head = base.trunk + deg(4f),
                ankle = lifted, footAngle = a, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // On s'assied en arrière sur la boîte, le dos s'arrondit.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(-40f, -30f), trunk = deg(-70f), neck = deg(-64f), head = deg(-60f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BENCH -> Vec((boxX0 + boxX1) / 2f, boxTop)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L50_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L50_FLOOR, 60f, 900f, c, ops)
        val sp = SupportPlacement("bench", boxX0, boxX1, boxTop, across = true)
        EquipmentKit2027.support(sp, front = false, frameTop = 40f, c = c, ops = ops)
    }
}

// ─── front_raise : élévation frontale ────────────────────────────────────────

/**
 * Élévation frontale des bras : les deux bras montent devant le corps jusqu'à l'horizontale,
 * les coudes restent tendus, les épaules ne montent pas.
 */
object FrontRaise : ExerciseMotion {
    override val exerciseId = "front_raise"
    override val nameFr = "Élévation frontale"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.SHOULDER
    override val trackedFr = "haltère"
    override val floorY = L50_FLOOR

    private val ankle = Vec(560f, L50_FLOOR - Bones.ANKLE_HEIGHT)
    private val hip = Vec(540f, ankle.y - STRAIGHT_LEG)
    private val trunk = deg(-90f)
    private val armReach = Bones.UPPER_ARM + Bones.FOREARM - 6f

    override val phases = listOf(
        Phase(0f, "Départ", "Haltères devant les cuisses, bras tendus."),
        Phase(0.35f, "Montée", "Les bras montent devant le corps, coudes tendus."),
        Phase(0.7f, "Horizontale", "Les bras sont à l'horizontale, les épaules basses."),
        Phase(1f, "Descente", "Les bras redescendent le long du corps."),
    )

    private fun solve(phase: Float, armDeg: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // La phase 0.7 est le sommet de la montee ; la phase 1 ramene au depart.
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        val ang = if (armDeg.isNaN()) deg(lerp(84f, 0f, t)) else deg(armDeg)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Bras tendu : le poignet est sur le rayon de l'epaule, le coude suit la ligne.
        val wrist = shoulder + Vec.dir(ang) * (Bones.UPPER_ARM + Bones.FOREARM - 3f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = ang, elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le menton monte : on lève la tête au lieu de monter les bras.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = trunk, neck = trunk - deg(26f), head = trunk - deg(46f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Le buste se couche en arrière.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-102f), neck = deg(-98f), head = deg(-96f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Élan des jambes.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(-46f, -20f), trunk = deg(-96f), neck = deg(-92f), head = deg(-90f),
                ankle = ankle, footAngle = 0f, knee = { it.x - 20f },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L50_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L50_FLOOR, 60f, 900f, c, ops)
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val h = HeldPlacement("dumbbell", pose.wrist(Near.FAR), deg(90f), far = true, grip = "pronation")
        EquipmentKit2027.held(h, front = false, c = c, alpha = alpha, ops = ops)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val h = HeldPlacement("dumbbell", pose.wrist(Near.NEAR), deg(90f), far = false, grip = "pronation")
        EquipmentKit2027.held(h, front = true, c = c, alpha = alpha, ops = ops, head = pose.headPivot)
    }
}

// ─── hip_hinge : charnière de hanche ─────────────────────────────────────────

/**
 * Charnière de hanche debout : le buste penche en avant pendant que les hanches reculent, le
 * dos reste plat et les genoux restent souples. Aucun appui extérieur : la charge est dans les
 * mains ou sur les épaules.
 */
object HipHinge : ExerciseMotion {
    override val exerciseId = "hip_hinge"
    override val nameFr = "Charnière de hanche"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L50_FLOOR

    private val ankle = Vec(560f, L50_FLOOR - Bones.ANKLE_HEIGHT)
    private const val BACK_SET = 96f

    override val phases = listOf(
        Phase(0f, "Debout", "Buste vertical, charge en main, pieds à largeur de hanches."),
        Phase(0.4f, "Descente", "Le buste penche en avant, les hanches reculent."),
        Phase(0.75f, "Bas", "Le tronc est incliné, le dos plat, les genoux souples."),
        Phase(1f, "Remontée", "Les hanches repoussent le buste à la verticale."),
    )

    /** Angle du buste : -90° (debout) → -46° (incliné). */
    private fun solve(phase: Float, trunkDeg: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Le bas est a 0.75 ; la phase 1 ramene debout.
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val trunk = if (trunkDeg.isNaN()) deg(lerp(-90f, -46f, t)) else deg(trunkDeg)
        // Les hanches reculent à mesure que le buste descend.
        val hip = Vec(ankle.x - BACK_SET * t, ankle.y - STRAIGHT_LEG + 26f * t)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Les bras pendent le long du buste.
        val wrist = shoulder + Vec.dir(trunk + 180f) * (Bones.UPPER_ARM + Bones.FOREARM - 10f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(3f), head = trunk + deg(5f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le dos s'arrondit : la charnière se fait dans le bas du dos.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-28f), neck = deg(-20f), head = deg(-16f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Le buste descend tout droit, les hanches ne reculent pas.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            val axis = Vec.dir(base.trunk)
            val shoulder = base.hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
            solvePose(
                hip = base.hip + Vec(96f, 0f), trunk = base.trunk, neck = base.trunk + deg(3f), head = base.trunk + deg(5f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = shoulder + Vec.dir(base.trunk + 180f) * (Bones.UPPER_ARM + Bones.FOREARM - 10f),
                handAngle = deg(90f), elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(ankle.x + 32f, L50_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L50_FLOOR, 60f, 900f, c, ops)
    }
}

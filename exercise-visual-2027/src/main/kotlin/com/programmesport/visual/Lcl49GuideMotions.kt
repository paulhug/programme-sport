package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-49 — lot 4 des guides animés : `calf`, `arnold_press`, `bird_dog`, `db_lunge`,
 * `diamond_pushup`. Chaque mouvement reprend le modèle du même type (montée sur pointes, développé
 * militaire, marche quadrupédique, fente, pompe) et en change la géométrie propre à l'exercice.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L49_FLOOR = 930f

// ─── calf : montée sur pointes ───────────────────────────────────────────────

/**
 * Élévation du mollet : appui sur l'avant-pied, le talon se décolle, le corps monte de quelques
 * centimètres. La cheville reste en flexion plantaire, le buste vertical.
 */
object Calf : ExerciseMotion {
    override val exerciseId = "calf"
    override val nameFr = "Élévation du mollet"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "talon"
    override val floorY = L49_FLOOR
    override val farOffset = Vec(9f, -5f)

    /** Angle plantaire du pied : 0° (à plat) → 52° (sur la pointe). */
    private const val TOP_DEG = 52f
    private const val BOTTOM_DEG = 0f
    /** Hauteur du talon décollé : ≈ 7 cm. */
    private const val RISE = 72f

    override val phases = listOf(
        Phase(0f, "Appuis à plat", "Pied à plat, buste vertical, poids réparti."),
        Phase(0.35f, "Montée", "Pousse dans l'avant-pied, le talon se décolle."),
        Phase(0.7f, "Haut", "Le talon est au plus haut, la cheville en flexion plantaire."),
        Phase(1f, "Retour", "Le talon redescend doucement jusqu'au sol."),
    )

    private fun solve(phase: Float, heelUp: Float = 0f): Pose {
        val p = ease(phase.coerceIn(0f, 1f))
        // La montée puis la descente : le talon monte et redescend.
        val t = if (p <= 0.6f) ease(p / 0.6f) else ease((1f - p) / 0.4f)
        val rise = RISE * t
        val ang = deg(lerp(BOTTOM_DEG, TOP_DEG, t))
        val footAngle = ang + heelUp
        // L'avant-pied reste au sol : la cheville monte avec le talon.
        val ball = Vec(560f, L49_FLOOR)
        val f = Vec.dir(footAngle)
        val n = f.rot(deg(90f))
        val ankle = ball - f * 72f - n * Bones.ANKLE_HEIGHT
        val hipY = L49_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG - rise * 0.35f
        val hip = Vec(548f, hipY)
        val trunk = deg(-90f)
        val wrist = hip + Vec(16f, 250f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(3f), head = trunk + deg(6f),
            ankle = ankle, footAngle = footAngle, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { -it.y },
            farOffset = farOffset,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Cheville qui s'enroule vers l'extérieur au lieu de pousser droit.
        FaultKind.FEET_UNSTABLE -> solve(phase, heelUp = deg(14f))
        // Buste qui part en avant au lieu de rester vertical.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-76f), neck = deg(-72f), head = deg(-70f),
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR),
                knee = { it.x }, wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { -it.y },
                farOffset = farOffset,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.ankle(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(560f, L49_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(L49_FLOOR, 120f, 920f, c, ops)
}

// ─── arnold_press : développé aux haltères ────────────────────────────────────

/**
 * Développé aux haltères « Arnold » : les haltères partent devant les épaules, les avant-bras
 * verticaux, puis les mains s'ouvrent en même temps que les bras montent.
 */
object ArnoldPress : ExerciseMotion {
    override val exerciseId = "arnold_press"
    override val nameFr = "Développé haltères Arnold"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haltère"
    override val floorY = L49_FLOOR

    private val ankle = Vec(520f, L49_FLOOR - Bones.ANKLE_HEIGHT)
    /** Portée bras tendus au-dessus de la tête. */
    private val lockoutReach = Bones.UPPER_ARM + Bones.FOREARM - 2f

    override val phases = listOf(
        Phase(0f, "Départ", "Haltères devant les épaules, avant-bras verticaux, gainage."),
        Phase(0.35f, "Montée", "Les bras montent et les mains s'ouvrent."),
        Phase(0.7f, "Au-dessus du front", "La tête passe entre les bras."),
        Phase(1f, "Verrouillage", "Bras tendus au-dessus de la tête, bassin neutre."),
    )

    private fun solve(phase: Float, shrug: Float = 0f): Pose {
        val p = ease(phase.coerceIn(0f, 1f))
        val trunk = deg(lerp(-90f, -88f, p))
        val axis = Vec.dir(trunk)
        val shoulder = hipForShoulder(Vec(538f, L49_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG), trunk) +
            axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Au départ, les haltères sont devant les épaules ; en haut, au-dessus de la tête.
        // Les haltères partent devant les épaules : la main est à 215 de l'épaule, l'avant-bras
        // vertical donne un coude à 90° de flexion (la borne du gréement est 150°).
        val start = shoulder + axis.rot(deg(90f)) * 215f
        val lock = Vec(shoulder.x + 10f, shoulder.y - lockoutReach - 14f)
        val hand = lerp(start, lock, p)
        val wrist = hand + Vec(0f, 18f)
        return solvePose(
            hip = Vec(538f, L49_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG),
            trunk = trunk, neck = trunk + deg(lerp(4f, 2f, p)), head = trunk + deg(lerp(6f, 2f, p)),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = null, elbow = { it.x },
            armScale = 1f,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Élan des jambes : le buste part en arrière.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-104f), neck = deg(-100f), head = deg(-98f),
                ankle = base.ankle(Near.NEAR), footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = null, elbow = { it.x },
            )
        }
        // Épaules haussées.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(38f), head = base.trunk + deg(54f),
                ankle = base.ankle(Near.NEAR), footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = null, elbow = { it.x },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR) - Vec(0f, 18f)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> tracked(pose)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L49_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(L49_FLOOR, 160f, 860f, c, ops)
}

// ─── bird_dog :_members en croix ─────────────────────────────────────────────

/**
 * Oiseau-chien : à quatre pattes, un bras et la jambe opposés s'étendent en même temps, le dos
 * reste plat. Même appui quadrupédique que la marche de l'ours, mais l'extension est tenue.
 */
object BirdDog : ExerciseMotion {
    override val exerciseId = "bird_dog"
    override val nameFr = "Oiseau-chien"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L49_FLOOR
    override val farOffset = Vec(10f, -6f)

    private const val STRIDE = 120f
    private const val BASE_X = 470f

    override val phases = listOf(
        Phase(0f, "Quatre appuis", "Mains sous les épaules, genoux sous les hanches, dos plat."),
        Phase(0.5f, "Extension croisée", "Le bras proche et la jambe lointaine s'étendent ensemble."),
        Phase(1f, "Retour", "Les membres reviennent au sol, le dos ne bouge pas."),
    )

    private fun solve(phase: Float, sag: Float = 0f): Pose {
        val p = phase.coerceIn(0f, 1f)
        val e = ease(p)
        // 0 → 1 : le bras proche avance et la jambe lointaine recule (diagonale), puis retour.
        val ext = sin((p * PI).toFloat())
        val hipX = BASE_X
        val hipY = L49_FLOOR - 300f
        val hip = Vec(hipX, hipY + sag)
        val trunk = deg(2f)
        val wrist = Vec(hipX + 210f + 95f * ext, L49_FLOOR - 16f - 10f * ext)
        val ankleNear = Vec(hipX - 95f - 95f * ext, L49_FLOOR - 90f - 60f * ext)
        val ankleFar = Vec(hipX - 95f + 95f * ext, L49_FLOOR - 90f - 60f * ext)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankleNear = ankleNear, ankleFar = ankleFar + FAR,
            footNear = deg(100f), footFar = deg(100f),
            knee = { it.y },
            wristNear = wrist, wristFar = wrist - Vec(95f * ext, 0f) + FAR,
            handNear = 0f, handFar = 0f,
            elbow = { -it.y },
            grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Dos qui s'affaisse pendant l'extension.
        FaultKind.SAGGING_HIPS -> solve(phase, sag = 42f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, L49_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L49_FLOOR, 60f, 940f, c, ops)
        Equipment2027.mat(L49_FLOOR, 80f, 900f, c, ops)
    }
}

// ─── db_lunge : fente arrière aux haltères ────────────────────────────────────

/** Fente arrière aux haltères : même cinématique que la fente arrière, les charges aux bras. */
object DbLunge : ExerciseMotion {
    override val exerciseId = "db_lunge"
    override val nameFr = "Fente arrière aux haltères"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "genou avant"
    override val floorY = L49_FLOOR

    private val frontAnkle = Vec(660f, L49_FLOOR - Bones.ANKLE_HEIGHT)
    private const val BACK_HEEL_RISE_DEG = 68f
    private const val BOTTOM_HIP_BEHIND = 154f
    private const val BOTTOM_HIP_DROP = 212f

    override val phases = listOf(
        Phase(0f, "Départ", "Debout, haltères le long du corps, gainage."),
        Phase(0.35f, "Descente", "Un pas arrière, descente verticale, genou avant dans l'axe."),
        Phase(0.7f, "Bas", "Cuisse avant proche de l'horizontale, genou arrière au-dessus du sol."),
        Phase(1f, "Remontée", "Poussée dans le pied avant, le corps se redresse."),
    )

    private fun backFoot(p: Float): Pair<Vec, Float> {
        // Le pied arriere recule pendant la descente : un pied fixe etait stretched derriere la
        // hanche, ce qui mettait la cuisse arriere hors des bornes du greement.
        val ballX = lerp(frontAnkle.x - 40f, 149f, p)
        val a = deg(BACK_HEEL_RISE_DEG * p)
        val ball = Vec(ballX + 72f, L49_FLOOR)
        return ankleFromBall(ball, a) to a
    }

    private fun solve(phase: Float, trunkExtra: Float = 0f): Pose {
        val phase0 = phase.coerceIn(0f, 1f)
        // Le bas est a 0.7 ; la phase 1 ramene debout.
        val p = if (phase0 <= 0.7f) ease(phase0 / 0.7f) else ease((1f - phase0) / 0.3f)
        val (backAnkle, backFootAng) = backFoot(p)
        val standY = L49_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG
        val bottomY = L49_FLOOR - Bones.ANKLE_HEIGHT - BOTTOM_HIP_DROP
        val hip = Vec(lerp(frontAnkle.x - 115f, frontAnkle.x - BOTTOM_HIP_BEHIND, p), lerp(standY, bottomY, p))
        val trunk = deg(lerp(-90f, -84f, p) + trunkExtra)
        val wrist = hip + Vec.dir(trunk) * 40f + Vec.dir(trunk).rot(deg(90f)) * 90f + Vec(0f, 40f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankleNear = frontAnkle, ankleFar = backAnkle + FAR,
            footNear = 0f, footFar = backFootAng,
            // Le genou arriere reste devant la cheville : la cuisse arriere descend quasi
            // verticale (fente classique, genou plie), sinon la hanche sort des bornes du
            // greement (extension de cuisse au-dela de -25 degres).
            knee = { ankle -> if (ankle.x < 400f) hip.x + 30f else ankle.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Buste qui s'effondre vers l'avant.
        FaultKind.TORSO_COLLAPSE -> solve(phase, trunkExtra = 28f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(frontAnkle.x + 32f, L49_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L49_FLOOR, 80f, 900f, c, ops)
        Equipment2027.mat(L49_FLOOR, 110f, 860f, c, ops)
    }
}

// ─── diamond_pushup : pompe mains serrées ─────────────────────────────────────

/** Pompe mains serrées (diamond) : même cinématique que la pompe au sol, les mains au niveau du sternum. */
object DiamondPushUp : ExerciseMotion {
    override val exerciseId = "diamond_pushup"
    override val nameFr = "Pompe mains serrées"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "épaule"
    override val floorY = L49_FLOOR
    override val farOffset = Vec(10f, -6f)

    private val wrist = Vec(690f, L49_FLOOR - 16f)
    private val ankleY = L49_FLOOR - 100f
    private const val BODY = STRAIGHT_LEG
    private val reach = BODY + Bones.SHOULDER.y

    override val phases = listOf(
        Phase(0f, "Haut", "Bras tendus sous la poitrine, mains serrées, corps aligné."),
        Phase(0.35f, "Descente", "Les coudes plient vers l'arrière, la poitrine descend."),
        Phase(0.7f, "Bas", "Poitrine proche du sol, mains toujours serrées."),
        Phase(1f, "Remontée", "Les bras repoussent, le corps reste une plaque."),
    )

    private fun solve(phase: Float, hipDy: Float = 0f): Pose {
        val p = ease(phase.coerceIn(0f, 1f))
        val topShoulder = Vec(wrist.x + 52f, wrist.y - sqrt((Bones.UPPER_ARM + Bones.FOREARM - 6f).let { it * it } - 52f * 52f))
        val ankleX: Float = run {
            val a = asin((ankleY - topShoulder.y) / reach)
            topShoulder.x - reach * cos(a)
        }
        val shoulderY = lerp(topShoulder.y, L49_FLOOR - 122f, p)
        val a = asin(((ankleY - shoulderY) / reach).coerceIn(-1f, 1f))
        val ankle = Vec(ankleX, ankleY)
        val straight = ankle + Vec.dir(-a) * BODY
        val shoulder = straight + Vec.dir(-a) * Bones.SHOULDER.y + Vec.dir(-a).rot(deg(90f)) * Bones.SHOULDER.x
        val trunk = if (hipDy == 0f) -a else {
            (shoulder - (straight + Vec(0f, hipDy))).let { kotlin.math.atan2(it.y, it.x) }
        }
        val hip = if (hipDy == 0f) straight else hipForShoulder(shoulder, trunk)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(10f),
            ankle = ankle, footAngle = deg(70f), knee = { it.y },
            wrist = wrist, handAngle = 0f, elbow = { -it.y },
            grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset,
            armScale = lerp(1f, 0.8f, p),
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Bassin qui s'affaisse.
        FaultKind.SAGGING_HIPS -> solve(phase, hipDy = 46f)
        // Tête qui tombe.
        FaultKind.HEAD_DROPPED -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(34f), head = base.trunk + deg(52f),
                ankle = base.ankle(Near.NEAR), footAngle = deg(70f), knee = { it.y },
                wrist = wrist, handAngle = 0f, elbow = { -it.y },
                grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.shoulder.x, L49_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L49_FLOOR, 40f, 960f, c, ops)
        Equipment2027.mat(L49_FLOOR, 60f, 900f, c, ops)
    }
}

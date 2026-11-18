package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.Point
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-60 (lot 15) : `split_squat`, `kb_deadlift`, `situp`, `neutral_pullup`, `hip_thrust`.
 *
 * Cinq exercices de profil : une fente statique, un soulevé de terre au kettlebell, un
 * redressement au sol, une traction prise neutre et une extension de hanche sur banc. Chacun
 * reprend un modèle **déjà validé** (fente arrière, enroulement abdominal, traction, pont
 * fessier) plutôt qu'une géométrie neuve.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L60_FLOOR = 930f





// ─── split_squat : fente statique ─────────────────────────────────────────────

/**
 * Fente statique : un pied devant, l'autre derrière **sur la pointe**, les deux pieds ne bougent pas
 * et le buste reste redressé.
 *
 * La construction est celle de la fente arrière aux haltères (lot 1, validée) : le pied arrière
 * recule pendant la descente (un pied fixe mettait la cuisse arrière hors des bornes du gréement),
 * et le genou arrière reste devant la cheville. Seule différence : les mains restent **libres**.
 */
object SplitSquat : ExerciseMotion {
    override val exerciseId = "split_squat"
    override val nameFr = "Fente statique"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "genou avant"
    override val floorY = L60_FLOOR

    /** Pied avant, à plat. */
    private val frontAnkle = Vec(660f, L60_FLOOR - Bones.ANKLE_HEIGHT)
    private const val BACK_HEEL_RISE_DEG = 68f
    private const val BOTTOM_HIP_BEHIND = 154f
    private const val BOTTOM_HIP_DROP = 212f

    override val phases = listOf(
        Phase(0f, "Départ", "Un pied devant, l'autre sur la pointe, buste redressé."),
        Phase(0.4f, "Descente", "Les deux genoux fléchissent, les pieds ne bougent pas."),
        Phase(0.75f, "Bas", "La cuisse avant est presque horizontale."),
        Phase(1f, "Remontée", "Poussée dans le pied avant, le buste reste droit."),
    )

    private fun backFoot(p: Float): Pair<Vec, Float> {
        val ballX = lerp(frontAnkle.x - 40f, 149f, p)
        val a = deg(BACK_HEEL_RISE_DEG * p)
        val ball = Vec(ballX + 72f, L60_FLOOR)
        return ankleFromBall(ball, a) to a
    }

    private fun solve(phase: Float, trunkExtra: Float = 0f): Pose {
        val phase0 = phase.coerceIn(0f, 1f)
        val p = if (phase0 <= 0.7f) ease(phase0 / 0.7f) else ease((1f - phase0) / 0.3f)
        val (backAnkle, backFootAng) = backFoot(p)
        val standY = L60_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG
        val bottomY = L60_FLOOR - Bones.ANKLE_HEIGHT - BOTTOM_HIP_DROP
        val hip = Vec(lerp(frontAnkle.x - 115f, frontAnkle.x - BOTTOM_HIP_BEHIND, p), lerp(standY, bottomY, p))
        val trunk = deg(lerp(-90f, -84f, p) + trunkExtra)
        // Mains libres, devant la poitrine, pour l'équilibre.
        val wrist = hip + Vec.dir(trunk) * 40f + Vec.dir(trunk).rot(deg(90f)) * 90f + Vec(0f, 40f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankleNear = frontAnkle, ankleFar = backAnkle + FAR,
            footNear = 0f, footFar = backFootAng,
            knee = { ankle -> if (ankle.x < 400f) hip.x + 30f else ankle.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le genou avant rentre vers l'intérieur.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) + 10f),
                neck = deg(deg(base.trunk) + 14f), head = deg(deg(base.trunk) + 18f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { ankle -> if (ankle.x < 400f) base.hip.x - 40f else ankle.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { -it.y },
                farOffset = FAR,
            )
        }
        // Le buste se couche vers l'avant.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-68f), neck = deg(-64f), head = deg(-60f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { ankle -> if (ankle.x < 400f) base.hip.x + 30f else ankle.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { -it.y },
                farOffset = FAR,
            )
        }
        // Le pied avant glisse.
        FaultKind.FEET_UNSTABLE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(60f, 0f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(60f, 0f),
                ankleFar = base.ankle(Near.FAR) + Vec(60f, 0f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { ankle -> if (ankle.x < 400f) base.hip.x + 30f else ankle.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { -it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.FOOT -> pose.ankle(Near.NEAR)
        Anchor.HEEL -> pose.ankle(Near.NEAR)
        Anchor.SHOULDER -> pose.shoulder
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.FLOOR -> Vec(frontAnkle.x, L60_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L60_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L60_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── kb_deadlift : soulevé de terre avec kettlebell ──────────────────────────

/**
 * Soulevé de terre au kettlebell : la charge est entre les pieds, saisie à **deux mains**, les bras
 * restent allongés pendant que les hanches s'engagent.
 *
 * La charnière de hanche est celle du soulevé roumain (lot 14) ; ici les deux bras descendent
 * ensemble vers le kettlebell, sans appui de banc.
 */
object KbDeadlift : ExerciseMotion {
    override val exerciseId = "kb_deadlift"
    override val nameFr = "Soulevé de terre avec kettlebell"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "kettlebell"
    override val floorY = L60_FLOOR

    /** Pieds à largeur de bassin. */
    private val ankle = Vec(540f, L60_FLOOR - Bones.ANKLE_HEIGHT)
    /** Inclinaison du buste au bas du mouvement. */
    private const val TORSO = 52f
    /** Kettlebell : au sol entre les pieds, puis il suit les mains. */
    private val bellRest = Vec(548f, L60_FLOOR - 40f)

    override val phases = listOf(
        Phase(0f, "Départ", "Debout, kettlebell entre les pieds, dos neutre."),
        Phase(0.4f, "Descente", "Les hanches s'engagent, la charge descend."),
        Phase(0.7f, "Bas", "Le torse est incliné, le dos reste neutre."),
        Phase(1f, "Remontée", "Hanches et genoux se redressent, la charge reste collée."),
    )

    private fun solve(phase: Float, torso: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        val inc = if (torso.isNaN()) TORSO * t else torso
        val trunk = deg(-90f + inc)
        val axis = Vec.dir(trunk)
        // Le bassin recule à peine en hauteur pendant que le buste s'incline : c'est la
        // charnière de hanche, pas un accroupissement (mesuré : +46,7° de flexion dorsale de
        // cheville pour une limite à +45°, quand le bassin descendait de 96 u).
        val hip = Vec(ankle.x + 30f * t, ankle.y - STRAIGHT_LEG + 58f * t)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Les bras restent allongés : la main est au kettlebell, sous l'épaule.
        val wrist = Vec(shoulder.x + 16f, shoulder.y + 296f)
        val bell = Vec(lerp(bellRest.x, wrist.x, t), lerp(bellRest.y, wrist.y, t))
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(6f), head = trunk + deg(10f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            footNear = deg(0f), footFar = deg(0f),
            knee = { it.x },
            wristNear = bell, wristFar = bell + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le dos s'arrondit et la tête part vers l'avant.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) - 18f),
                neck = deg(deg(base.trunk) - 12f), head = deg(deg(base.trunk) - 6f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin avance au lieu de reculer.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(60f, -40f), trunk = deg(deg(base.trunk) + 12f),
                neck = deg(deg(base.trunk) + 16f), head = deg(deg(base.trunk) + 20f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // On tire sur la charge avec les bras.
        FaultKind.BAR_AWAY_FROM_LEGS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR) + Vec(90f, -70f),
                wristFar = base.wrist(Near.FAR) + Vec(90f, -70f),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.BAR -> pose.wrist(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.FLOOR -> Vec(ankle.x, L60_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L60_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L60_FLOOR, 60f, 1000f, equipmentColors, ops)
        // Le kettlebell, entre les pieds.
        val w = solve(0f).wrist(Near.NEAR)
        ops += DrawOp.FillPath(
            Smooth.circle(Vec(w.x, w.y + 54f), 40f),
            Fill.Solid(equipmentColors.plate.first), 0.95f,
        )
    }
}

// ─── situp : redressement du buste au sol ───────────────────────────────────

/**
 * Redressement au sol : allongé sur le dos, les genoux fléchis, les pieds au sol ; le buste s'enroule
 * jusqu'à la position assise.
 *
 * C'est l'**enroulement abdominal** du lot 9 (`Crunch`) avec une amplitude de redressement
 * complet : l'axe hanche → épaule passe de 180° (allongé) à ~98° (assis), les hanches restant
 * au sol.
 */
object Situp : ExerciseMotion {
    override val exerciseId = "situp"
    override val nameFr = "Redressement du buste au sol"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "épaules"
    override val floorY = L60_FLOOR

    private val hip = Vec(600f, L60_FLOOR - 46f)
    private val ankle = Vec(860f, L60_FLOOR - 62f)
    /** Angle d'enroulement au sommet : le buste arrive à la verticale. */
    private const val CURL_DEG = 82f
    private const val CURL = 46f

    override val phases = listOf(
        Phase(0f, "Posé", "Sur le dos, genoux fléchis, pieds au sol."),
        Phase(0.45f, "Remontée", "Le buste s'enroule, sans tirer sur la tête."),
        Phase(0.75f, "Assis", "La position assise est atteinte, le contrôle est gardé."),
        Phase(1f, "Descente", "On redescend progressivement."),
    )

    private fun solve(phase: Float, curl: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val amount = if (curl.isNaN()) CURL * t else curl
        val trunk = deg(180f + CURL_DEG * (amount / CURL))
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Les mains restent le long du corps, elles ne tirent pas sur la tête.
        val wrist = shoulder + axis * 250f + axis.rot(deg(90f)) * 40f
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = ankle, ankleFar = ankle + FAR,
            footNear = deg(180f), footFar = deg(180f),
            knee = { -it.y },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // On tire sur la tête pour décoller le buste.
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(206f), head = deg(222f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // On se laisse retomber en arrière.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(172f), neck = deg(176f), head = deg(178f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bas du dos se creuse.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip - Vec(0f, 40f), trunk = deg(180f), neck = deg(186f), head = deg(192f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.SHOULDER -> pose.shoulder
        Anchor.HEAD -> pose.headPivot
        Anchor.CHEST -> pose.trunkPoint(Point(46f, 228f))
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 30f))
        Anchor.PELVIS -> pose.hip
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.FLOOR -> Vec(hip.x, L60_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L60_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L60_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── neutral_pullup : tractions prise neutre ──────────────────────────────────

/**
 * Tractions prise neutre : même profil que la traction supination (lot 14), avec les **poignées
 * parallèles** (les mains sont donc plus proches l'une de l'autre).
 */
object NeutralPullup : ExerciseMotion {
    override val exerciseId = "neutral_pullup"
    override val nameFr = "Tractions prise neutre"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haut du sternum"
    override val floorY: Float? = null
    override val farOffset = Vec(9f, -5f)
    override val sideBySideDx = -470f

    private val bar = Vec(520f, 118f)
    override val levelGuide = bar.y to "hauteur de la barre"

    override val phases = listOf(
        Phase(0f, "Suspension", "Bras allongés, poignées parallèles, corps immobile."),
        Phase(0.5f, "Tirage", "Les coudes descendent, le corps monte vers les poignées."),
        Phase(1f, "Haut", "Le menton passe au-dessus des poignées, sans élan."),
    )

    private val hangReach by lazy {
        val lateral = 4f
        val arm = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
        sqrt((arm * arm - lateral * lateral).coerceAtLeast(1f))
    }

    private fun solve(phase: Float, legsHip: Float? = null, neckD: Float? = null, headD: Float? = null): Pose {
        val p = ease(phase)
        val trunk = deg(lerp(-90f, -96f, p))
        val back = lerp(10f, 64f, 1f - (1f - p) * (1f - p) * (1f - p))
        val shoulder = Vec(bar.x - back, bar.y + lerp(18f + hangReach, 110f, p))
        val hip = hipForShoulder(shoulder, trunk)
        val thigh = legsHip ?: (trunk + deg(180f - 6f))
        val knee = hip + Vec.dir(thigh) * Bones.THIGH
        val ankle = knee + Vec.dir(thigh + deg(2f)) * Bones.SHANK
        return solvePose(
            hip = hip, trunk = trunk,
            neck = trunk + (neckD ?: deg(lerp(0f, 4f, p))), head = trunk + (headD ?: deg(lerp(2f, 8f, p))),
            ankle = ankle, footAngle = deg(lerp(36f, 40f, p)), knee = { it.x },
            wrist = bar + Vec(0f, 18f), handAngle = deg(-90f), elbow = { it.x },
            farOffset = farOffset, armScale = lerp(1f, 0.66f, p),
        )
    }

    override fun sagittal(phase: Float): Pose = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.KIPPING -> solve(phase, legsHip = deg(42f))
        FaultKind.HALF_REP_PULL -> solve(minOf(phase, 0.5f))
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase, neckD = deg(35f), headD = deg(-32f))
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(0f, 70f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = bar + Vec(0f, 18f), handAngle = deg(-90f), elbow = { it.x },
                farOffset = farOffset, armScale = 1f,
            )
        }
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = bar + Vec(0f, 18f), handAngle = deg(-90f), elbow = { it.x },
                farOffset = farOffset, armScale = 0.85f,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.trunkPoint(com.programmesport.anatomy.Point(44f, 272f))

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> bar
        Anchor.WRIST -> pose.wrist(Near.NEAR)
        Anchor.SHOULDER -> pose.shoulder
        Anchor.HEAD -> pose.headPivot
        Anchor.PELVIS -> pose.hip
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.pullUpBar(bar, equipmentColors, ops)
    }
}

// ─── l_sit : équerre sur parallettes ───────────────────────────────────────────

/**
 * Équerre sur parallettes : les bras sont **allongés** sur les parallettes, le corps se tient haut
 * entre les mains et les jambes s'allongent devant.
 *
 * La construction est celle des dips (lot 1, validée) : appui sur les mains, épaules abaissées,
 * tronc vertical. Ici, les jambes sont tendues devant (l'angle tronc–cuisse est donc proche de
 * 90°, dans la plage).
 */
object LSit : ExerciseMotion {
    override val exerciseId = "l_sit"
    override val nameFr = "Équerre sur parallettes"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L60_FLOOR

    /** Mains sur les parallettes, bras tendus vers le bas. */
    private val wrist = Vec(420f, L60_FLOOR - 16f)
    private val arm = Bones.UPPER_ARM + Bones.FOREARM
    /**
     * Bassin **assis** : les mains sont sur les parallettes à côté des hanches, le tronc est
     * vertical (comme une position assise), les jambes s'allongent devant.
     */
    private val hipUp = Vec(420f, L60_FLOOR - 54f)

    override val phases = listOf(
        Phase(0f, "Départ", "Appui sur les bras, genoux remontés devant."),
        Phase(0.3f, "Montée", "Les genoux montent devant, le bassin reste entre les mains."),
        Phase(0.7f, "Équerre", "Les jambes sont allongées devant, la position est tenue."),
        Phase(1f, "Descente", "On repose les pieds lentement."),
    )

    private fun solve(phase: Float, extend: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        val e = if (extend.isNaN()) t else extend
        // L'épaule est à la longueur du bras au-dessus de la main.
        val shoulder = Vec(wrist.x, wrist.y - arm)
        val hip = hipUp
        // Les jambes : d'abord repliées (genoux remontés), puis allongées devant à l'horizontale.
        val thigh = deg(lerp(-30f, 0f, e))
        val knee = hip + Vec.dir(thigh) * Bones.THIGH
        // Le tibia est moins replié (40°) : plus replié, la flexion dorsale de cheville sortait
        // de sa plage (mesuré : -66,0° pour une limite à -60°).
        val ankle = knee + Vec.dir(deg(lerp(40f, 0f, e))) * Bones.SHANK
        return solveSplitPose(
            // L'équerre : la position est **assise** (le tronc vertical, comme debout) et les jambes
            // s'allongent devant. Le tronc reste donc à -90°, comme pour une figure debout.
            hip = hip, trunk = deg(-90f), neck = deg(-90f), head = deg(-90f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Le pied est en flexion (orteils vers le mollet) : les jambes sont tendues à
            // l'horizontale, le pied ne doit ni traîner au sol ni dépasser la cheville.
            footNear = deg(-70f), footFar = deg(-70f),
            // Le genou se replie devant le bassin.
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bassin glisse devant les mains.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(110f, 0f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les coudes plient et le corps descend.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 90f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, 90f),
                ankleFar = base.ankle(Near.FAR) + Vec(0f, 90f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les épaules remontent vers les oreilles.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-78f), neck = deg(-78f), head = deg(-78f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.PELVIS -> pose.hip
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.ANKLE -> pose.ankle(Near.NEAR)
        Anchor.FOOT -> pose.ankle(Near.NEAR)
        Anchor.SHOULDER -> pose.shoulder
        Anchor.WRIST -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(wrist.x, L60_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L60_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L60_FLOOR, 60f, 1000f, equipmentColors, ops)
        // Les parallettes : deux montants sous les mains.
        val c = equipmentColors
        listOf(wrist.x - 60f, wrist.x + 60f).forEach { x ->
            ops += DrawOp.FillPath(
                Smooth.polygon(
                    listOf(
                        Vec(x - 8f, L60_FLOOR - 20f), Vec(x + 8f, L60_FLOOR - 20f),
                        Vec(x + 8f, L60_FLOOR - 8f), Vec(x - 8f, L60_FLOOR - 8f),
                    )
                ),
                Fill.Solid(c.frame), 0.95f,
            )
        }
    }
}

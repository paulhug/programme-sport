package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind

/**
 * Mouvements L-CL-42 pour les quatre guides manquants (issue #174) :
 * `dead_hang`, `farmer`, `bulgarian_split`, `db_step_up`.
 *
 * Fondation : géométrie des planches `poses2027/<id>.json` (angles, appuis, charges).
 * Enregistrement : [ExerciseMotions.CANDIDATES] seulement — pas [ExerciseMotions.ALL] / Guides.IDS
 * (admission = Codex). SYNTHESIS_UNREVIEWED.
 *
 * Farmer (L-CL-43) : cycle de marche réel (alternance d'appuis, transfert du bassin).
 * Dead hang : suspension isométrique ; la sortie sur marche est l'installation / la fin, pas une répétition.
 * Bulgarian / step-up : appuis élevés via [ankleFromBall] / [ankleOnFlat] (primitives partagées).
 */
private const val FLOOR = 930f

private fun dbNear(pose: Pose): HeldPlacement {
    val g = pose.wrist(Near.NEAR)
    val axis = pose.hand.getValue(Near.NEAR)
    return HeldPlacement("dumbbell", g, axis + deg(90f), far = false, grip = "neutral")
}

private fun dbFar(pose: Pose): HeldPlacement {
    val g = pose.wrist(Near.FAR)
    val axis = pose.hand.getValue(Near.FAR)
    return HeldPlacement("dumbbell", g, axis + deg(90f), far = true, grip = "neutral")
}

private fun drawDbs(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>, front: Boolean) {
    listOf(dbNear(pose), dbFar(pose)).forEach { h ->
        EquipmentKit2027.held(h, front = front, c = c, alpha = if (h.far) alpha * 0.8f else alpha, ops = ops)
    }
}

// ─── dead_hang ───────────────────────────────────────────────────────────────

object DeadHang : ExerciseMotion {
    override val exerciseId = "dead_hang"
    override val nameFr = "Suspension à la barre"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "épaule"
    override val floorY = FLOOR
    override val farOffset = Vec(9f, -5f)
    override val sideBySideDx = -420f

    /**
     * Barre fixe à ≈ 2 m sous le sol du repère : le corps suspendu doit décoller les pieds du sol,
     * sinon la figure se lit comme une position assise (défaut « suspension » du lot L-CL-44).
     */
    internal val bar = Vec(520f, -200f)
    override val levelGuide = bar.y to "hauteur de la barre"

    override val phases = listOf(
        Phase(0f, "Suspension", "Bras tendus, prise fermée, corps immobile sous la barre."),
        Phase(0.5f, "Maintien", "Épaules actives (loin des oreilles), pieds hors sol."),
        Phase(1f, "Maintien", "Même ligne : isométrie, pas de balancement."),
    )

    /** Pied relâché, pointe vers le bas et un peu vers l'avant (pas à l'horizontale). */
    private fun hangingFoot(knee: Vec, ankle: Vec) =
        kotlin.math.atan2(ankle.y - knee.y, ankle.x - knee.x) - deg(90f) + deg(50f)

    /** Allonge sous la barre (prise largeur épaules ≈, bras tendus). */
    private val hangReach by lazy {
        val lateral = 8f
        val arm = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
        kotlin.math.sqrt((arm * arm - lateral * lateral).coerceAtLeast(1f))
    }

    /** Suspension active : bras tendus, jambes presque tendues, pieds nettement hors sol. */
    private fun hang(shoulderShrug: Float = 0f, swingDx: Float = 0f): Pose {
        val wrist = bar + Vec(0f, 18f)
        // Épaules sous les mains à l'allonge ; shrug > 0 = épaules passives remontées (faute).
        // Corps un peu en retrait de la barre : la tête reste lisible de profil au lieu de
        // disparaître derrière le bras levé.
        val shoulder = Vec(bar.x + swingDx - 26f, wrist.y + hangReach - shoulderShrug)
        val trunk = deg(-90f)
        val hip = hipForShoulder(shoulder, trunk) + Vec(swingDx * 0.4f, 0f)
        // Suspendu : cuisses dans l'axe du tronc (hanche ≈ 0°, dans [-25°, 140°] du gréement 3D) et
        // jambes presque tendues. Une cuisse horizontale dessinait une position assise (lot L-CL-44).
        val thigh = trunk + deg(174f)
        val kneePt = hip + Vec.dir(thigh) * Bones.THIGH
        var bend = 12f
        var ankle = kneePt + Vec.dir(thigh + deg(bend)) * Bones.SHANK
        while (ankle.y > FLOOR - 80f && bend < 140f) {
            bend += 2f
            ankle = kneePt + Vec.dir(thigh + deg(bend)) * Bones.SHANK
        }
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = hangingFoot(kneePt, ankle), knee = { it.x },
            wrist = wrist, handAngle = deg(-90f), elbow = { it.x },
            farOffset = farOffset,
        )
    }

    // Pas de marche d'accès dessinée : sous la barre, elle se lisait comme un appui des pieds
    // (défaut « suspension » du lot L-CL-44). Le guide explique l'accès en une phrase.

    override fun sagittal(phase: Float): Pose = hang()

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Épaules passives : husseées sous la barre (pas d'engagement).
        FaultKind.HEAD_DROPPED -> hang(shoulderShrug = 42f)
        // Balancement : corps déporté devant la barre (élan).
        FaultKind.KIPPING -> hang(swingDx = 70f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> bar
        Anchor.FLOOR -> Vec(pose.hip.x, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 80f, 920f, c, ops)
        Equipment2027.pullUpBar(bar, c, ops)
    }

    override fun equipmentTop(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        Equipment2027.pullUpBarEnd(bar, c, alpha, ops)
}

// ─── farmer ──────────────────────────────────────────────────────────────────

/**
 * Farmer's carry — **marche réelle** (L-CL-43) : alternance d'appuis, transfert du bassin,
 * charges tenues. Un cycle = phase 0→1 (deux pas). Charge : kg **par main** (prescription).
 */
object Farmer : ExerciseMotion {
    override val exerciseId = "farmer"
    override val nameFr = "Farmer's carry"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "haltère proche"
    override val floorY = FLOOR

    /**
     * Demi-amplitude cheville. Séparation max ≈ 1,1·STRIDE ≈ 19 cm : petits pas lisibles,
     * sans foulée de fente (constat L-CL-47 / réception biblio).
     */
    private const val STRIDE = 90f
    private const val BASE_X = 500f

    override val phases = listOf(
        Phase(0f, "Appui gauche", "Debout en marche : pied gauche (loin) devant, charges tenues, buste droit."),
        Phase(0.5f, "Appui droit", "Pied droit (proche) devant : petits pas réguliers, bassin qui avance."),
        Phase(1f, "Appui gauche", "Fin du cycle de marche : même rôle d'appui, le bassin a avancé ; on continue ou on s'arrête pour poser."),
    )

    private fun armsDown(hip: Vec, trunk: Float): Vec {
        val axis = Vec.dir(trunk)
        return hip + axis * 40f + axis.rot(deg(90f)) * 95f + Vec(0f, 110f)
    }

    /**
     * Cycle de marche 0→1 : deux demi-pas. Le bassin avance de 2·STRIDE sur le cycle ;
     * chaque pied alterne stance (au sol) et swing (légèrement relevé).
     */
    private fun solve(phase: Float, trunkExtra: Float = 0f): Pose {
        val p = ((phase % 1f) + 1f) % 1f
        val trunk = deg(-90f + trunkExtra)
        // +12 : marge 3D (largeur hanches + farShift) pour que legLift ne laisse pas reached < ankle.
        val standY = FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 12f
        val hipX = BASE_X - 10f + 2f * STRIDE * p
        // Oscillation verticale limitée (distinction marche / statue).
        val bounce = kotlin.math.abs(kotlin.math.sin((p * 2f * Math.PI).toFloat()))
        val hip = Vec(hipX, standY + 3f * bounce)

        // Triangle : lead = +1 → pied proche devant (p=0.5) ; -1 → pied loin devant (p=0/1).
        val lead = if (p <= 0.5f) (p * 4f - 1f) else (3f - p * 4f)
        val nearX = hipX + 8f + STRIDE * 0.55f * lead
        val farX = hipX + 8f - STRIDE * 0.55f * lead
        // Pied arrière : talon relevé (comme la fente), avant-pied au sol — pas d'élévation d'ankle flottante.
        fun trailingAnkle(ankleX: Float, rise: Float): Pair<Vec, Float> {
            if (rise < 1f) return ankleOnFlat(ankleX, FLOOR) to 0f
            val a = deg(rise)
            val ball = Vec(ankleX + 72f, FLOOR) // approx ; refined via ankleFromBall
            // Place ball under met heads on floor, heel up.
            val ballOnFloor = Vec(ankleX + 40f, FLOOR)
            return ankleFromBall(ballOnFloor, a) to a
        }
        val nearRear = lead < -0.15f // proche est arrière quand lead négatif
        val farRear = lead > 0.15f
        // Talon arrière ≤12° : avant-pied au sol, pas de cheville flottante (L-CL-47).
        val (nearAnkle, nearFoot) = if (nearRear) trailingAnkle(nearX, 12f * (-lead).coerceIn(0f, 1f))
            else ankleOnFlat(nearX, FLOOR) to 0f
        val (farAnkle0, farFoot) = if (farRear) trailingAnkle(farX, 12f * lead.coerceIn(0f, 1f))
            else ankleOnFlat(farX, FLOOR) to 0f
        val wrist = armsDown(hip, trunk)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankleNear = nearAnkle, ankleFar = farAnkle0 + FAR,
            footNear = nearFoot, footFar = farFoot,
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.TORSO_COLLAPSE -> solve(phase, trunkExtra = 28f)
        FaultKind.ROUNDED_BACK -> solve(phase, trunkExtra = 22f)
        else -> null
    }

    override fun tracked(pose: Pose) = dbNear(pose).center
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(FLOOR, 120f, 900f, c, ops)

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        drawDbs(pose, c, alpha, ops, front = false)

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        drawDbs(pose, c, alpha, ops, front = true)
}

// ─── bulgarian_split ─────────────────────────────────────────────────────────

object BulgarianSplit : ExerciseMotion {
    override val exerciseId = "bulgarian_split"
    override val nameFr = "Squat bulgare"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "genou avant"
    override val floorY = FLOOR

    /** Banc en travers (poses2027 : across). */
    internal val benchTop = FLOOR - Equipment2027.BENCH_TOP
    internal val benchX0 = 120f
    internal val benchX1 = 400f
    /**
     * Écart avant–banc ≈ 420 u (≈ 800 mm) : assez pour la pédagogie, assez court pour que la jambe
     * arrière atteigne le banc sans hyperextension (L-CL-43).
     */
    private val frontAnkleX = 540f
    /** Dessus du pied arrière posé SUR le banc (et non dans le vide derrière) : l'appui doit se lire. */
    private val rearBallX = benchX1 - 40f

    override val phases = listOf(
        Phase(0f, "Debout", "Pied avant à plat, dessus du pied arrière sur le banc, jambe avant presque droite."),
        Phase(0.3f, "Descente", "Le buste s'incline, les hanches descendent, le genou avant reste au-dessus du pied."),
        Phase(0.65f, "Basse", "Le genou avant passe sous l'horizontale, le genou arrière descend vers le sol."),
        Phase(1f, "Bas", "Genou avant à angle droit, genou arrière vers le sol, buste penché."),
    )

    /** Pied arrière : dessus sur le banc (DORSUM), angle plantaire borné pour la cheville 3D. */
    private fun rearFoot(p: Float): Pair<Vec, Float> {
        // Angle plantaire : le pied est à 90° du tibia (pied sur le dessus, cheville dans sa plage).
        val a = deg(lerp(-51f, -63f, p))
        val ball = Vec(rearBallX + lerp(0f, 8f, p), benchTop)
        return ankleFromBall(ball, a) to a
    }

    private fun solve(phase: Float, trunkExtra: Float = 0f, frontHeelUp: Float = 0f): Pose {
        val p = ease(phase)
        val (rearAnkleBase, rearFootAng) = rearFoot(p)
        val frontFlat = ankleOnFlat(frontAnkleX, FLOOR)
        val frontA = if (frontHeelUp > 0f) {
            val a = deg(frontHeelUp)
            val toe = frontFlat + Vec(100f, Bones.ANKLE_HEIGHT - 6f)
            toe - Vec(100f, Bones.ANKLE_HEIGHT - 6f).rot(a)
        } else frontFlat
        // Bassin : jambe avant presque droite debout (genou ≈ 15°), puis genou avant ≈ 90–100° en bas
        // (McKenzie : angle de genou mesuré ≈ 96°). L'ancien bassin Starting déjà bas rendait
        // l'amplitude invisible d'une étape à l'autre (lot L-CL-44).
        val standY = FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 15f
        val bottomY = FLOOR - Bones.ANKLE_HEIGHT - 243f
        // Le bassin recule un peu pendant la descente (fesses qui rentrent) : le buste s'incline.
        val hip = Vec(
            lerp(frontAnkleX - 70f, frontAnkleX - 100f, p),
            lerp(standY, bottomY, p),
        )
        val trunk = deg(lerp(-82f, -70f, p) + trunkExtra)
        val wrist = hip + Vec.dir(trunk) * 40f + Vec.dir(trunk).rot(deg(90f)) * 90f + Vec(0f, 50f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(0f, -8f, p)), head = trunk + deg(lerp(2f, -10f, p)),
            ankleNear = frontA, ankleFar = rearAnkleBase + FAR,
            footNear = if (frontHeelUp > 0f) deg(frontHeelUp) else 0f, footFar = rearFootAng,
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.TORSO_COLLAPSE -> solve(phase, trunkExtra = 32f)
        FaultKind.HEELS_UP -> solve(phase, frontHeelUp = 28f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BENCH -> Vec((benchX0 + benchX1) / 2f, benchTop)
        Anchor.FLOOR -> Vec(frontAnkleX + 32f, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 80f, 960f, c, ops)
        val sp = SupportPlacement("bench", benchX0, benchX1, benchTop, across = true)
        EquipmentKit2027.support(sp, front = false, frameTop = 40f, c = c, ops = ops)
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        drawDbs(pose, c, alpha, ops, front = false)

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        drawDbs(pose, c, alpha, ops, front = true)
}

// ─── db_step_up ──────────────────────────────────────────────────────────────

object DbStepUp : ExerciseMotion {
    override val exerciseId = "db_step_up"
    override val nameFr = "Step-up haltères"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "genou d'appui"
    override val floorY = FLOOR

/** Marche basse ≈ 23 cm (légende fiche). */
    internal const val BOX_H = 120f
    internal val boxTop = FLOOR - BOX_H
    internal val boxX0 = 540f
    internal val boxX1 = 780f

    private val driveAnkleX = 640f
    /** Pied libre sous la hanche — pas une fente lointaine (L-CL-47). */
    private val trailFloorX = 500f

    override val phases = listOf(
        Phase(0f, "Appui", "Tout le pied porteur sur la marche basse, l'autre au sol sous la hanche, haltères le long du corps."),
        Phase(0.5f, "Poussée", "Transfert : pousser dans le pied d'appui, jambe libre qui monte au-dessus de la box, buste droit."),
        Phase(1f, "Debout sur la marche", "Les deux pieds sur la marche, genoux tendus, buste droit."),
    )

    private fun solve(phase: Float, trunkExtra: Float = 0f): Pose {
        val p = ease(phase)
        val drive = ankleOnFlat(driveAnkleX, boxTop)
        val trailOnFloor = ankleOnFlat(trailFloorX, FLOOR)
        val trailOnBox = ankleOnFlat(driveAnkleX - 50f, boxTop)
        val trail: Vec
        val trailFoot: Float
        when {
            p < 0.32f -> {
                trail = trailOnFloor; trailFoot = 0f
            }
            p < 0.72f -> {
                // Swing : passage bas au-dessus du plateau, pied sous la hanche (pas derrière le bord).
                val t = (p - 0.32f) / 0.40f
                val clearY = boxTop - Bones.ANKLE_HEIGHT - 40f
                val x = lerp(trailOnFloor.x, trailOnBox.x, t.coerceIn(0f, 1f))
                val y = when {
                    t < 0.40f -> lerp(trailOnFloor.y, clearY, t / 0.40f)
                    t < 0.70f -> clearY
                    else -> lerp(clearY, trailOnBox.y, ((t - 0.70f) / 0.30f).coerceIn(0f, 1f))
                }
                trail = Vec(x, y)
                trailFoot = 0f
            }
            else -> {
                val t = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
                trail = lerp(Vec(trailOnBox.x, boxTop - Bones.ANKLE_HEIGHT - 10f), trailOnBox, t)
                trailFoot = 0f
            }
        }
        // Hanche assez basse pour que la jambe libre atteigne le sol (pas de pied flottant).
        val startHipY = trailOnFloor.y - (STRAIGHT_LEG - 40f)
        val standYBox = boxTop - Bones.ANKLE_HEIGHT - STRAIGHT_LEG
        val hip = Vec(
            lerp((trailFloorX + driveAnkleX) * 0.5f, driveAnkleX - 20f, p),
            lerp(startHipY, standYBox, p),
        )
        val trunk = deg(-90f + trunkExtra + lerp(2f, 1f, p))
        val wrist = hip + Vec.dir(trunk) * 40f + Vec.dir(trunk).rot(deg(90f)) * 90f + Vec(0f, 45f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankleNear = drive, ankleFar = trail + FAR,
            footNear = 0f, footFar = trailFoot,
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.TORSO_COLLAPSE -> solve(phase, trunkExtra = 30f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BENCH -> Vec((boxX0 + boxX1) / 2f, boxTop)
        Anchor.FLOOR -> Vec(trailFloorX, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 100f, 940f, c, ops)
        val box = SupportPlacement("box", boxX0, boxX1, boxTop)
        EquipmentKit2027.support(box, front = false, frameTop = 40f, c = c, ops = ops)
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        drawDbs(pose, c, alpha, ops, front = false)

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        drawDbs(pose, c, alpha, ops, front = true)
}

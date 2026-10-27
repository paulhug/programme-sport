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
 * Farmer : **un pas illustratif**, jamais présenté comme une marche continue (pas de cycle de
 * marche dans le moteur). Dead hang : suspension isométrique ; la sortie sur marche est
 * l'installation / la fin, pas une répétition.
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

    /** Barre fixe (même repère que PullUp, un peu plus haute pour laisser les genoux fléchis hors sol). */
    internal val bar = Vec(520f, 100f)
    override val levelGuide = bar.y to "hauteur de la barre"

    /** Marche d'accès (poses2027 : box height 60) — installation / sortie, pas la répétition. */
    internal val boxTop = FLOOR - 60f
    internal val boxX0 = 400f
    internal val boxX1 = 640f

    override val phases = listOf(
        Phase(0f, "Suspension", "Bras tendus, prise fermée, corps immobile sous la barre."),
        Phase(0.5f, "Maintien", "Épaules actives (loin des oreilles), genoux fléchis hors du sol."),
        Phase(1f, "Maintien", "Même ligne : isométrie, pas de balancement."),
    )

    private fun hangingFoot(knee: Vec, ankle: Vec) =
        kotlin.math.atan2(ankle.y - knee.y, ankle.x - knee.x) - deg(90f) + deg(20f)

    /** Allonge sous la barre (prise largeur épaules ≈, bras tendus). */
    private val hangReach by lazy {
        val lateral = 8f
        val arm = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
        kotlin.math.sqrt((arm * arm - lateral * lateral).coerceAtLeast(1f))
    }

    /** Suspension active : bras tendus, genoux fléchis, pieds clairement hors sol. */
    private fun hang(shoulderShrug: Float = 0f, swingDx: Float = 0f): Pose {
        val wrist = bar + Vec(0f, 18f)
        // Épaules sous les mains à l'allonge ; shrug > 0 = épaules passives remontées (faute).
        val shoulder = Vec(bar.x + swingDx - 8f, wrist.y + hangReach - shoulderShrug)
        val trunk = deg(-90f)
        val hip = hipForShoulder(shoulder, trunk) + Vec(swingDx * 0.4f, 0f)
        // Cuisses presque dans le prolongement du tronc (hanche dans [-25°, 140°] du gréement 3D) ;
        // genoux fléchis pour garder les pieds hors sol (poses2027 ~ flexion).
        val thigh = trunk + deg(95f)
        val kneePt = hip + Vec.dir(thigh) * Bones.THIGH
        var bend = 70f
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

    /** Sortie / installation : pieds sur la marche, mains encore à la barre. */
    override fun sagittalSetup(): Pose {
        val wrist = bar + Vec(0f, 18f)
        val ankle = Vec(520f, boxTop - Bones.ANKLE_HEIGHT)
        val hip = Vec(ankle.x - 20f, ankle.y - STRAIGHT_LEG + 8f)
        val trunk = deg(-90f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { -it.y },
            wrist = wrist, handAngle = deg(-90f), elbow = { it.x },
            farOffset = farOffset,
        )
    }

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
        val box = SupportPlacement("box", boxX0, boxX1, boxTop)
        EquipmentKit2027.support(box, front = false, frameTop = 40f, c = c, ops = ops)
    }

    override fun equipmentTop(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        Equipment2027.pullUpBarEnd(bar, c, alpha, ops)
}

// ─── farmer ──────────────────────────────────────────────────────────────────

/**
 * Farmer's carry — **prise, posture et un pas illustratif**.
 * Le modèle n'alterne que deux postures : ne jamais le présenter comme une marche continue.
 * Charge : kg **par main**, issus de la prescription (pas inventés ici).
 */
object Farmer : ExerciseMotion {
    override val exerciseId = "farmer"
    override val nameFr = "Farmer's carry"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "haltère proche"
    override val floorY = FLOOR

    private val standAnkle = Vec(500f, FLOOR - Bones.ANKLE_HEIGHT)
    /** Pas illustratif (~60 unités poses2027 dx) : un seul pas, pas un cycle. */
    private val stepNear = Vec(560f, FLOOR - Bones.ANKLE_HEIGHT)
    private val stepFar = Vec(440f, FLOOR - Bones.ANKLE_HEIGHT)

    override val phases = listOf(
        Phase(0f, "Départ", "Debout, un haltère par main, bras allongés, buste droit."),
        Phase(0.5f, "Pas illustratif", "Un petit pas : talon avant qui se pose, pied arrière qui déroule — pas une marche."),
        Phase(1f, "Arrêt", "Pieds réunis, charges tenues, buste droit."),
    )

    private fun armsDown(hip: Vec, trunk: Float): Vec {
        val axis = Vec.dir(trunk)
        // Bras le long du corps, légèrement fléchis (elbow ~4° poses2027).
        return hip + axis * 40f + axis.rot(deg(90f)) * 95f + Vec(0f, 110f)
    }

    private fun solve(phase: Float, trunkExtra: Float = 0f): Pose {
        val p = ease(phase)
        // 0 → stand ; 0.5 → step ; 1 → stand. Triangle, pas oscillation de marche.
        val step = if (p <= 0.5f) p * 2f else (1f - p) * 2f
        val nearAnkle = lerp(standAnkle, stepNear, step)
        val farAnkleBase = lerp(standAnkle, stepFar, step)
        val trunk = deg(-90f + trunkExtra)
        val standY = FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG
        // Au pas : légère baisse du bassin (hip ~9° / -14° poses2027).
        val hip = Vec(
            lerp(standAnkle.x - 10f, (nearAnkle.x + farAnkleBase.x) / 2f, step),
            lerp(standY, standY + 12f, step),
        )
        val wrist = armsDown(hip, trunk)
        val nearFoot = if (step > 0.3f && step < 0.85f) deg(6f) else 0f // talon qui se pose
        val farFoot = if (step > 0.3f && step < 0.85f) deg(-8f) else 0f // déroulé
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankleNear = nearAnkle, ankleFar = farAnkleBase + FAR,
            footNear = nearFoot, footFar = farFoot,
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Buste qui penche / s'effondre sous la charge.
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

    /** Banc en travers (poses2027 : across, offset -37). */
    internal val benchTop = FLOOR - Equipment2027.BENCH_TOP
    internal val benchX0 = 120f
    internal val benchX1 = 320f
    /** Pied avant fixe, loin du banc (≥ 400 unités poses2027). */
    private val frontAnkle = Vec(720f, FLOOR - Bones.ANKLE_HEIGHT)
    /** Dessus du pied arrière sur le banc. */
    private val rearBall = Vec((benchX0 + benchX1) / 2f + 20f, benchTop)

    override val phases = listOf(
        Phase(0f, "Debout", "Pied avant loin du banc, dessus du pied arrière sur le banc, haltères le long du corps."),
        Phase(0.5f, "Descente", "Descente sur la jambe avant, genou arrière vers le sol sans l'écraser."),
        Phase(1f, "Bas", "Cuisse avant proche de l'horizontale, genou arrière au-dessus du sol, buste légèrement penché."),
    )

    /** Cheville arrière au-dessus du banc : dessus du pied posé, talon légèrement relevé. */
    private fun rearAnkleAt(phase: Float): Vec {
        val p = ease(phase)
        // Au-dessus du plateau (HEIGHT_ABOVE positif côté far via géométrie), un peu derrière le contact.
        return Vec(rearBall.x - lerp(55f, 35f, p), benchTop - Bones.ANKLE_HEIGHT - lerp(6f, 14f, p))
    }

    private fun solve(phase: Float, trunkExtra: Float = 0f, frontHeelUp: Float = 0f): Pose {
        val p = ease(phase)
        val standY = FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG
        // Bas : hanche entre les appuis, ~90° genou avant (poses2027).
        val bottomY = FLOOR - Bones.ANKLE_HEIGHT - 220f
        val hip = Vec(
            lerp(frontAnkle.x - 40f, frontAnkle.x - 160f, p),
            lerp(standY, bottomY, p),
        )
        val trunk = deg(lerp(-86f, -70f, p) + trunkExtra) // poses : trunk 4→20°
        val rearFoot = deg(lerp(-35f, -12f, p))
        val rearAnkle = rearAnkleAt(phase) + FAR
        val frontA = if (frontHeelUp > 0f) {
            val a = deg(frontHeelUp)
            val toe = frontAnkle + Vec(100f, Bones.ANKLE_HEIGHT - 6f)
            toe - Vec(100f, Bones.ANKLE_HEIGHT - 6f).rot(a)
        } else frontAnkle
        val wrist = hip + Vec.dir(trunk) * 40f + Vec.dir(trunk).rot(deg(90f)) * 90f + Vec(0f, 50f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(0f, -8f, p)), head = trunk + deg(lerp(2f, -10f, p)),
            ankleNear = frontA, ankleFar = rearAnkle,
            footNear = if (frontHeelUp > 0f) deg(frontHeelUp) else 0f, footFar = rearFoot,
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
        Anchor.FLOOR -> Vec(frontAnkle.x + 32f, FLOOR)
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

    /** Marche basse ~27 cm (poses2027 height 140). */
    internal const val BOX_H = 140f
    internal val boxTop = FLOOR - BOX_H
    internal val boxX0 = 520f
    internal val boxX1 = 760f

    /** Pied porteur sur la box (near) ; pied libre au sol sous la hanche (far) au départ. */
    private val driveAnkleOnBox = Vec(620f, boxTop - Bones.ANKLE_HEIGHT)
    private val trailAnkleFloor = Vec(480f, FLOOR - Bones.ANKLE_HEIGHT)

    override val phases = listOf(
        Phase(0f, "Appui", "Tout le pied porteur sur la marche, l'autre au sol, haltères le long du corps."),
        Phase(0.5f, "Poussée", "Pousser dans le pied d'appui, buste droit, sans élan du tronc."),
        Phase(1f, "Debout sur la marche", "Les deux pieds sur la marche, genoux tendus, buste droit."),
    )

    private fun solve(phase: Float, trunkExtra: Float = 0f): Pose {
        val p = ease(phase)
        val nearAnkle = driveAnkleOnBox
        // Pied libre : sol → box.
        val farAnkle = lerp(trailAnkleFloor, Vec(driveAnkleOnBox.x - 50f, boxTop - Bones.ANKLE_HEIGHT), p) + FAR
        val standYBox = boxTop - Bones.ANKLE_HEIGHT - STRAIGHT_LEG
        val startHipY = (driveAnkleOnBox.y + trailAnkleFloor.y) / 2f - Bones.THIGH * 0.55f
        val hip = Vec(
            lerp(driveAnkleOnBox.x - 40f, driveAnkleOnBox.x - 20f, p),
            lerp(startHipY, standYBox, p),
        )
        val trunk = deg(-90f + trunkExtra + lerp(3f, 2f, p))
        // Genou d'appui : fléchi au départ (~70°), tendu en haut.
        val wrist = hip + Vec.dir(trunk) * 40f + Vec.dir(trunk).rot(deg(90f)) * 90f + Vec(0f, 45f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankleNear = nearAnkle, ankleFar = farAnkle,
            footNear = 0f, footFar = 0f,
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Élan du tronc / buste qui penche pour monter.
        FaultKind.TORSO_COLLAPSE -> solve(phase, trunkExtra = 30f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        // Repère « dessus de box » via BENCH (pas d'Anchor.BOX) — documenté dans le guide.
        Anchor.BENCH -> Vec((boxX0 + boxX1) / 2f, boxTop)
        Anchor.FLOOR -> Vec(trailAnkleFloor.x, FLOOR)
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

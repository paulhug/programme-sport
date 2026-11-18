package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Mouvements L-CL-37 pour les guides JSON L-CL-35 devenus exploitables.
 *
 * Candidats : enregistrés dans [ExerciseMotions.CANDIDATES], pas dans [ExerciseMotions.ALL]
 * (parité Motions3D / Guides.IDS inchangée — admission publique = Codex).
 *
 * Provenance visuelle : SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 *
 * L-CL-41 : `leg_press`, `lat_pulldown` candidats (check+fault) — hors ALL/IDS
 * non branchable fidèlement depuis [ExerciseMotion] sans AuthoredSpec/MachineKit.
 */

private const val FLOOR = 930f

/**
 * Pose avec jambes (et éventuellement bras) distincts près / loin — fente, etc.
 *
 * [facing] reprend le sens du ventral de [Pose] : +1 = ventral vers le plafond (supin),
 * −1 = ventral vers le tapis (prone, appui sur les mains / sur le ventre). Il décide de la
 * normale avant du tronc, donc du dessin 2D **et** de l'axe avant du corps en 3D
 * (`Solve3.pose`).
 */
internal fun solveSplitPose(
    hip: Vec, trunk: Float, neck: Float, head: Float,
    ankleNear: Vec, ankleFar: Vec, footNear: Float, footFar: Float,
    knee: (Vec) -> Float,
    wristNear: Vec, wristFar: Vec = wristNear,
    handNear: Float?, handFar: Float? = handNear,
    elbow: (Vec) -> Float,
    grip: Pose.Grip = Pose.Grip.FIST, tucked: Boolean = false,
    farOffset: Vec = FAR, armScale: Float = 1f,
    facing: Int = 1,
): Pose {
    val axis = Vec.dir(trunk)
    val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
    val upper = Bones.UPPER_ARM * armScale
    val farHip = hip + farOffset
    val farShoulder = shoulder + farOffset
    val legN = pick(hip, ankleNear, Bones.THIGH, Bones.SHANK, knee)
    val legF = pick(farHip, ankleFar, Bones.THIGH, Bones.SHANK, knee)
    val armN = pick(shoulder, wristNear, upper, Bones.FOREARM, elbow)
    val armF = pick(farShoulder, wristFar, upper, Bones.FOREARM, elbow)
    return Pose(
        hip = hip, trunk = trunk, neck = neck, head = head,
        thigh = mapOf(Near.NEAR to legN.first, Near.FAR to legF.first),
        shank = mapOf(Near.NEAR to legN.second, Near.FAR to legF.second),
        foot = mapOf(Near.NEAR to footNear, Near.FAR to footFar),
        upperArm = mapOf(Near.NEAR to armN.first, Near.FAR to armF.first),
        forearm = mapOf(Near.NEAR to armN.second, Near.FAR to armF.second),
        hand = mapOf(Near.NEAR to (handNear ?: armN.second), Near.FAR to (handFar ?: armF.second)),
        facing = facing,
        grip = grip, tucked = tucked,
        upperArmScale = Near.entries.associateWith { armScale },
        farShift = farOffset,
    )
}


/**
 * Cheville 2D telle que la tête des métatarsiens soit à [ball] pour l'angle de pied [footAngle]
 * (mêmes repères que [Body3D.BALL_FRONT] / [Bones.ANKLE_HEIGHT] — fente, bulgare, step-up).
 */
internal fun ankleFromBall(ball: Vec, footAngle: Float): Vec {
    val f = Vec.dir(footAngle)
    val n = f.rot(deg(90f))
    return ball - f * 72f - n * Bones.ANKLE_HEIGHT
}

/**
 * Cheville 2D pour pied à plat sur une surface horizontale à [supportY] (talon + avant-pied).
 */
internal fun ankleOnFlat(ankleX: Float, supportY: Float): Vec =
    Vec(ankleX, supportY - Bones.ANKLE_HEIGHT)

// ─── reverse_lunge ───────────────────────────────────────────────────────────

object ReverseLunge : ExerciseMotion {
    override val exerciseId = "reverse_lunge"
    override val nameFr = "Fente arrière"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "genou avant"
    override val floorY = FLOOR
    /** Pied avant fixe dès le départ (pas de glissement ni téléportation). */
    private val frontAnkle = Vec(660f, FLOOR - Bones.ANKLE_HEIGHT)
    /**
     * Géométrie du bas (relevé moteur 3D) : pas arrière d'environ 1,7 cuisse, tibia avant incliné d'environ 25°, cuisse
     * arrière presque verticale, genou arrière à une dizaine de centimètres du sol, talon arrière levé de 68° — les deux
     * chevilles restent sous 40° de flexion dorsale. Le pas d'origine (32 cm) les pliait à 55°.
     */
    private const val BACK_BALL_X = 149f
    private const val BACK_HEEL_RISE_DEG = 68f
    /** Bassin en bas : en arrière de la cheville avant, à cette hauteur au-dessus d'elle. */
    private const val BOTTOM_HIP_BEHIND = 154f
    private const val BOTTOM_HIP_DROP = 212f
    override val phases = listOf(
        Phase(0f, "Départ", "Debout, pieds sous les hanches, gainage, regard devant."),
        Phase(0.5f, "Descente", "Un pas arrière, descente verticale, genou avant dans l'axe."),
        Phase(1f, "Bas", "Cuisse avant proche de l'horizontale, genou arrière proche du sol, talon avant au sol."),
    )

    /**
     * Pied arrière : il recule à plat puis bascule sur l'avant-pied, qui reste posé au sol ; la cheville monte
     * d'autant que le talon se lève (pivot sur la tête des métatarsiens). Une cheville gardée à hauteur de pied à plat
     * enfonçait l'avant-pied de 3 cm sous le sol en bas, et pliait la cheville arrière à 69° (relevé moteur 3D).
     */
    private fun backFoot(p: Float): Pair<Vec, Float> {
        val ballX = lerp(frontAnkle.x - 40f, BACK_BALL_X, p)
        val a = deg(BACK_HEEL_RISE_DEG * p)
        // Sole : tête des métatarsiens sur le sol (repères partagés [ankleFromBall]).
        val ball = Vec(ballX + 72f, FLOOR)
        return ankleFromBall(ball, a) to a
    }

    private fun solve(phase: Float): Pose {
        val p = ease(phase)
        // Cheville arrière : orteils au sol, sans +8 qui abaissait l'appui et laissait le genou
        // traverser le sol (contrôle L-CL-37). Le genou arrière reste « proche du sol » via hip.y.
        val (backAnkle, backFoot) = backFoot(p)
        // Hanche : entre les deux appuis au départ, puis descente presque verticale au-dessus du pied arrière.
        val standY = FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG
        val bottomY = FLOOR - Bones.ANKLE_HEIGHT - BOTTOM_HIP_DROP
        val hip = Vec(lerp(frontAnkle.x - 20f, frontAnkle.x - BOTTOM_HIP_BEHIND, p), lerp(standY, bottomY, p))
        val trunk = deg(lerp(-90f, -84f, p))
        // Bras libres le long du corps (équilibre), légèrement fléchis.
        val wrist = hip + Vec.dir(trunk) * 40f + Vec.dir(trunk).rot(deg(90f)) * 90f + Vec(0f, 40f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            // Extrémité lointaine décalée comme la hanche lointaine (convention du profil, voir Pose.farShift).
            ankleNear = frontAnkle, ankleFar = backAnkle + FAR,
            footNear = 0f, footFar = backFoot,
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = null, elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Buste effondré : tronc beaucoup plus incliné vers l'avant.
        FaultKind.TORSO_COLLAPSE -> {
            val base = solve(phase)
            val trunk = base.trunk + deg(28f)
            solveSplitPose(
                hip = base.hip, trunk = trunk, neck = trunk + deg(8f), head = trunk + deg(14f),
                ankleNear = frontAnkle,
                ankleFar = backFoot(ease(phase)).first + FAR,
                footNear = 0f, footFar = backFoot(ease(phase)).second,
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { -it.y }, farOffset = FAR,
            )
        }
        else -> null
    }
    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(frontAnkle.x + 32f, FLOOR)
        else -> null
    }
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 80f, 900f, c, ops)
        Equipment2027.mat(FLOOR, 110f, 860f, c, ops)
    }
}

// ─── bar_row ─────────────────────────────────────────────────────────────────

object BarRow : ExerciseMotion {
    override val exerciseId = "bar_row"
    override val nameFr = "Rowing barre penché"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "barre"
    override val floorY = FLOOR
    private val ankle = Vec(500f, FLOOR - Bones.ANKLE_HEIGHT)
    private val trunk = deg(-28f) // ~62° de la verticale, charnière stable
    override val phases = listOf(
        Phase(0f, "Bras allongés", "Buste incliné, dos neutre, barre pendante bras tendus."),
        Phase(0.5f, "Tirage", "Coudes près du corps, barre vers le bas du torse."),
        Phase(1f, "Haut", "Barre au contact du bas du torse, omoplates serrées."),
    )

    private fun solve(phase: Float): Pose {
        val p = ease(phase)
        val hipX = ankle.x + 40f
        val hipY = ankle.y - sqrt(STRAIGHT_LEG.let { it * it } - (ankle.x - hipX).let { it * it }.coerceAtMost(STRAIGHT_LEG * STRAIGHT_LEG - 1f))
        // Soft knees: slightly shorter than straight.
        val hip = Vec(hipX, hipY + 18f)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Bar hangs under shoulder (arms long) → pulled to lower torso.
        val hang = Vec(shoulder.x + 8f, shoulder.y + (Bones.UPPER_ARM + Bones.FOREARM) * 0.92f)
        val top = hip + axis * 90f + axis.rot(deg(90f)) * 55f
        val bar = lerp(hang, top, p)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(6f), head = trunk + deg(10f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = bar + Vec(0f, 18f), handAngle = deg(90f), elbow = { -it.x },
            armScale = lerp(1f, 0.72f, p),
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.ROUNDED_BACK -> {
            val p = ease(phase)
            val hipX = ankle.x + 40f
            val hipY = ankle.y - sqrt(STRAIGHT_LEG.let { it * it } - (ankle.x - hipX).let { it * it }.coerceAtMost(STRAIGHT_LEG * STRAIGHT_LEG - 1f))
            val hip = Vec(hipX, hipY + 18f)
            val rounded = trunk + deg(22f) // plus horizontal / dos rond
            val axis = Vec.dir(rounded)
            val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
            val hang = Vec(shoulder.x + 8f, shoulder.y + (Bones.UPPER_ARM + Bones.FOREARM) * 0.92f)
            val top = hip + axis * 90f + axis.rot(deg(90f)) * 55f
            val bar = lerp(hang, top, p)
            solvePose(
                hip = hip, trunk = rounded, neck = rounded + deg(18f), head = rounded + deg(28f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = bar + Vec(0f, 18f), handAngle = deg(90f), elbow = { -it.x },
                armScale = lerp(1f, 0.72f, p),
            )
        }
        else -> null
    }
    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR) - Vec(0f, 18f)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> tracked(pose)
        Anchor.FLOOR -> Vec(ankle.x + 34f, FLOOR)
        else -> null
    }
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(FLOOR, 160f, 860f, c, ops)
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        Equipment2027.barbellFar(tracked(pose), c, alpha, ops)
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        Equipment2027.barbellNear(tracked(pose), c, alpha, ops)
}

// ─── strict_press ────────────────────────────────────────────────────────────

object StrictPress : ExerciseMotion {
    override val exerciseId = "strict_press"
    override val nameFr = "Développé militaire barre"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "barre"
    override val floorY = FLOOR
    private val ankle = Vec(500f, FLOOR - Bones.ANKLE_HEIGHT)
    override val phases = listOf(
        Phase(0f, "Départ", "Barre aux épaules, coudes devant, gainage, jambes tendues sans élan."),
        Phase(0.5f, "Poussée", "Barre monte devant le visage ; la tête passe sous la trajectoire."),
        Phase(1f, "Verrouillage", "Bras tendus au-dessus de la tête, bassin neutre, sans cambrure."),
    )

    /**
     * Verrouillage : poignet à bras tendus (« bras tendus au-dessus de la tête ») — la corde des deux os moins le jeu d'un
     * membre tendu ; la barre est 18 unités au-dessus du poignet. À 0,96 de l'allonge, le coude restait plié de 44° en
     * haut (relevé moteur 3D).
     */
    private val LOCKOUT_REACH = Bones.UPPER_ARM + Bones.FOREARM - 2f

    private fun standHip(): Vec {
        val hipX = ankle.x + 8f
        val hipY = ankle.y - sqrt(STRAIGHT_LEG * STRAIGHT_LEG - (ankle.x - hipX).let { it * it })
        return Vec(hipX, hipY)
    }

    private fun solve(phase: Float): Pose {
        val p = ease(phase)
        val hip = standHip()
        val trunk = deg(lerp(-90f, -88f, p)) // légère ouverture en haut, pas de cambrure
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Départ : barre au rack avant (devant les épaules). Fin : bras tendus au-dessus.
        val start = shoulder + axis.rot(deg(90f)) * 28f + Vec(0f, -10f)
        val lock = Vec(shoulder.x + 6f, shoulder.y - LOCKOUT_REACH - 18f)
        val bar = lerp(start, lock, p)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(4f, 2f, p)), head = trunk + deg(lerp(6f, 2f, p)),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = bar + Vec(0f, 18f), handAngle = null, elbow = { it.x },
            armScale = lerp(0.78f, 1f, p),
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Cambrure pour finir : bassin en avant, tronc penché en arrière au verrouillage.
        FaultKind.LOCKOUT_HYPEREXTENSION -> {
            val p = ease(phase)
            val hip = standHip() + Vec(36f, 0f)
            val trunk = deg(lerp(-90f, -112f, p))
            val axis = Vec.dir(trunk)
            val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
            val start = shoulder + axis.rot(deg(90f)) * 28f + Vec(0f, -10f)
            val lock = Vec(shoulder.x + 6f, shoulder.y - LOCKOUT_REACH - 18f)
            val bar = lerp(start, lock, p)
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(lerp(4f, -8f, p)), head = trunk + deg(lerp(6f, -12f, p)),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = bar + Vec(0f, 18f), handAngle = null, elbow = { it.x },
                armScale = lerp(0.78f, 1f, p),
            )
        }
        // Élan jambes : genoux fléchis, hanche qui avance — plus un strict press.
        FaultKind.KIPPING -> {
            val p = ease(phase)
            // Hanche plus haute / avant + genou fléchi (x genou avancé) = élan jambes.
            val hip = standHip() + Vec(28f, 22f)
            val trunk = deg(lerp(-88f, -96f, p))
            val axis = Vec.dir(trunk)
            val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
            val start = shoulder + axis.rot(deg(90f)) * 28f + Vec(0f, -10f)
            val lock = Vec(shoulder.x + 6f, shoulder.y - LOCKOUT_REACH - 18f)
            val bar = lerp(start, lock, p)
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(6f),
                ankle = ankle, footAngle = 0f,
                knee = { it.x + 48f },
                wrist = bar + Vec(0f, 18f), handAngle = null, elbow = { it.x },
                armScale = lerp(0.78f, 1f, p),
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
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(FLOOR, 160f, 860f, c, ops)
    /**
     * De loin, on ne dessine que la **jante** du disque (r = 117) : le disque plein passait sur le
     * visage au départ (rejet L-CL-44). La jante dit « barre lestée » sans masquer la tête.
     */
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val far = tracked(pose) + Vec(7f, -5f)
        ops += DrawOp.StrokePath(Smooth.circle(far, 117f), c.rim, 1.6f, 0.45f * alpha)
        ops += DrawOp.StrokePath(Smooth.circle(far, 112f), c.plate.third, 6f, 0.3f * alpha)
    }
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        Equipment2027.barSection(tracked(pose) + Vec(0f, 18f), c, alpha, ops)
}

// ─── hip_thrust ──────────────────────────────────────────────────────────────

object HipThrust : ExerciseMotion {
    override val exerciseId = "hip_thrust"
    override val nameFr = "Hip thrust"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = FLOOR
    /** Banc en travers : appui du haut du dos. */
    internal val benchTop = FLOOR - Equipment2027.BENCH_TOP + 20f
    internal val benchX0 = 160f
    internal val benchX1 = 320f
    /** Articulation de l'épaule posée sur le bord du banc : pivot du mouvement. */
    private val shoulderOnBench = Vec((benchX0 + benchX1) / 2f + 20f, benchTop - 8f)
    /** Hanche → épaule (repère du tronc) : la hanche tourne autour de l'épaule posée, à cette distance exacte. */
    private val trunkReach = kotlin.math.hypot(Bones.SHOULDER.x, Bones.SHOULDER.y)
    private val hipLowY = FLOOR - 120f
    private val hipHighY = shoulderOnBench.y - 8f
    private fun hipAt(y: Float) = Vec(shoulderOnBench.x + sqrt(trunkReach * trunkReach - (y - shoulderOnBench.y).let { it * it }), y)
    /** Tronc qui pose exactement l'épaule du gréement sur le pivot du banc. */
    private fun trunkTo(hip: Vec) = kotlin.math.atan2(shoulderOnBench.y - hip.y, shoulderOnBench.x - hip.x) -
        kotlin.math.atan2(Bones.SHOULDER.x, Bones.SHOULDER.y)
    /** Pieds : en haut, tibias verticaux (genou au-dessus de la cheville), cuisse à sa longueur depuis la hanche haute. */
    private val ankle = run {
        val ankleY = FLOOR - Bones.ANKLE_HEIGHT
        val kneeY = ankleY - Bones.SHANK
        Vec(hipAt(hipHighY).x + sqrt(Bones.THIGH * Bones.THIGH - (kneeY - hipHighY).let { it * it }), ankleY)
    }
    override val phases = listOf(
        Phase(0f, "Bassin bas", "Haut du dos sur le banc, fessiers proches du sol, tibias stables."),
        Phase(0.5f, "Poussée", "Bassin monte, barre sur le pli de hanche, gainage."),
        Phase(1f, "Haut", "Épaules–bassin–genoux alignés, sans hyperlordose."),
    )

    private fun solve(phase: Float): Pose {
        val p = ease(phase)
        // Hanche : bas près du sol → haut aligné sous les épaules.
        val hip = hipAt(lerp(hipLowY, hipHighY, p))
        val trunk = trunkTo(hip)
        // Mains sur la barre au pli de hanche.
        val crease = hip + Vec.dir(trunk).rot(deg(90f)) * 8f
        val bar = crease
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(-8f, -4f, p)), head = trunk + deg(lerp(-12f, -6f, p)),
            ankle = ankle, footAngle = 0f, knee = { -it.y },
            wrist = bar + Vec(0f, -6f), handAngle = deg(90f), elbow = { it.y },
            armScale = 0.85f,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.LOCKOUT_HYPEREXTENSION -> {
            val p = ease(phase)
            val raisedHip = hipAt(lerp(hipLowY, shoulderOnBench.y - 36f, p)) // trop haut / cambrure
            val trunk = trunkTo(raisedHip) + deg(-18f)
            // La cambrure fautive pivote autour de l'épaule posée ; elle ne décolle pas le dos du banc.
            val hip = hipForShoulder(shoulderOnBench, trunk)
            val crease = hip + Vec.dir(trunk).rot(deg(90f)) * 8f
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(lerp(-8f, 20f, p)), head = trunk + deg(lerp(-12f, 28f, p)),
                ankle = ankle, footAngle = 0f, knee = { -it.y },
                wrist = crease + Vec(0f, -6f), handAngle = deg(90f), elbow = { it.y },
                armScale = 0.85f,
            )
        }
        FaultKind.HEAD_LIFTED -> {
            val base = solve(phase)
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(42f), head = base.trunk + deg(58f),
                ankle = ankle, footAngle = 0f, knee = { -it.y },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
                armScale = 0.85f,
            )
        }
        else -> null
    }
    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> {
            val p = pose
            p.hip + Vec.dir(p.trunk).rot(deg(90f)) * 8f
        }
        Anchor.BENCH -> Vec((benchX0 + benchX1) / 2f, benchTop)
        Anchor.FLOOR -> Vec(ankle.x + 32f, FLOOR)
        else -> null
    }
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 120f, 900f, c, ops)
        val sp = SupportPlacement("bench", benchX0, benchX1, benchTop, across = true)
        EquipmentKit2027.support(sp, front = false, frameTop = 40f, c = c, ops = ops)
    }
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val bar = pose.hip + Vec.dir(pose.trunk).rot(deg(90f)) * 8f
        val h = HeldPlacement("barbell", bar, 0f, far = false, grip = "pronation", pad = true)
        EquipmentKit2027.held(h, front = false, c = c, alpha = alpha, ops = ops)
    }
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val bar = pose.hip + Vec.dir(pose.trunk).rot(deg(90f)) * 8f
        val h = HeldPlacement("barbell", bar, 0f, far = false, grip = "pronation", pad = true)
        EquipmentKit2027.held(h, front = true, c = c, alpha = alpha, ops = ops, head = pose.headPivot)
    }
}

// ─── bar_rdl ─────────────────────────────────────────────────────────────────

object BarRdl : ExerciseMotion {
    override val exerciseId = "bar_rdl"
    override val nameFr = "Soulevé de terre roumain barre"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "barre"
    override val floorY = FLOOR
    private val ankle = Vec(480f, FLOOR - Bones.ANKLE_HEIGHT)
    private val midfoot = ankle.x + 34f
    private const val ARM = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
    override val phases = listOf(
        Phase(0f, "Debout", "Barre contre les cuisses, hanches tendues, genoux légèrement fléchis."),
        Phase(0.5f, "Descente", "Fesses en arrière, barre près des jambes, dos neutre."),
        Phase(1f, "Bas", "Barre sous les genoux ou mi-tibia, tension ischio, sans arrondir."),
    )

    private fun shoulderOffset(trunk: Float): Vec {
        val axis = Vec.dir(trunk)
        return axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
    }

    private fun solve(phase: Float): Pose {
        val p = ease(phase)
        // Soft knee fixed (~16°), hinge at hip. Trunk from vertical 0 → ~74° (authored).
        val trunkFromVert = lerp(0f, 74f, p)
        val trunk = deg(trunkFromVert - 90f)
        val soft = STRAIGHT_LEG - 14f
        val hipX = midfoot - 8f - lerp(0f, 110f, p) // hips travel back
        val hipY = ankle.y - sqrt((soft * soft - (ankle.x - hipX).let { it * it }).coerceAtLeast(1f))
        val hip = Vec(hipX, hipY)
        val off = shoulderOffset(trunk)
        val shoulder = hip + off
        // Arms hang ; bar stays over midfoot / against legs.
        val barX = midfoot + 2f
        val dx = (barX - shoulder.x).coerceIn(-ARM * 0.85f, ARM * 0.85f)
        val wrist = Vec(shoulder.x + dx, shoulder.y + sqrt((ARM * ARM - dx * dx).coerceAtLeast(1f)))
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { -it.x },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.ROUNDED_BACK -> {
            val p = ease(phase)
            val trunkFromVert = lerp(0f, 74f, p) + 20f
            val trunk = deg(trunkFromVert - 90f)
            val soft = STRAIGHT_LEG - 14f
            val hipX = midfoot - 8f - lerp(0f, 110f, p)
            val hipY = ankle.y - sqrt((soft * soft - (ankle.x - hipX).let { it * it }).coerceAtLeast(1f))
            val hip = Vec(hipX, hipY)
            val off = shoulderOffset(trunk)
            val shoulder = hip + off
            val barX = midfoot + 2f
            val dx = (barX - shoulder.x).coerceIn(-ARM * 0.85f, ARM * 0.85f)
            val wrist = Vec(shoulder.x + dx, shoulder.y + sqrt((ARM * ARM - dx * dx).coerceAtLeast(1f)))
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(22f), head = trunk + deg(34f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = wrist, handAngle = deg(90f), elbow = { -it.x },
            )
        }
        FaultKind.BAR_AWAY_FROM_LEGS -> {
            val p = ease(phase)
            val trunkFromVert = lerp(0f, 74f, p)
            val trunk = deg(trunkFromVert - 90f)
            val soft = STRAIGHT_LEG - 14f
            val hipX = midfoot - 8f - lerp(0f, 110f, p)
            val hipY = ankle.y - sqrt((soft * soft - (ankle.x - hipX).let { it * it }).coerceAtLeast(1f))
            val hip = Vec(hipX, hipY)
            val off = shoulderOffset(trunk)
            val shoulder = hip + off
            val barX = midfoot + 70f // loin des jambes
            val dx = (barX - shoulder.x).coerceIn(-ARM * 0.85f, ARM * 0.85f)
            val wrist = Vec(shoulder.x + dx, shoulder.y + sqrt((ARM * ARM - dx * dx).coerceAtLeast(1f)))
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = wrist, handAngle = deg(90f), elbow = { -it.x },
            )
        }
        else -> null
    }
    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR) + Vec(0f, 18f)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> tracked(pose)
        Anchor.FLOOR -> Vec(midfoot, FLOOR)
        else -> null
    }
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(FLOOR, 160f, 860f, c, ops)
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        Equipment2027.barbellFar(tracked(pose), c, alpha, ops)
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        Equipment2027.barbellNear(tracked(pose), c, alpha, ops)
}

// ─── front_plank (statique) ──────────────────────────────────────────────────

object FrontPlank : ExerciseMotion {
    override val exerciseId = "front_plank"
    override val nameFr = "Gainage sur avant-bras"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = FLOOR
    override val farOffset = Vec(10f, -6f)
    /** Main au sol devant ; coude au sol sous l'épaule (avant-bras horizontal). */
    private val wrist = Vec(820f, FLOOR - 18f)
    private val ankleY = FLOOR - 100f
    private val body = STRAIGHT_LEG
    private val reach = body + Bones.SHOULDER.y
    /**
     * Épaule au-dessus du coude : hauteur = allonge du bras moins l'avant-bras au sol
     * (≈ pompe en haut, mais appuis plus bas → épaules un peu plus basses).
     */
    private val topShoulder = Vec(
        wrist.x - Bones.FOREARM * 0.9f,
        wrist.y - sqrt((Bones.UPPER_ARM * 0.98f).let { it * it } - 4f),
    )
    private val ankleX: Float = run {
        val a = asin(((ankleY - topShoulder.y) / reach).coerceIn(-1f, 1f))
        topShoulder.x - reach * cos(a)
    }
    override val phases = listOf(
        Phase(0f, "Mise en tension", "Avant-bras et orteils au sol, corps aligné talons–tête."),
        Phase(0.5f, "Maintien", "Respirer, ligne tenue, bassin ni tombé ni trop haut."),
        Phase(1f, "Maintien", "Même ligne : gainage isométrique, pas de fausse course."),
    )

    /** Genoux au sol — installation. */
    private fun kneesDown(): Pose {
        val ankle = Vec(520f, FLOOR - 70f)
        val hip = Vec(640f, FLOOR - 170f)
        val trunk = deg(12f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankle = ankle, footAngle = deg(40f), knee = { it.y },
            wrist = wrist, handAngle = 0f, elbow = { it.y },
            grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset, armScale = 0.9f,
        )
    }

    /** `hipDy` : bassin affaissé (> 0) ou en pointe (< 0). Coude préféré vers le sol. */
    private fun hold(hipDy: Float = 0f, neckD: Float = deg(4f), headD: Float = deg(8f)): Pose {
        val ankle = Vec(ankleX, ankleY)
        val a = asin(((ankleY - topShoulder.y) / reach).coerceIn(-1f, 1f))
        val straight = ankle + Vec.dir(-a) * body
        val sh = topShoulder
        val axisGuess = kotlin.math.atan2(sh.y - straight.y, sh.x - straight.x)
        val hip0 = hipForShoulder(sh, axisGuess)
        val hip = hip0 + Vec(0f, hipDy)
        val trunk = kotlin.math.atan2(sh.y - hip.y, sh.x - hip.x)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + neckD, head = trunk + headD,
            ankle = ankle, footAngle = deg(70f), knee = { it.y },
            wrist = wrist, handAngle = 0f, elbow = { it.y },
            grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset, armScale = 0.95f,
        )
    }

    override fun sagittal(phase: Float): Pose = hold()

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.SAGGING_HIPS -> hold(hipDy = 48f)
        FaultKind.PIKED_HIPS -> hold(hipDy = -52f)
        FaultKind.HEAD_DROPPED -> hold(neckD = deg(34f), headD = deg(52f))
        else -> null
    }

    override fun sagittalSetup(): Pose = kneesDown()
    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float): Vec? = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, FLOOR)
        else -> null
    }
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 40f, 960f, c, ops)
        Equipment2027.mat(FLOOR, 60f, 900f, c, ops)
    }
}

object Dips : ExerciseMotion {
    override val exerciseId = "dips"
    override val nameFr = "Dips aux barres parallèles"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "épaule"
    override val floorY = FLOOR
    override val farOffset = Vec(9f, -5f)
    override val sideBySideDx = -420f
    private val barY = FLOOR - 560f // matches poses2027 height ~560
    /** Hauteur minimale de la cheville au-dessus du sol : pied relâché compris, il reste ≥ 5 cm sous les orteils. */
    private const val FEET_CLEARANCE = 150f
    internal val grip = Vec(520f, barY)
    /** Demi-longueur des barres parallèles autour de la prise (décor de profil et 3D). */
    internal const val BAR_HALF_LENGTH = 170f
    override val levelGuide = barY to "hauteur des barres"
    override val phases = listOf(
        Phase(0f, "Verrouillage", "Bras tendus, épaules basses, corps gainé entre les barres."),
        Phase(0.3f, "Descente", "Coudes vers l'arrière, le torse s'incline vers l'avant."),
        Phase(0.65f, "Descente basse", "Le corps descend entre les barres, les coudes fléchissent."),
        Phase(1f, "Bas", "Épaules au niveau des coudes ou juste au-dessus, bassin sous les genoux."),
    )

    /**
     * Pied pendant, relâché : la pointe regarde vers le bas devant (flexion plantaire), comme sur les
     * pointes. L'ancien angle déduit du tibia pivotait vers le haut en bas de répétition (pieds
     * « projetés ») : le buste s'incline et le tibia change d'axe, l'angle absolu ne suivait pas.
     */
    private fun solve(phase: Float): Pose {
        val p = ease(phase)
        // Poignets ancrés sur les barres (cible IK constante, comme PullUp).
        val wrist = grip + Vec(0f, 18f)
        val arm = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
        // Verrouillage : épaules au-dessus des mains, bras presque tendus.
        val topShoulder = Vec(wrist.x + 26f, wrist.y - arm * 0.93f)
        // Bas : le corps descend entre les barres, les coudes fléchissent vers l'arrière (McKenzie 2022 :
        // flexion de coude ≈ 115° au point le plus bas).
        // L'épaule descend entre les barres ; elle ne passe jamais à moins de 50 unités du poignet
        // (portée minimale du bras), sinon la cinématique inverse n'atteint plus la barre.
        val bottomShoulder = Vec(wrist.x + 78f, wrist.y + 55f)
        val shoulder = lerp(topShoulder, bottomShoulder, p)
        // Torse : ≈ 35° d'inclinaison vers l'avant au bas (McKenzie 2022), vertical au verrouillage.
        val trunk = deg(lerp(-92f, -55f, p))
        val hip = hipForShoulder(shoulder, trunk)
        // Cuisses : de la verticale (haut) à la verticale légèrement en avant (bas).
        val thigh = trunk + deg(lerp(150f, 142f, p))
        val kneePt = hip + Vec.dir(thigh) * Bones.THIGH
        // Tibias : verticaux (haut) puis repliés vers l'arrière (bas), pour que l'avant-pied reste
        // loin du sol. La boucle travaille en DEGRÉS.
        var shinDeg = lerp(138f, 215f, p)
        var ankle = kneePt + Vec.dir(deg(shinDeg)) * Bones.SHANK
        while (ankle.y > FLOOR - 150f && shinDeg < 235f) {
            shinDeg += 1f
            ankle = kneePt + Vec.dir(deg(shinDeg)) * Bones.SHANK
        }
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            // Le pied est à 90° du tibia (pied relâché) : la cheville reste dans sa plage 3D et
            // la pointe ne part plus vers le haut au bas de la répétition.
            ankle = ankle, footAngle = deg(shinDeg) - deg(75f), knee = { it.x },
            wrist = wrist, handAngle = deg(-90f), elbow = { it.x },
            farOffset = farOffset,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Élan des jambes : genoux remontés / jambes lancées vers l'avant.
        FaultKind.KIPPING -> {
            val base = solve(phase)
            val thigh = base.trunk + deg(100f)
            val kneePt = base.hip + Vec.dir(thigh) * Bones.THIGH
            val ankle = kneePt + Vec.dir(thigh + deg(40f)) * Bones.SHANK
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = Vec(ankle.x, minOf(ankle.y, FLOOR - 90f)), footAngle = deg(75f), knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(-90f), elbow = { it.x },
                farOffset = farOffset,
            )
        }
        else -> null
    }
    override fun tracked(pose: Pose) = pose.shoulder
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> grip
        else -> null
    }
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 100f, 900f, c, ops)
        val sp = SupportPlacement("dip_bars", grip.x - BAR_HALF_LENGTH, grip.x + BAR_HALF_LENGTH, grip.y, point = grip)
        EquipmentKit2027.support(sp, front = false, frameTop = 40f, c = c, ops = ops)
    }
    override fun settingTop(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val sp = SupportPlacement("dip_bars", grip.x - BAR_HALF_LENGTH, grip.x + BAR_HALF_LENGTH, grip.y, point = grip)
        EquipmentKit2027.support(sp, front = true, frameTop = 40f, c = c, ops = ops)
    }
}

// ─── goblet_squat ────────────────────────────────────────────────────────────

object GobletSquat : ExerciseMotion {
    override val exerciseId = "goblet_squat"
    override val nameFr = "Squat gobelet"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "kettlebell"
    override val floorY = FLOOR
    private val ankle = Vec(500f, FLOOR - Bones.ANKLE_HEIGHT)
    private val midfoot = ankle.x + 32f
    override val phases = listOf(
        Phase(0f, "Debout", "Charge contre la poitrine, coudes bas, pieds largeur d'épaules."),
        Phase(0.5f, "Descente", "Hanches entre les genoux, torse plus vertical qu'au squat arrière."),
        Phase(1f, "Bas", "Profondeur contrôlée, talons au sol, charge toujours contre le sternum."),
    )

    /**
     * Bas du mouvement, tenu par deux consignes à la fois (relevé moteur 3D) : tibia incliné d'au plus 38° (talons au
     * sol, cheville sous 45° de flexion dorsale — le bassin d'origine, au-dessus des pieds, la pliait à 72°) et bassin
     * 90 unités (≈ 17 cm) au-dessus des genoux, dans la profondeur que le guide mesure (15 à 32 cm). Le bassin recule,
     * le buste compense vers l'avant.
     */
    private const val SHIN_TILT_DEG = 38f
    private const val PELVIS_ABOVE_KNEE = 90f
    private val bottomHip: Vec = run {
        val t = deg(SHIN_TILT_DEG)
        val knee = ankle + Vec(Bones.SHANK * kotlin.math.sin(t), -Bones.SHANK * cos(t))
        Vec(knee.x - sqrt(Bones.THIGH * Bones.THIGH - PELVIS_ABOVE_KNEE * PELVIS_ABOVE_KNEE), knee.y - PELVIS_ABOVE_KNEE)
    }
    private val standHipX = midfoot - 20f
    private fun hipAt(p: Float, ankleAt: Vec = ankle): Vec {
        val x = lerp(standHipX, bottomHip.x, p)
        val standY = ankleAt.y - sqrt(STRAIGHT_LEG * STRAIGHT_LEG - (ankleAt.x - x).let { it * it }.coerceAtMost(STRAIGHT_LEG * STRAIGHT_LEG - 1f))
        return Vec(x, lerp(standY, bottomHip.y, p))
    }

    private fun kettleAt(pose: Pose): HeldPlacement {
        // Boule sous les mains : anse refermée par les poings devant la poitrine.
        val hands = pose.wrist(Near.NEAR)
        val down = Vec.dir(deg(90f))
        val ball = hands + down * AuthoredWorld2027.KB_REACH
        return HeldPlacement("kettlebell", ball, deg(90f), far = false, grip = "neutral", inFront = true)
    }

    private fun solve(phase: Float): Pose {
        val p = ease(phase)
        val trunk = deg(lerp(-78f, -55f, 1f - (1f - p) * (1f - p))) // plus vertical que back squat
        val hip = hipAt(p)
        val axis = Vec.dir(trunk)
        // Mains devant sternum (goblet).
        val chest = hip + axis * 200f + axis.rot(deg(90f)) * 50f
        val wrist = chest
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(-2f, -6f, p)), head = trunk + deg(lerp(-4f, -10f, p)),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { -it.y },
            armScale = 0.75f,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.HEELS_UP -> {
            val a = deg(32f)
            val toe = ankle + Vec(100f, Bones.ANKLE_HEIGHT - 6f)
            val lifted = toe - (Vec(100f, Bones.ANKLE_HEIGHT - 6f).rot(a))
            val p = ease(phase)
            val trunk = deg(lerp(-78f, -55f, 1f - (1f - p) * (1f - p)))
            val hip = hipAt(p, lifted)
            val axis = Vec.dir(trunk)
            val chest = hip + axis * 200f + axis.rot(deg(90f)) * 50f
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(lerp(-2f, -6f, p)), head = trunk + deg(lerp(-4f, -10f, p)),
                ankle = lifted, footAngle = a, knee = { it.x },
                wrist = chest, handAngle = deg(90f), elbow = { -it.y },
                armScale = 0.75f,
            )
        }
        FaultKind.ROUNDED_BACK -> {
            val p = ease(phase)
            val trunk = deg(lerp(-78f, -40f, 1f - (1f - p) * (1f - p))) // plus incliné / dos rond
            val hip = hipAt(p)
            val axis = Vec.dir(trunk)
            val chest = hip + axis * 200f + axis.rot(deg(90f)) * 50f
            solvePose(
                hip = hip, trunk = trunk, neck = trunk + deg(22f), head = trunk + deg(34f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = chest, handAngle = deg(90f), elbow = { -it.y },
                armScale = 0.75f,
            )
        }
        else -> null
    }
    override fun tracked(pose: Pose) = kettleAt(pose).center
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(midfoot, FLOOR)
        else -> null
    }
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(FLOOR, 160f, 860f, c, ops)
    override fun equipmentTop(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        EquipmentKit2027.over(kettleAt(pose), c, alpha, ops)
    }
}

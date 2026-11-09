package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-52 — lot 7 des guides animés : `ankle`, `breathing`, `wall_slide`, `hip90`,
 * `cat_cow`. Tous sont des mobilités : le mouvement est lent, la posture tient, et la
 * consigne mesurable est l'angle ou la hauteur qui change.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L52_FLOOR = 930f


/**
 * Mur de plain-pied, dessiné à la main : le kit de matériel n'a pas de « mur » et l'exercice
 * (dos au mur, avant-bras qui glissent) en a besoin pour se lire.
 */
private fun l52Wall(x: Float, floorY: Float, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
    val top = floorY - 900f
    val wall = Smooth.roundRect(Vec(x + 5f, (top + floorY) / 2f), 10f, floorY - top, 3f)
    ops += DrawOp.FillPath(wall, Fill.Solid(c.frame), 0.55f)
    ops += DrawOp.StrokePath(wall, c.ink, 1.2f, 0.5f)
}

// ─── ankle : mobilité de cheville (fente courte face au mur) ─────────────────

/**
 * Mobilité de cheville : fente courte face au mur, le genou d'avant avance vers le mur tandis que
 * le talon reste au sol. Le mouvement se mesure au genou : il avance, le talon ne décolle pas.
 */
object Ankle : ExerciseMotion {
    override val exerciseId = "ankle"
    override val nameFr = "Mobilité de cheville"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "genou d'avant"
    override val floorY = L52_FLOOR

    private val frontAnkle = Vec(600f, L52_FLOOR - Bones.ANKLE_HEIGHT)
    private val backAnkle = Vec(430f, L52_FLOOR - Bones.ANKLE_HEIGHT)
    /** Avance du genou d'avant vers le mur, en unités de rig. */
    private const val KNEE_TRAVEL = 92f

    override val phases = listOf(
        Phase(0f, "Départ", "Fente courte face au mur, pied d'avant à plat, talon au sol."),
        Phase(0.45f, "Avance", "Le genou avance vers le mur, la cheville s'ouvre."),
        Phase(0.75f, "Limite", "Le genou est au-dessus des orteils, le talon reste au sol."),
        Phase(1f, "Retour", "Le genou revient en arrière, la cheville se referme."),
    )

    private fun solve(phase: Float, kneeExtra: Float = 0f): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        // Le genou d'avant avance devant la cheville ; le buste reste vertical.
        val kneeX = frontAnkle.x + KNEE_TRAVEL * t + kneeExtra
        val hip = Vec(500f, L52_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 18f)
        val trunk = deg(lerp(-90f, -86f, t))
        // Genou d'avant : la cuisse descend vers l'avant, le pied reste à plat.
        val frontKnee = Vec(kneeX, frontAnkle.y - 150f + 30f * t)
        val frontFoot = frontAnkle + Vec(0f, 0f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(3f), head = trunk + deg(5f),
            ankleNear = frontFoot, ankleFar = backAnkle + FAR,
            footNear = 0f, footFar = 0f,
            knee = { ankle -> if (ankle.x > 500f) frontKnee.x else ankle.x },
            wristNear = Vec(560f, L52_FLOOR - 260f), wristFar = Vec(560f, L52_FLOOR - 260f) + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le talon se décolle : la charge part sur l'avant-pied.
        FaultKind.HEELS_UP -> solve(phase).let { base ->
            val p = phase.coerceIn(0f, 1f)
            val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
            val lifted = base.ankle(Near.NEAR) + Vec(-26f, -26f)
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(3f), head = base.trunk + deg(5f),
                ankleNear = lifted, ankleFar = base.ankle(Near.FAR),
                footNear = deg(26f), footFar = 0f,
                knee = { ankle -> if (ankle.x > 500f) base.knee(Near.NEAR).x else ankle.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le buste tombe vers le mur : la cheville ne travaille plus.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-62f), neck = deg(-58f), head = deg(-56f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = 0f, footFar = 0f,
                knee = { ankle -> if (ankle.x > 500f) base.knee(Near.NEAR).x else ankle.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(frontAnkle.x + 32f, L52_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L52_FLOOR, 60f, 900f, c, ops)
        // Le mur devant lequel on s'installe.
        val sp = SupportPlacement("bench", 700f, 706f, L52_FLOOR, across = false)
        EquipmentKit2027.support(sp, front = true, frameTop = 0f, c = c, ops = ops)
    }
}

// ─── breathing : respiration calme ───────────────────────────────────────────

/**
 * Respiration calme : debout ou assis, immobile, le souffle fait simplement monter et descendre le
 * buste. Aucun membre ne bouge : c'est la mesure du mouvement qui change.
 */
object Breathing : ExerciseMotion {
    override val exerciseId = "breathing"
    override val nameFr = "Respiration calme"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.SHOULDER
    override val trackedFr = "épaules"
    override val floorY = L52_FLOOR

    private val ankle = Vec(520f, L52_FLOOR - Bones.ANKLE_HEIGHT)
    /** Amplitude du mouvement respiratoire : quelques centimètres. */
    private const val RISE = 26f

    override val phases = listOf(
        Phase(0f, "Repos", "Souffle naturel, épaules lourdes, ventre relâché."),
        Phase(0.45f, "Inspiration", "Le souffle entre lentement, le buste se soulève d'un doigt."),
        Phase(0.75f, "Souffle", "L'air ressort lentement, le buste redescend."),
        Phase(1f, "Repos", "Retour au souffle naturel, on relâche tout."),
    )

    private fun solve(phase: Float, riseExtra: Float = 0f): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.45f) ease(p / 0.45f) else if (p <= 0.75f) 1f - ease((p - 0.45f) / 0.3f) else ease((1f - p) / 0.25f)
        val hip = Vec(520f, ankle.y - STRAIGHT_LEG + RISE * t + riseExtra)
        val trunk = deg(lerp(-90f, -89f, t))
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = Vec(548f, hip.y - 40f), handAngle = deg(90f), elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les épaules montent à chaque souffle : c'est un souffle du haut du dos.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(26f), head = base.trunk + deg(40f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Le souffle est forcé : le buste part en avant.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-72f), neck = deg(-68f), head = deg(-66f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.CHEST -> pose.shoulder
        Anchor.FLOOR -> Vec(ankle.x + 32f, L52_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L52_FLOOR, 60f, 900f, c, ops)
    }
}

// ─── wall_slide : glissement des bras au mur ─────────────────────────────────

/**
 * Glissement des bras au mur : debout face au mur, les avant-bras montent le long du mur du bas
 * vers le haut, coudes fixes à hauteur d'épaules, sans creuser les lombaires.
 */
object WallSlide : ExerciseMotion {
    override val exerciseId = "wall_slide"
    override val nameFr = "Glissement des bras au mur"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.SHOULDER
    override val trackedFr = "mains"
    override val floorY = L52_FLOOR

    private val ankle = Vec(560f, L52_FLOOR - Bones.ANKLE_HEIGHT)
    private val hip = Vec(560f, ankle.y - STRAIGHT_LEG)
    /**
     * Le mur est DERRIÈRE le personnage : dos au mur (source ACE, « pressing your back and head
     * flat against a wall »), les avant-bras glissent le long du mur à hauteur d'épaules.
     * Le personnage regarde à droite (facing = +1) : son dos est donc à gauche, le mur à gauche
     * de lui — un peu en avant pour que le panneau reste derrière le buste.
     */
    private const val WALL_X = 424f

    override val phases = listOf(
        Phase(0f, "Bas", "Dos au mur, avant-bras au mur, coudes pliés à 90°."),
        Phase(0.45f, "Montée", "Les mains remontent le long du mur, coudes fixes."),
        Phase(0.75f, "Haut", "Les bras sont presque tendus, épaules basses."),
        Phase(1f, "Descente", "Les mains redescendent aussi lentement."),
    )

    private fun solve(phase: Float, shift: Float = 0f): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val trunk = deg(-90f)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Le coude reste à hauteur d'épaule et part vers l'AVANT du buste ; l'avant-bras,
        // lui, glisse contre le mur situé derrière le dos.
        val elbow = Vec(shoulder.x + 8f, shoulder.y + 16f + shift)
        val wrist = Vec(WALL_X + 4f, elbow.y - 132f + 112f * t)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { elbow.x },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les épaules haussent : le trapèze prend le relais.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(26f), head = base.trunk + deg(40f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.x },
            )
        }
        // La tête part vers l'avant : la nuque tire sur la colonne et annule le mouvement.
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(26f), head = base.trunk + deg(52f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.x },
            )
        }
        // Le buste s'arche pour atteindre le haut.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-72f), neck = deg(-68f), head = deg(-66f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.x },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L52_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L52_FLOOR, 60f, 900f, c, ops)
        // Le mur derrière le dos.
        l52Wall(WALL_X, L52_FLOOR, c, ops)
    }
}

// ─── leg_swing : balancements de jambe contrôlés ──────────────────────────────

/**
 * Balancements de jambe contrôlés : debout à côté d'un appui fixe, une main le tient, l'autre jambe
 * avance devant puis repasse sous le corps et revient légèrement derrière, bassin immobile.
 */
object LegSwing : ExerciseMotion {
    override val exerciseId = "leg_swing"
    override val nameFr = "Balancements de jambe contrôlés"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "genou"
    override val floorY = L52_FLOOR

    /** Pied d'appui, à plat. */
    private val supportAnkle = Vec(520f, L52_FLOOR - Bones.ANKLE_HEIGHT)
    /** Avance de la jambe libre devant, puis retour derrière le corps. */
    private const val SWING = 150f

    override val phases = listOf(
        Phase(0f, "Départ", "Main à l'appui, jambe libre au sol devant, bassin d'aplomb."),
        Phase(0.45f, "Avance", "La jambe libre monte devant, genou presque tendu."),
        Phase(0.75f, "Retour", "La jambe passe sous le corps et va légèrement derrière."),
        Phase(1f, "Repassé", "La jambe revient devant, le bassin n'a pas bougé."),
    )

    private fun solve(phase: Float, swing: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Avance (0 → 0,45), passage sous le corps puis léger retour derrière (0,75), repassé (1).
        val t = when {
            p <= 0.45f -> ease(p / 0.45f)
            p <= 0.75f -> 1f - 2f * ease((p - 0.45f) / 0.3f)
            else -> -ease((p - 0.75f) / 0.25f)
        }
        val offset = if (swing.isNaN()) SWING * t else swing
        val hip = Vec(520f, supportAnkle.y - STRAIGHT_LEG + 6f)
        val trunk = deg(lerp(-90f, -88f, ease(p)))
        // La jambe libre part devant (x plus grand) puis passe sous le corps et revient derrière.
        val freeAnkle = Vec(520f + offset, L52_FLOOR - Bones.ANKLE_HEIGHT - 26f * (1f - abs(t)))
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankleNear = supportAnkle, ankleFar = freeAnkle + FAR,
            footNear = 0f, footFar = 0f,
            knee = { ankle -> if (ankle.x > 500f) ankle.x - 24f else ankle.x },
            wristNear = Vec(468f, hip.y - 40f), wristFar = Vec(468f, hip.y - 40f) + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste se couche en avant au lieu de laisser la hanche travailler.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-58f), neck = deg(-54f), head = deg(-52f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = 0f, footFar = 0f,
                knee = { ankle -> if (ankle.x > 500f) ankle.x - 24f else ankle.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le buste cambre : la hanche part avec le dos au lieu de la cuisse.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk - deg(14f),
                neck = base.trunk - deg(12f), head = base.trunk - deg(10f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = 0f, footFar = 0f,
                knee = { ankle -> if (ankle.x > 500f) ankle.x - 24f else ankle.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin bascule : la jambe part avec le tronc.
        FaultKind.SAGGING_HIPS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(-42f, 16f), trunk = base.trunk + deg(10f),
                neck = base.trunk + deg(12f), head = base.trunk + deg(14f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = 0f, footFar = 0f,
                knee = { ankle -> if (ankle.x > 500f) ankle.x - 24f else ankle.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.FAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.KNEE -> pose.knee(Near.FAR)
        Anchor.FLOOR -> Vec(supportAnkle.x + 32f, L52_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L52_FLOOR, 60f, 900f, c, ops)
    }
}

// ─── cat_cow : mobilité du dos à quatre pattes ───────────────────────────────

/**
 * Mobilité du dos à quatre pattes : le dos s'arrondit à l'expiration et se creuse à l'inspiration.
 * Les quatre appuis restent fixes ; seule la courbure du dos change.
 */
object CatCow : ExerciseMotion {
    override val exerciseId = "cat_cow"
    override val nameFr = "Mobilité du dos à quatre pattes"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L52_FLOOR

    /** Les quatre appuis ne bougent pas : c'est la ligne du dos qui change. */
    private const val HIP_X = 470f
    /** Amplitude de la bascule du bassin : le dos bombe puis se creuse. */
    private const val SPINE = 42f

    override val phases = listOf(
        Phase(0f, "Neutre", "Quatre appuis sur tapis, dos dans l'axe, regard entre les mains."),
        Phase(0.3f, "Arrondi", "On expire, le dos s'arrondit doucement."),
        Phase(0.7f, "Creusement", "On inspire, le dos se creuse et le thorax s'ouvre."),
        Phase(1f, "Neutre", "Retour au dos neutre, on recommence lentement."),
    )

    /**
     * Quadrupédie : les mains et les genoux sont plantés (mêmes repères que l'oiseau-chien),
     * le bassin bascule pour bomber puis creuser le dos.
     */
    private fun solve(phase: Float, spineExtra: Float = 0f): Pose {
        val p = phase.coerceIn(0f, 1f)
        // 0 → arrondi (le dos bombe) → creusé → neutre.
        val curve = when {
            p <= 0.3f -> ease(p / 0.3f)
            p <= 0.7f -> 1f - 2f * ease((p - 0.3f) / 0.4f)
            else -> -ease((p - 0.7f) / 0.3f)
        }
        val hip = Vec(HIP_X, L52_FLOOR - 330f + curve * SPINE + spineExtra)
        val trunk = deg(2f + curve * 12f)
        val wrist = Vec(HIP_X + 215f, L52_FLOOR - 16f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(6f),
            ankleNear = Vec(HIP_X - 95f, L52_FLOOR - 90f), ankleFar = Vec(HIP_X - 95f, L52_FLOOR - 90f) + FAR,
            footNear = deg(100f), footFar = deg(100f),
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = 0f, elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // La tête se lève : la nuque compense et le dos ne travaille plus en segment.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(34f), head = base.trunk + deg(50f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = deg(100f), footFar = deg(100f),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = 0f, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Amplitude forcée : on pousse jusqu'à la butée, le dos se bloque.
        FaultKind.SAGGING_HIPS -> solve(phase, spineExtra = 74f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.UPPER_BACK -> pose.shoulder
        Anchor.FLOOR -> Vec(HIP_X, L52_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L52_FLOOR, 60f, 900f, c, ops)
        Equipment2027.mat(L52_FLOOR, 60f, 900f, c, ops)
    }
}

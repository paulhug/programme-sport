package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.sqrt

/**
 * Mouvement d'un exercice : une fonction phase (0 = départ, 1 = position finale) → posture, résolue
 * à chaque instant par cinématique inverse sous les contraintes réelles (pieds au sol, mains sur la
 * barre, barre au-dessus du milieu du pied). Une image intermédiaire n'est donc jamais une simple
 * interpolation d'angles qui ferait glisser un pied.
 */
/** Ce que l'amplitude montre : un angle articulaire (mouvement dans le plan de profil) ou la course du point suivi. */
enum class AmplitudeKind { JOINT_ANGLE, TRAVEL }

interface ExerciseMotion {
    val exerciseId: String
    /**
     * Quand l'articulation sort du plan de profil (coude écarté au développé couché, à la traction),
     * son angle À L'ÉCRAN est projeté et sous-estimerait la flexion réelle : on montre alors la course.
     */
    val amplitudeKind: AmplitudeKind get() = AmplitudeKind.JOINT_ANGLE
    val nameFr: String
    /** Vue retenue, adaptée au mouvement. */
    val viewFr: String
    val phases: List<Phase>
    /** Articulation dont l'amplitude est montrée. */
    val amplitudeJoint: Joint
    /** Point suivi pour la trajectoire, et son nom. */
    val trackedFr: String
    val floorY: Float?

    /**
     * Posture résolue dans le plan de profil (tronc, bassin, trajet de la barre, pieds au sol) : la base
     * que le gréement 3D complète. Ce n'est plus ce qui se dessine (voir [pose]).
     */
    fun sagittal(phase: Float): Pose

    /**
     * Posture dessinée : **la projection de profil du gréement 3D** (EXERCISE-VISUALS-2027 §12.6) — bras
     * et jambes raccourcis par la perspective quand ils sortent du plan, jamais allongés. Un mouvement
     * sans gréement 3D garde sa posture plane.
     */
    fun pose(phase: Float): Pose = com.programmesport.visual.rig3d.ProfileProjection.pose(this, phase)
    /** Décalage de dessin des membres lointains (lisibilité), appliqué à la projection. */
    val farOffset: Vec get() = FAR
    fun tracked(pose: Pose): Vec
    /** Matériel derrière le personnage, puis devant le tronc mais derrière le bras proche. */
    fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {}
    fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {}
    /** Matériel devant tout le personnage (bout de la barre fixe, plus près de l'œil que la main proche). */
    fun equipmentTop(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {}
    /**
     * Mouvement surtout vertical (traction) : superposés, départ et fin s'empileraient au même endroit
     * et se liraient comme quatre jambes. Décalage horizontal où dessiner alors le départ, plein et avec
     * son propre décor (diptyque) ; null = départ superposé en transparence.
     */
    val sideBySideDx: Float? get() = null
    /** Repère horizontal commun aux deux images du diptyque (hauteur de la barre), et son nom. */
    val levelGuide: Pair<Float, String>? get() = null
    /** Décor fixe (sol, banc, barre fixe), dessiné une fois. */
    fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {}
    /** Décor fixe placé devant le personnage (montant et sécurité proches, en transparence). */
    fun settingTop(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {}

    /** Posture d'installation, quand elle diffère du départ (barre encore dans les crochets), dans le plan. */
    fun sagittalSetup(): Pose? = null
    /** Posture d'installation dessinée (projection du gréement 3D). */
    fun setupPose(): Pose? = sagittalSetup()?.let { com.programmesport.visual.rig3d.ProfileProjection.of(this, it, GuideRigSetup) }
    /** Barre (ou point suivi) à l'installation. */
    fun setupTracked(): Vec? = null

    /**
     * Repères propres au mouvement (barre, point de contact, crochets, sécurités, banc) ; null pour
     * laisser le rig placer les repères du corps. `at` = phase, ou [com.programmesport.visual.guide.GuideRig.SETUP].
     */
    fun landmark(anchor: Anchor, pose: Pose, at: Float): Vec? = when (anchor) {
        Anchor.BAR -> if (at < 0f) setupTracked() else tracked(pose)
        else -> null
    }

    /** Posture fautive dans le plan, à comparer à la posture juste de même phase. */
    fun sagittalFault(kind: FaultKind, phase: Float): Pose? = null
    /** Posture fautive dessinée (projection du gréement 3D, mêmes contraintes que la posture juste). */
    fun faultPose(kind: FaultKind, phase: Float): Pose? = sagittalFault(kind, phase)?.let { com.programmesport.visual.rig3d.ProfileProjection.of(this, it, phase) }
    /** Point suivi de la posture fautive (la barre ne suit pas toujours le même chemin). */
    fun faultTracked(kind: FaultKind, phase: Float): Vec? = faultPose(kind, phase)?.let { tracked(it) }
}

data class Phase(val at: Float, val labelFr: String, val cueFr: String)

/**
 * Jambe « tendue » : à 0,5 unité (≈ 1 mm) de l'allonge complète, soit moins de 5° de flexion du genou.
 * Une marge de quelques unités suffit à plier visiblement le genou (−4 → 16°, −6 → 20°) : le gréement 3D
 * l'a mesuré sur le verrouillage du soulevé de terre et le « debout » du squat (EXERCISE-VISUALS-2027 §12).
 */
internal const val STRAIGHT_LEG = Bones.THIGH + Bones.SHANK - 0.5f

/** Décalage des membres lointains : profondeur lisible sans dédoubler la silhouette. */
internal val FAR = Vec(9f, -7f)

/** Phase conventionnelle de l'installation (voir `GuideRig.SETUP`). */
internal const val GuideRigSetup = -1f

private fun pick(root: Vec, target: Vec, l1: Float, l2: Float, score: (Vec) -> Float): Pair<Float, Float> {
    val a = IK.twoBone(root, target, l1, l2, 1)
    val b = IK.twoBone(root, target, l1, l2, -1)
    val ma = root + Vec.dir(a.first) * l1
    val mb = root + Vec.dir(b.first) * l1
    return if (score(ma) >= score(mb)) a else b
}

/** Construit une posture complète à partir des contraintes. */
internal fun solvePose(
    hip: Vec, trunk: Float, neck: Float, head: Float,
    ankle: Vec, footAngle: Float, knee: (Vec) -> Float,
    wrist: Vec, handAngle: Float?, elbow: (Vec) -> Float,
    grip: Pose.Grip = Pose.Grip.FIST, tucked: Boolean = false,
    farOffset: Vec = FAR, armScale: Float = 1f,
): Pose {
    val axis = Vec.dir(trunk)
    val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
    val upper = Bones.UPPER_ARM * armScale
    val legs = mapOf(Near.NEAR to pick(hip, ankle, Bones.THIGH, Bones.SHANK, knee), Near.FAR to pick(hip, ankle + farOffset, Bones.THIGH, Bones.SHANK, knee))
    val arms = mapOf(Near.NEAR to pick(shoulder, wrist, upper, Bones.FOREARM, elbow), Near.FAR to pick(shoulder, wrist + farOffset, upper, Bones.FOREARM, elbow))
    return Pose(
        hip = hip, trunk = trunk, neck = neck, head = head,
        thigh = legs.mapValues { it.value.first }, shank = legs.mapValues { it.value.second },
        foot = Near.entries.associateWith { footAngle },
        upperArm = arms.mapValues { it.value.first }, forearm = arms.mapValues { it.value.second },
        hand = arms.mapValues { handAngle ?: it.value.second },
        grip = grip, tucked = tucked, upperArmScale = Near.entries.associateWith { armScale },
    )
}

private fun ease(p: Float) = (p * p * (3 - 2 * p))
private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerp(a: Vec, b: Vec, t: Float) = a + (b - a) * t

/** Hanche placée pour que l'épaule tombe sur une cible, tronc d'angle donné. */
private fun hipForShoulder(shoulder: Vec, trunk: Float): Vec {
    val axis = Vec.dir(trunk)
    return shoulder - axis * Bones.SHOULDER.y - axis.rot(deg(90f)) * Bones.SHOULDER.x
}

object BenchPress : ExerciseMotion {
    override val exerciseId = "bench"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val nameFr = "Développé couché"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "barre"
    override val floorY = 930f
    private val benchTop = 930f - Equipment2027.BENCH_TOP
    private val hip = Vec(640f, benchTop - 64f)
    private val trunk = PI.toFloat()
    private val shoulder = Vec(hip.x - Bones.SHOULDER.y, hip.y - Bones.SHOULDER.x)
    override val phases = listOf(
        Phase(0f, "Départ", "Bras tendus, barre au-dessus des épaules, omoplates serrées."),
        Phase(0.5f, "Descente", "La barre descend vers le bas des pectoraux, coudes à 45–70° du tronc."),
        Phase(1f, "Contact", "Barre au contact du bas des pectoraux, avant-bras verticaux, puis poussée."),
    )

    private val top = Vec(shoulder.x + 8f, shoulder.y - (Bones.UPPER_ARM + Bones.FOREARM) + 10f - 18f)
    /** Bas : barre au contact du bas des pectoraux (projection), avant-bras vertical. */
    private val bottom = Vec(shoulder.x + 62f, hip.y - 64f)

    private fun bar(p: Float, bottomAt: Vec = bottom): Vec =
        Vec(lerp(top.x, bottomAt.x, Math.pow(p.toDouble(), 1.6).toFloat()), lerp(top.y, bottomAt.y, ease(p)))

    /**
     * Pieds à plat sous les genoux (ni loin devant, ni sous le banc) : la cheville est placée pour que
     * le milieu du pied tombe à l'aplomb du genou, à 1 unité près.
     */
    private val ankle: Vec = run {
        val y = 930f - Bones.ANKLE_HEIGHT
        (700..940).map { x -> Vec(x.toFloat(), y) }.minBy { a ->
            val p = solve(0f, a)
            kotlin.math.abs((a.x + 34f) - p.knee(Near.NEAR).x + 6f)
        }
    }

    private fun solve(p: Float, ankleAt: Vec, hipAt: Vec = hip, trunkAt: Float = trunk, neck: Float = PI.toFloat() + deg(4f), head: Float = PI.toFloat() + deg(2f),
                      barAt: Vec = bar(p), footAngle: Float = 0f): Pose = solvePose(
        hip = hipAt, trunk = trunkAt, neck = neck, head = head,
        ankle = ankleAt, footAngle = footAngle, knee = { -it.y },
        wrist = barAt + Vec(0f, 18f), handAngle = null, elbow = { it.y },
        armScale = lerp(1f, 0.62f, ease(p)),
    )

    override fun sagittal(phase: Float): Pose = solve(phase, ankle)

    // Installation : barre dans les crochets, à l'aplomb des yeux, bras presque tendus vers l'arrière.
    private val eyesX: Float = run {
        val p = sagittal(0f)
        val up = Vec.dir(p.head); val front = up.rot(deg(90f) * p.facing)
        (p.headPivot + front * 44f + up * 50f).x
    }
    /**
     * Demi-largeur de prise (centres des mains), déduite de « en bas, avant-bras verticaux, de face comme
     * de profil » : la même que le gréement 3D (EXERCISE-VISUALS-2027 §12.1).
     */
    internal val gripHalf3D: Float = run {
        val p = solve(1f, ankle)
        val w = p.wrist(Near.NEAR)
        val dx = w.x - p.shoulder.x; val dy = w.y + Bones.FOREARM - p.shoulder.y
        com.programmesport.visual.rig3d.Body3D.SHOULDER_HALF + kotlin.math.sqrt(Bones.UPPER_ARM * Bones.UPPER_ARM - dx * dx - dy * dy)
    }
    /**
     * Crochets à hauteur de bras presque tendus **à cette largeur de prise** : l'allonge dans le plan de
     * profil est ce qui reste une fois l'écart latéral des mains pris (sans quoi les crochets seraient
     * hors de portée, constat 3D).
     */
    private val hookBar: Vec = run {
        val dz = gripHalf3D - com.programmesport.visual.rig3d.Body3D.SHOULDER_HALF
        val reach = kotlin.math.sqrt(((Bones.UPPER_ARM + Bones.FOREARM) * 0.97f).let { it * it } - dz * dz)
        val dx = shoulder.x - eyesX
        Vec(eyesX, shoulder.y - kotlin.math.sqrt(reach * reach - dx * dx) - 18f)
    }
    private val uprightX = eyesX - 34f
    /** Haut des sécurités : un peu sous la barre au contact (barre au contact ≈ poitrine cambrée). */
    private val safetyY = bottom.y + 22f

    override fun sagittalSetup(): Pose = solvePose(
        hip = hip, trunk = trunk, neck = PI.toFloat() + deg(4f), head = PI.toFloat() + deg(2f),
        ankle = ankle, footAngle = 0f, knee = { -it.y },
        wrist = hookBar + Vec(0f, 18f), handAngle = null, elbow = { it.y },
    )
    override fun setupTracked() = hookBar

    override fun landmark(anchor: Anchor, pose: Pose, at: Float): Vec? = when (anchor) {
        Anchor.BAR -> if (at < 0f) hookBar else tracked(pose)
        // Contact au bas des pectoraux : sous la barre, à la surface de la poitrine.
        Anchor.CHEST_CONTACT -> Vec(bottom.x, bottom.y + Equipment2027.BAR_R + 2f)
        Anchor.SAFETY -> Vec(uprightX + 150f, safetyY)
        Anchor.HOOKS -> Vec(hookBar.x, hookBar.y + Equipment2027.BAR_R)
        Anchor.BENCH -> Vec(hip.x - 120f, benchTop)
        else -> null
    }

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Bassin décollé : épaules au banc, hanches 8 cm plus haut, tronc incliné.
        FaultKind.HIPS_OFF_BENCH -> {
            val t = PI.toFloat() - deg(9f)
            solve(phase, ankle, hipAt = hipForShoulder(shoulder, t), trunkAt = t)
        }
        FaultKind.HEAD_LIFTED -> solve(phase, ankle, neck = PI.toFloat() + deg(38f), head = PI.toFloat() + deg(52f))
        // Barre vers le cou (au-dessus des clavicules) ou vers le ventre.
        FaultKind.BAR_TOO_HIGH -> solve(phase, ankle, barAt = bar(phase, Vec(shoulder.x + 6f, bottom.y - 6f)))
        FaultKind.BAR_TOO_LOW -> solve(phase, ankle, barAt = bar(phase, Vec(shoulder.x + 132f, bottom.y + 8f)))
        // Talons décollés : le pied pivote sur les orteils.
        FaultKind.FEET_UNSTABLE -> {
            // Angle positif = pointe plus basse que la cheville (flexion plantaire) : le talon monte.
            val a = deg(32f)
            val toe = ankle + Vec(100f, Bones.ANKLE_HEIGHT - 6f)
            val lifted = toe - (Vec(100f, Bones.ANKLE_HEIGHT - 6f).rot(a))
            solve(phase, lifted, footAngle = a)
        }
        else -> null
    }
    override fun faultTracked(kind: FaultKind, phase: Float) = faultPose(kind, phase)?.let { tracked(it) }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR) - Vec(0f, 18f)
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(930f, 60f, 1000f, c, ops)
        Equipment2027.benchRackBack(930f, uprightX, hookBar, safetyY, c, ops)
        Equipment2027.bench(930f, 150f, 770f, c, ops)
    }
    override fun settingTop(c: Equipment2027.Colors, ops: MutableList<DrawOp>) = Equipment2027.benchRackFront(930f, uprightX, hookBar, safetyY, c, ops)
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellFar(tracked(pose), c, alpha, ops)
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellNear(tracked(pose), c, alpha, ops)
}

object PullUp : ExerciseMotion {
    override val exerciseId = "pullup"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val nameFr = "Traction"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haut du sternum"
    override val floorY: Float? = null
    override val farOffset = Vec(9f, -5f)
    private val bar = Vec(520f, 118f)
    override val sideBySideDx = -470f
    override val levelGuide = bar.y to "hauteur de la barre"
    override val phases = listOf(
        Phase(0f, "Suspension", "Bras tendus, épaules engagées, gainage."),
        Phase(0.5f, "Tirage", "Coudes tirés vers les hanches, poitrine vers la barre."),
        Phase(1f, "Menton au-dessus", "Menton au-dessus de la barre, sans élan."),
    )

    private class Legs(val hip: Float, val knee: Float)

    private fun solve(phase: Float, legs: Legs? = null, neckD: Float? = null, headD: Float? = null): Pose {
        val p = ease(phase)
        val trunk = deg(lerp(-90f, -100f, p))
        // En bas, bras tendus (suspension active : épaules engagées, coudes droits) ; l'épaule est à
        // l'allonge complète du bras sous la prise.
        val shoulder = lerp(Vec(bar.x - 10f, bar.y + 18f + Bones.UPPER_ARM + Bones.FOREARM - 0.6f), Vec(bar.x - 40f, bar.y + 88f), p)
        val hip = hipForShoulder(shoulder, trunk)
        // Jambes tendues, légèrement devant (gainage creux), chevilles en extension modérée (pied
        // relâché, ≈ 30° d'extension) : une pointe tendue à fond se lirait comme une palme.
        val knee = hip + Vec.dir(legs?.hip ?: deg(lerp(96f, 100f, p))) * Bones.THIGH
        val ankle = knee + Vec.dir(legs?.knee ?: deg(lerp(97f, 102f, p))) * Bones.SHANK
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + (neckD ?: deg(lerp(0f, -6f, p))), head = trunk + (headD ?: deg(lerp(2f, -12f, p))),
            ankle = ankle, footAngle = deg(lerp(36f, 40f, p)), knee = { it.x },
            wrist = bar + Vec(0f, 18f), handAngle = deg(-90f), elbow = { it.x },
            farOffset = farOffset, armScale = lerp(1f, 0.6f, p),
        )
    }

    override fun sagittal(phase: Float): Pose = solve(phase)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float): Vec? = when (anchor) {
        Anchor.BAR -> bar
        else -> null
    }

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Élan : hanches et genoux fléchis, jambes lancées vers l'avant pour aider le tirage.
        FaultKind.KIPPING -> solve(phase, legs = Legs(deg(42f), deg(118f)))
        // Demi-répétition : la montée s'arrête menton sous la barre.
        FaultKind.HALF_REP_PULL -> solve(minOf(phase, 0.62f))
        // Menton tendu vers la barre : la tête passe devant au lieu que la poitrine monte.
        FaultKind.HEAD_FORWARD_CHIN -> solve(minOf(phase, 0.78f), neckD = deg(-34f), headD = deg(-48f))
        else -> null
    }
    override fun faultTracked(kind: FaultKind, phase: Float): Vec? = null

    override fun tracked(pose: Pose) = pose.trunkPoint(com.programmesport.anatomy.Point(44f, 272f))
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) = Equipment2027.pullUpBar(bar, c, ops)
    override fun equipmentTop(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.pullUpBarEnd(bar, c, alpha, ops)
}

object BackSquat : ExerciseMotion {
    override val exerciseId = "back_squat"
    override val nameFr = "Squat arrière"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "barre"
    override val floorY = 930f
    private val ankle = Vec(500f, 930f - Bones.ANKLE_HEIGHT)
    private val midfoot = ankle.x + 32f
    private val barOnBack = com.programmesport.anatomy.Point(-58f, 292f)
    override val phases = listOf(
        Phase(0f, "Debout", "Barre sur le haut des trapèzes, pieds à largeur d'épaules, gainage."),
        Phase(0.5f, "Descente", "Hanches en arrière et genoux dans l'axe des pieds, dos neutre."),
        Phase(1f, "Bas", "Pli de hanche au niveau du genou ou en dessous, talons au sol, puis remontée."),
    )

    /**
     * `trunkD` incline le buste (faute « le buste s'effondre ») ; `footAngle` > 0 décolle les talons, le
     * pied pivotant sur les orteils. La barre reste au-dessus du milieu du pied sauf faute.
     */
    private fun solve(phase: Float, trunkD: Float = 0f, footAngle: Float = 0f, keepBarOverFoot: Boolean = true): Pose {
        val p = ease(phase)
        val trunk = deg(lerp(-86f, -46f, p)) + trunkD
        val axis = Vec.dir(trunk)
        val a = if (footAngle == 0f) ankle else {
            val toe = ankle + Vec(100f, Bones.ANKLE_HEIGHT - 6f)
            toe - Vec(100f, Bones.ANKLE_HEIGHT - 6f).rot(footAngle)
        }
        val barOffset = axis * barOnBack.y + axis.rot(deg(90f)) * barOnBack.x
        val right = Vec(midfoot, 0f) - Vec(barOffset.x, 0f)
        val hipX = if (keepBarOverFoot) right.x else (midfoot - (Vec.dir(deg(lerp(-86f, -46f, p))) * barOnBack.y + Vec.dir(deg(lerp(-86f, -46f, p))).rot(deg(90f)) * barOnBack.x).x)
        // Debout, genoux tendus (le guide le dit) : jambe à l'allonge, à moins de 5° de flexion (constat 3D, §12).
        val standY = a.y - sqrt(STRAIGHT_LEG.let { it * it } - (a.x - hipX).let { it * it })
        val hip = Vec(hipX, lerp(standY, 724f + (a.y - ankle.y), p))
        val bar = hip + barOffset
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(-2f, -14f, p)), head = trunk + deg(lerp(-4f, -30f, p)),
            ankle = a, footAngle = footAngle, knee = { it.x },
            wrist = bar + axis * (-4f) + axis.rot(deg(90f)) * 22f, handAngle = null, elbow = { -it.x }, armScale = 0.7f,
        )
    }

    override fun sagittal(phase: Float): Pose = solve(phase)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float): Vec? = when (anchor) {
        Anchor.BAR -> tracked(pose)
        Anchor.FLOOR -> Vec(midfoot, 930f)
        else -> null
    }

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.HEELS_UP -> solve(phase, footAngle = deg(24f))
        // Buste qui s'effondre : le tronc plonge de 16°, la barre passe devant le milieu du pied.
        FaultKind.TORSO_COLLAPSE -> solve(phase, trunkD = deg(16f), keepBarOverFoot = false)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.trunkPoint(barOnBack)
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) = Equipment2027.floor(930f, 160f, 860f, c, ops)
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellFar(tracked(pose), c, alpha, ops)
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellNear(tracked(pose), c, alpha, ops)
}

object PushUp : ExerciseMotion {
    override val exerciseId = "pushup"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val nameFr = "Pompe"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "épaule"
    override val floorY = 930f
    override val farOffset = Vec(10f, -6f)
    private val wrist = Vec(735f, 930f - 16f)
    private val ankleY = 930f - 100f
    /** Cheville → hanche, jambe tendue (moins de 5° de flexion). */
    private const val BODY = STRAIGHT_LEG
    override val phases = listOf(
        Phase(0f, "Haut", "Bras tendus sous les épaules, corps aligné des talons à la tête."),
        Phase(0.5f, "Descente", "Coudes vers l'arrière à environ 45°, gainage maintenu."),
        Phase(1f, "Bas", "Poitrine proche du sol sans s'y poser, puis poussée."),
    )
    private val reach = BODY + Bones.SHOULDER.y
    /** En haut, mains sous la poitrine : l'épaule est en avant du poignet, bras légèrement incliné. */
    private val topShoulder = Vec(wrist.x + 52f, wrist.y - sqrt((Bones.UPPER_ARM + Bones.FOREARM - 6f).let { it * it } - 52f * 52f))
    private val ankleX: Float = run {
        val a = asin((ankleY - topShoulder.y) / reach)
        topShoulder.x - reach * kotlin.math.cos(a)
    }

    /** `hipDy` : bassin plus bas (> 0, affaissé) ou plus haut (< 0, en pointe), épaules et pieds inchangés. */
    private fun solve(phase: Float, hipDy: Float = 0f, neckD: Float = deg(4f), headD: Float = deg(10f)): Pose {
        val p = ease(phase)
        val shoulderY = lerp(topShoulder.y, 930f - 122f, p)
        val a = asin(((ankleY - shoulderY) / reach).coerceIn(-1f, 1f))
        val ankle = Vec(ankleX, ankleY)
        val straight = ankle + Vec.dir(-a) * BODY
        val shoulder = straight + Vec.dir(-a) * Bones.SHOULDER.y + Vec.dir(-a).rot(deg(90f)) * Bones.SHOULDER.x
        val trunk = if (hipDy == 0f) -a else (shoulder - (straight + Vec(0f, hipDy))).let { kotlin.math.atan2(it.y, it.x) }
        val hip = if (hipDy == 0f) straight else hipForShoulder(shoulder, trunk)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + neckD, head = trunk + headD,
            // Le genou plie vers le sol (l'avant du corps), jamais vers le plafond : ce serait une hyperextension.
            ankle = ankle, footAngle = deg(70f), knee = { it.y },
            wrist = wrist, handAngle = 0f, elbow = { -it.y }, grip = Pose.Grip.FLAT, tucked = true,
            farOffset = farOffset, armScale = lerp(1f, 0.8f, p),
        )
    }

    override fun sagittal(phase: Float): Pose = solve(phase)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float): Vec? = when (anchor) {
        Anchor.FLOOR -> Vec(pose.shoulder.x, 930f)
        else -> null
    }

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.SAGGING_HIPS -> solve(phase, hipDy = 46f)
        FaultKind.PIKED_HIPS -> solve(phase, hipDy = -52f)
        // Tête qui tombe : le menton part vers le sol avant la poitrine.
        FaultKind.HEAD_DROPPED -> solve(phase, neckD = deg(34f), headD = deg(52f))
        else -> null
    }
    override fun faultTracked(kind: FaultKind, phase: Float): Vec? = null

    override fun tracked(pose: Pose) = pose.shoulder
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(930f, 40f, 960f, c, ops)
        Equipment2027.mat(930f, 60f, 900f, c, ops)
    }
}

object Deadlift : ExerciseMotion {
    override val exerciseId = "deadlift"
    override val nameFr = "Soulevé de terre"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "barre"
    override val floorY = 930f
    private val ankle = Vec(470f, 930f - Bones.ANKLE_HEIGHT)
    private val midfoot = ankle.x + 34f
    /** Bras tendus (« des câbles ») : longueur épaule–poignet à 0,5 unité près de l'allonge complète. */
    private const val ARM = Bones.UPPER_ARM + Bones.FOREARM - 0.5f
    override val phases = listOf(
        Phase(1f, "Départ au sol", "Barre au-dessus du milieu du pied, tibias proches, dos neutre, épaules légèrement devant la barre."),
        Phase(0.5f, "Passage des genoux", "La barre reste au contact des jambes, hanches et épaules montent ensemble."),
        Phase(0f, "Verrouillage", "Debout, hanches tendues, sans hyperextension du dos."),
    )

    /**
     * Phase 0 = verrouillage debout ; 1 = départ au sol (montrée pleine, la plus exigeante).
     * Fautes : `trunkD` (buste plus couché ou penché en arrière), `barDx` (barre éloignée des jambes),
     * `hipsFirst` (les hanches montent seules : épaules et barre restent bas).
     */
    private fun solve(phase: Float, trunkD: Float = 0f, barDx: Float = 0f, hipDx: Float = 0f, hipsFirst: Boolean = false): Pose {
        val p = ease(phase)
        val trunk = deg(lerp(-90f, -33f, p)) + trunkD
        val axis = Vec.dir(trunk)
        val off = axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val floorShoulderY = 930f - Equipment2027.PLATE_R - 18f - ARM
        val wrist: Vec
        val hip: Vec
        if (hipsFirst) {
            // Épaules et barre à la hauteur de la posture juste ; le tronc se couche, les hanches montent.
            val right = solve(phase)
            val shoulder = right.shoulder
            hip = shoulder - off
            wrist = right.wrist(Near.NEAR)
        } else {
            val shoulderX = midfoot + lerp(4f, 16f, p) + barDx
            val hipX = shoulderX - off.x + hipDx
            val standY = ankle.y - sqrt(STRAIGHT_LEG.let { it * it } - (ankle.x - hipX).let { it * it })
            val hipFloorY = floorShoulderY - off.y
            hip = Vec(hipX, lerp(standY, hipFloorY, p))
            val shoulder = hip + off
            wrist = Vec(shoulder.x - lerp(4f, 16f, p) + 2f + barDx * 0.4f, shoulder.y + ARM)
        }
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(0f, 14f, p)), head = trunk + deg(lerp(0f, 30f, p)),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { -it.x },
        )
    }

    override fun sagittal(phase: Float): Pose = solve(phase)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float): Vec? = when (anchor) {
        Anchor.BAR -> tracked(pose)
        Anchor.FLOOR -> Vec(midfoot, 930f)
        else -> null
    }

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les hanches montent seules en quittant le sol ; la faute s'éteint vers le verrouillage, où les jambes
        // tendues ne peuvent plus suivre des hanches plus hautes (le talon décollait de 16 mm, mesuré par la 3D).
        FaultKind.HIPS_SHOOT_UP -> solve(phase, trunkD = deg(16f) * ((phase / 0.4f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }), hipsFirst = true)
        FaultKind.BAR_AWAY_FROM_LEGS -> solve(phase, barDx = 34f)
        // Verrouillage en arrière : bassin projeté, buste penché derrière les hanches.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(0f, trunkD = deg(-15f), hipDx = 16f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR) + Vec(0f, 18f)
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) = Equipment2027.floor(930f, 160f, 860f, c, ops)
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellFar(tracked(pose), c, alpha, ops)
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellNear(tracked(pose), c, alpha, ops)
}

object ExerciseMotions {
    val ALL: List<ExerciseMotion> = listOf(BenchPress, PullUp, BackSquat, PushUp, Deadlift)
    fun of(exerciseId: String) = ALL.firstOrNull { it.exerciseId == exerciseId }
}

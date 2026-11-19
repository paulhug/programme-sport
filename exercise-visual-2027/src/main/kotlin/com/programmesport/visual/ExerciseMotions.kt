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
    /**
     * Points à garder dans le cadre au-delà du corps (matériel qui dépasse : barre au-dessus de la
     * tête). Vide par défaut : le cadrage des guides admis ne change pas.
     */
    fun extraBounds(): List<Vec> = emptyList()

    /** Posture fautive dessinée (projection du gréement 3D, mêmes contraintes que la posture juste). */
    fun faultPose(kind: FaultKind, phase: Float): Pose? = sagittalFault(kind, phase)?.let { com.programmesport.visual.rig3d.ProfileProjection.of(this, it, phase) }
    /** Point suivi de la posture fautive (la barre ne suit pas toujours le même chemin). */
    fun faultTracked(kind: FaultKind, phase: Float): Vec? = faultPose(kind, phase)?.let { tracked(it) }
}

data class Phase(val at: Float, val labelFr: String, val cueFr: String)

/**
 * Jambe « tendue » : à [Bones.STRAIGHT_SLACK] de l'allonge complète, ≈ 1,8° de flexion du genou (L-CL-24 ; 0,5 unité
 * en laissait 5,6°, vus par la revue). Une marge de quelques unités suffit à plier visiblement le genou (−4 → 16°,
 * −6 → 20°) : le gréement 3D l'a mesuré sur le verrouillage du soulevé de terre et le « debout » du squat
 * (EXERCISE-VISUALS-2027 §12).
 */
internal const val STRAIGHT_LEG = Bones.THIGH + Bones.SHANK - Bones.STRAIGHT_SLACK

/** Décalage des membres lointains : profondeur lisible sans dédoubler la silhouette. */
internal val FAR = Vec(9f, -7f)

/** Phase conventionnelle de l'installation (voir `GuideRig.SETUP`). */
internal const val GuideRigSetup = -1f

internal fun pick(root: Vec, target: Vec, l1: Float, l2: Float, score: (Vec) -> Float): Pair<Float, Float> {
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
    /** +1 : la personne regarde vers la droite de l'ecran ; -1 : vers la gauche. */
    facing: Int = 1,
): Pose {
    val axis = Vec.dir(trunk)
    val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
    val upper = Bones.UPPER_ARM * armScale
    // Côté lointain : le même membre décalé en bloc de [farOffset] (racine comprise), jamais une corde raccourcie (L-CL-24).
    val leg = pick(hip, ankle, Bones.THIGH, Bones.SHANK, knee); val arm = pick(shoulder, wrist, upper, Bones.FOREARM, elbow)
    val legs = mapOf(Near.NEAR to leg, Near.FAR to leg)
    val arms = mapOf(Near.NEAR to arm, Near.FAR to arm)
    return Pose(
        hip = hip, trunk = trunk, neck = neck, head = head,
        thigh = legs.mapValues { it.value.first }, shank = legs.mapValues { it.value.second },
        foot = Near.entries.associateWith { footAngle },
        upperArm = arms.mapValues { it.value.first }, forearm = arms.mapValues { it.value.second },
        hand = arms.mapValues { handAngle ?: it.value.second },
        grip = grip, tucked = tucked, upperArmScale = Near.entries.associateWith { armScale }, farShift = farOffset,
        facing = facing,
    )
}

internal fun ease(p: Float) = (p * p * (3 - 2 * p))
internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun lerp(a: Vec, b: Vec, t: Float) = a + (b - a) * t

/** Hanche placée pour que l'épaule tombe sur une cible, tronc d'angle donné. */
internal fun hipForShoulder(shoulder: Vec, trunk: Float): Vec {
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

    /** Bras tendu, main écartée de l'épaule de la largeur de prise : hauteur de l'épaule sous la main, en suspension. */
    private val hangReach by lazy {
        val lateral = com.programmesport.visual.rig3d.PullUp3D.gripHalf - com.programmesport.visual.rig3d.Body3D.SHOULDER_HALF
        sqrt((Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK - 0.1f).let { it * it } - lateral * lateral)
    }

    private fun solve(phase: Float, legs: Legs? = null, neckD: Float? = null, headD: Float? = null): Pose {
        val p = ease(phase)
        val trunk = deg(lerp(-90f, -96f, p))
        // En bas, bras tendus (suspension active : épaules engagées, coudes droits) ; l'épaule est à
        // l'allonge complète du bras sous la prise. En haut (L-CL-23, revue 0.47), le corps monte assez pour que
        // le menton passe nettement la barre (≈ 3 cm au-dessus) tête neutre, sans tendre le cou ; la poitrine vient
        // sous la barre, le visage reste derrière elle ; le coude reste sous 140° de flexion.
        // Le corps recule tôt (le visage passe derrière la barre, sans la toucher), puis monte (revue L-CL-23).
        val back = lerp(10f, 64f, 1f - (1f - p) * (1f - p) * (1f - p))
        val shoulder = Vec(bar.x - back, bar.y + lerp(18f + hangReach, 58f, p))
        val hip = hipForShoulder(shoulder, trunk)
        // Jambes tendues et serrées, légèrement devant la ligne du tronc (gainage creux), chevilles en extension
        // modérée (pied relâché, ≈ 30° d'extension) : une pointe tendue à fond se lirait comme une palme.
        val thigh = legs?.hip ?: (trunk + deg(180f - 6f))
        val knee = hip + Vec.dir(thigh) * Bones.THIGH
        val ankle = knee + Vec.dir(legs?.knee ?: (thigh + deg(2f))) * Bones.SHANK
        return solvePose(
            // Tête neutre, regard devant (« cou long ») : elle ne bascule jamais en arrière pour aller chercher la barre.
            hip = hip, trunk = trunk, neck = trunk + (neckD ?: deg(lerp(0f, 4f, p))), head = trunk + (headD ?: deg(lerp(2f, 8f, p))),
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
        FaultKind.HALF_REP_PULL -> solve(minOf(phase, 0.5f))
        // Menton tendu vers la barre : même corps, poitrine encore basse ; le cou part en avant et la tête bascule : le menton
        // monte d'environ 5 cm et avance d'environ 1 cm (mesuré par la relecture), de 7 à 3 cm de la barre, sans la toucher.
        // Avec un cou d'un seul segment, la tête ne peut pas monter : c'est le menton qui le dit (à 52°, il ne bougeait pas).
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase, neckD = deg(35f), headD = deg(-32f))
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
    /**
     * Barre sur le haut des trapèzes (L-CL-23, revue 0.47) : 32 unités (≈ 6 cm) sous C7, jamais sur la nuque ; posée
     * sur le contour du dos (rayon arrière du tronc ≈ 55 à cette hauteur, plus le rayon de la barre). Le disque proche
     * est dessiné plus clair : la tête et le cou restent lisibles dessous.
     */
    private val barOnBack = com.programmesport.anatomy.Point(-63f, 272f)
    override val phases = listOf(
        Phase(0f, "Debout", "Barre sur le haut des trapèzes, pieds à largeur d'épaules, gainage."),
        Phase(0.5f, "Descente", "Hanches en arrière et genoux dans l'axe des pieds, dos neutre."),
        Phase(1f, "Bas", "Pli de hanche au niveau du genou ou en dessous, talons au sol, puis remontée."),
    )

    /**
     * `trunkD` incline le buste (faute « le buste s'effondre ») ; `footAngle` > 0 décolle les talons, le
     * pied pivotant sur les orteils. La barre reste au-dessus du milieu du pied sauf faute.
     */
    /**
     * Le buste s'incline tôt (les hanches partent en arrière d'abord), puis descend : les genoux n'avancent pas seuls.
     * Debout, il penche de 10° : la barre posée derrière les épaules reste au-dessus du milieu du pied sans que les
     * jambes, tendues, partent en avant (revue L-CL-23 : penché de 4°, les jambes inclinées se lisaient genoux pliés).
     */
    private fun trunkAt(p: Float) = deg(lerp(-80f, -46f, 1f - (1f - p) * (1f - p)))

    private fun solve(phase: Float, trunkD: Float = 0f, footAngle: Float = 0f, keepBarOverFoot: Boolean = true, hipRise: Float = 0f): Pose {
        val p = ease(phase)
        val trunk = trunkAt(p) + trunkD
        val axis = Vec.dir(trunk)
        val a = if (footAngle == 0f) ankle else {
            val toe = ankle + Vec(100f, Bones.ANKLE_HEIGHT - 6f)
            toe - Vec(100f, Bones.ANKLE_HEIGHT - 6f).rot(footAngle)
        }
        val barOffset = axis * barOnBack.y + axis.rot(deg(90f)) * barOnBack.x
        // Talons levés (faute) : le poids part sur l'avant du pied, la barre au-dessus de la tête des métatarses.
        val over = if (footAngle == 0f) midfoot else midfoot + 38f
        val right = Vec(over, 0f) - Vec(barOffset.x, 0f)
        val hipX = if (keepBarOverFoot) right.x else (midfoot - (Vec.dir(trunkAt(p)) * barOnBack.y + Vec.dir(trunkAt(p)).rot(deg(90f)) * barOnBack.x).x)
        // Debout, genoux tendus (le guide le dit) : jambe à l'allonge, à moins de 5° de flexion (constat 3D, §12).
        val standY = a.y - sqrt(STRAIGHT_LEG.let { it * it } - (a.x - hipX).let { it * it })
        // [hipRise] (faute) : les hanches remontent seules, de cette fraction de la descente, sans changer le buste.
        val hip = Vec(hipX, lerp(standY, 724f + (a.y - ankle.y), p * (1f - hipRise)))
        val bar = hip + barOffset
        return solvePose(
            // Regard devant, légèrement vers le bas : la nuque reste dans le prolongement du dos (consigne du guide).
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(-2f, -4f, p)), head = trunk + deg(lerp(-4f, -12f, p)),
            ankle = a, footAngle = footAngle, knee = { it.x },
            // La main tient la barre, juste devant son axe (revue L-CL-23 : 4 cm devant, elle semblait à côté).
            wrist = bar + axis * (-4f) + axis.rot(deg(90f)) * 10f, handAngle = null, elbow = { -it.x }, armScale = 0.7f,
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
        // Buste qui plonge en sortant du bas : les hanches remontent avant les épaules (un quart de la descente), la poitrine
        // tombe de 16°, la barre passe devant le milieu du pied ; elle reste au-dessus des sécurités.
        FaultKind.TORSO_COLLAPSE -> solve(phase, trunkD = deg(16f), keepBarOverFoot = false, hipRise = 0.25f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.trunkPoint(barOnBack)

    /**
     * Rack devant le personnage (étape écrite 1 : « rack et sécurités à la bonne hauteur ») : crochet ≈ 5 cm sous la barre
     * debout, sécurités ≈ 5 cm sous la barre en position basse, jusqu'en arrière de sa trajectoire.
     */
    private val rackX = midfoot + 260f
    private val hookY by lazy { tracked(sagittal(0f)).y + 26f }
    private val safetyY by lazy { tracked(sagittal(1f)).y + Equipment2027.BAR_R + 26f }
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(930f, 160f, 860f, c, ops)
        Equipment2027.squatRack(930f, rackX, hookY, safetyY, 400f, near = false, c, ops)
    }
    override fun settingTop(c: Equipment2027.Colors, ops: MutableList<DrawOp>) = Equipment2027.squatRack(930f, rackX, hookY, safetyY, 400f, near = true, c, ops)
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellFar(tracked(pose), c, alpha, ops)
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellNear(tracked(pose), c, alpha * 0.5f, ops)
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
    /** Bras tendus (« des câbles ») : longueur épaule–poignet à [Bones.STRAIGHT_SLACK] près de l'allonge complète. */
    private const val ARM = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
    override val phases = listOf(
        Phase(1f, "Départ au sol", "Barre au-dessus du milieu du pied, tibias proches, dos neutre, épaules légèrement devant la barre."),
        Phase(0.5f, "Passage des genoux", "La barre reste au contact des jambes, hanches et épaules montent ensemble."),
        Phase(0f, "Verrouillage", "Debout, hanches tendues, sans hyperextension du dos."),
    )

    /** Barre au-dessus du milieu du pied, de bout en bout : trajectoire verticale. */
    private val barX = midfoot + 2f
    private val floorBarY = 930f - Equipment2027.PLATE_R
    /**
     * Départ au sol (L-CL-23, revue 0.47) : dos à 28° de l'horizontale (62° de la verticale), hanches environ 13 cm
     * au-dessus des genoux, tibias inclinés d'environ 14° au contact de la barre — pas un squat.
     */
    private const val FLOOR_TRUNK = 66f
    /**
     * Passage des genoux : hanches et épaules sont montées ensemble (le dos ne s'est redressé que de 10°), barre juste
     * sous le genou, tibias presque verticaux, genou derrière la barre.
     */
    private const val KNEE_TRUNK = 56f
    private const val KNEE_BAR_Y = 700f
    /** Marge d'allonge laissée à la jambe des fautes : pieds écartés et pointes ouvertes, la 3D en demande un peu plus. */
    private const val LEG_MARGIN = 6f

    private fun shoulderOffset(trunk: Float): Vec { val axis = Vec.dir(trunk); return axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x }

    /** Bras tendus sous les épaules ; les épaules sont [ahead] devant la barre. Rend la hanche et le poignet. */
    private fun fromBar(trunkFromVertical: Float, barY: Float, ahead: Float): Pair<Vec, Vec> {
        val wrist = Vec(barX, barY - 18f)
        val shoulder = Vec(wrist.x + ahead, wrist.y - sqrt(ARM * ARM - ahead * ahead))
        return (shoulder - shoulderOffset(deg(trunkFromVertical - 90f))) to wrist
    }
    private val kneeReach = (fromBar(KNEE_TRUNK, KNEE_BAR_Y, 6f).first - ankle).length

    /**
     * Posture juste. Du sol au genou (u ≤ ½) : la barre monte, le dos garde presque son angle. Du genou au verrouillage :
     * le dos se redresse et les jambes finissent de se tendre, vite d'abord, sans que le genou repasse devant la barre ;
     * la hauteur de barre est celle qui donne aux jambes leur extension (recherche par dichotomie).
     */
    private fun right(phase: Float): Triple<Vec, Float, Vec> {
        val u = 1f - phase
        if (u <= 0.5f) {
            val s = u / 0.5f
            val t = lerp(FLOOR_TRUNK, KNEE_TRUNK, s)
            val (hip, wrist) = fromBar(t, lerp(floorBarY, KNEE_BAR_Y, s), lerp(12f, 6f, s))
            return Triple(hip, deg(t - 90f), wrist)
        }
        val s = (u - 0.5f) / 0.5f
        val t = lerp(KNEE_TRUNK, 0f, ease(s))
        val reach = lerp(kneeReach, STRAIGHT_LEG, 1f - (1f - s) * (1f - s))
        fun at(ahead: Float): Pair<Vec, Vec> {
            var lo = 300f; var hi = KNEE_BAR_Y
            repeat(48) {
                val mid = (lo + hi) / 2
                if ((fromBar(t, mid, ahead).first - ankle).length > reach) lo = mid else hi = mid
            }
            return fromBar(t, (lo + hi) / 2, ahead)
        }
        // La barre glisse contre l'avant des cuisses (L-CL-23, revue : elle entrait dans la cuisse au verrouillage) : si
        // elle y entre, les épaules passent derrière la barre, le corps recule, la barre reste au-dessus du milieu du pied.
        var ahead = lerp(6f, 0f, s)
        if ((at(ahead).let { (h, w) -> thighGap(h, w + Vec(0f, 18f)) } ?: 1f) < 0f) {
            var lo = -120f; var hi = ahead
            repeat(32) {
                val mid = (lo + hi) / 2
                if ((at(mid).let { (h, w) -> thighGap(h, w + Vec(0f, 18f)) } ?: 1f) < 0f) hi = mid else lo = mid
            }
            ahead = lo
        }
        val (hip, wrist) = at(ahead)
        return Triple(hip, deg(t - 90f), wrist)
    }

    /**
     * Écart entre la barre et l'avant de la cuisse (jambe tendue de la hanche à la cheville, genou vers l'avant),
     * négatif si la barre entre dans la cuisse ; null quand la barre n'est pas à hauteur de cuisse.
     */
    private fun thighGap(hip: Vec, bar: Vec): Float? {
        val thigh = listOf(1, -1).map { IK.twoBone(hip, ankle, Bones.THIGH, Bones.SHANK, it).first }.maxBy { (hip + Vec.dir(it) * Bones.THIGH).x }
        val axis = Vec.dir(thigh)
        val front = Vec(-axis.y, axis.x).let { if (it.x < 0f) it * -1f else it }
        val rel = bar - hip
        val along = (rel.x * axis.x + rel.y * axis.y) / Bones.THIGH
        if (along < 0f || along > 1f) return null
        return rel.x * front.x + rel.y * front.y - ProfileBody.THIGH.front(along) - Equipment2027.BAR_R
    }

    /** Bras tendu qui pivote vers l'avant autour de l'épaule jusqu'à poser la barre sur l'avant des cuisses. */
    private fun onThighs(hip: Vec, shoulder: Vec, wrist: Vec): Vec {
        fun hand(dx: Float) = Vec(shoulder.x + dx, shoulder.y + sqrt(ARM * ARM - dx * dx))
        val dx0 = (wrist.x - shoulder.x).coerceIn(-ARM, ARM)
        if ((thighGap(hip, wrist + Vec(0f, 18f)) ?: 1f) >= 0f) return wrist
        var lo = dx0; var hi = ARM * 0.7f
        repeat(32) { val mid = (lo + hi) / 2; if ((thighGap(hip, hand(mid) + Vec(0f, 18f)) ?: 1f) < 0f) lo = mid else hi = mid }
        return hand(hi)
    }

    /**
     * Phase 0 = verrouillage debout ; 1 = départ au sol (montrée pleine, la plus exigeante). Tête dans l'axe du dos.
     * Fautes : `trunkD` (buste plus couché, ou penché en arrière au verrouillage), `barDx` (barre éloignée des jambes,
     * bras tendus vers l'avant), `hipDx` (bassin projeté), `hipsFirst` (les hanches montent seules : épaules et barre
     * restent à la hauteur juste).
     */
    private fun solve(phase: Float, trunkD: Float = 0f, barDx: Float = 0f, hipDx: Float = 0f, hipsFirst: Boolean = false): Pose {
        val (rightHip, rightTrunk, rightWrist) = right(phase)
        val trunk = rightTrunk + trunkD
        val off = shoulderOffset(trunk)
        val hip: Vec
        var wrist = rightWrist
        if (hipsFirst) {
            // Épaules et barre à la hauteur de la posture juste ; le tronc se couche, les hanches montent. Quand les jambes
            // n'ont plus l'allonge (près du verrouillage), elles sont tendues les premières : les hanches montent autant
            // qu'elles le permettent, et ce sont les épaules et la barre qui restent en retard, plus bas.
            val up = rightHip + shoulderOffset(rightTrunk) - off
            val reach = STRAIGHT_LEG - LEG_MARGIN
            val len = (up - ankle).length
            hip = if (len <= reach) up else ankle + (up - ankle) * (reach / len)
            if (len > reach) {
                val shoulder = hip + off
                val dx = (rightWrist.x - shoulder.x).coerceIn(-ARM, ARM)
                wrist = Vec(shoulder.x + dx, shoulder.y + sqrt(ARM * ARM - dx * dx))
            }
        } else if (hipDx != 0f || trunkD != 0f) {
            // Bassin projeté de [hipDx], jambes tendues ; le buste bascule derrière les hanches ; la barre reste posée sur
            // l'avant des cuisses, au-dessus du pied (revue L-CL-23 : épaules gardées au-dessus de la barre, le bassin
            // partait de 22 cm et la barre au-delà des orteils).
            val x = rightHip.x + hipDx
            hip = Vec(x, ankle.y - sqrt(STRAIGHT_LEG * STRAIGHT_LEG - (ankle.x - x).let { it * it }))
            wrist = onThighs(hip, hip + off, hip + off + Vec(0f, ARM))
        } else hip = rightHip
        if (barDx != 0f) {
            // Barre éloignée des jambes : le bras tendu pivote vers l'avant autour de l'épaule.
            val shoulder = hip + off
            val dx = (rightWrist.x + barDx - shoulder.x).coerceIn(-ARM, ARM)
            wrist = Vec(shoulder.x + dx, shoulder.y + sqrt(ARM * ARM - dx * dx))
        }
        val lean = (rightTrunk - deg(-90f)).coerceAtLeast(0f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + lean * 0.05f, head = trunk + lean * 0.1f,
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
        // Les hanches montent seules en quittant le sol ; vers le verrouillage, elles ne montent qu'autant que la jambe
        // tendue le permet (au-delà, le talon décollerait, mesuré par la 3D).
        FaultKind.HIPS_SHOOT_UP -> solve(phase, trunkD = deg(16f) * ((phase / 0.4f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }), hipsFirst = true)
        // Barre qui part devant : le bras reste tendu et pivote depuis l'épaule ; ≈ 11 cm devant sa place (revue L-CL-23 : un
        // écart de 6 cm se lisait comme une barre bien collée).
        FaultKind.BAR_AWAY_FROM_LEGS -> solve(phase, barDx = 60f)
        // Verrouillage en arrière : bassin projeté d'environ 11 cm, buste renversé de 24° derrière les hanches.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(0f, trunkD = deg(-24f), hipDx = 60f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR) + Vec(0f, 18f)
    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) = Equipment2027.floor(930f, 160f, 860f, c, ops)
    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellFar(tracked(pose), c, alpha, ops)
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) = Equipment2027.barbellNear(tracked(pose), c, alpha, ops)
}

object ExerciseMotions {
    /** Mouvements avec gréement 3D (parité [com.programmesport.visual.rig3d.Motions3D.ALL]). */
    val ALL: List<ExerciseMotion> = listOf(BenchPress, PullUp, BackSquat, PushUp, Deadlift, BarRow, BarRdl, LegPress, LatPulldown, Farmer, DbStepUp, ReverseLunge, HipThrust, FrontPlank, Burpee, BoxJump)

    /**
     * Candidats L-CL-37 : 2D disponible, 3D insuffisante ; hors [guide.Guides.IDS].
     * Codex n'admet dans l'app qu'après contrôle des démos (voir NOTE-CODE-LCL37.md).
     */
    val CANDIDATES: List<ExerciseMotion> = listOf(
        StrictPress, Dips, GobletSquat,
        DeadHang, BulgarianSplit, BearCrawl, HangingKnee,
        SledPush, SledPull,
        // Lot L-CL-48 : trois exercices sans guide, choisis par fréquence dans les modèles de séances.
        // (`wall_pushup` et `side_plank` restent « à revoir » : cf. ETAT.md.)
        BodySquat, ScapPull, Walk,
        // Lot L-CL-49 : cinq exercices sans guide, choisis par fréquence puis par ordre alphabétique.
        Calf, DiamondPushUp,
        // Lot L-CL-50 : lot 5, reprises et nouveaux exercices.
        BarCurl, BicepsCurl, BoxSquat, FrontRaise, HipHinge,
        // Reprises du lot 5 : bird_dog et db_lunge, corrigees sur le moteur 3D.
        BirdDog, DbLunge,
        // Lot L-CL-51 : trois nouveaux exercices sans guide.
        DbPress, GoodMorning, TricepsPushdown,
        // Lot L-CL-52 : lot 7, cinq mobilités sans guide.
        // (`hip90` — rotations de hanche assises — sort du lot : le geste est dans le plan frontal,
        //  illisible de profil ; cf. QUESTIONS.md §15.)
        Ankle, Breathing, WallSlide, LegSwing, CatCow,
        // Lot L-CL-53 : lot 8, cinq exercices sans guide.
        // (`thoracic` — rotation couchée sur le côté — et `chest_press` — développé à la machine —
        //  sortent du lot : plan transverse et machine assise, hors profil ; cf. QUESTIONS.md §15.)
        HipStretch, DeadBug, Bridge, SitStand, KbSwing,
        // Lot L-CL-54 : lot 9, cinq exercices sans guide.
        ArchHold, BroadJump, BurpeeStep, ChestBar, Crunch,
        // Lot L-CL-55 : lot 10, cinq exercices au sol sans guide.
        HollowHold, HollowRock, ReverseCrunch, SingleBridge, ScapPushup,
        DbBench, HollowTuck, MountainClimber, CalfSeated, DbRow,
        KneePushup, ArmCircle, Pullover, DoubleCalf, KneeMarch,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        KneePushup, ArmCircle, Pullover, DoubleCalf, KneeMarch,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        KneePushup, ArmCircle, Pullover, DoubleCalf, KneeMarch,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        InclinePushup, CouchStretch, ShoulderTap, FrontSquat, StepUp,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        PikePushup, SumoSquat, SingleRdl, TricepsKickback, Chinup,
        SplitSquat, KbDeadlift, Situp, NeutralPullup, LSit,
        // Lot L-CL-61 : lot 16 — le gainage latéral, écrit au lot 48 mais jamais enregistré
        // (« à revoir » : il lui fallait un modèle 3D dédié). Il est livré avec le sien.
        SidePlank,
    )
    /**
     * Ancien parking L-CL-42 « 2D only » : vide depuis L-CL-43 (bulgarian_split / db_step_up
     * promus en [CANDIDATES] après cinématique 3D fidèle). Conservé pour les lecteurs historiques.
     */
    val LCL42_2D: List<ExerciseMotion> = emptyList()

    /** Modèles 2D/3D candidats hors [guide.Guides.IDS] / [ALL]. L-CL-41 : machines débloquées (contenu check+fault). */
    val CANDIDATE_IDS: List<String> = CANDIDATES.map { it.exerciseId }
    /** Vide depuis L-CL-41 : `leg_press` / `lat_pulldown` ont consignes mesurables et faute dessinable. */
    val CANDIDATE_BLOCKED_IDS: List<String> = emptyList()

    fun of(exerciseId: String) =
        ALL.firstOrNull { it.exerciseId == exerciseId }

    fun ofCandidate(exerciseId: String) = CANDIDATES.firstOrNull { it.exerciseId == exerciseId }
}

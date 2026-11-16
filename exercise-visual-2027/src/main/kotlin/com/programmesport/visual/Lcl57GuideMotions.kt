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
 * Mouvements L-CL-57 (lot 12) : `knee_pushup`, `arm_circle`, `pullover`, `double_calf`,
 * `knee_march`.
 *
 * Cinq exercices de profil : une poussée sur les genoux, des cercles de bras, un mouvement
 * d'haltères allongé, un travail de mollets debout et une marche à genou levée. Chacun reprend un
 * modèle **déjà validé** (pompe, développé couché, position debout) plutôt qu'une géométrie neuve.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L57_FLOOR = 930f


// ─── Modèle debout partagé (développé haltères debout du lot 6) ───────────────

/** Debout, pieds à plat, buste vertical : le modèle du développé haltères debout (`DbPress`). */
private object Standing {
    val ankle = Vec(560f, L57_FLOOR - Bones.ANKLE_HEIGHT)
    val hip = Vec(540f, ankle.y - STRAIGHT_LEG)
    const val TRUNK = -90f
    val shoulder: Vec get() = hip + Vec.dir(deg(TRUNK)) * Bones.SHOULDER.y
}

// ─── knee_pushup : pompes sur les genoux ─────────────────────────────────────

/**
 * Pompes sur les genoux : appui sur les mains et les genoux, **le buste descend entre les mains**
 * (les coudes plient, comme dans une pompe) puis le sol est repoussé.
 *
 * Les mains ne bougent pas : l'épaule descend **à la verticale** de la main, donc le bras se
 * replie (c'est la différence avec la pompe scapulaire du lot 10, où le bras reste droit et où le
 * corps pivote autour des mains).
 */
object KneePushup : ExerciseMotion {
    override val exerciseId = "knee_pushup"
    override val nameFr = "Pompes sur les genoux"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "poitrine"
    override val floorY = L57_FLOOR

    /** Mains plantées, devant des épaules. */
    private val wrist = Vec(760f, L57_FLOOR - 16f)
    /** Longueur du bras tendu. */
    private val arm = Bones.UPPER_ARM + Bones.FOREARM
    /** Descente de l'épaule : le buste descend entre les mains. */
    private const val DROP = 78f
    /** Genoux au sol : c'est le **pivot** du mouvement. */
    private const val KNEE_Y = L57_FLOOR - 64f
    private const val KNEE_X = 585f
    /** Angle de la cuisse au départ (hanche en haut et en arrière du genou). */
    private const val THIGH_START = -118.7f
    /** Angle de la cuisse au bas de la poussée : la hanche monte un peu. */
    private const val THIGH_END = -112f
    /** Tronc au départ et au bas : le buste se redresse quand la poitrine descend. */
    private const val TRUNK_START = -10f
    private const val TRUNK_END = 3f
    /** Talon : le tibia traîne à plat derrière le genou. */
    private const val ANKLE_X = KNEE_X - 180f

    override val phases = listOf(
        Phase(0f, "Haut", "Bras tendus, ligne genoux–hanches–tête."),
        Phase(0.4f, "Descente", "Le buste descend entre les mains, coudes en arrière."),
        Phase(0.7f, "Bas", "La poitrine frôle le sol, la ligne tient."),
        Phase(1f, "Poussée", "Le sol est repoussé, le corps remonte."),
    )

    private fun solve(phase: Float, drop: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        // Le **genou est le pivot** : la hanche monte un peu, le tronc se redresse, la poitrine
        // descend entre les mains et le bras se replie. C'est la cinématique d'une vraie pompe.
        val thigh = deg(THIGH_START + (THIGH_END - THIGH_START) * t)
        val trunk = deg(TRUNK_START + (TRUNK_END - TRUNK_START) * t)
        val knee = Vec(KNEE_X, KNEE_Y)
        val hip = knee + Vec.dir(thigh) * Bones.THIGH
        val ankle = Vec(ANKLE_X, KNEE_Y + 8f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = deg(-4f), head = deg(4f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Pied à 100° : le tibia est presque horizontal, le pied à plat sur le tapis.
            footNear = deg(100f), footFar = deg(100f),
            // Genou : il reste en avant de la hanche, sur son appui.
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les bassins s'affaissent sous la ligne des genoux.
        FaultKind.SAGGING_HIPS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 48f), trunk = deg(deg(base.trunk) + 8f),
                neck = deg(-4f), head = deg(4f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les bassins restent trop hauts : le buste ne descend pas.
        FaultKind.PIKED_HIPS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -66f), trunk = deg(deg(base.trunk) - 12f),
                neck = deg(-4f), head = deg(4f),
                ankleNear = base.ankle(Near.NEAR) + Vec(60f, 0f),
                ankleFar = base.ankle(Near.FAR) + Vec(60f, 0f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le corps glisse en avant, les mains ne restent plus sous les épaules.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(90f, 0f), trunk = base.trunk, neck = deg(-4f), head = deg(4f),
                ankleNear = base.ankle(Near.NEAR) + Vec(90f, 0f),
                ankleFar = base.ankle(Near.FAR) + Vec(90f, 0f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La tête part vers le sol avant la poitrine.
        FaultKind.HEAD_DROPPED -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(22f), head = deg(36f),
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

    override fun tracked(pose: Pose) = pose.trunkPoint(Point(46f, 228f))

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.CHEST -> tracked(pose)
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.WRIST -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(wrist.x, L57_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── arm_circle : cercles d'épaules et de bras ──────────────────────────────

/**
 * Cercles de bras : debout, les bras levés à hauteur d'épaules et **en avant**, ils décrivent de
 * petits cercles dans le plan de profil (c'est le seul plan visible ici), tandis que les épaules
 * roulent en remuant la base du cou.
 *
 * Le poignet décrit donc un **cercle** autour de l'épaule, et l'amplitude des cercles reste petite.
 */
object ArmCircle : ExerciseMotion {
    override val exerciseId = "arm_circle"
    override val nameFr = "Cercles d'épaules et de bras"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.SHOULDER
    override val trackedFr = "main"
    override val floorY = L57_FLOOR

    /**
     * Le cercle est **devant** l'épaule et **petit** (c'est ce que demande le catalogue : « de
     * petits cercles réguliers »). Un grand cercle centré sur l'épaule ferait passer le bras
     * derrière le tronc (mesuré +52,2° pour une limite à +50°).
     */
    private const val RADIUS = 70f
    /** Distance du centre du cercle devant l'épaule. */
    private const val FORWARD = 150f

    override val phases = listOf(
        Phase(0f, "Départ", "Bras levés à hauteur d'épaules, buste droit."),
        Phase(0.5f, "Cercles", "Les bras décrivent de petits cercles réguliers."),
        Phase(1f, "Retour", "Les bras se reposent."),
    )

    private fun solve(phase: Float): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Un tour complet sur le cycle : le poignet tourne autour de l'épaule.
        val angle = 360f * p
        val shoulder = Standing.shoulder
        val wrist = shoulder + Vec(
            FORWARD + cos(deg(angle)) * RADIUS,
            -30f + sin(deg(angle)) * RADIUS * 0.8f,
        )
        // Les épaules roulent : la base du cou tourne de ±5°.
        val trunk = deg(Standing.TRUNK + 5f * sin(deg(angle)))
        return solveSplitPose(
            hip = Standing.hip, trunk = trunk, neck = deg(-88f), head = deg(-86f),
            ankleNear = Standing.ankle, ankleFar = Standing.ankle + FAR,
            footNear = deg(0f), footFar = deg(0f),
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste part sur le côté pendant les cercles.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) - 14f), neck = deg(-88f), head = deg(-86f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // L'appui saute : la personne perd l'équilibre.
        FaultKind.FEET_UNSTABLE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(-88f), head = deg(-86f),
                ankleNear = base.ankle(Near.NEAR) + Vec(70f, -40f),
                ankleFar = base.ankle(Near.FAR) + Vec(70f, -40f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La tête s'incline : le cou compense le mouvement des épaules.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(-64f), head = deg(-50f),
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

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.SHOULDER -> pose.shoulder
        Anchor.PELVIS -> pose.hip
        Anchor.FLOOR -> Vec(Standing.ankle.x, L57_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── pullover : pull-over avec haltère ──────────────────────────────────────

/**
 * Pull-over avec haltère : allongé sur le banc (position du développé couché admis : tête à
 * gauche, pieds à droite), l'haltère tenu à deux mains au-dessus du thorax, les bras s'allongent
 * **derrière la tête** puis reviennent.
 *
 * Les bras passent donc de l'avant de l'épaule à l'arrière de la tête : c'est un trajet long, le
 * point suivi est la main.
 */
object Pullover : ExerciseMotion {
    override val exerciseId = "pullover"
    override val nameFr = "Pull-over avec haltère"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.SHOULDER
    override val trackedFr = "haltère"
    override val floorY = L57_FLOOR

    private val benchTop = L57_FLOOR - Equipment2027.BENCH_TOP
    private val hip = Vec(640f, benchTop - 64f)
    private val trunk = PI.toFloat()
    private val shoulder = Vec(hip.x - Bones.SHOULDER.y, hip.y - Bones.SHOULDER.x)

    /** Au-dessus du thorax, bras presque tendus. */
    private val top = Vec(shoulder.x + 96f, shoulder.y - 286f)

    /** Derrière la tête, bras tendus. */
    private val back = Vec(shoulder.x - 232f, shoulder.y - 176f)

    private val ankle: Vec = run {
        val y = L57_FLOOR - Bones.ANKLE_HEIGHT
        (760..960).map { x -> Vec(x.toFloat(), y) }.minBy { a ->
            val p = solve(0f, a)
            kotlin.math.abs((a.x + 34f) - p.knee(Near.NEAR).x + 6f)
        }
    }

    override val phases = listOf(
        Phase(0f, "Départ", "Haltère au-dessus du thorax, bas du dos posé."),
        Phase(0.4f, "Derrière la tête", "Les bras s'allongent derrière la tête."),
        Phase(0.7f, "Amplitude", "L'amplitude est atteinte, le dos reste posé."),
        Phase(1f, "Retour", "L'haltère revient au-dessus du thorax."),
    )

    private fun db(p: Float): Vec =
        Vec(lerp(top.x, back.x, ease(p)), lerp(top.y, back.y, ease(p)))

    private fun solve(p: Float, ankleAt: Vec = ankle, dbAt: Vec = db(p)): Pose = solveSplitPose(
        hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(2f),
        ankleNear = ankleAt, ankleFar = ankleAt + FAR,
        footNear = deg(180f), footFar = deg(180f),
        knee = { -it.y },
        wristNear = dbAt, wristFar = dbAt + FAR,
        handNear = null, elbow = { it.y },
        farOffset = FAR,
    )

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bas du dos se creuse quand les bras vont derrière la tête.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip - Vec(0f, 44f), trunk = deg(180f), neck = deg(186f), head = deg(188f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les coudes se bloquent et le buste se redresse.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(172f), neck = deg(176f), head = deg(174f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR) + Vec(0f, -30f),
                wristFar = base.wrist(Near.FAR) + Vec(0f, -30f),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La tête se décolle du banc.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solveSplitPose(
                // La tête se décolle du banc : le cou s'ouvre et le haut du dos se soulève.
                hip = base.hip, trunk = deg(176f), neck = deg(214f), head = deg(234f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.BAR -> pose.wrist(Near.NEAR)
        Anchor.SHOULDER -> pose.shoulder
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 30f))
        Anchor.PELVIS -> pose.hip
        Anchor.BENCH -> Vec(hip.x, benchTop)
        Anchor.FLOOR -> Vec(ankle.x, L57_FLOOR)
        else -> null
    }

    override fun extraBounds(): List<Vec> = listOf(Vec(650f, benchTop), Vec(back.x, back.y))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.bench(L57_FLOOR, 470f, 830f, equipmentColors, ops)
    }
}

// ─── double_calf : élévations des mollets sur deux pieds ─────────────────────

/**
 * Mollets debout : les talons se soulèvent (le pied pivote sur les orteils), une main prend un
 * appui pour l'équilibre. Même construction que le mollet assis du lot 11, debout cette fois.
 */
object DoubleCalf : ExerciseMotion {
    override val exerciseId = "double_calf"
    override val nameFr = "Élévations des mollets sur deux pieds"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "talon"
    override val floorY = L57_FLOOR

    /** Le talon se soulève de 30° : le pied pivote sur les orteils. */
    private const val LIFT = 30f
    /** Appui d'équilibre, à côté de la personne. */
    private val supportX = 760f

    override val phases = listOf(
        Phase(0f, "Départ", "Debout, pieds parallèles, une main sur l'appui."),
        Phase(0.45f, "Montée", "On pousse sur les avant-pieds, les talons montent."),
        Phase(0.75f, "Haut", "Les mollets sont contractés, l'appui est stable."),
        Phase(1f, "Descente", "Les talons redescendent lentement."),
    )

    private fun solve(phase: Float, lift: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val l = if (lift.isNaN()) LIFT * t else lift
        val trunk = deg(Standing.TRUNK)
        val shoulder = Standing.shoulder
        // La main d'appui est sur l'appui, l'autre bras reste le long du corps.
        val wristSupport = Vec(supportX, L57_FLOOR - 150f)
        val wristFree = Vec(shoulder.x + 34f, shoulder.y + 282f)
        return solveSplitPose(
            hip = Standing.hip, trunk = trunk, neck = deg(-88f), head = deg(-86f),
            ankleNear = Standing.ankle, ankleFar = Standing.ankle + FAR,
            footNear = deg(-l), footFar = deg(-l),
            knee = { it.x },
            wristNear = wristFree, wristFar = wristSupport,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les pieds roulent vers l'extérieur.
        FaultKind.FEET_UNSTABLE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(-88f), head = deg(-86f),
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, -26f),
                ankleFar = base.ankle(Near.FAR) + Vec(0f, -26f),
                footNear = deg(-38f), footFar = deg(-38f),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le buste se couche en avant pour passer plus de poids.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-76f), neck = deg(-74f), head = deg(-72f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Rebond à la descente.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(-88f), head = deg(-86f),
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, -22f),
                ankleFar = base.ankle(Near.FAR) + Vec(0f, -22f),
                footNear = deg(28f), footFar = deg(28f),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    /** Le talon : il est **derrière** la cheville et pivote avec le pied. */
    private fun heel(pose: Pose): Vec =
        pose.ankle(Near.NEAR) - Vec.dir(pose.foot.getValue(Near.NEAR)) * 24f

    override fun tracked(pose: Pose) = heel(pose)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HEEL -> heel(pose)
        Anchor.ANKLE -> pose.ankle(Near.NEAR)
        Anchor.FOOT -> pose.ankle(Near.NEAR) + Vec.dir(pose.foot.getValue(Near.NEAR)) * 40f
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.FLOOR -> Vec(Standing.ankle.x, L57_FLOOR)
        else -> null
    }

    /** L'appui d'équilibre dépasse le corps : il reste dans le cadre. */
    override fun extraBounds(): List<Vec> = listOf(Vec(supportX, L57_FLOOR - 150f))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
        // L'appui : un simple montant vertical, dessiné à la main.
        val c = equipmentColors
        ops += DrawOp.FillPath(
            Smooth.polygon(
                listOf(
                    Vec(supportX - 9f, L57_FLOOR - 170f), Vec(supportX + 9f, L57_FLOOR - 170f),
                    Vec(supportX + 9f, L57_FLOOR - 10f), Vec(supportX - 9f, L57_FLOOR - 10f),
                )
            ),
            Fill.Solid(c.frame), 0.95f,
        )
        ops += DrawOp.FillPath(
            Smooth.roundRect(Vec(supportX, L57_FLOOR - 5f), 70f, 10f, 4f), Fill.Solid(c.frame),
        )
    }
}

// ─── knee_march : marche avec montée de genou ───────────────────────────────

/**
 * Marche à genou levée : debout, un genou monte devant jusqu'à la hauteur de la taille, le buste
 * reste vertical, on change de côté. Le genou qui monte est **la jambe proche** : l'autre reste
 * tendue au sol.
 */
object KneeMarch : ExerciseMotion {
    override val exerciseId = "knee_march"
    override val nameFr = "Marche avec montée de genou"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "genou"
    override val floorY = L57_FLOOR

    /** Hauteur du genou au sommet de la montée. */
    private const val KNEE_UP = 330f
    /** Avance de la cheville au sommet : le pied vient sous le genou. */
    private const val STEP = 150f

    override val phases = listOf(
        Phase(0f, "Départ", "Debout, poids réparti sur les deux pieds."),
        Phase(0.5f, "Montée", "Un genou monte devant, le buste reste droit."),
        Phase(1f, "Retour", "Le pied repose, on change de côté."),
    )

    private fun solve(phase: Float, up: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.5f) ease(p / 0.5f) else ease((1f - p) / 0.5f)
        val u = if (up.isNaN()) t else up
        // La jambe qui monte : la cheville avance et se soulève un peu.
        val ankleNear = Vec(Standing.ankle.x + STEP * u, Standing.ankle.y - 110f * u)
        // L'autre jambe reste au sol, en arrière.
        val ankleFar = Vec(Standing.ankle.x - 40f, Standing.ankle.y)
        return solveSplitPose(
            hip = Standing.hip, trunk = deg(Standing.TRUNK), neck = deg(-88f), head = deg(-86f),
            ankleNear = ankleNear, ankleFar = ankleFar,
            footNear = deg(0f), footFar = deg(0f),
            // Le genou monte : le pôle le place **au-dessus** de la cheville.
            knee = { -it.y },
            wristNear = Vec(Standing.shoulder.x + 30f, Standing.shoulder.y + 282f),
            wristFar = Vec(Standing.shoulder.x + 30f, Standing.shoulder.y + 282f) + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste se couche en avant quand le genou monte.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-76f), neck = deg(-74f), head = deg(-72f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin pivote vers le côté du genou qui monte.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -44f), trunk = deg(deg(base.trunk) - 5f),
                neck = deg(-88f), head = deg(-86f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La jambe part d'un coup : le pied quitte le sol trop vite.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(-88f), head = deg(-86f),
                ankleNear = base.ankle(Near.NEAR) + Vec(120f, -70f),
                ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.ANKLE -> pose.ankle(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.FLOOR -> Vec(Standing.ankle.x, L57_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L57_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

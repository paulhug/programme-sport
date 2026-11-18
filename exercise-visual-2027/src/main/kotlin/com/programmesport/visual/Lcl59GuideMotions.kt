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
 * Mouvements L-CL-59 (lot 14) : `pike_pushup`, `sumo_squat`, `single_rdl`, `triceps_kickback`, `chinup`.
 *
 * Cinq exercices de profil : une poussée en V, un squat au kettlebell, un soulevé roumain sur une
 * jambe, une extension de triceps buste incliné et une traction supination. Chacun reprend un
 * modèle **déjà validé** (pompe, position debout, tirage avec appui, traction) plutôt qu'une
 * géométrie neuve.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L59_FLOOR = 930f




// ─── pike_pushup : pompes en V ──────────────────────────────────────────────

/**
 * Pompes en V : les **hanches sont levées** (plus haut que les épaules), les mains au sol et la
 * tête entre les bras.
 *
 * La construction est celle d'une vraie pompe en V : les bras restent verticaux (l'épaule est à la
 * longueur du bras au-dessus de la main), les jambes sont tendues (la hanche est à la longueur de
 * la jambe au-dessus du pied) — donc **la hanche est plus haute que l'épaule**, ce qui fait le « V ».
 * Le mouvement est la flexion des coudes : la tête descend vers le sol.
 */
object PikePushup : ExerciseMotion {
    override val exerciseId = "pike_pushup"
    override val nameFr = "Pompes en V"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "tête"
    override val floorY = L59_FLOOR

    /** Mains au sol. */
    private val wrist = Vec(830f, L59_FLOOR - 16f)
    private val arm = Bones.UPPER_ARM + Bones.FOREARM
    /** Descente de l'épaule vers la main (les coudes plient, la tête descend). */
    private const val DROP = 96f
    /** Hanche : à la longueur de la jambe au-dessus du pied (le « V »). */
    private val hipUp = Vec(700f, L59_FLOOR - 420f)

    override val phases = listOf(
        Phase(0f, "Haut", "Hanches levées, corps en V, tête entre les bras."),
        Phase(0.4f, "Descente", "Les coudes plient, la tête descend vers le sol."),
        Phase(0.7f, "Bas", "La tête est près du sol, les hanches restent levées."),
        Phase(1f, "Poussée", "Le sol est repoussé, le V revient."),
    )

    private fun solve(phase: Float, drop: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        val d = if (drop.isNaN()) DROP * t else drop
        // L'épaule descend vers la main, le bras se replie ; la hanche reste haute.
        val shoulder = Vec(wrist.x - 14f, wrist.y - (arm - d))
        val trunk = deg(55f + 3f * (d / DROP))
        val hip = hipUp
        // La jambe est **très légèrement** fléchie et le pied est **un peu en arrière** du genou :
        // exactement à la longueur des deux os, la cinématique inverse est dégénérée, et si le
        // pied est sous le genou, l'angle tronc–cuisse sort de sa plage (mesuré -179,7°).
        val ankle = Vec(hip.x - 80f, L59_FLOOR - 78f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(6f), head = trunk + deg(10f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            footNear = deg(145f), footFar = deg(145f),
            // Le genou reste **sous la hanche** (la jambe tendue) : le pôle « le plus en avant »
            // mettait le genou en avant et l'angle tronc–cuisse sortait de sa plage (160,2°).
            knee = { -it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les hanches s'affaissent : le corps s'allonge en planche.
        FaultKind.SAGGING_HIPS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 120f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le dos s'arrondit : la tête part devant les mains.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) - 16f),
                neck = deg(deg(base.trunk) - 10f), head = deg(deg(base.trunk) - 4f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les coudes s'écartent sur le côté.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR) + Vec(80f, 0f),
                wristFar = base.wrist(Near.FAR) + Vec(80f, 0f),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La tête se projette devant les mains.
        FaultKind.HEAD_DROPPED -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk,
                neck = deg(deg(base.trunk) + 34f), head = deg(deg(base.trunk) + 50f),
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

    override fun tracked(pose: Pose) = pose.headPivot

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HEAD -> pose.headPivot
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.WRIST -> pose.wrist(Near.NEAR)
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.FLOOR -> Vec(wrist.x, L59_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L59_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L59_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── sumo_squat : squat sumo avec kettlebell ────────────────────────────────

/**
 * Squat sumo : les pieds sont **plus écartés** qu'une largeur de bassin et les pointes légèrement
 * ouvertes ; le kettlebell est tenu devant le buste.
 *
 * La géométrie est celle du squat sur boîte du lot 5 (validée) : le bassin descend, le buste reste
 * quasi vertical, les talons restent au sol. Le kettlebell pend devant, bras relâchés.
 */
object SumoSquat : ExerciseMotion {
    override val exerciseId = "sumo_squat"
    override val nameFr = "Squat sumo avec kettlebell"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "kettlebell"
    override val floorY = L59_FLOOR

    /** Pieds écartés : 1,6 largeur de bassin. */
    private val ankle = Vec(500f, L59_FLOOR - Bones.ANKLE_HEIGHT)
    private val midfoot = ankle.x + 32f
    private const val PELVIS_ABOVE_KNEE = 60f
    private const val SHIN_TILT_DEG = 40f

    private val bottomHip: Vec = run {
        val t = deg(SHIN_TILT_DEG)
        val knee = ankle + Vec(Bones.SHANK * sin(t), -Bones.SHANK * cos(t))
        Vec(knee.x - sqrt(Bones.THIGH * Bones.THIGH - PELVIS_ABOVE_KNEE * PELVIS_ABOVE_KNEE), knee.y - PELVIS_ABOVE_KNEE)
    }
    private val standHipX = midfoot - 30f

    override val phases = listOf(
        Phase(0f, "Debout", "Pieds écartés, kettlebell devant, buste droit."),
        Phase(0.4f, "Descente", "Hanches et genoux descendent ensemble."),
        Phase(0.75f, "Bas", "La cuisse est presque parallèle au sol."),
        Phase(1f, "Remontée", "Poussée dans les talons, le buste reste droit."),
    )

    private fun hipAt(p: Float): Vec {
        val x = lerp(standHipX, bottomHip.x, p)
        val standY = ankle.y - sqrt(STRAIGHT_LEG * STRAIGHT_LEG - (ankle.x - x).let { it * it }.coerceAtMost(STRAIGHT_LEG * STRAIGHT_LEG - 1f))
        return Vec(x, lerp(standY, bottomHip.y, p))
    }

    private fun solve(phase: Float, hipOverride: Vec? = null): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val hip = hipOverride ?: hipAt(t)
        val trunk = deg(lerp(-90f, -80f, t))
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Le kettlebell pend devant, tenu à deux mains, bras relâchés.
        val wrist = Vec(shoulder.x + 52f, shoulder.y + 268f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            footNear = deg(0f), footFar = deg(0f),
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste plonge en avant.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-64f), neck = deg(-62f), head = deg(-60f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les genoux rentrent vers l'intérieur.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) + 10f),
                neck = deg(deg(base.trunk) + 12f), head = deg(deg(base.trunk) + 14f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les talons se décollent.
        FaultKind.HEELS_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, -30f),
                ankleFar = base.ankle(Near.FAR) + Vec(0f, -30f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le kettlebell est tiré vers les épaules : l'exercice devient une traction.
        FaultKind.BAR_AWAY_FROM_LEGS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR) + Vec(0f, -170f),
                wristFar = base.wrist(Near.FAR) + Vec(0f, -170f),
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
        Anchor.HEEL -> pose.ankle(Near.NEAR)
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.FLOOR -> Vec(ankle.x, L59_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L59_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L59_FLOOR, 60f, 1000f, equipmentColors, ops)
        // Le kettlebell pend devant.
        val w = solve(0f).wrist(Near.NEAR)
        ops += DrawOp.FillPath(
            Smooth.circle(Vec(w.x, w.y + 70f), 42f),
            Fill.Solid(equipmentColors.plate.first), 0.95f,
        )
    }
}

// ─── single_rdl : soulevé de terre roumain sur une jambe ─────────────────────

/**
 * Soulevé roumain sur une jambe : le buste s'engage **depuis les hanches** (comme le tirage avec
 * appui du lot 11), la jambe libre s'allonge derrière et le bassin reste face au sol.
 *
 * La construction reprend celle de `db_row` (buste incliné, main d'appui sur le banc) : la charge
 * est dans la main **opposée** au pied porteur, et c'est la jambe libre qui part en arrière.
 */
object SingleRdl : ExerciseMotion {
    override val exerciseId = "single_rdl"
    override val nameFr = "Soulevé de terre roumain sur une jambe"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "haltère"
    override val floorY = L59_FLOOR

    /** Haut du banc d'appui. */
    private val benchTop = L59_FLOOR - 235f
    /** Pied porteur, au sol. */
    private val ankle = Vec(420f, L59_FLOOR - Bones.ANKLE_HEIGHT)
    /** Main d'appui, sur le banc, **en avant** du buste : plus loin, le bras se replie trop. */
    private val wristSupport = Vec(800f, benchTop - 16f)
    /** Buste incliné : le tronc part de la verticale de 34° (au-delà, l'angle tronc–cuisse sort). */
    private const val TORSO = 34f
    /** Haltère, dans la main opposée au pied porteur : elle descend avec le buste. */
    private val loadTop = Vec(430f, L59_FLOOR - 430f)
    private val loadBottom = Vec(500f, L59_FLOOR - 210f)

    override val phases = listOf(
        Phase(0f, "Départ", "Debout, haltère dans la main opposée, dos plat."),
        Phase(0.45f, "Descente", "Les hanches s'engagent, la charge descend."),
        Phase(0.75f, "Bas", "La jambe libre s'allonge derrière, le bassin face au sol."),
        Phase(1f, "Remontée", "On revient sur le pied porteur, le dos reste plat."),
    )

    private fun solve(phase: Float, down: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val d = if (down.isNaN()) t else down
        // Le buste s'incline de 0° à 40° : l'amplitude est la flexion de hanche.
        val trunk = deg(TORSO * d)
        val axis = Vec.dir(trunk)
        // Le bassin reste au-dessus du pied porteur, à une longueur de jambe.
        val hip = Vec(ankle.x + 40f, ankle.y - STRAIGHT_LEG + 40f * d)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // La charge pend sous l'épaule, contre la jambe.
        val load = Vec(lerp(loadTop.x, loadBottom.x, d), lerp(loadTop.y, loadBottom.y, d))
        // La jambe libre s'allonge **derrière** : son pied recule, le genou reste bas.
        val ankleFree = Vec(ankle.x - 210f * d, ankle.y + 10f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankleNear = ankle, ankleFar = ankleFree,
            footNear = deg(0f), footFar = deg(0f),
            knee = { it.x },
            wristNear = load, wristFar = wristSupport,
            handNear = null, elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le dos s'arrondit.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -40f), trunk = deg(deg(base.trunk) - 18f),
                neck = deg(deg(base.trunk) - 12f), head = deg(deg(base.trunk) - 6f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin tourne vers le côté.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) + 14f),
                neck = deg(deg(base.trunk) + 18f), head = deg(deg(base.trunk) + 22f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le genou porteur se verrouille.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, -26f),
                ankleFar = base.ankle(Near.FAR) + Vec(0f, -26f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La charge s'éloigne de la jambe.
        FaultKind.BAR_AWAY_FROM_LEGS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR) + Vec(-90f, 0f),
                wristFar = base.wrist(Near.FAR) + Vec(-90f, 0f),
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
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.FOOT -> pose.ankle(Near.NEAR)
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.BENCH -> Vec(wristSupport.x, benchTop)
        Anchor.FLOOR -> Vec(ankle.x, L59_FLOOR)
        else -> null
    }

    override fun extraBounds(): List<Vec> = listOf(Vec(wristSupport.x, benchTop))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L59_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L59_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.bench(L59_FLOOR, 740f, 880f, equipmentColors, ops)
    }
}

// ─── triceps_kickback : extension triceps buste incliné ──────────────────────

/**
 * Extension de triceps buste incliné : une main en appui sur le banc, le buste incliné, le bras
 * chargé **le long du tronc** avec le coude fléchi ; seul l'avant-bras s'allonge derrière.
 *
 * La construction reprend celle du tirage avec appui (buste incliné, main d'appui sur le banc) ;
 * l'extension est un **mouvement de l'avant-bras** autour du coude, le bras ne bouge pas.
 */
object TricepsKickback : ExerciseMotion {
    override val exerciseId = "triceps_kickback"
    override val nameFr = "Extension triceps buste incliné"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haltère"
    override val floorY = L59_FLOOR

    private val benchTop = L59_FLOOR - 235f
    /** Pieds au sol, derrière. */
    private val ankle = Vec(300f, L59_FLOOR - Bones.ANKLE_HEIGHT)
    /** Main d'appui sur le banc, en avant du buste. */
    private val wristSupport = Vec(780f, benchTop - 16f)
    /** Buste incliné de 45°. */
    private const val TORSO = 45f
    /** Haltère : contre la cuisse au départ (coude fléchi), puis l'avant-bras s'allonge derrière. */
    // La charge pend le long du corps, puis l'avant-bras s'allonge **vers l'arrière** (le coude
    // reste au corps) : la main doit rester à la longueur du bras de l'épaule (mesuré : à 21 u, le
    // coude s'hyperextendait de 171,5°).
    private val loadStart = Vec(630f, L59_FLOOR - 50f)
    private val loadEnd = Vec(500f, L59_FLOOR - 50f)

    override val phases = listOf(
        Phase(0f, "Départ", "Main en appui sur le banc, bras chargé le long du tronc."),
        Phase(0.5f, "Extension", "Seul l'avant-bras s'allonge derrière."),
        Phase(1f, "Retour", "L'avant-bras revient lentement."),
    )

    private fun solve(phase: Float, ext: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.5f) ease(p / 0.5f) else ease((1f - p) / 0.5f)
        val e = if (ext.isNaN()) t else ext
        val trunk = deg(TORSO)
        val axis = Vec.dir(trunk)
        val hip = Vec(420f, L59_FLOOR - 470f)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Le bras reste collé au tronc : seule la charge change de place (l'avant-bras s'allonge).
        val load = Vec(lerp(loadStart.x, loadEnd.x, e), loadStart.y)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            footNear = deg(0f), footFar = deg(0f),
            knee = { it.x },
            wristNear = load, wristFar = wristSupport,
            handNear = null, elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // L'épaule se soulève avec la charge.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -40f), trunk = deg(deg(base.trunk) - 10f),
                neck = deg(deg(base.trunk) - 6f), head = deg(deg(base.trunk) - 2f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR) + Vec(0f, -60f),
                wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le buste pivote pendant l'extension.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) + 16f),
                neck = deg(deg(base.trunk) + 20f), head = deg(deg(base.trunk) + 24f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le coude se verrouille en fin de retour.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR) + Vec(-40f, -30f),
                wristFar = base.wrist(Near.FAR),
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
        Anchor.ELBOW -> pose.elbow(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.BENCH -> Vec(wristSupport.x, benchTop)
        Anchor.FLOOR -> Vec(ankle.x, L59_FLOOR)
        else -> null
    }

    override fun extraBounds(): List<Vec> = listOf(Vec(wristSupport.x, benchTop))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L59_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L59_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.bench(L59_FLOOR, 720f, 860f, equipmentColors, ops)
    }
}

// ─── chinup : tractions supination ──────────────────────────────────────────

/**
 * Tractions supination : le profil est celui de la **traction** (modèle admis) ; seule la prise
 * change (paumes vers soi au lieu de l'extérieur).
 */
object Chinup : ExerciseMotion {
    override val exerciseId = "chinup"
    override val nameFr = "Tractions supination"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haut du sternum"
    override val floorY: Float? = null
    override val farOffset = Vec(9f, -5f)
    override val sideBySideDx = -470f

    /** Barre fixe, à hauteur d'homme. */
    private val bar = Vec(520f, 118f)
    override val levelGuide = bar.y to "hauteur de la barre"

    override val phases = listOf(
        Phase(0f, "Suspension", "Bras tendus, épaules engagées, corps immobile."),
        Phase(0.5f, "Tirage", "Les coudes descendent, la poitrine monte vers la barre."),
        Phase(1f, "Menton au-dessus", "Le menton passe au-dessus de la barre, sans élan."),
    )

    /** Bras tendu sous la prise, la main écartée de l'épaule de la largeur de prise. */
    private val hangReach by lazy {
        val lateral = 8f
        val arm = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
        sqrt((arm * arm - lateral * lateral).coerceAtLeast(1f))
    }

    private fun solve(phase: Float, legsHip: Float? = null, neckD: Float? = null, headD: Float? = null): Pose {
        val p = ease(phase)
        val trunk = deg(lerp(-90f, -96f, p))
        val back = lerp(10f, 64f, 1f - (1f - p) * (1f - p) * (1f - p))
        // En haut, l'épaule reste **110 u sous la barre** : plus haut, le bras se replie trop et
        // la flexion de coude franchit sa limite (mesuré : +150,3° pour une limite à +150°).
        val shoulder = Vec(bar.x - back, bar.y + lerp(18f + hangReach, 110f, p))
        val hip = hipForShoulder(shoulder, trunk)
        val thigh = legsHip ?: (trunk + deg(180f - 6f))
        val knee = hip + Vec.dir(thigh) * Bones.THIGH
        val ankle = knee + Vec.dir(thigh + deg(2f)) * Bones.SHANK
        return solvePose(
            hip = hip, trunk = trunk,
            neck = trunk + (neckD ?: deg(lerp(0f, 4f, p))), head = trunk + (headD ?: deg(lerp(2f, 8f, p))),
            ankle = ankle, footAngle = deg(lerp(36f, 40f, p)), knee = { it.x },
            // La main est en **supination** (paumes vers soi) : la main est tournée de l'autre côté.
            wrist = bar + Vec(0f, 18f), handAngle = deg(90f), elbow = { it.x },
            // Le bras est un peu moins comprimé qu'à la traction : à 0,6, la flexion de coude
            // franchissait la limite (mesuré : +150,3° pour une limite à +150°).
            farOffset = farOffset, armScale = lerp(1f, 0.66f, p),
        )
    }

    override fun sagittal(phase: Float): Pose = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Élan : les hanches et les genoux se plient pour aider le tirage.
        FaultKind.KIPPING -> solve(phase, legsHip = deg(42f))
        // Demi-répétition : la montée s'arrête menton sous la barre.
        FaultKind.HALF_REP_PULL -> solve(minOf(phase, 0.5f))
        // On se laisse tomber en fin de répétition : le corps descend d'un coup.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(0f, 70f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = bar + Vec(0f, 18f), handAngle = deg(90f), elbow = { it.x },
                farOffset = farOffset, armScale = 1f,
            )
        }
        // Menton tendu vers la barre.
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase, neckD = deg(35f), headD = deg(-32f))
        // Le corps se hisse vers la barre : les épaules remontent vers les oreilles.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = bar + Vec(0f, 18f), handAngle = deg(90f), elbow = { it.x },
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

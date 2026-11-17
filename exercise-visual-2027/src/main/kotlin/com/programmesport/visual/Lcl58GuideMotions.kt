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
 * Mouvements L-CL-58 (lot 13) : `incline_pushup`, `couch_stretch`, `shoulder_tap`, `front_squat`,
 * `step_up`.
 *
 * Cinq exercices de profil : une poussée sur banc, un étirement au mur, une planche à touches,
 * un squat à la barre et une montée sur marche. Chacun reprend un modèle **déjà validé** (pompe,
 * position debout, squat sur boîte) plutôt qu'une géométrie neuve.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L58_FLOOR = 930f



// ─── incline_pushup : pompes inclinées sur banc ─────────────────────────────

/**
 * Pompes inclinées sur banc : les mains sont sur un **banc** (plus haut que le sol), les pieds
 * reculent au sol, et le corps forme une ligne de la tête aux talons.
 *
 * La construction est celle de la pompe (l'épaule est au-dessus de la main, le corps s'aligne sur
 * les chevilles) : l'épaule descend **vers la main**, donc le coude se replie comme dans une
 * pompe, et le bassin ne descend pas.
 */
object InclinePushup : ExerciseMotion {
    override val exerciseId = "incline_pushup"
    override val nameFr = "Pompes inclinées sur banc"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "poitrine"
    override val floorY = L58_FLOOR

    /** Haut du banc : les mains sont posées dessus. */
    private val benchTop = L58_FLOOR - Equipment2027.BENCH_TOP
    /** Mains sur le banc. */
    private val wrist = Vec(860f, benchTop - 16f)
    /** Longueur du bras tendu. */
    private val arm = Bones.UPPER_ARM + Bones.FOREARM
    /** Descente de l'épaule vers la main. */
    private const val DROP = 66f

    override val phases = listOf(
        Phase(0f, "Haut", "Bras tendus sur le banc, ligne tête–talons."),
        Phase(0.4f, "Descente", "Les coudes vont en arrière, la poitrine approche du bord."),
        Phase(0.7f, "Bas", "La poitrine est au bord du banc."),
        Phase(1f, "Poussée", "Le sol est repoussé, la ligne revient."),
    )

    private fun solve(phase: Float, drop: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.7f) ease(p / 0.7f) else ease((1f - p) / 0.3f)
        val d = if (drop.isNaN()) DROP * t else drop
        // L'épaule descend **vers la main** : le coude se replie, le corps s'aligne sur les chevilles.
        val shoulder = Vec(wrist.x - 34f, wrist.y - (arm - d))
        // Le corps est aligné : la cheville est au sol, **en arrière** de la main (les pieds
        // reculent, comme le catalogue le demande). La jambe est très légèrement fléchie, sinon
        // la cinématique inverse est dégénérée sur la ligne droite.
        val reach = STRAIGHT_LEG + Bones.SHOULDER.y - 6f
        // `asin` rend des **radians**, et `Vec.dir` attend des radians : l'angle du corps est
        // donc manipul�� en radians du début à la fin.
        val a = asin(((L58_FLOOR - Bones.ANKLE_HEIGHT - shoulder.y) / reach).coerceIn(-1f, 1f))
        // L'axe y du rig est inversé (le sol est au plus grand y) : l'arrière du corps est donc
        // **en bas** à gauche, soit dir(180° − a).
        val back = Vec.dir(PI.toFloat() - a)
        val ankle = shoulder + back * reach
        val hip = shoulder + back * Bones.SHOULDER.y
        return solveSplitPose(
            hip = hip, trunk = -a, neck = -a, head = -a,
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Pied à 100° : le tibia est incliné de 45°, l'orteil reste au sol (à 120°, la
            // flexion dorsale sortait de sa plage : mesuré -64,5° pour une limite à -60°).
            footNear = deg(100f), footFar = deg(100f),
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bassin s'affaisse.
        FaultKind.SAGGING_HIPS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 44f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les coudes s'écartent sur le côté : le buste part avec eux.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) + 14f),
                neck = deg(deg(base.trunk) + 18f), head = deg(deg(base.trunk) + 22f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les pieds reculent à chaque répétition.
        FaultKind.FEET_UNSTABLE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(-70f, 0f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(-70f, 0f),
                ankleFar = base.ankle(Near.FAR) + Vec(-70f, 0f),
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
                hip = base.hip, trunk = base.trunk, neck = base.neck - deg(28f),
                head = base.head - deg(44f),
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
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.WRIST -> pose.wrist(Near.NEAR)
        Anchor.BENCH -> Vec(wrist.x, benchTop)
        Anchor.FLOOR -> Vec(wrist.x, L58_FLOOR)
        else -> null
    }

    override fun extraBounds(): List<Vec> = listOf(Vec(wrist.x, benchTop))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.bench(L58_FLOOR, 790f, 940f, equipmentColors, ops)
    }
}

// ─── couch_stretch : étirement des fléchisseurs de hanche ───────────────────

/**
 * Étirement du fléchisseur de hanche, genou au mur : un genou sur un support, l'autre pied devant,
 * le buste redressé. Le mouvement consiste à **avancer le bassin** vers le mur, la cuisse de la
 * jambe d'appui s'allonge.
 *
 * Le genou est le pivot : il reste sur le support, la hanche avance et s'éloigne du genou.
 */
object CouchStretch : ExerciseMotion {
    override val exerciseId = "couch_stretch"
    override val nameFr = "Étirement des fléchisseurs de hanche, genou au mur"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L58_FLOOR

    /** Genou sur le support. */
    private val knee = Vec(640f, L58_FLOOR - 62f)
    /** Pied de la jambe d'appui, derrière le genou. */
    private val ankleAppui = Vec(470f, L58_FLOOR - 35f)
    /** Pied de l'autre jambe, devant. */
    private val ankleAvant = Vec(880f, L58_FLOOR - 62f)
    /** Avance du bassin vers le mur. */
    private const val ADVANCE = 74f

    override val phases = listOf(
        Phase(0f, "Départ", "Un genou sur le support, l'autre pied devant, buste redressé."),
        Phase(0.5f, "Redressement", "Le buste se redresse, le bassin avance doucement."),
        Phase(0.75f, "Maintien", "La tension est tenue, on respire."),
        Phase(1f, "Retour", "On revient doucement à la position de départ."),
    )

    private fun solve(phase: Float, advance: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val a = if (advance.isNaN()) ADVANCE * t else advance
        // Le genou reste sur le support : la hanche s'éloigne vers l'avant.
        val hip = Vec(knee.x + a, knee.y - Bones.THIGH)
        val trunk = deg(-90f - 4f * (a / ADVANCE))
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y
        // Les bras restent le long du corps.
        val wrist = Vec(shoulder.x + 30f, shoulder.y + 286f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = deg(-88f), head = deg(-86f),
            // La jambe **d'appui** (genou sur le support) est la jambe proche : c'est elle que
            // le guide suit, et c'est elle qui doit rester au sol.
            ankleNear = ankleAppui, ankleFar = ankleAvant,
            // Le pied de la jambe d'appui est **replié** (orteils sous le talon, le tibia est à
            // plat sur le tapis) ; l'autre pied est à plat devant (mesuré : à 0°, la flexion
            // dorsale de la jambe d'appui sortait de sa plage, +78,7° pour une limite à +45°).
            footNear = deg(90f), footFar = deg(0f),
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bas du dos se creuse : le bassin part en arrière.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(-46f, 26f), trunk = deg(-84f), neck = deg(-82f), head = deg(-80f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le genou quitte le support.
        FaultKind.HEELS_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -54f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR) + Vec(0f, -40f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // L'avant-pied décolle : l'équilibre se fait sur la jambe tendue.
        FaultKind.FEET_UNSTABLE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, -40f),
                ankleFar = base.ankle(Near.FAR),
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
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 10f))
        Anchor.SHOULDER -> pose.shoulder
        Anchor.FOOT -> pose.ankle(Near.NEAR)
        Anchor.FLOOR -> Vec(knee.x, L58_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        // Le support du genou et le mur.
        val c = equipmentColors
        ops += DrawOp.FillPath(
            Smooth.polygon(
                listOf(
                    Vec(knee.x - 90f, L58_FLOOR - 62f), Vec(knee.x + 90f, L58_FLOOR - 62f),
                    Vec(knee.x + 90f, L58_FLOOR - 20f), Vec(knee.x - 90f, L58_FLOOR - 20f),
                )
            ),
            Fill.Solid(c.pad.first), 0.95f,
        )
        ops += DrawOp.StrokePath(
            Smooth.polygon(listOf(Vec(960f, L58_FLOOR - 560f), Vec(960f, L58_FLOOR - 6f))),
            c.ink, 3f, 0.35f,
        )
    }
}

// ─── shoulder_tap : touches d'épaules en appui ───────────────────────────────

/**
 * Touches d'épaules en appui : planche sur les mains, une main vient toucher l'épaule opposée
 * pendant que le poids passe sur l'autre main.
 *
 * La planche est celle de la montée de genoux (lot 11) : les mains sont plantées, les bras
 * tendus. Ici, **une main quitte le sol** : son poignet vient au niveau de l'épaule opposée, et
 * l'épaule d'appui se charge.
 */
object ShoulderTap : ExerciseMotion {
    override val exerciseId = "shoulder_tap"
    override val nameFr = "Touches d'épaules en appui"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.SHOULDER
    override val trackedFr = "genou"
    override val floorY = L58_FLOOR

    /** Mains plantées (la main qui touche quitte le sol pendant le mouvement). */
    private val wrist = Vec(800f, L58_FLOOR - 16f)
    private val arm = Bones.UPPER_ARM + Bones.FOREARM
    private const val PHI = 12f

    override val phases = listOf(
        Phase(0f, "Planche", "En appui sur les mains, le corps tendu."),
        Phase(0.5f, "Touche", "Le poids passe sur une main, l'autre touche l'épaule."),
        Phase(1f, "Retour", "La main repose, on change de côté."),
    )

    private fun solve(phase: Float, tap: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.5f) ease(p / 0.5f) else ease((1f - p) / 0.5f)
        val k = if (tap.isNaN()) t else tap
        val shoulder = wrist + Vec(-sin(deg(PHI)) * arm, -cos(deg(PHI)) * arm)
        val trunk = deg(-6f - 3f * k)
        val hip = shoulder - Vec.dir(trunk) * Bones.SHOULDER.y
        // La main qui touche vient au niveau de l'épaule opposée.
        // La main vient au niveau de l'épaule **opposée** : la distance épaule–main est celle
        // d'un coude fléchi à angle droit (mesuré : +153,9° de flexion de coude, hors de la
        // limite à +150°, quand la main n'était qu'à 106 u de l'épaule).
        val wristTap = shoulder + Vec(-180f, -40f)
        val wristPlant = wrist
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = deg(-2f), head = deg(2f),
            ankleNear = Vec(114f, L58_FLOOR - 63f), ankleFar = Vec(114f, L58_FLOOR - 63f),
            footNear = deg(100f), footFar = deg(100f),
            knee = { it.x },
            wristNear = lerp(wristPlant, wristTap, k), wristFar = wristPlant + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bassin pivote vers la main qui touche.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(-34f, -30f), trunk = deg(deg(base.trunk) - 9f),
                neck = deg(-2f), head = deg(2f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin s'affaisse quand le poids passe sur une main.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 40f), trunk = deg(deg(base.trunk) + 8f),
                neck = deg(-2f), head = deg(2f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // L'appui saute : la main d'appui quitte le sol.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(-2f), head = deg(2f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR) + Vec(0f, -26f),
                wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.WRIST -> pose.wrist(Near.NEAR)
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.FLOOR -> Vec(wrist.x, L58_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── front_squat : squat avant à la barre ───────────────────────────────────

/**
 * Squat avant à la barre : la barre est sur l'**avant des épaules**, les coudes vers l'avant, et le
 * corps descend entre les talons.
 *
 * La géométrie est celle du squat sur boîte du lot 5 (validée) : le bassin descend, le buste reste
 * quasi vertical, les talons restent au sol. La seule différence est la charge : les mains tiennent
 * la barre devant les épaules, bras presque tendus.
 */
object FrontSquat : ExerciseMotion {
    override val exerciseId = "front_squat"
    override val nameFr = "Squat avant à la barre"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "barre"
    override val floorY = L58_FLOOR

    private val ankle = Vec(540f, L58_FLOOR - Bones.ANKLE_HEIGHT)
    private val midfoot = ankle.x + 32f
    /** Profondeur : le bassin descend à 60 unités au-dessus des genoux. */
    private const val PELVIS_ABOVE_KNEE = 60f
    private const val SHIN_TILT_DEG = 40f

    private val bottomHip: Vec = run {
        val t = deg(SHIN_TILT_DEG)
        val knee = ankle + Vec(Bones.SHANK * sin(t), -Bones.SHANK * cos(t))
        Vec(knee.x - sqrt(Bones.THIGH * Bones.THIGH - PELVIS_ABOVE_KNEE * PELVIS_ABOVE_KNEE), knee.y - PELVIS_ABOVE_KNEE)
    }
    private val standHipX = midfoot - 30f

    override val phases = listOf(
        Phase(0f, "Debout", "Barre sur l'avant des épaules, pieds à plat."),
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
        // La barre est sur l'avant des épaules : les mains sont en avant et un peu plus bas. La
        // distance main–épaule doit dépasser 91 u, sinon le coudeforced s'hyperextend
        // (mesuré : +167,3° de flexion de coude pour une limite à +150°).
        val wrist = shoulder + axis.rot(deg(90f)) * 110f + Vec(0f, 36f)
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
        // Les genoux rentrent vers l'intérieur : le buste part avec eux.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) + 12f),
                neck = deg(deg(base.trunk) + 14f), head = deg(deg(base.trunk) + 16f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les talons décollent.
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
        // La barre glisse vers l'arrière des épaules.
        FaultKind.BAR_AWAY_FROM_LEGS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR) + Vec(-70f, -30f),
                wristFar = base.wrist(Near.FAR) + Vec(-70f, -30f),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> pose.wrist(Near.NEAR)
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.HEEL -> pose.ankle(Near.NEAR)
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 20f))
        Anchor.FLOOR -> Vec(ankle.x, L58_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        // La barre, sur l'avant des épaules.
        val wrist = solve(0f).wrist(Near.NEAR)
        Equipment2027.barSection(wrist + Vec(0f, 8f), equipmentColors, 0.95f, ops)
    }
}

// ─── step_up : montée sur marche basse ───────────────────────────────────────

/**
 * Montée sur marche basse : un pied entier sur la marche, on transfère le poids et on pousse pour
 * monter ; l'autre pied vient sur la marche, puis on redescend avec la jambe libre.
 *
 * La géométrie est celle du squat sur boîte du lot 5 : le corps monte **sur la marche** au lieu de
 * descendre, et la jambe libre reste au sol.
 */
object StepUp : ExerciseMotion {
    override val exerciseId = "step_up"
    override val nameFr = "Montée sur marche basse"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L58_FLOOR

    /** La marche : 17 cm de haut, à droite (« marche basse »). */
    private val boxTop = L58_FLOOR - 90f
    private val boxX0 = 700f
    private val boxX1 = 880f
    /** Pied de la jambe porteuse, sur la marche. */
    private val footUp = Vec(790f, boxTop)
    /**
     * Pied de la jambe libre, au sol **sous la hanche** : plus loin, le genou de la jambe libre
     * traînait à 8 cm du sol (mesuré : genou à y = 927 pour un sol à 930).
     */
    private val footDown = Vec(620f, L58_FLOOR - Bones.ANKLE_HEIGHT)

    override val phases = listOf(
        Phase(0f, "Départ", "Un pied sur la marche, l'autre au sol."),
        Phase(0.5f, "Montée", "Le poids passe sur le pied de la marche, on pousse."),
        Phase(0.75f, "En haut", "Le bassin est à hauteur de la marche."),
        Phase(1f, "Descente", "La jambe libre redescend doucement."),
    )

    private fun solve(phase: Float, rise: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val r = if (rise.isNaN()) t else rise
        // Le bassin **monte** : en haut, le corps est debout sur la marche (le bassin est une
        // longueur de jambe au-dessus du pied posé).
        val hip = Vec(lerp(620f, 790f, r), lerp(540f, boxTop - STRAIGHT_LEG, r))
        val trunk = deg(-90f + 4f * r)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y
        val wrist = Vec(shoulder.x + 30f, shoulder.y + 286f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = deg(-88f), head = deg(-86f),
            ankleNear = footUp, ankleFar = footDown + FAR,
            footNear = deg(0f), footFar = deg(0f),
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste se couche en avant pour monter plus vite.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-74f), neck = deg(-72f), head = deg(-70f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // On bondit depuis le sol pour monter sur la marche.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -50f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le genou s'écrase vers l'intérieur.
        FaultKind.PIKED_HIPS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(-40f, 0f),
                ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.x },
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
        Anchor.BENCH -> Vec((boxX0 + boxX1) / 2f, boxTop)
        Anchor.FLOOR -> Vec(footDown.x, L58_FLOOR)
        else -> null
    }

    override fun extraBounds(): List<Vec> = listOf(Vec((boxX0 + boxX1) / 2f, boxTop))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L58_FLOOR, 60f, 1000f, equipmentColors, ops)
        // La marche : un bloc simple, dessiné à la main.
        val c = equipmentColors
        ops += DrawOp.FillPath(
            Smooth.polygon(
                listOf(
                    Vec(boxX0, boxTop), Vec(boxX1, boxTop),
                    Vec(boxX1, L58_FLOOR - 6f), Vec(boxX0, L58_FLOOR - 6f),
                )
            ),
            Fill.Solid(c.pad.first), 0.95f,
        )
    }
}

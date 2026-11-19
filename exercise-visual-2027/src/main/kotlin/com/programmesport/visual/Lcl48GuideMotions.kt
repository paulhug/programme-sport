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
 * Mouvements L-CL-48 — lot 3 des guides animés : `wall_pushup`, `squat`, `side_plank`, `scap_pull`,
 * `walk`. Chaque mouvement est le modèle du même type (pompe au sol, squat, gainage, traction,
 * marche avec charge) repris à l'identique, mais avec la géométrie propre à l'exercice.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L48_FLOOR = 930f

// ─── wall_pushup ─────────────────────────────────────────────────────────────

/**
 * Pompes au mur : le corps est une plaque inclinée, les mains sur le mur, les pieds au sol et
 * **plantés** ; le buste se rapproche du mur en pliant les coudes vers l'arrière.
 */
object WallPushUp : ExerciseMotion {
    override val exerciseId = "wall_pushup"
    override val nameFr = "Pompes au mur"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "poitrine"
    override val floorY = L48_FLOOR
    override val farOffset = Vec(10f, -6f)

    /** Mur (à droite) et pieds (à gauche), distants d'un pas. */
    private const val WALL_X = 970f
    private const val FEET_X = 275f
    /** Inclinaison du corps, depuis l'horizontale : 55° en haut, 50,4° en bas. */
    private const val TOP_DEG = 50f
    private const val BOTTOM_DEG = 46f
    /** Longueur de la ligne pieds→mains : jambe (420) + tronc (286). */
    private const val BODY_LEN = 706f

    override val phases = listOf(
        Phase(0f, "Bras tendus", "Mains au mur à hauteur de poitrine, corps incliné d'un bloc."),
        Phase(0.35f, "Descente", "Les coudes plient vers l'arrière, le buste se rapproche du mur."),
        Phase(0.7f, "Bas", "Épaules au niveau des coudes, bassin dans l'axe du corps."),
        Phase(1f, "Repoussée", "Les bras repoussent le corps, le bassin ne casse pas la ligne."),
    )

    /** Corps incliné d'un bloc : l'angle de la plaque, la position des mains et la flexion du coude. */
    private fun solve(phase: Float, hipBreak: Float = 0f): Pose {
        val p = phase.coerceIn(0f, 1f)
        val e = ease(p)
        val theta = deg(lerp(TOP_DEG, BOTTOM_DEG, e))
        val u = Vec.dir(-theta) // du pied vers la main
        val shoulder = Vec(FEET_X, L48_FLOOR) + u * BODY_LEN
        val hip = shoulder - u * 286f
        val ankle = Vec(FEET_X, L48_FLOOR - Bones.ANKLE_HEIGHT)
        // Le bassin ne casse pas la ligne : un défaut l'abaisse (bassin creusé).
        val hipAt = if (hipBreak == 0f) hip else hip + Vec(0f, hipBreak)
        val trunk = kotlin.math.atan2((shoulder.y - hipAt.y).toDouble(), (shoulder.x - hipAt.x).toDouble()).toFloat()
        val wrist = Vec(WALL_X, shoulder.y + 10f)
        return solvePose(
            hip = hipAt, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(10f),
            // Le genou passe légèrement devant la plaque : c'est ce qui garde l'angle
            // tronc–cuisse dans la plage du gréement (la plaque reste quasi droite).
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = 0f, elbow = { -it.x },
            grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Bassin creusé : la plaque se casse.
        FaultKind.SAGGING_HIPS -> solve(phase, hipBreak = 42f)
        // Coudes qui s'ouvrent sur le côté : le buste ne reste plus plaqué au mur.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk + deg(16f), neck = base.trunk + deg(20f), head = base.trunk + deg(26f),
                ankle = base.ankle(Near.NEAR), footAngle = 0f, knee = { -it.x },
                wrist = base.wrist(Near.NEAR), handAngle = 0f, elbow = { -it.x },
                grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> Vec(WALL_X, pose.shoulder.y)
        Anchor.FLOOR -> Vec(FEET_X, L48_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L48_FLOOR, 120f, 960f, c, ops)
        ops += DrawOp.FillPath(
            Smooth.polygon(
                listOf(Vec(WALL_X, L48_FLOOR), Vec(WALL_X + 70f, L48_FLOOR), Vec(WALL_X + 70f, L48_FLOOR - 760f), Vec(WALL_X, L48_FLOOR - 760f)),
            ),
            com.programmesport.anatomy.Fill.Solid(c.frame.let { it }),
            0.16f,
        )
    }
}

// ─── squat ────────────────────────────────────────────────────────────────────

/** Squat au poids du corps : le même geste que le squat gobelet, sans charge tenue devant. */
object BodySquat : ExerciseMotion {
    override val exerciseId = "squat"
    override val nameFr = "Squat au poids du corps"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "genou"
    override val floorY = L48_FLOOR

    private val ankle = Vec(520f, L48_FLOOR - Bones.ANKLE_HEIGHT)
    private val midfoot = ankle.x + 32f

    override val phases = listOf(
        Phase(0f, "Debout", "Pieds à largeur confortable, appuis sur tout le pied."),
        Phase(0.35f, "Descente", "Les hanches reculent, les genoux plient dans l'axe des pieds."),
        Phase(0.7f, "Descente basse", "Le tronc s'incline, le genou passe sous la hanche."),
        Phase(1f, "Bas", "Le tronc reste contrôlé, les talons au sol, le genou à angle droit."),
    )

    private fun solve(phase: Float, trunkExtra: Float = 0f, heelUp: Float = 0f): Pose {
        val p = ease(phase.coerceIn(0f, 1f))
        // Genou avant ≈ 96° au bas (Mackey 2021) ; tibia quasi vertical, bassin sous le genou.
        val standY = L48_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 12f
        // Le tibia reste sous 45° de la verticale : au-delà, la cheville sort de sa plage.
        val bottomY = L48_FLOOR - Bones.ANKLE_HEIGHT - 258f
        // Les hanches reculent au-dessus des talons : c'est ce qui garde le tibia dans la plage
        // de la cheville (genou moins avancé que la cheville).
        val hip = Vec(lerp(midfoot - 14f, midfoot - 110f, p), lerp(standY, bottomY, p))
        val trunk = deg(lerp(-86f, -58f, p) + trunkExtra)
        val flat = ankle
        val a = if (heelUp > 0f) {
            val ang = deg(heelUp)
            val toe = flat + Vec(100f, Bones.ANKLE_HEIGHT - 6f)
            toe - Vec(100f, Bones.ANKLE_HEIGHT - 6f).rot(ang)
        } else flat
        // Bras vers l'avant pour l'équilibre (le catalogue le propose).
        val wrist = hip + Vec.dir(trunk) * 40f + Vec.dir(trunk).rot(deg(90f)) * 120f + Vec(0f, 30f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(lerp(0f, -6f, p)), head = trunk + deg(lerp(2f, -8f, p)),
            ankle = a, footAngle = if (heelUp > 0f) deg(heelUp) else 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { -it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Buste qui plonge : la flexion de hanche prend le dessus.
        FaultKind.TORSO_COLLAPSE -> solve(phase, trunkExtra = 26f)
        // Talons qui décollent.
        FaultKind.HEELS_UP -> solve(phase, heelUp = 26f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(midfoot, L48_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(L48_FLOOR, 160f, 860f, c, ops)
}

// ─── side_plank ───────────────────────────────────────────────────────────────

/** Gainage latéral : appui sur l'avant-bras, bassin levé, corps aligné. */
object SidePlank : ExerciseMotion {
    override val exerciseId = "side_plank"
    override val nameFr = "Gainage latéral"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L48_FLOOR
    override val farOffset = Vec(10f, -6f)

    /** Avant-bras au sol (à gauche), pieds à droite, corps incliné. */
    private const val ELBOW_X = 360f
    private const val FOOT_X = 790f
    private const val TOP_DEG = 12f

    /**
     * Pieds (orteils) : la cheville est à 62 du sol et le pied est **replié vers le bas** (60°).
     * Un pied à plat avec un tibia horizontal donnait une flexion dorsale de cheville de -90°,
     * hors de la plage du gréement ; à 90° (pied perfectly vertical), le 3D ne sait plus poser
     * les orteils (le tibia n'a plus de composante horizontale).
     */
    private const val FOOT_DEG = 60f

    override val phases = listOf(
        Phase(0f, "Installation", "Coude sous l'épaule, avant-bras au sol, corps au repos."),
        Phase(0.5f, "Bassin levé", "Poussée sur l'avant-bras, le bassin se décolle du sol."),
        Phase(1f, "Maintien", "Épaules, bassin et genoux alignés, thorax de côté."),
    )

    private fun solve(phase: Float, sag: Float = 0f): Pose {
        val p = ease(phase.coerceIn(0f, 1f))
        // Le corps se soulève : l'épaule monte de l'appui latéral (au sol) jusqu'à l'appui sur
        // l'avant-bras. Les pieds ne bougent pas.
        val shoulder = Vec(ELBOW_X + 20f, lerp(L48_FLOOR - 95f, L48_FLOOR - 189f, p))
        val trunk = deg(180f + TOP_DEG)
        // Le bassin est PLUS BAS que l'épaule : la plaque descend de l'épaule vers les pieds.
        // `deg(TOP_DEG)` : les angles du gréement sont en **radians** — `Vec.dir(12f)` prenait
        // 12 radians (688°) et mettait le bassin 200 u trop haut, hors de portée des jambes.
        val hip = shoulder + Vec.dir(deg(TOP_DEG)) * 286f
        // Pieds : les chevilles sont à 62 du sol et **à portée de la jambe tendue** (420 u).
        // À 1092, la jambe demandait 437 u : elle ne pouvait pas atteindre le sol.
        val ankle = Vec(1074f, L48_FLOOR - 62f)
        val hipAt = if (sag == 0f) hip else hip + Vec(0f, sag)
        // Avant-bras d'appui : le **coude** est au sol, aussi près de l'épaule que le bras le
        // permet (bras tendu), et la main est 125 u devant lui, l'avant-bras à plat au sol.
        // (La main posée à 485 faisait descendre le coude 80 u sous le sol.)
        val floorY = L48_FLOOR - 16f
        // L'épaule **du gréement** (le relais la déduit de la hanche et du tronc, pas de la
        // position locale) : c'est elle qui doit porter le coude.
        val shoulderRig = hipAt + Vec.dir(trunk) * Bones.SHOULDER.y
        val drop = floorY - shoulderRig.y
        val dx = sqrt((Bones.UPPER_ARM * Bones.UPPER_ARM - drop * drop).coerceAtLeast(0f))
        val wristNear = Vec(shoulderRig.x + dx + Bones.FOREARM, floorY)
        // Bras libre : le long du corps, la main posée sur la hanche (gainage de côté).
        val wristFar = hipAt + Vec.dir(180f + TOP_DEG) * 34f
        return solveSplitPose(
            hip = hipAt, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankleNear = ankle, ankleFar = ankle + farOffset,
            footNear = deg(FOOT_DEG), footFar = deg(FOOT_DEG),
            // Le genou reste sous la ligne hanche–cheville : il descend à l'installation.
            knee = { it.y },
            wristNear = wristNear, wristFar = wristFar,
            handNear = 0f, handFar = 0f,
            // Le coude d'appui est le plus bas possible : il repose au sol.
            elbow = { it.y },
            grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset,
            // De profil, le ventral regarde le sol (c'est la face qui porte) : sans cela, le bras
            // d'appui passeait **derrière** le tronc (59° pour une limite à 50°).
            facing = -1,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Bassin qui tombe vers le sol.
        FaultKind.SAGGING_HIPS -> solve(phase, sag = 46f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(ELBOW_X, L48_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L48_FLOOR, 200f, 900f, c, ops)
        Equipment2027.mat(L48_FLOOR, 220f, 880f, c, ops)
    }
}

// ─── scap_pull ────────────────────────────────────────────────────────────────

/**
 * Traction scapulaire : suspension à la barre, bras tendus ; les épaules descendent et remontent
 * de quelques centimètres, sans plier les coudes.
 */
object ScapPull : ExerciseMotion {
    override val exerciseId = "scap_pull"
    override val nameFr = "Traction scapulaire"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "épaule"
    override val floorY = L48_FLOOR
    override val farOffset = Vec(9f, -5f)
    override val sideBySideDx = -420f

    internal val bar = Vec(520f, -200f)
    override val levelGuide = bar.y to "hauteur de la barre"

    override val phases = listOf(
        Phase(0f, "Suspension active", "Bras tendus, épaules engagées, corps immobile."),
        Phase(0.5f, "Épaules abaissées", "Les épaules s'éloignent des oreilles, le corps monte de quelques centimètres."),
        Phase(1f, "Retour", "Les épaules remontent sous contrôle, sans chute."),
    )

    private val hangReach by lazy {
        val lateral = 8f
        val arm = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
        sqrt((arm * arm - lateral * lateral).coerceAtLeast(1f))
    }

    private fun solve(phase: Float, shrug: Float = 0f): Pose {
        val p = ease(phase.coerceIn(0f, 1f))
        val wrist = bar + Vec(0f, 18f)
        // Abaissement des épaules : le corps remonte, la distance main→épaule ne change pas.
        val drop = lerp(0f, 34f, p)
        // Les bras restent tendus : l'épaule ne bouge pas, c'est le corps qui remonte vers la barre.
        // Bras « presque » tendus : 6 unités de jeu pour que le 3D atteigne la barre exactement
        // (la prise est décalée en profondeur, le bras tire un peu de longueur).
        val shoulder = Vec(bar.x - 26f, wrist.y + hangReach - 6f + shrug)
        val trunk = deg(-90f)
        val hip = hipForShoulder(shoulder, trunk) + Vec(0f, -drop)
        val thigh = trunk + deg(174f)
        val kneePt = hip + Vec.dir(thigh) * Bones.THIGH
        var bend = 12f
        var ankle = kneePt + Vec.dir(thigh + deg(bend)) * Bones.SHANK
        while (ankle.y > L48_FLOOR - 120f && bend < 140f) {
            bend += 2f
            ankle = kneePt + Vec.dir(thigh + deg(bend)) * Bones.SHANK
        }
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankle = ankle, footAngle = deg(40f), knee = { it.x },
            wrist = wrist, handAngle = deg(-90f), elbow = { it.x },
            farOffset = farOffset,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Épaules passives, remontées sous la barre.
        FaultKind.HEAD_DROPPED -> solve(phase, shrug = 40f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> bar
        Anchor.FLOOR -> Vec(pose.hip.x, L48_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L48_FLOOR, 80f, 920f, c, ops)
        Equipment2027.pullUpBar(bar, c, ops)
    }

    override fun equipmentTop(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) =
        Equipment2027.pullUpBarEnd(bar, c, alpha, ops)
}

// ─── walk ─────────────────────────────────────────────────────────────────────

/**
 * Marche facile : le même cycle d'appuis que la marche avec charge (`farmer`), sans charge aux
 * mains ; le bassin avance de deux pas par cycle.
 */
object Walk : ExerciseMotion {
    override val exerciseId = "walk"
    override val nameFr = "Marche facile"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "genou"
    override val floorY = L48_FLOOR
    override val farOffset = Vec(9f, -5f)

    private const val STRIDE = 46f
    private const val BASE_X = 420f

    override val phases = listOf(
        Phase(0f, "Appui gauche", "Un pied devant, l'autre derrière : le bassin commence son cycle."),
        Phase(0.5f, "Appui droit", "Le pied proche avance, le bassin progresse."),
        Phase(1f, "Appui gauche", "Le cycle se referme, le corps a avancé d'un pas."),
    )

    private fun solve(phase: Float): Pose {
        val p = phase.coerceIn(0f, 1f)
        val e = ease(p)
        val hipX = BASE_X + 2f * STRIDE * e
        val swing = sin((p * 2f * PI).toFloat())
        val standY = L48_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 26f
        val hip = Vec(hipX, standY - 8f * abs(swing))
        val trunk = deg(-90f + 3f * swing)
        // Le pied proche avance pendant que le pied lointain recule (alternance).
        val nearAnkle = Vec(hipX + 52f * swing, L48_FLOOR - Bones.ANKLE_HEIGHT - 26f * maxOf(0f, swing))
        val farAnkle = Vec(hipX - 52f * swing, L48_FLOOR - Bones.ANKLE_HEIGHT - 26f * maxOf(0f, -swing))
        // Bras libres qui accompagnent le pas : presque tendus le long du corps.
        val shoulder = hip + Vec.dir(trunk) * 262f
        val wrist = shoulder + Vec(18f, 296f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(3f), head = trunk + deg(6f),
            ankleNear = nearAnkle, ankleFar = farAnkle + FAR,
            footNear = 0f, footFar = 0f,
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Buste qui part en avant : la marche se transforme en traînage.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            base.copy(trunk = base.trunk + deg(20f))
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, L48_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(L48_FLOOR, 80f, 980f, c, ops)
}

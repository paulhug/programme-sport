package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.Point
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.acos
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-55 (lot 10) : `hollow_hold`, `hollow_rock`, `reverse_crunch`, `single_bridge`,
 * `scap_pushup`.
 *
 * Tous sont des gestes **au sol**, lisibles de profil : le catalogue décrit exactement le mouvement
 * dessiné (dos au sol, genoux fléchis, appui sur les mains et les genoux).
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L55_FLOOR = 930f

// ─── hollow_hold : maintien en creux sur le dos ─────────────────────────────────

/**
 * Maintien en creux : allongé sur le dos, tronc à 180°, tête à gauche, pieds à droite du bassin,
 * ventral vers le plafond. Les bras et les jambes s'éloignent du sol en gardant le bas du dos posé :
 * le mouvement est un **enroulement du tronc**, pas une élévation des épaules.
 */
object HollowHold : ExerciseMotion {
    override val exerciseId = "hollow_hold"
    override val nameFr = "Maintien en creux sur le dos"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "épaules"
    override val floorY = L55_FLOOR

    private val hip = Vec(560f, L55_FLOOR - 46f)
    /** Genoux repliés au départ, au-dessus des hanches. */
    private val kneeRest = Vec(750f, L55_FLOOR - 250f)
    /**
     * Pieds au départ : posés au sol, les orteils juste au-dessus du tapis (cheville à 100 u du
     * sol, pied à 110° — les orteils ne doivent pas traverser le tapis).
     */
    private val ankleRest = Vec(890f, L55_FLOOR - 100f)
    /**
     * Bras le long du corps, mains à plat sur le tapis **à côté des fesses** : le poignet est à
     * 630 u, soit 292 u de l'épaule (338 u) — le bras est tendu le long du tronc, pas replié.
     */
    private val wristRest = Vec(590f, L55_FLOOR - 30f)

    /** Écart des membres au sommet du maintien (unités de phase). */
    private const val EXTEND = 46f

    override val phases = listOf(
        Phase(0f, "Départ", "Sur le dos, genoux repliés, bras le long du corps."),
        Phase(0.45f, "Éloignement", "Les bras et les jambes s'écartent du sol."),
        Phase(0.75f, "Maintien", "La forme de creux tient, le bas du dos reste au sol."),
        Phase(1f, "Retour", "Les membres se rapprochent du sol."),
    )

    private fun solve(phase: Float, extend: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else 1f - ease((p - 0.75f) / 0.25f)
        val e = if (extend.isNaN()) EXTEND * t else extend
        // Tronc : allongé sur le dos, tête à gauche. Le bas du dos reste au sol : l'axe ne bouge pas,
        // ce sont les membres qui s'écartent.
        val trunk = deg(180f)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Les bras s'écartent du corps : le poignet glisse vers l'extérieur et vers le sol.
        val wrist = wristRest + Vec(-e * 0.5f, -e * 0.35f)
        // Les jambes se tendent et se décollent : la cheville part vers l'arrière et vers le haut.
        // Le pied reste en plantarflexion (orteils vers l'extérieur) : au-delà de 150° d'écart au
        // tibia, la flexion dorsale de cheville sortait de sa plage (mesuré +45,7° pour une limite
        // à +45° ; le balayage donne 150° → max +39,9°).
        val ankle = ankleRest + Vec(e * 1.6f, -e * 0.7f)
        val knee = kneeRest + Vec(e * 0.6f, -e * 0.3f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Pied en plantarflexion, orteils vers le tapis : la jambe s'allongeant, le tibia
            // devient horizontal et l'angle de 150° faisait sortir la flexion dorsale de sa plage
            // (mesuré +46,4° pour une limite à +45°). À 110° la cheville relevée, la flexion
            // dorsale reste entre -8° et +32° sur tout le cycle.
            footNear = deg(110f), footFar = deg(110f),
            // Genou : il reste fléchi (le mouvement est au tronc, pas à la hanche).
            knee = { -it.y },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bas du dos se décolle : la crevasse lombaire prend le relais.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip - Vec(0f, 46f), trunk = deg(180f), neck = deg(186f), head = deg(192f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La tête se décolle : la nuque prend le relais.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(180f), neck = deg(200f), head = deg(214f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.CHEST -> pose.trunkPoint(Point(46f, 228f))
        Anchor.FLOOR -> Vec(hip.x, L55_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── hollow_rock : balancement en creux ───────────────────────────────────────

/**
 * Balancement en creux : même position que le maintien en creux, mais tout le corps bascule d'un
 * bloc (le bassin avance puis revient). Le bas du dos reste au sol pendant tout le balancement.
 */
object HollowRock : ExerciseMotion {
    override val exerciseId = "hollow_rock"
    override val nameFr = "Balancement en creux"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L55_FLOOR

    private val hip = Vec(560f, L55_FLOOR - 46f)
    private val kneeRest = Vec(750f, L55_FLOOR - 250f)
    private val ankleRest = Vec(890f, L55_FLOOR - 62f)
    /** Bras le long du corps, mains à plat sur le tapis à côté des fesses. */
    private val wristRest = Vec(590f, L55_FLOOR - 30f)

    /** Amplitude du balancement : le bassin avance puis revient. */
    private const val ROCK = 52f

    override val phases = listOf(
        Phase(0f, "Creux", "La forme de creux tient, le bas du dos au sol."),
        Phase(0.45f, "Balancement", "Tout le corps bascule d'un bloc."),
        Phase(0.75f, "Retour", "Le corps revient au centre du balancement."),
        Phase(1f, "Repos", "La forme tient encore, la respiration continue."),
    )

    private fun solve(phase: Float, rock: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Un aller-retour : le bassin avance puis revient.
        val t = if (p <= 0.45f) ease(p / 0.45f) else if (p <= 0.75f) 1f - ease((p - 0.45f) / 0.3f) else ease((p - 0.75f) / 0.25f)
        val r = if (rock.isNaN()) ROCK * t else rock
        val trunk = deg(180f)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Le corps bascule : le bassin avance, les épaules avancent avec lui (elles restent basses).
        val body = Vec(r, 0f)
        val wrist = wristRest + Vec(-34f, -16f) + body
        val ankle = ankleRest + Vec(56f, -26f) + body
        val knee = kneeRest + Vec(28f, -14f) + body
        return solveSplitPose(
            hip = hip + body, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Pied en plantarflexion : à 180° la flexion dorsale sortait de sa plage (+69,8° pour
            // une limite à +45°) ; le balayage donne 130° → +20,7°.
            footNear = deg(130f), footFar = deg(130f),
            knee = { -it.y },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le tronc s'arrache du sol : la crevasse lombaire prend le relais.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip - Vec(0f, 46f), trunk = deg(180f), neck = deg(186f), head = deg(192f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Coup de jambes : les jambes partent seules, le buste ne suit pas.
        FaultKind.FEET_UNSTABLE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(-120f, 0f), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin s'affaisse : le bas du dos quitte le sol.
        FaultKind.SAGGING_HIPS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 40f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.CHEST -> pose.trunkPoint(Point(46f, 228f))
        Anchor.FLOOR -> Vec(hip.x, L55_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── reverse_crunch : roulement du bassin sur le dos ──────────────────────────

/**
 * Roulement du bassin : allongé sur le dos, genoux fléchis **au-dessus** des hanches, bras au sol.
 * C'est le bassin qui roule vers le thorax ; les épaules ne décollent pas et les jambes ne sont
 * pas lancées.
 */
object ReverseCrunch : ExerciseMotion {
    override val exerciseId = "reverse_crunch"
    override val nameFr = "Roulement du bassin sur le dos"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L55_FLOOR

    private val hip = Vec(600f, L55_FLOOR - 46f)
    /** Genoux fléchis au-dessus des hanches (départ et sommet). */
    private val kneeRest = Vec(790f, L55_FLOOR - 250f)
    /** Pieds au-dessus des hanches, en flexion complète. */
    private val ankleRest = Vec(900f, L55_FLOOR - 90f)
    /** Bras au sol, le long du corps. */
    private val wristRest = Vec(520f, L55_FLOOR - 30f)

    /** Hauteur du roulement : le sacrum décolle de quelques centimètres. */
    private const val ROLL = 44f

    override val phases = listOf(
        Phase(0f, "Posé", "Sur le dos, genoux fléchis au-dessus des hanches, bras au sol."),
        Phase(0.45f, "Roulement", "Le bassin roule vers le thorax, le sacrum décolle à peine."),
        Phase(0.75f, "Haut", "Le roulement est tenu, les jambes ne sont pas lancées."),
        Phase(1f, "Déroulement", "Le bassin se repose lentement."),
    )

    private fun solve(phase: Float, roll: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else 1f - ease((p - 0.75f) / 0.25f)
        val r = if (roll.isNaN()) ROLL * t else roll
        val trunk = deg(180f)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // Le bassin roule : il monte et se rapproche des genoux, le tronc s'enroule sur lui.
        val pelvis = hip + Vec(0f, -r)
        val knee = kneeRest + Vec(-r * 0.35f, -r * 0.5f)
        val ankle = ankleRest + Vec(-r * 0.5f, -r * 0.45f)
        // Les mains restent au sol, **près des fesses** : les pushing les bras plus loin vers
        // les pieds faisait passer le bras derrière le tronc (mesuré +50,9° pour une limite à +50°).
        val wrist = wristRest + Vec(58f, 0f)
        return solveSplitPose(
            hip = pelvis, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Pied en plantarflexion : à 180° la flexion dorsale sortait de sa plage (+46,8° pour une
            // limite à +45°) ; le balayage donne 160° → +27,3°.
            footNear = deg(160f), footFar = deg(160f),
            // Genou : il reste fléchi, il ne part pas vers l'avant.
            knee = { -it.y },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les jambes sont lancées : les fléchisseurs de hanche prennent le relais.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, -110f), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le tronc s'arrache du sol : la crevasse lombaire prend le relais.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip - Vec(0f, 46f), trunk = deg(180f), neck = deg(186f), head = deg(192f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // On tire sur la tête : le cou prend le relais.
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(200f), head = deg(214f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.CHEST -> pose.trunkPoint(Point(46f, 228f))
        Anchor.FLOOR -> Vec(hip.x, L55_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── single_bridge : pont fessier sur une jambe ───────────────────────────────

/**
 * Pont fessier sur une jambe : allongé sur le dos, **un** pied à plat près des fesses, l'autre
 * genou fléchi. Le bassin monte droit (cuisse porteuse et tronc alignés) ; la jambe libre reste
 * fléchie.
 */
object SingleBridge : ExerciseMotion {
    override val exerciseId = "single_bridge"
    override val nameFr = "Pont fessier sur une jambe"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L55_FLOOR

    /**
     * Géométrie reprise du pont fessier du lot 8 (`Bridge`), qui est validé : le bassin part du sol
     * et monte, le tronc pivote de 180° (à plat) vers 180° − 34°, les épaules **restent au sol**.
     * Le signe + 34° faisait descendre l'épaule sous le sol (mesuré : y = 976 pour un sol à 930).
     */
    private val hip = Vec(620f, L55_FLOOR - 26f)
    /** Hauteur de la cheville porteuse : le pied est à plat, le talon près des fesses. */
    private val footPlantY = L55_FLOOR - Bones.ANKLE_HEIGHT
    /** Cheville de la jambe libre : elle reste en l'air, le genou fléchi vers le ventre. */
    private val freeAnkle = Vec(505f, L55_FLOOR - 300f)
    /** Hauteur atteinte par le bassin au sommet : 120 u ≈ 23 cm. */
    private const val RISE = 120f

    /**
     * Poignet le long du corps, au sol : les mains restent posées à plat pendant que le bassin
     * monte (elles ne suivent pas la rotation du tronc).
     */
    private fun wristAlongFor(trunkAngle: Float, hipAt: Vec): Vec {
        val axis = Vec.dir(trunkAngle)
        val shoulder = hipAt + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        return Vec(shoulder.x + 234f, L55_FLOOR - 34f)
    }

    override val phases = listOf(
        Phase(0f, "Posé", "Sur le dos, un pied à plat, l'autre jambe fléchie."),
        Phase(0.45f, "Montée", "Le bassin monte, poussé dans le pied."),
        Phase(0.75f, "Haut", "Cuisse porteuse et tronc alignés, l'autre genou reste fléchi."),
        Phase(1f, "Descente", "Le bassin redescend doucement."),
    )

    private fun solve(phase: Float, rise: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val amount = if (rise.isNaN()) RISE * t else rise
        // Le bassin monte : les épaules restent au sol, le tronc pivote vers le haut.
        val hipAt = Vec(hip.x, hip.y - amount)
        // Le tronc s'incline de 180° (à plat) à 160° : les épaules restent au sol.
        val trunk = deg(180f - 20f * (amount / RISE))
        val wristAlong = wristAlongFor(trunk, hipAt)
        // Le talon reste près des fesses pendant que la cuisse se redresse : le genou part en
        // l'air (départ allongé) et arrive dans le prolongement du tronc au sommet — c'est
        // l'alignement « cuisse porteuse et tronc » du catalogue. La cheville se pose à plat,
        // à 170 u du bassin au départ (le talon à une largeur de main des fesses : plus près,
        // le genou serait en hyperextension), 140 u au sommet.
        val k = amount / RISE
        val ankle = Vec(lerp(790f, 760f, k), footPlantY)
        // La jambe libre reste fléchie en l'air : son genou est ramené vers le ventre en montant.
        val free = freeAnkle + Vec(0f, -amount * 0.45f)
        return solveSplitPose(
            hip = hipAt, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = ankle, ankleFar = free,
            footNear = deg(180f), footFar = deg(180f),
            // Genou vers le plafond : la cuisse porteuse suit la montée, la jambe libre se replie.
            knee = { -it.y },
            wristNear = wristAlong, wristFar = wristAlong + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bas du dos cambre au sommet : la charge passe sur les lombaires.
        FaultKind.ROUNDED_BACK -> solve(phase, RISE).let { base ->
            solveSplitPose(
                hip = base.hip - Vec(0f, 40f), trunk = deg(180f + 30f),
                neck = deg(200f), head = deg(215f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin tourne : le dos travaille en torsion.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 44f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La jambe libre se tend : elle prend une part de la charge et fait basculer le bassin.
        // Le point suivi (le bassin) monte franchement : c'est ce que la faute doit montrer.
        FaultKind.PIKED_HIPS -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -80f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR) + Vec(0f, -90f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.CHEST -> pose.trunkPoint(Point(46f, 228f))
        Anchor.FLOOR -> Vec(hip.x, L55_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── scap_pushup : pompes d'omoplates sur les genoux ──────────────────────────

/**
 * Pompes d'omoplates : appui sur les mains **sous les épaules**, **genoux au sol**, bras
 * **tendus**. Le catalogue demande « de laisser le thorax descendre très légèrement entre les
 * épaules **sans plier les bras** » puis de « repousser le sol pour écarter les omoplates ».
 *
 * Géométrie : les mains sont **plantées**, l'épaule se déplace **sur le cercle du bras tendu**
 * (bras = 300 u, donc coude droit) ; le corps **pivote autour des mains** : l'épaule descend et
 * recule, le bassin suit, les genoux et les tibias **glissent sur le tapis**. Les coudes ne
 * plient donc jamais, et les quatre appuis restent au sol.
 *
 * C'est la seule construction possible ici : mains plantées + thorax qui descend = bras qui
 * raccourcit = coude qui plie. En faisant pivoter le corps, l'épaule descend **le long du bras**.
 */
object ScapPushup : ExerciseMotion {
    override val exerciseId = "scap_pushup"
    override val nameFr = "Pompes d'omoplates sur les genoux"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "poitrine"
    override val floorY = L55_FLOOR

    /** Mains plantées, légèrement devant les épaules. */
    private val wrist = Vec(700f, L55_FLOOR - 16f)
    /** Longueur du bras tendu (humérus + avant-bras). */
    private val ARM = Bones.UPPER_ARM + Bones.FOREARM
    /** Descente de l'épaule entre le départ et le bas du mouvement : 22 u ≈ 4 cm. */
    private const val DROP = 22f
    /** Tronc : la hanche est plus basse et en retrait de l'épaule (position à genoux). */
    private const val TRUNK = -8f
    /** Hauteur du genou au-dessus du tapis : le genou est au sol. */
    private const val KNEE_Y = L55_FLOOR - 40f
    /** Talon : le tibia traîne sur le tapis, l'orteil est replié. */
    private const val ANKLE_Y = L55_FLOOR - 35f
    /** Longueur du tibia posé : 180 u (le tibia fait 184 u). */
    private const val SHANK_ON_FLOOR = 180f

    override val phases = listOf(
        Phase(0f, "Départ", "Mains sous les épaules, genoux au sol, bras tendus."),
        Phase(0.45f, "Descente", "Le thorax descend à peine entre les épaules."),
        Phase(0.75f, "Poussée", "Le sol est repoussé, les omoplates s'écartent."),
        Phase(1f, "Retour", "Le thorax remonte, les bras restent tendus."),
    )

    /**
     * Cheville cible : le genou est **au sol**, le tibia traîne derrière. Le genou se place en
     * avant de la hanche, la cuisse presque verticale (longueur constante).
     */
    private fun ankleFor(hip: Vec): Vec {
        val drop = KNEE_Y - hip.y
        val horiz = sqrt(max(Bones.THIGH * Bones.THIGH - drop * drop, 0f))
        return Vec(hip.x + horiz - SHANK_ON_FLOOR, ANKLE_Y)
    }

    /**
     * @param drop descente imposée de l'épaule (NaN = celle du cycle).
     * @param span longueur du bras : sous 300, le coude plie (faute « on fait une pompe »).
     * @param trunk inclinaison du tronc (une hips plus basse = « bassins affaissés »).
     */
    private fun solve(phase: Float, drop: Float = Float.NaN, span: Float = ARM, trunk: Float = TRUNK): Pose {
        val p = phase.coerceIn(0f, 1f)
        val env = if (p <= 0.75f) ease(p / 0.75f) else 1f - ease((p - 0.75f) / 0.25f)
        val d = if (drop.isNaN()) DROP * env else drop
        // L'épaule descend **sur le cercle du bras** : la portée verticale rétrécit, l'écart
        // horizontal grandit, la longueur du bras ne change pas (coude droit).
        val vert = (span - d).coerceAtLeast(span * 0.45f)
        val horiz = sqrt(max(span * span - vert * vert, 0f))
        val shoulder = wrist + Vec(-horiz, -vert)
        val hip = shoulder - Vec.dir(deg(trunk)) * Bones.SHOULDER.y
        val ankle = ankleFor(hip)
        return solveSplitPose(
            hip = hip, trunk = deg(trunk), neck = deg(2f), head = deg(6f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            footNear = deg(135f), footFar = deg(135f),
            // Genou : il reste au sol, en avant de la hanche (pôle vers l'avant).
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // On fait une pompe : le bras raccourcit (coude qui plie) et le corps descend en bloc.
        FaultKind.ROUNDED_BACK -> solve(phase, drop = 62f, span = ARM - 52f)
        // Le bassin s'affaisse : le tronc s'incline, la hanche descend entre les mains et les genoux.
        FaultKind.SAGGING_HIPS -> solve(phase, trunk = -19f)
        // Le menton part : la nuque prend le relais de la tête.
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(-26f), head = deg(-44f),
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
        Anchor.FLOOR -> Vec(wrist.x, L55_FLOOR)
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.WRIST -> pose.wrist(Near.NEAR)
        Anchor.SCAPULA -> pose.trunkPoint(Point(20f, 246f))
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L55_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

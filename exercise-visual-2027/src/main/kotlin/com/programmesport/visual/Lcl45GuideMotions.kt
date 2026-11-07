package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Motions L-CL-45 — traîneau poussé / tiré (candidats).
 *
 * Fondation : `poses2027/sled_push.json`, `poses2027/sled_pull.json` + pédagogie expérience.
 * Variantes distinctes : push = montants ; pull = corde hand-over-hand (pas tirage vertical,
 * pas marche arrière lestée fusionnée).
 *
 * Enregistrement : [ExerciseMotions.CANDIDATES] seulement. SYNTHESIS_UNREVIEWED.
 */
private const val FLOOR = 930f

// ─── sled_push ───────────────────────────────────────────────────────────────

/**
 * Poussée de traîneau : mains sur les montants, tronc incliné d'un bloc, pas alternés,
 * traîneau qui avance **avec** le corps. Charge = prescription (jamais inventée ici).
 */
object SledPush : ExerciseMotion {
    override val exerciseId = "sled_push"
    override val nameFr = "Poussée de traîneau"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "montant"
    override val floorY = FLOOR

    /** Longueur d'un pas (cheville) — courts et rapides (pédagogie). */
    private const val STRIDE = 58f
    private const val BASE_X = 420f
    /** Inclinaison du tronc depuis la verticale (poses2027 ≈ 48°). */
    private const val LEAN_DEG = 48f
    /** Portée bras quasi tendus le long de l'inclinaison (épaule → poignet). */
    private val ARM_REACH = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK - 8f

    override val phases = listOf(
        Phase(0f, "Appui gauche", "Mains aux montants, tronc incliné, pied gauche (loin) devant ; le traîneau est déjà engagé."),
        Phase(0.5f, "Appui droit", "Pied droit (proche) pousse ; le traîneau avance avec le corps."),
        Phase(0.75f, "Transfert", "Le poids passe sur le pied qui vient de pousser."),
        Phase(1f, "Appui gauche", "Cycle : même appui qu'au départ, le corps et le traîneau ont avancé."),
    )

    /** Nez du châssis (avant) — dérivé des poignées (= poignets), avance avec la phase. */
    internal fun noseX(phase: Float): Float {
        val handle = handleOf(phase)
        // pushHandle : handle.x = noseX - CHASSIS_LEN + 18  →  noseX = handle.x + CHASSIS_LEN - 18
        return handle.x + SledKit2027.CHASSIS_LEN - 18f
    }

    /**
     * Poignée à hauteur [SledKit2027.HANDLE_H], bras quasi tendus depuis l'épaule vers l'avant
     * (pas le long du tronc — sinon overhead, rejet L-CL-44).
     */
    internal fun handleOf(phase: Float): Vec {
        val p = ((phase % 1f) + 1f) % 1f
        val trunk = deg(-90f + LEAN_DEG)
        val standY = FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 14f
        val hipX = BASE_X + 2f * STRIDE * p
        val bounce = abs(sin((p * 2f * Math.PI).toFloat()))
        val hip = Vec(hipX, standY + 5f * bounce)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val handleY = FLOOR - SledKit2027.HANDLE_H
        val dy = handleY - shoulder.y
        val dx = sqrt((ARM_REACH * ARM_REACH - dy * dy).coerceAtLeast(40f * 40f))
        return Vec(shoulder.x + dx, handleY)
    }

    /**
     * Cycle de marche penchée 0→1. Poignets ancrés aux montants (pas au-dessus de la tête).
     */
    private fun solve(phase: Float, leanExtra: Float = 0f, roundExtra: Float = 0f): Pose {
        val p = ((phase % 1f) + 1f) % 1f
        val lean = LEAN_DEG + leanExtra
        val trunk = deg(-90f + lean + roundExtra * 0.4f)
        val standY = FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 14f
        val hipX = BASE_X + 2f * STRIDE * p
        val bounce = abs(sin((p * 2f * Math.PI).toFloat()))
        val hip = Vec(hipX, standY + 5f * bounce)

        val lead = if (p <= 0.5f) (p * 4f - 1f) else (3f - p * 4f)
        val nearX = hipX + 6f + STRIDE * 0.55f * lead
        val farX = hipX + 6f - STRIDE * 0.55f * lead
        fun trailingAnkle(ankleX: Float, rise: Float): Pair<Vec, Float> {
            if (rise < 1f) return ankleOnFlat(ankleX, FLOOR) to 0f
            val a = deg(rise)
            val ballOnFloor = Vec(ankleX + 36f, FLOOR)
            return ankleFromBall(ballOnFloor, a) to a
        }
        val nearRear = lead < -0.15f
        val farRear = lead > 0.15f
        val (nearAnkle, nearFoot) = if (nearRear) trailingAnkle(nearX, 16f * (-lead).coerceIn(0f, 1f))
        else ankleOnFlat(nearX, FLOOR) to 0f
        val (farAnkle, farFoot) = if (farRear) trailingAnkle(farX, 16f * lead.coerceIn(0f, 1f))
        else ankleOnFlat(farX, FLOOR) to 0f

        // Bras quasi tendus vers les montants (hauteur fixe) — jamais overhead.
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val handleY = FLOOR - SledKit2027.HANDLE_H
        val dy = handleY - shoulder.y
        val dx = sqrt((ARM_REACH * ARM_REACH - dy * dy).coerceAtLeast(40f * 40f))
        val wrist = Vec(shoulder.x + dx, handleY)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(-6f), head = trunk + deg(-4f),
            ankleNear = nearAnkle, ankleFar = farAnkle + FAR,
            footNear = nearFoot, footFar = farFoot,
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(0f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.ROUNDED_BACK -> solve(phase, roundExtra = 28f)
        FaultKind.TORSO_COLLAPSE -> solve(phase, leanExtra = 22f, roundExtra = 18f)
        FaultKind.HEELS_UP -> solve(phase).let { // grands pas / talons trop hauts : exaggeration via lean + stride feel
            solve(phase, leanExtra = 8f)
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(FLOOR, 80f, 980f, c, ops)

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        // Retrouver la phase approximative via hip.x pour coller le traîneau au corps.
        val p = ((pose.hip.x - BASE_X) / (2f * STRIDE)).coerceIn(0f, 1f)
        SledKit2027.drawPush(noseX(p), FLOOR, c, alpha, ops, front = false)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val p = ((pose.hip.x - BASE_X) / (2f * STRIDE)).coerceIn(0f, 1f)
        SledKit2027.drawPush(noseX(p), FLOOR, c, alpha, ops, front = true)
    }
}

// ─── sled_pull ───────────────────────────────────────────────────────────────

/**
 * Traction de traîneau **à la corde** (variante catalogue) : debout face au traîneau,
 * hand-over-hand, mou derrière soi hors des pieds. ≠ marche arrière tirant des poignées,
 * ≠ tirage vertical poulie.
 */
object SledPull : ExerciseMotion {
    override val exerciseId = "sled_pull"
    override val nameFr = "Traction de traîneau à la corde"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "corde"
    override val floorY = FLOOR

    private const val HIP_X = 520f
    /** Nez du châssis (extrémité +X, loin du pratiquant). Hitch = côté pratiquant.
     *  Assez loin pour que le plateau (CHASSIS_LEN) ne chevauche pas le corps. */
    private const val SLED_X0 = 1020f
    private const val SLED_TRAVEL = 95f

    override val phases = listOf(
        Phase(0f, "Main avant", "Main proche avancée sur la corde, main loin ramenée près du flanc ; genoux souples."),
        Phase(0.3f, "Échange", "La main loin avance, la main proche ramène ; le mou tombe derrière, hors des pieds."),
        Phase(0.65f, "Pas suivant", "Les jambes alternent, le traîneau continue de se rapprocher."),
        Phase(1f, "Main avant", "Retour du cycle hand-over-hand ; le traîneau s'est rapproché d'un bon pas."),
    )

    internal fun noseX(phase: Float): Float {
        val p = ((phase % 1f) + 1f) % 1f
        return SLED_X0 - SLED_TRAVEL * p
    }

    internal fun hitch(phase: Float): Vec {
        val nose = noseX(phase)
        return Vec(nose - SledKit2027.CHASSIS_LEN + 12f, FLOOR - SledKit2027.CHASSIS_H + 6f)
    }

    private fun solve(phase: Float, leanBack: Float = 0f): Pose {
        val p = ((phase % 1f) + 1f) % 1f
        val trunk = deg(-90f - leanBack) // vertical ; leanBack > 0 = faute se pencher en arrière
        // Genoux souples (pédagogie) — pas verrouillés.
        val standY = FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 48f
        val hip = Vec(HIP_X, standY)
        // Les jambes alternent comme à la marche : sinon les trois images se ressemblent.
        val step = sin((p * 2f * Math.PI).toFloat()) * 34f
        val nearAnkle = ankleOnFlat(HIP_X - 18f + step, FLOOR)
        val farAnkle = ankleOnFlat(HIP_X + 22f - step, FLOOR) + FAR

        // Hand-over-hand : à p=0 main proche tendue vers le traîneau, main loin fléchie ;
        // à p=0.5 inversé.
        val swap = if (p <= 0.5f) p * 2f else (1f - p) * 2f // 0..1..0 around 0.5
        val leadIsNear = p <= 0.5f
        val hitch = hitch(phase)
        // Portée bras réaliste (marge Z 3D) : ne pas coller le poignet au hitch.
        val armMax = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK - 24f
        val extendX = minOf(hitch.x - 55f, hip.x + armMax * 0.85f)
        val retractX = hip.x + 30f
        val midY = hip.y - 35f
        val highY = hip.y - 85f
        val (wNear, wFar) = if (leadIsNear) {
            Vec(lerp(extendX, retractX, 1f - (1f - p * 2f).coerceIn(0f, 1f)), lerp(midY, highY, swap)) to
                (Vec(lerp(retractX, extendX, (p * 2f).coerceIn(0f, 1f)), lerp(highY, midY, swap)) + FAR)
        } else {
            val q = (p - 0.5f) * 2f
            Vec(lerp(retractX, extendX, q), lerp(highY, midY, swap)) to
                (Vec(lerp(extendX, retractX, q), lerp(midY, highY, swap)) + FAR)
        }
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankleNear = nearAnkle, ankleFar = farAnkle,
            footNear = 0f, footFar = 0f,
            knee = { it.x },
            wristNear = wNear, wristFar = wFar,
            handNear = deg(0f), elbow = { -it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.TORSO_COLLAPSE -> solve(phase, leanBack = 28f) // se pencher en arrière
        FaultKind.ROUNDED_BACK -> solve(phase, leanBack = 18f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) =
        Equipment2027.floor(FLOOR, 80f, 980f, c, ops)

    private fun ropePts(pose: Pose, phase: Float): List<Vec> {
        val hitch = hitch(phase)
        val lead = pose.wrist(Near.NEAR)
        val trail = pose.wrist(Near.FAR)
        // Mou derrière, hors des pieds (pas entre corps et traîneau).
        val slack = Vec(pose.hip.x - 160f, FLOOR - 6f)
        return SledKit2027.ropePath(hitch, lead, trail, slack)
    }

    override fun equipmentBehind(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val p = phaseGuess(pose)
        SledKit2027.drawPull(noseX(p), FLOOR, ropePts(pose, p), c, alpha, ops, front = false)
    }

    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val p = phaseGuess(pose)
        SledKit2027.drawPull(noseX(p), FLOOR, ropePts(pose, p), c, alpha, ops, front = true)
    }

    /** Phase approximative : main avancée plus proche du hitch → phase plus haute (traîneau rapproché). */
    private fun phaseGuess(pose: Pose): Float {
        val leadX = maxOf(pose.wrist(Near.NEAR).x, pose.wrist(Near.FAR).x)
        // hitch ≈ noseX - CHASSIS_LEN ; à p=0 hitch loin, leadX plus petit relatif.
        val hitch0 = SLED_X0 - SledKit2027.CHASSIS_LEN + 12f
        val hitch1 = hitch0 - SLED_TRAVEL
        // lead avance vers hitch quand on tire ; borne sur [hitch1, hitch0]
        return ((hitch0 - (leadX + 30f)) / (hitch0 - hitch1 + 1f)).coerceIn(0f, 1f)
    }
}

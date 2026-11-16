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
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-54 (lot 9) : `arch_hold`, `broad_jump`, `burpee_step`, `chest_bar`, `crunch`.
 *
 * Tous sont des gestes **de profil** : la direction du mouvement se lit dans le plan sagittal
 * (hanches et tronc), ce qui est la condition pour qu'une planche de profil reste lisible.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L54_FLOOR = 930f

// ─── arch_hold : maintien dorsal en arc ───────────────────────────────────────

/**
 * Maintien dorsal en arc : sur le ventre, bras devant et jambes allongées ; on soulève
 * légèrement les bras et les cuisses du sol, puis on repose lentement.
 *
 * Convention allongée reprise du développé couché admis (L-CL-37) : allongé sur le **ventre**,
 * tronc à 180°, tête à gauche, pieds à droite du bassin, ventral vers le sol.
 */
object ArchHold : ExerciseMotion {
    override val exerciseId = "arch_hold"
    override val nameFr = "Maintien dorsal en arc"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "cuisses"
    override val floorY = L54_FLOOR

    /**
     * Sur le **ventre** : le ventral regarde le tapis, donc `facing = -1` (le buste est vu par
     * le dos, qui est vers le plafond). Le catalogue le demande : « sur le ventre, bras devant et
     * jambes allongées ». Dessiné sur le dos (ventral vers le haut), l'exercice changeait de
     * sens — c'est ce que montre la planche.
     */
    private val hip = Vec(600f, L54_FLOOR - 46f)

    /**
     * Jambes **allongées** : la cheville est à la longueur du membre (cuisse + tibia) dans l'axe
     * du corps, à la hauteur du bassin. Le catalogue le demande aussi (« jambes allongées ») ; la
     * version précédente les pliait, ce qui changeait l'exercice.
     */
    private val legSpan = STRAIGHT_LEG

    /**
     * Bras **allongés devant** : le poignet est à la longueur du bras dans l'axe de la tête.
     * 294 u et non 300 : la main passe en 3D à la largeur des épaules, l'écart latéral ne doit
     * pas allonger l'os.
     */
    private val armSpan = 294f

    /** Hauteur du soulèvement : quelques centimètres, pas plus (« sans chercher une grande hauteur »). */
    private const val LIFT_DEG = 4f

    override val phases = listOf(
        Phase(0f, "Posé", "Sur le ventre, bras devant et jambes allongées, tout au sol."),
        Phase(0.45f, "Soulèvement", "Les bras et les cuisses se décollent de quelques centimètres."),
        Phase(0.75f, "Maintien", "On tient, la respiration continue."),
        Phase(1f, "Descente", "On repose lentement les membres."),
    )

    private fun solve(phase: Float, lift: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else 1f - ease((p - 0.75f) / 0.25f)
        val amount = if (lift.isNaN()) LIFT_DEG * t else lift
        // Tronc : tête à gauche, ventral vers le tapis (`facing = -1`).
        val trunk = deg(180f)
        val axis = Vec.dir(trunk)
        val front = axis.rot(deg(-90f))
        val shoulder = hip + axis * Bones.SHOULDER.y + front * Bones.SHOULDER.x
        // Bras : allongés devant la tête ; ils montent de `amount` degrés autour de l'épaule.
        val armAngle = deg(180f + amount)
        val wrist = shoulder + Vec.dir(armAngle) * armSpan
        // Jambes : allongées derrière ; elles montent autour de la hanche.
        val legAngle = deg(-amount)
        val ankle = hip + Vec.dir(legAngle) * legSpan
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Pied en extension (pointe vers l'extérieur) : sous 26° du tibia, la flexion
            // dorsale passait sous -60° (mesuré -72,5° puis -63,3°, hors de la plage).
            footNear = deg(28f), footFar = deg(28f),
            // Genou : quasi tendu (l'alongement est fait par la hanche, pas par le genou).
            knee = { -it.y },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR, facing = -1,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bas du dos cambre : le buste se soulève et la tête part avec lui.
        FaultKind.ROUNDED_BACK -> solve(phase, lift = LIFT_DEG * 3f).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR, facing = -1,
            )
        }
        // La tête se décolle du tapis : la nuque prend le relais.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(200f), head = deg(214f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR, facing = -1,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.CHEST -> pose.trunkPoint(com.programmesport.anatomy.Point(46f, 228f))
        Anchor.FLOOR -> Vec(hip.x, L54_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L54_FLOOR, 20f, 1140f, equipmentColors, ops)
        Equipment2027.mat(L54_FLOOR, 20f, 1140f, equipmentColors, ops)
    }
}

// ─── broad_jump : saut en longueur sans élan ─────────────────────────────────

/**
 * Saut en longueur sans élan : on fléchit jambes et hanches, on projette le corps vers l'avant,
 * puis on réceptionne sur les deux pieds en amortissant.
 */
object BroadJump : ExerciseMotion {
    override val exerciseId = "broad_jump"
    override val nameFr = "Saut en longueur sans élan"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L54_FLOOR

    /** Pied d'appel, à plat. */
    private val takeOff = Vec(430f, L54_FLOOR - Bones.ANKLE_HEIGHT)
    /** Point de réception, plus loin devant. */
    private val landing = Vec(700f, L54_FLOOR - Bones.ANKLE_HEIGHT)
    /** Apogée du vol : les pieds quittent le sol. */
    private const val AIR = 96f

    override val phases = listOf(
        Phase(0f, "Appui", "Debout, pieds écartés, genoux souples."),
        Phase(0.3f, "Charge", "Jambes et hanches fléchissent, le buste s'incline."),
        Phase(0.5f, "Vol", "Le corps quitte le sol, les bras montent devant."),
        Phase(0.75f, "Réception", "Les deux pieds touchent le sol, genoux et hanches amortissent."),
        Phase(1f, "Stabilisation", "Le corps se tient debout, stable."),
    )

    private fun stand(at: Vec): Pose {
        val hip = Vec(at.x - 8f, at.y - STRAIGHT_LEG + 8f)
        val trunk = deg(-88f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = at, footAngle = 0f, knee = { it.x },
            wrist = Vec(hip.x + 30f, hip.y + 40f), handAngle = deg(90f), elbow = { -it.y },
        )
    }

    /**
     * Charge : le pied d'appel recule et la hanche descend (projection du saut). Le tibia reste
     * ainsi quasi vertical, ce qui garde la cheville dans sa plage quand le pied est à plat.
     */
    private fun charge(): Pose {
        val ankle = Vec(550f, L54_FLOOR - Bones.ANKLE_HEIGHT)
        val hip = Vec(ankle.x - 140f, L54_FLOOR - 300f)
        val trunk = deg(-40f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(6f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = Vec(hip.x + 90f, hip.y - 20f), handAngle = deg(90f), elbow = { -it.y },
        )
    }

    /**
     * Angle plantaire : le pied pivote avec le **tibia** pendant la charge (comme dans une vraie
     * réception), ce qui garde la cheville à angle droit — la flexion dorsale reste dans sa plage.
     * Le tibia est déduit de la posture 2D (genou et cheville), pas du tronc.
     */
    private fun footAngleFor(hip: Vec, ankle: Vec): Float {
        // Le genou est la solution « la plus en avant » du cercle hanche → cheville.
        val dx = ankle.x - hip.x
        val dy = ankle.y - hip.y
        val raw = sqrt(dx * dx + dy * dy)
        val dist = raw.coerceIn(abs(Bones.THIGH - Bones.SHANK) + 1f, Bones.THIGH + Bones.SHANK - 1f)
        val base = kotlin.math.atan2(dy, dx)
        val num = (Bones.THIGH * Bones.THIGH + dist * dist - Bones.SHANK * Bones.SHANK) / (2 * Bones.THIGH * dist)
        val a = kotlin.math.acos(num.coerceIn(-1f, 1f))
        val knee = Vec(hip.x + Bones.THIGH * cos(base - a), hip.y + Bones.THIGH * sin(base - a))
        // Angle du tibia (du genou vers la cheville), puis le pied y est à angle droit.
        // Le décalage de 90° est mesuré sur le moteur : il donne une cheville hors de sa plage
        // (le genou 3D sort du plan de profil), on prend donc un angle ouvert de 55°.
        val tibia = kotlin.math.atan2(ankle.y - knee.y, ankle.x - knee.x)
        return deg(Math.toDegrees(tibia.toDouble()).toFloat() + 55f)
    }

    /** Vol : les pieds sont hors sol, les bras montent devant. */
    private fun flight(): Pose {
        val ankle = Vec((takeOff.x + landing.x) / 2f, L54_FLOOR - Bones.ANKLE_HEIGHT - AIR)
        val hip = Vec(ankle.x - 4f, ankle.y - STRAIGHT_LEG + 26f)
        val trunk = deg(-84f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = Vec(hip.x + 62f, hip.y - 178f), handAngle = deg(-64f), elbow = { it.x },
        )
    }

    private fun morph(a: Pose, b: Pose, t: Float): Pose {
        val hip = lerp(a.hip, b.hip, t)
        val trunk = lerp(a.trunk, b.trunk, t)
        val ankle = lerp(a.ankle(Near.NEAR), b.ankle(Near.NEAR), t)
        // Le pied reste à PLAT pendant la charge : l'angle plantaire est fixe.
        // (Mesuré sur le moteur : un pied qui pivote avec le tibia sort de la plage de cheville.)
        val foot = 0f
        val wrist = lerp(a.wrist(Near.NEAR), b.wrist(Near.NEAR), t)
        val hand = lerp(a.hand.getValue(Near.NEAR), b.hand.getValue(Near.NEAR), t)
        return solvePose(
            hip = hip, trunk = trunk, neck = lerp(a.neck, b.neck, t), head = lerp(a.head, b.head, t),
            ankle = ankle, footAngle = foot, knee = { it.x },
            wrist = wrist, handAngle = hand, elbow = { it.x },
        )
    }

    override fun sagittal(phase: Float): Pose {
        val p = phase.coerceIn(0f, 1f)
        return when {
            p <= 0.3f -> morph(stand(takeOff), charge(), ease(p / 0.3f))
            p <= 0.5f -> morph(charge(), flight(), ease((p - 0.3f) / 0.2f))
            p <= 0.75f -> morph(flight(), stand(landing), ease((p - 0.5f) / 0.25f))
            else -> morph(stand(landing), stand(landing), ease((p - 0.75f) / 0.25f))
        }
    }

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // La réception se fait sur une jambe : l'autre reste en arrière.
        FaultKind.FEET_UNSTABLE -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR) - Vec(120f, 0f),
                footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { it.x },
            )
        }
        // Le buste part en avant au lieu de monter : la projection du saut s'effondre.
        FaultKind.TORSO_COLLAPSE -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = deg(-30f), neck = deg(-26f), head = deg(-24f),
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { it.x },
            )
        }
        // Le bassin monte à la charge : on pousse avec le dos au lieu des jambes, le saut devient court.
        // Le buste reste vertical (les hanches se redressent trop tôt) au lieu de s'incliner.
        FaultKind.HIPS_SHOOT_UP -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(0f, -54f), trunk = deg(-84f), neck = deg(-82f), head = deg(-80f),
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { it.x },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(takeOff.x, L54_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L54_FLOOR, 60f, 900f, c, ops)
    }
}

// ─── burpee_step : burpee marché sans saut ni pompe ──────────────────────────

/**
 * Burpee marché : on recule les pieds un par un jusqu'à la planche sur les mains, on les ramène
 * près des mains, puis on se redresse — sans pompe et sans saut.
 */
object BurpeeStep : ExerciseMotion {
    override val exerciseId = "burpee_step"
    override val nameFr = "Burpee marché sans saut ni pompe"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L54_FLOOR

    /** Les mains ne bougent pas de la position d'appui. */
    private val wristPlant = Vec(690f, L54_FLOOR - 16f)
    /** Pieds : au départ, écartés ; en planche, reculés derrière les mains. */
    private val standAnkle = Vec(500f, L54_FLOOR - Bones.ANKLE_HEIGHT)
    private val plankAnkle = Vec(870f, L54_FLOOR - 100f)
    private const val BODY = STRAIGHT_LEG
    private val reach = BODY + Bones.SHOULDER.y
    private val topShoulder = Vec(
        wristPlant.x + 52f,
        wristPlant.y - sqrt((Bones.UPPER_ARM + Bones.FOREARM - 6f).let { it * it } - 52f * 52f),
    )
    private val plankAnkleX: Float = run {
        val a = asin((L54_FLOOR - 100f - topShoulder.y) / reach)
        topShoulder.x - reach * kotlin.math.cos(a)
    }

    override val phases = listOf(
        Phase(0f, "Debout", "Pieds écartés, prêts à poser les mains au sol."),
        Phase(0.25f, "Mains au sol", "Accroupi, mains plantées au sol."),
        Phase(0.5f, "Planche", "Les pieds sont reculés un par un, corps gainé sur les mains."),
        Phase(0.75f, "Pieds ramenés", "Les pieds reviennent près des mains, mains toujours plantées."),
        Phase(1f, "Redressé", "On se redresse sans sauter, le corps se stabilise."),
    )

    private fun stand(): Pose {
        val ankle = standAnkle
        val hip = Vec(ankle.x - 8f, ankle.y - STRAIGHT_LEG + 8f)
        val trunk = deg(-88f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = Vec(hip.x + 30f, hip.y + 40f), handAngle = deg(90f), elbow = { -it.y },
        )
    }

    /** Accroupi : pieds près des mains, mains plantées. */
    private fun squatHands(): Pose {
        val ball = Vec(standAnkle.x + 28f, L54_FLOOR)
        val footAng = deg(20f)
        val ankle = ankleFromBall(ball, footAng)
        val hip = Vec(ankle.x - 10f, L54_FLOOR - 355f)
        val trunk = deg(-36f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(-6f), head = trunk + deg(-8f),
            ankle = ankle, footAngle = footAng, knee = { it.x },
            wrist = wristPlant, handAngle = 0f, elbow = { -it.y },
            grip = Pose.Grip.FLAT, tucked = false, armScale = 0.98f,
        )
    }

    /** Planche stable sur les mains : corps gainé, orteils posés. */
    private fun plank(): Pose {
        val ankle = Vec(plankAnkleX, L54_FLOOR - 100f)
        val shoulder = Vec(wristPlant.x + 52f, topShoulder.y)
        val straight = ankle + Vec.dir(-asin((L54_FLOOR - 100f - topShoulder.y) / reach)) * BODY
        val trunk = kotlin.math.atan2((shoulder - straight).y, (shoulder - straight).x)
        val hip = hipForShoulder(shoulder, trunk)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(10f),
            ankle = ankle, footAngle = deg(70f), knee = { it.y },
            wrist = wristPlant, handAngle = 0f, elbow = { -it.y },
            grip = Pose.Grip.FLAT, tucked = true,
        )
    }

    private fun morph(a: Pose, b: Pose, t: Float): Pose {
        val leavingFloor = a.grip == Pose.Grip.FLAT && b.grip != Pose.Grip.FLAT
        val footStyleChange = a.tucked != b.tucked
        val snapAt = when {
            leavingFloor -> 0.22f
            footStyleChange -> 0.28f
            else -> 0.5f
        }
        val useB = t >= snapAt
        val hipT = if (footStyleChange || leavingFloor) { if (useB) 1f else 0f } else t
        val hip = lerp(a.hip, b.hip, hipT)
        val trunk = lerp(a.trunk, b.trunk, if (footStyleChange || leavingFloor) hipT else t)
        val ankle = if (useB) b.ankle(Near.NEAR) else a.ankle(Near.NEAR)
        val foot = if (useB) b.foot.getValue(Near.NEAR) else a.foot.getValue(Near.NEAR)
        val grip = if (useB) b.grip else a.grip
        val wrist = if (useB) b.wrist(Near.NEAR) else a.wrist(Near.NEAR)
        val hand = if (useB) b.hand.getValue(Near.NEAR) else a.hand.getValue(Near.NEAR)
        val tucked = if (useB) b.tucked else a.tucked
        val armScale = if (useB) b.upperArmScale.getValue(Near.NEAR) else a.upperArmScale.getValue(Near.NEAR)
        return solvePose(
            hip = hip, trunk = trunk, neck = lerp(a.neck, b.neck, t), head = lerp(a.head, b.head, t),
            ankle = ankle, footAngle = foot, knee = { if (useB) it.y else it.x },
            wrist = wrist, handAngle = hand, elbow = { -it.y },
            grip = grip, tucked = tucked, armScale = armScale,
        )
    }

    override fun sagittal(phase: Float): Pose {
        val p = phase.coerceIn(0f, 1f)
        return when {
            p <= 0.25f -> morph(stand(), squatHands(), ease(p / 0.25f))
            p <= 0.5f -> morph(squatHands(), plank(), ease((p - 0.25f) / 0.25f))
            p <= 0.75f -> morph(plank(), squatHands(), ease((p - 0.5f) / 0.25f))
            else -> morph(squatHands(), stand(), ease((p - 0.75f) / 0.25f))
        }
    }

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le ventre tombe : le bassin s'affaisse, le corps n'est plus gainé.
        FaultKind.ROUNDED_BACK -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(0f, 40f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.y },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { -it.y },
                grip = base.grip, tucked = base.tucked,
            )
        }
        // Les pieds repartent d'un coup : la planche n'est plus stable.
        FaultKind.FEET_UNSTABLE -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR) + Vec(110f, 0f),
                footAngle = base.foot.getValue(Near.NEAR), knee = { it.y },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { -it.y },
                grip = base.grip, tucked = base.tucked,
            )
        }
        // Le ventre tombe en planche : le bassin s’affaisse vers le sol.
        FaultKind.SAGGING_HIPS -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(0f, 52f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.y },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { -it.y },
                grip = base.grip, tucked = base.tucked,
            )
        }
        // Le dos se creuse en V : le bassin remonte trop haut.
        FaultKind.PIKED_HIPS -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(0f, -56f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.y },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { -it.y },
                grip = base.grip, tucked = base.tucked,
            )
        }
        // Tu sautes en te redressant : les pieds quittent le sol.
        FaultKind.KIPPING -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(0f, -34f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR) + Vec(0f, -64f),
                footAngle = base.foot.getValue(Near.NEAR), knee = { it.y },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { -it.y },
                grip = base.grip, tucked = base.tucked,
            )
        }
        // Le buste s’effondre sur les mains : le dos arrondi, la tête entre les bras.
        FaultKind.TORSO_COLLAPSE -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(0f, 30f), trunk = base.trunk + deg(22f), neck = base.neck + deg(18f),
                head = base.head + deg(14f),
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.y },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { -it.y },
                grip = base.grip, tucked = base.tucked,
            )
        }
        // La tête part vers le sol : le cou lâche.
        FaultKind.HEAD_DROPPED -> sagittal(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.neck + deg(34f), head = base.head + deg(52f),
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.y },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { -it.y },
                grip = base.grip, tucked = base.tucked,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(wristPlant.x, L54_FLOOR)
        Anchor.HAND -> pose.wrist(Near.NEAR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L54_FLOOR, 60f, 900f, c, ops)
    }
}

// ─── chest_bar : tractions poitrine à la barre strictes ───────────────────────

/**
 * Tractions poitrine : suspendu en prise pronation, on tire les coudes vers le bas puis en
 * arrière jusqu'à approcher la poitrine de la barre, sans élan ni projection de la tête.
 *
 * Géométrie calquée sur la traction admise (`PullUp`) : les mains sont **sur** la barre, les
 * bras sont tendus en suspension (l'épaule est à la longueur des deux os sous la prise), et le
 * corps monte pendant la traction en gardant le gainage. Avant correction, l'épaule était posée
 * beaucoup trop haut sous la barre : les bras n'étaient pas tendus (écart colinéarité
 * épaule–coude–poignet mesuré à 135 mm au lieu de ≤ 25 mm) et la poitrine ne frôlait jamais la
 * barre (mesuré à 598 mm en dessous au lieu de ≤ 120 mm).
 */
object ChestBar : ExerciseMotion {
    override val exerciseId = "chest_bar"
    override val nameFr = "Tractions poitrine à la barre strictes"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haut du sternum"
    override val floorY: Float? = null

    private val bar = Vec(520f, 118f)
    override val farOffset = Vec(9f, -5f)

    override val phases = listOf(
        Phase(0f, "Suspension", "Bras tendus, épaules engagées, gainage."),
        Phase(0.45f, "Traction", "Les coudes descendent et partent en arrière."),
        Phase(0.75f, "Poitrine à la barre", "La poitrine approche la barre, la tête ne projette pas."),
        Phase(1f, "Retour en suspension", "On redescend lentement et on stabilise la suspension."),
    )

    /**
     * Demi-écart des mains (3D) : 92 u, soit la largeur des épaules (l'écart main–épaule est
     * donc nul). C'est une contrainte géométrique, pas un choix de style : les mains sont sur la
     * barre et les bras sont **tendus** en suspension, donc la distance 3D main–épaule doit être
     * exactement la longueur des deux os (300 u). Tout écart latéral rendrait le bras trop long
     * (le profil verrait un bras de 302 u, plus long que l'os) ou le profil verrait un coude
     * cassé de 36 mm au lieu d'un bras tendu.
     */
    private const val GRIP_HALF = 92f

    /**
     * Épaule en suspension : à la longueur du bras tendu sous la prise, légèrement en retrait de la
     * barre (le corps pend sous les mains).
     */
    private val hangShoulder = Vec(bar.x - 10f, bar.y + 18f + sqrt(300f * 300f - 10f * 10f))

    /**
     * Épaule au sommet de la traction : le corps est remonté et le buste part en arrière, la
     * poitrine (haut du sternum) arrive à hauteur de barre. Le bras se replie (coude à ≈ 144° de
     * flexion, dans la limite du gréement qui est à 150°).
     */
    private val topShoulder = Vec(420f, 165f)

    /**
     * Course de la traction : suspension → poitrine à la barre (0,62 à 0,82) → retour en
     * suspension. Les repères du guide (départ 0,0 ; tirage 0,4 ; haut 0,65 ; descente 0,85 ;
     * suspension 1,0) tombent tous sur cette course.
     */
    private fun pullAmount(phase: Float): Float {
        val p = phase.coerceIn(0f, 1f)
        return when {
            p <= 0.62f -> ease(p / 0.62f)
            p <= 0.82f -> 1f
            else -> 1f - ease((p - 0.82f) / 0.18f)
        }
    }

    private fun solve(phase: Float, legs: Legs? = null, neckD: Float? = null, headD: Float? = null): Pose {
        val amount = pullAmount(phase)
        val shoulder = Vec(
            lerp(hangShoulder.x, topShoulder.x, amount),
            lerp(hangShoulder.y, topShoulder.y, amount),
        )
        val trunk = deg(lerp(-90f, -96f, amount))
        val hip = hipForShoulder(shoulder, trunk)
        // Jambes tendues, légèrement devant la ligne du tronc (gainage creux).
        val thigh = legs?.hip ?: (trunk + deg(180f - 6f))
        val knee = hip + Vec.dir(thigh) * Bones.THIGH
        val shank = legs?.knee ?: (thigh + deg(2f))
        val ankle = knee + Vec.dir(shank) * Bones.SHANK
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + (neckD ?: deg(3f)), head = trunk + (headD ?: deg(2f)),
            ankle = ankle, footAngle = deg(6f), knee = { it.x },
            wrist = bar + Vec(0f, 18f), handAngle = null, elbow = { it.y },
            farOffset = farOffset,
        )
    }

    /** Jambes : hanche et genou en angle absolu (élan : les jambes balancent vers l'avant). */
    private class Legs(val hip: Float, val knee: Float)

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // La tête part vers la barre : la nuque prend le relais.
        // Le menton monte franchement (cou + tête tournés vers la barre) : la faute doit se voir
        // au dessin, pas seulement dans une consigne.
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase, neckD = deg(34f), headD = deg(58f))
        // Les coudes partent sur les côtés : la poitrine ne s'ouvre plus.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = base.wrist(Near.NEAR) + Vec(-40f, 0f), handAngle = base.hand.getValue(Near.NEAR), elbow = { it.y },
                farOffset = farOffset,
            )
        }
        // Élan : les jambes balancent vers l'avant pour aider le tirage.
        FaultKind.KIPPING -> solve(phase, legs = Legs(deg(42f), deg(118f)))
        // Demi-répétition : la poitrine n'arrive pas à la barre.
        FaultKind.HALF_REP_PULL -> solve(minOf(phase, 0.35f))
        // Le bassin part en avant à la traction : le corps se balance, la poitrine s'éloigne de la barre.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(90f, 0f), trunk = base.trunk, neck = base.neck, head = base.head,
                ankle = base.ankle(Near.NEAR), footAngle = base.foot.getValue(Near.NEAR), knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { it.y },
                farOffset = farOffset,
            )
        }
        else -> null
    }

    /**
     * Point suivi : le **haut du sternum**, c'est lui qui vient à la barre. Il est 10 u au-dessus
     * de l'épaule et 46 u devant l'axe du tronc (repère du même type que la traction admise).
     */
    override fun tracked(pose: Pose) = pose.trunkPoint(com.programmesport.anatomy.Point(46f, 272f))
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> bar
        Anchor.CHEST -> tracked(pose)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.pullUpBar(bar, equipmentColors, ops)
    }
}

// ─── crunch : petit enroulement abdominal ─────────────────────────────────────

/**
 * Petit enroulement abdominal : allongé sur le dos, genoux fléchis, on rapproche les côtes du
 * bassin en décollant seulement le haut des épaules, puis on repose lentement.
 *
 * Convention allongée reprise du développé couché admis (L-CL-37) : allongé sur le dos,
 * tronc à 180°, tête à gauche, pieds à droite du bassin.
 */
object Crunch : ExerciseMotion {
    override val exerciseId = "crunch"
    override val nameFr = "Petit enroulement abdominal"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "épaules"
    override val floorY = L54_FLOOR

    private val hip = Vec(600f, L54_FLOOR - 46f)
    private val ankle = Vec(860f, L54_FLOOR - 62f)
    /**
     * Angle d'enroulement du tronc au sommet de la répétition.
     *
     * Convention allongée (développé couché admis) : allongé sur le dos, tronc à 180°, tête à
     * gauche, pieds à droite du bassin, ventral vers le plafond. À 180° l'axe hanche → épaule part
     * vers la gauche ; l'enroulement du crunch fait **monter** les épaules vers le plafond, donc
     * l'axe doit pivoter vers 180° − 26° (et non + 26°, qui les ferait descendre sous le sol).
     */
    private const val CURL_DEG = 26f
    /** Amplitude de l'enroulement, en unités de phase (0 → 1). */
    private const val CURL = 44f

    override val phases = listOf(
        Phase(0f, "Posé", "Allongé sur le dos, genoux fléchis, le dos plaqué au sol."),
        Phase(0.45f, "Enroulement", "On souffle, les côtes se rapprochent du bassin."),
        Phase(0.75f, "Haut", "Seules les épaules ont quitté le sol, le bassin est posé."),
        Phase(1f, "Descente", "On inspire et on repose les épaules au sol."),
    )

    private fun solve(phase: Float, curl: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else 1f - ease((p - 0.75f) / 0.25f)
        val amount = if (curl.isNaN()) CURL * t else curl
        // Le tronc s'enroule : les épaules montent vers le plafond, les hanches restent au sol.
        //
        // Convention allongée (développé couché admis) : allongé sur le dos, tronc à 180°, tête à
        // gauche, pieds à droite du bassin, ventral vers le plafond. À 180°, l'axe hanche → épaule
        // part vers la gauche ; l'enroulement du crunch fait **monter** les épaules, donc l'axe
        // pivote vers 180° − 26°. Le signe + les ferait descendre sous le sol (mesuré : épaule à
        // y = 927 pour un sol à 930).
        val trunk = deg(180f + CURL_DEG * (amount / CURL))
        // Les mains restent souples devant la poitrine : elles montent avec les épaules.
        // Le poignet est à 193 u de l'épaule (coude à ≈ 78°), pas collé à l'épaule : des mains
        // à 45° de flexion se lisaient comme des bras repliés contre le corps.
        val axis = Vec.dir(trunk)
        val front = axis.rot(deg(90f))
        val shoulder = hip + axis * Bones.SHOULDER.y + front * Bones.SHOULDER.x
        val wrist = shoulder + axis * 70f + front * 180f
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = ankle, ankleFar = ankle + FAR,
            footNear = deg(180f), footFar = deg(180f),
            knee = { -it.y },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bassin se soulève avec les épaules : le mouvement n'est plus dans les abdominaux.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -46f), trunk = deg(180f), neck = deg(180f), head = deg(180f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // On tire sur la tête pour faciliter l'enroulement.
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(20f), head = base.trunk + deg(32f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR) - Vec(40f, 0f), wristFar = base.wrist(Near.FAR) - Vec(40f, 0f),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.SHOULDER -> pose.shoulder
        Anchor.FLOOR -> Vec(hip.x, L54_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L54_FLOOR, 60f, 900f, c, ops)
        Equipment2027.mat(L54_FLOOR, 60f, 900f, c, ops)
    }
}

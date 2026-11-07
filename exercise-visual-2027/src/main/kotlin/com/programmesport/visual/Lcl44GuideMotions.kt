package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-44 — exercices dynamiques complexes :
 * `burpee` (variante avec pompe + petit saut), `box_jump`, `bear_crawl`, `hanging_knee`.
 *
 * Fondation : géométrie `poses2027/<id>.json`. Enregistrement : [ExerciseMotions.CANDIDATES]
 * seulement (pas ALL / Guides.IDS — admission = Codex). SYNTHESIS_UNREVIEWED.
 *
 * Primitives partagées L-CL-43 : [ankleFromBall], [ankleOnFlat], [solveSplitPose].
 */
private const val FLOOR = 930f

// ─── burpee (avec pompe + petit saut) ─────────────────────────────────────────

/**
 * Burpee **avec pompe et petit saut**. Distinct du burpee sans pompe / sans saut (variants guide).
 * Séquence : debout → accroupi mains au sol → planche → pompe → pieds ramenés → saut.
 * Géométrie planche/pompe = [PushUp] (invariants 3D déjà validés).
 */
object Burpee : ExerciseMotion {
    override val exerciseId = "burpee"
    override val nameFr = "Burpee (pompe + saut)"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = FLOOR
    override val farOffset = Vec(10f, -6f)

    private val wristPlant = Vec(735f, FLOOR - 16f)
    private val ankleY = FLOOR - 100f
    private const val BODY = STRAIGHT_LEG
    private val reach = BODY + Bones.SHOULDER.y
    private val topShoulder = Vec(
        wristPlant.x + 52f,
        wristPlant.y - sqrt((Bones.UPPER_ARM + Bones.FOREARM - 6f).let { it * it } - 52f * 52f),
    )
    private val ankleX: Float = run {
        val a = asin((ankleY - topShoulder.y) / reach)
        topShoulder.x - reach * kotlin.math.cos(a)
    }
    private val standAnkle = ankleOnFlat(500f, FLOOR)

    override val phases = listOf(
        Phase(0f, "Debout", "Pieds sous les hanches — départ du burpee avec pompe et saut."),
        Phase(0.2f, "Mains au sol", "Accroupi, mains plantées, talons encore proches du sol."),
        Phase(0.4f, "Planche", "Pieds reculés, corps gainé (mains + orteils fixes)."),
        Phase(0.55f, "Pompe basse", "Poitrine proche du sol ; mains et orteils inchangés."),
        Phase(0.75f, "Pieds ramenés", "Pieds près des mains, mains encore plantées."),
        Phase(1f, "Saut", "Petit saut vertical, bras montés devant/haut — phase aérienne brève."),
    )

    private fun stand(): Pose {
        val ankle = standAnkle
        val hip = Vec(ankle.x - 8f, ankle.y - STRAIGHT_LEG + 8f)
        val trunk = deg(-88f)
        val wrist = Vec(ankle.x + 30f, hip.y + 40f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { -it.y },
            farOffset = farOffset,
        )
    }

    /**
     * Accroupi : pieds près des mains. Géométrie L-CL-46 (cheville ≤ 45°).
     * L-CL-47 : la 3D plante les mains dès grip FLAT (poignet 2D peut rester un peu haut — réserve documentée).
     */
    private fun squatHands(): Pose {
        // Compromis L-CL-46 : assez bas pour se distinguer de la planche, cheville ≤ 45° aux phases échantillonnées.
        val ball = Vec(standAnkle.x + 28f, FLOOR)
        val footAng = deg(20f)
        val ankle = ankleFromBall(ball, footAng)
        val hip = Vec(ankle.x - 10f, FLOOR - 355f)
        val trunk = deg(-36f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(-6f), head = trunk + deg(-8f),
            ankle = ankle, footAngle = footAng, knee = { it.x },
            wrist = wristPlant, handAngle = 0f, elbow = { -it.y },
            grip = Pose.Grip.FLAT, tucked = false, farOffset = farOffset, armScale = 0.98f,
        )
    }

    /** Planche / pompe — copie fidèle de [PushUp.solve] (hipDy pour fautes). */
    private fun plank(pushPhase: Float, hipDy: Float = 0f): Pose {
        val p = ease(pushPhase.coerceIn(0f, 1f))
        val shoulderY = lerp(topShoulder.y, FLOOR - 122f, p)
        val a = asin(((ankleY - shoulderY) / reach).coerceIn(-1f, 1f))
        val ankle = Vec(ankleX, ankleY)
        val straight = ankle + Vec.dir(-a) * BODY
        val shoulder = Vec(wristPlant.x + 52f, shoulderY)
        val trunk = if (hipDy == 0f) -a else (shoulder - (straight + Vec(0f, hipDy))).let { kotlin.math.atan2(it.y, it.x) }
        val hip = if (hipDy == 0f) straight else hipForShoulder(shoulder, trunk)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(10f),
            ankle = ankle, footAngle = deg(70f), knee = { it.y },
            wrist = wristPlant, handAngle = 0f, elbow = { -it.y },
            grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset,
            armScale = lerp(1f, 0.8f, p),
        )
    }

    /** Saut : pieds hors sol, bras **devant/haut** (pas derrière le tronc — invariant épaule ≤ 50°). */
    private fun jump(): Pose {
        val lift = 55f
        val ankle = Vec(500f, FLOOR - Bones.ANKLE_HEIGHT - lift)
        val hip = Vec(ankle.x - 4f, ankle.y - STRAIGHT_LEG + 30f)
        val trunk = deg(-90f)
        // Poignets au-dessus et légèrement **devant** les épaules.
        val wrist = Vec(hip.x + 55f, hip.y - 160f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = deg(-20f), knee = { it.x },
            wrist = wrist, handAngle = deg(-70f), elbow = { it.x },
            farOffset = farOffset,
        )
    }

    private fun morph(a: Pose, b: Pose, t: Float): Pose {
        val leavingFloor = a.grip == Pose.Grip.FLAT && b.grip != Pose.Grip.FLAT
        val footStyleChange = a.tucked != b.tucked
        // Snap tôt les appuis quand le type de pied change (accroupi↔planche) ou quand on quitte le sol :
        // un bassin qui migre avec d'anciens pieds produisait des chevilles hors borne (~0.32 / ~0.72 / ~0.92).
        val snapAt = when {
            leavingFloor -> 0.22f
            footStyleChange -> 0.28f
            else -> 0.5f
        }
        val useB = t >= snapAt
        val hipT = if (footStyleChange || leavingFloor) {
            // Garde le bassin cohérent avec les pieds choisis (évite l'hyper-dorsiflexion intermédiaire).
            if (useB) 1f else 0f
        } else t
        val hip = lerp(a.hip, b.hip, hipT)
        val trunk = lerp(a.trunk, b.trunk, if (footStyleChange || leavingFloor) hipT else t)
        val ankle = if (useB) b.ankle(Near.NEAR) else a.ankle(Near.NEAR)
        val foot = if (useB) b.foot.getValue(Near.NEAR) else a.foot.getValue(Near.NEAR)
        val grip = if (useB) b.grip else a.grip
        val tucked = if (useB) b.tucked else a.tucked
        val wrist = when {
            a.grip == Pose.Grip.FLAT && b.grip == Pose.Grip.FLAT -> wristPlant
            else -> lerp(a.wrist(Near.NEAR), b.wrist(Near.NEAR), if (leavingFloor) hipT else t)
        }
        val handAng = if (grip == Pose.Grip.FLAT) 0f else lerp(a.hand.getValue(Near.NEAR), b.hand.getValue(Near.NEAR), t)
        return solvePose(
            hip = hip, trunk = trunk, neck = lerp(a.neck, b.neck, hipT), head = lerp(a.head, b.head, hipT),
            ankle = ankle, footAngle = foot,
            knee = { if (abs(trunk) > deg(50f) || tucked) it.y else it.x },
            wrist = wrist, handAngle = handAng, elbow = { -it.y },
            grip = grip, tucked = tucked, farOffset = farOffset,
            armScale = lerp(a.upperArmScale.getValue(Near.NEAR), b.upperArmScale.getValue(Near.NEAR), hipT),
        )
    }

    private fun solve(phase: Float): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Aligné sur guides/burpee.json rigAt : 0 debout, 0.2 mains, 0.4 planche,
        // 0.55 pompe basse, 0.75 pieds ramenés, 1.0 saut. (L-CL-46 : 0.75 était encore planche.)
        return when {
            p <= 0.12f -> stand()
            p <= 0.28f -> squatHands()
            p <= 0.40f -> morph(squatHands(), plank(0f), ease((p - 0.28f) / 0.12f))
            p <= 0.55f -> plank(ease((p - 0.40f) / 0.15f))
            p <= 0.66f -> plank(ease(1f - (p - 0.55f) / 0.11f))
            p <= 0.70f -> plank(0f)
            p <= 0.75f -> morph(plank(0f), squatHands(), ease((p - 0.70f) / 0.05f))
            p <= 0.90f -> squatHands()
            p <= 0.96f -> morph(squatHands(), jump(), ease((p - 0.90f) / 0.06f))
            else -> jump()
        }
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Toujours la planche fautive (lisible), indépendamment de la phase demandée par le timeline.
        FaultKind.PIKED_HIPS -> plank(0f, hipDy = -52f)
        FaultKind.SAGGING_HIPS -> plank(0f, hipDy = 46f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 40f, 960f, c, ops)
        Equipment2027.mat(FLOOR, 60f, 900f, c, ops)
    }
}

// ─── box_jump ────────────────────────────────────────────────────────────────

/**
 * Saut sur box — **≠ step-up**. Impulsion → vol (sans appui) → réception deux pieds → stabilisation.
 */
object BoxJump : ExerciseMotion {
    override val exerciseId = "box_jump"
    override val nameFr = "Saut sur box"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "bassin"
    override val floorY = FLOOR
    override val farOffset = Vec(10f, -6f)

    internal const val BOX_H = 200f
    internal val boxTop = FLOOR - BOX_H
    internal val boxX0 = 560f
    internal val boxX1 = 760f

    private val startAnkleX = 400f

    override val phases = listOf(
        Phase(0f, "Départ", "Face à la box, pieds sous les hanches."),
        Phase(0.25f, "Flexion", "Légère flexion préparatoire, bras en arrière modéré."),
        Phase(0.4f, "Impulsion", "Extension explosive, talons quittent le sol."),
        Phase(0.6f, "Vol", "Phase sans appui — trajectoire vers le plateau."),
        Phase(0.8f, "Réception", "Deux pieds sur la box, genoux amortissent."),
        Phase(1f, "Stabilisation", "Debout stable sur la box."),
    )

    private fun standOn(ankleX: Float, supportY: Float, kneeBend: Float, armForward: Float, armUp: Float): Pose {
        val ankle = Vec(ankleX, supportY - Bones.ANKLE_HEIGHT)
        val hipY = ankle.y - (STRAIGHT_LEG - kneeBend)
        val hip = Vec(ankleX - 8f + kneeBend * 0.15f, hipY)
        val trunk = deg(-88f + kneeBend * 0.08f)
        // Bras : armForward > 0 devant ; armUp > 0 plus haut. Jamais derrière le tronc.
        val wrist = Vec(hip.x + 20f + armForward, hip.y + 30f - armUp)
        // Pied à plat sur le support (talon + avant-pied) — pas de relevé artificiel en charge/réception.
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(if (armUp > 40f) -60f else 70f), elbow = { -it.y },
            farOffset = farOffset,
        )
    }

    private fun flight(t: Float): Pose {
        // Parabole : sol → sommet → box. Bras devant/haut.
        val x = lerp(startAnkleX + 10f, (boxX0 + boxX1) / 2f - 10f, t)
        val peak = boxTop - 120f
        val yFloor = FLOOR - Bones.ANKLE_HEIGHT - 20f
        val yLand = boxTop - Bones.ANKLE_HEIGHT
        val y = if (t < 0.5f) {
            val u = t * 2f
            lerp(yFloor, peak, 1f - (1f - u) * (1f - u))
        } else {
            val u = (t - 0.5f) * 2f
            lerp(peak, yLand, u * u)
        }
        val ankle = Vec(x, y)
        val hip = Vec(x - 4f, y - STRAIGHT_LEG + 40f)
        val trunk = deg(-92f)
        val wrist = Vec(hip.x + 35f, hip.y - 180f)
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = deg(-15f), knee = { it.x },
            wrist = wrist, handAngle = deg(-50f), elbow = { it.x },
            farOffset = farOffset,
        )
    }

    private fun morph(a: Pose, b: Pose, t: Float): Pose {
        val grip = Pose.Grip.FIST
        return solvePose(
            hip = lerp(a.hip, b.hip, t),
            trunk = lerp(a.trunk, b.trunk, t),
            neck = lerp(a.neck, b.neck, t),
            head = lerp(a.head, b.head, t),
            ankle = lerp(a.ankle(Near.NEAR), b.ankle(Near.NEAR), t),
            footAngle = lerp(a.foot.getValue(Near.NEAR), b.foot.getValue(Near.NEAR), t),
            knee = { it.x },
            wrist = lerp(a.wrist(Near.NEAR), b.wrist(Near.NEAR), t),
            handAngle = lerp(a.hand.getValue(Near.NEAR), b.hand.getValue(Near.NEAR), t),
            elbow = { -it.y },
            grip = grip, farOffset = farOffset,
        )
    }

    private fun solve(phase: Float, collapse: Float = 0f, heels: Float = 0f): Pose {
        val p = phase.coerceIn(0f, 1f)
        val landX = (boxX0 + boxX1) / 2f - 10f
        val base = when {
            p <= 0.25f -> {
                val t = ease(p / 0.25f)
                // Bras : derrière modéré = armForward négatif faible (reste ≤ invariant).
                morph(
                    standOn(startAnkleX, FLOOR, 0f, 10f, 0f),
                    standOn(startAnkleX, FLOOR, 70f, 5f, 0f),
                    t,
                )
            }
            p <= 0.4f -> {
                val t = ease((p - 0.25f) / 0.15f)
                morph(
                    standOn(startAnkleX, FLOOR, 70f, 5f, 0f),
                    standOn(startAnkleX, FLOOR, 5f, 40f, 80f),
                    t,
                )
            }
            // Vol réel 0.4 → 0.72 ; réception plantée dès 0.72 (pieds plats sur la box).
            p < 0.72f -> flight(ease((p - 0.4f) / 0.32f))
            p <= 0.85f -> {
                val t = ease((p - 0.72f) / 0.13f)
                morph(
                    standOn(landX, boxTop, 55f, 25f, 20f),
                    standOn(landX, boxTop, 25f, 18f, 8f),
                    t,
                )
            }
            else -> {
                val t = ease((p - 0.85f) / 0.15f)
                morph(
                    standOn(landX, boxTop, 25f, 18f, 8f),
                    standOn(landX, boxTop, 0f, 15f, 0f),
                    t,
                )
            }
        }
        if (collapse == 0f && heels == 0f) return base
        // Fautes à la réception / stabilisation.
        val ankle = base.ankle(Near.NEAR)
        val hip = base.hip + Vec(0f, collapse)
        val trunk = base.trunk + deg(collapse * 0.4f)
        val foot = base.foot.getValue(Near.NEAR) + deg(heels)
        val a = if (heels == 0f) ankle else {
            val toe = ankle + Vec(100f, Bones.ANKLE_HEIGHT - 6f)
            toe - Vec(100f, Bones.ANKLE_HEIGHT - 6f).rot(foot)
        }
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = a, footAngle = foot, knee = { it.x },
            wrist = base.wrist(Near.NEAR), handAngle = base.hand.getValue(Near.NEAR), elbow = { -it.y },
            farOffset = farOffset,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Fautes de réception : toujours sur la box (≥ 0.72), jamais au sol / en vol.
        FaultKind.TORSO_COLLAPSE -> solve(maxOf(phase, 0.8f), collapse = 55f)
        FaultKind.HEELS_UP -> solve(maxOf(phase, 0.8f), heels = 28f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(startAnkleX, FLOOR)
        Anchor.BENCH -> Vec((boxX0 + boxX1) / 2f, boxTop)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 80f, 960f, c, ops)
        EquipmentKit2027.support(SupportPlacement("box", boxX0, boxX1, boxTop), front = false, frameTop = 40f, c = c, ops = ops)
    }
}

// ─── bear_crawl ──────────────────────────────────────────────────────────────

/**
 * Bear crawl — locomotion quadrupédique, alternance contralaterale, genoux décollés.
 * Motif d'appuis alternés partagé avec la marche farmer (L-CL-43).
 */
object BearCrawl : ExerciseMotion {
    override val exerciseId = "bear_crawl"
    override val nameFr = "Bear crawl"
    override val viewFr = "Profil"
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = FLOOR
    override val farOffset = Vec(10f, -6f)

    /** Avance du corps sur un cycle complet (deux pas) : la planche doit se déplacer, pas rester en place. */
    private const val STRIDE = 78f
    /** Amplitude d'un pas de main ou de pied (l'appui avance puis se pose). */
    private const val STEP = 55f
    private const val BASE_X = 430f

    override val phases = listOf(
        Phase(0f, "Appui quatre points", "Mains et pointes au sol, genoux décollés, dos plat."),
        Phase(0.25f, "Main proche en avant", "La main proche avance, le pied loin reste en appui : diagonale."),
        Phase(0.5f, "Pas croisé", "L'autre diagonale avance : la main loin et le pied proche."),
        Phase(0.75f, "Transfert", "Le poids passe sur les appuis qui viennent d'avancer."),
        Phase(1f, "Appui suivant", "Le corps a avancé d'un pas : de nouveaux appuis au sol."),
    )

    private fun solve(phase: Float, sagExtra: Float = 0f): Pose {
        val p = phase.coerceIn(0f, 1f)
        val hipX = BASE_X + STRIDE * p
        // Bassin assez haut pour tendre les bras sous les épaules (évite la flexion de coude ~70°
        // mesurée L-CL-47) ; genoux restent décollés (~8–12 cm). Chevilles type pompe.
        // Bassin un peu plus haut : l'épaule tombe alors juste au-dessus du poignet, les bras
        // quasi tendus (Welsh Athletics 2020 : « épaules au-dessus des mains »).
        val hipY = FLOOR - 350f + sagExtra
        val hip = Vec(hipX, hipY)
        val trunk = deg(8f)
        // Marche contralatérale (Welsh Athletics 2020 : main opposée + pied opposé) : la main proche
        // et le pied loin avancent ensemble. Le sinus alterne le sens d'une phase à l'autre (cosinus :
        // il valait zéro aux deux phases où l'alternance doit se voir) ; le corps avance en plus.
        val lead = sin((p * 2f * PI).toFloat())
        // Mains sous / légèrement devant les épaules (pas entre hanche et épaule).
        val shoulderReach = 268f
        val handNearX = hipX + shoulderReach + STEP * lead
        val handFarX = hipX + shoulderReach - STEP * lead
        val footNearX = hipX - 95f - STEP * lead
        val footFarX = hipX - 95f + STEP * lead
        val ankleY = FLOOR - 100f
        fun toesAnkle(x: Float, swing: Float): Pair<Vec, Float> {
            val y = ankleY - 14f * swing
            return Vec(x, y) to deg(70f)
        }
        val nearSwing = if (lead < -0.35f) ((-lead - 0.35f) / 0.65f).coerceIn(0f, 1f) else 0f
        val farSwing = if (lead > 0.35f) ((lead - 0.35f) / 0.65f).coerceIn(0f, 1f) else 0f
        val (ankleN, footN) = toesAnkle(footNearX, nearSwing)
        val (ankleF, footF) = toesAnkle(footFarX, farSwing)
        val handNearSwing = if (lead > 0.35f) ((lead - 0.35f) / 0.65f).coerceIn(0f, 1f) else 0f
        val handFarSwing = if (lead < -0.35f) ((-lead - 0.35f) / 0.65f).coerceIn(0f, 1f) else 0f
        val wNear = Vec(handNearX, FLOOR - 16f - 12f * handNearSwing)
        val wFar = Vec(handFarX, FLOOR - 16f - 12f * handFarSwing) + FAR
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(6f),
            ankleNear = ankleN, ankleFar = ankleF + FAR,
            footNear = footN, footFar = footF,
            knee = { it.y },
            wristNear = wNear, wristFar = wFar,
            handNear = 0f, handFar = 0f,
            elbow = { -it.y },
            grip = Pose.Grip.FLAT, tucked = true, farOffset = farOffset, armScale = 1f,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.SAGGING_HIPS -> solve(phase, sagExtra = 40f)
        FaultKind.PIKED_HIPS -> solve(phase, sagExtra = -45f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 40f, 960f, c, ops)
        Equipment2027.mat(FLOOR, 60f, 900f, c, ops)
    }
}

// ─── hanging_knee ────────────────────────────────────────────────────────────

/**
 * Relevé de genoux suspendu — **pas une traction**. Mains fixes, bassin qui accompagne,
 * amplitude limitée pour rester dans l'invariant hanche [-25°, 140°] (cf. [DeadHang]).
 */
object HangingKnee : ExerciseMotion {
    override val exerciseId = "hanging_knee"
    override val nameFr = "Relevé de genoux suspendu"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "genou"
    override val floorY = FLOOR
    override val farOffset = Vec(9f, -5f)
    override val sideBySideDx = -420f

    /**
     * Barre fixe assez haute pour que le corps suspendu garde les pieds nettement au-dessus du sol
     * (≈ 2 m sous la barre) : c'est la condition d'une vraie suspension, et ce que le guide montre.
     */
    internal val bar = Vec(520f, -200f)
    override val levelGuide = bar.y to "hauteur de la barre"

    override val phases = listOf(
        Phase(0f, "Suspension", "Bras tendus, pieds hors sol, corps calme."),
        Phase(0.35f, "Genoux montent", "Les genoux montent devant, le bassin accompagne, sans élan."),
        Phase(0.7f, "Genoux devant", "Les genoux sont à la hauteur du bassin, la poitrine se plie."),
        Phase(1f, "Haut", "Genoux vers la poitrine, bassin basculé en arrière."),
    )

    /** Pied relâché, pointe vers le bas et un peu vers l'avant (pas à l'horizontale). */
    private fun hangingFoot(knee: Vec, ankle: Vec) =
        kotlin.math.atan2(ankle.y - knee.y, ankle.x - knee.x) - deg(90f) + deg(50f)

    private val hangReach by lazy {
        val lateral = 8f
        val arm = Bones.UPPER_ARM + Bones.FOREARM - Bones.STRAIGHT_SLACK
        sqrt((arm * arm - lateral * lateral).coerceAtLeast(1f))
    }

    /**
     * @param raise 0 = suspension type dead-hang ; 1 = genoux relevés (hanche ≤ ~130°).
     * @param swingDx balancement excessif (faute KIPPING).
     * @param halfRaise amplitude coupée (faute HALF_REP_PULL).
     */
    private fun hang(raise: Float, swingDx: Float = 0f, shrug: Float = 0f): Pose {
        val wrist = bar + Vec(0f, 18f)
        // Épaules ancrées sous la barre (bras tendus) — ne jamais les remonter vers la barre
        // quand les genoux montent (sinon le dessin devient une traction).
        // Corps un peu en retrait de la barre : la tête reste lisible de profil.
        val shoulder = Vec(bar.x + swingDx - 26f, wrist.y + hangReach - shrug)
        val trunk = deg(-90f)
        // Bassin qui accompagne : léger décalage avant, sans raccourcir l'allonge bras.
        val hip = hipForShoulder(shoulder, trunk) + Vec(swingDx * 0.35f + raise * 12f, 0f)
        // Suspendu : les cuisses pendent dans l'axe du tronc (hanche ≈ 0°), pas à l'horizontale — un
        // cuisse horizontale fait lire une position assise, pas une suspension (faute du lot L-CL-44).
        // raise=1 : les cuisses remontent devant, genoux pliés, pieds vers l'arrière — pas une traction.
        // En haut, la cuisse remonte devant (flexion de hanche ≈ 120°, Escamilla 2006) : le genou
        // passe au-dessus du bassin, sinon on ne voit qu'une suspension jambes tendues.
        val thigh = trunk + deg(lerp(174f, 60f, raise))
        val kneePt = hip + Vec.dir(thigh) * Bones.THIGH
        var bend = lerp(12f, 90f, raise)
        var ankle = kneePt + Vec.dir(thigh + deg(bend)) * Bones.SHANK
        // Pied hors sol à toute amplitude (pas seulement au départ) — y down.
        while (ankle.y > FLOOR - 80f && bend < 150f) {
            bend += 2f
            ankle = kneePt + Vec.dir(thigh + deg(bend)) * Bones.SHANK
        }
        // Coude sur la corde épaule–poignet (allonge), pas une flexion type pull-up.
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = hangingFoot(kneePt, ankle), knee = { it.x },
            wrist = wrist, handAngle = deg(-90f), elbow = { -kotlin.math.abs(it.x - shoulder.x) },
            farOffset = farOffset,
        )
    }

    /** La montée est continue : la phase 1 est le haut (le retour se fait à la descente de la série). */
    private fun solve(phase: Float, swing: Float = 0f, raiseOverride: Float? = null): Pose {
        val p = phase.coerceIn(0f, 1f)
        val raise = raiseOverride ?: ease(p)
        return hang(raise = raise, swingDx = swing * sin((p * PI).toFloat()))
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        FaultKind.KIPPING -> solve(phase, swing = 55f)
        // Amplitude coupée : les genoux ne montent qu'à mi-course.
        FaultKind.HALF_REP_PULL -> solve(0.5f, raiseOverride = 0.45f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.FLOOR -> Vec(pose.hip.x, FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(FLOOR, 40f, 960f, c, ops)
        Equipment2027.pullUpBar(bar, c, ops)
    }
}

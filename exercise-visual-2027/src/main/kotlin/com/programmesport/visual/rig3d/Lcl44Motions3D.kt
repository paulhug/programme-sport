package com.programmesport.visual.rig3d

import com.programmesport.visual.BearCrawl
import com.programmesport.visual.Bones
import com.programmesport.visual.BoxJump
import com.programmesport.visual.Burpee
import com.programmesport.visual.HangingKnee
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import com.programmesport.visual.deg
import kotlin.math.abs

/**
 * Gréements 3D L-CL-44 (candidats hors Motions3D.ALL).
 *
 * Primitives partagées L-CL-43 : [Solve3.footContactsIfPlanted], [Solve3.handsIfPlanted],
 * [Solve3.toesIfPlanted], [Solve3.FootSupport].
 *
 * SYNTHESIS_UNREVIEWED — admission = Codex.
 */

private val hangElbow = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(-t.front) }
private val floorElbow = Solve3.ElbowRule { s, reach, sh, _, t ->
    reach.circle.argmin { e ->
        kotlin.math.abs(Solve3.flare(t, s, sh, e) - 45f) +
            if (((e - reach.circle.center) dot t.front) > 0f) 1000f else 0f
    }
}
private val standingFeet = Solve3.Feet(half = 95f, toeOutDeg = 8f)
private val tuckedFeet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, tuckedFloorY = 930f)
private val freeFeet = Solve3.Feet(half = 30f, toeOutDeg = 6f, free = true)
private val handHalfFloor = Body3D.SHOULDER_HALF + 44f

// ─── burpee ──────────────────────────────────────────────────────────────────

object Burpee3D : Motion3D {
    override val motion = Burpee
    override val settings = listOf(
        Setting3("variant", "Variante", "Burpee avec pompe + petit saut",
            "Distinct du burpee sans pompe / sans saut (voir guide)."),
        Setting3("contacts", "Appuis", "Mains et pieds selon la phase",
            "Aucun contact inventé en vol ; mains fixes pendant planche/pompe."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        // L-CL-47 : toute prise FLAT (accroupi / planche / pompe / morphs) plante les mains.
        // Vol : phase tardive OU cheville déjà haute — ne pas inventer d'appui pendant le morph vers le saut.
        val ankleHigh = base.ankle(Near.NEAR).y < floor - Bones.ANKLE_HEIGHT - 18f
        val aerial = phase >= 0.93f || (phase > 0.90f && (base.grip != Pose.Grip.FLAT || ankleHigh)) ||
            (base.grip != Pose.Grip.FLAT && ankleHigh)
        val onFloorSupport = base.grip == Pose.Grip.FLAT && !aerial
        // L-CL-46 : planche/pompe = tucked ; accroupi mains au sol = standing (≠ tuckedFeet).
        val footOnFloor = abs(base.ankle(Near.NEAR).y - (floor - Bones.ANKLE_HEIGHT)) < 28f
        val feet = when {
            aerial -> freeFeet
            base.tucked -> tuckedFeet
            footOnFloor || onFloorSupport -> standingFeet
            else -> freeFeet
        }
        val lift = if (feet.free) Vec(0f, 0f) else Vec(0f, Solve3.legLift(base, feet) + 2f)
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s ->
            if (onFloorSupport) Vec3(w2.x, floor - 16f, s.sign * handHalfFloor)
            else {
                // Empêche les bras de partir derrière le tronc (invariant épaule).
                val shX = base.shoulder.x + lift.x
                val wx = maxOf(w2.x, shX - 10f)
                Vec3(wx, w2.y, s.sign * (Body3D.SHOULDER_HALF + 20f))
            }
        }
        val elbow = if (onFloorSupport) floorElbow else hangElbow
        val pose = Solve3.pose(base, lift, feet, w, elbow, Solve3.kneeFromProfile(base, feet))
        val contacts = buildList {
            if (onFloorSupport) {
                addAll(Solve3.handsIfPlanted(pose, w, floor - 16f, "au sol"))
                if (base.tucked) {
                    Side.entries.forEach { s -> addAll(Solve3.toesIfPlanted(pose, s, floor)) }
                } else {
                    Side.entries.forEach { s -> addAll(Solve3.footContactsIfPlanted(pose, s, floor, "au sol")) }
                }
            } else if (!aerial) {
                Side.entries.forEach { s -> addAll(Solve3.footContactsIfPlanted(pose, s, floor, "au sol")) }
            }
        }
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── box_jump ────────────────────────────────────────────────────────────────

object BoxJump3D : Motion3D {
    override val motion = BoxJump
    override val settings = listOf(
        Setting3("box", "Box", "Hauteur ≈ ${Solve3.cm(BoxJump.BOX_H)}",
            "Réception deux pieds sur le plateau — distinct du step-up."),
        Setting3("flight", "Vol", "Phase sans appui",
            "Trajectoire continue ; aucun contact inventé en l'air."),
    )

    private val box: Prop3.Block by lazy {
        val halfH = BoxJump.BOX_H / 2f
        val halfX = (BoxJump.boxX1 - BoxJump.boxX0) / 2f
        Prop3.Block(
            Vec3((BoxJump.boxX0 + BoxJump.boxX1) / 2f, BoxJump.boxTop + halfH, 0f),
            Vec3.X * halfX, Vec3.DOWN * halfH, Vec3.Z * 160f, Prop3.Role.PAD,
        )
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val top = BoxJump.boxTop
        // Phases nominales : sol ≤0.4 ; vol [0.4, 0.72) ; box ≥0.72.
        // En faute (réception), la posture 2D est déjà sur la box même si [phase] est bas :
        // on lit aussi la hauteur de cheville pour ne pas inventer un contact au sol.
        val p = phase.coerceIn(0f, 1f)
        val ankleY = base.ankle(Near.NEAR).y
        val nearBox = abs(ankleY - (top - Bones.ANKLE_HEIGHT)) < 55f
        val nearFloor = abs(ankleY - (floor - Bones.ANKLE_HEIGHT)) < 55f
        val onBox = p >= 0.72f || (fault != null && nearBox)
        val onFloor = !onBox && (p <= 0.4f || (fault != null && nearFloor))
        val aerial = !onFloor && !onBox
        val feet = if (aerial) freeFeet else standingFeet
        val lift = if (feet.free) Vec(0f, 0f) else Vec(0f, Solve3.legLift(base, feet) + 2.5f)
        val w2 = base.wrist(Near.NEAR) + lift
        val shX = base.shoulder.x + lift.x
        val wx = maxOf(w2.x, shX - 5f)
        val w = Side.entries.associateWith { s -> Vec3(wx, w2.y, s.sign * (Body3D.SHOULDER_HALF + 20f)) }
        val solved = Solve3.pose(base, lift, feet, w, hangElbow, Solve3.kneeFromProfile(base, feet))
        // Talons levés (faute) : descendre le corps pour garder l'avant-pied sur le support (comme Squat3D).
        val supportY = when {
            onBox -> top
            onFloor -> floor
            else -> null
        }
        val down = if (supportY != null && fault?.releases?.contains("talon") == true)
            supportY - Side.entries.maxOf { solved.leg(it).ball.y } else 0f
        val d = Vec3(0f, down, 0f)
        val pose = if (down == 0f) solved else solved.map { it + d }
        val contacts = buildList {
            if (supportY != null) {
                val what = if (onBox) "sur la box" else "au sol"
                val support = if (fault?.releases?.contains("talon") == true) Solve3.FootSupport.BALL else Solve3.FootSupport.FLAT
                Side.entries.forEach { s -> addAll(Solve3.footOnSupport(pose, s, supportY, what, support)) }
            }
        }
        return Frame3(pose, null, contacts, bodyShiftMm = (lift.y + down) * UNIT_MM, props = listOf(box))
    }
}

// ─── bear_crawl ──────────────────────────────────────────────────────────────


    /** Bras porteurs quasi tendus : coude proche de la corde épaule–poignet (pas une pompe). */
    private val bearElbow = Solve3.ElbowRule { _, reach, sh, w, t ->
        val mid = (sh + w) * 0.5f
        reach.circle.argmin { e ->
            val towardFloor = if (((e - reach.circle.center) dot t.front) > 0f) 1000f else 0f
            (e - mid).length + towardFloor
        }
    }

object BearCrawl3D : Motion3D {
    override val motion = BearCrawl
    // Alternance main/pied : seules les hanches restent symétriques (pas bras/jambes).
    override val mirrored = setOf(JointKind.HIP)
    override val settings = listOf(
        Setting3("gait", "Locomotion", "Alternance contralaterale main/pied",
            "Même motif d'appuis alternés que la marche farmer ; tronc quasi horizontal."),
        Setting3("knees", "Genoux", "Décollés du sol",
            "Pas une planche immobile : progression lisible de profil / face / dessus."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        // Même appui orteils que PushUp3D (tuckedFloorY) — géométrie cheville validée.
        val feet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, split = true, tuckedFloorY = floor)
        val lift = Vec(0f, Solve3.legLift(base, feet) + 2f)
        val wNear = base.wrist(Near.NEAR) + lift
        val wFar = base.wrist(Near.FAR) - base.farShift + lift
        val w = mapOf(
            Side.RIGHT to Vec3(wNear.x, if (abs(wNear.y - (floor - 16f)) < 35f) floor - 16f else wNear.y, handHalfFloor),
            Side.LEFT to Vec3(wFar.x, if (abs(wFar.y - (floor - 16f)) < 35f) floor - 16f else wFar.y, -handHalfFloor),
        )
        val pose = Solve3.pose(base, lift, feet, w, bearElbow, Solve3.kneeFromProfile(base, feet))
        val contacts = buildList {
            addAll(Solve3.handsIfPlanted(pose, w, floor - 16f, "au sol"))
            Side.entries.forEach { s -> addAll(Solve3.toesIfPlanted(pose, s, floor)) }
        }
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── hanging_knee ────────────────────────────────────────────────────────────

object HangingKnee3D : Motion3D {
    override val motion = HangingKnee
    private val BAR = HangingKnee.bar
    private val gripHalf = Body3D.SHOULDER_HALF + 20f
    // Relevé bilatéral : miroir strict (évite le bruit IK pied libre ~0,5 mm hors borne).
    override val mirrored = JointKind.entries.toSet()
    override val settings = listOf(
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)} entre les mains, bras tendus",
            "Mains fixes sur la barre — ce n'est pas une traction."),
        Setting3("raise", "Genoux", "Montée contrôlée devant le corps",
            "Bassin qui accompagne ; balancement excessif = faute (KIPPING)."),
    )

    private fun lift(p: Pose, half: Float): Vec {
        val sh = Vec3.of(p.shoulder, Body3D.SHOULDER_HALF)
        val w = Vec3(BAR.x, BAR.y + 18f, half)
        val lowest = Solve3.reachY(w, sh.x, sh.z, above = false)
        return Vec(0f, minOf(0f, lowest - sh.y))
    }

    private val rule = Solve3.ElbowRule { s, reach, sh, w, t ->
        reach.circle.argmin { e ->
            val f = w - e
            val tilt = Math.toDegrees(kotlin.math.atan2((f.z * s.sign).toDouble(), (-f.y).toDouble())).toFloat()
            val ahead = (((e - sh) dot t.front) - 40f).coerceAtLeast(0f)
            val above = (sh.y - 10f - e.y).coerceAtLeast(0f)
            tilt * tilt + 200f * ahead * ahead + 1e4f * above * above
        }
    }

    /** Miroir sagittal exact (suspension bilatérale). */
    private fun mirrorPoint(p: Pose3D, v: Vec3): Vec3 {
        val n = p.right
        val o = p.pelvis
        return v - n * (2f * ((v - o) dot n))
    }

    private fun mirrorLeg(p: Pose3D, right: Leg3): Leg3 {
        fun m(v: Vec3) = mirrorPoint(p, v)
        return Leg3(m(right.hip), m(right.knee), m(right.ankle), m(right.heel), m(right.ball), m(right.toe))
    }

    private fun mirrorArm(p: Pose3D, right: Arm3): Arm3 {
        fun m(v: Vec3) = mirrorPoint(p, v)
        return Arm3(m(right.shoulder), m(right.elbow), m(right.wrist), m(right.knuckles))
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w = Side.entries.associateWith { s -> Vec3(BAR.x, BAR.y + 18f, s.sign * gripHalf) }
        val lift = lift(base, gripHalf)
        val solved = Solve3.pose(base, lift, freeFeet, w, rule, Solve3.kneeFromProfile(base, freeFeet))
        val pose = solved.copy(
            legs = solved.legs + (Side.LEFT to mirrorLeg(solved, solved.leg(Side.RIGHT))),
            arms = solved.arms + (Side.LEFT to mirrorArm(solved, solved.arm(Side.RIGHT))),
        )
        // Poignets cibles aussi miroirés pour que les contacts restent exacts.
        val grips = mapOf(
            Side.RIGHT to w.getValue(Side.RIGHT),
            Side.LEFT to mirrorPoint(pose, w.getValue(Side.RIGHT)),
        )
        return Frame3(
            pose,
            Bar3(Vec3(BAR.x, BAR.y, 0f), Vec3.Z, 8f, 330f, plates = false),
            Solve3.wristsOn(pose, grips, "sur la barre fixe"),
            bodyShiftMm = -lift.y * UNIT_MM,
        )
    }
}

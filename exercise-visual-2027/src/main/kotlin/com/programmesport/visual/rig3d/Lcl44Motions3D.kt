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
        // L-CL-47 : toute prise FLAT (accroupi / planche / pompe / morphs) plante les mains —
        // ne plus exiger que le poignet 2D soit déjà à ≤30 u du sol (allonge parfois courte).
        val aerial = base.grip != Pose.Grip.FLAT &&
            base.ankle(Near.NEAR).y < floor - Bones.ANKLE_HEIGHT - 25f &&
            phase > 0.90f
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
        // Phases du 2D : sol ≤0.4 ; vol [0.4, 0.72) ; box ≥0.72.
        // Ne pas déduire le vol uniquement de la hauteur de cheville : en fin de trajectoire
        // l'ankle survole déjà le plateau alors que le pied n'est pas encore planté.
        val p = phase.coerceIn(0f, 1f)
        val onFloor = p <= 0.4f
        val onBox = p >= 0.72f
        val aerial = !onFloor && !onBox
        val feet = if (aerial) freeFeet else standingFeet
        val lift = if (feet.free) Vec(0f, 0f) else Vec(0f, Solve3.legLift(base, feet) + 2.5f)
        val w2 = base.wrist(Near.NEAR) + lift
        val shX = base.shoulder.x + lift.x
        // Poignets jamais derrière l'épaule (bras derrière le tronc).
        val wx = maxOf(w2.x, shX - 5f)
        val w = Side.entries.associateWith { s -> Vec3(wx, w2.y, s.sign * (Body3D.SHOULDER_HALF + 20f)) }
        val pose = Solve3.pose(base, lift, feet, w, hangElbow, Solve3.kneeFromProfile(base, feet))
        val contacts = buildList {
            if (onBox) Side.entries.forEach { s -> addAll(Solve3.footOnSupport(pose, s, top, "sur la box")) }
            else if (onFloor) Side.entries.forEach { s -> addAll(Solve3.footOnSupport(pose, s, floor, "au sol")) }
        }
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM, props = listOf(box))
    }
}

// ─── bear_crawl ──────────────────────────────────────────────────────────────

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
        val pose = Solve3.pose(base, lift, feet, w, floorElbow, Solve3.kneeFromProfile(base, feet))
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

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w = Side.entries.associateWith { s -> Vec3(BAR.x, BAR.y + 18f, s.sign * gripHalf) }
        val lift = lift(base, gripHalf)
        val pose = Solve3.pose(base, lift, freeFeet, w, rule, Solve3.kneeFromProfile(base, freeFeet))
        return Frame3(
            pose,
            Bar3(Vec3(BAR.x, BAR.y, 0f), Vec3.Z, 8f, 330f, plates = false),
            Solve3.wristsOn(pose, w, "sur la barre fixe"),
            bodyShiftMm = -lift.y * UNIT_MM,
        )
    }
}

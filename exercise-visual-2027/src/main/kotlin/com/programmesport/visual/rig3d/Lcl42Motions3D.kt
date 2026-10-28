package com.programmesport.visual.rig3d

import com.programmesport.visual.AuthoredWorld2027
import com.programmesport.visual.Bones
import com.programmesport.visual.BulgarianSplit
import com.programmesport.visual.DbStepUp
import com.programmesport.visual.DeadHang
import com.programmesport.visual.Farmer
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Gréements 3D L-CL-42 / L-CL-43 (candidats hors Motions3D.ALL).
 *
 * - dead_hang : suspension isométrique (pieds libres, mains sur barre fixe).
 * - farmer (L-CL-43) : **marche réelle** — alternance d'appuis, charges liées aux mains.
 * - bulgarian_split (L-CL-43) : pied avant au sol, dessus du pied arrière sur le banc.
 * - db_step_up (L-CL-43) : transfert d'appui floor→box, contacts phase-dépendants.
 *
 * SYNTHESIS_UNREVIEWED — admission = Codex.
 */

private val hangElbow = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(-t.front) }
private val standingFeet = Solve3.Feet(half = 95f, toeOutDeg = 10f)
private val narrowFreeFeet = Solve3.Feet(half = 30f, toeOutDeg = 6f, free = true)
private val walkFeet = Solve3.Feet(half = 60f, toeOutDeg = 6f, split = true)

// ─── dead_hang ───────────────────────────────────────────────────────────────

object DeadHang3D : Motion3D {
    override val motion = DeadHang
    private val BAR = DeadHang.bar
    private val gripHalf = Body3D.SHOULDER_HALF + 20f
    override val settings = listOf(
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)} entre les mains, pronation",
            "Bras tendus, prise fermée ; épaules actives sous la barre."),
        Setting3("legs", "Jambes", "Genoux fléchis, pieds hors sol",
            "Isométrie : pas de balancement, pas d'appui au sol pendant la suspension."),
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
        val pose = Solve3.pose(base, lift, narrowFreeFeet, w, rule)
        return Frame3(
            pose,
            Bar3(Vec3(BAR.x, BAR.y, 0f), Vec3.Z, 8f, 330f, plates = false),
            Solve3.wristsOn(pose, w, "sur la barre fixe"),
            bodyShiftMm = -lift.y * UNIT_MM,
        )
    }
}

// ─── farmer (marche) ─────────────────────────────────────────────────────────

object Farmer3D : Motion3D {
    override val motion = Farmer
    private val handHalf = Body3D.SHOULDER_HALF + 34f
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND)
    override val settings = listOf(
        Setting3("load", "Charge", "Un haltère par main (kg prescrits)",
            "Bras allongés le long du corps ; charge issue de la prescription uniquement."),
        Setting3("gait", "Marche", "Petits pas (~${Solve3.cm(99f)} d'écart max), appuis alternés",
            "Cycle de marche avant : on saisit, on marche, on pose — pas un retour à reculons."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val feet = walkFeet
        val lift = Vec(0f, Solve3.legLift(base, feet) + 1.5f)
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wy = minOf(w2.y, Solve3.reachY(sh, w2.x, handHalf, above = false))
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * handHalf) }
        val solved = Solve3.pose(base, lift, feet, w, hangElbow, Solve3.kneeFromProfile(base, feet))
        val floor = motion.floorY!!
        val plantGap = Side.entries.minOf { s ->
            val l = solved.leg(s)
            minOf(abs(l.ball.y - floor), abs(l.heel.y - floor))
        }
        val down = if (plantGap in 0.6f..8f) plantGap else 0f
        val d = Vec3(0f, down, 0f)
        val pose = if (down == 0f) solved else solved.map { it + d }
        val grips = w.mapValues { it.value + d }
        fun sideContacts(s: Side): List<Invariants3.Contact> {
            val l = pose.leg(s)
            val heelGap = abs(l.heel.y - floor)
            val ballGap = abs(l.ball.y - floor)
            return when {
                heelGap < 0.6f && ballGap < 0.6f -> Solve3.footOnSupport(pose, s, floor, "au sol")
                ballGap < 0.6f -> Solve3.footOnSupport(pose, s, floor, "au sol", Solve3.FootSupport.BALL)
                else -> emptyList()
            }
        }
        val contacts = sideContacts(Side.RIGHT) + sideContacts(Side.LEFT) + Solve3.wristsOn(pose, grips, "sur l'haltère")
        val loads = Side.entries.map { s ->
            val wr = pose.arm(s).wrist
            Prop3.Ball(Vec3(wr.x, wr.y + AuthoredWorld2027.DB_HEAD_R, wr.z), AuthoredWorld2027.DB_HEAD_R, Prop3.Role.LOAD)
        }
        return Frame3(pose, null, contacts, bodyShiftMm = (lift.y + down) * UNIT_MM, props = loads)
    }
}

// ─── bulgarian_split ─────────────────────────────────────────────────────────

object BulgarianSplit3D : Motion3D {
    override val motion = BulgarianSplit
    private val feet = Solve3.Feet(half = 55f, toeOutDeg = 5f, split = true)
    private val handHalf = Body3D.SHOULDER_HALF + 34f
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND)
    override val settings = listOf(
        Setting3("stance", "Appuis", "Pied avant au sol, dessus du pied arrière sur le banc",
            "Écart avant–banc ≈ ${Solve3.cm(kotlin.math.abs(540f - 360f))} ; genou avant dans l'axe du pied."),
        Setting3("load", "Charge", "Haltères optionnels (kg par main prescrits)",
            "Bras le long du corps ; équilibre sur la jambe avant."),
    )

    private val bench: Prop3.Block by lazy {
        val halfH = (BulgarianSplit.floorY!! - BulgarianSplit.benchTop) / 2f
        val halfX = (BulgarianSplit.benchX1 - BulgarianSplit.benchX0) / 2f
        Prop3.Block(
            Vec3((BulgarianSplit.benchX0 + BulgarianSplit.benchX1) / 2f, BulgarianSplit.benchTop + halfH, 0f),
            Vec3.X * halfX, Vec3.DOWN * halfH, Vec3.Z * 180f, Prop3.Role.PAD,
        )
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val lift = Vec(0f, Solve3.legLift(base, feet) + 5.5f)
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wy = minOf(w2.y, Solve3.reachY(sh, w2.x, handHalf, above = false))
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * handHalf) }
        // Genou arrière plié vers l'avant (évite l'hyperextension de hanche d'une jambe tendue vers le banc).
        val kneePole = { s: Side, f: Vec3 ->
            if (s == Side.LEFT) Vec3(5f, 2.5f, f.z) else Solve3.kneeFromProfile(base, feet)(s, f)
        }
        val solved = Solve3.pose(base, lift, feet, w, hangElbow, kneePole)
        val floor = motion.floorY!!
        val top = BulgarianSplit.benchTop
        // Talons levés (faute) : descendre pour l'avant-pied au sol, puis replanter le dessus
        // du pied arrière sur le banc (surfaces distinctes — le shift global de Squat3D ne suffit pas).
        val heelsUp = fault?.releases?.contains("talon") == true
        val down = if (heelsUp) floor - solved.leg(Side.RIGHT).ball.y else 0f
        val d = Vec3(0f, down, 0f)
        val pose = if (down == 0f) solved else {
            val shifted = solved.map { it + d }
            val l = shifted.leg(Side.LEFT)
            val up = Vec3(0f, -down, 0f)
            val ankleTarget = l.ankle + up
            val knee = IK3.twoBone(l.hip, ankleTarget, Bones.THIGH, Bones.SHANK).circle.toward(l.knee)
            val reached = knee + (ankleTarget - knee).normalized() * Bones.SHANK
            val corr = reached - ankleTarget
            val planted = Leg3(
                l.hip, knee, reached,
                l.heel + up + corr, l.ball + up + corr, l.toe + up + corr,
            )
            shifted.copy(legs = shifted.legs + (Side.LEFT to planted))
        }
        val grips = w.mapValues { it.value + d }
        val frontSupport = if (heelsUp) Solve3.FootSupport.BALL else Solve3.FootSupport.FLAT
        val contacts =
            Solve3.footOnSupport(pose, Side.RIGHT, floor, "au sol", frontSupport) +
                Solve3.footOnSupport(pose, Side.LEFT, top, "sur le banc", Solve3.FootSupport.DORSUM) +
                Solve3.wristsOn(pose, grips, "sur l'haltère")
        val loads = Side.entries.map { s ->
            val wr = pose.arm(s).wrist
            Prop3.Ball(Vec3(wr.x, wr.y + AuthoredWorld2027.DB_HEAD_R, wr.z), AuthoredWorld2027.DB_HEAD_R, Prop3.Role.LOAD)
        }
        return Frame3(pose, null, contacts, bodyShiftMm = (lift.y + down) * UNIT_MM, props = listOf(bench) + loads)
    }
}

// ─── db_step_up ──────────────────────────────────────────────────────────────

object DbStepUp3D : Motion3D {
    override val motion = DbStepUp
    private val feet = Solve3.Feet(half = 55f, toeOutDeg = 6f, split = true)
    private val handHalf = Body3D.SHOULDER_HALF + 34f
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND)
    override val settings = listOf(
        Setting3("box", "Marche", "Hauteur ≈ ${Solve3.cm(DbStepUp.BOX_H)}",
            "Pied porteur à plat sur la box ; jambe libre : sol → swing → box."),
        Setting3("load", "Charge", "Haltères (kg par main prescrits)",
            "Extension de la jambe d'appui sans élan du tronc."),
    )

    private val box: Prop3.Block by lazy {
        val halfH = DbStepUp.BOX_H / 2f
        val halfX = (DbStepUp.boxX1 - DbStepUp.boxX0) / 2f
        Prop3.Block(
            Vec3((DbStepUp.boxX0 + DbStepUp.boxX1) / 2f, DbStepUp.boxTop + halfH, 0f),
            Vec3.X * halfX, Vec3.DOWN * halfH, Vec3.Z * 160f, Prop3.Role.PAD,
        )
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val lift = Vec(0f, Solve3.legLift(base, feet) + 1.5f)
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wy = minOf(w2.y, Solve3.reachY(sh, w2.x, handHalf, above = false))
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * handHalf) }
        val kneePole = { s: Side, f: Vec3 ->
            Solve3.kneeFromProfile(base, feet)(s, f) + Vec3(4f, 3f, 0f)
        }
        var pose = Solve3.pose(base, lift, feet, w, hangElbow, kneePole)
        val floor = motion.floorY!!
        val top = DbStepUp.boxTop
        val drive0 = pose.leg(Side.RIGHT)
        val downBox = top - drive0.ball.y
        if (abs(downBox) in 0.05f..8f) {
            pose = pose.map { it + Vec3(0f, downBox, 0f) }
        }
        fun flatFoot(hip: Vec3, knee: Vec3, ankle: Vec3, footHint: Vec3): Leg3 {
            val fdir = Vec3(footHint.x, 0f, footHint.z).let { v ->
                val nrm = v.length; if (nrm < 1e-3f) Vec3(1f, 0f, 0f) else v * (1f / nrm)
            }
            val n = Vec3(0f, 1f, 0f)
            return Leg3(
                hip, knee, ankle,
                ankle + fdir * -Body3D.HEEL_BACK + n * Bones.ANKLE_HEIGHT,
                ankle + fdir * Body3D.BALL_FRONT + n * Bones.ANKLE_HEIGHT,
                ankle + fdir * Body3D.TOE_FRONT + n * (Bones.ANKLE_HEIGHT - Body3D.TOE_DROP),
            )
        }
        /**
         * Pied en swing : dorsiflexion ≈ 35° (Limits3 max 45°).
         * footDir = tibia tourné de 55° vers l'avant ; plante orientée vers +Y.
         */
        fun swingFootClamped(leg: Leg3): Leg3 {
            val shank = leg.knee - leg.ankle
            val shankN = if (shank.length < 1e-3f) Vec3(0f, -1f, 0f) else shank.normalized()
            val preferred = Vec3(leg.footDir.x, 0f, leg.footDir.z).let { v ->
                val nrm = v.length; if (nrm < 1e-3f) Vec3(1f, 0f, 0f) else v * (1f / nrm)
            }
            var axis = shankN cross preferred
            if (axis.length < 1e-4f) axis = Vec3(0f, 0f, if (leg.ankle.z >= 0f) 1f else -1f) else axis = axis.normalized()
            val ang = (55.0 * Math.PI / 180.0).toFloat()
            val cos = kotlin.math.cos(ang); val sin = kotlin.math.sin(ang)
            val fdir = (shankN * cos + (axis cross shankN) * sin + axis * (axis.dot(shankN) * (1f - cos))).normalized()
            var n = (axis cross fdir)
            if (n.length < 1e-4f) n = Vec3(0f, 1f, 0f) else n = n.normalized()
            if (n.y < 0f) n = n * -1f
            val ankle = leg.ankle
            return Leg3(
                leg.hip, leg.knee, ankle,
                ankle + fdir * -Body3D.HEEL_BACK + n * Bones.ANKLE_HEIGHT,
                ankle + fdir * Body3D.BALL_FRONT + n * Bones.ANKLE_HEIGHT,
                ankle + fdir * Body3D.TOE_FRONT + n * (Bones.ANKLE_HEIGHT - Body3D.TOE_DROP),
            )
        }
        fun plantTrailFlat(supportY: Float): Pose3D {
            val tr = pose.leg(Side.LEFT)
            val ankleTarget = Vec3(tr.ankle.x, supportY - Bones.ANKLE_HEIGHT, tr.ankle.z)
            val knee = IK3.twoBone(tr.hip, ankleTarget, Bones.THIGH, Bones.SHANK).circle.toward(tr.knee + Vec3(4f, 3f, 0f))
            val reached = knee + (ankleTarget - knee).normalized() * Bones.SHANK
            return pose.copy(legs = pose.legs + (Side.LEFT to flatFoot(tr.hip, knee, reached, tr.footDir)))
        }
        // Phases 2D (avant ease) : sol → swing → box. Plus fiable qu'un seuil sur Y.
        val wantFloor = phase < 0.30f
        val wantBox = phase >= 0.74f
        val trail0 = pose.leg(Side.LEFT)
        pose = when {
            wantFloor && abs(trail0.ball.y - floor) > 0.5f -> plantTrailFlat(floor)
            wantBox && abs(trail0.ball.y - top) > 0.5f -> plantTrailFlat(top)
            !wantFloor && !wantBox -> pose.copy(legs = pose.legs + (Side.LEFT to swingFootClamped(trail0)))
            else -> pose
        }
        fun trailContacts(): List<Invariants3.Contact> {
            val l = pose.leg(Side.LEFT)
            val flatBox = abs(l.ball.y - top) < 0.6f && abs(l.heel.y - top) < 0.6f
            val flatFloor = abs(l.ball.y - floor) < 0.6f && abs(l.heel.y - floor) < 0.6f
            return when {
                flatBox -> Solve3.footOnSupport(pose, Side.LEFT, top, "sur la box")
                flatFloor -> Solve3.footOnSupport(pose, Side.LEFT, floor, "au sol")
                else -> emptyList() // swing : pas de contact inventé
            }
        }
        fun driveContacts(): List<Invariants3.Contact> {
            val l = pose.leg(Side.RIGHT)
            return if (abs(l.ball.y - top) < 0.6f && abs(l.heel.y - top) < 0.6f)
                Solve3.footOnSupport(pose, Side.RIGHT, top, "sur la box") else emptyList()
        }
        val shift = if (abs(downBox) in 0.05f..8f) downBox else 0f
        val grips = w.mapValues { (_, v) -> v + Vec3(0f, shift, 0f) }
        val contacts = driveContacts() + trailContacts() + Solve3.wristsOn(pose, grips, "sur l'haltère")
        val loads = Side.entries.map { s ->
            val wr = pose.arm(s).wrist
            Prop3.Ball(Vec3(wr.x, wr.y + AuthoredWorld2027.DB_HEAD_R, wr.z), AuthoredWorld2027.DB_HEAD_R, Prop3.Role.LOAD)
        }
        return Frame3(pose, null, contacts, bodyShiftMm = (lift.y + shift) * UNIT_MM, props = listOf(box) + loads)
    }
}

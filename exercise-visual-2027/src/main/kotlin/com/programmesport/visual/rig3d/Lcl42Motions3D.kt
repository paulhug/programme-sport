package com.programmesport.visual.rig3d

import com.programmesport.visual.AuthoredWorld2027
import com.programmesport.visual.BulgarianSplit
import com.programmesport.visual.DbStepUp
import com.programmesport.visual.DeadHang
import com.programmesport.visual.Farmer
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import kotlin.math.roundToInt

/**
 * Gréements 3D L-CL-42 (candidats hors Motions3D.ALL).
 *
 * - dead_hang : suspension isométrique (pieds libres, mains sur barre fixe).
 * - farmer : port bilatéral + un pas illustratif (split quand écart > seuil) — **pas** un cycle de marche.
 * - bulgarian_split : pied avant au sol, dessus du pied arrière sur le banc.
 * - db_step_up : pied porteur sur la box ; pied libre sol → box (contacts phase-dépendants).
 *
 * SYNTHESIS_UNREVIEWED — admission = Codex.
 */

private val hangElbow = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(-t.front) }
private val standingFeet = Solve3.Feet(half = 95f, toeOutDeg = 10f)
private val narrowFreeFeet = Solve3.Feet(half = 30f, toeOutDeg = 6f, free = true)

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

// ─── farmer ──────────────────────────────────────────────────────────────────

object Farmer3D : Motion3D {
    override val motion = Farmer
    private val handHalf = Body3D.SHOULDER_HALF + 34f
    /**
     * 3D = posture de port debout (pieds symétriques). Le pas illustratif reste en 2D :
     * le gréement 3D ne simule pas une marche (contacts instables au milieu du pas).
     */
    override val settings = listOf(
        Setting3("load", "Charge", "Un haltère par main (kg prescrits)",
            "Bras allongés le long du corps ; charge issue de la prescription uniquement."),
        Setting3("stance", "Appui", "Pieds ${Solve3.cm(standingFeet.half * 2)}, pointes ${standingFeet.toeOutDeg.roundToInt()}°",
            "Posture de port ; le pas illustratif se lit sur le profil 2D, pas en 3D."),
    )

    /** Toujours la posture debout : le pas illustratif n'est pas porté en 3D. */
    override fun base(phase: Float, fault: Fault3?): Pose =
        fault?.sagittal?.let { motion.sagittalFault(it, 0f) } ?: motion.sagittal(0f)

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val feet = standingFeet
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wy = minOf(w2.y, Solve3.reachY(sh, w2.x, handHalf, above = false))
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * handHalf) }
        val pose = Solve3.pose(base, lift, feet, w, hangElbow)
        val loads = Side.entries.map { s ->
            val wr = pose.arm(s).wrist
            Prop3.Ball(Vec3(wr.x, wr.y + AuthoredWorld2027.DB_HEAD_R, wr.z), AuthoredWorld2027.DB_HEAD_R, Prop3.Role.LOAD)
        }
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "sur l'haltère") + Solve3.feetOnFloor(pose, motion.floorY!!),
            bodyShiftMm = lift.y * UNIT_MM, props = loads)
    }
}

// ─── bulgarian_split ─────────────────────────────────────────────────────────

object BulgarianSplit3D : Motion3D {
    override val motion = BulgarianSplit
    private val feet = Solve3.Feet(half = 60f, toeOutDeg = 6f, split = true)
    private val handHalf = Body3D.SHOULDER_HALF + 34f
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND)
    override val settings = listOf(
        Setting3("stance", "Appuis", "Pied avant au sol, dessus du pied arrière sur le banc",
            "Écart avant–banc ≈ ${Solve3.cm(kotlin.math.abs(720f - 220f))} ; genou avant dans l'axe du pied."),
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
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wy = minOf(w2.y, Solve3.reachY(sh, w2.x, handHalf, above = false))
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * handHalf) }
        val pose = Solve3.pose(base, lift, feet, w, hangElbow, Solve3.kneeFromProfile(base, feet))
        val floor = motion.floorY!!
        val front = pose.leg(Side.RIGHT)
        val back = pose.leg(Side.LEFT)
        val top = BulgarianSplit.benchTop
        // Pied avant à plat au sol ; dessus du pied arrière sur le banc (pas le sol).
        val contacts = listOf(
            Invariants3.Contact("talon droit au sol", front.heel, Vec3(front.heel.x, floor, front.heel.z)),
            Invariants3.Contact("avant-pied droit au sol", front.ball, Vec3(front.ball.x, floor, front.ball.z)),
            Invariants3.Contact("dessus du pied gauche sur le banc", back.ball, Vec3(back.ball.x, top, back.ball.z)),
        ) + Solve3.wristsOn(pose, w, "sur l'haltère")
        val loads = Side.entries.map { s ->
            val wr = pose.arm(s).wrist
            Prop3.Ball(Vec3(wr.x, wr.y + AuthoredWorld2027.DB_HEAD_R, wr.z), AuthoredWorld2027.DB_HEAD_R, Prop3.Role.LOAD)
        }
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM, props = listOf(bench) + loads)
    }
}

// ─── db_step_up ──────────────────────────────────────────────────────────────

object DbStepUp3D : Motion3D {
    override val motion = DbStepUp
    private val feet = Solve3.Feet(half = 55f, toeOutDeg = 8f, split = true)
    private val handHalf = Body3D.SHOULDER_HALF + 34f
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND)
    override val settings = listOf(
        Setting3("box", "Marche", "Hauteur ≈ ${Solve3.cm(DbStepUp.BOX_H)}",
            "Tout le pied porteur sur la box ; pas de contact inventé hors moteur."),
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
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wy = minOf(w2.y, Solve3.reachY(sh, w2.x, handHalf, above = false))
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * handHalf) }
        val pose = Solve3.pose(base, lift, feet, w, hangElbow, Solve3.kneeFromProfile(base, feet))
        val floor = motion.floorY!!
        val top = DbStepUp.boxTop
        val drive = pose.leg(Side.RIGHT) // near = pied porteur
        val trail = pose.leg(Side.LEFT)
        // Pied porteur toujours sur la box ; pied libre : sol puis box (seuil ≈ mi-montée).
        val trailOnBox = phase >= 0.55f
        val contacts = listOf(
            Invariants3.Contact("talon droit sur la box", drive.heel, Vec3(drive.heel.x, top, drive.heel.z)),
            Invariants3.Contact("avant-pied droit sur la box", drive.ball, Vec3(drive.ball.x, top, drive.ball.z)),
        ) + if (trailOnBox) {
            listOf(
                Invariants3.Contact("talon gauche sur la box", trail.heel, Vec3(trail.heel.x, top, trail.heel.z)),
                Invariants3.Contact("avant-pied gauche sur la box", trail.ball, Vec3(trail.ball.x, top, trail.ball.z)),
            )
        } else {
            listOf(
                Invariants3.Contact("talon gauche au sol", trail.heel, Vec3(trail.heel.x, floor, trail.heel.z)),
                Invariants3.Contact("avant-pied gauche au sol", trail.ball, Vec3(trail.ball.x, floor, trail.ball.z)),
            )
        } + Solve3.wristsOn(pose, w, "sur l'haltère")
        val loads = Side.entries.map { s ->
            val wr = pose.arm(s).wrist
            Prop3.Ball(Vec3(wr.x, wr.y + AuthoredWorld2027.DB_HEAD_R, wr.z), AuthoredWorld2027.DB_HEAD_R, Prop3.Role.LOAD)
        }
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM, props = listOf(box) + loads)
    }
}

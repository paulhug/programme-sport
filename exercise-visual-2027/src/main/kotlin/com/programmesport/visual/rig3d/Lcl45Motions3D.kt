package com.programmesport.visual.rig3d

import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.SledKit2027
import com.programmesport.visual.SledPull
import com.programmesport.visual.SledPush
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import kotlin.math.abs

/**
 * Gréements 3D L-CL-45 — traîneau poussé / tiré (candidats hors Motions3D.ALL).
 *
 * Primitive critique vs rejet L-CL-44 : **pas** [hangElbow] (bras overhead).
 * Coudes de poussée sous les poignets / vers le sol ; poignets ancrés aux montants.
 *
 * SYNTHESIS_UNREVIEWED — admission = Codex.
 */

/** Coude légèrement sous la droite épaule–poignet — bras quasi tendus (≠ hangElbow overhead). */
private val pushElbow = Solve3.ElbowRule { s, reach, sh, w, t ->
    val mid = (sh + w) * 0.5f + Vec3.DOWN * 28f + t.right * (10f * s.sign)
    reach.circle.argmin { it.distanceTo(mid) }
}

/** Coude bas pour traction corde (bras qui ramène). */
private val pullElbow = Solve3.ElbowRule { s, reach, _, _, t ->
    reach.circle.toward(Vec3.DOWN * 0.85f + t.front * 0.35f + t.right * (0.2f * s.sign))
}

private val walkFeet = Solve3.Feet(half = 60f, toeOutDeg = 6f, split = true)
private val stanceFeet = Solve3.Feet(half = 90f, toeOutDeg = 8f)

// ─── sled_push ───────────────────────────────────────────────────────────────

object SledPush3D : Motion3D {
    override val motion = SledPush
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND)
    private val handleHalf = SledKit2027.POST_HALF
    override val settings = listOf(
        Setting3("sled", "Traîneau", "Châssis + montants hauts ≈ ${Solve3.cm(SledKit2027.HANDLE_H)}",
            "Poussée sur montants — distinct d'une machine guidée ou d'une box."),
        Setting3("gait", "Pas", "Pas courts alternés, traîneau avance avec le corps",
            "Mains fixes sur les poignées ; appuis sol alternés (motif farmer)."),
        Setting3("load", "Charge", "Disques sur le plateau (kg prescrits)",
            "Jamais inventés dans l'illustration ; prescription de séance uniquement."),
    )

    /** Props du traîneau à une phase : châssis, montants, charge — liés à [SledPush.noseX]. */
    private fun sledProps(phase: Float): List<Prop3> {
        val floor = motion.floorY!!
        val nose = SledPush.noseX(phase)
        val x0 = nose - SledKit2027.CHASSIS_LEN
        val midX = (x0 + nose) / 2f
        val chassisTop = floor - SledKit2027.CHASSIS_H
        val halfLen = SledKit2027.CHASSIS_LEN / 2f
        val halfH = SledKit2027.CHASSIS_H / 2f
        val halfZ = handleHalf + 20f
        val chassis = Prop3.Block(
            Vec3(midX, chassisTop + halfH, 0f),
            Vec3.X * halfLen, Vec3.DOWN * halfH, Vec3.Z * halfZ, Prop3.Role.FRAME,
        )
        val loadHalfH = SledKit2027.LOAD_H / 2f
        val load = Prop3.Block(
            Vec3(midX, chassisTop - loadHalfH, 0f),
            Vec3.X * (SledKit2027.LOAD_W / 2f), Vec3.DOWN * loadHalfH, Vec3.Z * 70f, Prop3.Role.LOAD,
        )
        val handleY = floor - SledKit2027.HANDLE_H
        val posts = listOf(-1f, 1f).map { s ->
            Prop3.Rod(
                Vec3(x0 + 16f, floor - 8f, s * handleHalf),
                Vec3(x0 + 16f, handleY, s * handleHalf),
                9f, Prop3.Role.FRAME,
            )
        }
        val crossbar = Prop3.Rod(
            Vec3(x0 + 16f, handleY + 6f, -handleHalf),
            Vec3(x0 + 16f, handleY + 6f, handleHalf),
            8f, Prop3.Role.FRAME,
        )
        return listOf(chassis, load) + posts + listOf(crossbar)
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val handle = SledPush.handleOf(phase)
        val feet = walkFeet
        val lift = Vec(0f, Solve3.legLift(base, feet) + 2.5f)
        // Poignets aux montants (handleOf) — pas de plafond shoulder+40 (ça collait les mains aux épaules).
        val wx = handle.x + lift.x
        val wy = handle.y + lift.y
        val w = Side.entries.associateWith { s -> Vec3(wx, wy, s.sign * handleHalf) }
        val pose = Solve3.pose(base, lift, feet, w, pushElbow, Solve3.kneeFromProfile(base, feet))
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
        val contacts = sideContacts(Side.RIGHT) + sideContacts(Side.LEFT) +
            Solve3.wristsOn(pose, w, "sur le montant")
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM, props = sledProps(phase))
    }
}

// ─── sled_pull ───────────────────────────────────────────────────────────────

object SledPull3D : Motion3D {
    override val motion = SledPull
    override val mirrored = setOf(JointKind.HIP, JointKind.KNEE, JointKind.ANKLE) // bras asymétriques
    override val settings = listOf(
        Setting3("variant", "Variante", "Traction à la corde hand-over-hand",
            "Distinct d'une marche arrière aux poignées ou d'un tirage vertical."),
        Setting3("rope", "Corde", "Attache basse → mains → mou derrière",
            "Longueur de segments cohérente ; la corde ne traverse pas le corps."),
        Setting3("load", "Charge", "Disques sur le plateau (kg prescrits)",
            "Jamais inventés dans l'illustration."),
    )

    private fun sledProps(phase: Float, pose: Pose3D): List<Prop3> {
        val floor = motion.floorY!!
        val nose = SledPull.noseX(phase)
        val x0 = nose - SledKit2027.CHASSIS_LEN
        val midX = (x0 + nose) / 2f
        val chassisTop = floor - SledKit2027.CHASSIS_H
        val halfLen = SledKit2027.CHASSIS_LEN / 2f
        val halfH = SledKit2027.CHASSIS_H / 2f
        val chassis = Prop3.Block(
            Vec3(midX, chassisTop + halfH, 0f),
            Vec3.X * halfLen, Vec3.DOWN * halfH, Vec3.Z * 110f, Prop3.Role.FRAME,
        )
        val loadHalfH = SledKit2027.LOAD_H / 2f
        val load = Prop3.Block(
            Vec3(midX, chassisTop - loadHalfH, 0f),
            Vec3.X * (SledKit2027.LOAD_W / 2f), Vec3.DOWN * loadHalfH, Vec3.Z * 70f, Prop3.Role.LOAD,
        )
        val hitch = SledPull.hitch(phase)
        val hitch3 = Vec3(hitch.x, hitch.y, 0f)
        val wrL = pose.arm(Side.LEFT).wrist
        val wrR = pose.arm(Side.RIGHT).wrist
        // Corde : hitch → main la plus avancée → main ramenée → mou derrière (hors pieds).
        val lead = if (wrR.x >= wrL.x) wrR else wrL
        val trail = if (wrR.x >= wrL.x) wrL else wrR
        val slack = Vec3(pose.pelvis.x - 160f, floor - 6f, 0f)
        val rope1 = Prop3.Rod(hitch3, lead, 4f, Prop3.Role.CABLE)
        val rope2 = Prop3.Rod(lead, trail, 4f, Prop3.Role.CABLE)
        val rope3 = Prop3.Rod(trail, slack, 4f, Prop3.Role.CABLE)
        return listOf(chassis, load, rope1, rope2, rope3)
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val feet = stanceFeet
        val lift = Vec(0f, Solve3.legLift(base, feet) + 2f)
        val wNear = base.wrist(Near.NEAR) + lift
        val wFar = base.wrist(Near.FAR) - base.farShift + lift
        // Largeur de prise corde (mains pas trop écartées).
        val w = mapOf(
            Side.RIGHT to Vec3(wNear.x, wNear.y, 35f),
            Side.LEFT to Vec3(wFar.x, wFar.y, -35f),
        )
        val pose = Solve3.pose(base, lift, feet, w, pullElbow, Solve3.kneeFromProfile(base, feet))
        val contacts = Solve3.feetOnFloor(pose, floor) + Solve3.wristsOn(pose, w, "sur la corde")
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM, props = sledProps(phase, pose))
    }
}

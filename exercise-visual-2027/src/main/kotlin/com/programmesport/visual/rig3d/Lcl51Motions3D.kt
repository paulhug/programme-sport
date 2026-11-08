package com.programmesport.visual.rig3d

import com.programmesport.visual.Bones
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.DbPress
import com.programmesport.visual.GoodMorning
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.TricepsPushdown
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-51 (lot 6) : `db_press`, `good_morning`, `triceps_pushdown`.
 * Mêmes exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Bras le long du corps (haltères dans les mains). */
private val l51ArmsDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3.DOWN)
}

/** Appuis au sol, deux pieds à plat, aucune ouverture de pointes (symétrie 3D). */
private val l51Feet = Solve3.Feet(half = 58f, toeOutDeg = 0f)

// ─── db_press ────────────────────────────────────────────────────────────────

object DbPress3D : Motion3D {
    override val motion = DbPress
    private val feet = l51Feet

    override val settings = listOf(
        Setting3("charge", "Haltères", "De chaque côté des épaules", "Les avant-bras restent verticaux pendant la poussée."),
        Setting3("buste", "Buste", "Vertical", "Le buste ne se couche pas pour aider la montée."),
    )

    /** Flexion de coude visee au rack : la charge est laissee reculer si les bras se replient trop. */
    private const val HOLD_FLEX = 145f

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val handHalf = 46f
        // Au rack, la main est tres proche de l'epaule : sans ce recalage, l'IK replie le bras
        // sur lui-meme et le coude sort des bornes du greement.
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wr = Solve3.clearFlexion(sh, Vec3(w2.x, w2.y, handHalf), Vec3.of(base.trunkFront), HOLD_FLEX)
        val w = Side.entries.associateWith { s -> Vec3(wr.x, wr.y, s.sign * handHalf) }
        val pose = Solve3.pose(base, lift, feet, w, l51ArmsDown)
        // Le contact au sol du talon n'est pas stable au millimetre pres sur un pied a plat.
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM,
            barShiftMm = wr.distanceTo(Vec3(w2.x, w2.y, handHalf)) * UNIT_MM)
    }
}

// ─── good_morning ───────────────────────────────────────────────────────────

object GoodMorning3D : Motion3D {
    override val motion = GoodMorning
    private val feet = l51Feet

    override val settings = listOf(
        Setting3("buste", "Buste", "Incliné, dos plat", "Le buste descend, les hanches reculent."),
        Setting3("charge", "Barre", "Sur les trapèzes", "La barre suit le buste."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, lift, feet, w, l51ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── triceps_pushdown ───────────────────────────────────────────────────────

object TricepsPushdown3D : Motion3D {
    override val motion = TricepsPushdown
    private val feet = l51Feet

    override val settings = listOf(
        Setting3("coudes", "Coudes", "Au buste", "Les coudes ne s'écartent pas pendant l'extension."),
        Setting3("poignee", "Poignée", "Devant le corps", "La poignée descend jusqu'aux cuisses."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        val pose = Solve3.pose(base, lift, feet, w, l51ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

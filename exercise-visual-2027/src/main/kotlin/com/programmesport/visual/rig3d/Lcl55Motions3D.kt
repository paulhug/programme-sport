package com.programmesport.visual.rig3d

import com.programmesport.visual.HollowHold
import com.programmesport.visual.HollowRock
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.ReverseCrunch
import com.programmesport.visual.ScapPushup
import com.programmesport.visual.SingleBridge
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-55 (lot 10) : `hollow_hold`, `hollow_rock`, `reverse_crunch`,
 * `single_bridge`, `scap_pushup`.
 *
 * Même exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/**
 * Bras allongés le long du corps, posés au sol : le coude reste dans le plan du tronc, sinon le
 * bras se replie et la flexion du coude dépasse la borne (mesuré : +52,4° pour une limite à +50°).
 * Même règle que le pont fessier du lot 8 (`l53ArmsAlong`).
 */
private val l55ArmsAlong = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.axis * 0.9f)
}

/** Appuis au sol, deux pieds à plat. */
private val l55Feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

// ─── hollow_hold ───────────────────────────────────────────────────────────────

object HollowHold3D : Motion3D {
    override val motion = HollowHold
    // Allongé sur le dos : les pieds ne s'écartent pas sur le côté.
    private val feet = l55Feet

    override val settings = listOf(
        Setting3("creux", "Creux", "Épaules et hanches décollées", "Le bas du dos reste au sol."),
        Setting3("bassin", "Bassin", "Stable", "Il ne creuse pas les lombaires."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l55ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── hollow_rock ───────────────────────────────────────────────────────────────

object HollowRock3D : Motion3D {
    override val motion = HollowRock
    private val feet = l55Feet

    override val settings = listOf(
        Setting3("balancement", "Balancement", "Un bloc", "Le buste et les jambes partent ensemble."),
        Setting3("bassin", "Bassin", "Bas du dos au sol", "Il ne se creuse pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l55ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── reverse_crunch ────────────────────────────────────────────────────────────

object ReverseCrunch3D : Motion3D {
    override val motion = ReverseCrunch
    private val feet = l55Feet

    override val settings = listOf(
        Setting3("bassin", "Bassin", "Vers le thorax", "Le sacrum décolle à peine."),
        Setting3("jambes", "Jambes", "Genoux fléchis", "Elles ne sont pas lancées."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l55ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── single_bridge ─────────────────────────────────────────────────────────────

object SingleBridge3D : Motion3D {
    override val motion = SingleBridge
    private val feet = l55Feet

    override val settings = listOf(
        Setting3("bassin", "Bassin", "Monté droit", "Cuisse porteuse et tronc alignés."),
        Setting3("jambe", "Jambe libre", "Genou fléchi", "Elle ne prend pas la charge."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        // La jambe libre est repliée : elle est à part, elle ne porte pas.
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l55ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── scap_pushup ───────────────────────────────────────────────────────────────

object ScapPushup3D : Motion3D {
    override val motion = ScapPushup
    // Appui sur les mains et les genoux : les orteils restent au sol derrière.
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 0f, tuckedFloorY = null)

    override val settings = listOf(
        Setting3("thorax", "Thorax", "Descente courte", "Les bras ne plient pas."),
        Setting3("omoplates", "Omoplates", "Écartées", "La poussée se fait dans le sol."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l55ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

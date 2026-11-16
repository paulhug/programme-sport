package com.programmesport.visual.rig3d

import com.programmesport.visual.ArchHold
import com.programmesport.visual.BroadJump
import com.programmesport.visual.BurpeeStep
import com.programmesport.visual.ChestBar
import com.programmesport.visual.Crunch
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-54 (lot 9) : `arch_hold`, `broad_jump`, `burpee_step`, `chest_bar`, `crunch`.
 * Mêmes exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Bras le long du corps. */
private val l54ArmsDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3.DOWN)
}

/** Appuis au sol, deux pieds à plat. */
private val l54Feet = Solve3.Feet(half = 70f, toeOutDeg = 8f)

/** Bras vers le plafond (insecte mort, crunch) : le coude reste au-dessus de l'épaule. */
private val l54ArmsUp = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3.UP)
}

// ─── arch_hold ───────────────────────────────────────────────────────────────

object ArchHold3D : Motion3D {
    override val motion = ArchHold
    // Allongé sur le ventre : les deux bras et les deux cuisses se lèvent ensemble.
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

    override val settings = listOf(
        Setting3("membres", "Membres", "Bras et cuisses décollés", "Le buste reste posé au sol."),
        Setting3("dos", "Bas du dos", "Plat", "Pas de cambrure au sommet."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        // Le genou 3D est repris du profil : le pôle par défaut le sortirait du plan.
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l54ArmsUp, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── broad_jump ──────────────────────────────────────────────────────────────

object BroadJump3D : Motion3D {
    override val motion = BroadJump
    private val feet = l54Feet

    override val settings = listOf(
        Setting3("vol", "Vol", "Pieds hors sol", "Le corps projette vers l'avant."),
        Setting3("reception", "Réception", "Deux pieds", "Hanches et genoux amortissent."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 52f) }
        val pose = Solve3.pose(base, lift, feet, w, l54ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── burpee_step ─────────────────────────────────────────────────────────────

object BurpeeStep3D : Motion3D {
    override val motion = BurpeeStep
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 6f)

    override val settings = listOf(
        Setting3("planche", "Planche", "Corps gainé", "Les mains et les orteils ne bougent plus."),
        Setting3("appuis", "Appuis", "Mains plantées", "Les pieds reviennent un par un."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l54ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── chest_bar ───────────────────────────────────────────────────────────────

object ChestBar3D : Motion3D {
    override val motion = ChestBar
    private val feet = Solve3.Feet(half = 60f, toeOutDeg = 8f, free = true)
    // La traction est symétrique : les deux bras montent à la même hauteur.
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST)
    /**
     * Demi-écart des mains : 92 u, soit la largeur des épaules — l'écart main–épaule est donc nul.
     * Contrainte géométrique : les mains sont sur la barre et les bras sont **tendus** en
     * suspension, donc la distance 3D main–épaule doit valoir exactement la longueur des deux os
     * (300 u). Un écart latéral la ferait dépasser (os alongué) ou casserait le coude de 36 mm au
     * lieu d'un bras tendu.
     */
    private const val GRIP_HALF = 92f

    override val settings = listOf(
        Setting3("traction", "Traction", "Coudes vers le bas", "La poitrine approche la barre."),
        Setting3("tete", "Tête", "En arrière de la barre", "Le menton ne projette pas."),
        Setting3("prise", "Prise", "Pronation confortable", "Mains écartées à la largeur des épaules."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * GRIP_HALF) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l54ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── crunch ──────────────────────────────────────────────────────────────────

object Crunch3D : Motion3D {
    override val motion = Crunch
    // Allongé sur le dos : les pieds ne s'écartent pas sur le côté.
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

    override val settings = listOf(
        Setting3("cotes", "Côtes", "Vers le bassin", "Seules les épaules décollent."),
        Setting3("bassin", "Bassin", "Au sol", "Il ne monte pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l54ArmsUp, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

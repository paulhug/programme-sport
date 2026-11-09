package com.programmesport.visual.rig3d

import com.programmesport.visual.Bridge
import com.programmesport.visual.KbSwing
import com.programmesport.visual.DeadBug
import com.programmesport.visual.HipStretch
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.SitStand
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-53 (lot 8) : `hip_stretch`, `dead_bug`, `bridge`, `sit_stand`, `kb_swing`.
 * Mêmes exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Bras le long du corps. */
private val l53ArmsDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3.DOWN)
}

/**
 * Bras qui portent une charge devant le corps (balancement de kettlebell) : le coude part vers
 * l'arrière et le bas, sinon les coudes se replient et la flexion du coude dépasse la borne.
 */
private val l53ArmsBack = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.front * 0.75f + Vec3.DOWN * 0.55f)
}

/**
 * Bras vers le plafond (insecte mort) : le coude reste au-dessus de l'épaule, bras quasi tendu.
 */
private val l53ArmsUp = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3.UP)
}

/**
 * Bras allongés le long du corps, posés au sol (pont fessier) : le coude reste dans le plan du
 * tronc, sinon le bras se replie et la flexion du coude dépasse la borne.
 */
private val l53ArmsAlong = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.axis * 0.9f)
}

/** Appuis au sol, deux pieds à plat. */
private val l53Feet = Solve3.Feet(half = 70f, toeOutDeg = 8f)

// ─── kb_swing ────────────────────────────────────────────────────────────────

object KbSwing3D : Motion3D {
    override val motion = KbSwing
    private val feet = l53Feet

    override val settings = listOf(
        Setting3("hanche", "Hanche", "S'incline puis se redresse", "La charge monte quand les hanches se redressent."),
        Setting3("dos", "Dos", "Plat", "Le bas du dos ne s'arrondit pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        // La charge est tenue à deux mains : les poignets sont côte à côte, devant le corps.
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 22f) }
        val pose = Solve3.pose(base, lift, feet, w, l53ArmsBack)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── hip_stretch ─────────────────────────────────────────────────────────────

object HipStretch3D : Motion3D {
    override val motion = HipStretch
    private val feet = Solve3.Feet(half = 80f, toeOutDeg = 8f, split = true)
    // La fente est asymétrique : seules les articulations du haut du corps restent symétriques.
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST)

    override val settings = listOf(
        Setting3("bassin", "Bassin", "Avance", "Le bassin pousse en avant, le buste reste droit."),
        Setting3("jambe", "Jambe arrière", "Tendue", "Le talon reste au sol."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 46f) }
        val pose = Solve3.pose(base, lift, feet, w, l53ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── dead_bug ────────────────────────────────────────────────────────────────

object DeadBug3D : Motion3D {
    override val motion = DeadBug
    // Allongé sur le dos : les pieds ne s'écartent pas sur le côté (toeOut 0), sinon le genou 3D
    // sort du plan de profil et la flexion dorsale de cheville est faussée.
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)
    // Le membre qui monte est du côté opposé : le bas du corps n'est pas symétrique.
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST)

    override val settings = listOf(
        Setting3("dos", "Bas du dos", "Plaqué au sol", "Le bassin ne décolle pas."),
        Setting3("membres", "Membres", "Opposés", "Bras et jambe montent en alternance."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l53ArmsUp, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── bridge ──────────────────────────────────────────────────────────────────

object Bridge3D : Motion3D {
    override val motion = Bridge
    // Même raison que `dead_bug` : allongé sur le dos, les pieds restent dans le plan.
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

    override val settings = listOf(
        Setting3("bassin", "Bassin", "Monte", "La poussée vient des talons."),
        Setting3("dos", "Bas du dos", "Au sol", "Les épaules ne décollent pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l53ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── sit_stand ───────────────────────────────────────────────────────────────

object SitStand3D : Motion3D {
    override val motion = SitStand
    private val feet = l53Feet

    override val settings = listOf(
        Setting3("banc", "Banc", "Stable", "Les pieds restent à plat au sol."),
        Setting3("buste", "Buste", "Redressé en haut", "Le buste finit vertical."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 46f) }
        val pose = Solve3.pose(base, lift, feet, w, l53ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

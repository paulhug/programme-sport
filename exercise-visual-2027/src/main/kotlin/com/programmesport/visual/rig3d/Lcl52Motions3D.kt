package com.programmesport.visual.rig3d

import com.programmesport.visual.Ankle
import com.programmesport.visual.Breathing
import com.programmesport.visual.CatCow
import com.programmesport.visual.LegSwing
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import com.programmesport.visual.WallSlide

/**
 * Gréements 3D L-CL-52 (lot 7) : `ankle`, `breathing`, `wall_slide`, `hip90`, `cat_cow`.
 * Mêmes exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Bras le long du corps. */
private val l52ArmsDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3.DOWN)
}

/** Appuis au sol, deux pieds à plat. */
private val l52Feet = Solve3.Feet(half = 70f, toeOutDeg = 8f)

// ─── ankle ───────────────────────────────────────────────────────────────────

object Ankle3D : Motion3D {
    override val motion = Ankle
    private val feet = l52Feet
    // La fente est asymétrique : seules les articulations du haut du corps restent symétriques.
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST)

    override val settings = listOf(
        Setting3("pied", "Pied d'avant", "À plat, talon au sol", "Le genou avance, le talon ne se lève pas."),
        Setting3("buste", "Buste", "Vertical", "Le corps ne s'appuie pas sur le mur."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 46f) }
        val pose = Solve3.pose(base, lift, feet, w, l52ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── breathing ───────────────────────────────────────────────────────────────

object Breathing3D : Motion3D {
    override val motion = Breathing
    private val feet = l52Feet

    override val settings = listOf(
        Setting3("souffle", "Souffle", "Lent et libre", "Le buste se soulève d'un doigt, rien d'autre ne bouge."),
        Setting3("epaules", "Épaules", "Lourdes", "Elles ne montent pas avec le souffle."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 60f) }
        val pose = Solve3.pose(base, lift, feet, w, l52ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── wall_slide ──────────────────────────────────────────────────────────────

object WallSlide3D : Motion3D {
    override val motion = WallSlide
    private val feet = l52Feet

    override val settings = listOf(
        Setting3("bras", "Bras", "Coudes fixes", "Les mains remontent le long du mur."),
        Setting3("dos", "Dos", "Neutre", "Les lombaires ne se creusent pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        // Le coude part vers l'avant du buste : les mains montent le long du mur, derrière le dos.
        val elbowsFront = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(t.front) }
        val pose = Solve3.pose(base, lift, feet, w, elbowsFront)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── leg_swing ───────────────────────────────────────────────────────────────

object LegSwing3D : Motion3D {
    override val motion = LegSwing
    private val feet = l52Feet
    // La jambe libre balaie : l'appui n'est pas symétrique de l'autre côté.
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST)

    override val settings = listOf(
        Setting3("hanche", "Hanche", "Balance avant-arrière", "La jambe libre balaie, le bassin reste en place."),
        Setting3("appui", "Appui", "Une main", "L'autre main reste le long du corps."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 46f) }
        val pose = Solve3.pose(base, lift, feet, w, l52ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── cat_cow ─────────────────────────────────────────────────────────────────

object CatCow3D : Motion3D {
    override val motion = CatCow
    private val feet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, tuckedFloorY = CatCow.floorY)
    // Le dos se courbe : la symétrie gauche/droite tient, le mouvement est dans le plan sagittal.
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST)

    override val settings = listOf(
        Setting3("dos", "Dos", "Arrondi puis creusé", "Les quatre appuis ne bougent pas."),
        Setting3("nuque", "Nuque", "Dans l'axe", "La tête ne se lève pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l52ArmsDown)
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

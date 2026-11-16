package com.programmesport.visual.rig3d

import com.programmesport.visual.CalfSeated
import com.programmesport.visual.DbBench
import com.programmesport.visual.DbRow
import com.programmesport.visual.HollowTuck
import com.programmesport.visual.MountainClimber
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-56 (lot 11) : `db_bench`, `hollow_tuck`, `mountain_climber`, `calf_seated`,
 * `db_row`.
 *
 * Même exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/**
 * Coudes le long du corps, vers les hanches (règle de la pompe scapulaire du lot 10) : sinon le
 * bras se replie et la flexion du coude dépasse la borne.
 */
private val l56ArmsAlong = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.axis * 0.9f)
}

/** Appuis au sol, deux pieds à plat. */
private val l56Feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

// ─── db_bench ────────────────────────────────────────────────────────────────

object DbBench3D : Motion3D {
    override val motion = DbBench
    private val feet = l56Feet

    override val settings = listOf(
        Setting3("banc", "Banc", "Fesses en contact", "Les fesses ne quittent pas le banc."),
        Setting3("coudes", "Coudes", "Vers les hanches", "Ils ne s'écartent pas sur le côté."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        // Les deux mains sont à la largeur des épaules : les poignets sont écartés en profondeur.
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 70f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l56ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── hollow_tuck ─────────────────────────────────────────────────────────────

object HollowTuck3D : Motion3D {
    override val motion = HollowTuck
    // Les jambes sont repliées en l'air : les chevilles suivent les jambes.
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 0f, free = true)

    override val settings = listOf(
        Setting3("cotes", "Côtes", "Vers le bassin", "Seules les épaules décollent."),
        Setting3("bas_du_dos", "Bas du dos", "Au sol", "Il ne se creuse pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l56ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── mountain_climber ────────────────────────────────────────────────────────

object MountainClimber3D : Motion3D {
    override val motion = MountainClimber
    // Unilatéral : une jambe avance pendant que l'autre reste tendue en arrière. Les bras, eux,
    // restent symétriques (les deux mains sont plantées).
    override val mirrored = setOf(
        JointKind.PELVIS, JointKind.NECK, JointKind.HEAD,
        JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND,
    )
    // Appui sur les mains et les orteils : les orteils restent au sol derrière.
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

    override val settings = listOf(
        Setting3("bassin", "Bassin", "À plat", "Il ne monte pas à chaque genou."),
        Setting3("genou", "Genou", "Vers l'avant", "Le tronc ne tourne pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l56ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── calf_seated ─────────────────────────────────────────────────────────────

object CalfSeated3D : Motion3D {
    override val motion = CalfSeated
    private val feet = l56Feet

    override val settings = listOf(
        Setting3("talons", "Talons", "Levés puis reposés", "Sans rebond."),
        Setting3("buste", "Buste", "Droit", "Il ne se couche pas en arrière."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 60f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l56ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── db_row ──────────────────────────────────────────────────────────────────

object DbRow3D : Motion3D {
    override val motion = DbRow
    // Unilatéral : un bras tire l'haltère, l'autre s'appuie sur le banc. Les jambes et le buste
    // restent symétriques.
    override val mirrored = setOf(
        JointKind.PELVIS, JointKind.NECK, JointKind.HEAD,
        JointKind.HIP, JointKind.KNEE, JointKind.ANKLE, JointKind.HEEL, JointKind.TOE,
    )
    private val feet = l56Feet

    override val settings = listOf(
        Setting3("dos", "Dos", "Plat", "Il ne tourne pas pendant le tirage."),
        Setting3("appui", "Appui", "Stable", "La main d'appui ne glisse pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        // La main d'appui (côté lointain) est sur le banc, l'autre tient l'haltère.
        val w: Map<Side, Vec3> = Side.entries.associateWith { s ->
            if (s == Side.LEFT) {
                val f = base.wrist(Near.FAR)
                Vec3(f.x, f.y, -70f)
            } else {
                Vec3(w2.x, w2.y, 70f)
            }
        }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l56ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

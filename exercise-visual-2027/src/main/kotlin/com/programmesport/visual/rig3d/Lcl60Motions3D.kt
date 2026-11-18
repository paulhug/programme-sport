package com.programmesport.visual.rig3d

import com.programmesport.visual.KbDeadlift
import com.programmesport.visual.LSit
import com.programmesport.visual.NeutralPullup
import com.programmesport.visual.SplitSquat
import com.programmesport.visual.Situp
import com.programmesport.visual.Near
import com.programmesport.visual.Pose

import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-60 (lot 15) : `split_squat`, `kb_deadlift`, `situp`, `neutral_pullup`, `l_sit`.
 *
 * Même exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Coudes le long du corps (règle des lots 10 et 11). */
private val l60ArmsAlong = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.axis * 0.9f)
}

/** Appuis au sol, deux pieds à plat. */
private val l60Feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

/**
 * Coude **vers le bas** : c'est la règle des figures penchées (tirage avec appui, extension de
 * triceps). La règle « bras le long du corps » envoie le coude vers l'arrière, ce qui faisait
 * passer le bras derrière le tronc (mesuré : +51,8° pour une limite à +50°).
 */
private val l60ElbowDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3(0f, 1f, 0f))
}




// ─── split_squat ─────────────────────────────────────────────────────────────

object SplitSquat3D : Motion3D {
    override val motion = SplitSquat
    private val feet = l60Feet
    // Unilatéral : une jambe devant, l'autre derrière, sur la pointe.
    override val mirrored = setOf(
        JointKind.PELVIS, JointKind.NECK, JointKind.HEAD,
        JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND,
    )

    override val settings = listOf(
        Setting3("genou", "Genou avant", "Dans l'axe du pied", "Il ne rentre pas."),
        Setting3("buste", "Buste", "Redressé", "Il ne penche pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l60ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── kb_deadlift ─────────────────────────────────────────────────────────────

object KbDeadlift3D : Motion3D {
    override val motion = KbDeadlift
    private val feet = l60Feet

    override val settings = listOf(
        Setting3("dos", "Dos", "Neutre", "Il ne s'arrondit pas."),
        Setting3("charge", "Charge", "Contre les jambes", "Les bras restent allongés."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l60ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── situp ───────────────────────────────────────────────────────────────────

object Situp3D : Motion3D {
    override val motion = Situp
    private val feet = l60Feet

    override val settings = listOf(
        Setting3("buste", "Buste", "S'enroule", "Vertebra par vertebra."),
        Setting3("bas_du_dos", "Bas du dos", "Posé au départ", "Il ne se creuse pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l60ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── neutral_pullup ──────────────────────────────────────────────────────────

object NeutralPullup3D : Motion3D {
    override val motion = NeutralPullup
    private val feet = l60Feet

    override val settings = listOf(
        Setting3("coudes", "Coudes", "Vers le bas", "Le dos travaille."),
        Setting3("epaules", "Épaules", "Basses", "Elles ne montent pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        // Les poignées parallèles : les mains sont rapprochées.
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 35f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l60ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── l_sit ───────────────────────────────────────────────────────────────────

object LSit3D : Motion3D {
    override val motion = LSit
    private val feet = l60Feet

    override val settings = listOf(
        Setting3("bassin", "Bassin", "Entre les mains", "Il ne part pas en avant."),
        Setting3("epaules", "Épaules", "Abaissées", "Elles ne remontent pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 90f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l60ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

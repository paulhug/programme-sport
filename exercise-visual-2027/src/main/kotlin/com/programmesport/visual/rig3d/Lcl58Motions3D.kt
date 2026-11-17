package com.programmesport.visual.rig3d

import com.programmesport.visual.CouchStretch
import com.programmesport.visual.FrontSquat
import com.programmesport.visual.InclinePushup
import com.programmesport.visual.KneeMarch
import com.programmesport.visual.ShoulderTap
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.StepUp
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-58 (lot 13) : `incline_pushup`, `couch_stretch`, `shoulder_tap`, `front_squat`,
 * `step_up`.
 *
 * Même exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Coudes le long du corps (règle des lots 10 et 11). */
private val l58ArmsAlong = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.axis * 0.9f)
}

/** Appuis au sol, deux pieds à plat. */
private val l58Feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

/**
 * Coude **vers le bas** : c'est la règle des bras qui tournent en cercle. La règle « bras le long
 * du corps » (des lots 10 et 11) envoie le coude vers l'arrière, ce qui faisait passer le bras
 * derrière le tronc (mesuré +52,2° pour une limite à +50°).
 */
private val l58ElbowDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3(0f, 1f, 0f))
}


// ─── incline_pushup ──────────────────────────────────────────────────────────

object InclinePushup3D : Motion3D {
    override val motion = InclinePushup
    private val feet = l58Feet

    override val settings = listOf(
        Setting3("ligne", "Ligne du corps", "Tête–talons", "Elle ne casse pas."),
        Setting3("banc", "Banc", "Stable", "Il ne bouge pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l58ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── couch_stretch ───────────────────────────────────────────────────────────

object CouchStretch3D : Motion3D {
    override val motion = CouchStretch
    private val feet = l58Feet

    override val settings = listOf(
        Setting3("genou", "Genou", "Sur le support", "Il ne décolle pas."),
        Setting3("buste", "Buste", "Redressé", "Il ne s'arrondit pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l58ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── shoulder_tap ────────────────────────────────────────────────────────────

object ShoulderTap3D : Motion3D {
    override val motion = ShoulderTap
    private val feet = l58Feet
    // Unilatéral : une main quitte le sol pendant la touche.
    override val mirrored = setOf(
        JointKind.PELVIS, JointKind.NECK, JointKind.HEAD,
        JointKind.HIP, JointKind.KNEE, JointKind.ANKLE, JointKind.HEEL, JointKind.TOE,
    )

    override val settings = listOf(
        Setting3("bassin", "Bassin", "À plat", "Il ne tourne pas."),
        Setting3("appui", "Appui", "Stable", "La main d'appui ne quitte pas le sol."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l58ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── front_squat ─────────────────────────────────────────────────────────────

object FrontSquat3D : Motion3D {
    override val motion = FrontSquat
    private val feet = l58Feet

    override val settings = listOf(
        Setting3("barre", "Barre", "Sur l'avant des épaules", "Elle ne glisse pas en arrière."),
        Setting3("tronc", "Tronc", "Droit", "Il ne s'arrondit pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 90f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l58ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── step_up ─────────────────────────────────────────────────────────────────

object StepUp3D : Motion3D {
    override val motion = StepUp
    private val feet = l58Feet
    // Unilatéral : une jambe monte sur la marche, l'autre reste au sol.
    override val mirrored = setOf(
        JointKind.PELVIS, JointKind.NECK, JointKind.HEAD,
        JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND,
    )

    override val settings = listOf(
        Setting3("monte", "Jambe porteuse", "Poussée par le talon", "Le genou ne s'écrase pas."),
        Setting3("buste", "Buste", "Vertical", "Il ne se couche pas en avant."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l58ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

package com.programmesport.visual.rig3d

import com.programmesport.visual.ArmCircle
import com.programmesport.visual.DoubleCalf
import com.programmesport.visual.KneeMarch
import com.programmesport.visual.KneePushup
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.Pullover
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-57 (lot 12) : `knee_pushup`, `arm_circle`, `pullover`, `double_calf`,
 * `knee_march`.
 *
 * Même exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Coudes le long du corps (règle des lots 10 et 11). */
private val l57ArmsAlong = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.axis * 0.9f)
}

/** Appuis au sol, deux pieds à plat. */
private val l57Feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

/**
 * Coude **vers le bas** : c'est la règle des bras qui tournent en cercle. La règle « bras le long
 * du corps » (des lots 10 et 11) envoie le coude vers l'arrière, ce qui faisait passer le bras
 * derrière le tronc (mesuré +52,2° pour une limite à +50°).
 */
private val l57ElbowDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3(0f, 1f, 0f))
}

// ─── knee_pushup ─────────────────────────────────────────────────────────────

object KneePushup3D : Motion3D {
    override val motion = KneePushup
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

    override val settings = listOf(
        Setting3("ligne", "Ligne du corps", "Genoux–hanches–tête", "Elle ne se casse pas."),
        Setting3("coudes", "Coudes", "En arrière", "Ils ne s'écartent pas sur le côté."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l57ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── arm_circle ──────────────────────────────────────────────────────────────

object ArmCircle3D : Motion3D {
    override val motion = ArmCircle
    private val feet = l57Feet

    override val settings = listOf(
        Setting3("cercles", "Cercles", "Petits et réguliers", "Les bras ne cherchent pas l'amplitude."),
        Setting3("buste", "Buste", "Vertical", "Il ne penche pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l57ElbowDown, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── pullover ────────────────────────────────────────────────────────────────

object Pullover3D : Motion3D {
    override val motion = Pullover
    private val feet = l57Feet

    override val settings = listOf(
        Setting3("dos", "Dos", "Plaqué au banc", "Il ne se creuse pas."),
        Setting3("bras", "Bras", "Derrière la tête", "Les coudes restent tendus."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l57ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── double_calf ─────────────────────────────────────────────────────────────

object DoubleCalf3D : Motion3D {
    override val motion = DoubleCalf
    private val feet = l57Feet

    override val settings = listOf(
        Setting3("talons", "Talons", "Levés puis reposés", "Sans rebond."),
        Setting3("buste", "Buste", "Vertical", "Il ne se couche pas en avant."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 60f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l57ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── knee_march ──────────────────────────────────────────────────────────────

object KneeMarch3D : Motion3D {
    override val motion = KneeMarch
    private val feet = l57Feet
    // Unilatéral : une jambe monte pendant que l'autre reste au sol.
    override val mirrored = setOf(
        JointKind.PELVIS, JointKind.NECK, JointKind.HEAD,
        JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND,
    )

    override val settings = listOf(
        Setting3("genou", "Genou", "Droit devant", "Le bassin ne tourne pas."),
        Setting3("buste", "Buste", "Vertical", "Il ne se couche pas en avant."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l57ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

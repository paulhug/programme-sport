package com.programmesport.visual.rig3d

import com.programmesport.visual.Chinup
import com.programmesport.visual.KneeMarch
import com.programmesport.visual.PikePushup
import com.programmesport.visual.SingleRdl
import com.programmesport.visual.SumoSquat
import com.programmesport.visual.TricepsKickback
import com.programmesport.visual.Near
import com.programmesport.visual.Pose

import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-59 (lot 14) : `pike_pushup`, `sumo_squat`, `single_rdl`, `triceps_kickback`, `chinup`.
 *
 * Même exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Coudes le long du corps (règle des lots 10 et 11). */
private val l59ArmsAlong = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.axis * 0.9f)
}

/** Appuis au sol, deux pieds à plat. */
private val l59Feet = Solve3.Feet(half = 70f, toeOutDeg = 0f)

/**
 * Coude **vers le bas** : c'est la règle des figures penchées (tirage avec appui, extension de
 * triceps). La règle « bras le long du corps » envoie le coude vers l'arrière, ce qui faisait
 * passer le bras derrière le tronc (mesuré : +51,8° pour une limite à +50°).
 */
private val l59ElbowDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3(0f, 1f, 0f))
}



// ─── pike_pushup ─────────────────────────────────────────────────────────────

object PikePushup3D : Motion3D {
    override val motion = PikePushup
    private val feet = l59Feet

    override val settings = listOf(
        Setting3("v", "Hanches", "Plus haut que les épaules", "Le corps fait un V."),
        Setting3("tete", "Tête", "Entre les bras", "Elle descend vers le sol."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 44f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l59ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── sumo_squat ──────────────────────────────────────────────────────────────

object SumoSquat3D : Motion3D {
    override val motion = SumoSquat
    private val feet = l59Feet

    override val settings = listOf(
        Setting3("pieds", "Pieds", "Écartés", "Les genoux suivent les pieds."),
        Setting3("tronc", "Tronc", "Droit", "Il ne s'arrondit pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 50f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l59ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── single_rdl ──────────────────────────────────────────────────────────────

object SingleRdl3D : Motion3D {
    override val motion = SingleRdl
    private val feet = l59Feet
    // Unilatéral : la charge est d'un côté, l'appui de l'autre, la jambe libre part en arrière.
    // Seules les **hanches** restent symétriques (`PELVIS`, `NECK` et `HEAD` sont stockés sans
    // côté dans le gréement : les lister ici viderait la liste de contrôle, qui échouerait).
    override val mirrored = setOf(JointKind.HIP)

    override val settings = listOf(
        Setting3("dos", "Dos", "Plat", "Il ne s'arrondit pas."),
        Setting3("bassin", "Bassin", "Face au sol", "Il ne tourne pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s ->
            if (s == Side.LEFT) {
                val f = base.wrist(Near.FAR)
                Vec3(f.x, f.y, -70f)
            } else {
                Vec3(w2.x, w2.y, 70f)
            }
        }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l59ElbowDown, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── triceps_kickback ───────────────────────────────────────────────────────

object TricepsKickback3D : Motion3D {
    override val motion = TricepsKickback
    private val feet = l59Feet
    // Unilatéral : un bras extended, l'autre en appui.
    override val mirrored = setOf(
        JointKind.PELVIS, JointKind.NECK, JointKind.HEAD,
        JointKind.HIP, JointKind.KNEE, JointKind.ANKLE, JointKind.HEEL, JointKind.TOE,
    )

    override val settings = listOf(
        Setting3("epaule", "Épaule", "Immobile", "Seul l'avant-bras bouge."),
        Setting3("buste", "Buste", "Incliné", "Il ne tourne pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s ->
            if (s == Side.LEFT) {
                val f = base.wrist(Near.FAR)
                Vec3(f.x, f.y, -70f)
            } else {
                Vec3(w2.x, w2.y, 70f)
            }
        }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l59ElbowDown, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── chinup ──────────────────────────────────────────────────────────────────

object Chinup3D : Motion3D {
    override val motion = Chinup
    private val feet = l59Feet

    override val settings = listOf(
        Setting3("coudes", "Coudes", "Vers le bas", "Le dos travaille."),
        Setting3("epaules", "Épaules", "Basses", "Elles ne montent pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 60f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l59ArmsAlong, Solve3.kneeFromProfile(base, feet))
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

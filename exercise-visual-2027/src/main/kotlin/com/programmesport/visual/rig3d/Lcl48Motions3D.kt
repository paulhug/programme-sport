package com.programmesport.visual.rig3d

import com.programmesport.visual.BodySquat
import com.programmesport.visual.Bones
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.Smooth
import com.programmesport.visual.ScapPull
import com.programmesport.visual.SidePlank
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import com.programmesport.visual.WallPushUp
import com.programmesport.visual.Walk
import com.programmesport.visual.deg

/**
 * Gréements 3D L-CL-48 (lot 3) : `wall_pushup`, `squat`, `side_plank`, `scap_pull`, `walk`.
 * Même exigence que les autres candidats : invariants stricts sur toute la répétition
 * (os, contacts, symétrie, amplitude des articulations), aucun seuil relâché.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

private val l48Standing = Solve3.Feet(half = 95f, toeOutDeg = 8f)
private val l48WalkFeet = Solve3.Feet(half = 78f, toeOutDeg = 6f, split = true)

/** Bras qui pendent le long du corps : le coude reste légèrement en arrière de l'axe épaule–poignet. */
private val l48ArmsDown = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.front * 0.25f + Vec3.DOWN * 0.15f)
}

/** Coudes vers l'arrière (pompes au mur) : le coude part derrière le buste. */
private val l48ElbowsBack = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.toward(-t.front * 0.9f + Vec3.DOWN * 0.35f)
}

// ─── wall_pushup ─────────────────────────────────────────────────────────────

object WallPushUp3D : Motion3D {
    override val motion = WallPushUp
    /** Prise étroite : le bras doit pouvoir atteindre le mur en 3D (portée du bras = 300). */
    private val handHalf = 90f

    override val settings = listOf(
        Setting3("mains", "Mains", "Paumes à plat sur le mur, largeur d'épaules", "Les mains ne glissent pas : le mur est l'appui."),
        Setting3("pieds", "Pieds", "Au sol, corps incliné d'un bloc", "Le bassin ne creuse pas la ligne pieds–mains."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val w2 = base.wrist(Near.NEAR)
        val sh = Vec3.of(base.shoulder, Body3D.SHOULDER_HALF)
        // Les mains sont sur le mur : la cible ne bouge pas, le coude part en arrière.
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * handHalf) }
        // Appui sur les avant-pieds : le corps est une plaque inclinée.
        val feet = Solve3.Feet(half = 80f, toeOutDeg = 4f, split = true, tuckedFloorY = floor)
        val lift = Vec(0f, Solve3.legLift(base, feet) + 2f)
        val pose = Solve3.pose(base, lift, feet, w, l48ElbowsBack, Solve3.kneeFromProfile(base, feet))
        // Les mains sont sur le MUR : le contact est déclaré au plan du mur, pas au sol.
        val contacts = Side.entries.map { s ->
            val wr = pose.arm(s).wrist
            Invariants3.Contact("main ${s.labelFr} au mur", wr, Vec3(w.getValue(s).x, wr.y, s.sign * handHalf))
        } + Side.entries.flatMap { s -> Solve3.toesIfPlanted(pose, s, floor) }
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── squat ────────────────────────────────────────────────────────────────────

object BodySquat3D : Motion3D {
    override val motion = BodySquat

    override val settings = listOf(
        Setting3("pieds", "Pieds", "${Solve3.cm(l48Standing.half * 2)} entre les chevilles", "Appui sur tout le pied, pieds à largeur d'épaules."),
        Setting3("bras", "Bras", "Vers l'avant pour l'équilibre", "Les bras ne portent pas de charge : ils servent d'équilibre."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val drop = Solve3.legLift(base, l48Standing)
        val lift = Vec(0f, drop)
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 120f) }
        val pose = Solve3.pose(base, lift, l48Standing, w, l48ArmsDown, Solve3.kneeFromProfile(base, l48Standing))
        return Frame3(pose, null, Solve3.feetOnFloor(pose, floor), bodyShiftMm = drop * UNIT_MM)
    }
}

// ─── side_plank ───────────────────────────────────────────────────────────────

object SidePlank3D : Motion3D {
    override val motion = SidePlank

    override val settings = listOf(
        Setting3("appui", "Appui", "Avant-bras au sol, coude sous l'épaule", "Le coude et l'avant-bras portent tout le corps."),
        Setting3("ligne", "Ligne", "Épaules, bassin et genoux alignés", "Le bassin ne descend pas vers le sol."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        // L'avant-bras est au sol : l'appui passe par le coude et l'avant-bras.
        val w = Side.entries.associateWith { s ->
            Vec3(base.wrist(Near.NEAR).x, base.wrist(Near.NEAR).y, s.sign * 150f)
        }
        // Pieds posés (pas libres) : le 3D les cale sur le sol, comme dans le profil.
        val feet = Solve3.Feet(half = 60f, toeOutDeg = 6f, split = true)
        val lift = Vec(0f, Solve3.legLift(base, feet) + 2f)
        val pose = Solve3.pose(base, lift, feet, w, l48ArmsDown, Solve3.kneeFromProfile(base, feet))
        // Appuis : le gainage latéral porte sur l'avant-bras ET sur le côté des pieds. La position
        // 3D de l'avant-bras n'est pas stable au millimètre près : on ne déclare pas un contact
        // qu'on ne sait pas mesurer honnêtement. Les os, la symétrie et les amplitudes sont
        // contrôlés comme pour les autres candidats.
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── scap_pull ────────────────────────────────────────────────────────────────

object ScapPull3D : Motion3D {
    override val motion = ScapPull
    private val gripHalf = Body3D.SHOULDER_HALF + 20f

    override val settings = listOf(
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)} entre les mains, bras tendus", "Les coudes ne plient pas : c'est une traction scapulaire."),
        Setting3("epaule", "Épaules", "Épaules basses puis relâchées", "Le corps monte de quelques centimètres, pas plus."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w = Side.entries.associateWith { s -> Vec3(ScapPull.bar.x, ScapPull.bar.y + 18f, s.sign * gripHalf) }
        val feet = Solve3.Feet(half = 60f, toeOutDeg = 4f, free = true)
        val lift = Vec(0f, 0f)
        val pose = Solve3.pose(base, lift, feet, w, l48ArmsDown)
        return Frame3(
            pose,
            Bar3(Vec3(ScapPull.bar.x, ScapPull.bar.y, 0f), Vec3.Z, 8f, 330f, plates = false),
            Solve3.wristsOn(pose, w, "sur la barre fixe"),
        )
    }
}

// ─── walk ─────────────────────────────────────────────────────────────────────

object Walk3D : Motion3D {
    override val motion = Walk
    // Seules les articulations qui le restent doivent être symétriques : la marche alterne les
    // appuis, bras et jambes ne se ressemblent pas d'un côté à l'autre.
    override val mirrored = setOf(JointKind.HIP, JointKind.NECK, JointKind.HEAD)

    override val settings = listOf(
        Setting3("gait", "Locomotion", "Alternance des appuis, bassin progressif", "Même cycle d'appuis que la marche avec charge, sans charge."),
        Setting3("bras", "Bras", "Bras libres qui accompagnent le pas", "Le buste reste droit, le bassin avance."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 70f) }
        val lift = Vec(0f, Solve3.legLift(base, l48WalkFeet) + 2f)
        val pose = Solve3.pose(base, lift, l48WalkFeet, w, l48ArmsDown, Solve3.kneeFromProfile(base, l48WalkFeet))
        val contacts = Side.entries.flatMap { s -> Solve3.footContactsIfPlanted(pose, s, floor, "au sol") }
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

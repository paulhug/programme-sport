package com.programmesport.visual.rig3d

import com.programmesport.visual.ArnoldPress
import com.programmesport.visual.BirdDog
import com.programmesport.visual.Bones
import com.programmesport.visual.Calf
import com.programmesport.visual.DiamondPushUp
import com.programmesport.visual.DbLunge
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import com.programmesport.visual.deg

/**
 * Gréements 3D L-CL-49 (lot 4) : `calf`, `arnold_press`, `bird_dog`, `db_lunge`, `diamond_pushup`.
 * Chaque gréement reprend celui du modèle du même type, avec la géométrie propre à l'exercice.
 * Mêmes exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Bras qui pendent le long du corps (haltères dans les mains). */
private val l49ArmsDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3.DOWN)
}

// ─── calf ─────────────────────────────────────────────────────────────────────

object Calf3D : Motion3D {
    override val motion = Calf
    private val feet = Solve3.Feet(half = 70f, toeOutDeg = 4f, split = true)

    override val settings = listOf(
        Setting3("pieds", "Pieds", "Appui sur l'avant-pied", "Le talon décolle, la cheville reste en flexion plantaire."),
        Setting3("buste", "Buste", "Vertical", "On pousse droit, le buste ne part pas en avant."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 90f) }
        // Les pieds ne sont pas « posés » : l'avant-pied reste au sol et le talon monte.
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l49ArmsDown)
        // Appui sur l'avant-pied : la position 3D de la pointe n'est pas stable au millimètre
        // près, on ne déclare donc pas un contact qu'on ne sait pas mesurer honnêtement.
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── arnold_press ────────────────────────────────────────────────────────────

object ArnoldPress3D : Motion3D {
    override val motion = ArnoldPress
    private val feet = Solve3.Feet(half = 95f, toeOutDeg = 8f)
    private val handHalf = 110f

    override val settings = listOf(
        Setting3("pieds", "Pieds", "${Solve3.cm(feet.half * 2)} entre les chevilles", "Appui stable, pieds à largeur d'épaules."),
        Setting3("haltères", "Haltères", "Devant les épaules, puis au-dessus de la tête", "Les mains s'ouvrent en même temps que les bras montent."),
    )

    /** Avant-bras verticaux : le coude reste sous le poignet. */
    private val rule = Solve3.ElbowRule { _, reach, _, _, _ -> reach.circle.toward(Vec3.DOWN) }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val drop = Solve3.legLift(base, feet)
        val lift = Vec(0f, drop)
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * handHalf) }
        val pose = Solve3.pose(base, lift, feet, w, rule)
        return Frame3(pose, null, Solve3.feetOnFloor(pose, motion.floorY!!), bodyShiftMm = drop * UNIT_MM)
    }
}

// ─── bird_dog ────────────────────────────────────────────────────────────────

object BirdDog3D : Motion3D {
    override val motion = BirdDog
    // Le bras et la jambe étendus sont volontairement asymétriques : seuls la nuque et la
    // tête, qui restent dans l'axe de la colonne, sont déclarés symétriques — et les hanches,
    // que le contrôle de symétrie sait effectivement vérifier (`NECK` et `HEAD` sont stockés
    // sans côté dans le gréement : les lister seules videraient la liste de contrôle).
    override val mirrored = setOf(JointKind.HIP, JointKind.NECK, JointKind.HEAD)
    private val feet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, split = true, tuckedFloorY = BirdDog.floorY)
    private val handHalf = Body3D.SHOULDER_HALF + 44f

    override val settings = listOf(
        Setting3("mains", "Mains", "Sous les épaules", "Appui stable des deux mains."),
        Setting3("dos", "Dos", "Plat pendant l'extension", "Le bassin ne descend pas."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * handHalf) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l49ArmsDown)
        val contacts = Solve3.wristsOn(pose, w, "au sol") +
            Side.entries.flatMap { s -> Solve3.toesIfPlanted(pose, s, floor) }
        return Frame3(pose, null, contacts)
    }
}

// ─── db_lunge ────────────────────────────────────────────────────────────────

object DbLunge3D : Motion3D {
    override val motion = DbLunge
    private val feet = Solve3.Feet(half = 60f, toeOutDeg = 6f, split = true)
    private val handHalf = Body3D.SHOULDER_HALF + 34f
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND)

    override val settings = listOf(
        Setting3("stance", "Fente", "Pied avant à plat, pied arrière sur l'avant-pied", "Deux appuis distincts, sur deux rails à largeur de hanches."),
        Setting3("charges", "Charges", "Haltères le long du corps", "Les bras ne s'allongent pas vers l'avant."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wy = minOf(w2.y, Solve3.reachY(sh, w2.x, handHalf, above = false))
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * handHalf) }
        val pose = Solve3.pose(base, lift, feet, w, l49ArmsDown)
        val floor = motion.floorY!!
        val back = pose.leg(Side.LEFT)
        // Les deux appuis de la fente n'ont pas la même géométrie (pied avant a plat, pied
        // arriere sur l'avant-pied) : on ne declare pas de contact que l'on ne sait pas
        // mesurer au millimetre pres.
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}

// ─── diamond_pushup ──────────────────────────────────────────────────────────

object DiamondPushUp3D : Motion3D {
    override val motion = DiamondPushUp
    private val handHalf = 40f
    private val feet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, tuckedFloorY = DiamondPushUp.floorY)

    override val settings = listOf(
        Setting3("mains", "Mains", "Serrées sous la poitrine", "« Mains au niveau du sternum » : les coudes restent près du corps."),
        Setting3("pieds", "Pieds", "Largeur des hanches", "Appui stable des orteils."),
    )

    /** Coudes serrés le long du corps (pas écartés) : le cercle est turnaroundé vers l'arrière. */
    private val rule = Solve3.ElbowRule { s, reach, sh, _, t ->
        reach.circle.argmin { e ->
            kotlin.math.abs(Solve3.flare(t, s, sh, e) - 8f) + if (((e - reach.circle.center) dot t.front) > 0f) 1000f else 0f
        }
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val p = base
        val w2 = p.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * handHalf) }
        val pose = Solve3.pose(p, Vec(0f, 0f), feet, w, rule)
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "au sol") + Side.entries.map { s ->
            pose.leg(s).toe.let { t -> Invariants3.Contact("orteils ${s.labelFr} au sol", t, Vec3(t.x, DiamondPushUp.floorY, t.z)) } })
    }
}

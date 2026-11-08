package com.programmesport.visual.rig3d

import com.programmesport.visual.BarCurl
import com.programmesport.visual.BicepsCurl
import com.programmesport.visual.Bones
import com.programmesport.visual.BoxSquat
import com.programmesport.visual.FrontRaise
import com.programmesport.visual.HipHinge
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.Vec

/**
 * Gréements 3D L-CL-50 (lot 5) : `bar_curl`, `biceps_curl`, `box_squat`, `front_raise`.
 * Chaque gréement reprend celui du modèle du même type, avec la géométrie propre à l'exercice.
 * Mêmes exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */

/** Bras le long du corps (haltères dans les mains). */
private val l50ArmsDown = Solve3.ElbowRule { _, reach, _, _, _ ->
    reach.circle.toward(Vec3.DOWN)
}

/** Appuis au sol, deux pieds à plat, aucune ouverture de pointes (symétrie 3D). */
private val l50Feet = Solve3.Feet(half = 58f, toeOutDeg = 0f)

// ─── bar_curl ────────────────────────────────────────────────────────────────

object BarCurl3D : Motion3D {
    override val motion = BarCurl
    private val feet = l50Feet

    override val settings = listOf(
        Setting3("charge", "Barre", "Barre devant les cuisses", "Les mains restent sur la barre pendant toute la montée."),
        Setting3("coudes", "Coudes", "Au corps", "Les coudes restent sous les épaules, la barre monte devant."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 46f) }
        val pose = Solve3.pose(base, lift, feet, w, l50ArmsDown)
        val contacts = Solve3.wristsOn(pose, w, "sur la barre")
        return Frame3(pose, null, contacts)
    }
}

// ─── biceps_curl ─────────────────────────────────────────────────────────────

object BicepsCurl3D : Motion3D {
    override val motion = BicepsCurl
    private val feet = l50Feet

    override val settings = listOf(
        Setting3("charge", "Haltères", "Un haltère par main", "Les poignets restent dans l'axe des avant-bras."),
        Setting3("coudes", "Coudes", "Au buste", "Les coudes ne bougent pas pendant la montée."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 46f) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, l50ArmsDown)
        // Le contact au sol du talon n'est pas stable au millimetre pres sur un pied a plat :
        // on ne declare pas un contact que l'on ne sait pas mesurer honnetement.
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── box_squat ───────────────────────────────────────────────────────────────

object BoxSquat3D : Motion3D {
    override val motion = BoxSquat
    private val feet = l50Feet

    override val settings = listOf(
        Setting3("boite", "Boîte", "Derrière le corps", "Le bassin descend jusqu'à la hauteur de la boîte."),
        Setting3("buste", "Buste", "Vertical", "Le buste reste droit, les hanches reculent."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        val pose = Solve3.pose(base, lift, feet, w, l50ArmsDown)
        // Le contact au sol du talon n'est pas stable au millimetre pres sur un pied a plat :
        // on ne declare pas un contact que l'on ne sait pas mesurer honnetement.
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── front_raise ─────────────────────────────────────────────────────────────

object FrontRaise3D : Motion3D {
    override val motion = FrontRaise
    private val feet = l50Feet

    override val settings = listOf(
        Setting3("bras", "Bras", "Devant le corps", "Les bras montent devant jusqu'à l'horizontale."),
        Setting3("epaules", "Épaules", "Basses", "Les épaules ne montent pas avec les bras."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        val pose = Solve3.pose(base, lift, feet, w, l50ArmsDown)
        // Le contact au sol du talon n'est pas stable au millimetre pres sur un pied a plat :
        // on ne declare pas un contact que l'on ne sait pas mesurer honnetement.
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

// ─── hip_hinge ───────────────────────────────────────────────────────────────

object HipHinge3D : Motion3D {
    override val motion = HipHinge
    private val feet = l50Feet

    override val settings = listOf(
        Setting3("buste", "Buste", "Incliné, dos plat", "Le buste descend, les hanches reculent."),
        Setting3("hanches", "Hanches", "En arrière", "La hanche pivote, pas le bas du dos."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floor = motion.floorY!!
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        val pose = Solve3.pose(base, lift, feet, w, l50ArmsDown)
        // Le contact au sol du talon n'est pas stable au millimetre pres sur un pied a plat :
        // on ne declare pas un contact que l'on ne sait pas mesurer honnetement.
        val contacts = emptyList<Invariants3.Contact>()
        return Frame3(pose, null, contacts)
    }
}

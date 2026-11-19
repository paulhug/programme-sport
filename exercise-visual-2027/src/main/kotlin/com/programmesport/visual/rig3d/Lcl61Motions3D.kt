package com.programmesport.visual.rig3d

import com.programmesport.visual.Bones
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.SidePlank
import com.programmesport.visual.Vec
import kotlin.math.sqrt

/**
 * Gréements 3D L-CL-61 (lot 16) : `side_plank`.
 *
 * Le gainage latéral ne tient pas sur le modèle de la planche à quatre pattes : il lui faut un
 * modèle **dédié** (avant-bras au sol sous l'épaule, main libre sur la hanche, pieds superposés).
 * Mêmes exigences que les autres candidats : os, contacts, symétrie et amplitudes stricts.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel.
 */
// ─── side_plank ───────────────────────────────────────────────────────────────

/**
 * Gainage latéral : le corps est **de profil**, l'avant-bras droit porte au sol et la main
 * libre est posée sur la hanche. Les deux pieds sont superposés : seul le pied proche touche
 * le sol (orteils).
 *
 * Modèle dédié (le gainage de côté ne tient pas sur le modèle de la planche à quatre pattes :
 * l'avant-bras est au sol sous l'épaule, pas les mains, et les pieds sont superposés).
 */
object SidePlank3D : Motion3D {
    override val motion = SidePlank
    // De profil, les deux bras n'ont rien de commun (l'un porte, l'autre est sur la hanche) :
    // seules les articulations axales et les hanches restent en miroir.
    override val mirrored = setOf(JointKind.PELVIS, JointKind.NECK, JointKind.HEAD, JointKind.HIP)
    private val feet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, tuckedFloorY = SidePlank.floorY)

    override val settings = listOf(
        Setting3("avant-bras", "Avant-bras", "À plat au sol, coude sous l'épaule", "L'appui est stable, le coude ne glisse pas."),
        Setting3("corps", "Corps", "De profil, épaules–bassin–pieds alignés", "Le bassin ne tombe pas."),
        Setting3("pieds", "Pieds", "Superposés, orteils au sol", "Les deux pieds sont l'un sur l'autre."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floorY = base.wrist(Near.NEAR).y
        // Repère du corps : le côté de l'appui est celui de l'axe latéral du gréement.
        val right = (Vec3.of(base.trunkAxis) cross Vec3.of(base.trunkFront)).normalized()
        val shoulderMid = Vec3.of(base.shoulder)
        val shR = shoulderMid + right * Body3D.SHOULDER_HALF
        // Coude d'appui : au sol, aussi près de l'épaule que le bras le permet (bras tendu).
        val dy = floorY - shR.y
        val dx = sqrt((Bones.UPPER_ARM * Bones.UPPER_ARM - dy * dy).coerceAtLeast(0f))
        val elbowR = Vec3(shR.x + dx, floorY, shR.z)
        // Main d'appui : devant le coude, à plat au sol. Main libre : sur la hanche.
        val w = mapOf(
            Side.RIGHT to elbowR + Vec3.X * Bones.FOREARM,
            Side.LEFT to Vec3.of(base.hip) - right * Body3D.SHOULDER_HALF,
        )
        val rule = Solve3.ElbowRule { s, reach, _, _, _ ->
            if (s == Side.RIGHT) reach.circle.argmin { it.distanceTo(elbowR) }
            else reach.circle.toward(Vec3(0f, 1f, 0f))   // le coude libre pend vers le sol
        }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, rule)
        val contacts = buildList {
            add(Invariants3.Contact("coude droit au sol", pose.arm(Side.RIGHT).elbow, elbowR))
            val wr = w.getValue(Side.RIGHT)
            add(Invariants3.Contact("main droite au sol", pose.arm(Side.RIGHT).wrist, Vec3(wr.x, floorY, wr.z)))
            // Pieds superposés : seul le pied proche touche le sol.
            val toe = pose.leg(Side.RIGHT).toe
            if (Solve3.planted(toe.y, motion.floorY!!)) {
                add(Invariants3.Contact("orteils droit au sol", toe, Vec3(toe.x, motion.floorY!!, toe.z)))
            }
        }
        return Frame3(pose, null, contacts)
    }
}

package com.programmesport.visual.rig3d

import com.programmesport.anatomy.MuscleRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Muscles au travail sur les volumes (EXERCISE-VISUALS-2027 §12.9) : chaque muscle des guides a une zone,
 * posée sur la face anatomique qui suit la posture ; elle se voit du bon côté et seulement de lui. Ce sont
 * des zones de surface, pas une validation anatomique fine.
 */
class MuscleZonesTest {
    @Test fun everyGuideMuscleHasAZoneOnItsSideOfTheBody() {
        for (m in Motions3D.ALL) {
            val roles = com.programmesport.anatomy.AnatomyV2.default.exercises[m.exerciseId]!!.muscles.keys.map { it.value }
            assertTrue("${m.exerciseId} : ${roles - MuscleZones3D.ZONES.keys}", roles.all { it in MuscleZones3D.ZONES })
            val muscles = Muscles3D.of(m)
            assertEquals(roles.size, muscles.size)
            // Principaux d'abord ; chacun avec les mots du guide.
            assertEquals(muscles.sortedBy { it.role.ordinal }, muscles)
            assertTrue(muscles.all { it.guideFr != null && it.nameFr.isNotBlank() })
        }
        // Debout, de face : le quadriceps regarde la caméra, les ischio-jambiers non ; de dos, l'inverse.
        val stand = Squat3D.frame(0f).pose
        val front = View3D(90f, 0f); val back = View3D(270f, 0f)
        assertTrue(Muscles3D.facing(stand, "muscle:quadriceps", front) > 1f)
        assertEquals(0f, Muscles3D.facing(stand, "muscle:hamstrings", front), 0f)
        assertTrue(Muscles3D.facing(stand, "muscle:hamstrings", back) > 1f)
        assertTrue(Muscles3D.facing(stand, "muscle:gluteus_maximus", back) > 1f)
        // Le grand dorsal se voit de dos à la traction ; le biceps au développé couché est un stabilisateur.
        assertTrue(Muscles3D.facing(PullUp3D.frame(1f).pose, "muscle:latissimus_dorsi", View3D(270f, 0f)) > 1f)
        assertEquals(MuscleRole.STABILIZER, Muscles3D.of(Bench3D).single { it.structure == "muscle:biceps_brachii" }.role)
    }

    @Test fun theFaceFollowsTheJointsNotTheScreen() {
        // Coude plié : la zone du biceps regarde l'avant-bras, celle du triceps à l'opposé.
        val p = PullUp3D.frame(1f).pose
        val a = p.arm(Side.RIGHT)
        val zones = MuscleZones3D.patches(p, listOf("muscle:biceps_brachii", "muscle:triceps_brachii")).filter { it.side == Side.RIGHT }
        val toForearm = (a.wrist - a.elbow).normalized()
        assertTrue(zones.single { it.structure == "muscle:biceps_brachii" }.normal dot toForearm > 0.5f)
        assertTrue(zones.single { it.structure == "muscle:triceps_brachii" }.normal dot toForearm < -0.5f)
        // Les zones d'un muscle pair sont symétriques.
        val quads = MuscleZones3D.patches(Squat3D.frame(0.6f).pose, listOf("muscle:quadriceps"))
        assertEquals(2, quads.size)
        assertEquals((quads[0].center - Squat3D.frame(0.6f).pose.pelvis).length, (quads[1].center - Squat3D.frame(0.6f).pose.pelvis).length, 0.5f)
        // La figure ne les dessine que si on les lui donne, et dit lesquelles se voient.
        val fig = Figure3D(com.programmesport.anatomy.AnatomyTheme.LIGHT)
        assertTrue(fig.render(Squat3D, 0.6f, NamedView.FRONT.view).muscles.isEmpty())
        val shown = fig.render(Squat3D, 0.6f, NamedView.FRONT.view, Figure3D.Options(muscles = Muscles3D.roles("back_squat"))).muscles.map { it.structure }
        assertTrue(shown.toString(), "muscle:quadriceps" in shown && "muscle:erector_spinae" !in shown)
    }
}

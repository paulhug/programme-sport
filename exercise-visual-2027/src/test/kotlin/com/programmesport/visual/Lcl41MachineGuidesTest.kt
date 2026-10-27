package com.programmesport.visual

import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideRig
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.rig3d.Motions3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L-CL-41 : guides machines `leg_press` / `lat_pulldown` — consignes mesurables + faute dessinable,
 * candidats hors registres officiels.
 */
class Lcl41MachineGuidesTest {
    private val ids = listOf("leg_press", "lat_pulldown")

    private fun loadGuide(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    @Test
    fun machinesAreCandidatesNotOfficial() {
        assertEquals(emptyList<String>(), ExerciseMotions.CANDIDATE_BLOCKED_IDS)
        assertEquals(emptyList<String>(), Motions3D.MACHINE_STUDIES.map { it.exerciseId })
        ids.forEach { id ->
            assertTrue(id, id in ExerciseMotions.CANDIDATE_IDS)
            assertNotNull(id, ExerciseMotions.ofCandidate(id))
            assertNull(id, ExerciseMotions.of(id))
            assertNull(id, Guides.of(id))
            assertTrue(id, id !in Guides.IDS)
            assertNotNull(id, Motions3D.ofCandidate(id))
            assertNull(id, Motions3D.of(id))
            assertNotNull(id, GuideThumbnails.CANDIDATE_CHOICES[id])
            assertFalse(id, GuideThumbnails.CHOICES.containsKey(id))
        }
    }

    @Test
    fun machineDrawingObeysItsOwnCues() {
        ids.forEach { id ->
            val g = loadGuide(id)
            val motion = requireNotNull(ExerciseMotions.ofCandidate(id))
            val audit = GuideRig.audit(g, motion)
            assertTrue("$id : au moins trois consignes mesurées (got ${audit.size})", audit.size >= 3)
            audit.forEach { (cue, m) ->
                assertNotNull("${cue.id} : repère introuvable", m)
                assertTrue(
                    "${cue.id} « ${cue.shortFr} » : %.1f hors de %.0f…%.0f".format(m!!.value, m.check.min, m.check.max),
                    m.ok,
                )
            }
        }
    }

    @Test
    fun machineDeclaredFaultsAreDrawableAndDiffer() {
        ids.forEach { id ->
            val g = loadGuide(id)
            val motion = requireNotNull(ExerciseMotions.ofCandidate(id))
            val drawable = g.errors.filter { it.fault != null }
            assertTrue("$id : au moins une faute dessinable", drawable.isNotEmpty())
            val tl = com.programmesport.visual.explorer.RepTimeline.of(g)
            drawable.forEach { e ->
                val f = e.fault!!
                val phase = tl.at(requireNotNull(tl.momentOf(e.stages, e.moment)) { "${e.id} étape" }).rigPhase
                val wrongPose = motion.faultPose(f, phase)
                assertNotNull("$id : faute $f non dessinable", wrongPose)
                val wrong = wrongPose!!
                val right = motion.pose(phase)
                val moved = listOf(
                    wrong.hip - right.hip, wrong.headPivot - right.headPivot,
                    wrong.wrist(Near.NEAR) - right.wrist(Near.NEAR),
                    wrong.ankle(Near.NEAR) - right.ankle(Near.NEAR),
                ).maxOf { it.length }
                assertTrue("$id : faute $f trop discrète ($moved)", moved > 12f)
            }
        }
    }
}

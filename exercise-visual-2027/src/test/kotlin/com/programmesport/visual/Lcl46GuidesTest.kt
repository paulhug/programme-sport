package com.programmesport.visual

import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * L-CL-46 — finition / qualification des candidats L-CL-40→45.
 * Pas d'admission registres. SYNTHESIS_UNREVIEWED.
 */
class Lcl46GuidesTest {
    /** Restent candidats après proposition L-CL-47. */
    private val allCandidates = listOf(
        "reverse_lunge", "strict_press", "hip_thrust", "front_plank", "dips", "goblet_squat",
        "leg_press", "lat_pulldown",
        "dead_hang", "bulgarian_split", "burpee", "box_jump",
        "sled_push", "sled_pull",
    )
    private val admittedLcl47 = listOf(
        "farmer", "db_step_up", "bear_crawl", "hanging_knee",
    )

    private fun loadGuide(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    @Test
    fun deferredRemainCandidatesAndLcl47GroupIsProposedAdmitted() {
        assertEquals(allCandidates.sorted(), ExerciseMotions.CANDIDATE_IDS.sorted())
        assertEquals(allCandidates.sorted(), Motions3D.CANDIDATES.map { it.exerciseId }.sorted())
        allCandidates.forEach { id ->
            assertNotNull(id, ExerciseMotions.ofCandidate(id))
            assertNull("pas encore admis : $id", ExerciseMotions.of(id))
            assertNull("pas encore Guides.IDS : $id", Guides.of(id))
            assertTrue(id !in Guides.IDS)
            assertNotNull(id, Motions3D.ofCandidate(id))
            assertNull(id, Motions3D.of(id))
            assertNotNull(id, GuideThumbnails.CANDIDATE_CHOICES[id])
            assertFalse(GuideThumbnails.CHOICES.containsKey(id))
            loadGuide(id)
        }
        admittedLcl47.forEach { id ->
            assertTrue(id, id in Guides.IDS)
            assertNotNull(id, ExerciseMotions.of(id))
            assertNotNull(id, Motions3D.of(id))
            assertNotNull(id, GuideThumbnails.CHOICES[id])
            loadGuide(id)
        }
        assertTrue(ExerciseMotions.CANDIDATE_BLOCKED_IDS.isEmpty())
        assertTrue(Motions3D.CANDIDATE_UNFAITHFUL_3D_IDS.isEmpty())
        assertTrue(Motions3D.LCL42_STUDIES.isEmpty())
        assertTrue(Motions3D.MACHINE_STUDIES.isEmpty())
    }

    @Test
    fun burpeeFeetInAtGuidePhase075IsSquatNotPlank() {
        // L-CL-46 : guide ph-in @ 0.75 = « Pieds ramenés » ; le solve() L-CL-44 laissait encore la planche.
        val g = loadGuide("burpee")
        val phIn = g.phases.single { it.id == "ph-in" }
        assertEquals(0.75f, phIn.rigAt!!, 0.001f)
        val m = (Motions3D.of("burpee") ?: Motions3D.ofCandidate("burpee"))!!
        val feetIn = m.frame(0.75f)
        val plank = m.frame(0.4f)
        val baseIn = Burpee.sagittal(0.75f)
        assertEquals(Pose.Grip.FLAT, baseIn.grip)
        assertFalse("pieds ramenés : pas tucked/planche", baseIn.tucked)
        assertTrue(
            "pieds ramenés : invariants ${Invariants3.check(feetIn.pose, feetIn.contacts, m.mirrored).breaches}",
            Invariants3.check(feetIn.pose, feetIn.contacts, m.mirrored).ok,
        )
        fun ankleWristDx(f: com.programmesport.visual.rig3d.Frame3): Float {
            val ankle = f.pose.leg(Side.RIGHT).ankle.x
            val wrist = f.pose.arm(Side.RIGHT).wrist.x
            return abs(ankle - wrist)
        }
        assertTrue(
            "pieds ramenés : cheville plus près du poignet qu'en planche (${ankleWristDx(feetIn)} vs ${ankleWristDx(plank)})",
            ankleWristDx(feetIn) < ankleWristDx(plank) - 0.4f,
        )
        val jump = m.frame(1f)
        assertTrue("saut : pas de contact sol inventé", jump.contacts.none { "sol" in it.labelFr })
    }

    @Test
    fun priorityNineKeepInvariantsAcrossPhases() {
        val priority = listOf(
            "farmer", "bulgarian_split", "db_step_up", "burpee", "box_jump",
            "bear_crawl", "hanging_knee", "sled_push", "sled_pull",
        )
        // Évite les morphs burpee 0.25/0.72 : les phases guide + extrémités.
        val phasesById = mapOf(
            "burpee" to listOf(0f, 0.2f, 0.4f, 0.55f, 0.75f, 1f),
        )
        val defaultPhases = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        priority.forEach { id ->
            val m = (Motions3D.of(id) ?: Motions3D.ofCandidate(id))!!
            (phasesById[id] ?: defaultPhases).forEach { ph ->
                val f = m.frame(ph)
                val rep = Invariants3.check(f.pose, f.contacts, m.mirrored)
                assertTrue("$id @$ph : ${rep.breaches}", rep.ok)
            }
        }
    }
}

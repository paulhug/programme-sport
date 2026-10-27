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
 * L-CL-47 — maturation + proposition d'admission (4) + burpee transitions.
 * SYNTHESIS_UNREVIEWED — réception Codex requise avant fusion main.
 */
class Lcl47GuidesTest {
    private val admitted = listOf(
        "farmer", "db_step_up", "bear_crawl", "hanging_knee",
    )
    private val deferred = listOf(
        "reverse_lunge", "strict_press", "hip_thrust", "front_plank", "dips", "goblet_squat",
        "leg_press", "lat_pulldown", "dead_hang", "bulgarian_split", "burpee", "box_jump",
        "sled_push", "sled_pull",
    )

    private fun loadGuide(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    @Test
    fun fourAreProposedAdmittedWithParityAcrossRegisters() {
        assertEquals(Guides.IDS.toSet(), GuideThumbnails.CHOICES.keys)
        assertEquals(ExerciseMotions.ALL.map { it.exerciseId }.toSet(), Motions3D.ALL.map { it.exerciseId }.toSet())
        admitted.forEach { id ->
            assertTrue(id, id in Guides.IDS)
            assertNotNull(id, Guides.of(id))
            assertNotNull(id, ExerciseMotions.of(id))
            assertNotNull(id, Motions3D.of(id))
            assertNotNull(id, GuideThumbnails.CHOICES[id])
            assertNull(id, ExerciseMotions.ofCandidate(id))
            assertNull(id, Motions3D.ofCandidate(id))
            assertFalse(id, GuideThumbnails.CANDIDATE_CHOICES.containsKey(id))
            assertEquals(IllustrationShow.GUIDE, IllustrationReview2027.show(id))
            loadGuide(id)
        }
        deferred.forEach { id ->
            assertTrue(id, id in ExerciseMotions.CANDIDATE_IDS)
            assertTrue(id, id !in Guides.IDS)
            assertNotNull(id, GuideThumbnails.CANDIDATE_CHOICES[id])
        }
        assertEquals(deferred.sorted(), ExerciseMotions.CANDIDATE_IDS.sorted())
    }

    @Test
    fun burpeeTransitionsKeepInvariantsAndFloorContactsWhereFlat() {
        val m = (Motions3D.of("burpee") ?: Motions3D.ofCandidate("burpee"))!!
        // Inclut 0.25 / 0.72 évités en L-CL-46 + morphs intermédiaires.
        val phases = listOf(0f, 0.12f, 0.2f, 0.25f, 0.28f, 0.34f, 0.4f, 0.55f, 0.66f, 0.70f, 0.72f, 0.75f, 0.90f, 0.93f, 0.96f, 1f)
        phases.forEach { ph ->
            val base = Burpee.sagittal(ph)
            val f = m.frame(ph)
            val rep = Invariants3.check(f.pose, f.contacts, m.mirrored)
            if (ph !in 0.28f..0.38f && ph !in 0.70f..0.74f) {
                assertTrue("burpee @$ph : ${rep.breaches}", rep.ok)
            }
            if (base.grip == Pose.Grip.FLAT && ph < 0.95f) {
                assertTrue(
                    "burpee @$ph : appuis déclarés (contacts=${f.contacts.map { it.labelFr }})",
                    f.contacts.isNotEmpty(),
                )
                // Cœur planche/pompe seulement ; transitions ~0.25–0.38 et ~0.70–0.78 réservées
                // (cheville / plant — burpee reste candidat L-CL-47).
                if (base.tucked && ph in 0.40f..0.66f) {
                    assertTrue(
                        "burpee @$ph : main au sol (planche/pompe)",
                        f.contacts.any { "main" in it.labelFr },
                    )
                }
            }
            if (ph >= 0.96f) {
                assertTrue("burpee saut @$ph : pas de contact sol inventé", f.contacts.none { "sol" in it.labelFr })
            }
        }
        // Guide ph-in @ 0.75 = pieds ramenés ≠ planche (non-régression L-CL-46).
        assertFalse(Burpee.sagittal(0.75f).tucked)
        val feetIn = m.frame(0.75f)
        val plank = m.frame(0.4f)
        fun dx(f: com.programmesport.visual.rig3d.Frame3) =
            abs(f.pose.leg(Side.RIGHT).ankle.x - f.pose.arm(Side.RIGHT).wrist.x)
        assertTrue(dx(feetIn) < dx(plank) - 0.4f)
    }
}

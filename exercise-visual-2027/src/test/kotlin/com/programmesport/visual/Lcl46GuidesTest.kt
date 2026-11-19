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
    private val allCandidates = listOf(
        "reverse_lunge", "strict_press", "hip_thrust", "front_plank", "dips", "goblet_squat",
        "leg_press", "lat_pulldown",
        "dead_hang", "farmer", "bulgarian_split", "db_step_up",
        "burpee", "box_jump", "bear_crawl", "hanging_knee",
        "sled_push", "sled_pull",
        // Lot L-CL-48 : trois exercices sans guide, choisis par fréquence dans les modèles de séances.
        "squat", "scap_pull", "walk",
        // Lot L-CL-49 : cinq exercices sans guide, choisis par fréquence puis par ordre alphabétique.
        "calf", "diamond_pushup",
        // Lot L-CL-50 : lot 5 (reprise de bird_dog ; nouveaux bar_curl, biceps_curl, box_squat, front_raise).
        "bar_curl", "biceps_curl", "box_squat", "front_raise", "hip_hinge",
        // Reprises du lot 5 : bird_dog et db_lunge, corrigees sur le moteur 3D.
        "bird_dog", "db_lunge",
        // Lot L-CL-51 : trois nouveaux exercices sans guide.
        "db_press", "good_morning", "triceps_pushdown",
        // Lot L-CL-52 : lot 7, cinq mobilités sans guide.
        "ankle", "breathing", "wall_slide", "leg_swing", "cat_cow",
        // Lot L-CL-53 : lot 8, cinq exercices sans guide.
        "hip_stretch", "dead_bug", "bridge", "sit_stand", "kb_swing",
        // Lot L-CL-54 : lot 9, cinq exercices sans guide.
        "arch_hold", "broad_jump", "burpee_step", "chest_bar", "crunch",
        // Lot L-CL-55 : lot 10, cinq exercices au sol sans guide.
        "hollow_hold", "hollow_rock", "reverse_crunch", "single_bridge", "scap_pushup",
        // Lot L-CL-56 : lot 11, cinq exercices sans guide.
        "db_bench", "hollow_tuck", "mountain_climber", "calf_seated", "db_row",
        // Lot L-CL-57 : lot 12, cinq exercices sans guide.
        "knee_pushup", "arm_circle", "pullover", "double_calf", "knee_march",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-57 : lot 12, cinq exercices sans guide.
        "knee_pushup", "arm_circle", "pullover", "double_calf", "knee_march",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-57 : lot 12, cinq exercices sans guide.
        "knee_pushup", "arm_circle", "pullover", "double_calf", "knee_march",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-61 : lot 16, le gainage latéral (modèle 3D dédié).
        "side_plank",
    )

    private fun loadGuide(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    @Test
    fun allCandidatesRemainCandidatesWithJsonAndThumbChoice() {
        assertEquals((allCandidates - receivedLcl46).sorted(), ExerciseMotions.CANDIDATE_IDS.sorted())
        assertEquals((allCandidates - receivedLcl46).sorted(), Motions3D.CANDIDATES.map { it.exerciseId }.sorted())
        allCandidates.forEach { id ->
            assertReceivedGuideStatus(id)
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
        val m = receivedMotion3D("burpee")!!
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
        // Original candidate key-pose checks. The rejected transition is reproduced separately below.
        val phasesById = mapOf(
            "burpee" to listOf(0f, 0.2f, 0.4f, 0.55f, 0.75f, 1f),
        )
        val defaultPhases = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        priority.forEach { id ->
            val m = receivedMotion3D(id)!!
            (phasesById[id] ?: defaultPhases).forEach { ph ->
                val f = m.frame(ph)
                val rep = Invariants3.check(f.pose, f.contacts, m.mirrored)
                assertTrue("$id @$ph : ${rep.breaches}", rep.ok)
            }
        }
    }
    @Test fun burpeeTransitionsKeepInvariantsDensely() {
        // Biblio 2026-10-28 : transitions ~0.25 / ~0.72 corrigées (morph + appuis).
        // Admis par Claude le 7 novembre ; invariants denses aux mêmes seuils.
        assertNotNull(Guides.of("burpee"))
        assertNull(Motions3D.ofCandidate("burpee"))
        val m = requireNotNull(Motions3D.of("burpee"))
        for (i in 0..100) {
            val ph = i / 100f
            val report = Invariants3.check(m.frame(ph).pose, m.frame(ph).contacts, m.mirrored)
            assertTrue("burpee @$ph : bone=${report.boneErrorMm} contact=${report.contactErrorMm} breaches=${report.breaches}", report.ok)
        }
    }
}

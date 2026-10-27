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
 * L-CL-42 / L-CL-43 : guides `dead_hang`, `farmer`, `bulgarian_split`, `db_step_up`.
 * L-CL-47 : farmer / db_step_up proposés admis ; dead_hang + bulgarian_split restent candidats.
 * SYNTHESIS_UNREVIEWED.
 */
class Lcl42GuidesTest {
    private val admittedIds = listOf("farmer", "db_step_up")
    private val candidateIds = listOf("dead_hang", "bulgarian_split")
    private val allIds = admittedIds + candidateIds

    private fun loadGuide(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    private fun motion(id: String): ExerciseMotion =
        ExerciseMotions.of(id) ?: ExerciseMotions.ofCandidate(id) ?: error("Motion absente : $id")

    @Test
    fun registryReflectsLcl47AdmissionProposal() {
        assertEquals(emptyList<String>(), ExerciseMotions.LCL42_2D.map { it.exerciseId })
        assertEquals(emptyList<String>(), Motions3D.LCL42_STUDIES.map { it.exerciseId })
        admittedIds.forEach { id ->
            assertTrue(id, id in Guides.IDS)
            assertNotNull(id, ExerciseMotions.of(id))
            assertNotNull(id, Motions3D.of(id))
            assertNotNull(id, GuideThumbnails.CHOICES[id])
            assertNull(id, ExerciseMotions.ofCandidate(id))
            assertNull(id, Motions3D.ofCandidate(id))
        }
        candidateIds.forEach { id ->
            assertTrue(id, id in ExerciseMotions.CANDIDATE_IDS)
            assertNotNull(id, ExerciseMotions.ofCandidate(id))
            assertNull(id, ExerciseMotions.of(id))
            assertTrue(id, id !in Guides.IDS)
            assertNotNull(id, Motions3D.ofCandidate(id))
            assertNotNull(id, GuideThumbnails.CANDIDATE_CHOICES[id])
        }
    }

    @Test
    fun drawingObeysItsOwnCues() {
        allIds.forEach { id ->
            val g = loadGuide(id)
            val m = motion(id)
            val audit = GuideRig.audit(g, m)
            assertTrue("$id : au moins trois consignes mesurées (got ${audit.size})", audit.size >= 3)
            audit.forEach { (cue, measured) ->
                assertNotNull("${cue.id} : repère introuvable", measured)
                assertTrue(
                    "${cue.id} « ${cue.shortFr} » : %.1f hors de %.0f…%.0f".format(
                        measured!!.value, measured.check.min, measured.check.max,
                    ),
                    measured.ok,
                )
            }
        }
    }

    @Test
    fun declaredFaultsAreDrawableAndDiffer() {
        allIds.forEach { id ->
            val g = loadGuide(id)
            val m = motion(id)
            val drawable = g.errors.filter { it.fault != null }
            assertTrue("$id : au moins une faute dessinable", drawable.isNotEmpty())
            val tl = runCatching { com.programmesport.visual.explorer.RepTimeline.of(g) }.getOrNull()
            drawable.forEach { e ->
                val f = e.fault!!
                val phase = if (tl != null) {
                    tl.at(requireNotNull(tl.momentOf(e.stages, e.moment)) { "${e.id} étape" }).rigPhase
                } else {
                    g.phases.firstOrNull { it.rigAt != null && it.stage.name == "TOP_PAUSE" }?.rigAt
                        ?: m.phases.first { it.at >= 0.4f }.at
                }
                val wrongPose = m.faultPose(f, phase)
                assertNotNull("$id : faute $f non dessinable", wrongPose)
                val wrong = wrongPose!!
                val right = m.pose(phase)
                val moved = listOf(
                    wrong.hip - right.hip, wrong.headPivot - right.headPivot,
                    wrong.wrist(Near.NEAR) - right.wrist(Near.NEAR),
                    wrong.ankle(Near.NEAR) - right.ankle(Near.NEAR),
                ).maxOf { it.length }
                assertTrue("$id : faute $f trop discrète ($moved)", moved > 12f)
            }
        }
    }

    @Test
    fun farmerGuideDescribesAWalkCycle() {
        val g = loadGuide("farmer")
        val blob = (
            g.setup.map { it.detailFr + " " + it.shortFr } +
                g.cues.map { it.detailFr + " " + it.shortFr } +
                g.phases.map { it.labelFr + " " + it.cueFr } +
                g.errors.map { it.titleFr + " " + it.seeFr + " " + it.fixFr } +
                listOf(g.equipmentFr, g.summaryFr)
            ).joinToString(" ").lowercase()
        assertTrue("farmer doit parler d'alternance / marche", "altern" in blob || "marche" in blob || "appui" in blob)
        assertTrue("farmer : kg par main", "kg" in blob)
    }

    @Test
    fun loadsMentionKgPerHandWhenPrescribed() {
        for (id in listOf("farmer", "bulgarian_split", "db_step_up")) {
            val g = loadGuide(id)
            val blob = (
                g.setup.map { it.detailFr } + g.cues.map { it.detailFr } +
                    g.phases.map { it.cueFr } + listOf(g.equipmentFr, g.summaryFr)
                ).joinToString(" ").lowercase()
            assertTrue("$id : kg par main", "kg" in blob && ("par main" in blob || "/main" in blob || "chaque main" in blob))
        }
        val hang = loadGuide("dead_hang")
        val blob = (hang.setup.map { it.detailFr } + hang.cues.map { it.detailFr } + listOf(hang.equipmentFr)).joinToString(" ").lowercase()
        assertTrue("dead_hang : poids du corps", "poids du corps" in blob || "sans charge" in blob || "bw" in blob || "lest" in blob)
    }
}

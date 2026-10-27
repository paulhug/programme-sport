package com.programmesport.visual

import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideRig
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.rig3d.Angles3
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.Side
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * L-CL-45 : sled_push, sled_pull — candidats 2D+3D (kit traîneau réel).
 * SYNTHESIS_UNREVIEWED. Rejet L-CL-44 (bras overhead + table) corrigé à la source.
 */
class Lcl45GuidesTest {
    private val ids = listOf("sled_push", "sled_pull")
    private val phases = (0..20).map { it / 20f }

    private fun loadGuide(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    @Test
    fun twoGuidesAreCandidatesNotOfficial() {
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
    fun drawingObeysItsOwnCues() {
        ids.forEach { id ->
            val g = loadGuide(id)
            val m = ExerciseMotions.ofCandidate(id)!!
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
        ids.forEach { id ->
            val g = loadGuide(id)
            val m = ExerciseMotions.ofCandidate(id)!!
            val drawable = g.errors.filter { it.fault != null }
            assertTrue("$id : au moins une faute dessinable", drawable.isNotEmpty())
            val tl = runCatching { com.programmesport.visual.explorer.RepTimeline.of(g) }.getOrNull()
            drawable.forEach { e ->
                val f = e.fault!!
                val phase = if (tl != null) {
                    tl.at(requireNotNull(tl.momentOf(e.stages, e.moment)) { "${e.id} étape" }).rigPhase
                } else {
                    g.phases.firstOrNull { it.rigAt != null }?.rigAt ?: 0.5f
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
    fun sledPushHandsOnHandlesNotOverheadAndSledAdvances() {
        val m2 = ExerciseMotions.ofCandidate("sled_push")!!
        val m3 = Motions3D.ofCandidate("sled_push")!!
        val nose0 = SledPush.noseX(0f)
        val nose1 = SledPush.noseX(0.99f)
        assertTrue("sled_push : traîneau avance ($nose0 → $nose1)", nose1 > nose0 + 5f)
        phases.forEach { ph ->
            val p = m2.pose(ph)
            val handle = SledPush.handleOf(ph)
            // Mains près des montants, pas au-dessus de la tête.
            val handGap = abs(p.wrist(Near.NEAR).y - handle.y)
            assertTrue("sled_push $ph main≠montant gap=$handGap", handGap < 40f)
            assertTrue("sled_push $ph main sous tête", p.wrist(Near.NEAR).y > p.headPivot.y + 40f)
            val f = m3.frame(ph)
            assertTrue("sled_push $ph mains montant", f.contacts.any { "montant" in it.labelFr })
            assertTrue("sled_push $ph props", f.props.isNotEmpty())
            assertTrue(
                "sled_push $ph invariants ${Invariants3.check(f.pose, f.contacts, m3.mirrored).breaches}",
                Invariants3.check(f.pose, f.contacts, m3.mirrored).ok,
            )
        }
        val hip0 = m3.frame(0f).pose.pelvis.x
        val hip1 = m3.frame(0.99f).pose.pelvis.x
        assertTrue("sled_push : corps avance", abs(hip1 - hip0) * UNIT_MM > 40f)
    }

    @Test
    fun sledPullIsRopeHandOverHandNotVerticalPull() {
        val g = loadGuide("sled_pull")
        val blob = (listOf(g.summaryFr, g.nameFr) + g.variants.map { it.nameFr + it.whyFr })
            .joinToString(" ").lowercase()
        assertTrue("sled_pull : corde", "corde" in blob)
        assertTrue("sled_pull : hand-over-hand ou traction", "hand-over-hand" in blob || "traction" in blob)
        assertTrue("sled_pull : distingue marche arrière", "marche arrière" in blob)
        val m2 = ExerciseMotions.ofCandidate("sled_pull")!!
        val m3 = Motions3D.ofCandidate("sled_pull")!!
        val nose0 = SledPull.noseX(0f)
        val nose1 = SledPull.noseX(0.99f)
        assertTrue("sled_pull : traîneau se rapproche ($nose0 → $nose1)", nose1 < nose0 - 5f)
        phases.forEach { ph ->
            val f = m3.frame(ph)
            assertTrue("sled_pull $ph mains corde", f.contacts.any { "corde" in it.labelFr })
            assertTrue("sled_pull $ph pieds sol", f.contacts.any { "sol" in it.labelFr })
            assertTrue("sled_pull $ph props (corde+châssis)", f.props.size >= 3)
            assertTrue(
                "sled_pull $ph invariants ${Invariants3.check(f.pose, f.contacts, m3.mirrored).breaches}",
                Invariants3.check(f.pose, f.contacts, m3.mirrored).ok,
            )
            // Pas une traction verticale : coudes pas en overhead.
            Side.entries.forEach { s ->
                val wr = f.pose.arm(s).wrist
                val sh = f.pose.arm(s).shoulder
                assertTrue("sled_pull $ph $s main sous/près épaule", wr.y > sh.y - 30f)
            }
        }
        // Alternance : écart X des poignets change de signe ou d'amplitude nette.
        val wrA = m2.pose(0.1f).let { it.wrist(Near.NEAR).x - it.wrist(Near.FAR).x }
        val wrB = m2.pose(0.6f).let { it.wrist(Near.NEAR).x - it.wrist(Near.FAR).x }
        assertTrue("sled_pull : hand-over-hand (wrA=$wrA wrB=$wrB)", wrA * wrB < 0f || abs(wrB - wrA) > 25f)
    }

    @Test
    fun guidesMentionPrescriptionNotInventedKg() {
        ids.forEach { id ->
            val g = loadGuide(id)
            val blob = (listOf(g.summaryFr) + g.equipmentFr + g.variants.map { it.nameFr + " " + it.whyFr } +
                g.tempo.noteFr).joinToString(" ").lowercase()
            assertTrue("$id : prescription", "prescription" in blob || "prescrit" in blob)
            assertTrue("$id : BW nommé ou à vide", "poids du corps" in blob || "à vide" in blob || "bodyweight" in blob.lowercase())
            // Pas de kilogramme inventé type « 60 kg » dans le guide pédagogique.
            assertFalse("$id : kg inventé", Regex("""\b\d+\s*kg\b""").containsMatchIn(blob))
        }
    }

    @Test
    fun provenanceIsSynthesisUnreviewed() {
        ids.forEach { id ->
            val g = loadGuide(id)
            assertTrue(id, g.provenance.kind == com.programmesport.visual.guide.ProvenanceKind.SYNTHESIS_UNREVIEWED)
        }
    }
}

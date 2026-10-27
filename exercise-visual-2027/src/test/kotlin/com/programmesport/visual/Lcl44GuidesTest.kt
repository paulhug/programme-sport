package com.programmesport.visual

import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideRig
import com.programmesport.visual.guide.Guides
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
 * L-CL-44 : burpee, box_jump, bear_crawl, hanging_knee — candidats 2D+3D.
 * SYNTHESIS_UNREVIEWED.
 */
class Lcl44GuidesTest {
    private val ids = listOf("burpee", "box_jump", "bear_crawl", "hanging_knee")
    private val phases = (0..20).map { it / 20f }

    private fun loadGuide(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    @Test
    fun threeGuidesProposedAdmittedAndBurpeeReservedInLcl47() {
        val admitted = listOf("bear_crawl", "hanging_knee")
        admitted.forEach { id ->
            assertTrue(id, id in Guides.IDS)
            assertNotNull(id, ExerciseMotions.of(id))
            assertNotNull(id, Guides.of(id))
            assertNotNull(id, Motions3D.of(id))
            assertNotNull(id, GuideThumbnails.CHOICES[id])
            assertNull(id, ExerciseMotions.ofCandidate(id))
            assertNull(id, Motions3D.ofCandidate(id))
        }
        for (id in listOf("burpee", "box_jump")) {
            assertTrue(id !in Guides.IDS)
            assertNotNull(ExerciseMotions.ofCandidate(id))
            assertNotNull(Motions3D.ofCandidate(id))
            assertNotNull(GuideThumbnails.CANDIDATE_CHOICES[id])
        }
    }

    @Test
    fun drawingObeysItsOwnCues() {
        ids.forEach { id ->
            val g = loadGuide(id)
            val m = (ExerciseMotions.of(id) ?: ExerciseMotions.ofCandidate(id))!!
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
            val m = (ExerciseMotions.of(id) ?: ExerciseMotions.ofCandidate(id))!!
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
    fun burpeeNamesPushUpAndJumpVariantAndHasFloorAndAirPhases() {
        val g = loadGuide("burpee")
        val blob = (listOf(g.summaryFr, g.nameFr) + g.setup.map { it.detailFr } + g.variants.map { it.nameFr })
            .joinToString(" ").lowercase()
        assertTrue("burpee : variante pompe", "pompe" in blob)
        assertTrue("burpee : variante saut", "saut" in blob)
        val m = (Motions3D.of("burpee") ?: Motions3D.ofCandidate("burpee"))!!
        val plank = m.frame(0.4f)
        assertTrue("burpee planche : mains", plank.contacts.any { "main" in it.labelFr })
        val jump = m.frame(1f)
        // Phase aérienne : pas d'appui inventé au sol.
        assertTrue("burpee saut : pas de contact sol inventé", jump.contacts.none { "sol" in it.labelFr })
    }

    @Test
    fun boxJumpHasFlightWithoutInventedContactsAndLandsOnBox() {
        val m = (Motions3D.of("box_jump") ?: Motions3D.ofCandidate("box_jump"))!!
        val flight = m.frame(0.55f)
        assertTrue("box_jump vol : aucun contact", flight.contacts.isEmpty())
        val land = m.frame(0.95f)
        assertTrue("box_jump réception box", land.contacts.any { "box" in it.labelFr })
        phases.forEach { ph ->
            val f = m.frame(ph)
            assertTrue("box_jump $ph invariants ${f.contacts.size} ${Invariants3.check(f.pose, f.contacts, m.mirrored).breaches}",
                Invariants3.check(f.pose, f.contacts, m.mirrored).ok)
        }
    }

    @Test
    fun bearCrawlAlternatesAndProgresses() {
        val m = (Motions3D.of("bear_crawl") ?: Motions3D.ofCandidate("bear_crawl"))!!
        val hip0 = m.frame(0f).pose.pelvis.x
        val hip1 = m.frame(0.5f).pose.pelvis.x
        assertTrue("bear : progression bassin 0→0.5", abs(hip1 - hip0) * UNIT_MM > 40f)
        val wristsA = m.frame(0.25f).pose.let { it.arm(Side.RIGHT).wrist.x to it.arm(Side.LEFT).wrist.x }
        val wristsB = m.frame(0.75f).pose.let { it.arm(Side.RIGHT).wrist.x to it.arm(Side.LEFT).wrist.x }
        val gapA = wristsA.first - wristsA.second
        val gapB = wristsB.first - wristsB.second
        assertTrue("bear : alternance mains (gapA=$gapA gapB=$gapB)", gapA * gapB < 0f || abs(gapB - gapA) > 20f)
        phases.forEach { ph ->
            val f = m.frame(ph)
            assertTrue("bear $ph invariants", Invariants3.check(f.pose, f.contacts, m.mirrored).ok)
        }
    }

    @Test
    fun hangingKneeStaysHungRaisesKneesNotAPullUp() {
        val m = (Motions3D.of("hanging_knee") ?: Motions3D.ofCandidate("hanging_knee"))!!
        phases.forEach { ph ->
            val f = m.frame(ph)
            assertTrue("hanging_knee $ph mains barre", f.contacts.any { "barre" in it.labelFr })
            assertTrue("hanging_knee $ph invariants", Invariants3.check(f.pose, f.contacts, m.mirrored).ok)
            // Coudes quasi tendus (pas une traction).
            Side.entries.forEach { s ->
                val flex = com.programmesport.visual.rig3d.Angles3.elbow(f.pose, s)
                assertTrue("hanging_knee $ph coude $s flex=$flex", flex < 35f)
            }
        }
        val knee0 = m.frame(0f).pose.leg(Side.RIGHT).knee.y
        val knee1 = m.frame(1f).pose.leg(Side.RIGHT).knee.y
        // Y down : genou plus haut = y plus petit
        assertTrue("hanging_knee : genoux montent ($knee0 → $knee1)", knee1 < knee0 - 40f)
    }

    @Test
    fun guidesMentionBodyweightNotInventedLoad() {
        ids.forEach { id ->
            val g = loadGuide(id)
            val blob = (listOf(g.summaryFr) + g.equipmentFr + g.safety.setupFr + g.variants.map { it.nameFr }).joinToString(" ").lowercase()
            val ok = "poids du corps" in blob || "prescription" in blob || "charge" in blob
            assertTrue("$id : BW ou charge=prescription", ok)
        }
    }

}

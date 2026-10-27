package com.programmesport.visual

import com.programmesport.visual.rig3d.Angles3
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.Side
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * L-CL-43 : cinématique fidèle farmer (marche), bulgarian_split, db_step_up.
 * Invariants déjà couverts par CandidateGuides3DTest ; ici : sémantique pédagogique.
 * SYNTHESIS_UNREVIEWED.
 */
class Lcl43GuidesTest {
    private val phases = (0..20).map { it / 20f }

    @Test
    fun farmerIsARealWalkNotAStatue() {
        val m = (Motions3D.of("farmer") ?: Motions3D.ofCandidate("farmer"))!!
        val anklesX = phases.map { ph ->
            val p = m.frame(ph).pose
            p.leg(Side.RIGHT).ankle.x to p.leg(Side.LEFT).ankle.x
        }
        // Les chevilles changent de rôle : écart lead/trail s'inverse au milieu du cycle.
        val gap0 = anklesX.first().first - anklesX.first().second
        val gapMid = anklesX[10].first - anklesX[10].second
        assertTrue("farmer : inversion d'appui (gap0=$gap0 gapMid=$gapMid)", gap0 * gapMid < 0f)
        // Le bassin avance au milieu du cycle (phase 1 ≡ 0 pour boucler la marche).
        val hip0 = m.frame(0f).pose.pelvis.x
        val hipMid = m.frame(0.5f).pose.pelvis.x
        assertTrue("farmer : progression bassin (${hipMid - hip0})", abs(hipMid - hip0) * UNIT_MM > 60f)
        // Charges liées aux mains.
        phases.forEach { ph ->
            val f = m.frame(ph)
            assertTrue("farmer $ph : contacts mains", f.contacts.any { "haltère" in it.labelFr })
        }
    }

    @Test
    fun bulgarianKeepsElevatedRearSupportAndFrontPlant() {
        val m = (Motions3D.of("bulgarian_split") ?: Motions3D.ofCandidate("bulgarian_split"))!!
        val floor = BulgarianSplit.floorY!!
        val top = BulgarianSplit.benchTop
        phases.forEach { ph ->
            val f = m.frame(ph)
            val r = Invariants3.check(f.pose, f.contacts, m.mirrored)
            assertTrue("bulgarian $ph ${r.breaches}", r.ok)
            val front = f.pose.leg(Side.RIGHT)
            val rear = f.pose.leg(Side.LEFT)
            assertTrue("bulgarian $ph avant au sol", abs(front.ball.y - floor) < 3f)
            assertTrue("bulgarian $ph arrière sur banc", abs(rear.ball.y - top) < 3f)
            assertTrue("bulgarian $ph contact banc déclaré", f.contacts.any { "banc" in it.labelFr })
        }
    }

    @Test
    fun stepUpTransfersSupportOntoBox() {
        val m = (Motions3D.of("db_step_up") ?: Motions3D.ofCandidate("db_step_up"))!!
        val top = DbStepUp.boxTop
        // Départ : pied droit sur box, pied gauche au sol (ou en swing).
        val start = m.frame(0f).pose
        assertTrue("step-up départ drive sur box", abs(start.leg(Side.RIGHT).ball.y - top) < 3f)
        // Haut : les deux pieds près de la box (trail a rejoint).
        val topF = m.frame(1f).pose
        assertTrue("step-up haut drive", abs(topF.leg(Side.RIGHT).ball.y - top) < 3f)
        assertTrue("step-up haut trail", abs(topF.leg(Side.LEFT).ball.y - top) < 8f)
        // Bassin monte.
        val hipRise = start.pelvis.y - topF.pelvis.y // Y-down : haut = plus petit Y
        assertTrue("step-up montée bassin $hipRise", hipRise > 40f)
        phases.forEach { ph ->
            val f = m.frame(ph)
            assertTrue("step-up $ph invariants", Invariants3.check(f.pose, f.contacts, m.mirrored).ok)
            // Haltères tenus.
            assertTrue("step-up $ph haltères", f.contacts.any { "haltère" in it.labelFr })
        }
    }

    @Test
    fun studiesParkingIsEmptyAfterPromotion() {
        assertTrue(Motions3D.LCL42_STUDIES.isEmpty())
        assertTrue(ExerciseMotions.LCL42_2D.isEmpty())
        // L-CL-47 : farmer + db_step_up proposés admis ; bulgarian_split reste candidat (HEELS_UP contact).
        listOf("farmer", "db_step_up").forEach { id ->
            assertTrue(id, id in Guides.IDS)
            assertNotNull(id, Motions3D.of(id))
        }
        assertTrue("bulgarian_split" in ExerciseMotions.CANDIDATE_IDS)
        assertNotNull(Motions3D.ofCandidate("bulgarian_split"))
        assertTrue("dead_hang" in ExerciseMotions.CANDIDATE_IDS)
        assertNotNull(Motions3D.ofCandidate("dead_hang"))
    }
}

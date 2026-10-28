package com.programmesport.visual

import com.programmesport.visual.rig3d.Angles3
import com.programmesport.visual.rig3d.DbStepUp3D
import com.programmesport.visual.rig3d.Farmer3D
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Side
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Fidélité farmer + db_step_up (réception biblio 2026-10-28) — constats L-CL-47.
 * SYNTHESIS_UNREVIEWED. Seuils Invariants3 inchangés.
 */
class BiblioFidelityFarmerStepUp20261028 {
    private val phases = (0..20).map { it / 20f }

    @Test
    fun farmerKeepsSmallForwardStepsAndPlantedFeet() {
        val m = Farmer3D
        val floor = Farmer.floorY
        var maxSep = 0f
        phases.forEach { ph ->
            val f = m.frame(ph)
            val inv = Invariants3.check(f.pose, f.contacts, m.mirrored)
            assertTrue("farmer $ph invariants ${inv.breaches}", inv.ok)
            val r = f.pose.leg(Side.RIGHT); val l = f.pose.leg(Side.LEFT)
            maxSep = maxOf(maxSep, abs(r.ankle.x - l.ankle.x))
            val ballPlant = minOf(abs(r.ball.y - floor), abs(l.ball.y - floor))
            assertTrue("farmer $ph un appui au sol (gap=$ballPlant)", ballPlant < 0.6f ||
                f.contacts.any { "au sol" in it.labelFr })
        }
        assertTrue("farmer foulée trop large sep=${maxSep * UNIT_MM / 10f}cm", maxSep * UNIT_MM < 320f)
        assertTrue("farmer foulée trop étroite sep=$maxSep", maxSep * UNIT_MM > 80f)
        val hip0 = m.frame(0f).pose.pelvis.x
        val hipMid = m.frame(0.5f).pose.pelvis.x
        assertTrue("farmer progression avant", (hipMid - hip0) * UNIT_MM > 80f)
    }

    @Test
    fun farmerGuideDoesNotDescribeBackwardReturn() {
        val text = javaClass.getResourceAsStream("/guides/farmer.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val low = text.lowercase()
        assertTrue("farmer : cycle / marche", "cycle" in low || "altern" in low || "marche" in low)
        assertTrue("farmer : pas garder les mêmes appuis pour revenir", "gardant les mêmes appuis" !in low)
        assertTrue("farmer : vers l'avant / pas à reculons", "reculons" in low || "vers l'avant" in low)
    }

    @Test
    fun stepUpStartsWithTrailOnFloorAndPelvisAboveBox() {
        val m = DbStepUp3D
        val floor = DbStepUp.floorY
        val top = DbStepUp.boxTop
        val start = m.frame(0f)
        assertTrue("step-up départ invariants", Invariants3.check(start.pose, start.contacts, m.mirrored).ok)
        val drive = start.pose.leg(Side.RIGHT)
        val trail = start.pose.leg(Side.LEFT)
        assertTrue("drive sur box", abs(drive.ball.y - top) < 0.6f)
        assertTrue("trail au sol gap=${trail.ball.y - floor}", abs(trail.ball.y - floor) < 0.6f)
        assertTrue("bassin au-dessus box (${top - start.pose.pelvis.y})",
            (top - start.pose.pelvis.y) * UNIT_MM > 250f)
        val kneeTrail = Angles3.knee(start.pose, Side.LEFT)
        assertTrue("genou trail flexion=$kneeTrail", kneeTrail > -5f)
        val sep = abs(drive.ankle.x - trail.ankle.x)
        assertTrue("pas une fente sep=${sep * UNIT_MM / 10f}cm", sep * UNIT_MM < 450f)
        assertTrue("marche basse ${DbStepUp.BOX_H * UNIT_MM / 10f}cm", DbStepUp.BOX_H * UNIT_MM < 280f)
        phases.forEach { ph ->
            val f = m.frame(ph)
            val inv = Invariants3.check(f.pose, f.contacts, m.mirrored)
            assertTrue("step-up $ph invariants ${inv.breaches} contact=${inv.contactErrorMm}", inv.ok)
        }
    }

    @Test
    fun stepUpGuideMentionsLowBox() {
        val text = javaClass.getResourceAsStream("/guides/db_step_up.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val low = text.lowercase()
        assertTrue("db_step_up : marche basse", "basse" in low)
        assertTrue("db_step_up : sous la hanche / largeur", "hanche" in low || "bassin" in low)
    }
}

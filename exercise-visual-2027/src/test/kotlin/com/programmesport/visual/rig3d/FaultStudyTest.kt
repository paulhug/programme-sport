package com.programmesport.visual.rig3d

import com.programmesport.visual.guide.Guides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fautes expliquées en 3D (EXERCISE-VISUALS-2027 §12.8) : chaque erreur dessinable des cinq guides est
 * montrable, son texte vient du guide, et ce qui change est mesuré sur le gréement à l'endroit que le
 * guide nomme. Rien de biomécanique n'est validé ici.
 */
class FaultStudyTest {
    @Test fun everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords() {
        var count = 0
        val received = mutableMapOf<String, Int>()
        val claude20261107 = mutableMapOf<String, Int>()
        for (m in Motions3D.ALL) {
            val guide = Guides.of(m.exerciseId)!!
            val drawable = guide.errors.filter { e -> e.fault != null || m.faults.any { it.guideErrorId == e.id } }.map { it.id }
            assertEquals(m.exerciseId, drawable, m.faults.map { it.guideErrorId })
            for (f in m.faults) {
                val s = FaultStudies.of(m, f)
                val e = guide.errors.single { it.id == f.guideErrorId }
                assertEquals(e.titleFr, s.titleFr); assertEquals(e.fixFr, s.fixFr); assertEquals(e.seeFr, s.seeFr)
                assertTrue("${f.name} ${s.phase} ∈ ${s.stagePhases}", s.phase in s.stagePhases)
                assertTrue(s.measureFr, s.measureFr.startsWith("En « "))
                assertTrue(s.descriptionFr.contains("Corriger : "))
                if (f.sagittal != null) assertEquals(NamedView.PROFILE, s.view)
                if (m.exerciseId in setOf("bar_row", "bar_rdl", "leg_press", "lat_pulldown", "farmer", "db_step_up")) {
                    received[m.exerciseId] = received.getOrDefault(m.exerciseId, 0) + 1
                } else if (m.exerciseId in setOf("burpee", "box_jump", "front_plank", "goblet_squat", "hip_thrust", "reverse_lunge")) {
                    claude20261107[m.exerciseId] = claude20261107.getOrDefault(m.exerciseId, 0) + 1
                } else count++
            }
        }
        // 16 postures de profil + 4 que seule la 3D dessine (coudes en T sur deux guides, genoux, prise).
        assertEquals(20, count)
        // Preserve the historical cohort and require every fault of the two already-admitted guides.
        assertEquals(mapOf("bar_row" to 1, "bar_rdl" to 2, "leg_press" to 1, "lat_pulldown" to 1, "farmer" to 1, "db_step_up" to 1), received)
        assertEquals(mapOf("burpee" to 2, "box_jump" to 2, "front_plank" to 3, "goblet_squat" to 3, "hip_thrust" to 2, "reverse_lunge" to 1), claude20261107)
    }

    @Test fun whatChangesIsMeasuredWhereTheGuidePointsAndBoundsCrossedAreSaid() {
        fun study(id: String, name: String) = Motions3D.of(id)!!.let { m -> FaultStudies.of(m, m.faults.single { it.name == name }) }
        study("bench", "ELBOWS_FLARED").let {
            assertEquals(NamedView.TOP, it.view); assertEquals("flare", it.readingKey)
            assertTrue(it.measureFr, it.measureFr.contains("67° selon le guide, 90° avec la faute"))
        }
        assertTrue(study("pullup", "GRIP_TOO_WIDE").measureFr.contains("largeur entre les mains : 77 cm selon le guide, 107 cm avec la faute"))
        study("bench", "HIPS_OFF_BENCH").let {
            assertTrue(it.measureFr, it.measureFr.contains("bassin : 8 cm plus haut que selon le guide"))
            assertTrue("${it.beyondFr}", it.beyondFr!!.contains("angle tronc–cuisse -31° (borne -25°)"))
        }
        study("deadlift", "LOCKOUT_HYPEREXTENSION").let { assertEquals("Verrouillage", it.phaseFr); assertTrue(it.beyondFr != null) }
        study("back_squat", "KNEES_IN").let { assertEquals(NamedView.FRONT, it.view); assertEquals("tracking", it.readingKey); assertNull(it.beyondFr) }
        assertTrue(study("bench", "BAR_TOO_LOW").measureFr.contains("la barre : à 13 cm de sa place selon le guide"))
        // Talons levés : les talons quittent le sol (c'est la faute), l'avant-pied y reste.
        val squat = Motions3D.of("back_squat")!!
        val heels = squat.faults.single { it.name == "HEELS_UP" }
        for (ph in listOf(0f, 0.5f, 1f)) {
            val f = squat.frame(ph, heels)
            assertTrue(f.contacts.none { it.labelFr.startsWith("talon") })
            assertTrue(f.contacts.filter { it.labelFr.startsWith("avant-pied") }.all { it.errorMm < 1f })
            assertTrue(f.pose.legs.values.all { it.heel.y < it.ball.y - 1f })
        }
    }
}

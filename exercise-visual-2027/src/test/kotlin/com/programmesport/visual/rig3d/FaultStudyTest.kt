package com.programmesport.visual.rig3d

import com.programmesport.visual.guide.Guides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fautes expliquées en 3D (EXERCISE-VISUALS-2027 §12.8) : chaque erreur dessinable des guides admis est
 * montrable, son texte vient du guide, et ce qui change est mesuré sur le gréement à l'endroit que le
 * guide nomme. Rien de biomécanique n'est validé ici.
 */
class FaultStudyTest {
    /**
     * Catalogue explicite des fautes dessinables des guides **admis** ([Motions3D.ALL]).
     * Remplace l'ancienne constante magique 20 (périmée à 23 dès bar_row/bar_rdl L-CL-40,
     * L-CL-47 admet 4 (burpee/bulgarian/box_jump réservés) → +6 = 29).
     * Garantie ≥ : correspondance guide↔faults, mots du guide, mesure, pas de disparition silencieuse.
     */
    private val expectedDrawableFaults: List<Pair<String, String>> = listOf(
        // Historique (7) — 23 fautes
        "bench" to "HIPS_OFF_BENCH", "bench" to "ELBOWS_FLARED", "bench" to "BAR_TOO_HIGH",
        "bench" to "BAR_TOO_LOW", "bench" to "FEET_UNSTABLE", "bench" to "HEAD_LIFTED",
        "pullup" to "KIPPING", "pullup" to "HALF_REP_PULL", "pullup" to "HEAD_FORWARD_CHIN", "pullup" to "GRIP_TOO_WIDE",
        "back_squat" to "HEELS_UP", "back_squat" to "TORSO_COLLAPSE", "back_squat" to "KNEES_IN",
        "pushup" to "SAGGING_HIPS", "pushup" to "PIKED_HIPS", "pushup" to "HEAD_DROPPED", "pushup" to "ELBOWS_FLARED",
        "deadlift" to "HIPS_SHOOT_UP", "deadlift" to "BAR_AWAY_FROM_LEGS", "deadlift" to "LOCKOUT_HYPEREXTENSION",
        "bar_row" to "ROUNDED_BACK",
        "bar_rdl" to "ROUNDED_BACK", "bar_rdl" to "BAR_AWAY_FROM_LEGS",
        // L-CL-47 proposition (4) — +6
        "farmer" to "TORSO_COLLAPSE",
        "db_step_up" to "TORSO_COLLAPSE",
        "bear_crawl" to "SAGGING_HIPS", "bear_crawl" to "PIKED_HIPS",
        "hanging_knee" to "KIPPING", "hanging_knee" to "HALF_REP_PULL",
    )

    @Test fun everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords() {
        val seen = mutableListOf<Pair<String, String>>()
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
                seen += m.exerciseId to f.name
            }
        }
        assertEquals(
            "catalogue fautes dessinables (pas de disparition / ajout silencieux)",
            expectedDrawableFaults.sortedBy { it.first + it.second },
            seen.sortedBy { it.first + it.second },
        )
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

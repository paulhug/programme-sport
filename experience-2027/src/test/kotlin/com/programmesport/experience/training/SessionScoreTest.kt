package com.programmesport.experience.training

import com.programmesport.experience.training.TrainingDemo.exercises
import com.programmesport.experience.training.TrainingDemo.hyrox
import com.programmesport.experience.training.TrainingDemo.hyroxChain
import com.programmesport.experience.training.TrainingDemo.run
import com.programmesport.experience.training.TrainingDemo.upper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Partition de séance (Entraînement 2027) : rythme prévu, jamais un fait ; chaque instant se lit. */
class SessionScoreTest {
    private val preview = PlanPreviews.of(upper, exercises)
    private val score = SessionScores.of(preview.blocks)!!

    @Test fun everySetIsABeatAndRestsAreThePrescribedOnes() {
        // 14 séries prévues = 14 battements de travail.
        assertEquals(14, score.work.size)
        // Les battements se suivent sans trou ni chevauchement, dans l'ordre des étapes.
        assertEquals(0, score.beats.first().startS)
        assertTrue(score.beats.zipWithNext().all { (a, b) -> a.endS == b.startS && a.step <= b.step })
        assertEquals(score.totalS, score.beats.last().endS)
        // Le repos d'une étape est exactement celui prescrit, entre ses séries seulement (pas après la dernière).
        upper.steps.forEachIndexed { i, step ->
            val rests = score.beats.filter { it.step == i && it.kind == BeatKind.REST }
            assertEquals(if (step.rest > 0) step.sets - 1 else 0, rests.size)
            rests.forEach { assertEquals(step.rest, it.seconds) }
        }
        // Même total, à l'arrondi près, que l'estimation de l'aperçu.
        val estimated = preview.blocks.flatMap { it.steps }.sumOf { it.prescription.estimatedSeconds }
        assertTrue("${score.totalS} vs $estimated", kotlin.math.abs(score.totalS - estimated) <= upper.steps.sumOf { it.sets })
    }

    @Test fun eachMomentSaysWhatYouWouldBeDoing() {
        val firstWork = score.work.first { score.steps[it.step].sets > 1 }
        val m = score.at(firstWork.startS + 1)
        assertEquals(BeatKind.WORK, m.beat.kind)
        assertTrue(m.textFr, m.textFr.contains("série 1 sur"))
        val rest = score.beats.first { it.kind == BeatKind.REST }
        val r = score.at(rest.startS)
        assertTrue(r.textFr, r.textFr.startsWith("Repos ") && r.textFr.contains("avant la série 2"))
        assertEquals("au début", score.at(0).clockFr)
        assertTrue(score.at(score.totalS + 500).beat == score.beats.last())
        // L'estimation est dite, une fois.
        assertTrue(score.noteFr.contains("prévues") && score.noteFr.contains("estimée"))
        assertTrue(score.descriptionFr.startsWith("Partition prévue de la séance"))
        assertTrue(score.shareFr, score.shareFr.contains("d'effort") && score.shareFr.contains("de repos"))
    }

    @Test fun runningPlansAndEmptyPlansStayHonest() {
        val r = SessionScores.of(PlanPreviews.of(run, exercises).blocks)!!
        assertTrue(r.work.isNotEmpty())
        assertNull(SessionScores.of(emptyList()))
    }

    /** D1 : phases successives, transition fondée comptée, transition inconnue jamais dessinée en durée. */
    @Test fun aChainedSessionKeepsItsPhasesAndNeverInventsATransition() {
        val blocks = PlanPreviews.of(hyrox, exercises).blocks
        val plain = SessionScores.of(blocks)!!
        val chained = SessionScores.of(blocks, hyroxChain)!!
        assertEquals(listOf("p1", "p2", "p3", "p4"), chained.phases.map { it.id })
        val transitions = chained.beats.filter { it.kind == BeatKind.TRANSITION }
        assertEquals(3, transitions.size)
        assertEquals(listOf(30, 0, 0), transitions.map { it.seconds })
        assertEquals(2, chained.unknownTransitions)
        // Seule la durée fondée s'ajoute au temps ; les inconnues ne comptent pas.
        assertEquals(plain.totalS + 30, chained.totalS)
        assertTrue(chained.beats.zipWithNext().all { (a, b) -> a.endS == b.startS })
        assertTrue(chained.shareFr, chained.shareFr.contains("de transition") && chained.shareFr.contains("2 transitions de durée inconnue, non comptées"))
        assertTrue(chained.descriptionFr.contains("4 phases"))
        val known = chained.moment(transitions[0])
        assertEquals("Transition Course 1 → Station · Wall ball · 30 s (objectif explicite)", known.textFr)
        assertNull(known.phaseFr)
        assertTrue(chained.moment(transitions[1]).textFr.endsWith("· durée inconnue"))
        // Chaque série dit sa phase ; l'échauffement n'en a pas.
        val run2 = chained.work.first { it.step == chained.phases[2].firstStep }
        assertEquals("Phase 3 sur 4 · Course 2", chained.moment(run2).phaseFr)
        assertNull(chained.at(0).phaseFr)
        // Les bornes de phase suivent les étapes.
        chained.phases.zipWithNext().forEach { (a, b) -> assertTrue(a.endS <= b.startS && a.lastStep < b.firstStep) }
        // Sans chaîne, la partition est inchangée.
        assertTrue(plain.phases.isEmpty())
        assertFalse(plain.beats.any { it.kind == BeatKind.TRANSITION })
    }

    @Test fun aChainedPlanRefusesInventedOrIncoherentTransitions() {
        val p1 = ChainedPhase("a", 1, "run", "Course", listOf("s1"))
        val p2 = ChainedPhase("b", 2, "bike", "Vélo", listOf("s2"))
        val p3 = ChainedPhase("c", 3, "run", "Course", listOf("s3"))
        assertThrows(IllegalArgumentException::class.java) { ChainedPlan(listOf(p1, p2), listOf(ChainedTransition("a", "b", 120, null))) }
        assertThrows(IllegalArgumentException::class.java) { ChainedPlan(listOf(p1, p2, p3), listOf(ChainedTransition("a", "c"))) }
        assertThrows(IllegalArgumentException::class.java) { ChainedPlan(listOf(p1, p2.copy(stepIds = listOf("s1")))) }
        assertThrows(IllegalArgumentException::class.java) { ChainedPlan(listOf(p1)) }
        val plan = ChainedPlan(listOf(p1, p2, p3))
        assertNull("absente du plan = inconnue", plan.after("a")!!.plannedSeconds)
        assertNull(plan.after("c"))
        assertEquals("Phase 2 sur 3 · Vélo", plan.positionFr(p2))
        assertEquals("Transition Course → Vélo · durée inconnue", ChainedPlans.transitionFr(plan, plan.after("a")!!))
    }
}

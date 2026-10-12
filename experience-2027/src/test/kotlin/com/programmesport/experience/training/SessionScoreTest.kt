package com.programmesport.experience.training

import com.programmesport.experience.training.TrainingDemo.exercises
import com.programmesport.experience.training.TrainingDemo.run
import com.programmesport.experience.training.TrainingDemo.upper
import org.junit.Assert.assertEquals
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
}

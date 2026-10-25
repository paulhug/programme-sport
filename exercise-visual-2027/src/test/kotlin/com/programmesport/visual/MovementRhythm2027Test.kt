package com.programmesport.visual

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MovementRhythm2027Test {
    @Test fun holdsCarriesAndCyclesNeverGetRepetitionPhases() {
        assertEquals(listOf("1 · Installer", "2 · Tenir", "3 · Relâcher"), MovementRhythm2027.labelsFr(MovementRhythm2027.of("front_plank", "core"), 3))
        assertEquals(listOf("1 · Installer", "2 · Tenir", "3 · Relâcher"), MovementRhythm2027.labelsFr(MovementRhythm2027.of("dead_hang", "hold"), 3))
        assertEquals(listOf("1 · Saisir", "2 · Marcher", "3 · Poser"), MovementRhythm2027.labelsFr(MovementRhythm2027.of("farmer", "carry"), 3))
        assertEquals(listOf("1 · Position", "2 · Position"), MovementRhythm2027.labelsFr(MovementRhythm2027.of("run", "run"), 2))
        assertEquals(listOf("1 · Départ", "2 · Geste", "3 · Retour"), MovementRhythm2027.labelsFr(MovementRhythm2027.of("squat", "strength"), 3))
        assertEquals(listOf("1 · Étape", "2 · Étape"), MovementRhythm2027.labelsFr(MovementRhythm.REPETITION, 2))
        assertEquals(listOf("1 · Position", "2 · Position", "3 · Position"), MovementRhythm2027.labelsFr(MovementRhythm2027.of("arm_circle", "warmup"), 3))
        assertNull(MovementRhythm2027.noteFr(MovementRhythm.REPETITION))
    }

    @Test fun everyAuthoredHoldInTheRepositoryIsClassifiedAsAHold() {
        listOf("front_plank", "hollow_hold", "l_sit", "arch_hold", "dead_hang").forEach { id ->
            assertTrue(id, IllustrationReview2027.authored(id) != null)
        }
    }

    @Test fun keyPointsAreTheChecksOfTheShownFrame() {
        val spec = IllustrationReview2027.authored("chinup")!!.spec
        val top = MovementRhythm2027.keyPointsFr(spec, 1)
        assertTrue(top.isNotEmpty())
        assertTrue(top.all { cue -> spec.checks.any { it.cueFr == cue } })
    }
}

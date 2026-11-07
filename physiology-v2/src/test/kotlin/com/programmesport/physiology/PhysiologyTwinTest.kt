package com.programmesport.physiology

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Façade du jumeau : assemblage, déterminisme, listes de données utilisées et
 * manquantes. Le scénario long vit dans TwelveWeeksScenarioTest.
 */
class PhysiologyTwinTest {
    private val day = LocalDate.of(2026, 11, 7)

    /** 8 semaines complètes : séances 4×/semaine, santé quotidienne (jour J compris), tout est publiable. */
    private fun fullInputs(): PhysiologyInputs {
        val sessions = (1..56L).mapNotNull { i ->
            val d = day.minusDays(i)
            if (d.dayOfWeek.value in setOf(2, 4, 6, 7)) SessionLogInput("s-$d", d, 3600, 6.0) else null
        }
        val rhr = (0..55L).map { RestingHrInput(day.minusDays(it), 54.0) }
        val hrv = (0..55L).map { HrvInput(day.minusDays(it), 48.0) }
        val nights = (0..55L).map { SleepNightInput(day.minusDays(it), 7L * 3600 + 30 * 60) }
        return PhysiologyInputs(sessions, nights, rhr, hrv)
    }

    @Test
    fun fullJournalPublishesEverything() {
        val evaluation = PhysiologyTwin.evaluate(fullInputs(), PhysiologyMoment(day))
        assertTrue(evaluation.balance.chronic != null)
        assertTrue(evaluation.balance.acute != null)
        assertEquals(RecoveryLabel.NORMAL, evaluation.recovery.state)
        assertEquals(AdviceLabel.MAINTAIN, evaluation.advice.label)
        assertEquals(ConfidenceLevel.HIGH, evaluation.confidence.level)
        assertTrue(evaluation.used.any { it.endsWith("séance(s) à charge connue sur 42 jours.") })
        assertTrue(evaluation.used.any { it.contains("Fréquence au repos : référence de 28 jours") })
        assertTrue(evaluation.missing.isEmpty())
    }

    @Test
    fun evaluationIsDeterministic() {
        val inputs = fullInputs()
        val a = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        val b = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(a, b)
    }

    @Test
    fun emptyInputsLeaveEverythingUnknown() {
        val evaluation = PhysiologyTwin.evaluate(PhysiologyInputs(), PhysiologyMoment(day))
        assertEquals(ConfidenceLevel.INSUFFICIENT, evaluation.confidence.level)
        assertEquals(RecoveryLabel.UNKNOWN, evaluation.recovery.state)
        assertEquals(AdviceLabel.UNKNOWN, evaluation.advice.label)
        assertTrue(evaluation.loads.isEmpty())
        assertTrue(evaluation.missing.any { it.contains("Aucune séance") })
    }

    @Test
    fun overallConfidenceIsTheLowestPublishedPart() {
        // Équilibre solide (VFC et sommeil normaux) mais la FC de ce matin est
        // impossible : elle est écartée, la récupération est dégradée, l'ensemble suit.
        val inputs = fullInputs().let {
            it.copy(restingHeartRates = it.restingHeartRates.filterNot { v -> v.day == day } + RestingHrInput(day, 250.0))
        }
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(ConfidenceLevel.LOW, evaluation.recovery.confidence.level)
        assertEquals(ConfidenceLevel.LOW, evaluation.confidence.level)
        assertTrue(evaluation.missing.any { it.contains("valeur impossible écartée") })
    }

    @Test
    fun loadsWindowCoversChronicDaysOnly() {
        // La fenêtre ne liste que les jours ouverts par une séance réalisée, dans les
        // 42 jours finissant la veille.
        val evaluation = PhysiologyTwin.evaluate(fullInputs(), PhysiologyMoment(day))
        val expectedDays = fullInputs().sessions.map { it.day }
            .filter { it >= day.minusDays(42) && it < day }
            .distinct()
        assertEquals(expectedDays.size, evaluation.loads.size)
        assertEquals(expectedDays.min(), evaluation.loads.first().day)
        assertEquals(expectedDays.max(), evaluation.loads.last().day)
    }

    @Test
    fun momentIsAParameterNotAClock() {
        // Mêmes données, un autre jour : les composantes dépendent du paramètre,
        // jamais d'une horloge interne.
        val inputs = fullInputs()
        val today = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        val yesterday = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day.minusDays(1)))
        assertEquals(day, today.day)
        assertEquals(day.minusDays(1), yesterday.day)
    }
}

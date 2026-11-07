package com.programmesport.physiology

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verrou des trois journées types de EXEMPLES.md : les phrases ci-dessous sont la
 * sortie exacte du moteur, mot pour mot.
 */
class ExamplesLockTest {

    @Test
    fun freshDaySaysPush() {
        val evaluation = PhysiologyTwin.evaluate(ExamplesDemo.fresh(), PhysiologyMoment(ExamplesDemo.day))
        assertEquals(RecoveryLabel.FRESH, evaluation.recovery.state)
        assertEquals(AdviceLabel.PUSH, evaluation.advice.label)
        assertEquals(
            "Tu peux pousser aujourd'hui : ton état de récupération est frais et ta charge récente reste proche de ton niveau habituel",
            evaluation.advice.reasons.single().substringBefore(" (+"),
        )
        assertTrue(evaluation.recovery.reasons.contains("Ta nuit a été plus longue que d'habitude : 8 h 15, contre 7 h 30 en moyenne."))
        assertTrue(evaluation.recovery.reasons.any { it.startsWith("Ta fréquence au repos : 50 bpm, contre 54 en moyenne") })
        assertTrue(evaluation.recovery.reasons.any { it.startsWith("Ta variabilité cardiaque : 60 ms, contre 48 en moyenne") })
        assertEquals(ConfidenceLevel.HIGH, evaluation.confidence.level)
    }

    @Test
    fun tiredDaySaysLighten() {
        val evaluation = PhysiologyTwin.evaluate(ExamplesDemo.tired(), PhysiologyMoment(ExamplesDemo.day))
        assertEquals(RecoveryLabel.TIRED, evaluation.recovery.state)
        assertEquals(AdviceLabel.LIGHTEN, evaluation.advice.label)
        assertEquals(
            "Aujourd'hui, allège la séance : ton état de récupération est fatigué.",
            evaluation.advice.reasons.first(),
        )
        assertTrue(evaluation.recovery.reasons.contains("Ta nuit a été courte : 5 h 40, contre 7 h 30 en moyenne."))
        assertTrue(evaluation.recovery.reasons.any { it.startsWith("Ta fréquence au repos : 59 bpm, contre 54 en moyenne") })
        assertTrue(evaluation.recovery.reasons.any { it.startsWith("Ta variabilité cardiaque : 34 ms, contre 48 en moyenne") })
        assertEquals(ConfidenceLevel.HIGH, evaluation.confidence.level)
    }

    @Test
    fun unknownDaySaysNothing() {
        val evaluation = PhysiologyTwin.evaluate(ExamplesDemo.unknown(), PhysiologyMoment(ExamplesDemo.day))
        assertEquals(RecoveryLabel.UNKNOWN, evaluation.recovery.state)
        assertEquals(AdviceLabel.UNKNOWN, evaluation.advice.label)
        assertEquals(
            "Recommandation inconnue : ton état de récupération et ton équilibre de charge sont inconnus.",
            evaluation.advice.reasons.single(),
        )
        assertTrue(evaluation.recovery.reasons.contains("Pas assez de mesures ce matin : ton état de récupération est inconnu."))
        assertTrue(evaluation.missing.contains("Aucune séance réalisée dans le journal."))
        assertEquals(ConfidenceLevel.INSUFFICIENT, evaluation.confidence.level)
    }

    @Test
    fun realJournalDayIsFreshWithSleepListedAsMissing() {
        // Journée calculée depuis le journal réel de test : l'adaptateur traduit les
        // Activity terminées et les mesures rhr/hrv ; le sommeil agrégé du journal V1
        // est ignoré et listé dans les données manquantes.
        val translation = ExamplesDemo.realJournal()
        val evaluation = PhysiologyTwin.evaluate(translation.inputs, PhysiologyMoment(ExamplesDemo.day))
        assertEquals(RecoveryLabel.FRESH, evaluation.recovery.state)
        assertEquals(AdviceLabel.PUSH, evaluation.advice.label)
        assertEquals(ConfidenceLevel.MEDIUM, evaluation.confidence.level) // deux signaux, pas de sommeil
        assertTrue(translation.ignored.single().startsWith("Sommeil du journal : 56 agrégats quotidiens découpés à minuit"))
        assertTrue(evaluation.used.any { it.endsWith("séances à charge connue sur 42 jours.") })
    }
}

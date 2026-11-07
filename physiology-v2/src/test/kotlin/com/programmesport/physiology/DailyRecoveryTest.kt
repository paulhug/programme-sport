package com.programmesport.physiology

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Récupération du jour (METHODES.md §3). Références construites à la main :
 * valeurs constantes sur 28 jours (dispersion nulle → plancher de dispersion
 * appliqué), puis un matin qui s'écarte nettement de la référence.
 */
class DailyRecoveryTest {
    private val day = LocalDate.of(2026, 11, 7)

    private fun rhrHistory(days: Int, bpm: Double, from: Long = 1): List<RestingHrInput> =
        (from..from + days - 1).map { RestingHrInput(day.minusDays(it), bpm) }

    private fun hrvHistory(days: Int, ms: Double): List<HrvInput> =
        (1..days.toLong()).map { HrvInput(day.minusDays(it), ms) }

    private fun nightHistory(days: Int, hours: Int, minutes: Int): List<SleepNightInput> =
        (1..days.toLong()).map { SleepNightInput(day.minusDays(it), (hours * 3600 + minutes * 60).toLong()) }

    @Test
    fun higherRestingHrThanUsualIsUnfavorable() {
        // Référence plate à 50 bpm (σ = 0 → plancher 1 bpm) ; matin à 55 : z = +5 ≥ +1.
        val inputs = PhysiologyInputs(restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 55.0))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val rhr = recovery.signals.single { it.kind == SignalKind.RESTING_HEART_RATE }
        assertEquals(SignalOutcome.UNFAVORABLE, rhr.outcome)
        assertEquals(
            "Ta fréquence au repos : 55 bpm, contre 50 en moyenne sur tes 28 derniers jours : plus haute que d'habitude.",
            rhr.reasons.single(),
        )
        // Un seul signal exploitable : pas d'état.
        assertEquals(RecoveryLabel.UNKNOWN, recovery.state)
    }

    @Test
    fun lowerRestingHrThanUsualIsFavorable() {
        val inputs = PhysiologyInputs(restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 45.0))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val rhr = recovery.signals.single { it.kind == SignalKind.RESTING_HEART_RATE }
        assertEquals(SignalOutcome.FAVORABLE, rhr.outcome)
        assertTrue(rhr.reasons.single().contains("plus basse que d'habitude"))
    }

    @Test
    fun lowerHrvThanUsualIsUnfavorable() {
        // Référence plate à 60 ms ; matin à 30 ms : ln(30) − ln(60) = −ln 2 ≈ −0,69 ;
        // σ nul → plancher 0,1 : z ≈ −6,9 ≤ −1.
        val inputs = PhysiologyInputs(hrv = hrvHistory(28, 60.0) + HrvInput(day, 30.0))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val hrv = recovery.signals.single { it.kind == SignalKind.HEART_RATE_VARIABILITY }
        assertEquals(SignalOutcome.UNFAVORABLE, hrv.outcome)
        assertEquals(
            "Ta variabilité cardiaque : 30 ms, contre 60 en moyenne sur tes 28 derniers jours : plus basse que d'habitude.",
            hrv.reasons.single(),
        )
    }

    @Test
    fun higherHrvThanUsualIsFavorable() {
        val inputs = PhysiologyInputs(hrv = hrvHistory(28, 60.0) + HrvInput(day, 90.0))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val hrv = recovery.signals.single { it.kind == SignalKind.HEART_RATE_VARIABILITY }
        assertEquals(SignalOutcome.FAVORABLE, hrv.outcome)
    }

    @Test
    fun shortNightIsUnfavorableWithExactWords() {
        // Référence : 28 nuits à 7 h 30 ; nuit du jour : 5 h 40 (−110 min ≤ −60).
        val inputs = PhysiologyInputs(nights = nightHistory(28, 7, 30) + SleepNightInput(day, 5L * 3600 + 40 * 60))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val sleep = recovery.signals.single { it.kind == SignalKind.SLEEP }
        assertEquals(SignalOutcome.UNFAVORABLE, sleep.outcome)
        assertEquals("Ta nuit a été courte : 5 h 40, contre 7 h 30 en moyenne.", sleep.reasons.single())
    }

    @Test
    fun slightlyShortNightAboveSevenHoursStaysNormal() {
        // Nuit de 7 h 00 (≥ 7 h) à 30 min sous la référence 7 h 30 : normale.
        val inputs = PhysiologyInputs(nights = nightHistory(28, 7, 30) + SleepNightInput(day, 7L * 3600))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val sleep = recovery.signals.single { it.kind == SignalKind.SLEEP }
        assertEquals(SignalOutcome.NORMAL, sleep.outcome)
    }

    @Test
    fun twoUnfavorableSignalsMakeTired() {
        // FC au repos haute + VFC basse + nuit normale : fatigué.
        val inputs = PhysiologyInputs(
            restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 55.0),
            hrv = hrvHistory(28, 60.0) + HrvInput(day, 30.0),
            nights = nightHistory(28, 7, 30) + SleepNightInput(day, 7L * 3600 + 25 * 60),
        )
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(RecoveryLabel.TIRED, recovery.state)
        assertEquals(ConfidenceLevel.HIGH, recovery.confidence.level)
        assertTrue(recovery.reasons.any { it.startsWith("Ta nuit :") })
    }

    @Test
    fun twoFavorableSignalsWithoutUnfavorableMakeFresh() {
        val inputs = PhysiologyInputs(
            restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 45.0),
            hrv = hrvHistory(28, 60.0) + HrvInput(day, 95.0),
        )
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(RecoveryLabel.FRESH, recovery.state)
        assertEquals(ConfidenceLevel.MEDIUM, recovery.confidence.level)
    }

    @Test
    fun mixedSignalsMakeNormal() {
        // Un favorable (VFC haute), un défavorable (nuit courte), un normal (FC) : normal.
        val inputs = PhysiologyInputs(
            restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 50.0),
            hrv = hrvHistory(28, 60.0) + HrvInput(day, 95.0),
            nights = nightHistory(28, 7, 30) + SleepNightInput(day, 5L * 3600 + 40 * 60),
        )
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(RecoveryLabel.NORMAL, recovery.state)
    }

    @Test
    fun oneSignalOnlyNeverConcludes() {
        // Seule la FC existe (et est défavorable) : pas d'état, mais l'information est dite.
        val inputs = PhysiologyInputs(restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 55.0))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(RecoveryLabel.UNKNOWN, recovery.state)
        assertTrue(recovery.reasons.any { it.contains("Une seule mesure exploitable") })
        assertTrue(recovery.missing.any { it.contains("Pas de variabilité cardiaque") })
        assertTrue(recovery.missing.any { it.contains("Pas de sommeil") })
    }

    @Test
    fun noHealthDataAtAllIsUnknown() {
        val recovery = DailyRecovery.evaluate(PhysiologyInputs(), PhysiologyMoment(day))
        assertEquals(RecoveryLabel.UNKNOWN, recovery.state)
        assertEquals(ConfidenceLevel.INSUFFICIENT, recovery.confidence.level)
        assertTrue(recovery.reasons.any { it.contains("Pas assez de mesures ce matin") })
    }

    @Test
    fun tooShortReferenceKeepsSignalUnknown() {
        // 13 jours d'historique seulement : la comparaison est impossible.
        val inputs = PhysiologyInputs(restingHeartRates = rhrHistory(13, 50.0) + RestingHrInput(day, 55.0))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val rhr = recovery.signals.single { it.kind == SignalKind.RESTING_HEART_RATE }
        assertEquals(SignalOutcome.UNKNOWN, rhr.outcome)
        assertTrue(rhr.reasons.single().contains("13 jour(s) sur 14"))
        assertTrue(recovery.missing.any { it.contains("pas assez d'historique (13 jours sur 14)") })
    }

    @Test
    fun aberrantRestingHrValuesAreDiscardedNeverUsed() {
        // 0 bpm et 250 bpm : hors des bornes 30–150, écartés ; le matin reste sans signal FC.
        val inputs = PhysiologyInputs(
            restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 0.0) + RestingHrInput(day, 250.0),
            hrv = hrvHistory(28, 60.0) + HrvInput(day, 60.0),
            nights = nightHistory(28, 7, 30) + SleepNightInput(day, 7L * 3600 + 30 * 60),
        )
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val rhr = recovery.signals.single { it.kind == SignalKind.RESTING_HEART_RATE }
        assertEquals(SignalOutcome.DISCARDED, rhr.outcome)
        assertEquals("Fréquence au repos annoncée hors bornes possibles : valeur écartée.", rhr.reasons.single())
        assertTrue(recovery.missing.any { it.contains("valeur impossible écartée") })
        // FC écartée, mais VFC et sommeil normaux : deux signaux connus, état normal.
        assertEquals(RecoveryLabel.NORMAL, recovery.state)
        assertEquals(ConfidenceLevel.LOW, recovery.confidence.level) // dégradée par la valeur écartée
    }

    @Test
    fun aberrantHrvAndSleepAreDiscarded() {
        val inputs = PhysiologyInputs(
            restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 50.0),
            hrv = hrvHistory(28, 60.0) + HrvInput(day, 500.0),
            nights = nightHistory(28, 7, 30) + SleepNightInput(day, 30L * 3600),
        )
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(SignalOutcome.DISCARDED, recovery.signals.single { it.kind == SignalKind.HEART_RATE_VARIABILITY }.outcome)
        assertEquals(SignalOutcome.DISCARDED, recovery.signals.single { it.kind == SignalKind.SLEEP }.outcome)
        assertEquals(RecoveryLabel.UNKNOWN, recovery.state)
    }

    @Test
    fun sameDayAberrantAndValidValueUsesValidOne() {
        // Une valeur aberrante ET une valeur plausible le même matin : seule la
        // plausible est retenue, l'aberrante est ignorée sans invention.
        val inputs = PhysiologyInputs(
            restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 250.0) + RestingHrInput(day, 50.0),
            hrv = hrvHistory(28, 60.0) + HrvInput(day, 60.0),
            nights = nightHistory(28, 7, 30) + SleepNightInput(day, 7L * 3600 + 30 * 60),
        )
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val rhr = recovery.signals.single { it.kind == SignalKind.RESTING_HEART_RATE }
        assertEquals(SignalOutcome.NORMAL, rhr.outcome)
        assertEquals(RecoveryLabel.NORMAL, recovery.state)
    }

    @Test
    fun missingMorningMeasureIsUnknownNotInterpolated() {
        // Historique complet, mais aucune mesure ce matin : signal inconnu.
        val inputs = PhysiologyInputs(
            restingHeartRates = rhrHistory(28, 50.0),
            hrv = hrvHistory(28, 60.0) + HrvInput(day, 60.0),
        )
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(SignalOutcome.UNKNOWN, recovery.signals.single { it.kind == SignalKind.RESTING_HEART_RATE }.outcome)
        assertTrue(recovery.missing.contains("Pas de fréquence au repos ce matin."))
    }

    @Test
    fun referenceExcludesTheEvaluatedDay() {
        // Un matin très haut n'entre jamais dans sa propre référence : la moyenne
        // de référence reste 50 même si le jour J est compté dans les mesures.
        val inputs = PhysiologyInputs(restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 55.0))
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        val rhr = recovery.signals.single { it.kind == SignalKind.RESTING_HEART_RATE }
        assertTrue(rhr.reasons.single().contains("contre 50 en moyenne"))
    }

    @Test
    fun longNightIsFavorable() {
        // +50 min au-dessus de la référence (8 h 20 vs 7 h 30) : favorable.
        val inputs = PhysiologyInputs(
            nights = nightHistory(28, 7, 30) + SleepNightInput(day, 8L * 3600 + 20 * 60),
            restingHeartRates = rhrHistory(28, 50.0) + RestingHrInput(day, 45.0),
        )
        val recovery = DailyRecovery.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(SignalOutcome.FAVORABLE, recovery.signals.single { it.kind == SignalKind.SLEEP }.outcome)
        assertEquals(RecoveryLabel.FRESH, recovery.state)
        assertTrue(recovery.signals.single { it.kind == SignalKind.SLEEP }.reasons.single().contains("plus longue que d'habitude"))
    }
}

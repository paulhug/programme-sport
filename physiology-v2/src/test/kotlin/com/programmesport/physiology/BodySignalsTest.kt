package com.programmesport.physiology

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Signaux du corps et lignes de base personnelles (PROMPT-GLM-3 §2.A). Les
 * références sont construites à la main : valeurs constantes sur 28 jours
 * (dispersion nulle → plancher), puis des jours qui sortent de la zone.
 */
class BodySignalsTest {
    private val day = LocalDate.of(2026, 11, 7)

    private fun nights(days: Int, hours: Int, minutes: Int, from: Long = 1, shortFromDay: LocalDate? = null, shortHours: Int = 5, shortMinutes: Int = 10) =
        (from..from + days - 1).map { i ->
            val d = day.minusDays(i)
            val short = shortFromDay != null && !d.isBefore(shortFromDay)
            SleepNightInput(d, ((if (short) shortHours else hours) * 3600 + (if (short) shortMinutes else minutes) * 60).toLong())
        }

    private fun rhr(days: Int, bpm: Double, from: Long = 1, hour: Int? = 6, highFromDay: LocalDate? = null, highBpm: Double = 60.0) =
        (from..from + days - 1).map { i ->
            val d = day.minusDays(i)
            val high = highFromDay != null && !d.isBefore(highFromDay)
            RestingHrInput(d, if (high) highBpm else bpm, if (d == day) hour else 6)
        }

    private fun hrv(days: Int, ms: Double, from: Long = 1, lowFromDay: LocalDate? = null, lowMs: Double = 32.0) =
        (from..from + days - 1).map { i ->
            val d = day.minusDays(i)
            val low = lowFromDay != null && !d.isBefore(lowFromDay)
            HrvInput(d, if (low) lowMs else ms, 6)
        }

    private fun steps(days: Int, count: Double, from: Long = 1) =
        (from..from + days - 1).map { StepsInput(day.minusDays(it), count) }

    @Test
    fun normalWeekStaysWithinEveryZone() {
        val inputs = PhysiologyInputs(
            nights = nights(28, 7, 30) + SleepNightInput(day, 7L * 3600 + 30 * 60),
            restingHeartRates = rhr(28, 54.0) + RestingHrInput(day, 54.0, 6),
            hrv = hrv(28, 48.0) + HrvInput(day, 48.0, 6),
            steps = steps(28, 9000.0) + StepsInput(day, 9000.0),
        )
        val result = BodySignals.evaluate(inputs, PhysiologyMoment(day))
        result.signals.forEach { assertEquals("$it", ZonePosition.WITHIN, it.position) }
        assertTrue(result.qualityNotes.isEmpty())
        assertTrue(result.missing.isEmpty())
    }

    @Test
    fun veryShortNightIsBelowItsZoneWithStreak() {
        val inputs = PhysiologyInputs(nights = nights(28, 7, 30) + SleepNightInput(day, 5L * 3600 + 10 * 60))
        val sleep = BodySignals.evaluate(inputs, PhysiologyMoment(day)).signal(BodySignalKind.SLEEP)
        assertEquals(ZonePosition.BELOW, sleep.position)
        assertEquals(1, sleep.unusualDaysStreak)
        assertTrue(sleep.reasons.single().startsWith("Ta nuit : 5 h 10, sous ta zone habituelle"))
    }

    @Test
    fun threeRisingRestingDaysMakeAStreakOfThree() {
        // Zone : 54 ± 1 (plancher de dispersion) → borne haute 55 ; 60 bpm trois
        // jours de suite (jour évalué, hier, avant-hier) → série de 3.
        val inputs = PhysiologyInputs(restingHeartRates = rhr(29, 54.0, from = 0, highFromDay = day.minusDays(2)))
        val rhrSignal = BodySignals.evaluate(inputs, PhysiologyMoment(day)).signal(BodySignalKind.RESTING_HEART_RATE)
        assertEquals(ZonePosition.ABOVE, rhrSignal.position)
        assertEquals(3, rhrSignal.unusualDaysStreak)
    }

    @Test
    fun hrvDropAloneIsBelowTheZoneOnTheWeeklyMean() {
        // VFC à 48 ms pendant 28 jours, puis 32 ms les 7 derniers jours : la moyenne
        // hebdomadaire de ln(RMSSD) passe sous la zone (autour de ln 48).
        val inputs = PhysiologyInputs(hrv = hrv(35, 48.0, lowFromDay = day.minusDays(6)))
        val hrvSignal = BodySignals.evaluate(inputs, PhysiologyMoment(day)).signal(BodySignalKind.HEART_RATE_VARIABILITY)
        assertEquals(ZonePosition.BELOW, hrvSignal.position)
        assertTrue(hrvSignal.reasons.single().contains("7 derniers jours"))
        assertTrue(hrvSignal.reasons.single().contains("sous ta zone habituelle"))
    }

    @Test
    fun forgottenWatchTwoDaysStillAllowsTheWeeklyMean() {
        // Le jour est mesuré, puis deux jours sans mesure : 5 jours sur 7, la
        // moyenne hebdomadaire vit (compliance ≥ 5/7, Plews 2014). Un troisième
        // jour manquant (4/7) la rend inconnue.
        val withTwoHoles = hrv(29, 48.0, from = 0).filterNot { it.day == day.minusDays(1) || it.day == day.minusDays(2) }
        val result = BodySignals.evaluate(PhysiologyInputs(hrv = withTwoHoles), PhysiologyMoment(day))
        assertEquals(ZonePosition.WITHIN, result.signal(BodySignalKind.HEART_RATE_VARIABILITY).position)

        val withThreeHoles = hrv(29, 48.0, from = 0).filterNot { it.day == day.minusDays(1) || it.day == day.minusDays(2) || it.day == day.minusDays(3) }
        val dropped = BodySignals.evaluate(PhysiologyInputs(hrv = withThreeHoles), PhysiologyMoment(day))
        val hrvSignal = dropped.signal(BodySignalKind.HEART_RATE_VARIABILITY)
        assertEquals(ZonePosition.UNKNOWN, hrvSignal.position)
        assertNull(hrvSignal.recent)
        assertTrue(dropped.missing.any { it.contains("seulement 4 jours de mesure sur les 7 derniers") })
    }

    @Test
    fun duplicateNightFromTwoSourcesKeepsTheLongest() {
        val base = nights(28, 7, 30)
        val inputs = PhysiologyInputs(
            nights = base + SleepNightInput(day, 7L * 3600 + 45 * 60) + SleepNightInput(day, 7L * 3600 + 35 * 60),
        )
        val result = BodySignals.evaluate(inputs, PhysiologyMoment(day))
        val sleep = result.signal(BodySignalKind.SLEEP)
        assertEquals((7L * 3600 + 45 * 60).toDouble(), sleep.recent!!, 1e-9)
        assertTrue(result.qualityNotes.single().contains("deux mesures proches de la même nuit"))
        assertTrue(result.qualityNotes.single().contains("la plus longue fait foi"))
    }

    @Test
    fun shortNapSegmentIsNamedAndIgnored() {
        val base = nights(28, 7, 30)
        val inputs = PhysiologyInputs(nights = base + SleepNightInput(day, 7L * 3600 + 30 * 60) + SleepNightInput(day, 45 * 60))
        val result = BodySignals.evaluate(inputs, PhysiologyMoment(day))
        assertTrue(result.qualityNotes.single().contains("une sieste de 45 min n'entre pas dans la nuit principale"))
        assertEquals((7L * 3600 + 30 * 60).toDouble(), result.signal(BodySignalKind.SLEEP).recent!!, 1e-9)
    }

    @Test
    fun unusuallyLateMeasureIsDiscarded() {
        // Habitude : mesure à 6 h ; aujourd'hui, mesure à 22 h : plus de 3 h
        // d'écart → écartée et listée, jamais utilisée.
        val base = rhr(28, 54.0).filterNot { it.day == day }
        val inputs = PhysiologyInputs(restingHeartRates = base + RestingHrInput(day, 54.0, 22))
        val result = BodySignals.evaluate(inputs, PhysiologyMoment(day))
        val rhrSignal = result.signal(BodySignalKind.RESTING_HEART_RATE)
        assertEquals(ZonePosition.UNKNOWN, rhrSignal.position)
        assertTrue(rhrSignal.dayDataDiscarded)
        assertTrue(result.qualityNotes.single().contains("mesurée à 22 h"))
        assertTrue(result.missing.any { it.contains("écartée (heure inhabituelle)") })

        // Cohérence des couches : la donnée écartée ne vote pas dans la fusion,
        // même si la lecture du matin (mission 1) aurait pu l'utiliser.
        val evaluation = PhysiologyTwin.evaluate(
            PhysiologyInputs(
                restingHeartRates = base + RestingHrInput(day, 60.0, 22), // anormale ET tardive
                hrv = hrv(29, 48.0, from = 0),
                nights = nights(28, 7, 30) + SleepNightInput(day, 7L * 3600 + 30 * 60),
            ),
            PhysiologyMoment(day),
        )
        assertTrue(evaluation.fusion.contributions.none { it.contains("cœur au repos") })
        assertEquals(RecoveryLabel.NORMAL, evaluation.fusion.state) // sans le vote du cœur, tout reste normal
    }

    @Test
    fun unknownMeasureHourIsAccepted() {
        // Heure inconnue (null) : la mesure reste utilisable — l'absence d'heure
        // n'est pas une heure inhabituelle.
        val base = rhr(29, 54.0, from = 0).map { it.copy(hour = null) }
        val inputs = PhysiologyInputs(restingHeartRates = base)
        val result = BodySignals.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(ZonePosition.WITHIN, result.signal(BodySignalKind.RESTING_HEART_RATE).position)
    }

    @Test
    fun stepsAreAContextSignal() {
        val base = steps(28, 9000.0)
        val inputs = PhysiologyInputs(steps = base + StepsInput(day, 3000.0))
        val stepsSignal = BodySignals.evaluate(inputs, PhysiologyMoment(day)).signal(BodySignalKind.STEPS)
        assertEquals(ZonePosition.BELOW, stepsSignal.position)
        assertTrue(stepsSignal.reasons.single().contains("sous ta zone habituelle"))
    }

    @Test
    fun emptyHealthDataLeavesEverySignalUnknownWithMissing() {
        val result = BodySignals.evaluate(PhysiologyInputs(), PhysiologyMoment(day))
        result.signals.forEach { assertEquals(ZonePosition.UNKNOWN, it.position) }
        assertTrue(result.missing.any { it.contains("Pas de sommeil") })
        assertTrue(result.missing.any { it.contains("Pas de fréquence au repos") })
        assertTrue(result.missing.any { it.contains("Variabilité cardiaque") })
        assertTrue(result.missing.any { it.contains("Pas de pas") })
    }

    @Test
    fun shortReferenceKeepsZonesUnknown() {
        val inputs = PhysiologyInputs(nights = nights(13, 7, 30) + SleepNightInput(day, 7L * 3600 + 30 * 60))
        val sleep = BodySignals.evaluate(inputs, PhysiologyMoment(day)).signal(BodySignalKind.SLEEP)
        assertEquals(ZonePosition.UNKNOWN, sleep.position)
        assertNull(sleep.zoneLow)
    }
}

/**
 * Fusion pondérée de la récupération (PROMPT-GLM-3 §2.A.4). Les composantes sont
 * construites à la main : chaque règle de vote et de poids est couverte seule.
 */
class RecoveryFusionTest {
    private val day = LocalDate.of(2026, 11, 7)

    private fun recovery(vararg outcomes: Pair<SignalKind, SignalOutcome>): RecoverySnapshot =
        RecoverySnapshot(
            day, RecoveryLabel.NORMAL,
            signals = outcomes.map { SignalReading(it.first, it.second, 28, emptyList()) },
            reasons = emptyList(),
            confidence = Confidence(ConfidenceLevel.HIGH, emptyList()),
            used = emptyList(),
            missing = emptyList(),
        )

    private fun balance(relative: Double? = 0.0): LoadBalance =
        LoadBalance(
            day, day.minusDays(1), 300.0, 300.0,
            difference = if (relative == null) null else 300.0 * relative,
            relative = relative,
            confidence = Confidence(ConfidenceLevel.HIGH, emptyList()), reasons = emptyList(),
            used = emptyList(), missing = emptyList(),
        )

    @Test
    fun allNormalGivesNormalAtZero() {
        val fusion = RecoveryFusion.combine(
            recovery(
                SignalKind.SLEEP to SignalOutcome.NORMAL,
                SignalKind.RESTING_HEART_RATE to SignalOutcome.NORMAL,
                SignalKind.HEART_RATE_VARIABILITY to SignalOutcome.NORMAL,
            ),
            balance(0.0),
        )
        assertEquals(RecoveryLabel.NORMAL, fusion.state)
        assertEquals(0.0, fusion.score!!, 1e-9)
        assertEquals(ConfidenceLevel.HIGH, fusion.confidence.level)
        assertEquals(4, fusion.contributions.size)
    }

    @Test
    fun twoUnfavorableMorningSignalsMakeTired() {
        val fusion = RecoveryFusion.combine(
            recovery(
                SignalKind.SLEEP to SignalOutcome.UNFAVORABLE,
                SignalKind.RESTING_HEART_RATE to SignalOutcome.UNFAVORABLE,
                SignalKind.HEART_RATE_VARIABILITY to SignalOutcome.NORMAL,
            ),
            balance(0.0),
        )
        assertEquals(RecoveryLabel.TIRED, fusion.state)
        // (−1 −1 +0 +0) / 4 = −0,5.
        assertEquals(-0.5, fusion.score!!, 1e-9)
        assertTrue(fusion.contributions.any { it.startsWith("Ton sommeil pèse contre") })
    }

    @Test
    fun oneUnfavorableAloneStaysNormal() {
        val fusion = RecoveryFusion.combine(
            recovery(
                SignalKind.SLEEP to SignalOutcome.UNFAVORABLE,
                SignalKind.RESTING_HEART_RATE to SignalOutcome.NORMAL,
                SignalKind.HEART_RATE_VARIABILITY to SignalOutcome.NORMAL,
            ),
            balance(0.0),
        )
        assertEquals(RecoveryLabel.NORMAL, fusion.state)
        assertEquals(-0.25, fusion.score!!, 1e-9)
    }

    @Test
    fun steepLoadImbalanceVotesAgainst() {
        // Équilibre à +60 % au-dessus de l'habitude : la charge vote à −0,6 (vote
        // plein à ±100 %) ; signaux du matin neutres → score −0,15, normal mais
        // tiré vers le bas.
        val fusion = RecoveryFusion.combine(
            recovery(
                SignalKind.SLEEP to SignalOutcome.NORMAL,
                SignalKind.RESTING_HEART_RATE to SignalOutcome.NORMAL,
                SignalKind.HEART_RATE_VARIABILITY to SignalOutcome.NORMAL,
            ),
            balance(0.6),
        )
        assertEquals(-0.15, fusion.score!!, 1e-9)
        assertTrue(fusion.contributions.any { it.contains("Ta charge récente pèse contre") })
    }

    @Test
    fun freshMorningAndLightLoadMakeFresh() {
        val fusion = RecoveryFusion.combine(
            recovery(
                SignalKind.SLEEP to SignalOutcome.FAVORABLE,
                SignalKind.RESTING_HEART_RATE to SignalOutcome.FAVORABLE,
                SignalKind.HEART_RATE_VARIABILITY to SignalOutcome.NORMAL,
            ),
            balance(-0.6),
        )
        assertEquals(RecoveryLabel.FRESH, fusion.state)
        assertTrue(fusion.score!! > 0.35)
    }

    @Test
    fun missingSignalsAreExcludedAndLowerConfidence() {
        // Sommeil et VFC inconnus : il reste cœur au repos + charge → deux connus,
        // état calculable (−1/2 = −0,5 → fatigué) au niveau de confiance le plus bas.
        val fusion = RecoveryFusion.combine(
            recovery(
                SignalKind.SLEEP to SignalOutcome.UNKNOWN,
                SignalKind.RESTING_HEART_RATE to SignalOutcome.UNFAVORABLE,
                SignalKind.HEART_RATE_VARIABILITY to SignalOutcome.UNKNOWN,
            ),
            balance(0.0),
        )
        assertEquals(RecoveryLabel.TIRED, fusion.state)
        assertEquals(-0.5, fusion.score!!, 1e-9)
        assertEquals(ConfidenceLevel.LOW, fusion.confidence.level)
    }

    @Test
    fun singleKnownSignalLeavesEverythingUnknown() {
        val fusion = RecoveryFusion.combine(
            recovery(
                SignalKind.SLEEP to SignalOutcome.UNKNOWN,
                SignalKind.RESTING_HEART_RATE to SignalOutcome.UNFAVORABLE,
                SignalKind.HEART_RATE_VARIABILITY to SignalOutcome.UNKNOWN,
            ),
            balance(null),
        )
        assertEquals(RecoveryLabel.UNKNOWN, fusion.state)
        assertNull(fusion.score)
        assertTrue(fusion.reasons.single().contains("Trop de signaux manquent"))
    }

    @Test
    fun customWeightsAreExplainable() {
        // Sommeil doublé puis renormalisé (total 4) : poids sommeil 1,6 (40 % du
        // total), les autres 0,8 ; nuit défavorable seule (les autres neutres,
        // charge équilibrée) → score −1,6/4 = −0,4 → fatigué.
        val weights = FusionWeights(sleep = 2.0).renormalized()
        val fusion = RecoveryFusion.combine(
            recovery(
                SignalKind.SLEEP to SignalOutcome.UNFAVORABLE,
                SignalKind.RESTING_HEART_RATE to SignalOutcome.NORMAL,
                SignalKind.HEART_RATE_VARIABILITY to SignalOutcome.NORMAL,
            ),
            balance(0.0),
            weights,
        )
        assertEquals(RecoveryLabel.TIRED, fusion.state)
        assertEquals(-0.4, fusion.score!!, 1e-9)
        assertTrue(fusion.weights.describe().contains("sommeil 40 %"))
    }

    @Test
    fun renormalizationKeepsTotalConstant() {
        // La renormalisation préserve le total des poids (4) et les parts relatives ;
        // le bornage proprement dit appartient à la calibration (partie B).
        val weights = FusionWeights(sleep = 3.0).renormalized()
        val total = weights.sleep + weights.restingHeartRate + weights.heartRateVariability + weights.load
        assertEquals(4.0, total, 1e-9)
        assertTrue(weights.sleep > weights.restingHeartRate)
        assertTrue(FusionWeights.DEFAULT.describe().contains("sommeil 25 %"))
    }
}

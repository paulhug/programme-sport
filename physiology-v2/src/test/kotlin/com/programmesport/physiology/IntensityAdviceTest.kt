package com.programmesport.physiology

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Recommandation d'intensité (METHODES.md §4). Les entrées sont construites à la main :
 * composantes RecoverySnapshot / LoadBalance minimales, chaque règle couverte seule.
 */
class IntensityAdviceTest {
    private val day = LocalDate.of(2026, 11, 7)

    private fun recovery(state: RecoveryLabel, unfavorable: List<String> = emptyList()): RecoverySnapshot =
        RecoverySnapshot(
            day, state,
            signals = unfavorable.map {
                SignalReading(SignalKind.RESTING_HEART_RATE, SignalOutcome.UNFAVORABLE, 28, listOf(it))
            },
            reasons = emptyList(),
            confidence = Confidence(ConfidenceLevel.HIGH, emptyList()),
            used = emptyList(),
            missing = emptyList(),
        )

    private fun balance(relative: Double?, acute: Double? = 400.0, chronic: Double? = 300.0): LoadBalance =
        LoadBalance(
            day, day.minusDays(1), acute, chronic,
            difference = if (acute != null && chronic != null) acute - chronic else null,
            relative = relative,
            confidence = Confidence(ConfidenceLevel.HIGH, emptyList()), reasons = emptyList(),
            used = emptyList(), missing = emptyList(),
        )

    @Test
    fun tiredStateMeansLighten() {
        val advice = IntensityAdvice.decide(
            recovery(RecoveryLabel.TIRED, listOf("Ta fréquence au repos : 59 bpm, contre 54 en moyenne : plus haute que d'habitude.")),
            balance(relative = 0.0),
        )
        assertEquals(AdviceLabel.LIGHTEN, advice.label)
        assertEquals("Aujourd'hui, allège la séance : ton état de récupération est fatigué.", advice.reasons.first())
        assertTrue(advice.reasons.any { it.startsWith("Ta fréquence au repos") })
    }

    @Test
    fun steepRiseMeansLightenEvenWhenFresh() {
        // +60 % au-dessus de l'habitude : alléger, quel que soit l'état (règle > +0,5).
        val advice = IntensityAdvice.decide(recovery(RecoveryLabel.FRESH), balance(relative = 0.6))
        assertEquals(AdviceLabel.LIGHTEN, advice.label)
        assertTrue(advice.reasons.first().contains("dépasse de plus de la moitié ton niveau habituel"))
        assertTrue(advice.reasons.any { it.contains("400 UA, contre 300 UA d'habitude") })
    }

    @Test
    fun freshWithBalancedLoadMeansPush() {
        val advice = IntensityAdvice.decide(recovery(RecoveryLabel.FRESH), balance(relative = 0.1))
        assertEquals(AdviceLabel.PUSH, advice.label)
        assertEquals(
            "Tu peux pousser aujourd'hui : ton état de récupération est frais et ta charge récente reste proche de ton niveau habituel (+10 %).",
            advice.reasons.single(),
        )
    }

    @Test
    fun freshButAlreadyHighMeansMaintain() {
        // Frais, mais +30 % au-dessus de l'habitude : on maintient, on ne pousse pas.
        val advice = IntensityAdvice.decide(recovery(RecoveryLabel.FRESH), balance(relative = 0.3))
        assertEquals(AdviceLabel.MAINTAIN, advice.label)
        assertTrue(advice.reasons.single().contains("déjà nettement au-dessus de ton niveau habituel"))
    }

    @Test
    fun freshWithoutKnownBalanceMeansMaintain() {
        // Frais mais équilibre relatif inconnu (volume habituel trop faible) : maintenir.
        val advice = IntensityAdvice.decide(recovery(RecoveryLabel.FRESH), balance(relative = null))
        assertEquals(AdviceLabel.MAINTAIN, advice.label)
        assertTrue(advice.reasons.single().contains("trop faible pour juger l'équilibre"))
    }

    @Test
    fun normalStateMeansMaintain() {
        val advice = IntensityAdvice.decide(recovery(RecoveryLabel.NORMAL), balance(relative = 0.05))
        assertEquals(AdviceLabel.MAINTAIN, advice.label)
        assertTrue(advice.reasons.first().contains("ton état de récupération est normal"))
    }

    @Test
    fun unknownStateWithKnownBalanceStillAdvises() {
        // État inconnu mais équilibre connu : la recommandation existe (maintenir).
        val advice = IntensityAdvice.decide(recovery(RecoveryLabel.UNKNOWN), balance(relative = 0.0))
        assertEquals(AdviceLabel.MAINTAIN, advice.label)
        assertTrue(advice.reasons.first().contains("Maintiens l'intensité prévue"))
    }

    @Test
    fun everythingUnknownMeansUnknown() {
        val advice = IntensityAdvice.decide(recovery(RecoveryLabel.UNKNOWN), balance(relative = null, acute = null, chronic = null))
        assertEquals(AdviceLabel.UNKNOWN, advice.label)
        assertTrue(advice.reasons.single().contains("Recommandation inconnue"))
    }
}

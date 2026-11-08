package com.programmesport.physiology

import com.programmesport.ActivityState
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Calibration personnelle (PROMPT-GLM-3 §3.B). Scénario de référence : 12 semaines
 * où les mauvaises nuits (mercredi) précèdent des séances vécues plus dures — le
 * jumeau doit le voir, le dire, et peser ses signaux en conséquence.
 */
class CalibrationTest {
    private val day = LocalDate.of(2026, 11, 7)

    /**
     * 13 semaines couvrant 12 semaines pleines d'historique : séances
     * lundi/mercredi/vendredi de 60 min ; mauvaises nuits les mardis (réveil
     * mercredi) : nuit de 5 h 40 et cœur au repos à 60 le mercredi matin ; les
     * séances du mercredi sont vécues à l'effort 7,5, les autres à 6.
     * `weeks` réduit la couverture pour les tests de seuil.
     */
    private fun history(weeks: Int, rpeAfterBadNight: Double = 7.5): PhysiologyInputs {
        val days = weeks * 7L
        val sessions = (1..days).mapNotNull { i ->
            val d = day.minusDays(i)
            val bad = d.dayOfWeek == DayOfWeek.WEDNESDAY
            if (d.dayOfWeek in setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)) {
                SessionLogInput("s-$d", d, 3600, if (bad) rpeAfterBadNight else 6.0)
            } else null
        }
        val nights = (0..days).map { i ->
            val d = day.minusDays(i)
            val bad = d.dayOfWeek == DayOfWeek.WEDNESDAY
            SleepNightInput(d, if (bad) 5L * 3600 + 40 * 60 else 7L * 3600 + 30 * 60)
        }
        val rhr = (0..days).map { i ->
            val d = day.minusDays(i)
            val bad = d.dayOfWeek == DayOfWeek.WEDNESDAY
            RestingHrInput(d, if (bad) 60.0 else 54.0, 6)
        }
        val hrv = (0..days).map { HrvInput(day.minusDays(it), 48.0, 6) }
        return PhysiologyInputs(sessions, nights, rhr, hrv)
    }

    @Test
    fun replayDoesNotLookAhead() {
        // Ajouter des données futures ne change jamais ce que le jumeau annonçait.
        val base = history(6)
        val futureSession = SessionLogInput("futur", day.plusDays(3), 3600, 9.0)
        val futureNight = SleepNightInput(day.plusDays(3), 4L * 3600)
        val futureRhr = RestingHrInput(day.plusDays(3), 70.0, 6)
        val a = Calibration.replay(base, day.minusDays(10), day)
        val b = Calibration.replay(
            base.copy(
                sessions = base.sessions + futureSession,
                nights = base.nights + futureNight,
                restingHeartRates = base.restingHeartRates + futureRhr,
            ),
            day.minusDays(10),
            day,
        )
        // Les annonces ne changent pas ; la « réalité » regarde exprès les jours
        // suivants, elle peut différer.
        assertEquals(a.map { Triple(it.day, it.announced, it.votes) }, b.map { Triple(it.day, it.announced, it.votes) })
    }

    @Test
    fun badMorningsReallyPredictedHarderSessions() {
        val report = Calibration.report(history(13), day)
        val tired = report.agreement.single { it.state == RecoveryLabel.TIRED }
        val normal = report.agreement.single { it.state == RecoveryLabel.NORMAL }
        assertTrue("matins fatigués rejoués (${tired.mornings})", tired.mornings >= 8)
        assertEquals(7.5, tired.meanNextRpe!!, 1e-9)
        assertTrue("écart d'effort vécu (${tired.meanNextRpe} vs ${normal.meanNextRpe})", tired.meanNextRpe!! - normal.meanNextRpe!! > 0.8)
        assertTrue(report.lines.any { it.contains("Quand le jumeau disait « fatigué »") && it.contains("7,5 sur 10") })
    }

    @Test
    fun shortHistoryKeepsDefaultWeightsAndSaysIt() {
        val report = Calibration.report(history(6), day)
        assertEquals(FusionWeights.DEFAULT, report.adjustedWeights)
        assertTrue(report.adjustmentReason.contains("pas assez d'historique"))
        assertTrue(report.learned.single().contains("Pas assez d'historique pour personnaliser"))
    }

    @Test
    fun longHistoryAdjustsWeightsWithinBounds() {
        val report = Calibration.report(history(13), day)
        val total = report.adjustedWeights.sleep + report.adjustedWeights.restingHeartRate + report.adjustedWeights.heartRateVariability + report.adjustedWeights.load
        assertEquals(4.0, total, 1e-9)
        // Sommeil et cœur au repos ont annoncé l'effort vécu : leur poids monte ;
        // la variabilité, constante, reste autour de sa valeur par défaut.
        assertTrue("poids sommeil ajusté (${report.adjustedWeights.sleep})", report.adjustedWeights.sleep > 1.0)
        assertTrue("poids cœur au repos ajusté (${report.adjustedWeights.restingHeartRate})", report.adjustedWeights.restingHeartRate > 1.0)
        assertTrue(report.adjustedWeights.sleep <= 2.0 && report.adjustedWeights.restingHeartRate <= 2.0)
        assertTrue(report.learned.any { it.contains("quand il pesait contre, l'effort de la séance suivante était en moyenne") })
        assertTrue(report.adjustmentReason.contains("Historique suffisant"))
    }

    @Test
    fun extremeHistoryStaysWithinBounds() {
        // L'effort vécu grimpe de 4 points après les mauvais matins : le facteur
        // de discrimination déborde, les bornes tiennent (≤ 2 × défaut avant
        // renormalisation, donc ≤ 2 après).
        val report = Calibration.report(history(13, rpeAfterBadNight = 10.0), day)
        assertTrue(report.adjustedWeights.sleep <= 2.0)
        assertTrue(report.adjustedWeights.restingHeartRate <= 2.0)
        assertTrue(report.adjustedWeights.heartRateVariability >= 0.4)
    }

    @Test
    fun unfinishedSessionsAppearInAgreement() {
        val base = history(13)
        // Trois séances du mercredi abandonnées après les mauvaises nuits.
        val patched = base.copy(
            sessions = base.sessions.map {
                if (it.rpe == 7.5 && it.day.dayOfWeek == DayOfWeek.WEDNESDAY && it.day > day.minusDays(28)) it.copy(status = ActivityState.ABANDONED) else it
            },
        )
        val report = Calibration.report(patched, day)
        assertTrue(report.lines.any { it.contains("non terminée(s)") || it.contains("séance suivante(s) non terminée(s)") } || report.agreement.any { it.unfinishedSessions > 0 })
    }

    @Test
    fun emptyJournalProducesSafeReport() {
        val report = Calibration.report(PhysiologyInputs(), day)
        assertEquals(0, report.daysEvaluated)
        assertEquals(FusionWeights.DEFAULT, report.adjustedWeights)
        assertTrue(report.adjustmentReason.contains("pas assez d'historique"))
    }
}

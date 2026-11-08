package com.programmesport.physiology

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verrou de CALIBRATION.md : les phrases ci-dessous sont la sortie exacte du
 * rejeu de CalibrationDemo, mot pour mot.
 */
class CalibrationLockTest {

    @Test
    fun agreementLineIsWordForWord() {
        val report = Calibration.report(CalibrationDemo.history(), CalibrationDemo.day)
        val tired = report.agreement.single { it.state == RecoveryLabel.TIRED }
        val normal = report.agreement.single { it.state == RecoveryLabel.NORMAL }
        assertEquals(7.5, tired.meanNextRpe!!, 1e-9)
        assertTrue(normal.meanNextRpe!! < 6.5)
        assertTrue(
            report.lines.first().startsWith(
                "Quand le jumeau disait « fatigué » (7 matins avec séance dans la semaine), l'effort ressenti de la séance suivante était en moyenne de 7,5 sur 10",
            ),
        )
        assertTrue(report.lines.first().contains("Écart : 1,3 point(s)"))
        assertTrue(report.lines.any { it.contains("séances suivante(s) non terminée(s)") })
    }

    @Test
    fun adjustmentLinesAreWordForWord() {
        val report = Calibration.report(CalibrationDemo.history(), CalibrationDemo.day)
        assertTrue(report.adjustmentReason.startsWith("Historique suffisant (90 jours, 37 séances, 56 matins évaluables)"))
        assertTrue(report.learned.first() == "Ce que le jumeau apprend de toi, sur 61 matins rejoués :")
        assertTrue(report.learned.any { it.startsWith("— Sommeil : quand il pesait contre, l'effort de la séance suivante était en moyenne 1,3 point(s) plus haut") })
        assertTrue(report.learned.any { it.startsWith("— Variabilité cardiaque : pas assez de matins tranchés") })
        assertTrue(report.learned.last().startsWith("Poids ajustés dans les bornes (0,5 à 2 fois la valeur par défaut), puis renormalisés : sommeil 28 %, cœur au repos 28 %, variabilité 22 %, charge 22 %"))
    }

    @Test
    fun replayExtractsAreWordForWord() {
        val replay = Calibration.replay(CalibrationDemo.history(), CalibrationDemo.day.minusDays(20), CalibrationDemo.day)
        val wednesday = replay.single { it.day.toString() == "2026-10-28" }
        assertEquals(RecoveryLabel.TIRED, wednesday.announced)
        assertEquals(false, wednesday.nextSessionFinished)
        assertEquals(null, wednesday.nextSessionRpe)
        val monday = replay.single { it.day.toString() == "2026-10-19" }
        assertEquals(RecoveryLabel.NORMAL, monday.announced)
        assertEquals(6.0, monday.nextSessionRpe!!, 1e-9)
    }
}

package com.programmesport.physiology

import com.programmesport.ActivityState
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * CALIBRATION.md : rejeu d'un historique de test de 12 semaines, ce que le jumeau
 * annonçait, ce qui s'est passé, ce qu'il en a appris — mot pour mot.
 *
 * Historique : séances lundi/mercredi/vendredi de 60 min ; mauvaises nuits les
 * mardis (réveil mercredi : 5 h 40, cœur au repos à 60 le matin) ; les séances du
 * mercredi sont vécues à l'effort 7,5, les autres à 6 ; la dernière semaine,
 * deux séances du mercredi ont été abandonnées.
 */
object CalibrationDemo {
    val day = LocalDate.of(2026, 11, 7)

    fun history(): PhysiologyInputs {
        val days = 13L * 7
        val sessions = (1..days).mapNotNull { i ->
            val d = day.minusDays(i)
            val bad = d.dayOfWeek == DayOfWeek.WEDNESDAY
            if (d.dayOfWeek in setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)) {
                val abandoned = bad && d > day.minusDays(14)
                SessionLogInput(
                    "s-$d", d, 3600,
                    rpe = if (abandoned) null else (if (bad) 7.5 else 6.0),
                    status = if (abandoned) ActivityState.ABANDONED else ActivityState.COMPLETED,
                )
            } else null
        }
        val nights = (0..days).map { i ->
            val d = day.minusDays(i)
            SleepNightInput(d, if (d.dayOfWeek == DayOfWeek.WEDNESDAY) 5L * 3600 + 40 * 60 else 7L * 3600 + 30 * 60)
        }
        val rhr = (0..days).map { i ->
            val d = day.minusDays(i)
            RestingHrInput(d, if (d.dayOfWeek == DayOfWeek.WEDNESDAY) 60.0 else 54.0, 6)
        }
        val hrv = (0..days).map { HrvInput(day.minusDays(it), 48.0, 6) }
        return PhysiologyInputs(sessions, nights, rhr, hrv)
    }

    private fun FrenchNumber(v: Double) = French.number(v, 1)

    @JvmStatic
    fun main(args: Array<String>) {
        val inputs = history()
        val report = Calibration.report(inputs, day)

        println("Historique de test : 12 semaines, séances lundi/mercredi/vendredi de 60 min.")
        println("Mauvaises nuits les mardis (réveil mercredi : 5 h 40, cœur au repos à 60) ;")
        println("séances du mercredi vécues à l'effort 7,5, les autres à 6 ; deux séances du")
        println("mercredi abandonnées la dernière semaine.")
        println()
        println("=== Ce que le jumeau annonçait, ce qui s'est passé (extraits) ===")
        val replay = Calibration.replay(inputs, day.minusDays(20), day)
        for (d in replay.filter { it.day.dayOfWeek == DayOfWeek.WEDNESDAY || it.day.dayOfWeek == DayOfWeek.MONDAY }.take(8)) {
            val announced = d.announced.french
            val reality = when {
                d.nextSessionFinished == false -> "séance suivante non terminée"
                d.nextSessionRpe != null -> "séance suivante à l'effort ${FrenchNumber(d.nextSessionRpe!!)}"
                else -> "pas de séance dans la semaine"
            }
            println("  ${d.day} : annoncé « $announced » → $reality")
        }
        println()
        println("=== Mesures d'accord ===")
        report.lines.forEach { println("  $it") }
        if (report.lines.isEmpty()) println("  (aucune séance suivante dans la fenêtre)")
        println()
        println("=== Ajustement ===")
        println("  ${report.adjustmentReason}")
        println("  Poids par défaut : ${report.defaultWeights.describe()}.")
        println("  Poids ajustés : ${report.adjustedWeights.describe()}.")
        println()
        println("=== Ce que le jumeau apprend, mot pour mot ===")
        report.learned.forEach { println("  $it") }
    }
}

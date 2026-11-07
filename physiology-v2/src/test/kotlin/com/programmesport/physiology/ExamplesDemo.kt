package com.programmesport.physiology

import java.time.LocalDate

/**
 * Les trois journées types de programme-sport-v2/jumeau/EXEMPLES.md. La démo imprime
 * ce que le moteur sort, mot pour mot ; ExamplesLockTest verrouille les phrases.
 *
 * Données synthétiques, déterministes, sans aucune donnée réelle d'une personne.
 */
object ExamplesDemo {
    val day = LocalDate.of(2026, 11, 7)

    /** Huit semaines régulières : 4 séances/semaine (lun, mar, jeu, ven), santé stable. */
    private fun regularWeeks(minutes: Long, rpe: Double): List<SessionLogInput> {
        val out = mutableListOf<SessionLogInput>()
        var weekStart = day.minusDays(56)
        while (weekStart.dayOfWeek.value != 1) weekStart = weekStart.plusDays(1)
        while (!weekStart.isAfter(day.minusDays(1))) {
            for (wd in setOf(1, 2, 4, 5)) {
                val s = weekStart.plusDays((wd - 1).toLong())
                if (!s.isAfter(day.minusDays(1))) out += SessionLogInput("s-$s", s, minutes * 60, rpe)
            }
            weekStart = weekStart.plusDays(7)
        }
        return out
    }

    private fun health(morningRhr: Double, morningHrv: Double, nightSeconds: Long): Triple<List<RestingHrInput>, List<HrvInput>, List<SleepNightInput>> {
        val rhr = (0..55L).map { RestingHrInput(day.minusDays(it), if (it == 0L) morningRhr else 54.0) }
        val hrv = (0..55L).map { HrvInput(day.minusDays(it), if (it == 0L) morningHrv else 48.0) }
        val nights = (0..55L).map { SleepNightInput(day.minusDays(it), if (it == 0L) nightSeconds else 7L * 3600 + 30 * 60) }
        return Triple(rhr, hrv, nights)
    }

    /** Jour FRAIS : entraînement régulier, FC au repos basse, VFC haute, nuit longue. */
    fun fresh(): PhysiologyInputs {
        val (rhr, hrv, nights) = health(morningRhr = 50.0, morningHrv = 60.0, nightSeconds = 8L * 3600 + 15 * 60)
        return PhysiologyInputs(regularWeeks(60, 6.0), nights, rhr, hrv)
    }

    /** Jour FATIGUÉ : entraînement régulier, mais nuit courte, FC au repos haute, VFC basse. */
    fun tired(): PhysiologyInputs {
        val (rhr, hrv, nights) = health(morningRhr = 59.0, morningHrv = 34.0, nightSeconds = 5L * 3600 + 40 * 60)
        return PhysiologyInputs(regularWeeks(60, 6.0), nights, rhr, hrv)
    }

    /** Jour INCONNU : rien dans le journal. */
    fun unknown(): PhysiologyInputs = PhysiologyInputs()

    private fun print(title: String, inputs: PhysiologyInputs) {
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        println("=== $title — samedi 7 novembre 2026 ===")
        println("État de récupération : " + evaluation.recovery.state.french + " (confiance " + when (evaluation.confidence.level) {
            ConfidenceLevel.HIGH -> "haute"
            ConfidenceLevel.MEDIUM -> "moyenne"
            ConfidenceLevel.LOW -> "basse"
            ConfidenceLevel.INSUFFICIENT -> "insuffisante"
        } + ")")
        if (evaluation.balance.difference != null) {
            println("Charge récente (7 jours) : ${French.number(evaluation.balance.acute!!)} UA ; habituelle (42 jours) : ${French.number(evaluation.balance.chronic!!)} UA ; équilibre : ${French.number(evaluation.balance.difference!!)} UA.")
        }
        println("Recommandation : " + evaluation.advice.label.french)
        println("Raisons de l'état :")
        evaluation.recovery.reasons.forEach { println("  - $it") }
        println("Raisons de la recommandation :")
        evaluation.advice.reasons.forEach { println("  - $it") }
        if (evaluation.used.isNotEmpty()) {
            println("Données utilisées :")
            evaluation.used.forEach { println("  - $it") }
        }
        if (evaluation.missing.isNotEmpty()) {
            println("Données manquantes :")
            evaluation.missing.forEach { println("  - $it") }
        }
        println()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        print("JOUR FRAIS", fresh())
        print("JOUR FATIGUÉ", tired())
        print("JOUR INCONNU", unknown())
    }
}

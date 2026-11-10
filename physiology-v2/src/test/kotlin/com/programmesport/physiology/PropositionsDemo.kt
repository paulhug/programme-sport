package com.programmesport.physiology

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * PROPOSITIONS.md : dix propositions types, mot pour mot, avec les signaux qui
 * les déclenchent. Historique de base : huit semaines régulières (séances
 * lundi/mercredi/vendredi de 60 min à l'effort 5), santé stable.
 */
object PropositionsDemo {
    val day = LocalDate.of(2026, 11, 7) // samedi

    data class Morning(
        val nightSeconds: Long = 7L * 3600 + 30 * 60,
        val nightRefHours: Int = 7, val nightRefMinutes: Int = 30,
        val rhr: Double = 54.0, val rhrHour: Int = 6,
        val hrv: Double = 48.0,
        val streakNights: Int = 0, // nuits courtes précédentes (en remontant)
    )

    fun history(morning: Morning = Morning(), climbWeeks: Int = 0): PhysiologyInputs {
        val days = 8L * 7
        val sessions = (1..days).mapNotNull { i ->
            val d = day.minusDays(i)
            val climb = climbWeeks > 0 && d > day.minusDays((climbWeeks * 7).toLong())
            if (d.dayOfWeek in setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)) {
                SessionLogInput("s-$d", d, if (climb) 5400 else 3600, if (climb) 7.0 else 5.0)
            } else null
        }
        val nights = (0..days).map { i ->
            val d = day.minusDays(i)
            val inStreak = morning.streakNights > 0 && i < morning.streakNights
            val seconds = when {
                i == 0L -> morning.nightSeconds
                inStreak -> 5L * 3600 + 40 * 60
                else -> morning.nightRefHours * 3600L + morning.nightRefMinutes * 60
            }
            SleepNightInput(d, seconds)
        }
        val rhr = (0..days).map { i ->
            val d = day.minusDays(i)
            val inStreak = morning.streakNights > 0 && i < morning.streakNights
            val bpm = when {
                i == 0L -> morning.rhr
                inStreak -> 60.0
                else -> 54.0
            }
            RestingHrInput(d, bpm, if (i == 0L) morning.rhrHour else 6)
        }
        val hrv = (0..days).map { i ->
            val d = day.minusDays(i)
            HrvInput(d, if (i == 0L) morning.hrv else 48.0, 6)
        }
        return PhysiologyInputs(sessions, nights, rhr, hrv)
    }

    private fun evaluation(morning: Morning = Morning(), climbWeeks: Int = 0): PhysiologyEvaluation =
        PhysiologyTwin.evaluate(history(morning, climbWeeks), PhysiologyMoment(day))

    fun planned(rpe: Double? = 5.0, gentle: Boolean = false, day: LocalDate = this.day): PlannedSession =
        PlannedSession(day, 60, rpe, gentle)

    fun week(gentleDay: LocalDate? = null): List<PlannedSession> {
        val today = planned()
        val later = (1..3L).map { i ->
            val d = this.day.plusDays(i + 1)
            PlannedSession(d, 60, 5.0, gentle = gentleDay != null && d == gentleDay)
        }
        return listOf(today) + later
    }

    val goal = PersonGoal("semi de printemps", day.plusDays(10))

    private fun show(title: String, proposition: Proposition) {
        println("=== $title ===")
        println("Proposition : ${proposition.option.french}")
        proposition.reasons.forEach { println("  $it") }
        proposition.careNotice?.let { println("  $it") }
        println()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        // 1. Matin frais : garder.
        show("1. matin frais, tout dans la zone", SessionProposition.propose(evaluation(), planned(), week(), null))
        // 2. Nuit très courte + cœur haut : raccourcir (la phrase du prompt).
        show("2. nuit de 5 h 10 (habitude 7 h 30), cœur à 60 (zone autour de 54)", SessionProposition.propose(evaluation(Morning(nightSeconds = 5L * 3600 + 10 * 60, rhr = 60.0)), planned(), week(), null))
        // 3. Trois jours inhabituels : décaler (et message prudent).
        show("3. trois jours de suite hors zone (nuits de 5 h 40, cœur à 60)", SessionProposition.propose(evaluation(Morning(nightSeconds = 5L * 3600 + 40 * 60, rhr = 60.0, streakNights = 3)), planned(), week(), null))
        // 4. Première semaine d'un bloc dur : la charge domine, baisser l'intensité.
        show("4. première semaine d'un bloc dur (75 min à l'effort 7) après un rythme léger", SessionProposition.propose(evaluation(climbWeeks = 1), planned(), week(), null))
        // 5. Matin tiré vers le bas, séance douce plus tard : échanger.
        show("5. nuit un peu courte (6 h 30), séance douce prévue mercredi", SessionProposition.propose(evaluation(Morning(nightSeconds = 6L * 3600 + 30 * 60)), planned(), week(gentleDay = day.plusDays(4)), null))
        // 6. Le jumeau ne sait pas : aucune proposition.
        show("6. journal vide", SessionProposition.propose(PhysiologyTwin.evaluate(PhysiologyInputs(), PhysiologyMoment(day)), planned(), listOf(planned()), null))
        // 7. Semaine clé avec objectif : pas d'échange ni de décalage.
        show("7. trois jours inhabituels, mais semaine clé avant le semi", SessionProposition.propose(evaluation(Morning(nightSeconds = 5L * 3600 + 40 * 60, rhr = 60.0, streakNights = 3)), planned(), week(), goal))
        // 8. Semaine clé, matin frais : garder, en le disant.
        show("8. matin frais en semaine clé", SessionProposition.propose(evaluation(), planned(), week(), goal))
        // 9. Surcharge modérée sans signal du matin : baisser un peu.
        show("9. surcharge nette, signaux du matin calmes", SessionProposition.propose(evaluation(climbWeeks = 2), planned(), week(), null))
        // 10. Message prudent seul, séance gardée.
        show("10. nuit longue mais trois jours de cœur haut (série en cours)", SessionProposition.propose(evaluation(Morning(nightSeconds = 8L * 3600, rhr = 60.0, streakNights = 3)), planned(), week(), null))
    }
}

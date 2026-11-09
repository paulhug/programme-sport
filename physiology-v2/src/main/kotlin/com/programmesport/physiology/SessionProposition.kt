package com.programmesport.physiology

import java.time.LocalDate

/** Les options possibles pour la prochaine séance prévue (PROMPT-GLM-3 §4). */
enum class PropositionOption { KEEP, SHORTEN, SOFTEN, SWAP, POSTPONE, NONE;

    val french: String
        get() = when (this) {
            KEEP -> "garder telle quelle"
            SHORTEN -> "raccourcir d'un tiers"
            SOFTEN -> "baisser l'intensité"
            SWAP -> "échanger avec une séance plus douce"
            POSTPONE -> "décaler d'un jour"
            NONE -> "aucune proposition"
        }
}

/** La séance prévue que le jumeau regarde. */
data class PlannedSession(
    val day: LocalDate,
    val minutes: Long,
    val rpe: Double? = null,
    /** Séance plus douce de la semaine (candidate à un échange). */
    val gentle: Boolean = false,
)

/** Objectif de la personne avec sa date (une course, une échéance). */
data class PersonGoal(val name: String, val date: LocalDate)

data class Proposition(
    val option: PropositionOption,
    val reasons: List<String>,
    /** Message prudent après plusieurs jours de mesures inhabituelles, jamais un diagnostic. */
    val careNotice: String? = null,
)

/**
 * Proposer, pas ordonner (PROMPT-GLM-3, partie C) : pour la prochaine séance
 * prévue, UNE option, avec une à deux phrases simples et les signaux qui
 * l'expliquent. La personne décide toujours : jamais « tu dois », jamais de mot
 * médical. Un objectif proche peut interdire de casser une semaine clé — le
 * jumeau le dit alors explicitement.
 */
object SessionProposition {

    /** Une mesure « inhabituelle depuis trois jours » déclenche le message prudent. */
    const val CARE_NOTICE_MIN_DAYS = 3

    /** Équilibre relatif au-delà duquel la charge domine la proposition. */
    const val LOAD_DOMINANT_ABOVE = 0.5

    /** Score de fusion sous lequel un matin « normal » est tiré vers le bas. */
    const val PULLED_DOWN_BELOW = -0.15

    fun propose(evaluation: PhysiologyEvaluation, session: PlannedSession, week: List<PlannedSession> = listOf(session), goal: PersonGoal? = null): Proposition {
        val fusion = evaluation.fusion
        val signals = evaluation.signals
        val careNotice = careNotice(signals)

        // — Le jumeau ne sait pas : il le dit, sans proposer. —
        if (evaluation.confidence.level == ConfidenceLevel.INSUFFICIENT || fusion.state == RecoveryLabel.UNKNOWN) {
            val missing = evaluation.missing + signals.missing
            val why = if (missing.isNotEmpty()) missing.take(2).joinToString(" ; ") { it.trimEnd('.', ' ').replaceFirstChar(Char::lowercaseChar) } else "pas assez de mesures"
            return Proposition(
                PropositionOption.NONE,
                listOf("Je ne sais pas assez aujourd'hui pour te proposer quoi que ce soit ($why)."),
                careNotice,
            )
        }

        val weekKey = goal != null && session.day.isBefore(goal.date) &&
            java.time.temporal.ChronoUnit.DAYS.between(session.day, goal.date) <= 14
        val keyNote = if (weekKey) "Semaine clé avant « ${goal!!.name} » le ${French.dateWords(goal.date)} : je ne propose ni d'échanger ni de décaler." else null

        val loadDominant = (evaluation.balance.relative ?: 0.0) > LOAD_DOMINANT_ABOVE
        val unusualStreak = signals.signals.maxOf { it.unusualDaysStreak }

        fun sleepPhrase(): String? = signals.signal(BodySignalKind.SLEEP).reasons.singleOrNull()
        fun heartPhrase(): String? = signals.signal(BodySignalKind.RESTING_HEART_RATE).reasons.singleOrNull()

        // — Décision, une seule option. —
        return when {
            fusion.state == RecoveryLabel.TIRED && unusualStreak >= CARE_NOTICE_MIN_DAYS -> {
                if (weekKey) {
                    Proposition(PropositionOption.SHORTEN, listOfNotNull("Garde ta séance, mais raccourcis-la d'un tiers.", sleepPhrase(), heartPhrase(), keyNote), careNotice)
                } else {
                    Proposition(PropositionOption.POSTPONE, listOfNotNull("Décale ta séance d'un jour, le temps que ça retombe.", sleepPhrase(), heartPhrase()), careNotice)
                }
            }
            fusion.state == RecoveryLabel.TIRED && loadDominant ->
                Proposition(PropositionOption.SOFTEN, listOfNotNull("Baisse l'intensité de ta séance : ta charge récente dépasse de plus de la moitié ton niveau habituel."), careNotice)
            fusion.state == RecoveryLabel.TIRED ->
                Proposition(PropositionOption.SHORTEN, listOfNotNull("Garde ta séance, mais raccourcis-la d'un tiers.", sleepPhrase(), heartPhrase()), careNotice)
            fusion.state == RecoveryLabel.NORMAL && loadDominant ->
                Proposition(PropositionOption.SOFTEN, listOf("Baisse un peu l'intensité de ta séance : ta charge récente est nettement au-dessus de ton niveau habituel, sans que tes signaux du matin s'inquiètent."), careNotice)
            fusion.state == RecoveryLabel.NORMAL && (fusion.score ?: 0.0) < PULLED_DOWN_BELOW && week.any { it.gentle && !it.day.isBefore(session.day) } -> {
                val gentle = week.last { it.gentle && !it.day.isBefore(session.day) }
                Proposition(
                    PropositionOption.SWAP,
                    listOfNotNull("Échange ta séance d'aujourd'hui avec la séance plus douce de ${dayName(gentle.day)}.", sleepPhrase()),
                    careNotice,
                )
            }
            else ->
                Proposition(
                    PropositionOption.KEEP,
                    listOfNotNull(
                        if (careNotice == null) "Garde ta séance telle quelle : tes signaux du matin sont dans ta zone habituelle."
                        else "Garde ta séance telle quelle : dans l'ensemble, tes signaux du matin ne demandent pas de la changer.",
                        keyNote,
                    ),
                    careNotice,
                )
        }
    }

    /** Phrase prudente du prompt, adaptée au nombre de jours (jamais un diagnostic). */
    private fun careNotice(signals: BodySignalsResult): String? {
        val streaks = signals.signals.map { it.unusualDaysStreak }
        val worst = streaks.maxOrNull() ?: 0
        if (worst < CARE_NOTICE_MIN_DAYS) return null
        return "Tes mesures sont inhabituelles depuis ${daysInWords(worst)}. Si tu ne te sens pas bien, parles-en à un professionnel de santé."
    }

    private fun daysInWords(days: Int): String = when (days) {
        3 -> "trois"
        4 -> "quatre"
        5 -> "cinq"
        6 -> "six"
        7 -> "sept"
        8 -> "huit"
        9 -> "neuf"
        10 -> "dix"
        else -> days.toString()
    } + " jours"

    private fun dayName(day: LocalDate): String = when (day.dayOfWeek) {
        java.time.DayOfWeek.MONDAY -> "lundi"
        java.time.DayOfWeek.TUESDAY -> "mardi"
        java.time.DayOfWeek.WEDNESDAY -> "mercredi"
        java.time.DayOfWeek.THURSDAY -> "jeudi"
        java.time.DayOfWeek.FRIDAY -> "vendredi"
        java.time.DayOfWeek.SATURDAY -> "samedi"
        java.time.DayOfWeek.SUNDAY -> "dimanche"
    }
}

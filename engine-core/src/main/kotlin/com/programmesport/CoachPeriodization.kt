package com.programmesport

enum class CoachPhase {
    CONTINUOUS,
    DEVELOPMENT,
    SPECIFIC,
    TAPER,
    FRESHNESS,
    EVENT_DAY,
    REVIEW,
}

data class GoalPeriodization(
    val goal: Goal,
    val phase: CoachPhase,
    val daysToDeadline: Long?,
    val label: String,
    val explanation: String,
)

/** Deadline-aware state, evaluated continuously; it never creates a calendar week or a performance fact. */
object CoachPeriodization {
    fun review(goal: Goal, now: Long): GoalPeriodization {
        val days=goal.deadline?.let {GoalDates.days(it,now)}
        val phase=when {
            days==null -> CoachPhase.CONTINUOUS
            days<0 -> CoachPhase.REVIEW
            days==0L -> CoachPhase.EVENT_DAY
            days<=3 -> CoachPhase.FRESHNESS
            days<=7 -> CoachPhase.TAPER
            days<=21 -> CoachPhase.SPECIFIC
            else -> CoachPhase.DEVELOPMENT
        }
        val label=when(phase) {
            CoachPhase.CONTINUOUS -> "Horizon continu"
            CoachPhase.DEVELOPMENT -> "Développement"
            CoachPhase.SPECIFIC -> "Spécifique"
            CoachPhase.TAPER -> "Allègement conditionnel"
            CoachPhase.FRESHNESS -> "Fraîcheur et technique"
            CoachPhase.EVENT_DAY -> "Échéance aujourd’hui"
            CoachPhase.REVIEW -> "Échéance à réexaminer"
        }
        val explanation=when(phase) {
            CoachPhase.CONTINUOUS -> "Sans échéance : progression depuis le réalisé, sans durée de programme inventée."
            CoachPhase.DEVELOPMENT -> "Échéance dans $days jours : progression normale et spécificité modérée."
            CoachPhase.SPECIFIC -> "Échéance dans $days jours : davantage de propositions spécifiques compatibles, sans supprimer les qualités de base."
            CoachPhase.TAPER -> "Échéance dans $days jours : les propositions difficiles directement liées sont dépriorisées ; volume et fatigue restent à réévaluer."
            CoachPhase.FRESHNESS -> "Échéance dans $days jours : aucune grosse fatigue directement liée à cet objectif ; priorité à la fraîcheur, la technique et l’activation compatibles."
            CoachPhase.EVENT_DAY -> "L’échéance est aujourd’hui : aucune grosse séance directement concurrente n’est proposée ; aucun résultat n’est présumé."
            CoachPhase.REVIEW -> "L’échéance est passée : l’objectif reste conservé jusqu’à votre décision ; réussite et résultat ne sont jamais déduits."
        }
        return GoalPeriodization(goal,phase,days,label,explanation)
    }

    fun ranking(item: GoalPeriodization, hard: Boolean): Double = when(item.phase) {
        CoachPhase.SPECIFIC -> 0.5 * item.goal.priority
        CoachPhase.TAPER -> (if(hard) -1.5 else 0.25) * item.goal.priority
        CoachPhase.FRESHNESS,CoachPhase.EVENT_DAY -> (if(hard) -4.0 else 0.5) * item.goal.priority
        else -> 0.0
    }

    fun blocksDirectHardWork(item: GoalPeriodization) = item.phase in setOf(CoachPhase.FRESHNESS,CoachPhase.EVENT_DAY)
}

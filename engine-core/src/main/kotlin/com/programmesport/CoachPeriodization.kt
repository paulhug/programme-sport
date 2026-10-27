package com.programmesport

import java.time.ZoneId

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

enum class ArbitrationKind { SHARED, ORDERED, BALANCED }

data class GoalArbitration(
    val first: Goal,
    val second: Goal,
    val kind: ArbitrationKind,
    val leadingGoalId: String?,
    val label: String,
    val explanation: String,
)

/** Deadline-aware state, evaluated continuously; it never creates a calendar week or a performance fact. */
object CoachPeriodization {
    /** Défaut : fuseau de la JVM, comme avant l'ajout du paramètre. */
    fun review(goal: Goal, now: Long): GoalPeriodization = review(goal, now, ZoneId.systemDefault())

    /** Jours civils dans [zone]. Le défaut historique reste [review] à deux arguments. */
    fun review(goal: Goal, now: Long, zone: ZoneId): GoalPeriodization {
        val days=goal.deadline?.let { GoalDates.days(it, now, zone) }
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

    /**
     * Explains ordering between two selected goals from declared facts only. This never changes
     * either goal and never treats a deadline as proof of recovery, success or incompatibility.
     */
    fun arbitrate(first: GoalPeriodization, second: GoalPeriodization, sharedSession: Boolean): GoalArbitration {
        if (sharedSession) return GoalArbitration(first.goal,second.goal,ArbitrationKind.SHARED,null,
            "Séance commune possible",
            "Une prescription compatible peut servir les deux objectifs. Leurs résultats, phases et historiques restent séparés.")

        fun phaseRank(item: GoalPeriodization)=when(item.phase) {
            CoachPhase.EVENT_DAY -> 6
            CoachPhase.FRESHNESS -> 5
            CoachPhase.TAPER -> 4
            CoachPhase.SPECIFIC -> 3
            CoachPhase.DEVELOPMENT -> 2
            CoachPhase.CONTINUOUS -> 1
            CoachPhase.REVIEW -> 0
        }
        val phaseDifference=phaseRank(first)-phaseRank(second)
        val priorityDifference=first.goal.priority-second.goal.priority
        val leader=when {
            phaseDifference!=0 -> if(phaseDifference>0) first else second
            priorityDifference!=0.0 -> if(priorityDifference>0) first else second
            first.daysToDeadline!=null && second.daysToDeadline!=null && first.daysToDeadline!=second.daysToDeadline ->
                if(first.daysToDeadline!!<second.daysToDeadline!!) first else second
            else -> null
        }
        if(leader==null) return GoalArbitration(first.goal,second.goal,ArbitrationKind.BALANCED,null,
            "Alternance équilibrée",
            "Aucun motif déclaré ne départage ces objectifs. Le classement alterne selon les besoins, le réalisé et les contraintes recalculées.")
        val other=if(leader.goal.id==first.goal.id) second else first
        val reason=when {
            phaseRank(leader)!=phaseRank(other) -> "phase ${leader.label.lowercase()} contre ${other.label.lowercase()}"
            leader.goal.priority!=other.goal.priority -> "priorité déclarée ${ProgrammingPriority.from(leader.goal.priority).label} contre ${ProgrammingPriority.from(other.goal.priority).label}"
            else -> "échéance déclarée plus proche"
        }
        return GoalArbitration(first.goal,second.goal,ArbitrationKind.ORDERED,leader.goal.id,
            "${leader.goal.name} classé avant ${other.goal.name}",
            "$reason. Cet ordre départage seulement les propositions compatibles ; ${other.goal.name} reste actif et sera réévalué après chaque réalisé.")
    }
}

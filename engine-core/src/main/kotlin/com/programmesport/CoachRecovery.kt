package com.programmesport

data class GoalRecovery(
    val goal: Goal,
    val lastRelevantAt: Long?,
    val gapDays: Int?,
    val stage: String,
    val explanation: String,
    val volumePercent: Int?,
    val blocksHardWork: Boolean,
)

/** Describes a return from the last relevant completed activity; it never creates a result. */
object CoachRecovery {
    private const val DAY = 86_400_000L

    fun review(pack: Pack, input: Input, goal: Goal, now: Long): GoalRecovery {
        val relevant = input.activities.asSequence()
            .filter { it.at <= now }
            .filter { activity -> relevant(pack, activity, goal) }
            .maxWithOrNull(compareBy<Activity> { it.at }.thenBy { it.id })
        val gap = relevant?.let { ((now - it.at) / DAY).toInt().coerceAtLeast(0) }
        return when {
            relevant == null -> GoalRecovery(goal, null, null, "Référence à construire",
                "Aucune activité réalisée pertinente n’est disponible. Le Coach conserve une prise de repères prudente et n’invente pas de dose antérieure.", null, true)
            gap!! < 7 -> GoalRecovery(goal, relevant.at, gap, "Continuité récente",
                "Dernière activité pertinente réalisée il y a $gap jour(s). Les garde-fous habituels restent appliqués.", 100, false)
            gap < 14 -> GoalRecovery(goal, relevant.at, gap, "Reprise prudente",
                "Interruption de $gap jours : première exposition plafonnée à 70 % de la dernière dose comparable lorsqu’elle est connue.", 70, true)
            gap < 28 -> GoalRecovery(goal, relevant.at, gap, "Reprise progressive",
                "Interruption de $gap jours : reprise par paliers 70 %, 80 % puis 90 % à confirmer par le réalisé, sans rattrapage.", 70, true)
            else -> GoalRecovery(goal, relevant.at, gap, "Repères à renouveler",
                "Dernière activité pertinente il y a $gap jours. Une nouvelle référence est requise avant le travail difficile ou spécifique.", null, true)
        }
    }

    private fun relevant(pack: Pack, activity: Activity, goal: Goal): Boolean {
        goal.exerciseTarget?.let { target ->
            return activity.sets.any { it.exercise == target.exercise } || activity.targets.any { it.exercise == target.exercise }
        }
        if (RunningGoals.protocol(pack, goal) != null) return activity.sport == "run"
        val quality = goal.quality ?: return false
        return pack.sports.find { it.id == activity.sport }?.transfers?.get(quality)?.let { it > 0 } == true ||
            activity.sets.any { row -> pack.exercises.find { it.id == row.exercise }?.transfers?.get(quality)?.let { it > 0 } == true }
    }
}

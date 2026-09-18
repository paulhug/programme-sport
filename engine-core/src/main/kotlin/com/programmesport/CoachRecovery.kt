package com.programmesport

data class GoalRecovery(
    val goal: Goal,
    val lastRelevantAt: Long?,
    val gapDays: Int?,
    val stage: String,
    val explanation: String,
    val volumePercent: Int?,
    val blocksHardWork: Boolean,
    val confirmedExposures: Int = 0,
)

/** Describes a return from the last relevant completed activity; it never creates a result. */
object CoachRecovery {
    private const val DAY = 86_400_000L

    fun review(pack: Pack, input: Input, goal: Goal, now: Long): GoalRecovery {
        val relevant = input.activities.asSequence()
            .filter { it.at <= now }
            .filter { activity -> relevant(pack, activity, goal) }
            .distinctBy {it.id}
            .sortedWith(compareBy<Activity> {it.at}.thenBy {it.id})
            .toList()
        val last = relevant.lastOrNull()
        if(last==null) return GoalRecovery(goal, null, null, "Référence à construire",
            "Aucune activité réalisée pertinente n’est disponible. Le Coach conserve une prise de repères prudente et n’invente pas de dose antérieure.", null, true)
        data class Episode(val boundary:Long,val gap:Int,val completed:Int)
        val historical=relevant.zipWithNext().mapNotNull {(before,after)->
            val days=((after.at-before.at)/DAY).toInt()
            if(days>=7) Episode(after.at,days,relevant.count {it.at>=after.at}) else null
        }.lastOrNull()
        val currentGap=((now-last.at)/DAY).toInt().coerceAtLeast(0)
        val episode=if(currentGap>=7) Episode(now,currentGap,0) else historical
        if(episode!=null && episode.completed<3) {
            val percent=when(episode.completed) {0->70;1->80;else->90}
            val stage=when {
                episode.completed>0 -> "Reprise progressive"
                episode.gap>=28 -> "Repères à renouveler"
                episode.gap>=14 -> "Reprise progressive"
                else -> "Reprise prudente"
            }
            val explanation=when {
                episode.completed>0 -> "Interruption de ${episode.gap} jours : ${episode.completed} exposition(s) confirmée(s), prochaine dose plafonnée à $percent % de la référence antérieure. Trois expositions sont requises avant le retour normal."
                episode.gap>=28 -> "Dernière activité pertinente il y a ${episode.gap} jours. Une nouvelle référence est requise avant le travail difficile ou spécifique."
                episode.gap>=14 -> "Interruption de ${episode.gap} jours : reprise par paliers 70 %, 80 % puis 90 % à confirmer par le réalisé, sans rattrapage."
                else -> "Interruption de ${episode.gap} jours : première exposition plafonnée à 70 % de la dernière dose comparable lorsqu’elle est connue."
            }
            return GoalRecovery(goal,last.at,episode.gap,stage,explanation,if(episode.completed==0 && episode.gap>=28) null else percent,true,episode.completed)
        }
        val gap = currentGap
        return when {
            gap < 7 -> GoalRecovery(goal, last.at, gap, "Continuité récente",
                "Dernière activité pertinente réalisée il y a $gap jour(s). Les garde-fous habituels restent appliqués.", 100, false)
            gap < 14 -> GoalRecovery(goal, last.at, gap, "Reprise prudente",
                "Interruption de $gap jours : première exposition plafonnée à 70 % de la dernière dose comparable lorsqu’elle est connue.", 70, true)
            gap < 28 -> GoalRecovery(goal, last.at, gap, "Reprise progressive",
                "Interruption de $gap jours : reprise par paliers 70 %, 80 % puis 90 % à confirmer par le réalisé, sans rattrapage.", 70, true)
            else -> GoalRecovery(goal, last.at, gap, "Repères à renouveler",
                "Dernière activité pertinente il y a $gap jours. Une nouvelle référence est requise avant le travail difficile ou spécifique.", null, true)
        }
    }

    private fun relevant(pack: Pack, activity: Activity, goal: Goal): Boolean {
        goal.exerciseTarget?.let { target ->
            return activity.sets.any { it.exercise == target.exercise } || activity.targets.any { it.exercise == target.exercise }
        }
        if (RunningGoals.protocol(pack, goal) != null) return activity.sport == "run"
        val quality = goal.quality ?: return false
        return pack.sports.find { it.id == activity.sport }?.qualities?.get(quality)?.let { it > 0 } == true ||
            activity.sets.any { row -> pack.exercises.find { it.id == row.exercise }?.transfers?.get(quality)?.let { it > 0 } == true }
    }
}

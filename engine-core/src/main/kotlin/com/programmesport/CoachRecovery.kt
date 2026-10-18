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
            .filter { it.at <= now && ActivityFacts.isTrainingInput(it) && it.reviewState == ReviewState.VERIFIED && it.conflicts.isEmpty() }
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
            return GoalRecovery(goal,last.at,currentGap,stage,explanation,if(episode.completed==0 && episode.gap>=28) null else percent,true,episode.completed)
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
        // SPORT 51 — contre-épreuve Sport 50 : pour les activités dont la preuve
        // d'exposition repose sur une DURÉE (sorties d'endurance : course, vélo,
        // marche, natation — sans séries réalisées), une sortie REJETÉE par le
        // verdict de durée active (périodes sans données, donnée incohérente,
        // pauses sans mesure pour un effort continu exigé) n'est PAS une
        // exposition démontrée : elle ne déclenche ni ne crédite une reprise.
        // Les activités prouvées par des SÉRIES (musculation, phases multisport
        // réalisées) gardent leur exposition telle quelle — l'exposition y est
        // dans les séries, pas dans une durée ; l'histoire n'est pas réécrite.
        val durationEvidenceSport = activity.sport in setOf("run", "bike", "walk", "swim", "ruck", "hike")
        if (durationEvidenceSport && activity.sets.none { it.block == Block.MAIN && it.exercise == "run" } &&
            ActiveDuration.verdict(activity).admissibility == ActiveDuration.Admissibility.REJECTED
        )
            return false
        goal.exerciseTarget?.let { target ->
            return activity.sets.any { it.exercise == target.exercise } || activity.targets.any { it.exercise == target.exercise }
        }
        if (RunningGoals.protocol(pack, goal) != null) {
            // Une séance enchaînée (sport multi) contient une phase course réelle : ses séries
            // de course réalisées sont un fait enregistré, pas un transfert inventé — elles
            // comptent pour la reprise course comme n'importe quelle sortie course.
            return activity.sport == "run" ||
                (activity.sets.any { it.exercise == "run" && it.block == Block.MAIN && it.context == "normal" })
        }
        val quality = goal.quality ?: return false
        return pack.sports.find { it.id == activity.sport }?.qualities?.get(quality)?.let { it > 0 } == true ||
            activity.sets.any { row -> pack.exercises.find { it.id == row.exercise }?.transfers?.get(quality)?.let { it > 0 } == true }
    }
}

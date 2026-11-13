package com.programmesport

import java.time.ZoneId

/** A currently admitted historical fact is distinct from a confirmation of the current level. */
data class GoalAchievement(val fact:GoalFact,val currentComparable:Boolean)

object GoalAchievementReview {
    fun read(goal:Goal,facts:List<GoalFact>,lowerIsBetter:Boolean,currentComparable:Boolean):GoalAchievement? {
        val target=goal.target ?: return null
        val fact=facts.lastOrNull {if(lowerIsBetter) it.point.value<=target else it.point.value>=target} ?: return null
        return GoalAchievement(fact,currentComparable && fact==facts.lastOrNull())
    }
    fun lineFr(reading:GoalAchievement,zone:ZoneId):String {
        val source="du ${GoalDates.display(reading.fact.point.at,zone)} (${zone.id})"
        return if(reading.currentComparable) "Cible atteinte dans le repère enregistré $source ; le statut reste à ton choix."
        else "Cible atteinte dans le repère historique enregistré $source ; niveau actuel non confirmé par ce repère historique. Ce fait ne promet aucune nouvelle date d’atteinte."
    }
}

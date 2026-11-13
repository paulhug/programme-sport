package com.programmesport

/** Call only at a real domain calculation. Its original safety input never becomes a model profile. */
internal object AssistantCalculationPrivacy {
    const val LOCAL_FACT = "Santé — proposition calculée sur le téléphone avec le contexte privé conservé pour la sûreté. " +
        "Les faits de ce calcul restent locaux ; aucune adaptation n’est enregistrée sans sa revue et sa confirmation."

    fun fact(world: AssistantWorld, at: Long = world.now): String? {
        if (world.settings.assistantHealthAccess) return null
        val hiddenActivity = world.input.activities.any { activity -> activity.at <= at && ActivityFacts.isTrainingInput(activity) &&
            !AssistantModelPrivacy.activityShareable(activity, world.activityProvenance) }
        val hiddenPain = world.input.pain.any { it.at <= at && it.status != "resolved" && (it.until == null || it.until!! > at) }
        val hiddenGoal = Coach.focusedGoals(world.input).any(AssistantModelPrivacy::goalContainsHealth)
        return LOCAL_FACT.takeIf { hiddenActivity || hiddenPain || hiddenGoal }
    }
}

package com.programmesport

/**
 * Adaptateur « avant » : moteur Android d'origine 82461af4 (#106). StructuredAvailability n'y existe pas :
 * le type est fourni par avant/StructuredAvailabilityStub.base.kt (données seules, AUCUNE logique), et les budgets
 * sont IGNORÉS — c'est exactement ce que fait ce moteur.
 */
internal object WeeklyBudgetPlannerAdapter {
    fun plan(pack: Pack, input: Input, engagements: List<SportEngagement>, now: Long, horizon: Int,
             @Suppress("UNUSED_PARAMETER") budgets: StructuredAvailability.WeeklyAvailability?): SportPlanner.Plan =
        SportPlanner.plan(pack, input, engagements, now, horizon)

    fun declaredBudget(@Suppress("UNUSED_PARAMETER") p: SportPlanner.ProposedSession): Int? = null

    fun overview(pack: Pack, input: Input, now: Long, engagements: List<SportEngagement>, horizon: Int,
                 @Suppress("UNUSED_PARAMETER") budgets: StructuredAvailability.WeeklyAvailability?): SportDirector.SportOverview =
        SportDirector.overview(pack, input, emptyList(), now, engagements = engagements, horizonDays = horizon)

    /** Préférence de jour (#29) ; absente du moteur d'origine. */
    fun dayPreference(@Suppress("UNUSED_PARAMETER") p: SportPlanner.ProposedSession): Any? = null
}

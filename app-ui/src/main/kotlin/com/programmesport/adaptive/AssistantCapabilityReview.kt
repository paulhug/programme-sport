package com.programmesport.adaptive

import com.programmesport.*

/** Value-driven dispatch shared by chat and proactive surfaces. Reads never enter draft preparation. */
internal fun presentAssistantCapability(request: CapabilityRequest, result: CapabilityResult,
    navigate: (AssistantNavigation) -> Unit, openWeekReview: (() -> Unit)?,
    prepare: (CapabilityRequest) -> Unit, explain: (String) -> Unit) {
    if (!result.succeeded) { explain(result.message); return }
    when (val value = result.value) {
        is CapabilityValue.Destination -> navigate(value.navigation)
        is CapabilityValue.WeekReview -> if (openWeekReview != null) openWeekReview()
            else explain("Le bilan de semaine n’est pas disponible depuis cet écran. Ouvre « Ma semaine » depuis Jour.")
        is CapabilityValue.WeekPlan, is CapabilityValue.WeeklyBudget,
        is CapabilityValue.GoalChange, is CapabilityValue.PlannedCancellation -> prepare(request)
        is CapabilityValue.Draft -> if (value.proposal.intents.isNotEmpty()) prepare(request) else explain(result.message)
        else -> explain(result.message)
    }
}

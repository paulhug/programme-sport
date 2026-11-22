package com.programmesport

/** Read-only bridge to the existing P4 budget operation; never an authority to write.
 * The host owns the captured request/report pair, expiry and canonical revision guards.
 */
object TrajectoryWeeklyBudgetReview {
    sealed interface Result
    data class Ready(val request: CapabilityRequest.ReplaceWeeklyBudget, val card: TrajectoryAdoptionCard) : Result {
        override fun toString() = "TrajectoryWeeklyBudgetReview.Ready(REDACTED)"
    }
    data class Refused(val reason: String) : Result

    fun prepare(request: SimulationRequest, report: SimulationReport, hypothesisId: String,
        currentFacts: UserTrajectoryFacts): Result {
        val hypothesis = request.hypotheses.singleOrNull { it.id == hypothesisId }
            as? ReplaceWeeklyMinutesHypothesis
            ?: return Refused("Seule une hypothèse de temps hebdomadaires peut préparer cette revue.")
        if (report.now != request.now || report.horizonDays != request.horizonDays)
            return Refused("Le calcul ne correspond plus à cette demande. Recalcule les hypothèses.")
        val arm = report.arms.singleOrNull { it.hypothesisId == hypothesisId }
        if (arm == null || !arm.accepted || arm.refusal != null)
            return Refused("Cette hypothèse n’a pas de résultat accepté. Recalcule les hypothèses.")
        val minutes = hypothesis.minutesByDay?.toMap()
        val change = WeeklyBudgets.replace(currentFacts.input.settings, minutes)
        if (!change.receipt.accepted)
            return Refused(change.receipt.reason ?: "Les temps hebdomadaires ne sont pas valides.")
        if (arm.declaredMinutesByDay != WeeklyBudgets.declared(minutes))
            return Refused("La répartition calculée ne correspond pas à cette hypothèse.")
        val card = TrajectoryAdoption.card(request, report, hypothesisId)
        val verification = TrajectoryAdoption.verify(card, currentFacts, request.now, request.horizonDays)
        if (!verification.matches) return Refused(verification.reason)
        if (change.receipt.before == change.receipt.after)
            return Refused("Ces temps hebdomadaires sont déjà déclarés. Aucune modification à préparer.")
        return Ready(CapabilityRequest.ReplaceWeeklyBudget(minutes), card)
    }
}

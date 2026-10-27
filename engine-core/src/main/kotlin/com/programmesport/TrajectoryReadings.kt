package com.programmesport

/**
 * Lectures comparables. Chaque phrase porte un seul [ValueStanding].
 * Aucune phrase ne promet une forme, un chrono ou une compatibilité physiologique.
 */
object TrajectoryReadings {
    fun availability(before: SimulationArm, after: SimulationArm): AvailabilityReading {
        val left = committed(before)
        val right = committed(after)
        val unchangedIds = left.keys.intersect(right.keys).filter { id -> left[id] == right[id] }.sorted()
        val engagementsUnchanged = left == right
        val incompatible = buildList {
            addAll(budgetRefusals(after).filter { it !in budgetRefusals(before) })
            val beforeDays = proposalDays(before)
            val afterDays = proposalDays(after)
            (beforeDays.keys - afterDays.keys).sorted().forEach { day ->
                add("Créneau complémentaire du $day présent avant, absent après.")
            }
        }
        val presentable = after.trajectory?.sessions.orEmpty().map { it.plan.id }
        val exposures = exposures(before, after)
        val preference = after.trajectory?.notices?.firstOrNull { it.contains("préférence") }
        val statements = mutableListOf<DifferenceStatement>()
        statements += DifferenceStatement(
            before.hypothesisId, after.hypothesisId, ValueStanding.DECLARED_CONSEQUENCE, "disponibilite",
            if (engagementsUnchanged) "Les engagements inscrits sont inchangés (${unchangedIds.size})."
            else "Des engagements inscrits diffèrent : ce n'est pas une simple baisse de disponibilité.",
            "SportPlanner.plan",
        )
        statements += DifferenceStatement(
            before.hypothesisId, after.hypothesisId,
            if (incompatible.isEmpty()) ValueStanding.EXACT_CALCULATION else ValueStanding.EXACT_CALCULATION,
            "creneaux",
            if (incompatible.isEmpty()) "Aucun créneau complémentaire n'est devenu incompatible."
            else "Créneaux devenus incompatibles ou retirés : ${incompatible.joinToString(" | ")}",
            "SportPlanner.plan",
        )
        statements += DifferenceStatement(
            before.hypothesisId, after.hypothesisId, ValueStanding.CONDITIONAL_PROPOSAL, "propositions",
            "Propositions conditionnelles encore présentables, sans date : ${presentable.ifEmpty { listOf("aucune") }.joinToString()}.",
            "Coach.build",
        )
        exposures.forEach { change ->
            statements += DifferenceStatement(
                before.hypothesisId, after.hypothesisId, change.standing, "exposition", change.text, "Coach.build",
            )
        }
        if (before.declaredMinutesSum != after.declaredMinutesSum) {
            statements += DifferenceStatement(
                before.hypothesisId, after.hypothesisId, ValueStanding.DECLARED_CONSEQUENCE, "disponibilite",
                "Budgets déclarés : ${before.declaredMinutesSum ?: "aucun"} min → ${after.declaredMinutesSum ?: "aucun"} min. " +
                    "Ce n'est pas le volume des cours inscrits.",
                "WeeklyBudgets",
            )
        }
        return AvailabilityReading(
            engagementsUnchanged, unchangedIds, incompatible, presentable, exposures, preference, statements,
        )
    }

    fun addedDiscipline(before: SimulationArm, after: SimulationArm, engagementId: String): DisciplineAdditionReading {
        val conflicts = after.planning?.discarded.orEmpty().filter { it.startsWith("Conflit de créneaux") }
        val statements = listOf(
            DifferenceStatement(
                before.hypothesisId, after.hypothesisId, ValueStanding.DECLARED_CONSEQUENCE, "discipline",
                "Engagement ajouté sur la copie : $engagementId. Minutes engagées ${before.horizonCommittedMinutes} → ${after.horizonCommittedMinutes}. " +
                    "Aucune amélioration physiologique n'est présumée.",
                "SportPlanner.plan",
            ),
            DifferenceStatement(
                before.hypothesisId, after.hypothesisId, ValueStanding.ESTIMATE, "discipline",
                "Séances complémentaires estimées : ${before.horizonProposedMinutes} → ${after.horizonProposedMinutes} min. " +
                    if (conflicts.isEmpty()) "Aucun conflit de créneaux signalé."
                    else "Conflits dits, non résolus : ${conflicts.joinToString(" | ")}",
                "SportPlanner.plan",
            ),
        )
        return DisciplineAdditionReading(
            engagementId, before.horizonCommittedMinutes, after.horizonCommittedMinutes,
            before.horizonProposedMinutes, after.horizonProposedMinutes, conflicts, statements,
        )
    }

    fun deadline(before: SimulationArm, after: SimulationArm, goalId: String): DeadlineReading {
        val left = before.goals.firstOrNull { it.goalId == goalId }
        val right = after.goals.firstOrNull { it.goalId == goalId }
        val text = "Période de préparation recalculée pour $goalId : " +
            "${left?.phase ?: "absente"} (${left?.daysToDeadline ?: "—"} jours) → " +
            "${right?.phase ?: "absente"} (${right?.daysToDeadline ?: "—"} jours). " +
            "Source : CoachPeriodization via Coach.build. Aucune réussite n'est garantie, aucun chrono n'est projeté."
        return DeadlineReading(
            goalId, left?.phase, right?.phase, left?.daysToDeadline, right?.daysToDeadline,
            listOf(DifferenceStatement(before.hypothesisId, after.hypothesisId, ValueStanding.EXACT_CALCULATION, "echeance", text, "CoachPeriodization.review")),
        )
    }

    fun restriction(before: SimulationArm, after: SimulationArm): RestrictionReading {
        val beforeIds = before.trajectory?.sessions.orEmpty().map { it.plan.id }
        val afterIds = after.trajectory?.sessions.orEmpty().map { it.plan.id }
        val removed = beforeIds.filter { it !in afterIds }
        val remaining = afterIds
        val respected = after.constraints.firstOrNull { it.code == "RESTRICTION" }?.respected
        val notCalculable = listOf(
            "Le respect de la restriction n'est pas recalculé créneau par créneau : il est jugé à l'instant du calcul.",
            "Aucune forme à la date de fin n'est calculée. La reprise éventuelle relit le même historique.",
            if (remaining.isEmpty()) "Aucune proposition compatible ne reste : c'est un résultat, pas un trou à remplir."
            else "Les propositions restantes ne couvrent pas ce que la restriction interdit.",
        )
        val blocker = after.trajectory?.notices?.firstOrNull { it.contains("restriction") || it.contains("Restriction") }
        val statements = listOf(
            DifferenceStatement(
                before.hypothesisId, after.hypothesisId, ValueStanding.EXACT_CALCULATION, "blocage",
                "Propositions retirées : ${removed.ifEmpty { listOf("aucune") }.joinToString()}. " +
                    "Encore présentables : ${remaining.ifEmpty { listOf("aucune") }.joinToString()}. " +
                    (blocker?.let { "Blocage dit par le moteur : $it" } ?: "Aucun texte de blocage supplémentaire."),
                "Coach.build",
            ),
            DifferenceStatement(
                before.hypothesisId, after.hypothesisId, ValueStanding.NOT_CALCULABLE, "blocage",
                notCalculable.joinToString(" "),
                "TrajectorySimulator",
            ),
        )
        return RestrictionReading(removed, remaining, respected, notCalculable, statements)
    }

    fun competition(arm: SimulationArm): CompetitionReading {
        val ids = arm.goals.map { it.goalId }
        val arbitrations = arm.trajectory?.arbitrations.orEmpty().map { item ->
            "${item.first.id} / ${item.second.id} : ${item.kind} — ${item.explanation}"
        }
        val blockers = arm.goals.flatMap { it.blockers }.distinct()
        val statements = listOf(
            DifferenceStatement(
                arm.hypothesisId, arm.hypothesisId, ValueStanding.EXACT_CALCULATION, "arbitrage",
                if (arbitrations.isEmpty()) "Aucun arbitrage : moins de deux objectifs suivis."
                else arbitrations.joinToString(" | "),
                "CoachPeriodization.arbitrate",
            ),
            DifferenceStatement(
                arm.hypothesisId, arm.hypothesisId, ValueStanding.NOT_CALCULABLE, "arbitrage",
                "Ces arbitrages ne disent pas qu'une compatibilité physiologique est certaine. Les performances restent séparées.",
                "Coach.build",
            ),
        )
        return CompetitionReading(ids, arbitrations, blockers, statements)
    }

    private fun committed(arm: SimulationArm): Map<String, String> =
        arm.planning?.occurrences.orEmpty()
            .filter { !it.engagementId.startsWith(TrajectorySimulator.TRAVEL_PREFIX) && !it.cancelled }
            .associate { it.engagementId to "${it.startAt}:${it.minutes}:${it.sport}" }

    private fun budgetRefusals(arm: SimulationArm): List<String> =
        arm.planning?.refusals.orEmpty()
            .filter { it.code == SportPlanner.PlanningRefusal.Code.DECLARED_BUDGET_INSUFFICIENT }
            .map { refusal ->
                val day = refusal.facts.localDate?.toString() ?: "jour non daté"
                "Budget déclaré insuffisant le $day pour ${refusal.goalId ?: "un objectif"}."
            }

    private fun proposalDays(arm: SimulationArm): Map<String, Int> =
        arm.planning?.proposals.orEmpty().groupBy { it.slot.startAt.toString() }.mapValues { it.value.size }

    private fun exposures(before: SimulationArm, after: SimulationArm): List<ExposureChange> {
        val left = counts(before)
        val right = counts(after)
        return (left.keys + right.keys).distinct().sorted().map { quality ->
            val a = left[quality] ?: 0
            val b = right[quality] ?: 0
            val standing = ValueStanding.CONDITIONAL_PROPOSAL
            val text = if (a == b) "Qualité $quality : $a exposition(s) conditionnelle(s), inchangée. Aucune baisse n'est déduite."
            else "Qualité $quality : $a → $b exposition(s) dans les propositions conditionnelles, sans date. " +
                "C'est un risque de moins d'occasions de proposition, pas une perte de forme."
            ExposureChange(quality, a, b, standing, text)
        }
    }

    private fun counts(arm: SimulationArm): Map<String, Int> {
        val out = linkedMapOf<String, Int>()
        arm.trajectory?.sessions.orEmpty().forEach { session ->
            session.qualities.sorted().forEach { quality -> out[quality] = (out[quality] ?: 0) + 1 }
        }
        return out
    }
}

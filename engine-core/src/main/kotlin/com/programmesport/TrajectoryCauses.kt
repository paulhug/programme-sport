package com.programmesport

/**
 * Attribution causale structurée. Une cause n'est posée que si l'hypothèse l'a déclarée
 * et qu'un seul code déclaré peut produire l'écart. Sinon le code est [CauseCode.INDETERMINATE].
 * Aucune grandeur physiologique.
 */
object TrajectoryCauses {
    fun attribute(before: SimulationArm, after: SimulationArm, hypothesis: TrajectoryHypothesis?): CausalComparison {
        val declared = declaredCodes(hypothesis).distinct()
        val declaredSet = declared.toSet()
        val effects = mutableListOf<CausalEffect>()
        if (!after.accepted) {
            effects += CausalEffect(
                code = if (declaredSet.size == 1) declaredSet.single() else CauseCode.INDETERMINATE,
                subject = "refus",
                references = listOf(after.hypothesisId),
                before = "accepté",
                after = "refusé",
                engine = "TrajectorySimulator",
                textFr = after.refusal ?: "Hypothèse refusée.",
            )
        } else {
            val goalIds = (before.goals.map { it.goalId } + after.goals.map { it.goalId }).distinct().sorted()
            goalIds.forEach { id ->
                val left = before.goals.firstOrNull { it.goalId == id }
                val right = after.goals.firstOrNull { it.goalId == id }
                if (left?.daysToDeadline != right?.daysToDeadline || left?.phase != right?.phase) {
                    effects += effect(
                        declaredSet,
                        setOf(CauseCode.CLOSER_DEADLINE, CauseCode.DEADLINE_MOVED, CauseCode.DECLARED_ZONE),
                        "echeance",
                        listOf(id),
                        "${left?.phase ?: "—"}/${left?.daysToDeadline ?: "—"}",
                        "${right?.phase ?: "—"}/${right?.daysToDeadline ?: "—"}",
                        "CoachPeriodization.review via Coach.build",
                        "Échéance de $id : ${left?.phase ?: "—"} (${left?.daysToDeadline ?: "—"} jours) → ${right?.phase ?: "—"} (${right?.daysToDeadline ?: "—"} jours). Aucune réussite n'est déduite.",
                    )
                }
            }
            if (before.horizonCommittedMinutes != after.horizonCommittedMinutes || before.horizonCommittedSessions != after.horizonCommittedSessions) {
                effects += effect(
                    declaredSet,
                    setOf(CauseCode.ADDED_ENGAGEMENT, CauseCode.SUSPENDED_ENGAGEMENT, CauseCode.DECLARED_UNAVAILABILITY),
                    "engagements",
                    engagementRefs(hypothesis),
                    "${before.horizonCommittedSessions}/${before.horizonCommittedMinutes}",
                    "${after.horizonCommittedSessions}/${after.horizonCommittedMinutes}",
                    "SportPlanner.plan",
                    "Séances engagées sur l'horizon : ${before.horizonCommittedSessions} (${before.horizonCommittedMinutes} min) → ${after.horizonCommittedSessions} (${after.horizonCommittedMinutes} min).",
                )
            }
            if (before.conditionalSessionCount != after.conditionalSessionCount || before.conditionalMinutes != after.conditionalMinutes) {
                effects += effect(
                    declaredSet,
                    setOf(
                        CauseCode.SPORT_RESTRICTION, CauseCode.EQUIPMENT_UNAVAILABLE, CauseCode.REDUCED_AVAILABILITY,
                        CauseCode.GOAL_PRIORITY, CauseCode.MISSING_DATA, CauseCode.CLOSER_DEADLINE, CauseCode.DEADLINE_MOVED,
                    ),
                    "propositions-conditionnelles",
                    emptyList(),
                    "${before.conditionalSessionCount}/${before.conditionalMinutes}",
                    "${after.conditionalSessionCount}/${after.conditionalMinutes}",
                    "Coach.build",
                    "Propositions conditionnelles : ${before.conditionalSessionCount} (${before.conditionalMinutes} min) → ${after.conditionalSessionCount} (${after.conditionalMinutes} min). Elles restent sans date.",
                )
            }
            if (before.declaredMinutesSum != after.declaredMinutesSum) {
                effects += effect(
                    declaredSet,
                    setOf(CauseCode.REDUCED_AVAILABILITY),
                    "budget-declare",
                    emptyList(),
                    before.declaredMinutesSum?.toString() ?: "aucun",
                    after.declaredMinutesSum?.toString() ?: "aucun",
                    "WeeklyBudgets",
                    "Minutes hebdomadaires déclarées : ${before.declaredMinutesSum ?: "aucune"} → ${after.declaredMinutesSum ?: "aucune"}.",
                )
            }
            val beforeBudget = before.constraints.filter { it.code.startsWith("PLAN_") }.map { it.code }.toSet()
            val afterBudget = after.constraints.filter { it.code.startsWith("PLAN_") }.map { it.code }.toSet()
            if (beforeBudget != afterBudget) {
                val row = effect(
                    declaredSet,
                    setOf(CauseCode.REDUCED_AVAILABILITY),
                    "refus-planning",
                    (afterBudget - beforeBudget).sorted(),
                    beforeBudget.sorted().joinToString().ifEmpty { "aucun" },
                    afterBudget.sorted().joinToString().ifEmpty { "aucun" },
                    "SportPlanner.plan",
                    "Refus de planning : ${beforeBudget.size} → ${afterBudget.size}.",
                )
                val insufficient = (afterBudget - beforeBudget).any { it.contains("DECLARED_BUDGET") }
                effects += if (row.code == CauseCode.REDUCED_AVAILABILITY && insufficient) {
                    row.copy(code = CauseCode.INSUFFICIENT_BUDGET)
                } else row
            }
            val beforeMissing = before.constraints.filter { it.code.contains("MISSING") }.map { it.code }.toSet()
            val afterMissing = after.constraints.filter { it.code.contains("MISSING") }.map { it.code }.toSet()
            if (beforeMissing != afterMissing) {
                effects += effect(
                    declaredSet,
                    setOf(CauseCode.MISSING_DATA),
                    "donnee-absente",
                    (afterMissing - beforeMissing).sorted(),
                    beforeMissing.sorted().joinToString().ifEmpty { "aucune" },
                    afterMissing.sorted().joinToString().ifEmpty { "aucune" },
                    "Coach.build",
                    "Contraintes de donnée absente : ${beforeMissing.size} → ${afterMissing.size}.",
                )
            }
        }
        val unchanged = unchanged(before, after)
        return CausalComparison(before.hypothesisId, after.hypothesisId, declared, effects, unchanged)
    }

    private fun effect(
        declared: Set<CauseCode>,
        producers: Set<CauseCode>,
        subject: String,
        references: List<String>,
        before: String,
        after: String,
        engine: String,
        text: String,
    ): CausalEffect {
        val hit = declared.intersect(producers)
        val code = if (hit.size == 1) hit.single() else CauseCode.INDETERMINATE
        val sentence = if (code == CauseCode.INDETERMINATE) {
            "Attribution indéterminée pour $subject. Causes déclarées : ${declared.joinToString { it.name }.ifEmpty { "aucune" }}. $text"
        } else text
        return CausalEffect(code, subject, references, before, after, engine, sentence)
    }

    private fun unchanged(before: SimulationArm, after: SimulationArm): List<UnchangedReference> {
        val rows = mutableListOf<UnchangedReference>()
        if (before.horizonCommittedSessions == after.horizonCommittedSessions && before.horizonCommittedMinutes == after.horizonCommittedMinutes) {
            rows += UnchangedReference(
                CauseCode.ADDED_ENGAGEMENT, emptyList(),
                "Le volume engagé sur l'horizon reste ${after.horizonCommittedSessions} séances, ${after.horizonCommittedMinutes} min.",
            )
        }
        rows += UnchangedReference(
            CauseCode.REALIZED_ACTIVITY, emptyList(),
            "L'hypothèse ne modifie pas le journal. Les activités réalisées restent celles de l'entrée.",
        )
        if (before.goals.map { it.goalId to it.daysToDeadline } == after.goals.map { it.goalId to it.daysToDeadline }) {
            rows += UnchangedReference(
                CauseCode.CLOSER_DEADLINE, before.goals.map { it.goalId },
                "Les échéances lues restent les mêmes.",
            )
        }
        return rows
    }

    private fun engagementRefs(hypothesis: TrajectoryHypothesis?): List<String> = when (hypothesis) {
        null -> emptyList()
        is BundleHypothesis -> hypothesis.parts.flatMap { engagementRefs(it) }
        is AddRecurringEngagementHypothesis -> listOf(hypothesis.engagement.id)
        is SuspendEngagementHypothesis -> listOf(hypothesis.engagementId)
        else -> emptyList()
    }

    fun declaredCodes(hypothesis: TrajectoryHypothesis?): List<CauseCode> = when (hypothesis) {
        null -> emptyList()
        is BundleHypothesis -> hypothesis.parts.flatMap { declaredCodes(it) }
        is ReplaceWeeklyMinutesHypothesis, is SessionBudgetHypothesis -> listOf(CauseCode.REDUCED_AVAILABILITY)
        is DeclaredPriorityHypothesis, is FocusGoalsHypothesis -> listOf(CauseCode.GOAL_PRIORITY)
        is ShiftDeadlineHypothesis -> listOf(if (hypothesis.deltaDays < 0) CauseCode.CLOSER_DEADLINE else CauseCode.DEADLINE_MOVED)
        is SetDeadlineHypothesis -> listOf(CauseCode.DEADLINE_MOVED)
        is TemporaryRestrictionHypothesis, is PauseDisciplineHypothesis -> listOf(CauseCode.SPORT_RESTRICTION)
        is AddRecurringEngagementHypothesis -> listOf(CauseCode.ADDED_ENGAGEMENT)
        is SuspendEngagementHypothesis -> listOf(CauseCode.SUSPENDED_ENGAGEMENT)
        is WithoutEquipmentHypothesis -> listOf(CauseCode.EQUIPMENT_UNAVAILABLE)
        is DeclareZoneHypothesis -> listOf(CauseCode.DECLARED_ZONE)
        is TravelWeekHypothesis -> listOf(CauseCode.DECLARED_UNAVAILABILITY)
        is UnchangedHypothesis, is FewerConditionalProposalsHypothesis, is ComplementaryDisciplineHypothesis, is PreferredQualityHypothesis -> emptyList()
    }
}

enum class CauseCode {
    REDUCED_AVAILABILITY,
    GOAL_PRIORITY,
    CLOSER_DEADLINE,
    DEADLINE_MOVED,
    SPORT_RESTRICTION,
    ADDED_ENGAGEMENT,
    SUSPENDED_ENGAGEMENT,
    INSUFFICIENT_BUDGET,
    MISSING_DATA,
    EQUIPMENT_UNAVAILABLE,
    REALIZED_ACTIVITY,
    DECLARED_ZONE,
    DECLARED_UNAVAILABILITY,
    INDETERMINATE,
}

data class CausalEffect(
    val code: CauseCode,
    val subject: String,
    val references: List<String>,
    val before: String,
    val after: String,
    val engine: String,
    val textFr: String,
)

data class UnchangedReference(
    val code: CauseCode,
    val references: List<String>,
    val textFr: String,
)

data class CausalComparison(
    val beforeId: String,
    val afterId: String,
    val declared: List<CauseCode>,
    val effects: List<CausalEffect>,
    val unchanged: List<UnchangedReference>,
)

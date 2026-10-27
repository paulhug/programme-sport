package com.programmesport

import java.security.MessageDigest
import java.nio.charset.StandardCharsets

/**
 * Contrat lu par une future carte d'action (P4). Ce module ne écrit rien :
 * il donne l'empreinte des faits et refuse l'adoption si cette empreinte a changé.
 */
object TrajectoryAdoption {
    fun fingerprint(facts: UserTrajectoryFacts, now: Long, horizonDays: Int): String {
        val text = canonical(facts, now, horizonDays)
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun card(request: SimulationRequest, report: SimulationReport, hypothesisId: String): TrajectoryAdoptionCard {
        val hypothesis = request.hypotheses.firstOrNull { it.id == hypothesisId }
            ?: return TrajectoryAdoptionCard(
                hypothesisId, emptyList(), "", "", emptyList(),
                listOf("Hypothèse absente de la demande : aucun brouillon."),
                fingerprint(request.facts, request.now, request.horizonDays),
                persisted = false,
            )
        val arm = report.arms.firstOrNull { it.hypothesisId == hypothesisId }
        val comparison = report.comparisons.firstOrNull { it.beforeId == report.baseline.hypothesisId && it.afterId == hypothesisId }
        val origin = report.baseline
        val differences = comparison?.deltas.orEmpty().map { delta ->
            "${delta.subject} ${delta.kind} ${delta.id} : ${delta.explanation}"
        }
        return TrajectoryAdoptionCard(
            hypothesisId = hypothesisId,
            changedParameters = parameters(hypothesis),
            originState = stateOf(origin),
            recalculatedState = if (arm == null) "Bras absent." else stateOf(arm),
            proposedDifferences = differences,
            preconditions = listOf(
                "Les faits d'entrée doivent porter la même empreinte. Sinon, recalculer avant toute adoption.",
                "Ce brouillon n'écrit ni le journal, ni les réglages, ni les engagements.",
                "P4 devra réappliquer l'hypothèse par les écritures déjà existantes, puis confirmer de façon atomique.",
                "Aucune donnée physiologique future n'est une précondition : il n'y en a pas.",
            ),
            factsFingerprint = fingerprint(request.facts, request.now, request.horizonDays),
            persisted = false,
        )
    }

    fun verify(card: TrajectoryAdoptionCard, facts: UserTrajectoryFacts, now: Long, horizonDays: Int): AdoptionVerification {
        val current = fingerprint(facts, now, horizonDays)
        return if (current == card.factsFingerprint) {
            AdoptionVerification(true, "Empreinte identique. Les faits n'ont pas changé depuis le calcul. Rien n'est écrit pour autant.")
        } else {
            AdoptionVerification(false, "Empreinte différente. Les faits ont changé : une adoption exige un recalcul. Rien n'est écrit.")
        }
    }

    private fun stateOf(arm: SimulationArm): String =
        "accepté=${arm.accepted}; conditionnelles=${arm.conditionalSessionCount}/${arm.conditionalMinutes} min; " +
            "engagées=${arm.horizonCommittedSessions}/${arm.horizonCommittedMinutes} min; " +
            "complémentaires=${arm.horizonProposedSessions}/${arm.horizonProposedMinutes} min; calendrier=${arm.calendar}"

    private fun parameters(hypothesis: TrajectoryHypothesis): List<String> = when (hypothesis) {
        is UnchangedHypothesis -> listOf("aucune modification")
        is SuspendEngagementHypothesis -> listOf("suspendre ${hypothesis.engagementId}")
        is ShiftDeadlineHypothesis -> listOf("déplacer ${hypothesis.goalId} de ${hypothesis.deltaDays} jours civils")
        is SetDeadlineHypothesis -> listOf("fixer l'échéance de ${hypothesis.goalId}")
        is TemporaryRestrictionHypothesis -> listOf(
            "restriction ${hypothesis.zone}/${hypothesis.side} ${hypothesis.durationDays} jours règles ${hypothesis.rules.sorted().joinToString()}",
        )
        is ReplaceWeeklyMinutesHypothesis -> listOf("budgets ${hypothesis.minutesByDay?.toSortedMap()}")
        is SessionBudgetHypothesis -> listOf("budget de séance ${hypothesis.coachMaxMinutes} min")
        is PreferredQualityHypothesis -> listOf("qualité préférée ${hypothesis.qualityId}")
        is FocusGoalsHypothesis -> listOf("objectifs suivis ${hypothesis.goalIds.sorted()}")
        is DeclaredPriorityHypothesis -> listOf("priorité ${hypothesis.goalId}=${hypothesis.priority}")
        is ComplementaryDisciplineHypothesis -> listOf("complément ${hypothesis.goalId} → ${hypothesis.kind}")
        is AddRecurringEngagementHypothesis -> listOf(
            "ajouter ${hypothesis.engagement.id} ${hypothesis.engagement.sport} jour ${hypothesis.engagement.dayIso} ${hypothesis.engagement.minutes} min",
        )
        is PauseDisciplineHypothesis -> listOf("pause ${hypothesis.sportId}")
        is TravelWeekHypothesis -> listOf("voyage ${hypothesis.days} jours dès ${hypothesis.startAt}")
        is FewerConditionalProposalsHypothesis -> listOf("retirer ${hypothesis.drop} proposition(s) conditionnelle(s)")
        is WithoutEquipmentHypothesis -> listOf("sans matériel")
        is BundleHypothesis -> hypothesis.parts.flatMap { parameters(it) }
    }

    private fun canonical(facts: UserTrajectoryFacts, now: Long, horizonDays: Int): String = buildString {
        append("v1|").append(now).append('|').append(horizonDays).append('|').append(facts.withoutEquipment).append('\n')
        val settings = facts.input.settings
        append("tz=").append(settings.timeZoneId).append("|pace=").append(settings.easyPace)
        append("|max=").append(settings.coachMaxMinutes)
        append("|pref=").append(settings.coachPreferredQuality).append('@').append(settings.coachPreferenceAt)
        append("|plan=").append(settings.coachPreferredPlan)
        append("|windows=").append(settings.windows.joinToString(","))
        append("|goalsel=").append(settings.coachGoalIds?.sorted()?.joinToString(","))
        append("|weekly=").append(settings.weeklyMinutes?.toSortedMap()?.entries?.joinToString(",") { "${it.key}:${it.value}" })
        append("|avail=").append(settings.availability.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" })
        append('\n')
        facts.input.goals.sortedBy { it.id }.forEach { goal ->
            append("g|").append(goal.id).append('|').append(goal.quality).append('|').append(goal.metric)
            append('|').append(goal.target).append('|').append(goal.priority).append('|').append(goal.deadline)
            append('|').append(goal.status).append('|').append(goal.exerciseTarget?.exercise).append('\n')
        }
        facts.input.pain.sortedBy { it.id }.forEach { pain ->
            append("p|").append(pain.id).append('|').append(pain.zone).append('|').append(pain.side)
            append('|').append(pain.rules.sorted().joinToString(",")).append('|').append(pain.until)
            append('|').append(pain.redFlag).append('|').append(pain.status).append('\n')
        }
        facts.engagements.sortedBy { it.id }.forEach { engagement ->
            append("e|").append(engagement.id).append('|').append(engagement.sport).append('|').append(engagement.recurrence)
            append('|').append(engagement.dayIso).append('|').append(engagement.dayAt).append('|').append(engagement.startMinute)
            append('|').append(engagement.minutes).append('|').append(engagement.zoneId).append('|').append(engagement.status)
            append('|').append(engagement.fromAt).append('|').append(engagement.untilAt).append('|')
            append(engagement.exceptions.sortedBy { it.id }.joinToString(",") { "${it.id}:${it.kind}:${it.day}" })
            append('\n')
        }
        facts.input.activities.sortedWith(compareBy({ it.id }, { it.at })).forEach { activity ->
            append("a|").append(activity.id).append('|').append(activity.sport).append('|').append(activity.at)
            append('|').append(activity.state).append('|').append(activity.duration).append('|').append(activity.activeDuration)
            append('|').append(activity.sources.joinToString(",") { "${it.origin}:${it.name}" })
            append('\n')
        }
        facts.tests.sortedBy { it.id }.forEach { test ->
            append("t|").append(test.id).append('|').append(test.protocol).append('|').append(test.at).append('|').append(test.value).append('\n')
        }
    }
}

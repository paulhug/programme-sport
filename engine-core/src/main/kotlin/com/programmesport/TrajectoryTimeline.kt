package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Traduit un bras de simulation vers les faits que le Fil peut montrer.
 *
 * Ce module ne construit pas `FutureArm` : l'adaptateur appartient à Codex.
 * Une date n'est posée que si un moteur l'a déjà calculée (occurrence, proposition
 * complémentaire, échéance déclarée, restriction). L'ordre des cinq propositions
 * de [Coach.build] ne devient jamais un jour. L'instant, l'engagement et le plan
 * sont recopiés pour qu'un `TimelineEvent` puisse être rempli sans les inventer.
 */
object TrajectoryTimeline {
    fun read(arm: SimulationArm, facts: UserTrajectoryFacts, zone: ZoneId, horizonDays: Int): SimulationTimeline {
        val items = mutableListOf<FilItem>()
        if (!arm.accepted) {
            items += undated(
                id = "refus", kind = FilItemKind.UNKNOWN_HORIZON, standing = ValueStanding.NOT_CALCULABLE, sport = null,
                label = arm.refusal ?: "Hypothèse refusée.",
                method = "Hypothèse refusée avant calcul.",
                limits = "Aucun calendrier n'est produit pour une hypothèse refusée.",
                origin = "TrajectorySimulator", ghost = false,
            )
            return SimulationTimeline(arm.hypothesisId, zone.id, items)
        }
        when (arm.calendar) {
            CalendarReading.NOT_A_CALENDAR -> items += undated(
                id = "horizon", kind = FilItemKind.UNKNOWN_HORIZON, standing = ValueStanding.NOT_CALCULABLE, sport = null,
                label = "Horizon non daté ($horizonDays jours).",
                method = arm.calendarReason,
                limits = "Aucune séance complémentaire n'est inventée pour combler l'horizon.",
                origin = "SportPlanner.plan", ghost = false,
            )
            CalendarReading.COMMITMENTS_ONLY -> items += undated(
                id = "hors-propositions", kind = FilItemKind.UNKNOWN_HORIZON, standing = ValueStanding.NOT_CALCULABLE, sport = null,
                label = "Séances complémentaires non calculées au-delà de 31 jours.",
                method = arm.calendarReason,
                limits = "L'incertitude grandit avec l'horizon : la récurrence déclarée n'est pas une présence garantie, et aucune séance n'est ajoutée.",
                origin = "SportPlanner.plan(commitmentsOnly = true)", ghost = false,
            )
            CalendarReading.ESTIMATED_FROM_WINDOWS -> items += undated(
                id = "estimation-fenetres", kind = FilItemKind.DATED_COMPLEMENTARY, standing = ValueStanding.ESTIMATE, sport = null,
                label = "Créneaux estimés depuis les fenêtres déclarées.",
                method = arm.calendarReason,
                limits = "Ce n'est pas un engagement tenu.",
                origin = "SportPlanner.plan", ghost = false,
            )
            CalendarReading.DATED_COMMITMENTS -> Unit
        }
        arm.planning?.occurrences.orEmpty().forEach { occurrence ->
            val travel = occurrence.engagementId.startsWith(TrajectorySimulator.TRAVEL_PREFIX)
            val day = Instant.ofEpochMilli(occurrence.startAt).atZone(zone).toLocalDate()
            if (travel) {
                items += dated(
                    "indispo-${occurrence.engagementId}", FilItemKind.UNAVAILABILITY, ValueStanding.DECLARED_CONSEQUENCE,
                    day, occurrence.sport, occurrence.label,
                    occurrence.minutes.toDouble(), "min",
                    "Occupation des fenêtres déclarées sur la copie, à l'instant de l'engagement hypothétique.",
                    "Ce n'est pas une activité et ce n'est pas un volume d'entraînement.",
                    "SportPlanner.plan", ghost = false,
                    at = occurrence.startAt, engagementId = occurrence.engagementId,
                )
            } else if (occurrence.cancelled) {
                items += dated(
                    "annule-${occurrence.engagementId}@${occurrence.startAt}", FilItemKind.DATED_ENGAGEMENT,
                    ValueStanding.DECLARED_CONSEQUENCE, day, occurrence.sport, "${occurrence.label} · annulé",
                    null, null,
                    "Exception d'annulation lue par SportPlanner, jour civil du fuseau de planification.",
                    "Une annulation ne compte pas comme une durée d'entraînement.",
                    "SportPlanner.plan", ghost = false,
                    at = occurrence.startAt, engagementId = occurrence.engagementId,
                )
            } else {
                val effective = occurrence.movedTo ?: occurrence
                val effectiveDay = Instant.ofEpochMilli(effective.startAt).atZone(zone).toLocalDate()
                items += dated(
                    "engagement-${effective.engagementId}@${effective.startAt}", FilItemKind.DATED_ENGAGEMENT,
                    ValueStanding.DECLARED_CONSEQUENCE, effectiveDay, effective.sport, effective.label,
                    effective.minutes.toDouble(), "min",
                    "Occurrence d'un engagement déclaré, jour civil de ${zone.id}, pas le jour UTC.",
                    "La durée est celle déclarée. Elle ne dit pas que la séance aura lieu.",
                    "SportPlanner.plan", ghost = true,
                    at = effective.startAt, engagementId = effective.engagementId,
                )
            }
        }
        arm.planning?.proposals.orEmpty().forEach { proposal ->
            val offered = proposal.proposal
            val day = Instant.ofEpochMilli(proposal.slot.startAt).atZone(zone).toLocalDate()
            val minutes = offered.plan?.estimatedMinutes
            val sport = offered.plan?.plan?.sport ?: offered.request.kind.sport
            val name = offered.plan?.plan?.name ?: offered.request.kind.label
            items += dated(
                "complement-${proposal.placedForGoalId}@$day@${proposal.slot.startMinute}",
                FilItemKind.DATED_COMPLEMENTARY, ValueStanding.ESTIMATE, day, sport, name,
                minutes?.toDouble(), "min",
                "Créneau placé par SportPlanner à partir des fenêtres, des budgets et des engagements. Raison : ${proposal.reason}",
                "Estimation de planification. Pas un fait, pas une proposition conditionnelle du Coach, pas une fourchette physiologique.",
                "SportPlanner.plan", ghost = minutes != null,
                at = proposal.slot.startAt, planId = offered.plan?.plan?.id,
            )
        }
        arm.trajectory?.sessions.orEmpty().forEachIndexed { index, session ->
            items += undated(
                id = "conditionnelle-$index-${session.plan.id}", kind = FilItemKind.CONDITIONAL_PROPOSAL,
                standing = ValueStanding.CONDITIONAL_PROPOSAL, sport = session.plan.sport, label = session.plan.name,
                method = "Proposition ${index + 1} du classement Coach.build (${session.stability}). Minutes estimées : ${session.estimatedMinutes}. Aucune date.",
                limits = "L'ordre dans la liste de cinq n'est pas un calendrier. ${session.reasons.lastOrNull().orEmpty()}",
                origin = "Coach.build", ghost = false,
                low = session.estimatedMinutes.toDouble(), high = session.estimatedMinutes.toDouble(), unit = "min",
                planId = session.plan.id,
            )
        }
        facts.input.goals.filter { it.deadline != null && it.status == GoalStatus.ACTIVE }.sortedBy { it.id }.forEach { goal ->
            val day = Instant.ofEpochMilli(goal.deadline!!).atZone(zone).toLocalDate()
            val period = arm.trajectory?.periodization?.firstOrNull { it.goal.id == goal.id }
            items += dated(
                "echeance-${goal.id}", FilItemKind.GOAL_DATE, ValueStanding.DECLARED_CONSEQUENCE, day, null, goal.name,
                null, null,
                "Échéance déclarée, jour civil de ${zone.id}. Phase lue : ${period?.phase?.name ?: "non calculée"} (${period?.daysToDeadline ?: "—"} jours).",
                "Une échéance n'est pas un résultat de course. TimelineProjection exige une fourchette numérique : cette date n'y entre pas. Le Fil la dessine déjà comme échéance.",
                "CoachPeriodization.review via Coach.build", ghost = false,
            )
        }
        facts.input.pain.filter { it.status != "resolved" }.sortedBy { it.id }.forEach { pain ->
            val untilDay = pain.until?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            items += FilItem(
                id = "restriction-${pain.id}",
                kind = FilItemKind.TEMPORARY_RESTRICTION,
                standing = ValueStanding.DECLARED_CONSEQUENCE,
                day = untilDay,
                sport = null,
                labelFr = "Restriction ${pain.zone} · jusqu'au ${untilDay ?: "non daté"}",
                low = null,
                high = null,
                unit = null,
                methodFr = "Douleur déclarée sur la copie. Active tant que until > instant, règle déjà présente dans le Coach. Règles : ${pain.rules.sorted().joinToString()}.",
                limitsFr = "Pas de diagnostic. Le respect jour par jour sur l'horizon n'est pas calculé : la douleur est jugée à l'instant du calcul.",
                origin = "Coach.build",
                ghostOnFil = false,
            )
        }
        val weekly = facts.input.settings.weeklyMinutes
        if (weekly != null) {
            val readable = weekly.toSortedMap().entries.joinToString { "${it.key}=${it.value}" }
            items += undated(
                id = "budgets", kind = FilItemKind.AVAILABILITY, standing = ValueStanding.DECLARED_CONSEQUENCE, sport = null,
                label = "Budgets hebdomadaires déclarés : $readable.",
                method = "Somme des jours renseignés : ${weekly.values.sum()} min. Un jour absent est inconnu, jamais indisponible.",
                limits = "Ces minutes ne sont pas un volume de séances engagées, ni une charge réalisée.",
                origin = "WeeklyBudgets", ghost = false,
            )
        } else {
            items += undated(
                id = "budgets-absents", kind = FilItemKind.AVAILABILITY, standing = ValueStanding.MISSING, sport = null,
                label = "Aucun budget hebdomadaire déclaré.",
                method = "L'absence de budget n'est pas une disponibilité nulle.",
                limits = "Aucun volume journalier n'est déduit.",
                origin = "WeeklyBudgets", ghost = false,
            )
        }
        return SimulationTimeline(arm.hypothesisId, zone.id, items)
    }

    private fun dated(
        id: String,
        kind: FilItemKind,
        standing: ValueStanding,
        day: LocalDate,
        sport: String?,
        label: String,
        low: Double?,
        unit: String?,
        method: String,
        limits: String,
        origin: String,
        ghost: Boolean,
        at: Long? = null,
        engagementId: String? = null,
        planId: String? = null,
    ) = FilItem(
        id, kind, standing, day, sport, label, low, if (low == null) null else low, unit, method, limits, origin,
        ghost && low != null, at, engagementId, planId,
    )

    private fun undated(
        id: String,
        kind: FilItemKind,
        standing: ValueStanding,
        sport: String?,
        label: String,
        method: String,
        limits: String,
        origin: String,
        ghost: Boolean,
        low: Double? = null,
        high: Double? = null,
        unit: String? = null,
        planId: String? = null,
    ) = FilItem(id, kind, standing, null, sport, label, low, high, unit, method, limits, origin, ghost, null, null, planId)
}

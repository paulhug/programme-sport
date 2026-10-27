package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lecture d'un horizon long. Elle ne date jamais une proposition de [Coach.build].
 * Au-delà du jour calculable, elle pose une zone inconnue au lieu de prolonger le programme.
 *
 * [SportPlanner.plan] avec `commitmentsOnly` sait déjà développer les occurrences
 * déclarées de 32 à 1096 jours. Cette lecture range ce résultat. Le champ
 * [SimulationArm.planning] reste vide quand l'horizon demandé dépasse 1096 jours :
 * les occurrences du préfixe calculable vivent ici, pas dans un calendrier inventé.
 */
object TrajectoryLongHorizon {
    const val COMPLEMENTARY_LIMIT_DAYS = 31
    const val COMMITMENT_LIMIT_DAYS = 1096

    fun read(
        facts: UserTrajectoryFacts,
        trajectory: CoachTrajectory?,
        plan: SportPlanner.Plan?,
        zone: ZoneId,
        now: Long,
        requestedDays: Int,
        calculableDays: Int,
    ): LongHorizonReading {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val recorded = facts.engagements
            .filter { !it.id.startsWith(TrajectorySimulator.TRAVEL_PREFIX) }
            .sortedBy { it.id }
            .map { engagement ->
                RecordedEngagement(
                    engagement.id, engagement.label, engagement.sport, engagement.recurrence.name,
                    engagement.dayIso, engagement.startMinute, engagement.minutes, engagement.zoneId, engagement.status.name,
                )
            }
        val occurrences = mutableListOf<CalculableOccurrence>()
        val unavailability = mutableListOf<CalculableOccurrence>()
        plan?.occurrences.orEmpty().sortedWith(compareBy({ it.engagementId }, { it.startAt })).forEach { occurrence ->
            val effective = occurrence.movedTo ?: occurrence
            val engagementZone = facts.engagements.firstOrNull { it.id == occurrence.engagementId }?.zoneId
                ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                ?: zone
            val civil = Instant.ofEpochMilli(effective.startAt).atZone(engagementZone)
            val row = CalculableOccurrence(
                engagementId = occurrence.engagementId,
                at = effective.startAt,
                day = civil.toLocalDate().toString(),
                hour = civil.hour,
                minute = civil.minute,
                elapsedMinutes = effective.minutes,
                sport = effective.sport,
                cancelled = occurrence.cancelled,
                zoneId = engagementZone.id,
            )
            if (occurrence.engagementId.startsWith(TrajectorySimulator.TRAVEL_PREFIX)) unavailability += row
            else occurrences += row
        }
        val undated = trajectory?.sessions.orEmpty().map { session ->
            UndatedProposal(session.plan.id, session.plan.name, session.estimatedMinutes)
        }
        val deadlines = facts.input.goals
            .filter { it.deadline != null }
            .sortedBy { it.id }
            .map { goal ->
                val civil = Instant.ofEpochMilli(goal.deadline!!).atZone(zone)
                val day = civil.toLocalDate()
                HorizonDeadline(
                    goal.id, goal.name, goal.deadline!!, day.toString(),
                    insideCalculable = calculableDays > 0 && !day.isBefore(today) && day.isBefore(today.plusDays(calculableDays.toLong())),
                )
            }
        val unknown = unknownBands(today, requestedDays, calculableDays, facts.engagements.isNotEmpty(), plan != null)
        return LongHorizonReading(
            requestedDays = requestedDays,
            calculableDays = calculableDays,
            planningZoneId = zone.id,
            recordedEngagements = recorded,
            occurrences = occurrences,
            unavailability = unavailability,
            undatedProposals = undated,
            unknown = unknown,
            deadlines = deadlines,
        )
    }

    private fun unknownBands(
        today: LocalDate,
        requestedDays: Int,
        calculableDays: Int,
        hasEngagement: Boolean,
        hasPlan: Boolean,
    ): List<UnknownBand> {
        if (requestedDays < 1) return emptyList()
        val bands = mutableListOf<UnknownBand>()
        if (!hasPlan && calculableDays == 0) {
            val code = if (!hasEngagement && requestedDays > COMPLEMENTARY_LIMIT_DAYS) {
                UnknownBandCode.NO_ENGAGEMENT_ON_LONG_HORIZON
            } else {
                UnknownBandCode.NOT_A_CALENDAR
            }
            bands += band(today, 0, requestedDays, code, "Aucune occurrence n'est calculée sur cet horizon. Aucune séance n'est inventée pour le remplir.")
            return bands
        }
        if (requestedDays > COMPLEMENTARY_LIMIT_DAYS && calculableDays > 0) {
            bands += band(
                today, 0, calculableDays, UnknownBandCode.COMPLEMENTARY_NOT_CALCULATED,
                "Les séances complémentaires ne sont calculées que sur 1 à 31 jours. Elles ne sont pas prolongées.",
            )
        }
        if (requestedDays > calculableDays) {
            bands += band(
                today, calculableDays, requestedDays, UnknownBandCode.BEYOND_CALCULABLE_HORIZON,
                "Au-delà de $COMMITMENT_LIMIT_DAYS jours, la récurrence n'est pas prolongée. La zone reste inconnue.",
            )
        }
        return bands
    }

    private fun band(today: LocalDate, from: Int, until: Int, code: UnknownBandCode, text: String) = UnknownBand(
        code,
        today.plusDays(from.toLong()).toString(),
        today.plusDays(until.toLong()).toString(),
        text,
    )
}

enum class UnknownBandCode {
    COMPLEMENTARY_NOT_CALCULATED,
    BEYOND_CALCULABLE_HORIZON,
    NO_ENGAGEMENT_ON_LONG_HORIZON,
    NOT_A_CALENDAR,
}

data class RecordedEngagement(
    val id: String,
    val label: String,
    val sport: String,
    val recurrence: String,
    val dayIso: Int?,
    val startMinute: Int,
    val minutes: Int,
    val zoneId: String,
    val status: String,
)

data class CalculableOccurrence(
    val engagementId: String,
    val at: Long,
    val day: String,
    val hour: Int,
    val minute: Int,
    /** Durée écoulée déclarée, en minutes. Ce n'est pas une heure civile de fin. */
    val elapsedMinutes: Int,
    val sport: String,
    val cancelled: Boolean,
    val zoneId: String,
)

data class UnknownBand(
    val code: UnknownBandCode,
    /** Jour civil inclus, fuseau de planification. */
    val fromDay: String,
    /** Jour civil exclu. */
    val untilDay: String,
    val textFr: String,
)

data class HorizonDeadline(
    val goalId: String,
    val name: String,
    val at: Long,
    val day: String,
    val insideCalculable: Boolean,
)

data class UndatedProposal(
    val planId: String,
    val name: String,
    val minutes: Int,
)

data class LongHorizonReading(
    val requestedDays: Int,
    val calculableDays: Int,
    val planningZoneId: String,
    val recordedEngagements: List<RecordedEngagement>,
    val occurrences: List<CalculableOccurrence>,
    val unavailability: List<CalculableOccurrence>,
    val undatedProposals: List<UndatedProposal>,
    val unknown: List<UnknownBand>,
    val deadlines: List<HorizonDeadline>,
) {
    companion object {
        val empty = LongHorizonReading(
            0, 0, "UTC", emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
        )
    }
}

/**
 * Parcours de calendrier. Le simulateur passe par le fuseau déclaré.
 * Les signatures sans fuseau restent le comportement historique : point de réception Codex.
 */
object TrajectoryCalendarPaths {
    val declaredZone: List<String> = listOf(
        "Coach.build(..., zone)",
        "CoachPeriodization.review(goal, now, zone) via Coach.build",
        "GoalDates.days et GoalDates.display via Coach.build",
        "StructuredAvailability.filterByToday(trajectory, availability, now, zone)",
        "SportPlanner.plan : jour civil des réglages, heure civile de chaque engagement (CivilInstant)",
        "ShiftDeadlineHypothesis et TemporaryRestrictionHypothesis : plusDays dans le fuseau de planification",
        "TravelWeekHypothesis : jours civils du fuseau de planification",
        "DeclareZoneHypothesis : le bras est replanifié dans le fuseau déclaré, sans réécrire le fuseau des engagements",
        "TrajectoryLongHorizon : bandes et échéances dans le fuseau de planification, heure des cours dans le fuseau de l'engagement",
    )

    val historicalDefault: List<String> = listOf(
        "StructuredAvailability.filterByToday(trajectory, availability, now) et dayOfWeek(now) : jour UTC. Point de réception Codex.",
        "GoalDates.days, display et parse sans zone : ZoneId.systemDefault. Point de réception Codex.",
        "Coach.build et CoachPeriodization.review sans zone : ZoneId.systemDefault.",
        "RunningPrograms, TrainingPrograms, GoalDrafts et AdaptiveRoadmapEngine appellent GoalDates sans zone.",
    )
}

package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.WeeklyBudgets as DomainWeeklyBudgets
import com.programmesport.experience.planning.*
import java.time.ZoneId
import java.time.LocalDate

/** Copie des champs moteur vers l'Experience admise L-CL-25, sans moteur de calendrier parallèle. */
internal object SportPlanningBinding {
    /** Training input intentionally excludes PLANNED activities. Read canonical heads for their agenda cards. */
    fun canonicalActivities(snapshot: SportJournalSnapshot): List<Activity> = snapshot.entries
        .filter { it.kind == "activity" && !it.deleted }.map { Codec.json.decodeFromString<Activity>(it.payload) }
    const val DST_REFUSAL = "Un horaire calculé ne correspond pas à l’heure déclarée. Aucun cours ni activité n’a été modifié."
    fun experience(e: SportEngagement) = Engagement2027(e.id, e.label, e.sport,
        Engagement2027.Recurrence.valueOf(e.recurrence.name), e.dayIso, e.dayAt, e.startMinute, e.minutes,
        e.zoneId, e.fromAt, e.untilAt, Engagement2027.Status.valueOf(e.status.name), e.exceptions.map {
            EngagementException2027(it.id, it.day, EngagementException2027.Kind.valueOf(it.kind.name), it.movedStartMinute, it.movedDay)
        })
    fun domain(e: Engagement2027) = SportEngagement(e.id, e.label, e.sport,
        SportEngagement.Recurrence.valueOf(e.recurrence.name), e.dayIso, e.dayAt, e.startMinute, e.minutes,
        e.zoneId, e.fromAt, e.untilAt, SportEngagement.Status.valueOf(e.status.name), e.exceptions.map {
            EngagementException(it.id, it.day, EngagementException.Kind.valueOf(it.kind.name), it.movedStartMinute, it.movedDay)
        })
    private fun occurrence(e: SportPlanner.EngagementOccurrence): Occurrence2027 = Occurrence2027(
        e.engagementId, e.label, e.sport, e.startAt, e.minutes, e.cancelled, e.movedTo?.let(::occurrence))
    private fun contradiction(c: SportPlanner.ContradictoryOccurrence) = ContradictoryOccurrence2027(
        c.engagementId, c.label, c.zoneId, c.localDate, c.localStartMinute, c.minutes,
        c.candidates.map { ContradictoryOccurrence2027.Candidate(EngagementException2027.Kind.valueOf(it.kind.name), it.targetDate, it.targetStartMinute) },
        c.reason, originStartAt = c.originStartAt)
    /** Read-only extended horizon; the existing planner owns recurrence, exceptions and DST. */
    fun commitments(pack:Pack,snapshot:SportJournalSnapshot,now:Long,zoneId:String,horizonDays:Int=1096):PlanningInput2027 {
        val active=snapshot.engagements.filter {it.status==SportEngagement.Status.ACTIVE}
        // Refuse the entire long read instead of truncating declared occurrences.
        require(active.size<=32 && active.sumOf {it.exceptions.size}<=1024) {"P5_COMMITMENT_READ_LIMIT"}
        val input=snapshot.input.copy(settings=snapshot.input.settings.copy(timeZoneId=zoneId))
        val plan=SportPlanner.plan(pack,input,snapshot.engagements,now,horizonDays,commitmentsOnly=true)
        return PlanningInput2027(snapshot.engagements.map(::experience),plan.occurrences.map(::occurrence),
            emptyList(),plan.discarded,emptyList(),now,zoneId,horizonDays,
            contradictions = plan.contradictions.map(::contradiction))
    }
    data class CalendarRead(val input: PlanningInput2027, val unresolved: List<SportPlanner.UnresolvedOccurrence>)
    /** Keep the real 'now' and proposals, while reading declared courses for the visible civil week. */
    fun calendarInput(pack: Pack, snapshot: SportJournalSnapshot, base: PlanningInput2027,
        startDate: LocalDate, days: Int): CalendarRead {
        require(days in 1..31)
        val zone = ZoneId.of(base.zoneId)
        // Include the prior day so a course crossing midnight remains available to the view.
        val declared = SportPlanner.plan(pack, snapshot.input.copy(settings = snapshot.input.settings.copy(timeZoneId = base.zoneId)),
            snapshot.engagements, CivilInstant.startOfDay(startDate.minusDays(1), zone), days + 1, commitmentsOnly = true)
        // The prior day only lends courses that cross midnight into the browsed week; earlier ones stay out.
        val weekStart = CivilInstant.startOfDay(startDate, zone)
        val visible = declared.occurrences.filter { o -> o.startAt >= weekStart || o.startAt + o.minutes * 60_000L > weekStart ||
            o.movedTo?.let { it.startAt >= weekStart } == true }
        return CalendarRead(base.copy(occurrences = visible.map(::occurrence),
            contradictions = (base.contradictions + declared.contradictions.map(::contradiction)).distinctBy { listOf(it.engagementId, it.localDate, it.localStartMinute) }),
            declared.unresolved)
    }
    /** Relit le vrai moteur avant une écriture, sans altérer le journal ni choisir un décalage UTC. */
    fun unresolvedChange(pack: Pack, snapshot: SportJournalSnapshot, updated: List<SportEngagement>,
        intent: PlanningIntent, now: Long, zoneId: String): String? {
        val touched = PlanningWrites.touched(intent)
        val input = snapshot.input.copy(settings = snapshot.input.settings.copy(timeZoneId = zoneId))
        val before = SportPlanner.plan(pack, input, snapshot.engagements, now, 14).unresolved
        fun identity(u: SportPlanner.UnresolvedOccurrence) = listOf(u.engagementId, u.subject, u.localDate, u.localStartMinute, u.zoneId)
        val unresolved = SportPlanner.plan(pack, input, updated, now, 14).unresolved.filter { after ->
            after.engagementId in touched && before.none { identity(it) == identity(after) }
        }
        return unresolved.takeIf { it.isNotEmpty() }?.joinToString("\n", postfix = "\nChoisissez une heure non ambiguë ou corrigez la date. Aucune modification enregistrée.") { it.reason }
    }
    /** Faits déjà calculés par le moteur. Un jour non déclaré reste null : aucune disponibilité inventée. */
    fun facts(plan: SportPlanner.Plan) = DomainWeeklyBudgets.facts(plan)
    fun input(pack: Pack, snapshot: SportJournalSnapshot, now: Long, zoneId: String): Pair<PlanningInput2027, SportPlanner.Plan> {
        val input = snapshot.input.copy(settings = snapshot.input.settings.copy(timeZoneId = zoneId))
        // Jour civil = fuseau transmis par l'écran, qui est Settings.timeZoneId. Jamais un jour UTC.
        val budgets = DomainWeeklyBudgets.availability(input.settings)
        val planning = requireNotNull(SportDirector.overview(pack, input, snapshot.tests, now,
            engagements = snapshot.engagements, horizonDays = 14, weeklyAvailability = budgets,
            plannedActivities = snapshot.plannedActivities).planning
            ?: SportPlanner.plan(pack, input, snapshot.engagements, now, 14, budgets,
                plannedActivities = snapshot.plannedActivities))
        // Contrôle des invariants du portage CivilInstant ; les jours de 23 h et 25 h sont légitimes.
        planning.occurrences.forEach { occurrence ->
            val engagement = snapshot.engagements.single { it.id == occurrence.engagementId }
            val local = java.time.Instant.ofEpochMilli(occurrence.startAt).atZone(ZoneId.of(engagement.zoneId))
            require(local.hour * 60 + local.minute == engagement.startMinute) { DST_REFUSAL }
            occurrence.movedTo?.let { moved ->
                val exception = engagement.exceptions.single { java.time.Instant.ofEpochMilli(it.day).atZone(ZoneId.of(engagement.zoneId)).toLocalDate() == local.toLocalDate() }
                val actual = java.time.Instant.ofEpochMilli(moved.startAt).atZone(ZoneId.of(engagement.zoneId))
                require(actual.hour * 60 + actual.minute == (exception.movedStartMinute ?: engagement.startMinute)) { DST_REFUSAL }
            }
        }
        planning.proposals.forEach { proposed ->
            val local = java.time.Instant.ofEpochMilli(proposed.slot.startAt).atZone(ZoneId.of(zoneId))
            val date = java.time.Instant.ofEpochMilli(proposed.slot.dayAt).atZone(ZoneId.of(zoneId)).toLocalDate()
            require(local.toLocalDate() == date && local.hour * 60 + local.minute == proposed.slot.startMinute) { DST_REFUSAL }
        }
        return PlanningInput2027(snapshot.engagements.map(::experience), planning.occurrences.map(::occurrence),
            planning.proposals.map { p ->
                val proposal = requireNotNull(p.proposal.plan)
                ProposedSession2027(FreeSlot2027(p.slot.dayAt, p.slot.startMinute, p.slot.minutes, p.slot.startAt),
                    SessionProposal2027(proposal.plan.name, proposal.estimatedMinutes, p.proposal.request.kind.label,
                        p.proposal.request.kind.sport, proposal.plan.id, goalsServed = proposal.goalsServed.map { it.id }), p.reason, declaredDayBudgetMinutes = p.declaredDayBudgetMinutes, placedForGoalId = p.placedForGoalId)
            }, planning.discarded,
            snapshot.input.activities.filter { ActivityFacts.isCompleted(it) }.map {
                DoneActivity2027(it.id, it.sport, sports[it.sport] ?: it.sport,
                    it.at, it.duration, ActiveDuration.admissibleSeconds(it), it.course?.engagementId, it.course?.occurrenceDay)
            }, now, zoneId, planning.horizonDays,
            weeklyBudget = WeeklyBudget2027(input.settings.weeklyMinutes.orEmpty()),
            examinedGoalIds = planning.examinedGoalIds, goalNames = input.goals.associate { it.id to it.name },
            goals = planning.examinedGoalIds.mapNotNull { id -> input.goals.firstOrNull { it.id == id }?.let { PlanningGoal2027(it.id, it.name, it.programId) } },
            programs = snapshot.entries.filter { it.kind == "goal_program" && !it.deleted }.map { Codec.json.decodeFromString<GoalProgram>(it.payload) }
                .map { PlanningProgram2027(it.id, it.title, PlanningProgram2027.Status.valueOf(it.status.name), it.goalOrder) },
            goalSelection = if (input.settings.coachGoalIds == null) GoalSelection2027.ALL_ACTIVE else GoalSelection2027.CHOSEN,
            refusals = planning.refusals.map { r -> PlanningRefusal2027(r.goalId, PlanningRefusal2027.Code.valueOf(r.code.name), r.terminal,
                PlanningRefusal2027.Facts(slotDay = r.facts.slotDay, slotMinutes = r.facts.slotMinutes, minimumMinutes = r.facts.minimumMinutes, observedGapMinutes = r.facts.observedGapMinutes, pastSlotStarts = r.facts.pastSlotStarts, occupiedSlotStarts = r.facts.occupiedSlotStarts, freeSlots = r.facts.freeSlots, holdingDays = r.facts.holdingDays, holdingGoalIds = r.facts.holdingGoalIds, declaredBudgetMinutes = r.facts.declaredBudgetMinutes, sessionOnDemandBlockers = r.facts.sessionOnDemandBlockers, composedMinutes = r.facts.composedMinutes, laterCandidatesNotExamined = r.facts.laterCandidatesNotExamined, daysWithoutUsableWindow = r.facts.daysWithoutUsableWindow, engagementLabels = r.facts.engagementLabels, localDate = r.facts.localDate, skippedCivilHours = r.facts.skippedCivilHours, provenSubject = r.facts.provenSubject?.let { PlanningRefusal2027.Subject.valueOf(it.name) })) },
            contradictions = planning.contradictions.map { c ->
                ContradictoryOccurrence2027(c.engagementId, c.label, c.zoneId, c.localDate, c.localStartMinute, c.minutes,
                    c.candidates.map { candidate -> ContradictoryOccurrence2027.Candidate(
                        EngagementException2027.Kind.valueOf(candidate.kind.name), candidate.targetDate, candidate.targetStartMinute) }, c.reason, originStartAt = c.originStartAt)
            }) to planning
    }
}

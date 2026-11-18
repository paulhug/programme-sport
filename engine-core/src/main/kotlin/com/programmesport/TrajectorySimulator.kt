package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.LinkedHashMap

/**
 * Moteur du simulateur de trajectoires « Et si… ? ».
 *
 * Il recalcule la planification sur une copie des faits, en appelant
 * [Coach.build], la périodisation déjà embarquée dans cet appel, [WeeklyBudgets]
 * et [SportPlanner]. Il n'écrit ni journal, ni réglage, ni engagement.
 *
 * Les cinq propositions de [Coach.build] restent un horizon conditionnel :
 * elles ne sont pas transformées en séances datées. Le planning daté n'existe
 * que lorsque [SportPlanner] peut le calculer.
 */
object TrajectorySimulator {
    const val DRAFT_STATE = "BROUILLON"
    const val TRAVEL_PREFIX = "simulation-travel-"
    const val RESTRICTION_ID = "simulation-restriction"

    private const val DAY = 86_400_000L
    private val WEEK = WeekFields.ISO

    val limits: List<String> = listOf(
        "Aucune simulation n'écrit le journal, la base, les sauvegardes, les préférences ni les engagements.",
        "Aucune progression physiologique n'est calculée : pas de VO2max, de FTP, de chrono de course ni de gain de forme.",
        "Les séances de Coach.build sont conditionnelles : sans date, elles ne forment pas une semaine civile.",
        "SportPlanner place des séances complémentaires sur 1 à 31 jours. De 32 à 1096 jours, seules les occurrences déclarées sont lues. Au-delà, le planning exposé reste vide : la lecture longue garde le préfixe calculable et une zone inconnue, sans prolonger le programme.",
        "Une douleur est évaluée à l'instant de calcul, comme le font déjà Coach et la séance à la demande, pas jour par jour sur l'horizon.",
        "Le simulateur lit le jour civil du fuseau déclaré (Coach.build zone, GoalDates, filterByToday zoné, SportPlanner). La signature historique de filterByToday sans fuseau reste en jour UTC.",
        "Un jour sans budget hebdomadaire est inconnu, jamais indisponible.",
        "Une indisponibilité de voyage occupe des créneaux sur la copie. Ce n'est pas une activité réalisée.",
        "Adopter une hypothèse n'est pas fait ici : le brouillon est marqué BROUILLON et persisted = false.",
    )

    fun simulate(pack: Pack, request: SimulationRequest): SimulationReport {
        val zone = zoneOf(request.facts.input.settings)
        val baselineFacts = request.facts.detached()
        val baseline = arm(
            pack, baselineFacts, "trajectoire-actuelle", "Trajectoire actuelle",
            request.now, request.horizonDays, zone, drop = 0, disciplines = emptyMap(),
            notes = emptyList(), resume = true,
        )
        val seen = mutableSetOf<String>()
        val arms = request.hypotheses.map { hypothesis ->
            if (!seen.add(hypothesis.id)) {
                refusedArm(hypothesis.id, hypothesis.label, "Identifiant d'hypothèse déjà utilisé : ${hypothesis.id}.")
            } else {
                when (val applied = apply(baselineFacts, hypothesis, request.now, request.horizonDays, zone)) {
                    is Applied.No -> refusedArm(hypothesis.id, hypothesis.label, applied.reason)
                    is Applied.Yes -> arm(
                        pack, applied.facts, hypothesis.id, hypothesis.label,
                        request.now, request.horizonDays, zoneOf(applied.facts.input.settings), applied.drop, applied.disciplines,
                        applied.notes, resume = true,
                    )
                }
            }
        }
        val comparisons = buildList {
            arms.forEach { add(compare(baseline, it, zone)) }
            for (i in arms.indices) for (j in i + 1 until arms.size) add(compare(arms[i], arms[j], zone))
        }
        val drafts = arms.filter { it.accepted }.map { draft(baseline, it) }
        val causes = arms.mapIndexed { index, arm ->
            TrajectoryCauses.attribute(baseline, arm, request.hypotheses.getOrNull(index))
        }
        return SimulationReport(
            now = request.now,
            zoneId = zone.id,
            horizonDays = request.horizonDays,
            baseline = baseline,
            arms = arms,
            comparisons = comparisons,
            drafts = drafts,
            limits = limits,
            causes = causes,
        )
    }

    fun digest(report: SimulationReport) = TrajectorySimulationDigest(
        now = report.now,
        zoneId = report.zoneId,
        horizonDays = report.horizonDays,
        baseline = report.baseline.toDigest(),
        arms = report.arms.map { it.toDigest() },
        comparisons = report.comparisons.map { it.toDigest() },
        drafts = report.drafts.map { DraftDigest(it.hypothesisId, it.state, it.persisted, it.summary) },
        limits = report.limits,
        causes = report.causes.map { cause ->
            CauseDigest(
                cause.beforeId, cause.afterId,
                cause.declared.map { it.name },
                cause.effects.map { "${it.code.name}|${it.subject}|${it.before}|${it.after}|${it.engine}|${it.references.joinToString(",")}" },
                cause.unchanged.map { "${it.code.name}|${it.textFr}" },
            )
        },
    )

    private fun arm(
        pack: Pack,
        facts: UserTrajectoryFacts,
        id: String,
        label: String,
        now: Long,
        horizonDays: Int,
        zone: ZoneId,
        drop: Int,
        disciplines: Map<String, SessionKind>,
        notes: List<String>,
        resume: Boolean,
    ): SimulationArm {
        val built = Coach.build(pack, facts.input, facts.tests, now, facts.withoutEquipment, facts.declaredRides, zone)
        val dropped = built.sessions.takeLast(drop.coerceAtMost(built.sessions.size))
        val trajectory = if (drop == 0) built else built.copy(
            sessions = built.sessions.dropLast(dropped.size),
            notices = built.notices + "Hypothèse : ${dropped.size} proposition(s) conditionnelle(s) de fin de classement écartée(s) de l'horizon affiché. " +
                "Le classement et les candidats restent ceux de Coach.build. Aucune date n'est ajoutée, aucune séance n'est inventée pour compenser.",
        )
        val availability = WeeklyBudgets.availability(facts.input.settings)
        val availabilityReport = availability?.let { StructuredAvailability.filterByToday(trajectory, it, now, zone) }
        val planned = plan(pack, facts, now, horizonDays, availability, disciplines)
        val counts = counts(planned.plan, zone)
        val goalViews = goalViews(facts, trajectory)
        val constraintViews = constraints(pack, facts, trajectory, planned.plan, availabilityReport, now)
        val armNotes = buildList {
            addAll(notes)
            if (drop > 0) add("Minutes conditionnelles affichées : somme des propositions retenues, pas un volume de semaine civile.")
            availabilityReport?.unknowns?.forEach { add(it) }
            availabilityReport?.filtered?.forEach { add(it) }
            if (facts.engagements.isEmpty() && planned.calendar == CalendarReading.ESTIMATED_FROM_WINDOWS) {
                add("Aucun engagement : les créneaux datés sont une estimation à partir des fenêtres et des budgets déclarés, pas un calendrier tenu.")
            }
            if (planned.calendar == CalendarReading.COMMITMENTS_ONLY) {
                add(
                    "Au-delà de 31 jours, l'incertitude augmente : la récurrence déclarée est projetée jusqu'à l'horizon, " +
                        "sans date de fin elle ne prouve pas que le cours aura lieu, et aucune séance complémentaire n'est ajoutée.",
                )
            }
        }.distinct()
        val restriction = facts.input.pain.firstOrNull { it.id == RESTRICTION_ID }
        val after = if (resume && restriction?.until != null && restriction.until!! > now) {
            arm(
                pack, facts, "$id#reprise", "Reprise planifiée à la fin déclarée de la restriction",
                restriction.until!!, horizonDays, zone, drop, disciplines,
                listOf(
                    "Instant de calcul injecté : fin déclarée de la restriction (${restriction.until}). " +
                        "L'historique, les objectifs et les engagements de la copie sont inchangés. " +
                        "Aucune progression physiologique n'est appliquée. La restriction n'est plus active selon la règle until > instant.",
                ),
                resume = false,
            )
        } else null
        return SimulationArm(
            hypothesisId = id,
            label = label,
            accepted = true,
            refusal = null,
            trajectory = trajectory,
            planning = planned.plan,
            calendar = planned.calendar,
            calendarReason = planned.reason,
            weeks = counts.weeks,
            conditionalSessionCount = trajectory.sessions.size,
            conditionalMinutes = trajectory.sessions.sumOf { it.estimatedMinutes },
            horizonCommittedSessions = counts.committedSessions,
            horizonCommittedMinutes = counts.committedMinutes,
            horizonProposedSessions = counts.proposedSessions,
            horizonProposedMinutes = counts.proposedMinutes,
            cancelledTrainingSessions = counts.cancelled,
            unavailabilityBlocks = counts.blocks,
            declaredMinutesSum = availability?.minutesByDay?.values?.sum(),
            declaredMinutesByDay = availability?.minutesByDay?.toMap(),
            goals = goalViews,
            constraints = constraintViews,
            afterRestriction = after,
            notes = armNotes,
            horizonReading = longHorizon(facts, trajectory, planned, zone, now, horizonDays),
        )
    }

    private fun longHorizon(
        facts: UserTrajectoryFacts,
        trajectory: CoachTrajectory,
        planned: Planned,
        zone: ZoneId,
        now: Long,
        horizonDays: Int,
    ): LongHorizonReading {
        val source = if (planned.calculableDaysOverride != null) planned.separateCalculable else planned.plan
        val days = planned.calculableDaysOverride ?: if (source != null) horizonDays else 0
        return TrajectoryLongHorizon.read(facts, trajectory, source, zone, now, horizonDays, days)
    }

    private fun commitmentsPrefix(
        pack: Pack,
        facts: UserTrajectoryFacts,
        now: Long,
        availability: StructuredAvailability.WeeklyAvailability?,
        disciplines: Map<String, SessionKind>,
    ): SportPlanner.Plan? = try {
        SportPlanner.plan(
            pack, facts.input, facts.engagements, now, 1096, availability,
            { goal -> disciplines[goal.id] },
            true,
        )
    } catch (error: RuntimeException) {
        if (error is IllegalArgumentException || error is java.time.DateTimeException) null else throw error
    }

    private data class Planned(
        val plan: SportPlanner.Plan?,
        val calendar: CalendarReading,
        val reason: String,
        /** Préfixe calculable quand [plan] reste vide (horizon au-delà de 1096). */
        val separateCalculable: SportPlanner.Plan? = null,
        val calculableDaysOverride: Int? = null,
    )

    private fun plan(
        pack: Pack,
        facts: UserTrajectoryFacts,
        now: Long,
        horizonDays: Int,
        availability: StructuredAvailability.WeeklyAvailability?,
        disciplines: Map<String, SessionKind>,
    ): Planned {
        if (horizonDays !in 1..1096) {
            val prefix = if (facts.engagements.isNotEmpty()) commitmentsPrefix(pack, facts, now, availability, disciplines) else null
            val reason = if (prefix != null) {
                "Horizon demandé : $horizonDays jours. Le planning exposé reste vide. Les occurrences calculables s'arrêtent à 1096 jours, puis une zone inconnue. Aucune prolongation n'est inventée. La trajectoire conditionnelle de Coach.build reste disponible, sans date."
            } else {
                "Horizon demandé : $horizonDays jours. Au-delà de 1096 jours, aucun calendrier n'est calculé. Aucune prolongation d'engagement n'est inventée. La trajectoire conditionnelle de Coach.build reste disponible."
            }
            return Planned(
                null, CalendarReading.NOT_A_CALENDAR, reason,
                separateCalculable = prefix,
                calculableDaysOverride = if (prefix != null) 1096 else 0,
            )
        }
        val windows = windowMinutes(facts.input.settings.windows)
        val hasEngagement = facts.engagements.isNotEmpty()
        val commitmentsOnly = horizonDays !in 1..31
        if (commitmentsOnly && !hasEngagement) {
            return Planned(
                null, CalendarReading.NOT_A_CALENDAR,
                "Horizon demandé : $horizonDays jours, aucun engagement déclaré. Les séances complémentaires ne sont calculées que sur 1 à 31 jours : aucune séance n'est inventée pour allonger le calendrier.",
            )
        }
        if (!hasEngagement && windows == null) {
            return Planned(
                null, CalendarReading.NOT_A_CALENDAR,
                "Aucun engagement et fenêtres horaires inutilisables : pas de calendrier daté. Les propositions de Coach.build restent conditionnelles.",
            )
        }
        return try {
            val result = SportPlanner.plan(
                pack, facts.input, facts.engagements, now, horizonDays, availability,
                { goal -> disciplines[goal.id] },
                commitmentsOnly,
                plannedActivities=facts.plannedActivities,
            )
            if (commitmentsOnly) Planned(
                result, CalendarReading.COMMITMENTS_ONLY,
                "Horizon de $horizonDays jours. SportPlanner ne place des séances complémentaires que sur 1 à 31 jours. " +
                    "Seules les occurrences des engagements déclarés sont lues. Aucune séance complémentaire n'est inventée.",
            ) else if (hasEngagement) Planned(
                result, CalendarReading.DATED_COMMITMENTS,
                "Planning daté sur $horizonDays jours, engagements lus par SportPlanner.",
            ) else Planned(
                result, CalendarReading.ESTIMATED_FROM_WINDOWS,
                "Aucun engagement. Créneaux estimés depuis les fenêtres déclarées, sur $horizonDays jours. Ce n'est pas un calendrier tenu.",
            )
        } catch (error: RuntimeException) {
            if (error is IllegalArgumentException || error is java.time.DateTimeException) Planned(
                null, CalendarReading.NOT_A_CALENDAR,
                "Planning daté non calculé : ${error.message ?: error.javaClass.simpleName}. Aucune séance de remplacement n'est inventée.",
            ) else throw error
        }
    }

    private data class Counts(
        val weeks: List<SimulatedWeek>,
        val committedSessions: Int,
        val committedMinutes: Int,
        val proposedSessions: Int,
        val proposedMinutes: Int,
        val cancelled: Int,
        val blocks: Int,
    )

    private fun counts(plan: SportPlanner.Plan?, zone: ZoneId): Counts {
        if (plan == null) return Counts(emptyList(), 0, 0, 0, 0, 0, 0)
        data class Bucket(
            var committedSessions: Int = 0,
            var committedMinutes: Int = 0,
            var proposedSessions: Int = 0,
            var proposedMinutes: Int = 0,
            var cancelled: Int = 0,
        )
        val buckets = linkedMapOf<LocalDate, Bucket>()
        fun bucket(date: LocalDate) = buckets.getOrPut(date.with(WEEK.dayOfWeek(), 1)) { Bucket() }
        var blocks = 0
        plan.occurrences.forEach { occurrence ->
            val travel = occurrence.engagementId.startsWith(TRAVEL_PREFIX)
            if (travel) {
                if (!occurrence.cancelled) blocks += 1
                return@forEach
            }
            if (occurrence.cancelled) {
                bucket(localDate(occurrence.startAt, zone)).cancelled += 1
            } else {
                val effective = occurrence.movedTo ?: occurrence
                val row = bucket(localDate(effective.startAt, zone))
                row.committedSessions += 1
                row.committedMinutes += effective.minutes
            }
        }
        plan.proposals.forEach { proposal ->
            val day = localDate(proposal.slot.startAt, zone)
            val row = bucket(day)
            row.proposedSessions += 1
            row.proposedMinutes += proposal.proposal.plan?.estimatedMinutes ?: 0
        }
        val weeks = buckets.entries.sortedBy { it.key }.map { (start, row) ->
            SimulatedWeek(
                start.toString(), row.committedSessions, row.committedMinutes,
                row.proposedSessions, row.proposedMinutes, row.cancelled,
            )
        }
        return Counts(
            weeks,
            weeks.sumOf { it.committedSessions },
            weeks.sumOf { it.committedMinutes },
            weeks.sumOf { it.proposedSessions },
            weeks.sumOf { it.proposedMinutes },
            weeks.sumOf { it.cancelledSessions },
            blocks,
        )
    }

    private fun goalViews(facts: UserTrajectoryFacts, trajectory: CoachTrajectory): List<SimulatedGoal> {
        val goals = Coach.focusedGoals(facts.input)
        return goals.map { goal ->
            val period = trajectory.periodization.firstOrNull { it.goal.id == goal.id }
            val coverage = trajectory.coverage.firstOrNull { it.goal.id == goal.id }
            val blockers = trajectory.notices.filter { notice ->
                notice.startsWith("${goal.name} :") || notice.startsWith("${goal.name} ·") ||
                    notice.contains("Objectif ${goal.name}")
            }
            val outlook = when {
                period?.phase == CoachPhase.REVIEW -> GoalOutlook.DEADLINE_TO_REVIEW
                coverage == null -> GoalOutlook.UNKNOWN
                coverage.status == "Couverture complète disponible" || coverage.status == "Couverture complète partielle" -> GoalOutlook.COVERED
                coverage.status == "Non couvert maintenant" -> GoalOutlook.NOT_COVERED_NOW
                coverage.status == "Prescription incomplète écartée" -> GoalOutlook.INCOMPLETE
                else -> GoalOutlook.UNKNOWN
            }
            SimulatedGoal(
                goal.id, goal.name, outlook, period?.phase?.name, period?.label, period?.daysToDeadline,
                coverage?.status, coverage?.compatiblePlans, blockers,
            )
        }
    }

    private fun constraints(
        pack: Pack,
        facts: UserTrajectoryFacts,
        trajectory: CoachTrajectory,
        planning: SportPlanner.Plan?,
        availability: StructuredAvailability.AvailabilityReport?,
        now: Long,
    ): List<SimulatedConstraint> {
        val found = mutableListOf<SimulatedConstraint>()
        val activePain = facts.input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) {
            found += SimulatedConstraint(
                "RED_FLAG", trajectory.sessions.isEmpty(),
                "Signal d'alerte actif à l'instant de calcul. Le Coach n'émet aucune séance. Ceci n'est pas un diagnostic.",
                "Coach.build",
            )
        }
        activePain.filter { !it.redFlag }.forEach { pain ->
            val blocksRun = "no_run" in pain.rules || "no_impact" in pain.rules
            val runLeft = trajectory.sessions.any { session ->
                session.plan.steps.any { step -> pack.exercises.find { it.id == step.exercise }?.type == "run" }
            }
            found += SimulatedConstraint(
                "RESTRICTION",
                if (blocksRun) !runLeft else null,
                "Restriction déclarée (${pain.zone}, règles ${pain.rules.sorted().joinToString()}). " +
                    (pain.until?.let { "Fin déclarée : $it. " } ?: "Sans fin déclarée. ") +
                    "Aucun diagnostic n'est posé.",
                "Input.pain → Coach.build",
            )
        }
        if (facts.input.goals.any { it.quality == "run" && it.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN) } &&
            facts.input.settings.easyPace == null
        ) {
            found += SimulatedConstraint(
                "MISSING_EASY_PACE", false,
                "Allure facile absente. Le moteur de course ne prescrit pas d'allure à la place de cette donnée.",
                "RunningPrograms.build",
            )
        }
        availability?.let { report ->
            found += SimulatedConstraint(
                "DAY_BUDGET", report.filtered.isEmpty(),
                if (report.filtered.isEmpty()) "Aucune proposition conditionnelle ne dépasse le budget déclaré du jour UTC (${report.todayMinutes ?: "non déclaré"} min)."
                else report.filtered.joinToString(" "),
                "StructuredAvailability.filterByToday",
            )
        }
        planning?.refusals?.forEach { refusal ->
            found += SimulatedConstraint(
                "PLAN_${refusal.code.name}",
                false,
                "Refus de planning${refusal.goalId?.let { " pour $it" } ?: ""} : ${refusal.code.name}.",
                "SportPlanner.plan",
            )
        }
        if (facts.withoutEquipment) {
            val needsGear = trajectory.sessions.any { session ->
                session.plan.steps.any { step ->
                    step.load.kind != LoadKind.BODYWEIGHT || pack.exercises.find { it.id == step.exercise }?.equipment.orEmpty().isNotEmpty()
                }
            }
            found += SimulatedConstraint(
                "WITHOUT_EQUIPMENT", !needsGear,
                "Contexte sans matériel : seules les séances sans équipement requis restent proposées.",
                "Coach.build",
            )
        }
        facts.input.settings.availability.filterValues { it != "active" }.keys.sorted().forEach { sport ->
            found += SimulatedConstraint(
                "DISCIPLINE_PAUSED",
                trajectory.sessions.none { it.plan.sport == sport },
                "Discipline $sport marquée indisponible dans les préférences de la copie.",
                "Settings.availability",
            )
        }
        return found.distinctBy { it.code + it.text }
    }

    private sealed interface Applied {
        data class Yes(
            val facts: UserTrajectoryFacts,
            val drop: Int,
            val disciplines: Map<String, SessionKind>,
            val notes: List<String>,
        ) : Applied
        data class No(val reason: String) : Applied
    }

    private fun apply(
        base: UserTrajectoryFacts,
        hypothesis: TrajectoryHypothesis,
        now: Long,
        horizonDays: Int,
        zone: ZoneId,
    ): Applied {
        val contradiction = contradictions(hypothesis)
        if (contradiction != null) return Applied.No(contradiction)
        return try {
            fold(base.detached(), hypothesis, now, horizonDays, zone, drop = 0, disciplines = linkedMapOf(), notes = mutableListOf())
        } catch (error: IllegalArgumentException) {
            Applied.No(error.message ?: "Hypothèse refusée.")
        }
    }

    private fun fold(
        facts: UserTrajectoryFacts,
        hypothesis: TrajectoryHypothesis,
        now: Long,
        horizonDays: Int,
        zone: ZoneId,
        drop: Int,
        disciplines: MutableMap<String, SessionKind>,
        notes: MutableList<String>,
    ): Applied = when (hypothesis) {
        is UnchangedHypothesis -> Applied.Yes(facts, drop, disciplines, notes)
        is BundleHypothesis -> {
            var current: Applied = Applied.Yes(facts, drop, disciplines, notes)
            for (part in hypothesis.parts) {
                val step = current as? Applied.Yes ?: return current
                current = fold(step.facts, part, now, horizonDays, zone, step.drop, LinkedHashMap(step.disciplines), step.notes.toMutableList())
            }
            current
        }
        is SuspendEngagementHypothesis -> {
            val target = facts.engagements.firstOrNull { it.id == hypothesis.engagementId }
                ?: return Applied.No("Engagement introuvable : ${hypothesis.engagementId}. Aucune suspension inventée.")
            val engagements = facts.engagements.map { engagement ->
                if (engagement.id == target.id) engagement.copy(status = SportEngagement.Status.SUSPENDED) else engagement
            }
            notes += "Engagement « ${target.label} » suspendu sur la copie seulement. Le journal et l'engagement d'origine ne sont pas modifiés."
            Applied.Yes(facts.copy(engagements = engagements), drop, disciplines, notes)
        }
        is ShiftDeadlineHypothesis -> {
            if (hypothesis.deltaDays == 0L) return Applied.No("Déplacement d'échéance nul pour ${hypothesis.goalId}.")
            if (hypothesis.deltaDays !in -3_660..3_660) return Applied.No("Déplacement d'échéance hors de ±10 ans : refusé, aucune date inventée.")
            val goal = facts.input.goals.firstOrNull { it.id == hypothesis.goalId }
                ?: return Applied.No("Objectif introuvable : ${hypothesis.goalId}.")
            val deadline = goal.deadline ?: return Applied.No("Objectif ${goal.name} sans échéance : aucun déplacement inventé.")
            val shifted = try {
                Instant.ofEpochMilli(deadline).atZone(zone).plusDays(hypothesis.deltaDays).toInstant().toEpochMilli()
            } catch (overflow: RuntimeException) {
                return Applied.No("Déplacement d'échéance non représentable.")
            }
            notes += "Échéance déclarée de ${goal.name} déplacée de ${hypothesis.deltaDays} jours sur la copie. Ce n'est pas un résultat."
            Applied.Yes(facts.withGoals { goals -> goals.map { if (it.id == goal.id) it.copy(deadline = shifted) else it } }, drop, disciplines, notes)
        }
        is SetDeadlineHypothesis -> {
            val goal = facts.input.goals.firstOrNull { it.id == hypothesis.goalId }
                ?: return Applied.No("Objectif introuvable : ${hypothesis.goalId}.")
            notes += "Échéance déclarée de ${goal.name} remplacée sur la copie. Une échéance passée ne déduit aucun résultat."
            Applied.Yes(facts.withGoals { goals -> goals.map { if (it.id == goal.id) it.copy(deadline = hypothesis.deadline) else it } }, drop, disciplines, notes)
        }
        is TemporaryRestrictionHypothesis -> {
            if (hypothesis.zone.isBlank() || hypothesis.side.isBlank()) return Applied.No("Zone ou côté de restriction absent.")
            if (hypothesis.rules.isEmpty()) return Applied.No("Restriction sans règle : aucune limitation n'est supposée.")
            if (hypothesis.durationDays !in 1..366) return Applied.No("Durée de restriction hors de 1 à 366 jours.")
            if (facts.input.pain.any { it.id == RESTRICTION_ID }) return Applied.No("Une restriction de simulation est déjà présente dans les faits.")
            if (hypothesis.intensity != null && hypothesis.intensity !in 0..10) return Applied.No("Intensité déclarée hors de 0 à 10.")
            val until = try {
                Instant.ofEpochMilli(now).atZone(zone).plusDays(hypothesis.durationDays.toLong()).toInstant().toEpochMilli()
            } catch (overflow: RuntimeException) {
                return Applied.No("Fin de restriction non représentable.")
            }
            val pain = Pain(
                id = RESTRICTION_ID,
                zone = hypothesis.zone,
                side = hypothesis.side,
                intensity = hypothesis.intensity,
                at = now,
                context = "hypothèse",
                rules = hypothesis.rules,
                note = "Hypothèse de simulation. Aucun diagnostic.",
                redFlag = hypothesis.redFlag,
                until = until,
            )
            notes += if (hypothesis.redFlag) "Signal d'alerte hypothétique : le Coach interrompt toute proposition d'effort. Aucun diagnostic n'est posé."
            else "Restriction hypothétique jusqu'à $until, règles ${hypothesis.rules.sorted().joinToString()}."
            Applied.Yes(facts.copy(input = facts.input.copy(pain = facts.input.pain + pain)), drop, disciplines, notes)
        }
        is ReplaceWeeklyMinutesHypothesis -> {
            val change = WeeklyBudgets.replace(facts.input.settings, hypothesis.minutesByDay)
            if (!change.receipt.accepted) return Applied.No(change.receipt.reason ?: "Budget hebdomadaire refusé.")
            val sum = change.receipt.after?.values?.sum()
            notes += if (sum == null) "Budgets hebdomadaires effacés sur la copie. Les jours redeviennent inconnus, pas libres."
            else "Budgets hebdomadaires déclarés sur la copie : $sum min au total des jours renseignés. Un jour absent reste inconnu."
            Applied.Yes(facts.copy(input = facts.input.copy(settings = change.settings)), drop, disciplines, notes)
        }
        is SessionBudgetHypothesis -> {
            if (hypothesis.coachMaxMinutes !in 5..360) return Applied.No("Budget de séance hors de 5 à 360 minutes : refusé.")
            notes += "Budget indicatif de séance sur la copie : ${hypothesis.coachMaxMinutes} min. Les séances trop longues sont écartées, aucun bloc n'est coupé pour les faire entrer."
            Applied.Yes(
                facts.copy(input = facts.input.copy(settings = facts.input.settings.copy(coachMaxMinutes = hypothesis.coachMaxMinutes))),
                drop, disciplines, notes,
            )
        }
        is PreferredQualityHypothesis -> {
            if (hypothesis.qualityId.isBlank()) return Applied.No("Qualité préférée vide.")
            if (now !in 0..253_402_300_799_999L) return Applied.No("Instant de préférence hors de la plage admise.")
            notes += "Qualité préférée sur la copie : ${hypothesis.qualityId}. Elle suit les règles de CoachPreferences (24 h, ou jusqu'à une activité plus récente)."
            val settings = facts.input.settings.copy(
                coachPreferredPlan = null,
                coachPreferredQuality = hypothesis.qualityId,
                coachPreferenceAt = now,
            )
            Applied.Yes(facts.copy(input = facts.input.copy(settings = settings)), drop, disciplines, notes)
        }
        is FocusGoalsHypothesis -> {
            val known = facts.input.goals.map { it.id }.toSet()
            val missing = hypothesis.goalIds.filter { it !in known }.sorted()
            if (missing.isNotEmpty()) return Applied.No("Objectifs introuvables : ${missing.joinToString()}. Aucun objectif n'est créé.")
            notes += if (hypothesis.goalIds.isEmpty()) "Aucun objectif suivi sur la copie. Les objectifs restent dans la liste, ils ne sont pas effacés."
            else "Objectifs suivis sur la copie : ${hypothesis.goalIds.sorted().joinToString()}."
            Applied.Yes(
                facts.copy(input = facts.input.copy(settings = facts.input.settings.copy(coachGoalIds = hypothesis.goalIds))),
                drop, disciplines, notes,
            )
        }
        is DeclaredPriorityHypothesis -> {
            if (!hypothesis.priority.isFinite() || hypothesis.priority !in 0.5..1.5) {
                return Applied.No("Priorité hors de l'échelle déclarée 0,5 à 1,5.")
            }
            val goal = facts.input.goals.firstOrNull { it.id == hypothesis.goalId }
                ?: return Applied.No("Objectif introuvable : ${hypothesis.goalId}.")
            notes += "Priorité déclarée de ${goal.name} sur la copie : ${hypothesis.priority}. Aucun résultat n'en est déduit."
            Applied.Yes(facts.withGoals { goals -> goals.map { if (it.id == goal.id) it.copy(priority = hypothesis.priority) else it } }, drop, disciplines, notes)
        }
        is ComplementaryDisciplineHypothesis -> {
            if (facts.input.goals.none { it.id == hypothesis.goalId }) return Applied.No("Objectif introuvable : ${hypothesis.goalId}.")
            disciplines[hypothesis.goalId] = hypothesis.kind
            notes += "Séance complémentaire datée de ${hypothesis.goalId} demandée en ${hypothesis.kind.label} à SportPlanner. " +
                "La trajectoire conditionnelle de Coach.build n'est pas réécrite. Si le moteur refuse, aucune séance de cette discipline n'est inventée."
            Applied.Yes(facts, drop, disciplines, notes)
        }
        is AddRecurringEngagementHypothesis -> addEngagement(facts, hypothesis, drop, disciplines, notes)
        is PauseDisciplineHypothesis -> {
            if (hypothesis.sportId.isBlank()) return Applied.No("Discipline à mettre en pause absente.")
            notes += "Discipline ${hypothesis.sportId} marquée indisponible sur la copie."
            val settings = facts.input.settings.copy(availability = facts.input.settings.availability + (hypothesis.sportId to "paused"))
            Applied.Yes(facts.copy(input = facts.input.copy(settings = settings)), drop, disciplines, notes)
        }
        is TravelWeekHypothesis -> travel(facts, hypothesis, horizonDays, zone, drop, disciplines, notes)
        is FewerConditionalProposalsHypothesis -> {
            if (hypothesis.drop < 1) return Applied.No("Le retrait de propositions conditionnelles doit être d'au moins une.")
            notes += "Les ${hypothesis.drop} dernières propositions conditionnelles du classement Coach sont écartées de l'affichage. Elles ne sont pas datées, ni reportées."
            Applied.Yes(facts, hypothesis.drop, disciplines, notes)
        }
        is WithoutEquipmentHypothesis -> {
            notes += "Contexte sans matériel sur la copie."
            Applied.Yes(facts.copy(withoutEquipment = true), drop, disciplines, notes)
        }
        is DeclareZoneHypothesis -> {
            if (runCatching { ZoneId.of(hypothesis.timeZoneId) }.isFailure) {
                return Applied.No("Fuseau déclaré illisible : ${hypothesis.timeZoneId}. Aucun calendrier n'est déplacé.")
            }
            notes += "Fuseau déclaré des réglages : ${facts.input.settings.timeZoneId ?: "non déclaré (fuseau de l'appareil)"} → ${hypothesis.timeZoneId}, sur la copie. " +
                "Le fuseau de chaque engagement n'est pas réécrit."
            val settings = facts.input.settings.copy(timeZoneId = hypothesis.timeZoneId)
            Applied.Yes(facts.copy(input = facts.input.copy(settings = settings)), drop, disciplines, notes)
        }
    }

    private fun travel(
        facts: UserTrajectoryFacts,
        hypothesis: TravelWeekHypothesis,
        horizonDays: Int,
        zone: ZoneId,
        drop: Int,
        disciplines: Map<String, SessionKind>,
        notes: MutableList<String>,
    ): Applied {
        if (hypothesis.days !in 1..31) return Applied.No("Semaine de voyage hors de 1 à 31 jours.")
        val start = localDate(hypothesis.startAt, zone)
        val dates = (0 until hypothesis.days).map { start.plusDays(it.toLong()) }
        val engagements = facts.engagements.map { engagement ->
            val eZone = runCatching { ZoneId.of(engagement.zoneId) }.getOrNull() ?: return@map engagement
            val extra = dates.mapNotNull { date ->
                val matches = when (engagement.recurrence) {
                    SportEngagement.Recurrence.RECURRENT -> engagement.dayIso == date.dayOfWeek.value
                    SportEngagement.Recurrence.ONE_OFF -> engagement.dayAt?.let { localDate(it, eZone) == date } == true
                }
                if (!matches || engagement.status != SportEngagement.Status.ACTIVE) null
                else {
                    val day = CivilInstant.startOfDay(date, eZone)
                    if (engagement.exceptions.any { it.day == day && it.kind == EngagementException.Kind.CANCELLED }) null
                    else EngagementException("simulation-cancel-${engagement.id}-$date", day, EngagementException.Kind.CANCELLED)
                }
            }
            if (extra.isEmpty()) engagement else engagement.copy(exceptions = (engagement.exceptions + extra).sortedBy { it.day })
        }.toMutableList()
        val window = windowMinutes(facts.input.settings.windows)
        if (window == null) {
            notes += "Voyage du $start sur ${hypothesis.days} jours : cours annulés sur la copie lorsqu'ils tombent dans l'intervalle. " +
                "Fenêtres horaires inutilisables : aucune indisponibilité horaire n'est posée, les créneaux libres ne sont pas garantis vides."
        } else {
            dates.forEach { date ->
                engagements += SportEngagement(
                    id = "$TRAVEL_PREFIX$date",
                    label = "Indisponibilité — voyage (hypothèse)",
                    sport = "unavailable",
                    recurrence = SportEngagement.Recurrence.ONE_OFF,
                    dayAt = CivilInstant.startOfDay(date, zone),
                    startMinute = window.first,
                    minutes = window.second - window.first,
                    zoneId = zone.id,
                )
            }
            notes += "Voyage du $start sur ${hypothesis.days} jours : cours de l'intervalle annulés sur la copie, fenêtres occupées par une indisponibilité. " +
                "Ce n'est pas une activité. Horizon de lecture : $horizonDays jours."
        }
        return Applied.Yes(facts.copy(engagements = engagements), drop, disciplines, notes)
    }

    private fun contradictions(hypothesis: TrajectoryHypothesis): String? {
        val parts = when (hypothesis) {
            is BundleHypothesis -> hypothesis.parts
            else -> return null
        }
        if (parts.isEmpty()) return "Regroupement d'hypothèses vide."
        if (parts.any { it is BundleHypothesis }) return "Un regroupement ne contient pas un autre regroupement."
        if (parts.any { it is UnchangedHypothesis } && parts.size > 1) return "L'hypothèse vide ne se combine pas avec une modification."
        val shifts = parts.filterIsInstance<ShiftDeadlineHypothesis>()
        val sets = parts.filterIsInstance<SetDeadlineHypothesis>()
        val both = shifts.map { it.goalId }.toSet().intersect(sets.map { it.goalId }.toSet())
        if (both.isNotEmpty()) return "Échéance à la fois déplacée et fixée pour ${both.sorted().joinToString()}."
        if (shifts.groupBy { it.goalId }.any { it.value.size > 1 }) return "Plusieurs déplacements d'échéance pour le même objectif."
        if (sets.groupBy { it.goalId }.any { it.value.size > 1 }) return "Plusieurs échéances fixes pour le même objectif."
        if (parts.filterIsInstance<ReplaceWeeklyMinutesHypothesis>().size > 1) return "Plusieurs budgets hebdomadaires dans la même hypothèse."
        if (parts.filterIsInstance<SessionBudgetHypothesis>().size > 1) return "Plusieurs budgets de séance dans la même hypothèse."
        if (parts.filterIsInstance<PreferredQualityHypothesis>().size > 1) return "Plusieurs qualités préférées dans la même hypothèse."
        val paused = parts.filterIsInstance<PauseDisciplineHypothesis>().map { it.sportId }.toSet()
        val preferred = parts.filterIsInstance<PreferredQualityHypothesis>().map { it.qualityId }.toSet()
        val clash = paused.intersect(preferred)
        if (clash.isNotEmpty()) return "Discipline à la fois en pause et préférée : ${clash.sorted().joinToString()}."
        if (parts.filterIsInstance<TravelWeekHypothesis>().size > 1) return "Plusieurs périodes de voyage dans la même hypothèse."
        if (parts.filterIsInstance<TemporaryRestrictionHypothesis>().size > 1) return "Plusieurs restrictions dans la même hypothèse. Compare-les comme des hypothèses séparées."
        if (parts.filterIsInstance<FewerConditionalProposalsHypothesis>().size > 1) return "Plusieurs retraits de propositions conditionnelles."
        if (parts.filterIsInstance<WithoutEquipmentHypothesis>().size > 1) return "Le contexte sans matériel est répété."
        if (parts.filterIsInstance<ComplementaryDisciplineHypothesis>().groupBy { it.goalId }.any { it.value.size > 1 }) {
            return "Plusieurs disciplines complémentaires pour le même objectif."
        }
        if (parts.filterIsInstance<SuspendEngagementHypothesis>().groupBy { it.engagementId }.any { it.value.size > 1 }) {
            return "Le même engagement est suspendu deux fois."
        }
        if (parts.filterIsInstance<DeclaredPriorityHypothesis>().groupBy { it.goalId }.any { it.value.size > 1 }) {
            return "Plusieurs priorités pour le même objectif."
        }
        if (parts.filterIsInstance<FocusGoalsHypothesis>().size > 1) return "Plusieurs sélections d'objectifs dans la même hypothèse."
        val added = parts.filterIsInstance<AddRecurringEngagementHypothesis>()
        if (added.groupBy { it.engagement.id }.any { it.value.size > 1 }) return "Le même engagement est ajouté deux fois."
        if (parts.filterIsInstance<DeclareZoneHypothesis>().size > 1) return "Plusieurs fuseaux déclarés dans la même hypothèse."
        return null
    }

    private fun addEngagement(
        facts: UserTrajectoryFacts,
        hypothesis: AddRecurringEngagementHypothesis,
        drop: Int,
        disciplines: MutableMap<String, SessionKind>,
        notes: MutableList<String>,
    ): Applied {
        val engagement = hypothesis.engagement
        if (engagement.recurrence != SportEngagement.Recurrence.RECURRENT || engagement.dayIso !in 1..7) {
            return Applied.No("L'ajout doit être un engagement récurrent, avec un jour ISO de 1 à 7.")
        }
        if (engagement.id.isBlank() || engagement.label.isBlank() || engagement.sport.isBlank()) {
            return Applied.No("Identifiant, libellé ou discipline de l'engagement ajouté manquant.")
        }
        if (engagement.id.startsWith(TRAVEL_PREFIX) || engagement.id.startsWith("simulation-")) {
            return Applied.No("L'identifiant d'un engagement ajouté ne peut pas être un identifiant réservé à la simulation.")
        }
        if (runCatching { ZoneId.of(engagement.zoneId) }.isFailure) return Applied.No("Fuseau de l'engagement ajouté illisible.")
        if (facts.engagements.any { it.id == engagement.id }) return Applied.No("Engagement déjà présent : ${engagement.id}. Aucun doublon n'est créé.")
        notes += "Engagement « ${engagement.label} » ajouté sur la copie seulement (${engagement.minutes} min). " +
            "Aucune amélioration physiologique n'est présumée. Le journal n'est pas modifié."
        return Applied.Yes(facts.copy(engagements = facts.engagements + engagement), drop, disciplines, notes)
    }

    private fun compare(before: SimulationArm, after: SimulationArm, zone: ZoneId): TrajectoryComparison {
        if (!before.accepted || !after.accepted) {
            return emptyComparison(before, after, after.refusal ?: before.refusal ?: "Comparaison impossible : hypothèse refusée.")
        }
        val deltas = planDeltas(before, after, zone)
        val goals = goalDeltas(before, after)
        val constraints = constraintDeltas(before, after)
        val weeks = weekDeltas(before, after)
        val arbitrations = arbitrationDeltas(before, after)
        return TrajectoryComparison(
            beforeId = before.hypothesisId,
            afterId = after.hypothesisId,
            refused = null,
            deltas = deltas,
            goals = goals,
            constraints = constraints,
            weeks = weeks,
            arbitrations = arbitrations,
            conditionalSessionsBefore = before.conditionalSessionCount,
            conditionalSessionsAfter = after.conditionalSessionCount,
            conditionalMinutesBefore = before.conditionalMinutes,
            conditionalMinutesAfter = after.conditionalMinutes,
            committedSessionsBefore = before.horizonCommittedSessions,
            committedSessionsAfter = after.horizonCommittedSessions,
            committedMinutesBefore = before.horizonCommittedMinutes,
            committedMinutesAfter = after.horizonCommittedMinutes,
            proposedSessionsBefore = before.horizonProposedSessions,
            proposedSessionsAfter = after.horizonProposedSessions,
            proposedMinutesBefore = before.horizonProposedMinutes,
            proposedMinutesAfter = after.horizonProposedMinutes,
            declaredMinutesBefore = before.declaredMinutesSum,
            declaredMinutesAfter = after.declaredMinutesSum,
        )
    }

    private fun planDeltas(before: SimulationArm, after: SimulationArm, zone: ZoneId): List<PlanDelta> {
        val deltas = mutableListOf<PlanDelta>()
        val leftSessions = before.trajectory?.sessions.orEmpty()
        val rightSessions = after.trajectory?.sessions.orEmpty()
        val leftById = leftSessions.withIndex().associate { it.value.plan.id to it }
        val rightById = rightSessions.withIndex().associate { it.value.plan.id to it }
        (leftById.keys + rightById.keys).sorted().forEach { id ->
            val left = leftById[id]
            val right = rightById[id]
            when {
                left != null && right == null -> deltas += PlanDelta(
                    PlanSubject.CONDITIONAL_SESSION, PlanDeltaKind.REMOVED, id,
                    "${left.value.estimatedMinutes} min · ${left.value.stability}", null, "Coach.build",
                    "Proposition conditionnelle retirée : ${left.value.plan.name} (${left.value.estimatedMinutes} min). Aucune date n'était attachée.",
                )
                left == null && right != null -> deltas += PlanDelta(
                    PlanSubject.CONDITIONAL_SESSION, PlanDeltaKind.ADDED, id,
                    null, "${right.value.estimatedMinutes} min · ${right.value.stability}", "Coach.build",
                    "Proposition conditionnelle ajoutée : ${right.value.plan.name} (${right.value.estimatedMinutes} min). Elle n'est pas datée.",
                )
                left != null && right != null && left.index != right.index -> deltas += PlanDelta(
                    PlanSubject.CONDITIONAL_SESSION, PlanDeltaKind.REORDERED, id,
                    "rang ${left.index + 1}", "rang ${right.index + 1}", "Coach.build",
                    "Proposition conditionnelle ${left.value.plan.name} : rang ${left.index + 1} → ${right.index + 1}.",
                )
            }
            if (left != null && right != null && left.value.estimatedMinutes != right.value.estimatedMinutes) {
                deltas += PlanDelta(
                    PlanSubject.CONDITIONAL_SESSION, PlanDeltaKind.MINUTES, id,
                    left.value.estimatedMinutes.toString(), right.value.estimatedMinutes.toString(), "Coach.build",
                    "Minutes estimées de ${left.value.plan.name} : ${left.value.estimatedMinutes} → ${right.value.estimatedMinutes}. Estimation de planification, pas une charge réalisée.",
                )
            }
        }
        fun occurrences(arm: SimulationArm) = arm.planning?.occurrences.orEmpty().filter { !it.engagementId.startsWith(TRAVEL_PREFIX) }
        fun key(occurrence: SportPlanner.EngagementOccurrence) = occurrence.engagementId + "@" + occurrence.startAt
        val leftOcc = occurrences(before).associateBy { key(it) }
        val rightOcc = occurrences(after).associateBy { key(it) }
        (leftOcc.keys + rightOcc.keys).sorted().forEach { id ->
            val left = leftOcc[id]
            val right = rightOcc[id]
            when {
                left != null && right == null -> deltas += PlanDelta(
                    PlanSubject.COMMITTED_OCCURRENCE, PlanDeltaKind.REMOVED, id,
                    left.label, null, "SportPlanner.plan",
                    "Occurrence engagée retirée : ${left.label} ($id).",
                )
                left == null && right != null && !right.cancelled -> deltas += PlanDelta(
                    PlanSubject.COMMITTED_OCCURRENCE, PlanDeltaKind.ADDED, id,
                    null, right.label, "SportPlanner.plan",
                    "Occurrence engagée ajoutée : ${right.label} ($id).",
                )
                left != null && right != null && !left.cancelled && right.cancelled -> deltas += PlanDelta(
                    PlanSubject.COMMITTED_OCCURRENCE, PlanDeltaKind.CANCELLED, id,
                    left.label, "annulée", "SportPlanner.plan",
                    "Occurrence engagée annulée sur la copie : ${left.label} ($id).",
                )
                left != null && right != null && !left.cancelled && !right.cancelled -> {
                    val leftAt = (left.movedTo ?: left).startAt
                    val rightAt = (right.movedTo ?: right).startAt
                    if (leftAt != rightAt) deltas += PlanDelta(
                        PlanSubject.COMMITTED_OCCURRENCE, PlanDeltaKind.MOVED, id,
                        leftAt.toString(), rightAt.toString(), "SportPlanner.plan",
                        "Occurrence engagée déplacée : ${left.label} ($id).",
                    )
                }
            }
        }
        fun proposals(arm: SimulationArm) = arm.planning?.proposals.orEmpty().associateBy { proposal ->
            val day = localDate(proposal.slot.startAt, zone)
            "${proposal.placedForGoalId ?: "?"}@$day@${proposal.slot.startMinute}"
        }
        val leftProp = proposals(before)
        val rightProp = proposals(after)
        (leftProp.keys + rightProp.keys).sorted().forEach { id ->
            val left = leftProp[id]
            val right = rightProp[id]
            when {
                left != null && right == null -> deltas += PlanDelta(
                    PlanSubject.COMPLEMENTARY_PROPOSAL, PlanDeltaKind.REMOVED, id,
                    left.proposal.request.kind.label, null, "SportPlanner.plan",
                    "Séance complémentaire retirée ($id, ${left.proposal.request.kind.label}).",
                )
                left == null && right != null -> deltas += PlanDelta(
                    PlanSubject.COMPLEMENTARY_PROPOSAL, PlanDeltaKind.ADDED, id,
                    null, right.proposal.request.kind.label, "SportPlanner.plan",
                    "Séance complémentaire ajoutée ($id, ${right.proposal.request.kind.label}). ${right.reason}",
                )
                left != null && right != null && left.proposal.request.kind != right.proposal.request.kind -> deltas += PlanDelta(
                    PlanSubject.COMPLEMENTARY_PROPOSAL, PlanDeltaKind.DISCIPLINE, id,
                    left.proposal.request.kind.label, right.proposal.request.kind.label, "SportPlanner.plan",
                    "Discipline de la séance complémentaire ($id) : ${left.proposal.request.kind.label} → ${right.proposal.request.kind.label}.",
                )
            }
            val leftMinutes = left?.proposal?.plan?.estimatedMinutes
            val rightMinutes = right?.proposal?.plan?.estimatedMinutes
            if (left != null && right != null && leftMinutes != null && rightMinutes != null && leftMinutes != rightMinutes) {
                deltas += PlanDelta(
                    PlanSubject.COMPLEMENTARY_PROPOSAL, PlanDeltaKind.MINUTES, id,
                    leftMinutes.toString(), rightMinutes.toString(), "SportPlanner.plan",
                    "Minutes de la séance complémentaire ($id) : $leftMinutes → $rightMinutes.",
                )
            }
        }
        val leftBlocks = before.planning?.occurrences.orEmpty().count { it.engagementId.startsWith(TRAVEL_PREFIX) && !it.cancelled }
        val rightBlocks = after.planning?.occurrences.orEmpty().count { it.engagementId.startsWith(TRAVEL_PREFIX) && !it.cancelled }
        if (leftBlocks != rightBlocks) deltas += PlanDelta(
            PlanSubject.UNAVAILABILITY, PlanDeltaKind.ADDED, TRAVEL_PREFIX,
            leftBlocks.toString(), rightBlocks.toString(), "hypothèse de voyage",
            "Indisponibilités de voyage sur l'horizon : $leftBlocks → $rightBlocks. Ce ne sont pas des séances d'entraînement.",
        )
        return deltas
    }

    private fun goalDeltas(before: SimulationArm, after: SimulationArm): List<GoalDelta> {
        val ids = (before.goals.map { it.goalId } + after.goals.map { it.goalId }).distinct().sorted()
        return ids.mapNotNull { id ->
            val left = before.goals.firstOrNull { it.goalId == id }
            val right = after.goals.firstOrNull { it.goalId == id }
            if (left == null && right == null) return@mapNotNull null
            if (left?.outlook == right?.outlook && left?.phase == right?.phase && left?.daysToDeadline == right?.daysToDeadline &&
                left?.coverage == right?.coverage
            ) return@mapNotNull null
            GoalDelta(
                id, right?.name ?: left?.name ?: id,
                left?.outlook ?: GoalOutlook.UNKNOWN, right?.outlook ?: GoalOutlook.UNKNOWN,
                left?.phase, right?.phase, left?.daysToDeadline, right?.daysToDeadline,
                left?.coverage, right?.coverage, "Coach.build / CoachPeriodization",
            )
        }
    }

    private fun constraintDeltas(before: SimulationArm, after: SimulationArm): List<ConstraintDelta> {
        val codes = (before.constraints.map { it.code } + after.constraints.map { it.code }).distinct().sorted()
        return codes.mapNotNull { code ->
            val left = before.constraints.filter { it.code == code }
            val right = after.constraints.filter { it.code == code }
            val leftText = left.joinToString(" | ") { it.text }.ifBlank { null }
            val rightText = right.joinToString(" | ") { it.text }.ifBlank { null }
            val leftRespected = left.map { it.respected }.distinct().singleOrNull()
            val rightRespected = right.map { it.respected }.distinct().singleOrNull()
            if (leftText == rightText && leftRespected == rightRespected && left.size == right.size) return@mapNotNull null
            ConstraintDelta(code, leftRespected, rightRespected, leftText, rightText, "moteurs appelés")
        }
    }

    private fun weekDeltas(before: SimulationArm, after: SimulationArm): List<WeekDelta> {
        val starts = (before.weeks.map { it.weekStart } + after.weeks.map { it.weekStart }).distinct().sorted()
        return starts.mapNotNull { start ->
            val left = before.weeks.firstOrNull { it.weekStart == start }
            val right = after.weeks.firstOrNull { it.weekStart == start }
            if (left == right) return@mapNotNull null
            WeekDelta(
                start,
                left?.committedSessions ?: 0, right?.committedSessions ?: 0,
                left?.committedMinutes ?: 0, right?.committedMinutes ?: 0,
                left?.proposedSessions ?: 0, right?.proposedSessions ?: 0,
                left?.proposedMinutes ?: 0, right?.proposedMinutes ?: 0,
            )
        }
    }

    private fun arbitrationDeltas(before: SimulationArm, after: SimulationArm): List<ArbitrationDelta> {
        fun key(item: GoalArbitration) = item.first.id to item.second.id
        val left = before.trajectory?.arbitrations.orEmpty().associateBy(::key)
        val right = after.trajectory?.arbitrations.orEmpty().associateBy(::key)
        return (left.keys + right.keys).distinct().sortedWith(compareBy({ it.first }, { it.second })).mapNotNull { id ->
            val a = left[id]
            val b = right[id]
            if (a?.kind == b?.kind && a?.leadingGoalId == b?.leadingGoalId && a?.explanation == b?.explanation) return@mapNotNull null
            ArbitrationDelta(
                id.first, id.second, a?.kind?.name, b?.kind?.name, a?.leadingGoalId, b?.leadingGoalId,
                a?.explanation, b?.explanation, "CoachPeriodization.arbitrate via Coach.build",
            )
        }
    }

    private fun emptyComparison(before: SimulationArm, after: SimulationArm, reason: String) = TrajectoryComparison(
        before.hypothesisId, after.hypothesisId, reason, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
        before.conditionalSessionCount, 0, before.conditionalMinutes, 0,
        before.horizonCommittedSessions, 0, before.horizonCommittedMinutes, 0,
        before.horizonProposedSessions, 0, before.horizonProposedMinutes, 0,
        before.declaredMinutesSum, null,
    )

    private fun draft(before: SimulationArm, after: SimulationArm) = TrajectoryActionDraft(
        hypothesisId = after.hypothesisId,
        state = DRAFT_STATE,
        persisted = false,
        summary = "Brouillon non appliqué — ${after.label}. " +
            "Séances conditionnelles : ${before.conditionalSessionCount} → ${after.conditionalSessionCount} " +
            "(${before.conditionalMinutes} → ${after.conditionalMinutes} min estimées, sans date). " +
            "Séances engagées sur l'horizon : ${before.horizonCommittedSessions} → ${after.horizonCommittedSessions} " +
            "(${before.horizonCommittedMinutes} → ${after.horizonCommittedMinutes} min). " +
            "Séances complémentaires : ${before.horizonProposedSessions} → ${after.horizonProposedSessions} " +
            "(${before.horizonProposedMinutes} → ${after.horizonProposedMinutes} min). " +
            "Rien n'est écrit.",
    )

    private fun refusedArm(id: String, label: String, reason: String) = SimulationArm(
        hypothesisId = id, label = label, accepted = false, refusal = reason,
        trajectory = null, planning = null, calendar = CalendarReading.NOT_A_CALENDAR,
        calendarReason = reason, weeks = emptyList(), conditionalSessionCount = 0, conditionalMinutes = 0,
        horizonCommittedSessions = 0, horizonCommittedMinutes = 0, horizonProposedSessions = 0,
        horizonProposedMinutes = 0, cancelledTrainingSessions = 0, unavailabilityBlocks = 0,
        declaredMinutesSum = null, goals = emptyList(), constraints = emptyList(),
        afterRestriction = null, notes = listOf("Hypothèse refusée : $reason"),
    )

    private fun zoneOf(settings: Settings): ZoneId = ZoneId.of(settings.planningZoneId())

    // Même règle que SportPlanner.zoneIfAny : absent = appareil, illisible = UTC.
    private fun Settings.planningZoneId(): String =
        timeZoneId?.let { tz -> runCatching { ZoneId.of(tz); tz }.getOrNull() ?: "UTC" } ?: ZoneId.systemDefault().id

    private fun localDate(epoch: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(epoch).atZone(zone).toLocalDate()

    private fun windowMinutes(windows: List<String>): Pair<Int, Int>? {
        if (windows.size < 2) return null
        val from = parseHm(windows.first()) ?: return null
        val to = parseHm(windows.last()) ?: return null
        if (to <= from) return null
        return from to to
    }

    private fun parseHm(value: String): Int? {
        val parts = value.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun UserTrajectoryFacts.withGoals(transform: (List<Goal>) -> List<Goal>) =
        copy(input = input.copy(goals = transform(input.goals)))

    private fun SimulationArm.toDigest(): ArmDigest = ArmDigest(
        hypothesisId, label, accepted, refusal, calendar.name, calendarReason,
        conditionalSessionCount, conditionalMinutes, horizonCommittedSessions, horizonCommittedMinutes,
        horizonProposedSessions, horizonProposedMinutes, cancelledTrainingSessions, unavailabilityBlocks,
        declaredMinutesSum,
        goals.map { GoalDigest(it.goalId, it.name, it.outlook.name, it.phase, it.daysToDeadline, it.coverage, it.blockers) },
        constraints.map { ConstraintDigest(it.code, it.respected, it.text, it.source) },
        notes, afterRestriction?.toDigest(),
    )

    private fun TrajectoryComparison.toDigest(): ComparisonDigest = ComparisonDigest(
        beforeId, afterId, refused,
        buildList {
            deltas.forEach { add(it.explanation) }
            goals.forEach { add("Objectif ${it.name} : ${it.outlookBefore} → ${it.outlookAfter}, phase ${it.phaseBefore} → ${it.phaseAfter}, échéance ${it.daysBefore} → ${it.daysAfter} jours.") }
            weeks.forEach { add("Semaine ${it.weekStart} : séances engagées ${it.committedSessionsBefore} → ${it.committedSessionsAfter}, minutes ${it.committedMinutesBefore} → ${it.committedMinutesAfter}, complémentaires ${it.proposedMinutesBefore} → ${it.proposedMinutesAfter} min.") }
            arbitrations.forEach { add("Arbitrage ${it.firstGoalId} / ${it.secondGoalId} : ${it.reasonAfter ?: it.reasonBefore}.") }
            if (declaredMinutesBefore != declaredMinutesAfter) add("Minutes hebdomadaires déclarées : ${declaredMinutesBefore ?: "aucune"} → ${declaredMinutesAfter ?: "aucune"}.")
        },
        conditionalSessionsBefore, conditionalSessionsAfter, conditionalMinutesBefore, conditionalMinutesAfter,
        committedSessionsBefore, committedSessionsAfter, committedMinutesBefore, committedMinutesAfter,
        proposedMinutesBefore, proposedMinutesAfter, declaredMinutesBefore, declaredMinutesAfter,
    )
}

private fun UserTrajectoryFacts.detached() = copy(
    input = input.copy(
        activities = input.activities.toList(),
        goals = input.goals.toList(),
        pain = input.pain.toList(),
        equipment = input.equipment.toList(),
        settings = input.settings.copy(
            homeSections = input.settings.homeSections.toList(),
            windows = input.settings.windows.toList(),
            availability = input.settings.availability.toMap(),
            weeklyMinutes = input.settings.weeklyMinutes?.toMap(),
            coachGoalIds = input.settings.coachGoalIds?.toSet(),
        ),
        decisions = input.decisions.toList(),
        sessions = input.sessions.toList(),
    ),
    tests = tests.toList(),
    engagements = engagements.map { it.copy(exceptions = it.exceptions.toList()) },
    declaredRides = declaredRides.toList(),
)

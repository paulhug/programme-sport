package com.programmesport

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * Revue du dimanche (P8-E). Un seul Coach.build, celui de [SelfCompute.prepare].
 * Préparée à l'ouverture, selon la date locale. Aucune écriture, aucune notification,
 * aucun travail en arrière-plan. Les écritures restent des commandes P4 (executes = false).
 *
 * Point de réception Codex : aucun planificateur de processus n'existe dans ce module
 * sans permission nouvelle. Ne pas activer WorkManager ni une alarme. Réutiliser
 * [SelfModel.sundayChapter] à l'ouverture si le jour civil est un dimanche, ou à
 * toute ouverture : le chapitre dit alors qu'aucun travail n'a été fait avant l'appel.
 */
object SundayChapter {
    fun prepare(pack: Pack, journal: SelfJournal, now: Long): SundayChapterReport {
        val zone = declaredZone(journal.input.settings).id
        val week = weekCivil(now, zone)
        val journalKey = SelfMemory.key(pack, journal, now)
        SelfMemory.chapter(journalKey, week, now)?.let {
            SelfMemory.noteChapterHit()
            return it
        }
        SelfMemory.noteChapterMiss()
        val opened = WeekIntelligence.open(pack, journal, now)
        val built = report(opened)
        return SelfMemory.putChapter(journalKey, week, now, nextBoundary(journal, now, built.review.periodUntil), built)
    }

    private fun nextBoundary(journal: SelfJournal, now: Long, periodUntil: Long): Long {
        val times = journal.input.activities.map { it.at } + journal.input.pain.mapNotNull { it.until }
        val next = times.filter { it > now }.minOrNull()
        val end = if (periodUntil > now) periodUntil else now + 1
        return minOf(next ?: end, end, SelfHorizon.exclusiveUntil(journal, now))
    }

    internal fun report(opened: OpenedSunday): SundayChapterReport {
        val prepared = opened.prepared
        val review = opened.review
        val zone = prepared.zone.id
        val date = Instant.ofEpochMilli(prepared.now).atZone(zone).toLocalDate()
        val facts = facts(opened)
        val learned = learned(opened, facts)
        val split = splitByRestriction(opened, learned)
        val proposal = proposal(opened, split.second)
        val tomorrow = JournalNovelties.tomorrow(opened.prepared, opened.prepared.now)
        val coherence = loadCoherence(proposal, tomorrow)
        val closure = WeekClosure.from(opened, facts, proposal, tomorrow, coherence)
        val week = WeekIntelligence.from(opened, proposal)
        return SundayChapterReport(
            openedOnSunday = date.dayOfWeek == DayOfWeek.SUNDAY,
            backgroundWork = false,
            scheduled = false,
            persisted = false,
            writes = false,
            simulatorCalled = false,
            zoneId = zone.id,
            cadenceFr = "Préparée à l'ouverture, selon la date locale. Aucun travail n'a été fait en arrière-plan. Aucune notification.",
            review = review,
            facts = facts,
            learned = split.first,
            withheldByRestriction = split.second,
            proposal = proposal,
            week = week,
            intents = intents(review),
            tomorrow = tomorrow,
            loadCoherenceFr = coherence,
            closure = closure,
        )
    }

    /**
     * Comparaison P6 seulement si l'appelant la demande. Deux trajectoires, pas davantage.
     * Rien n'est adopté. Le journal n'est pas modifié.
     */
    fun examineOther(
        pack: Pack,
        journal: SelfJournal,
        now: Long,
        hypotheses: List<TrajectoryHypothesis>,
        horizonDays: Int,
    ): BeforeWeekComparison = WeekIntelligence.beforeNewWeek(pack, journal, now, hypotheses, horizonDays)

    private fun facts(opened: OpenedSunday): SundayFacts {
        val prepared = opened.prepared
        val review = opened.review
        val zone = prepared.zone.id
        val start = review.periodFrom
        val end = review.periodUntil
        val observed = prepared.activities.filter { ActivityFacts.isObserved(it) && it.at in start until end }
        val durations = observed.map { it.duration }
        val known = durations.filterNotNull()
        val knownDuration = if (known.isEmpty()) null else known.sum().toDouble()
        val durationMissing = if (observed.isEmpty()) null else durations.count { it == null }
        val families = observed.groupingBy { it.sport }.eachCount().toSortedMap().map { (sport, count) ->
            UsedValue("family", count.toDouble(), "count", sport, EpistemicNature.MEASUREMENT)
        }
        val stimulations = opened.findings.filter { it.method == "QUALITY_EXPOSURE" }.mapNotNull { finding ->
            val inWeek = finding.sources.count { it.at != null && it.at in start until end }
            if (inWeek == 0) return@mapNotNull null
            StimulationReading(
                finding.subject.removePrefix("quality:"),
                finding.nature,
                inWeek.toDouble(),
                finding.id,
            )
        }.sortedBy { it.qualityId }
        val exercises = observed.filter { ActivityFacts.setsAreFacts(it) }
            .flatMap { it.sets }
            .groupingBy { it.exercise }
            .eachCount()
            .toSortedMap()
            .map { (exercise, count) -> UsedValue("exercise", count.toDouble(), "count", exercise, EpistemicNature.MEASUREMENT) }
        val comparable = opened.findings.filter { it.method == "STRENGTH_SERIES" || it.method == "RUN_SERIES" }
            .filter { it.sample.comparable >= 2 && it.sources.any { source -> source.at != null && source.at in start until end } }
            .flatMap { finding ->
                finding.values.filter { it.code == "first" || it.code == "last" }.map { value ->
                    value.copy(eventId = finding.id)
                }
            }
        val records = JournalNovelties.recordsWall(prepared).rows.filter { it.at in start until end && it.status != RecordStatus.NOT_A_RECORD }
        val missed = missed(opened, observed)
        val restrictions = restrictions(opened)
        val missing = missing(opened, observed, knownDuration, durationMissing)
        val figures = mutableListOf<UsedValue>()
        figures += UsedValue("recorded_activities", observed.size.toDouble(), "count", null, EpistemicNature.MEASUREMENT)
        figures += UsedValue("known_duration_s", knownDuration, "s", null, EpistemicNature.MEASUREMENT)
        if (durationMissing != null) figures += UsedValue("duration_missing", durationMissing.toDouble(), "count", null, EpistemicNature.MEASUREMENT)
        figures += families
        figures += exercises
        figures += comparable
        return SundayFacts(
            zoneId = zone.id,
            civilFrom = review.civilFrom,
            civilUntilExclusive = review.civilUntil,
            periodFrom = start,
            periodUntil = end,
            unfilledIsNotInactivity = true,
            recordedActivities = observed.size,
            knownDurationSeconds = knownDuration,
            durationMissing = durationMissing,
            families = families,
            stimulations = stimulations,
            exercises = exercises,
            comparable = comparable,
            recordsInWeek = records,
            missed = missed,
            restrictions = restrictions,
            missing = missing.distinct().sorted(),
            figures = figures,
            proseFr = review.whyFr + " Une semaine non renseignée n'est pas une inactivité.",
        )
    }

    private fun missed(opened: OpenedSunday, observed: List<Activity>): List<MissedProgram> {
        val prepared = opened.prepared
        val review = opened.review
        val zone = prepared.zone.id
        val start = review.periodFrom
        val end = review.periodUntil
        val now = prepared.now
        val out = mutableListOf<MissedProgram>()
        prepared.journal.input.activities.filter { activity ->
            ActivityFacts.isIntent(activity) && activity.at in start until end && activity.at <= now
        }.sortedBy { it.id }.forEach { activity ->
            out += MissedProgram(
                activity.id, "PLANNED_ACTIVITY", activity.at, civilDate(activity.at, zone), activity.sport,
                ActivityFacts.sentenceFr(activity.state), motiveSupposed = false,
            )
        }
        prepared.journal.input.sessions.filter { session ->
            session.started in start until end && session.started <= now && session.finished == null &&
                observed.none { it.id == session.id }
        }.sortedBy { it.id }.forEach { session ->
            out += MissedProgram(
                session.id, "UNFINISHED_SESSION", session.started, civilDate(session.started, zone), session.plan.sport,
                "commencée", motiveSupposed = false,
            )
        }
        val plan = engagementPlan(opened, start)
        plan?.occurrences.orEmpty().forEach { occurrence ->
            if (occurrence.cancelled) return@forEach
            val effective = occurrence.movedTo ?: occurrence
            if (effective.startAt !in start until end || effective.startAt > now) return@forEach
            val day = Instant.ofEpochMilli(effective.startAt).atZone(zone).toLocalDate()
            val logged = observed.any { activity ->
                activity.sport == occurrence.sport &&
                    Instant.ofEpochMilli(activity.at).atZone(zone).toLocalDate() == day
            }
            if (!logged) {
                out += MissedProgram(
                    occurrence.engagementId, "ENGAGEMENT", effective.startAt, day.toString(), occurrence.sport,
                    "prévue", motiveSupposed = false,
                )
            }
        }
        return out.sortedBy { it.id }
    }

    private fun restrictions(opened: OpenedSunday): List<RestrictionMention> {
        val now = opened.prepared.now
        val declared = opened.prepared.journal.input.pain.filter { painOpen(it, now) }.sortedBy { it.id }.map { pain ->
            RestrictionMention(pain.id, pain.zone, pain.rules.sorted(), EpistemicNature.DECLARATION, health = false)
        }
        val health = opened.findings.filter { it.method == "HEALTH_OBSERVATION" || it.method == "SLEEP_RECORDED" }
            .filter { finding -> finding.sources.any { it.at != null && it.at in opened.review.periodFrom until opened.review.periodUntil } }
            .map { finding ->
                RestrictionMention(finding.id, finding.subject, emptyList(), finding.nature, health = true)
            }
        return declared + health
    }

    private fun missing(opened: OpenedSunday, observed: List<Activity>, knownDuration: Double?, durationMissing: Int?): List<String> {
        val codes = mutableListOf<String>()
        if (observed.isEmpty()) codes += "WEEK_UNFILLED"
        if (knownDuration == null) codes += "DURATION_UNKNOWN"
        if (durationMissing != null && durationMissing > 0) codes += "DURATION_PARTIAL"
        observed.filter { it.sport == "run" && (it.distanceM == null || it.duration == null) }.forEach { codes += "PACE_NOT_COMPUTABLE:${it.id}" }
        if (opened.review.availability.any { it.eventId == "AVAILABILITY_UNKNOWN" }) codes += "AVAILABILITY_UNKNOWN"
        if (opened.prepared.withheldHealth > 0) codes += "HEALTH_NOT_READ"
        return codes
    }

    private fun learned(opened: OpenedSunday, facts: SundayFacts): List<LearnedItem> {
        val zone = opened.prepared.zone.id
        val start = opened.review.periodFrom
        val end = opened.review.periodUntil
        val conclusions = opened.contracts.conclusions.associateBy { it.findingId }
        return opened.findings.mapNotNull { finding ->
            val touches = finding.sources.any { it.at != null && it.at in start until end } ||
                (finding.periodFrom < end && finding.periodUntil > start)
            if (!touches) return@mapNotNull null
            if (finding.method == "FREQUENCY" && facts.recordedActivities == 0) {
                return@mapNotNull item(finding, LearnedKind.INSUFFICIENT, zone, "Aucune activité enregistrée sur cette semaine civile. Ce n'est pas une inactivité.")
            }
            val conclusion = conclusions[finding.id]
            val kind = when {
                conclusion?.kind == ConclusionKind.PROGRESSION_OBSERVED -> LearnedKind.PROVED_PROGRESSION
                finding.sample.coherence == CoherenceLevel.CONTRADICTORY -> LearnedKind.CONTRADICTION
                finding.method == "CONSTRAINT_DECLARED" || finding.method == "PREFERENCE_DECLARED" -> LearnedKind.PRACTICE_CHANGE
                conclusion?.kind == ConclusionKind.STAGNATION -> LearnedKind.REPEATED_TREND
                finding.status == EvidenceStatus.INSUFFISANT || conclusion?.kind == ConclusionKind.INSUFFICIENT -> LearnedKind.INSUFFICIENT
                finding.status == EvidenceStatus.HYPOTHESE -> LearnedKind.HYPOTHESIS
                finding.sample.repetition == RepetitionLevel.REPEATED || finding.status == EvidenceStatus.TENDANCE_CONDITIONNELLE -> LearnedKind.REPEATED_TREND
                else -> LearnedKind.NEW_FACT
            }
            val prose = when (kind) {
                LearnedKind.PROVED_PROGRESSION -> "Progression constatée sur des valeurs comparables. Ce n'est pas une cause."
                LearnedKind.REPEATED_TREND -> "Tendance répétée. Elle reste à confirmer si la certitude n'est pas étayée."
                LearnedKind.CONTRADICTION -> "Les valeurs comparables se contredisent. Les deux restent citées."
                LearnedKind.PRACTICE_CHANGE -> "Changement déclaré. Ce n'est pas une mesure physiologique."
                LearnedKind.HYPOTHESIS -> "Hypothèse. Les données ne suffisent pas à un constat."
                LearnedKind.INSUFFICIENT -> "Information insuffisante."
                LearnedKind.NEW_FACT -> "Fait nouveau, lu sur les sources de la semaine."
            }
            item(finding, kind, zone, prose)
        }.sortedBy { it.findingId }
    }

    private fun item(finding: SelfFinding, kind: LearnedKind, zone: ZoneId, prose: String): LearnedItem {
        val at = finding.sources.mapNotNull { it.at }.maxOrNull() ?: finding.periodUntil
        return LearnedItem(
            kind = kind,
            findingId = finding.id,
            nature = finding.nature,
            certaintyFr = certainty(finding),
            civilDate = civilDate(at, zone),
            provenance = finding.sources.map { it.id }.distinct().sorted(),
            proseFr = prose,
            figures = finding.values,
            subject = finding.subject,
        )
    }

    private fun certainty(finding: SelfFinding): String = when (finding.status) {
        EvidenceStatus.CONSTAT ->
            if (finding.sample.freshness == FreshnessLevel.FRESH && finding.sample.comparable >= SelfCriteria.CONSTAT_MIN_COMPARABLE)
                SelfKnowledgeConfidenceMirror.SUPPORTED.labelFr
            else SelfKnowledgeConfidenceMirror.INSUFFICIENT.labelFr
        EvidenceStatus.TENDANCE_CONDITIONNELLE -> SelfKnowledgeConfidenceMirror.CONDITIONAL_TREND.labelFr
        EvidenceStatus.HYPOTHESE -> SelfKnowledgeConfidenceMirror.HYPOTHESIS.labelFr
        EvidenceStatus.INSUFFISANT -> SelfKnowledgeConfidenceMirror.INSUFFICIENT.labelFr
    }

    private fun splitByRestriction(opened: OpenedSunday, learned: List<LearnedItem>): Pair<List<LearnedItem>, List<LearnedItem>> {
        val kept = mutableListOf<LearnedItem>()
        val held = mutableListOf<LearnedItem>()
        learned.forEach { item ->
            val rules = conclusionConflicts(opened, item)
            if (rules.isEmpty()) kept += item else held += item.copy(withheldRules = rules)
        }
        return kept to held
    }

    private fun conclusionConflicts(opened: OpenedSunday, item: LearnedItem): List<String> {
        val conclusive = item.kind == LearnedKind.PROVED_PROGRESSION || item.kind == LearnedKind.REPEATED_TREND || item.kind == LearnedKind.HYPOTHESIS
        if (!conclusive) return emptyList()
        val rules = activeRules(opened)
        if (rules.isEmpty()) return emptyList()
        val finding = opened.findings.first { it.id == item.findingId }
        val hits = mutableListOf<String>()
        val runConclusion = finding.method.startsWith("RUN_") || finding.subject.startsWith("run:") || finding.subject == "quality:run"
        if (runConclusion && "no_run" in rules) hits += "no_run"
        if (runConclusion && "no_impact" in rules) hits += "no_impact"
        val exerciseId = RestrictionGate.exerciseIdOf(finding.subject)
        if (exerciseId != null) {
            val exercise = opened.prepared.pack.exercises.find { it.id == exerciseId }
            if ("no_deep_squat" in rules && RestrictionGate.isDeepSquat(exerciseId)) hits += "no_deep_squat"
            if ("no_overhead" in rules && exercise?.overhead == true) hits += "no_overhead"
            if ("no_impact" in rules && exercise?.impact == true) hits += "no_impact"
            val zonePain = opened.prepared.journal.input.pain.any { pain ->
                RestrictionGate.isOpen(pain, opened.prepared.now) && "zone" in pain.rules && "zone" in rules &&
                    exercise != null && BodyLocation.affects(pain.zone, exercise.zones)
            }
            if (zonePain) hits += "zone"
        }
        return hits.distinct().sorted()
    }

    private fun proposal(opened: OpenedSunday, withheld: List<LearnedItem>): WeekProposal {
        val prepared = opened.prepared
        val zone = prepared.zone.id
        val proposalStart = opened.review.periodUntil
        val proposalEndDate = Instant.ofEpochMilli(proposalStart).atZone(zone).toLocalDate().plusDays(7)
        val proposalEnd = proposalEndDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val goals = prepared.journal.input.goals.filter { it.status == GoalStatus.ACTIVE || it.status == GoalStatus.MAINTAIN }
            .sortedBy { it.id }
            .map { UsedValue("goal", null, "goal", it.id, EpistemicNature.DECLARATION) }
        val availability = availability(prepared, zone, proposalStart)
        val club = club(opened, proposalStart)
        val recovery = prepared.trajectory?.recovery.orEmpty().map { item ->
            RecoveryNote(item.goal.id, item.stage, item.blocksHardWork, item.volumePercent, item.explanation)
        }
        val pains = prepared.journal.input.pain
        val redFlag = RestrictionGate.redFlag(pains, prepared.now)
        val sessions = mutableListOf<ProposedSessionReading>()
        val excluded = mutableListOf<ExcludedProposal>()
        if (!redFlag) prepared.trajectory?.sessions.orEmpty().forEach { session ->
            val blocked = session.plan.steps.mapNotNull { step -> excludedStep(step, prepared) }
            if (blocked.isNotEmpty()) {
                val matched = blocked.flatMap { it.rules }.distinct().sorted()
                val cited = blocked.joinToString("; ") { "${it.stepId} (${it.exerciseId}) : ${it.rules.joinToString(", ")}" }
                excluded += ExcludedProposal(
                    session.plan.id,
                    matched,
                    "Séance écartée : $cited. Aucune séance de remplacement n'est inventée. Aucune raison personnelle n'est supposée.",
                    blocked,
                )
            } else {
                sessions += ProposedSessionReading(
                    planId = session.plan.id,
                    name = session.plan.name,
                    sport = session.plan.sport,
                    priority = session.priority.name,
                    estimatedMinutes = session.estimatedMinutes,
                    whyFr = session.reasons.distinct().joinToString(" "),
                    loads = session.plan.steps.map { step -> loadOf(step, prepared) },
                )
            }
        }
        val runGoal = prepared.journal.input.goals.any { (it.status == GoalStatus.ACTIVE || it.status == GoalStatus.MAINTAIN) && it.quality == "run" }
        val easy = prepared.journal.input.settings.easyPace
        val runSteps = sessions.flatMap { it.loads }.filter { it.paceSource != PrescribedPace.NOT_A_RUN }
        val paceNotice = when {
            runGoal && easy == null && runSteps.none { it.paceSource == PrescribedPace.STEP } ->
                "Références d'allure insuffisantes. Aucune allure n'est proposée à la place."
            runGoal && easy == null ->
                "L'allure facile déclarée est absente. Seules les plages déjà portées par une étape sont reprises."
            else -> null
        }
        val emptyReason = when {
            sessions.isNotEmpty() -> null
            redFlag -> "Signal d'alerte actif. Le Coach ne propose pas d'effort. Aucune séance n'est inventée. Aucun diagnostic n'est posé."
            prepared.trajectory == null -> "Le Coach n'a pas pu être lu. Aucune séance n'est inventée."
            excluded.isNotEmpty() -> "Les propositions du Coach sont incompatibles avec une restriction active. Aucune séance de remplacement n'est inventée."
            else -> "Le Coach n'a aucune séance compatible. Aucune séance n'est inventée."
        }
        val figures = mutableListOf<UsedValue>()
        figures += goals
        figures += availability
        sessions.forEach { session ->
            figures += UsedValue("estimated_minutes", session.estimatedMinutes.toDouble(), "min", session.planId, EpistemicNature.DEDUCTION)
            session.loads.forEach { load ->
                figures += UsedValue("load_kg", if (load.bodyweight) null else load.kilograms, if (load.bodyweight) "bodyweight" else "kg", load.stepId, EpistemicNature.DEDUCTION)
                figures += UsedValue("reps", load.reps?.toDouble(), "repetitions", load.stepId, EpistemicNature.DEDUCTION)
                figures += UsedValue("pace_low_s_per_km", load.paceLowSecondsPerKm?.toDouble(), "s/km", load.stepId, paceNature(load.paceSource))
                figures += UsedValue("pace_high_s_per_km", load.paceHighSecondsPerKm?.toDouble(), "s/km", load.stepId, paceNature(load.paceSource))
            }
        }
        return WeekProposal(
            civilFrom = civilDate(proposalStart, zone),
            civilUntilExclusive = proposalEndDate.toString(),
            periodFrom = proposalStart,
            periodUntil = proposalEnd,
            persisted = false,
            writes = false,
            goals = goals,
            availability = availability,
            club = club,
            recovery = recovery,
            sessions = sessions,
            excluded = excluded,
            withheldConclusions = withheld.map { it.findingId },
            paceNoticeFr = paceNotice,
            emptyReasonFr = emptyReason,
            figures = figures,
        )
    }

    private fun paceNature(source: PrescribedPace): EpistemicNature = when (source) {
        PrescribedPace.DECLARED_EASY_PACE -> EpistemicNature.DECLARATION
        PrescribedPace.STEP -> EpistemicNature.DEDUCTION
        PrescribedPace.INSUFFICIENT, PrescribedPace.NOT_A_RUN -> EpistemicNature.DEDUCTION
    }

    private fun loadOf(step: Step, prepared: Prepared): PrescribedLoad {
        val exercise = prepared.pack.exercises.find { it.id == step.exercise }
        val isRun = exercise?.type == "run" || step.exercise == "run" || step.paceLow != null || step.paceHigh != null
        val easy = prepared.journal.input.settings.easyPace
        val source: PrescribedPace
        val low: Int?
        val high: Int?
        if (!isRun && step.paceLow == null && step.paceHigh == null) {
            source = PrescribedPace.NOT_A_RUN
            low = null
            high = null
        } else if (step.paceLow != null || step.paceHigh != null) {
            source = PrescribedPace.STEP
            low = step.paceLow
            high = step.paceHigh
        } else if (easy != null) {
            source = PrescribedPace.DECLARED_EASY_PACE
            low = easy
            high = null
        } else {
            source = PrescribedPace.INSUFFICIENT
            low = null
            high = null
        }
        val bodyweight = step.load.kind == LoadKind.BODYWEIGHT || step.load.kind == LoadKind.BAND
        val offer = PedagogyContracts.offer(step.exercise, admittedGuides = prepared.journal.admittedGuides)
        return PrescribedLoad(
            stepId = step.id,
            exerciseId = step.exercise,
            reps = step.reps,
            kilograms = if (bodyweight) null else step.load.kg,
            loadKind = step.load.kind.name,
            bodyweight = step.load.kind == LoadKind.BODYWEIGHT,
            paceLowSecondsPerKm = low,
            paceHighSecondsPerKm = high,
            paceSource = source,
            restSeconds = step.rest,
            instruction = step.instruction,
            loadOrigin = "COACH_STEP",
            loadOriginFr = "Charge lue sur l'étape du Coach. Elle n'est pas recopiée depuis une cible déjà planifiée.",
            guideStatus = offer.status?.name,
            guideAvailable = offer.guideAvailable,
            guideWhyFr = offer.whyFr,
            sets = step.sets,
            tempo = step.tempo,
            equipmentId = step.load.equipment,
            adjustmentPercent = step.adjustment?.percent,
        )
    }

    private fun excludedStep(step: Step, prepared: Prepared): ExcludedStep? {
        val exercise = prepared.pack.exercises.find { it.id == step.exercise }
        val rules = RestrictionGate.matching(step, exercise, prepared.journal.input.pain, prepared.now)
        if (rules.isEmpty()) return null
        val bodyweight = step.load.kind == LoadKind.BODYWEIGHT
        val offer = PedagogyContracts.offer(step.exercise, rules, prepared.journal.admittedGuides)
        return ExcludedStep(
            stepId = step.id,
            exerciseId = step.exercise,
            rules = rules,
            kilograms = if (bodyweight) null else step.load.kg,
            loadKind = step.load.kind.name,
            bodyweight = bodyweight,
            loadOrigin = "COACH_STEP",
            guideStatus = offer.status?.name,
            guideAvailable = offer.guideAvailable,
            sets = step.sets,
            reps = step.reps,
            restSeconds = step.rest,
            tempo = step.tempo,
            equipmentId = step.load.equipment,
            adjustmentPercent = step.adjustment?.percent,
        )
    }

    private fun availability(prepared: Prepared, zone: ZoneId, proposalStart: Long): List<UsedValue> {
        val minutes = prepared.journal.input.settings.weeklyMinutes
        if (minutes.isNullOrEmpty()) return listOf(UsedValue("availability", null, "status", "AVAILABILITY_UNKNOWN", EpistemicNature.DECLARATION))
        val start = Instant.ofEpochMilli(proposalStart).atZone(zone).toLocalDate()
        val values = (0 until 7).mapNotNull { offset ->
            val day = start.plusDays(offset.toLong())
            val declared = minutes[day.dayOfWeek.value] ?: return@mapNotNull null
            UsedValue("availability", declared.toDouble(), "min", day.toString(), EpistemicNature.DECLARATION)
        }
        return values.ifEmpty { listOf(UsedValue("availability", null, "status", "AVAILABILITY_UNKNOWN", EpistemicNature.DECLARATION)) }
    }

    private fun club(opened: OpenedSunday, proposalStart: Long): List<ClubOccurrence> {
        val plan = engagementPlan(opened, proposalStart) ?: return emptyList()
        val zone = opened.prepared.zone.id
        val end = Instant.ofEpochMilli(proposalStart).atZone(zone).toLocalDate().plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        return plan.occurrences.mapNotNull { occurrence ->
            if (occurrence.cancelled) return@mapNotNull null
            val effective = occurrence.movedTo ?: occurrence
            if (effective.startAt !in proposalStart until end) return@mapNotNull null
            ClubOccurrence(
                occurrence.engagementId, occurrence.label, occurrence.sport, effective.startAt,
                civilDate(effective.startAt, zone), effective.minutes, countedAsPerformed = false,
            )
        }
    }

    private fun engagementPlan(opened: OpenedSunday, from: Long): SportPlanner.Plan? {
        if (opened.prepared.journal.engagements.isEmpty()) return null
        val prepared = opened.prepared
        return runCatching {
            SportPlanner.plan(
                prepared.pack,
                prepared.journal.input.copy(activities = prepared.activities, settings = prepared.journal.input.settings.copy(timeZoneId = prepared.zone.id.id)),
                prepared.journal.engagements,
                from,
                7,
                commitmentsOnly = true,
            )
        }.getOrNull()
    }

    private fun activeRules(opened: OpenedSunday): Set<String> {
        val now = opened.prepared.now
        return opened.prepared.journal.input.pain.filter { RestrictionGate.isOpen(it, now) }.flatMap { it.rules }.toSet()
    }

    private fun intents(review: SundayReview): List<SundayIntent> = listOf(
        SundayIntent(SundayIntentKind.ACCEPT_WEEK, "accept_week", false, "Codex-P4", "Accepter la proposition. Le moteur ne l'écrit pas."),
        SundayIntent(SundayIntentKind.REFUSE_WEEK, "refuse_week", false, "Codex-P4", "Refuser la proposition. Le moteur ne l'écrit pas."),
        SundayIntent(SundayIntentKind.EXAMINE_OTHER, "compare_hypotheses", false, "Codex-P4", "Examiner une autre proposition. Le simulateur n'est appelé que sur demande, avec deux trajectoires. Rien n'est adopté."),
        SundayIntent(SundayIntentKind.MODIFY_CONSTRAINT, "modify_constraint", false, "Codex-P4", "Modifier une contrainte. Le moteur ne l'écrit pas."),
        SundayIntent(
            SundayIntentKind.RESTORE_PREVIOUS,
            "restore_previous_week",
            false,
            "Codex-P4",
            "Revenir à la semaine précédente, ${review.civilFrom} n'est pas réécrit. La semaine d'avant commence à ${civilDate(review.previousFrom, ZoneId.of(review.zoneId))}.",
        ),
    )

    private fun loadCoherence(proposal: WeekProposal, tomorrow: TomorrowPreview): String {
        val sentences = mutableListOf<String>()
        if (tomorrow.loads.isEmpty()) sentences += "Aucune charge sur la prochaine intention datée."
        tomorrow.loads.forEach { load ->
            sentences += "Planning existant : ${load.exerciseId}, ${loadText(load.kilograms, load.bodyweight, load.loadKind)}, origine ${load.origin}."
            if (load.incompatibleRules.isNotEmpty()) {
                sentences += "Cette cible est incompatible avec ${load.incompatibleRules.joinToString(", ")}."
            }
        }
        val offered = proposal.sessions.flatMap { it.loads }
        if (offered.isEmpty()) sentences += "Aucune charge n'est offerte par la proposition."
        offered.forEach { load ->
            sentences += "Proposition : ${load.exerciseId}, ${loadText(load.kilograms, load.bodyweight, load.loadKind)}, origine ${load.loadOrigin}."
        }
        proposal.excluded.forEach { item ->
            item.steps.forEach { step ->
                sentences += "Proposition écartée : ${step.exerciseId}, ${loadText(step.kilograms, step.bodyweight, step.loadKind)}, origine ${step.loadOrigin}, règle ${step.rules.joinToString(", ")}."
            }
        }
        sentences += "Aucune charge n'est recopiée d'une source sur l'autre."
        return sentences.joinToString(" ")
    }

    private fun loadText(kilograms: Double?, bodyweight: Boolean, kind: String): String = when {
        bodyweight -> "poids du corps"
        kilograms == null -> "charge absente ($kind)"
        else -> "${canonicalNumber(kilograms)} kg ($kind)"
    }
}

internal data class OpenedSunday(
    val prepared: Prepared,
    val findings: List<SelfFinding>,
    val contracts: SelfContracts,
    val review: SundayReview,
)

object WeekIntelligence {
    fun read(pack: Pack, journal: SelfJournal, now: Long): WeekIntelligenceReport =
        SundayChapter.prepare(pack, journal, now).week

    internal fun open(pack: Pack, journal: SelfJournal, now: Long): OpenedSunday {
        val prepared = SelfCompute.prepare(pack, journal, now)
        val findings = SelfCompute.findings(prepared).sortedBy { it.id }
        val contracts = SelfContractMaps.from(prepared, findings)
        val review = SelfLife.sundayReviewOf(prepared, findings)
        return OpenedSunday(prepared, findings, contracts, review)
    }

    internal fun from(opened: OpenedSunday, proposal: WeekProposal?): WeekIntelligenceReport {
        val readings = mutableListOf<WeekReading>()
        readings += afterSessions(opened)
        readings += missed(opened, proposal)
        readings += competing(opened)
        readings += interruption(opened)
        readings += WeekReading(
            WeekReadingKind.BEFORE_WEEK,
            "trajectoires",
            "Aucune comparaison de trajectoires n'a été demandée. Rien n'est adopté.",
            emptyList(),
            emptyList(),
            adoption = false,
            simulatorCalled = false,
        )
        readings += restriction(opened, proposal)
        return WeekIntelligenceReport(readings, adoption = false, simulatorCalled = false, executes = false)
    }

    fun beforeNewWeek(
        pack: Pack,
        journal: SelfJournal,
        now: Long,
        hypotheses: List<TrajectoryHypothesis>,
        horizonDays: Int,
    ): BeforeWeekComparison {
        if (hypotheses.size != 2) {
            val reading = WeekReading(
                WeekReadingKind.BEFORE_WEEK,
                "trajectoires",
                "La comparaison facultative attend deux trajectoires. Aucune n'est adoptée. Le simulateur n'est pas appelé.",
                listOf(UsedValue("hypotheses", hypotheses.size.toDouble(), "count", "NOT_TWO_TRAJECTORIES", EpistemicNature.DEDUCTION)),
                emptyList(),
                adoption = false,
                simulatorCalled = false,
            )
            return BeforeWeekComparison(reading, null, executes = false, adoption = false)
        }
        val comparison = SelfModel.compareHypotheses(pack, journal, now, hypotheses, horizonDays)
        val reading = WeekReading(
            WeekReadingKind.BEFORE_WEEK,
            hypotheses.joinToString("|") { it.id },
            "Deux trajectoires ont été comparées sur demande. Rien n'est adopté.",
            hypotheses.map { UsedValue("hypothesis", null, "id", it.id, EpistemicNature.DECLARATION) } +
                listOf(UsedValue("horizon_days", horizonDays.toDouble(), "days", comparison.refusal?.name, EpistemicNature.DECLARATION)),
            emptyList(),
            adoption = false,
            simulatorCalled = comparison.simulatorCalled,
        )
        return BeforeWeekComparison(reading, comparison, executes = false, adoption = false)
    }

    private fun afterSessions(opened: OpenedSunday): List<WeekReading> {
        val start = opened.review.periodFrom
        val end = opened.review.periodUntil
        return opened.prepared.activities.filter { ActivityFacts.isObserved(it) && it.at in start until end }.sortedBy { it.id }.map { activity ->
            val goals = opened.findings.filter { it.method == "GOAL_LINK" && it.sources.any { source -> source.id == activity.id } }.map { it.subject.removePrefix("goal:") }
            val comparable = opened.findings.any { finding ->
                finding.method == "SESSION_DELTA" && finding.sources.any { it.id == activity.id }
            }
            WeekReading(
                WeekReadingKind.AFTER_SESSION,
                activity.id,
                "Séance enregistrée. La contribution aux objectifs et la comparabilité sont des statuts, séparés du texte.",
                listOf(
                    UsedValue("duration_s", activity.duration?.toDouble(), "s", activity.id, EpistemicNature.MEASUREMENT),
                    UsedValue("distance_m", activity.distanceM, "m", activity.id, EpistemicNature.MEASUREMENT),
                    UsedValue("comparable", null, "status", if (comparable) "COMPARABLE" else "NOT_COMPARABLE", EpistemicNature.DEDUCTION),
                ) + goals.map { UsedValue("goal", null, "goal", it, EpistemicNature.DEDUCTION) },
                emptyList(),
                adoption = false,
                simulatorCalled = false,
            )
        }
    }

    private fun missed(opened: OpenedSunday, proposal: WeekProposal?): List<WeekReading> {
        val start = opened.review.periodFrom
        val end = opened.review.periodUntil
        val now = opened.prepared.now
        val planned = opened.prepared.journal.input.activities.filter {
            ActivityFacts.isIntent(it) && it.at in start until end && it.at <= now
        }
        if (planned.isEmpty()) return emptyList()
        val adaptation = proposal?.sessions?.firstOrNull()?.planId
        return planned.map { activity ->
            WeekReading(
                WeekReadingKind.MISSED_SESSION,
                activity.id,
                if (adaptation == null)
                    "Séance programmée non réalisée. Aucune raison n'est supposée. Le Coach n'a aucune séance compatible à proposer."
                else
                    "Séance programmée non réalisée. Aucune raison n'est supposée. Le Coach a préparé une adaptation, à confirmer.",
                listOf(
                    UsedValue("planned", null, "activity", activity.id, EpistemicNature.DECLARATION),
                    UsedValue("adaptation", null, "plan", adaptation, EpistemicNature.DEDUCTION),
                ),
                emptyList(),
                adoption = false,
                simulatorCalled = false,
            )
        }
    }

    private fun competing(opened: OpenedSunday): WeekReading {
        val items = opened.findings.filter { it.method == "GOAL_ARBITRATION" }
        if (items.isEmpty()) {
            return WeekReading(
                WeekReadingKind.COMPETING_GOALS,
                "arbitrage",
                "Aucun arbitrage d'objectifs n'a été produit. Aucun compromis n'est inventé.",
                emptyList(),
                emptyList(),
                adoption = false,
                simulatorCalled = false,
            )
        }
        return WeekReading(
            WeekReadingKind.COMPETING_GOALS,
            items.joinToString("|") { it.subject },
            "Des objectifs sont en arbitrage. Le compromis est celui déjà produit par CoachPeriodization. Rien n'est adopté.",
            items.flatMap { finding ->
                finding.values.map { it.copy(nature = EpistemicNature.DEDUCTION) }
            },
            emptyList(),
            adoption = false,
            simulatorCalled = false,
        )
    }

    private fun interruption(opened: OpenedSunday): WeekReading {
        val rows = opened.prepared.activities.filter { ActivityFacts.isObserved(it) }.sortedBy { it.at }
        if (rows.isEmpty()) {
            return WeekReading(
                WeekReadingKind.AFTER_INTERRUPTION,
                "interruption",
                "Aucune donnée enregistrée. L'absence d'enregistrement n'est pas une baisse.",
                listOf(UsedValue("drop", null, "status", "ABSENT", EpistemicNature.DEDUCTION)),
                emptyList(),
                adoption = false,
                simulatorCalled = false,
            )
        }
        val gapMs = SelfCriteria.INTERRUPTION_GAP_DAYS * 86_400_000L
        val gap = rows.zipWithNext().lastOrNull { (before, after) -> after.at - before.at >= gapMs }
        if (gap == null) {
            return WeekReading(
                WeekReadingKind.AFTER_INTERRUPTION,
                "interruption",
                "Aucune interruption longue n'est mesurée. Aucune baisse n'est déduite.",
                listOf(UsedValue("gap_days_threshold", SelfCriteria.INTERRUPTION_GAP_DAYS.toDouble(), "days", null, EpistemicNature.DEDUCTION)),
                emptyList(),
                adoption = false,
                simulatorCalled = false,
            )
        }
        val (before, after) = gap
        val drop = measuredDrop(opened, before.at, after.at)
        val status = when {
            drop == null -> "UNCERTAIN"
            drop.third < 0 -> "MEASURED_DROP"
            else -> "NO_DROP_MEASURED"
        }
        val prose = when (status) {
            "MEASURED_DROP" -> "Une baisse est mesurée sur une série comparable, de part et d'autre d'une interruption. Ce n'est pas une cause."
            "NO_DROP_MEASURED" -> "Une interruption est datée. La série comparable ne montre pas de baisse."
            else -> "Une interruption est datée. Les valeurs de part et d'autre ne permettent pas de mesurer une baisse. L'incertitude reste."
        }
        val figures = mutableListOf(UsedValue("drop", null, "status", status, EpistemicNature.DEDUCTION))
        if (drop != null) {
            figures += UsedValue("before", drop.first, drop.second, before.id, EpistemicNature.MEASUREMENT)
            figures += UsedValue("after", drop.third.let { drop.first + it }, drop.second, after.id, EpistemicNature.MEASUREMENT)
            figures += UsedValue("delta", drop.third, drop.second, null, EpistemicNature.DEDUCTION)
        }
        return WeekReading(WeekReadingKind.AFTER_INTERRUPTION, "interruption", prose, figures, emptyList(), adoption = false, simulatorCalled = false)
    }

    /** Valeur avant, unité, delta (après − avant). Null si le protocole n'est pas le même des deux côtés. */
    private fun measuredDrop(opened: OpenedSunday, beforeAt: Long, afterAt: Long): Triple<Double, String, Double>? {
        val points = strengthPoints(opened)
        val protocols = points.map { it.protocol }.distinct()
        protocols.forEach { protocol ->
            val series = points.filter { it.protocol == protocol }.sortedBy { it.at }
            val left = series.lastOrNull { it.at <= beforeAt } ?: return@forEach
            val right = series.firstOrNull { it.at >= afterAt } ?: return@forEach
            return Triple(left.kg, "kg", right.kg - left.kg)
        }
        return null
    }

    private fun strengthPoints(opened: OpenedSunday): List<StrengthPoint> {
        val out = mutableListOf<StrengthPoint>()
        opened.prepared.activities.filter { ActivityFacts.setsAreFacts(it) }.forEach { activity ->
            activity.sets.forEach { set ->
                if (set.techniqueOk != true || set.context != "normal") return@forEach
                val kg = set.load.kg ?: return@forEach
                if (set.load.kind == LoadKind.BAND || set.load.kind == LoadKind.EQUIPMENT_UNKNOWN || set.load.kind == LoadKind.ADDED_UNKNOWN_TARE) return@forEach
                out += StrengthPoint("${set.exercise}|${set.load.kind}|${set.reps}|${set.perSide}", set.at, kg)
            }
        }
        return out
    }

    private fun restriction(opened: OpenedSunday, proposal: WeekProposal?): WeekReading {
        val now = opened.prepared.now
        val open = opened.prepared.journal.input.pain.filter { RestrictionGate.isOpen(it, now) }
        val rules = open.flatMap { it.rules }.distinct().sorted()
        val unmapped = RestrictionGate.unmapped(rules)
        val flag = open.any { it.redFlag }
        if (rules.isEmpty() && !flag) {
            return WeekReading(
                WeekReadingKind.ACTIVE_RESTRICTION,
                "restriction",
                "Aucune restriction active.",
                emptyList(),
                emptyList(),
                adoption = false,
                simulatorCalled = false,
            )
        }
        val excluded = proposal?.excluded.orEmpty().map { it.planId }
        val figures = rules.map { UsedValue("rule", null, "rule", it, EpistemicNature.DECLARATION) } +
            unmapped.map { UsedValue("unmapped_rule", null, "rule", it, EpistemicNature.DECLARATION) } +
            proposal?.withheldConclusions.orEmpty().map { UsedValue("withheld_conclusion", null, "finding", it, EpistemicNature.DEDUCTION) }
        val prose = buildString {
            if (flag) append("Signal d'alerte actif. Aucune proposition d'effort. Aucun diagnostic n'est posé. ")
            if (rules.isNotEmpty()) append("Restriction déclarée. Les propositions incompatibles sont écartées. Aucun diagnostic n'est posé.")
            if (unmapped.isNotEmpty()) append(" Règle non interprétée : ${unmapped.joinToString(", ")}. Elle n'écarte pas le catalogue.")
        }
        return WeekReading(
            WeekReadingKind.ACTIVE_RESTRICTION,
            "restriction",
            prose.trim(),
            figures,
            excluded,
            adoption = false,
            simulatorCalled = false,
        )
    }

    private data class StrengthPoint(val protocol: String, val at: Long, val kg: Double)
}

private fun painOpen(pain: Pain, now: Long): Boolean = RestrictionGate.isOpen(pain, now)

enum class LearnedKind {
    NEW_FACT,
    REPEATED_TREND,
    CONTRADICTION,
    PRACTICE_CHANGE,
    PROVED_PROGRESSION,
    HYPOTHESIS,
    INSUFFICIENT,
}

enum class SundayIntentKind { ACCEPT_WEEK, REFUSE_WEEK, EXAMINE_OTHER, MODIFY_CONSTRAINT, RESTORE_PREVIOUS }

enum class WeekReadingKind { AFTER_SESSION, MISSED_SESSION, COMPETING_GOALS, AFTER_INTERRUPTION, BEFORE_WEEK, ACTIVE_RESTRICTION }

enum class PrescribedPace { STEP, DECLARED_EASY_PACE, INSUFFICIENT, NOT_A_RUN }

data class SundayChapterReport(
    val openedOnSunday: Boolean,
    val backgroundWork: Boolean,
    val scheduled: Boolean,
    val persisted: Boolean,
    val writes: Boolean,
    val simulatorCalled: Boolean,
    val zoneId: String,
    val cadenceFr: String,
    val review: SundayReview,
    val facts: SundayFacts,
    val learned: List<LearnedItem>,
    val withheldByRestriction: List<LearnedItem>,
    val proposal: WeekProposal,
    val week: WeekIntelligenceReport,
    val intents: List<SundayIntent>,
    val tomorrow: TomorrowPreview,
    val loadCoherenceFr: String,
    val closure: IntelligenceClosure,
)

data class SundayFacts(
    val zoneId: String,
    val civilFrom: String,
    val civilUntilExclusive: String,
    val periodFrom: Long,
    val periodUntil: Long,
    val unfilledIsNotInactivity: Boolean,
    val recordedActivities: Int,
    val knownDurationSeconds: Double?,
    val durationMissing: Int?,
    val families: List<UsedValue>,
    val stimulations: List<StimulationReading>,
    val exercises: List<UsedValue>,
    val comparable: List<UsedValue>,
    val recordsInWeek: List<RecordRow>,
    val missed: List<MissedProgram>,
    val restrictions: List<RestrictionMention>,
    val missing: List<String>,
    val figures: List<UsedValue>,
    val proseFr: String,
)

data class StimulationReading(val qualityId: String, val nature: EpistemicNature, val activities: Double?, val findingId: String)

data class MissedProgram(
    val id: String,
    val kind: String,
    val at: Long,
    val civil: String,
    val sport: String,
    val stateFr: String,
    val motiveSupposed: Boolean,
)

data class RestrictionMention(val id: String, val zone: String, val rules: List<String>, val nature: EpistemicNature, val health: Boolean)

data class LearnedItem(
    val kind: LearnedKind,
    val findingId: String,
    val nature: EpistemicNature,
    val certaintyFr: String,
    val civilDate: String,
    val provenance: List<String>,
    val proseFr: String,
    val figures: List<UsedValue>,
    val subject: String = "",
    val withheldRules: List<String> = emptyList(),
)

data class WeekProposal(
    val civilFrom: String,
    val civilUntilExclusive: String,
    val periodFrom: Long,
    val periodUntil: Long,
    val persisted: Boolean,
    val writes: Boolean,
    val goals: List<UsedValue>,
    val availability: List<UsedValue>,
    val club: List<ClubOccurrence>,
    val recovery: List<RecoveryNote>,
    val sessions: List<ProposedSessionReading>,
    val excluded: List<ExcludedProposal>,
    val withheldConclusions: List<String>,
    val paceNoticeFr: String?,
    val emptyReasonFr: String?,
    val figures: List<UsedValue>,
)

data class ProposedSessionReading(
    val planId: String,
    val name: String,
    val sport: String,
    val priority: String,
    val estimatedMinutes: Int,
    val whyFr: String,
    val loads: List<PrescribedLoad>,
)

data class PrescribedLoad(
    val stepId: String,
    val exerciseId: String,
    val reps: Int?,
    val kilograms: Double?,
    val loadKind: String,
    val bodyweight: Boolean,
    val paceLowSecondsPerKm: Int?,
    val paceHighSecondsPerKm: Int?,
    val paceSource: PrescribedPace,
    val restSeconds: Int,
    val instruction: String,
    val loadOrigin: String,
    val loadOriginFr: String,
    val guideStatus: String?,
    val guideAvailable: Boolean,
    val guideWhyFr: String,
    val sets: Int = 1,
    val tempo: String? = null,
    val equipmentId: String? = null,
    val adjustmentPercent: Int? = null,
)

data class ExcludedStep(
    val stepId: String,
    val exerciseId: String,
    val rules: List<String>,
    val kilograms: Double?,
    val loadKind: String,
    val bodyweight: Boolean,
    val loadOrigin: String,
    val guideStatus: String?,
    val guideAvailable: Boolean,
    val sets: Int = 1,
    val reps: Int? = null,
    val restSeconds: Int = 0,
    val tempo: String? = null,
    val equipmentId: String? = null,
    val adjustmentPercent: Int? = null,
)

data class ExcludedProposal(
    val planId: String,
    val rules: List<String>,
    val whyFr: String,
    val steps: List<ExcludedStep> = emptyList(),
)

data class ClubOccurrence(
    val engagementId: String,
    val label: String,
    val sport: String,
    val startAt: Long,
    val civil: String,
    val minutes: Int,
    val countedAsPerformed: Boolean,
)

data class RecoveryNote(
    val goalId: String,
    val stage: String,
    val blocksHardWork: Boolean,
    val volumePercent: Int?,
    val explanationFr: String,
)

data class SundayIntent(
    val kind: SundayIntentKind,
    val capability: String,
    val executes: Boolean,
    val authority: String,
    val whyFr: String,
)

data class WeekReading(
    val kind: WeekReadingKind,
    val subject: String,
    val proseFr: String,
    val figures: List<UsedValue>,
    val excludedIds: List<String>,
    val adoption: Boolean,
    val simulatorCalled: Boolean,
)

data class WeekIntelligenceReport(
    val readings: List<WeekReading>,
    val adoption: Boolean,
    val simulatorCalled: Boolean,
    val executes: Boolean,
)

data class BeforeWeekComparison(
    val reading: WeekReading,
    val comparison: HypothesisComparison?,
    val executes: Boolean,
    val adoption: Boolean,
)

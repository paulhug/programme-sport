package com.programmesport

import java.security.MessageDigest
import java.nio.charset.StandardCharsets
import kotlinx.serialization.json.*

/**
 * Contrat lu par une future carte d'action (P4). Ce module ne écrit rien :
 * il donne l'empreinte des faits et refuse l'adoption si cette empreinte a changé.
 */
object TrajectoryAdoption {
    fun fingerprint(facts: UserTrajectoryFacts, now: Long, horizonDays: Int): String =
        sha(sources(facts, now, horizonDays).joinToString("\n") { "${it.source.name}=${it.fingerprint}" })

    fun sources(facts: UserTrajectoryFacts, now: Long, horizonDays: Int): List<SourceDependency> {
        val settings = facts.input.settings
        val planned = facts.plannedActivities.filter { it.state==ActivityState.PLANNED }.distinct()
        return listOf(
            source(FactSource.INSTANT, true, now.toString()),
            source(FactSource.HORIZON, true, horizonDays.toString()),
            source(
                FactSource.SETTINGS, true,
                "tz=${settings.timeZoneId}|pace=${settings.easyPace}|max=${settings.coachMaxMinutes}" +
                    "|pref=${settings.coachPreferredQuality}@${settings.coachPreferenceAt}|plan=${settings.coachPreferredPlan}" +
                    "|windows=${settings.windows.joinToString(",")}" +
                    "|goalsel=${settings.coachGoalIds?.sorted()?.joinToString(",")}" +
                    "|weekly=${settings.weeklyMinutes?.toSortedMap()?.entries?.joinToString(",") { "${it.key}:${it.value}" }}" +
                    "|avail=${settings.availability.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" }}",
            ),
            source(FactSource.GOALS, true, facts.input.goals.sortedBy { it.id }.joinToString("\n") { goal ->
                "g|${goal.id}|${goal.name}|${goal.quality}|${goal.metric}|${goal.target}|${goal.priority}|${goal.deadline}|${goal.status}|${goal.exerciseTarget?.exercise}"
            }),
            source(FactSource.PAIN, true, facts.input.pain.sortedBy { it.id }.joinToString("\n") { pain ->
                "p|${pain.id}|${pain.zone}|${pain.side}|${pain.rules.sorted().joinToString(",")}|${pain.until}|${pain.redFlag}|${pain.status}"
            }),
            source(FactSource.ENGAGEMENTS, true, facts.engagements.sortedBy { it.id }.joinToString("\n") { engagement ->
                "e|${engagement.id}|${engagement.label}|${engagement.sport}|${engagement.recurrence}|${engagement.dayIso}|${engagement.dayAt}|${engagement.startMinute}|${engagement.minutes}|${engagement.zoneId}|${engagement.status}|${engagement.fromAt}|${engagement.untilAt}|${engagement.exceptions.sortedBy { it.id }.joinToString(",") { "${it.id}:${it.kind}:${it.day}:${it.movedDay}:${it.movedStartMinute}" }}"
            }),
            source(FactSource.ACTIVITIES, true, (facts.input.activities.sortedWith(compareBy({ it.id }, { it.at })).map { activity ->
                "a|${activity.id}|${activity.sport}|${activity.at}|${activity.zone}|${activity.state}|${activity.duration}|${activity.activeDuration}|${activity.distanceM}|${activity.sources.joinToString(",") { "${it.origin}:${it.name}" }}|dose=${activityDose(activity)}"
            } + planned.map { "planned|"+Codec.json.encodeToString(Activity.serializer(),it.copy(notes=null)) }.sorted()).joinToString("\n")),
            source(FactSource.ACTIVITY_NOTES, false, (facts.input.activities.sortedBy { it.id }.map { "n|${it.id}|${it.notes}" }+
                planned.map { "planned-note|${it.id}|${it.notes}" }.sorted()).joinToString("\n")),
            source(FactSource.TESTS, true, facts.tests.sortedBy { it.id }.joinToString("\n") { "t|${it.id}|${it.protocol}|${it.at}|${it.value}" }),
            source(FactSource.EQUIPMENT, true, facts.input.equipment.sortedBy { it.id }.joinToString("\n") {
                dose(it.id, it.confirmed, it.kind.name, it.tare, it.minKg, it.maxKg, it.valid(),
                    JsonArray(it.values.map(::JsonPrimitive)), JsonArray(it.bands.map(::JsonPrimitive))).toString()
            }),
            source(FactSource.DECISIONS, true, facts.input.decisions.sortedBy { it.id }.joinToString("\n") { "d|${it.id}|${it.at}|${it.applied}|${it.deferredPlan}" }),
            source(FactSource.DECLARED_RIDES, true, facts.declaredRides.sortedBy { it.at }.joinToString("\n") { "r|${it.at}|${it.seconds}|${it.distanceM}|${it.averageWatts}" }),
            source(FactSource.WITHOUT_EQUIPMENT, true, facts.withoutEquipment.toString()),
        )
    }

    fun card(request: SimulationRequest, report: SimulationReport, hypothesisId: String): TrajectoryAdoptionCard {
        val hypothesis = request.hypotheses.firstOrNull { it.id == hypothesisId }
            ?: return TrajectoryAdoptionCard(
                hypothesisId, emptyList(), "", "", emptyList(),
                listOf("Hypothèse absente de la demande : aucun brouillon."),
                fingerprint(request.facts, request.now, request.horizonDays),
                persisted = false,
                sources = sources(request.facts, request.now, request.horizonDays),
                refusalReason = "Hypothèse absente.",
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
                "Les faits d'entrée doivent porter la même empreinte, source par source. Sinon, recalculer avant toute adoption.",
                "Une source non lue par le simulateur est distinguée, mais son changement n'autorise pas l'ancien résultat.",
                "Ce brouillon n'écrit ni le journal, ni les réglages, ni les engagements.",
                "P4 devra réappliquer l'hypothèse par les écritures déjà existantes, puis confirmer de façon atomique.",
                "Aucune donnée physiologique future n'est une précondition : il n'y en a pas.",
            ),
            factsFingerprint = fingerprint(request.facts, request.now, request.horizonDays),
            persisted = false,
            sources = sources(request.facts, request.now, request.horizonDays),
            refusalReason = arm?.refusal,
        )
    }

    fun verify(card: TrajectoryAdoptionCard, facts: UserTrajectoryFacts, now: Long, horizonDays: Int): AdoptionVerification {
        val currentSources = sources(facts, now, horizonDays).associateBy { it.source }
        val changed = card.sources.mapNotNull { previous ->
            val nowSource = currentSources[previous.source] ?: return@mapNotNull previous
            if (nowSource.fingerprint == previous.fingerprint) null else previous
        }
        val aggregateMatches = fingerprint(facts, now, horizonDays) == card.factsFingerprint
        if (changed.isEmpty() && aggregateMatches) {
            return AdoptionVerification(true, "Empreinte identique. Les faits n'ont pas changé depuis le calcul. Rien n'est écrit pour autant.")
        }
        val relevant = changed.filter { it.readByEngine }.map { it.source }
        val irrelevant = changed.filter { !it.readByEngine }.map { it.source }
        val detail = changed.joinToString { source ->
            val role = if (source.readByEngine) "lue par le moteur" else "non lue par le simulateur"
            "${source.source.name} ($role)"
        }
        return AdoptionVerification(
            matches = false,
            reason = "Empreinte différente. Sources modifiées : ${detail.ifEmpty { "agrégat" }}. Une adoption exige un recalcul. L'ancien résultat n'est pas une autorisation. Rien n'est écrit.",
            changedSources = changed.map { it.source },
            relevantChanges = relevant,
            irrelevantChanges = irrelevant,
        )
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
        is DeclareZoneHypothesis -> listOf("fuseau déclaré ${hypothesis.timeZoneId}")
        is BundleHypothesis -> hypothesis.parts.flatMap { parameters(it) }
    }

    // Explicit engine-dose projection: never broaden this to the Activity payload.
    // Notes retain their separate source; clinical conflicts, transport/GPS IDs,
    // free instructions, presentation and sensor metadata are not dose evidence.
    private fun activityDose(a: Activity): JsonArray {
        val observedExercises = a.sets.map { it.exercise }.toSet()
        val planned = a.planned.filterKeys { it in observedExercises }.toSortedMap()
        return dose(a.rpe, a.carriedKg, a.effortContinuity.name, contextTag(a.context),
            a.reviewState.name, a.conflicts.isNotEmpty(), ActivityFacts.isTrainingInput(a),
            ActivityCivilTime.historicalOutdoor(a), a.planned.isNotEmpty(),
            JsonArray(planned.map { (exercise, sets) -> dose(exercise, sets) }),
            JsonArray(a.sets.map { row -> dose(row.id, row.step, row.exercise, row.block.name,
                row.ordinal, row.at, loadDose(row.load), row.reps, row.seconds, row.distanceM,
                row.rir, row.rpe, row.realRest, row.techniqueOk, contextTag(row.context), row.perSide) }),
            JsonArray(a.targets.map(::targetDose)),
            a.course?.let { dose(it.engagementId, it.occurrenceDay) })
    }

    private fun targetDose(s: Step): JsonArray = dose(s.id, s.exercise, s.block.name,
        s.sets, s.reps, s.seconds, s.distanceM, loadDose(s.load), s.rest, s.tempo, s.rir,
        s.perSide, s.paceLow, s.paceHigh, s.hard,
        JsonArray(s.dependsOn.sorted().map(::JsonPrimitive)), s.prepares,
        s.adjustment?.let { a -> dose(a.kind.takeIf { it in setOf("increase", "decrease", "return", "restore") } ?: "other",
            a.episode, a.phase, a.gapDays, a.percent,
            dose(a.baseline.sets, a.baseline.reps, a.baseline.seconds, a.baseline.distanceM,
                loadDose(a.baseline.load), a.baseline.rest, a.baseline.tempo, a.baseline.rir)) })

    private fun loadDose(load: Load): JsonArray = dose(load.kind.name, load.kg, load.equipment, load.tare, load.band)

    private fun contextTag(context: String): String = context.takeIf {
        it in setOf("normal", "pain", "light", "illness", "calibration", "return")
    } ?: "other"

    /** Structured fields prevent ambiguous delimiters without serializing an unrestricted object. */
    private fun dose(vararg fields: Any?): JsonArray = JsonArray(fields.map { field ->
        when(field) {
            null -> JsonNull
            is JsonElement -> field
            is String -> JsonPrimitive(field)
            is Number -> JsonPrimitive(field)
            is Boolean -> JsonPrimitive(field)
            else -> error("Unsupported dose fingerprint field")
        }
    })

    private fun source(kind: FactSource, read: Boolean, text: String) = SourceDependency(kind, sha(text), read)

    private fun sha(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

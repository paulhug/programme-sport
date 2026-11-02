package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

/** Explicit version-one storage DTOs. Reading never invokes the current solver. */

@Serializable private data class WPathProject(
    val ambitions: List<WAmbitionSpec>,
    val at: Long,
    val canonicalRevision: String,
    val requirements: List<WPathRequirement>,
    val capacities: WCandidateCapacityReport,
    val coverage: List<WPathCoverage>,
    val seal: String,
    val chapters: List<WPathChapter>,
    val milestones: List<WPathMilestone>,
    val sessions: List<WPathSessionCandidate>,
    val reasonsFr: List<String>,
    val unknownsFr: List<String>,
    val limitsFr: List<String>
)

private fun PathProject.wire() = WPathProject(ambitions.map { it.wire() }, at, canonicalRevision, requirements.map { it.wire() }, capacities.wire(), coverage.map { it.wire() }, seal.name, chapters.map { it.wire() }, milestones.map { it.wire() }, sessions.map { it.wire() }, reasonsFr, unknownsFr, limitsFr)

private fun WPathProject.read() = PathProject(ambitions.map { it.read() }, at, canonicalRevision, requirements.map { it.read() }, capacities.read(), coverage.map { it.read() }, PathSeal.valueOf(seal), chapters.map { it.read() }, milestones.map { it.read() }, sessions.map { it.read() }, reasonsFr, unknownsFr, limitsFr)

@Serializable private data class WPathRequirement(
    val id: String,
    val ambitionIndex: Int,
    val selection: WCapacitySelection,
    val target: WMagnitude?,
    val importance: String,
    val reasonFr: String
)

private fun PathRequirement.wire() = WPathRequirement(id, ambitionIndex, selection.wire(), target?.let { it.wire() }, importance.name, reasonFr)

private fun WPathRequirement.read() = PathRequirement(id, ambitionIndex, selection.read(), target?.let { it.read() }, RequirementImportance.valueOf(importance), reasonFr)

@Serializable private data class WPathCoverage(
    val requirement: WPathRequirement,
    val seal: String,
    val methodIds: List<String>,
    val reasonsFr: List<String>
)

private fun PathCoverage.wire() = WPathCoverage(requirement.wire(), seal.name, methodIds, reasonsFr)

private fun WPathCoverage.read() = PathCoverage(requirement.read(), PathSeal.valueOf(seal), methodIds, reasonsFr)

@Serializable private data class WPathMilestone(
    val id: String,
    val requirementIds: Set<String>,
    val criterionFr: String,
    val sources: List<WSourceRef>
)

private fun PathMilestone.wire() = WPathMilestone(id, requirementIds, criterionFr, sources.map { it.wire() })

private fun WPathMilestone.read() = PathMilestone(id, requirementIds, criterionFr, sources.map { it.read() })

@Serializable private data class WPathChapter(
    val id: String,
    val titleFr: String,
    val requirementIds: Set<String>,
    val entryCriteriaFr: List<String>,
    val exitCriteriaFr: List<String>,
    val conditional: Boolean
)

private fun PathChapter.wire() = WPathChapter(id, titleFr, requirementIds, entryCriteriaFr, exitCriteriaFr, conditional)

private fun WPathChapter.read() = PathChapter(id, titleFr, requirementIds, entryCriteriaFr, exitCriteriaFr, conditional)

@Serializable private data class WPathTimeEnvelope(
    val civilDay: String,
    val zoneId: String,
    val estimatedMinutes: Int,
    val declaredBudgetMinutes: Int?,
    val committedMinutes: Int
)

private fun PathTimeEnvelope.wire() = WPathTimeEnvelope(civilDay, zoneId, estimatedMinutes, declaredBudgetMinutes, committedMinutes)

private fun WPathTimeEnvelope.read() = PathTimeEnvelope(civilDay, zoneId, estimatedMinutes, declaredBudgetMinutes, committedMinutes)

@Serializable private data class WPathSessionCandidate(
    val id: String,
    val methodId: String,
    val methodVersion: String,
    val requirementIds: Set<String>,
    val plan: Plan,
    val startAt: Long?,
    val sources: List<WSourceRef>,
    val reasonsFr: List<String>,
    val constraintsFr: List<String>,
    val envelope: WPathTimeEnvelope?
)

private fun PathSessionCandidate.wire() = WPathSessionCandidate(id, methodId, methodVersion, requirementIds, plan, startAt, sources.map { it.wire() }, reasonsFr, constraintsFr, envelope?.let { it.wire() })

private fun WPathSessionCandidate.read() = PathSessionCandidate(id, methodId, methodVersion, requirementIds, plan, startAt, sources.map { it.read() }, reasonsFr, constraintsFr, envelope?.let { it.read() })

@Serializable private data class WAmbitionSpec(
    val phrase: String,
    val qualification: WQualification,
    val outcome: String?,
    val archetypes: List<String>,
    val disciplines: List<String>,
    val capacities: List<String>,
    val magnitudes: List<WMagnitude>,
    val target: WMagnitude?,
    val horizon: WHorizon?,
    val ambiguitiesFr: List<String>
)

private fun AmbitionSpec.wire() = WAmbitionSpec(phrase, qualification.wire(), outcome?.let { it.name }, archetypes, disciplines, capacities, magnitudes.map { it.wire() }, target?.let { it.wire() }, horizon?.let { it.wire() }, ambiguitiesFr)

private fun WAmbitionSpec.read() = AmbitionSpec(phrase, qualification.read(), outcome?.let { AmbitionOutcome.valueOf(it) }, archetypes, disciplines, capacities, magnitudes.map { it.read() }, target?.let { it.read() }, horizon?.let { it.read() }, ambiguitiesFr)

@Serializable private data class WQualification(
    val disposition: String,
    val category: String?,
    val reasonFr: String?
)

private fun Qualification.wire() = WQualification(disposition.name, category, reasonFr)

private fun WQualification.read() = Qualification(Qualification.Disposition.valueOf(disposition), category, reasonFr)

@Serializable private data class WMagnitude(
    val kind: String,
    val value: String,
    val unit: String,
    val raw: String
)

private fun Magnitude.wire() = WMagnitude(kind.name, value, unit, raw)

private fun WMagnitude.read() = Magnitude(Magnitude.Kind.valueOf(kind), value, unit, raw)

@Serializable private data class WHorizon(
    val text: String,
    val kind: String
)

private fun Horizon.wire() = WHorizon(text, kind.name)

private fun WHorizon.read() = Horizon(text, Horizon.Kind.valueOf(kind))

@Serializable private data class WCandidateCapacityReport(
    val at: Long,
    val zoneId: String,
    val canonicalRevision: String,
    val registryVersion: String,
    val states: List<WCandidateCapacityState>,
    val questions: List<WCapacityQuestion>,
    val deferredQuestions: List<WCapacityQuestion>,
    val measurements: List<WCapacityMeasurementProposal>,
    val restrictions: List<WSelfFinding>,
    val duplicates: List<WDuplicateRecord>,
    val limits: List<String>
)

private fun CandidateCapacityReport.wire() = WCandidateCapacityReport(at, zoneId, canonicalRevision, registryVersion, states.map { it.wire() }, questions.map { it.wire() }, deferredQuestions.map { it.wire() }, measurements.map { it.wire() }, restrictions.map { it.wire() }, duplicates.map { it.wire() }, limits)

private fun WCandidateCapacityReport.read() = CandidateCapacityReport(at, zoneId, canonicalRevision, registryVersion, states.map { it.read() }, questions.map { it.read() }, deferredQuestions.map { it.read() }, measurements.map { it.read() }, restrictions.map { it.read() }, duplicates.map { it.read() }, limits)

@Serializable private data class WCapacitySelection(
    val capacityId: String,
    val facets: Map<String, String>,
    val scopeId: String?,
    val metric: String?,
    val conditions: Map<String, String>
)

private fun CapacitySelection.wire() = WCapacitySelection(capacityId, facets, scopeId, metric, conditions)

private fun WCapacitySelection.read() = CapacitySelection(capacityId, facets, scopeId, metric, conditions)

@Serializable private data class WCapacityDatum(
    val metric: String,
    val value: Double,
    val unit: String
)

private fun CapacityDatum.wire() = WCapacityDatum(metric, value, unit)

private fun WCapacityDatum.read() = CapacityDatum(metric, value, unit)

@Serializable private data class WCapacityEvidence(
    val id: String,
    val capacityId: String,
    val facets: Map<String, String>,
    val scopeId: String?,
    val data: List<WCapacityDatum>,
    val nature: String,
    val sources: List<WSourceRef>,
    val conditions: Map<String, String>,
    val direct: Boolean,
    val limits: List<String>,
    val engine: String
)

private fun CapacityEvidence.wire() = WCapacityEvidence(id, capacityId, facets, scopeId, data.map { it.wire() }, nature.name, sources.map { it.wire() }, conditions, direct, limits, engine)

private fun WCapacityEvidence.read() = CapacityEvidence(id, capacityId, facets, scopeId, data.map { it.read() }, CapacityNature.valueOf(nature), sources.map { it.read() }, conditions, direct, limits, engine)

@Serializable private data class WCapacityEvidenceReading(
    val evidence: WCapacityEvidence,
    val comparison: String,
    val freshness: String,
    val ageMs: Long?,
    val reasons: List<String>
)

private fun CapacityEvidenceReading.wire() = WCapacityEvidenceReading(evidence.wire(), comparison.name, freshness.name, ageMs, reasons)

private fun WCapacityEvidenceReading.read() = CapacityEvidenceReading(evidence.read(), CapacityComparison.valueOf(comparison), CapacityFreshness.valueOf(freshness), ageMs, reasons)

@Serializable private data class WCandidateCapacityState(
    val selection: WCapacitySelection,
    val value: WCapacityDatum?,
    val nature: String,
    val observedAt: Long?,
    val validUntilExclusive: Long?,
    val freshness: String,
    val comparison: String,
    val sources: List<WSourceRef>,
    val evidence: List<WCapacityEvidenceReading>,
    val limits: List<String>,
    val absentReasons: List<String>,
    val explanationFr: String
)

private fun CandidateCapacityState.wire() = WCandidateCapacityState(selection.wire(), value?.let { it.wire() }, nature.name, observedAt, validUntilExclusive, freshness.name, comparison.name, sources.map { it.wire() }, evidence.map { it.wire() }, limits, absentReasons, explanationFr)

private fun WCandidateCapacityState.read() = CandidateCapacityState(selection.read(), value?.let { it.read() }, CapacityNature.valueOf(nature), observedAt, validUntilExclusive, CapacityFreshness.valueOf(freshness), CapacityComparison.valueOf(comparison), sources.map { it.read() }, evidence.map { it.read() }, limits, absentReasons, explanationFr)

@Serializable private data class WCapacityQuestion(
    val id: String,
    val selection: WCapacitySelection,
    val missingInformation: List<String>,
    val promptFr: String,
    val whyFr: String,
    val examinedEvidenceIds: List<String>,
    val possibleConsequenceFr: String,
    val rule: String,
    val priority: Int,
    val priorityReasonFr: String,
    val status: String,
    val answers: List<String>
)

private fun CapacityQuestion.wire() = WCapacityQuestion(id, selection.wire(), missingInformation, promptFr, whyFr, examinedEvidenceIds, possibleConsequenceFr, rule.name, priority, priorityReasonFr, status.name, answers.map { it.name })

private fun WCapacityQuestion.read() = CapacityQuestion(id, selection.read(), missingInformation, promptFr, whyFr, examinedEvidenceIds, possibleConsequenceFr, CapacityQuestionRule.valueOf(rule), priority, priorityReasonFr, CapacityQuestionStatus.valueOf(status), answers.map { CapacityAnswer.valueOf(it) })

@Serializable private data class WCapacityMeasurementProposal(
    val protocolId: String,
    val protocolVersion: String?,
    val selection: WCapacitySelection,
    val metric: String,
    val unit: String,
    val prerequisites: List<String>,
    val limits: List<String>,
    val provenance: String,
    val qualification: String,
    val status: String
)

private fun CapacityMeasurementProposal.wire() = WCapacityMeasurementProposal(protocolId, protocolVersion, selection.wire(), metric, unit, prerequisites, limits, provenance, qualification, status.name)

private fun WCapacityMeasurementProposal.read() = CapacityMeasurementProposal(protocolId, protocolVersion, selection.read(), metric, unit, prerequisites, limits, provenance, qualification, CapacityMeasureStatus.valueOf(status))

@Serializable private data class WSourceRef(
    val kind: String,
    val id: String,
    val revision: String?,
    val at: Long?
)

private fun SourceRef.wire() = WSourceRef(kind, id, revision, at)

private fun WSourceRef.read() = SourceRef(kind, id, revision, at)

@Serializable private data class WUsedValue(
    val code: String,
    val amount: Double?,
    val unit: String,
    val eventId: String?,
    val nature: String
)

private fun UsedValue.wire() = WUsedValue(code, amount, unit, eventId, nature.name)

private fun WUsedValue.read() = UsedValue(code, amount, unit, eventId, EpistemicNature.valueOf(nature))

@Serializable private data class WSampleQuality(
    val observations: Int,
    val comparable: Int,
    val coverage: String,
    val repetition: String,
    val freshness: String,
    val comparability: String,
    val coherence: String
)

private fun SampleQuality.wire() = WSampleQuality(observations, comparable, coverage.name, repetition.name, freshness.name, comparability.name, coherence.name)

private fun WSampleQuality.read() = SampleQuality(observations, comparable, CoverageLevel.valueOf(coverage), RepetitionLevel.valueOf(repetition), FreshnessLevel.valueOf(freshness), ComparabilityLevel.valueOf(comparability), CoherenceLevel.valueOf(coherence))

@Serializable private data class WSelfFinding(
    val id: String,
    val method: String,
    val subject: String,
    val periodFrom: Long,
    val periodUntil: Long,
    val zoneId: String,
    val values: List<WUsedValue>,
    val sources: List<WSourceRef>,
    val sample: WSampleQuality,
    val limits: List<String>,
    val status: String,
    val whyFr: String,
    val engine: String,
    val nature: String
)

private fun SelfFinding.wire() = WSelfFinding(id, method, subject, periodFrom, periodUntil, zoneId, values.map { it.wire() }, sources.map { it.wire() }, sample.wire(), limits, status.name, whyFr, engine, nature.name)

private fun WSelfFinding.read() = SelfFinding(id, method, subject, periodFrom, periodUntil, zoneId, values.map { it.read() }, sources.map { it.read() }, sample.read(), limits, EvidenceStatus.valueOf(status), whyFr, engine, EpistemicNature.valueOf(nature))

@Serializable private data class WDuplicateRecord(
    val keptId: String,
    val droppedIds: List<String>,
    val rule: String
)

private fun DuplicateRecord.wire() = WDuplicateRecord(keptId, droppedIds, rule)

private fun WDuplicateRecord.read() = DuplicateRecord(keptId, droppedIds, rule)

@Serializable private data class WHealthReadGrant(
    val granted: Boolean,
    val fromInclusive: Long?,
    val untilExclusive: Long?
)

private fun HealthReadGrant.wire() = WHealthReadGrant(granted, fromInclusive, untilExclusive)

private fun WHealthReadGrant.read() = HealthReadGrant(granted, fromInclusive, untilExclusive)

@Serializable private data class WInput(
    val activities: List<Activity>,
    val goals: List<Goal>,
    val pain: List<Pain>,
    val equipment: List<Equipment>,
    val settings: Settings,
    val decisions: List<Decision>,
    val declined: Boolean,
    val live: Boolean,
    val sessions: List<Session>
)

private fun Input.wire() = WInput(activities, goals, pain, equipment, settings, decisions, declined, live, sessions)

private fun WInput.read() = Input(activities, goals, pain, equipment, settings, decisions, declined, live, sessions)


@Serializable private data class WJournal(val input: WInput, val observations: List<Observation>,
    val tests: List<TestResult>, val engagements: List<SportEngagement>, val health: WHealthReadGrant,
    val admittedGuides: Set<String>?)

object HeldPathCodec {
    fun strip(entry: Entry): Entry = if (entry.kind == "goal") entry.copy(payload =
        Codec.json.encodeToString(Codec.json.decodeFromString<Goal>(entry.payload).copy(heldPath = null))) else entry

    fun capture(project: PathProject, before: SelfJournal, pack: Pack, at: Long,
        decision: HeldPathDecision): HeldAmbitionPath {
        val clean = before.input.copy(goals = before.input.goals.map { it.copy(heldPath = null) })
        val projectJson = Codec.json.encodeToJsonElement(project.wire()).jsonObject
        val journalJson = Codec.json.encodeToJsonElement(WJournal(clean.wire(), before.observations,
            before.tests, before.engagements, before.health.wire(), before.admittedGuides)).jsonObject
        val frozen = HeldAmbitionPath(1, AssistantGateway.digest(projectJson.toString().toByteArray(Charsets.UTF_8)),
            at, pack.version, AmbitionProtocols.packFingerprint(pack), projectJson, journalJson,
            before.entries.map { it.id }, project.canonicalRevision, decision)
        require(frozen.validShape()) { "Ce chemin dépasse le format durable pris en charge. Aucun chemin n’a été adopté." }
        require(readProject(frozen) == project) { "Le chemin ne peut pas être conservé exactement." }
        return frozen
    }

    /** Only technical reference IDs change after initial Goal creation, within its transaction.
     * The exact reviewed project, pack identity and decision remain byte-for-byte unchanged. */
    fun withReference(held: HeldAmbitionPath, before: SelfJournal): HeldAmbitionPath {
        readProject(held)
        val clean = before.input.copy(goals = before.input.goals.map { it.copy(heldPath = null) })
        val journalJson = Codec.json.encodeToJsonElement(WJournal(clean.wire(), before.observations,
            before.tests, before.engagements, before.health.wire(), before.admittedGuides)).jsonObject
        return held.copy(referenceJournal = journalJson, referenceEventIds = before.entries.map { it.id }).also {
            require(it.validShape()) { "Les faits du chemin dépassent le format durable pris en charge." }
        }
    }

    fun readProject(held: HeldAmbitionPath): PathProject {
        require(held.validShape()) { "Version ou taille du chemin conservé non prise en charge." }
        require(AssistantGateway.digest(held.project.toString().toByteArray(Charsets.UTF_8)) == held.snapshotId) {
            "L’intégrité du chemin conservé n’est pas vérifiable." }
        return Codec.json.decodeFromJsonElement<WPathProject>(held.project).read().also {
            require(it.canonicalRevision == held.sourceRevision && it.at <= held.adoptedAt)
            require(it.sessions.all { candidate -> candidate.plan.steps.isNotEmpty() })
        }
    }

    fun checkReferenceShape(held: HeldAmbitionPath) {
        require(held.validShape())
        val journal = Codec.json.decodeFromJsonElement<WJournal>(held.referenceJournal)
        require(journal.input.goals.all { it.heldPath == null }) { "Référence récursive interdite." }
        require(journal.input.goals.map { it.id }.distinct().size == journal.input.goals.size)
    }

    fun readBefore(held: HeldAmbitionPath, entries: List<Entry>): SelfJournal {
        readProject(held)
        require(entries.map { it.id }.toSet() == held.referenceEventIds.toSet() &&
            entries.size == held.referenceEventIds.size) { "Les faits historiques du chemin sont incomplets." }
        val journal = Codec.json.decodeFromJsonElement<WJournal>(held.referenceJournal)
        require(journal.input.goals.all { it.heldPath == null }) { "Référence récursive interdite." }
        val ordered = held.referenceEventIds.map { id -> strip(entries.single { it.id == id }) }
        val current = ordered.filterNot { it.deleted }
        require(ordered.map { it.kind to it.entity }.distinct().size == ordered.size)
        fun <T> values(kind: String, decode: (String) -> T) = current.filter { it.kind == kind }.map { decode(it.payload) }
        val input = journal.input.read()
        val goals = values("goal") { Codec.json.decodeFromString<Goal>(it) }
        val programs = values("goal_program") { Codec.json.decodeFromString<GoalProgram>(it) }
        require(input.goals == GoalPrograms.trainingGoals(programs, goals)) { "Objectifs historiques incohérents." }
        require(input.activities == values("activity") { Codec.json.decodeFromString<Activity>(it) }.filter(ActivityFacts::isTrainingInput))
        require(input.pain == values("pain") { Codec.json.decodeFromString<Pain>(it) })
        require(input.decisions == values("decision") { Codec.json.decodeFromString<Decision>(it) })
        require(input.sessions == values("session") { Codec.json.decodeFromString<Session>(it) })
        require(input.settings == (values("settings") { Codec.json.decodeFromString<Settings>(it) }.firstOrNull() ?: Settings()))
        require(journal.tests == values("test") { Codec.json.decodeFromString<TestResult>(it) })
        require(journal.observations == values("observation") { Codec.json.decodeFromString<Observation>(it) })
        require(journal.engagements == values("sport_engagement") { Codec.json.decodeFromString<SportEngagement>(it) })
        val benchmarks = values("benchmark") { Codec.json.decodeFromString<BenchmarkRun>(it) }
        require(!input.declined && input.live == (input.sessions.any { it.finished == null } || benchmarks.any { it.finished == null }))
        require(values("equipment") { Codec.json.decodeFromString<Equipment>(it) }.all { equipment ->
            input.equipment.singleOrNull { it.id == equipment.id }?.let { it == equipment } != false })
        return SelfJournal(input, journal.observations, journal.tests, ordered, journal.engagements,
            journal.health.read(), journal.admittedGuides)
    }
}

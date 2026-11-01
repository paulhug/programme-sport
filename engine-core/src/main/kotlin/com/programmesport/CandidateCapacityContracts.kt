package com.programmesport

import java.time.Clock
import java.time.ZoneId

/** C3 candidate only. Not a runtime registry, solver dispatch or second self model. */
enum class CapacityNature { MEASUREMENT, ESTIMATION, DECLARATION, UNKNOWN }
enum class CapacityComparison { EXACT, DIFFERENT, UNRESOLVED }
enum class CapacityFreshness { CURRENT_BY_RULE, HISTORICAL_BY_RULE, POLICY_UNDECIDED }

data class CapacitySelection(
    val capacityId: String,
    val facets: Map<String, String> = emptyMap(),
    val scopeId: String? = null,
    /** Exact observable requested, never an implicit physiological conversion. */
    val metric: String? = null,
    val conditions: Map<String, String> = emptyMap(),
)

data class CapacityDatum(val metric: String, val value: Double, val unit: String)

data class CapacityEvidence(
    val id: String,
    val capacityId: String,
    val facets: Map<String, String>,
    val scopeId: String?,
    val data: List<CapacityDatum>,
    val nature: CapacityNature,
    val sources: List<SourceRef>,
    val conditions: Map<String, String>,
    /** True only for an exact observable, never for a C0 transfer or proxy link. */
    val direct: Boolean,
    val limits: List<String>,
    val engine: String,
)

data class CapacityEvidenceReading(
    val evidence: CapacityEvidence,
    val comparison: CapacityComparison,
    val freshness: CapacityFreshness,
    val ageMs: Long?,
    val reasons: List<String>,
)

data class CandidateCapacityState(
    val selection: CapacitySelection,
    val value: CapacityDatum?,
    val nature: CapacityNature,
    val observedAt: Long?,
    /** No validity end is fabricated when policy is undecided. */
    val validUntilExclusive: Long?,
    val freshness: CapacityFreshness,
    val comparison: CapacityComparison,
    val sources: List<SourceRef>,
    val evidence: List<CapacityEvidenceReading>,
    val limits: List<String>,
    val absentReasons: List<String>,
    val explanationFr: String,
)

/** Optional product decision, passed explicitly; the shipped C0 has no such rule. */
data class CapacityValidityRule(val id: String, val maximumAgeMs: Long, val authority: String) {
    init { require(id.isNotBlank() && maximumAgeMs > 0 && authority.isNotBlank()) }
}

data class CapacityReadWindow(val fromInclusive: Long, val untilExclusive: Long, val maxRecords: Int = 50_000) {
    init { require(fromInclusive < untilExclusive && maxRecords in 1..100_000) }
}

/** Host must execute read on its worker executor, then discard on canonical/privacy revision. */
data class CapacityReadContext(
    val clock: Clock,
    val zone: ZoneId,
    val window: CapacityReadWindow,
    val canonicalRevision: String,
    val excludedSourceIds: Set<String> = emptySet(),
    val validityRules: Map<String, CapacityValidityRule> = emptyMap(),
    val maxEvidencePerCapacity: Int = 256,
) {
    init { require(canonicalRevision.isNotBlank() && maxEvidencePerCapacity in 1..10_000) }
}

enum class CapacityQuestionRule { RESOLVE_CONFLICT, CLARIFY_COMPARISON, PATH_REQUIRES_C4 }
enum class CapacityQuestionStatus { USEFUL, DEFERRED }
enum class CapacityAnswer { ANSWERED, I_DO_NOT_KNOW, MEASURE_INSTEAD }

data class CapacityQuestion(
    val id: String,
    val selection: CapacitySelection,
    val missingInformation: List<String>,
    val promptFr: String,
    val whyFr: String,
    val examinedEvidenceIds: List<String>,
    val possibleConsequenceFr: String,
    val rule: CapacityQuestionRule,
    val priority: Int,
    val priorityReasonFr: String,
    val status: CapacityQuestionStatus,
    val answers: List<CapacityAnswer>,
)

data class CapacityAnswerReading(
    val questionId: String,
    val answer: CapacityAnswer,
    val outcome: String,
    val explanationFr: String,
    val pathEffect: CapacityQuestionStatus = CapacityQuestionStatus.DEFERRED,
)

enum class CapacityMeasureStatus { CLOSED_SCOPE, UNQUALIFIED, PREREQUISITES_UNMET, CANDIDATE_ONLY }

data class CapacityMeasurementProposal(
    val protocolId: String,
    val protocolVersion: String?,
    val selection: CapacitySelection,
    val metric: String,
    val unit: String,
    val prerequisites: List<String>,
    val limits: List<String>,
    val provenance: String,
    val qualification: String,
    val status: CapacityMeasureStatus,
)

data class CandidateCapacityReport(
    val at: Long,
    val zoneId: String,
    val canonicalRevision: String,
    val registryVersion: String,
    val states: List<CandidateCapacityState>,
    val questions: List<CapacityQuestion>,
    val deferredQuestions: List<CapacityQuestion>,
    val measurements: List<CapacityMeasurementProposal>,
    val restrictions: List<SelfFinding>,
    val duplicates: List<DuplicateRecord>,
    val limits: List<String>,
) {
    val runtimeEnabled: Boolean get() = false
    val dispatchEnabled: Boolean get() = false
    val writes: Boolean get() = false
}

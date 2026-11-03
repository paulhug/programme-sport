package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionSpec
import com.programmesport.chemin.Magnitude

/** Read-only handoff between C2, C3 and C4; no adoption, persistence or invented journal fact. */
data class PathFacts(val pack: Pack, val journal: SelfJournal, val at: Long, val canonicalRevision: String,
    val understandingConfirmed: Boolean,
    /** Fresh caller context only; no Health read, implicit grant or durable payload. */
    val practiceRuntime: com.programmesport.chemin.c5.D37PracticeRuntime? = null,
    /** Present only after the canonical Assistant authorization projection. Never a persisted grant. */
    val assistantHealthAuthorized: Boolean? = null) {
    init { require(canonicalRevision.isNotBlank()) }
    companion object {
        fun authorized(pack: Pack, heads: List<Entry>, at: Long, healthAllowed: Boolean): PathFacts =
            AssistantPathFacts.fromEntries(pack, heads, at, healthAllowed)
    }
}

enum class RequirementImportance { DETERMINING, IMPORTANT, USEFUL }
data class PathRequirement(val id: String, val ambitionIndex: Int, val selection: CapacitySelection,
    val target: Magnitude?, val importance: RequirementImportance, val reasonFr: String)

enum class PathSeal { BUILT, ADAPTED, ACCOMPANIED, OUT_OF_SCOPE, REFUSED }
enum class MethodSupport { QUALIFIED_SCOPED, PROXY, UNSUPPORTED }
enum class MethodBasis { TEST, CANONICAL_DECLARATION }
enum class CanonicalDeclarationKind { AMBITION_CONFIGURATION, AQUATIC_LESSON }

/** Admission is established by PathMethods from Claude's decisions and named protocol tests. */
data class PathMethod(val id: String, val version: String, val solverId: String,
    val selection: CapacitySelection, val protocolIds: Set<String>, val support: MethodSupport,
    val namedTests: List<String>, val authority: String, val limitsFr: List<String>,
    val basis: MethodBasis = MethodBasis.TEST,
    val declarationKind: CanonicalDeclarationKind? = null)

data class MethodOffer(val requirementIds: Set<String>, val method: PathMethod?, val seal: PathSeal,
    val plans: List<Plan>, val goal: Goal?, val sources: List<SourceRef>,
    val blockersFr: List<String>, val measurementsFr: List<String>,
    val declarationCriteriaFr: List<String> = emptyList(),
    val measurementProtocolIds: Set<String> = emptySet(),
    /** Exact prescribed bag mass, independent of strength Step.load; null remains unknown. */
    val carriedKg: Double? = null)

data class PathCoverage(val requirement: PathRequirement, val seal: PathSeal, val methodIds: List<String>,
    val reasonsFr: List<String>)
data class PathMilestone(val id: String, val requirementIds: Set<String>, val criterionFr: String,
    val sources: List<SourceRef>)
data class PathChapter(val id: String, val titleFr: String, val requirementIds: Set<String>,
    val entryCriteriaFr: List<String>, val exitCriteriaFr: List<String>, val conditional: Boolean)

/** A missing date is an option awaiting a known admissible slot, never an invented appointment. */
data class PathTimeEnvelope(val civilDay: String, val zoneId: String, val estimatedMinutes: Int,
    val declaredBudgetMinutes: Int?, val committedMinutes: Int)

data class PathSessionCandidate(val id: String, val methodId: String, val methodVersion: String,
    val requirementIds: Set<String>, val plan: Plan, val startAt: Long?, val sources: List<SourceRef>,
    val reasonsFr: List<String>, val constraintsFr: List<String>, val envelope: PathTimeEnvelope? = null,
    /** Preserved in the adopted snapshot and P4 review without rereading later declarations. */
    val carriedKg: Double? = null)

data class PathProject(val ambitions: List<AmbitionSpec>, val at: Long, val canonicalRevision: String,
    val requirements: List<PathRequirement>, val capacities: CandidateCapacityReport,
    val coverage: List<PathCoverage>, val seal: PathSeal, val chapters: List<PathChapter>,
    val milestones: List<PathMilestone>, val sessions: List<PathSessionCandidate>,
    val reasonsFr: List<String>, val unknownsFr: List<String>, val limitsFr: List<String>,
    val measurementProtocolIds: Set<String> = emptySet()) {
    val writes: Boolean get() = false
}

package proposal.lechemin.c0

/**
 * C0 contract proposal. This directory is outside every Gradle source set.
 * No implementation, registration, current-engine invocation or journal access is supplied.
 * Claude must review the ontology shape before any definitive integration.
 */
data class CapacityId(val value: String)
data class ScopeId(val value: String)
data class CapacityRequirement(val capacity: CapacityId, val facets: Map<String, String>, val scope: ScopeId)
enum class ScopeStatus { PROPOSED, APPROVED_BY_CLAUDE }
data class ScopeRelation(val target: ScopeId, val status: ScopeStatus, val justification: String, val limitation: String)
data class ScopeDescriptor(
    val id: ScopeId, val capacity: CapacityId, val facets: Map<String, String>,
    val definition: String, val conditions: Map<String, String?>,
    val protocols: Set<String>, val associatedProtocols: Set<String>, val status: ScopeStatus,
    val contains: List<ScopeRelation>, val adaptsTo: List<ScopeRelation>,
)
data class NamedScopeTest(
    val path: String, val name: String, val bodySha256: String,
    val requirement: CapacityRequirement, val protocols: Set<String>, val relevance: String,
)
data class SolverId(val value: String)

enum class SupportKind { QUALIFIED_SCOPED, PROXY, STRUCTURAL, UNSUPPORTED }
enum class OwnerRole {
    GENERATOR, SPECIALIZED_GENERATOR, PEDAGOGICAL_GENERATOR, PREPARER,
    COMPOSER, NORMALIZER, CALIBRATOR, SAFETY_GATE, SCHEDULER, PHASER,
    FEASIBILITY_READER, SIMULATOR, ASSESSMENT, PEDAGOGICAL_READER,
}

data class ExistingEntryPoint(
    val repositoryPath: String,
    val symbol: String,
    val entryPoint: String,
    val sourceRevision: String,
    val sourceSha256: String,
)

/** A legacy code reference is not silently promoted to a sourced C5 Method. */
sealed interface MethodReference {
    data class LegacyCode(val owner: ExistingEntryPoint) : MethodReference
    data class FutureVersionedMethod(val methodId: String, val version: String) : MethodReference
}

data class ScopedSupport(
    val capacity: CapacityId,
    val scope: ScopeId,
    val kind: SupportKind,
    val limitations: List<String>,
    val facets: Map<String, String> = emptyMap(),
    val qualificationTests: List<NamedScopeTest> = emptyList(),
)

data class SolverDescriptor(
    val id: SolverId,
    val owner: ExistingEntryPoint,
    val role: OwnerRole,
    val supports: List<ScopedSupport>,
    val requiredEvidenceKeys: Set<String>,
    val qualificationReferences: List<String>,
    val method: MethodReference?,
) {
    val countsAsMethod: Boolean get() = role in setOf(
        OwnerRole.GENERATOR, OwnerRole.SPECIALIZED_GENERATOR, OwnerRole.PEDAGOGICAL_GENERATOR)
}

/** Metadata lookup only; this is neither a dispatcher nor a replacement for Coach. */
interface ProposedSolverRegistry {
    val runtimeEnabled: Boolean get() = false
    val dispatchEnabled: Boolean get() = false
    val ontologyVersion: String
    fun descriptors(): List<SolverDescriptor>
    fun scopes(): List<ScopeDescriptor>
    fun candidates(requirement: CapacityRequirement): List<SolverDescriptor>
}

data class SupportAssessment(
    val kind: SupportKind,
    val missingEvidenceKeys: Set<String>,
    val reasons: List<String>,
)

/**
 * Future C4 adapter boundary, deliberately without implementation.
 * Request/Facts must reuse the existing typed facts and provenance; Proposal remains read-only.
 * A proposal can only become a journal change through the existing reviewed P4 transaction.
 * No new dose, model output, Goal field, AmbitionSpec or safety gate is introduced by C0.
 */
interface FutureCapacitySolver<Request, Facts, Proposal> {
    val descriptor: SolverDescriptor
    fun support(request: Request, facts: Facts): SupportAssessment
    fun propose(request: Request, facts: Facts): Proposal
}

package proposal.lechemin.c0

/**
 * C0 contract proposal. This directory is outside every Gradle source set.
 * No implementation, registration, current-engine invocation or journal access is supplied.
 * Claude must review the ontology shape before any definitive integration.
 */
data class CapacityId(val value: String)
data class ScopeId(val value: String)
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
)

data class SolverDescriptor(
    val id: SolverId,
    val owner: ExistingEntryPoint,
    val role: OwnerRole,
    val supports: List<ScopedSupport>,
    val requiredEvidenceKeys: Set<String>,
    val qualificationReferences: List<String>,
    val method: MethodReference?,
)

/** Metadata lookup only; this is neither a dispatcher nor a replacement for Coach. */
interface ProposedSolverRegistry {
    val ontologyVersion: String
    fun descriptors(): List<SolverDescriptor>
    fun candidates(capacity: CapacityId, scope: ScopeId): List<SolverDescriptor>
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

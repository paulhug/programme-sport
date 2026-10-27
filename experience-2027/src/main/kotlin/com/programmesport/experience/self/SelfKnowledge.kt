package com.programmesport.experience.self

import com.programmesport.experience.copilot.SelfNode
import java.time.LocalDate

enum class SelfKnowledgeNature(val labelFr: String) {
    MEASURED("Mesuré"),
    DECLARED("Déclaré"),
    ESTIMATED("Estimé"),
    INFERRED("Déduit"),
}

enum class SelfKnowledgeConfidence(val labelFr: String) {
    SUPPORTED("étayée"),
    CONDITIONAL_TREND("tendance à confirmer"),
    HYPOTHESIS("hypothèse"),
    INSUFFICIENT("données insuffisantes"),
}

data class SelfBeliefEvidence(val labelFr: String, val node: SelfNode)

data class SelfBeliefFinding(
    val id: String,
    val statementFr: String,
    val nature: SelfKnowledgeNature,
    val confidence: SelfKnowledgeConfidence,
    val evidence: List<SelfBeliefEvidence>,
    val reviewedOn: LocalDate,
)

enum class SelfProposalStatus(val labelFr: String) {
    PROPOSED("Proposée"),
    REFUSED("Refusée"),
    VALIDATED("Validée"),
}

data class SelfProposalFinding(
    val id: String,
    val statementFr: String,
    val status: SelfProposalStatus,
    val executed: Boolean,
)

data class SelfKnowledgeLine(
    val id: String,
    val statementFr: String,
    val nature: SelfKnowledgeNature,
    val confidence: SelfKnowledgeConfidence,
    val evidence: List<SelfBeliefEvidence>,
    val reviewedOn: LocalDate,
)

data class SelfProposalLine(
    val id: String,
    val statementFr: String,
    val status: SelfProposalStatus,
)

data class SelfKnowledgePresentation(
    val beliefs: List<SelfKnowledgeLine>,
    val proposals: List<SelfProposalLine>,
    val emptyReasonFr: String?,
)

object SelfKnowledge {
    /** `assistantHealthAccess` must come from the existing Assistant health-access setting. */
    fun present(
        findings: List<SelfBeliefFinding>,
        proposals: List<SelfProposalFinding>,
        emptyReasonFr: String,
        assistantHealthAccess: Boolean = false,
    ): SelfKnowledgePresentation {
        val beliefs = findings.mapNotNull { finding ->
            val statement = finding.statementFr.trim()
            val evidence = finding.evidence.filter { it.labelFr.isNotBlank() }
            val usesHealth = evidence.any { it.node is SelfNode.HealthMetric }
            if (statement.isEmpty() || evidence.isEmpty() || (usesHealth && !assistantHealthAccess)) null
            else SelfKnowledgeLine(
                finding.id,
                statement,
                finding.nature,
                finding.confidence,
                evidence,
                finding.reviewedOn,
            )
        }
        val actions = proposals.mapNotNull { proposal ->
            proposal.statementFr.trim().takeIf { it.isNotEmpty() && !proposal.executed }?.let {
                SelfProposalLine(proposal.id, it, proposal.status)
            }
        }
        return SelfKnowledgePresentation(
            beliefs = beliefs,
            proposals = actions,
            emptyReasonFr = emptyReasonFr.takeIf { beliefs.isEmpty() },
        )
    }

    fun empty(reasonFr: String) = SelfKnowledgePresentation(emptyList(), emptyList(), reasonFr)
}

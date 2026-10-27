package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Miroir, sans Android, de la surface « Ce que je sais » de la PR #207
 * (`3de621ee5ac8171fd765c02c86a8ad5929c5c6b7`, `experience-2027/.../SelfKnowledge.kt`).
 * Ces types ne sont pas sur cette base. Codex branche ici, pas dans une seconde interface.
 *
 * Correspondance champ à champ, documentée par [SelfKnowledgeCorrespondence].
 * Le moteur propose. Il n'écrit pas le journal et n'applique pas une contestation.
 */
enum class SelfKnowledgeNatureMirror(val labelFr: String, val source: String) {
    MEASURED("Mesuré", "SelfKnowledgeNature.MEASURED"),
    DECLARED("Déclaré", "SelfKnowledgeNature.DECLARED"),
    ESTIMATED("Estimé", "SelfKnowledgeNature.ESTIMATED"),
    INFERRED("Déduit", "SelfKnowledgeNature.INFERRED"),
}

enum class SelfKnowledgeConfidenceMirror(val labelFr: String, val source: String) {
    SUPPORTED("étayée", "SelfKnowledgeConfidence.SUPPORTED"),
    CONDITIONAL_TREND("tendance à confirmer", "SelfKnowledgeConfidence.CONDITIONAL_TREND"),
    HYPOTHESIS("hypothèse", "SelfKnowledgeConfidence.HYPOTHESIS"),
    INSUFFICIENT("données insuffisantes", "SelfKnowledgeConfidence.INSUFFICIENT"),
}

enum class SelfProposalStatusMirror(val labelFr: String, val source: String) {
    PROPOSED("Proposée", "SelfProposalStatus.PROPOSED"),
    REFUSED("Refusée", "SelfProposalStatus.REFUSED"),
    VALIDATED("Validée", "SelfProposalStatus.VALIDATED"),
}

/** Même clé que `SelfNode` de #207. Codex traduit la clé vers le type scellé de l'expérience. */
data class SelfNodeMirror(val key: String) {
    companion object {
        fun goal(id: String) = SelfNodeMirror("goal:$id")
        fun session(id: String) = SelfNodeMirror("session:$id")
        fun exercise(id: String) = SelfNodeMirror("exercise:$id")
        fun setRecord(sessionId: String, setId: String) = SelfNodeMirror("set:$sessionId/$setId")
        fun activity(id: String) = SelfNodeMirror("activity:$id")
        fun test(id: String) = SelfNodeMirror("test:$id")
        fun health(metric: String, labelFr: String) = SelfNodeMirror("health:$metric|$labelFr")
        fun period(from: LocalDate, until: LocalDate) = SelfNodeMirror("period:$from/$until")
    }
}

data class SelfBeliefEvidenceMirror(val labelFr: String, val node: SelfNodeMirror)

data class SelfKnowledgeBelief(
    val id: String,
    val statementFr: String,
    val nature: SelfKnowledgeNatureMirror,
    val confidence: SelfKnowledgeConfidenceMirror,
    val evidence: List<SelfBeliefEvidenceMirror>,
    val reviewedOn: LocalDate,
    /** Hors `SelfKnowledgeLine` de #207 : Codex peut l'afficher à côté de la croyance. */
    val contradictionsFr: List<String>,
)

data class SelfProposalMirror(
    val id: String,
    val statementFr: String,
    val status: SelfProposalStatusMirror,
    val executed: Boolean,
)

data class SelfKnowledgeView(
    val beliefs: List<SelfKnowledgeBelief>,
    val proposals: List<SelfProposalMirror>,
    val emptyReasonFr: String?,
)

/**
 * Intention de contestation. Elle est transmise à P4. Le moteur ne l'applique pas.
 * `capability` reprend le nom préparé par l'écran #207 (`correct_self_belief`).
 */
data class ContestationIntent(
    val beliefId: String,
    val statementFr: String,
    val capability: String,
    val executes: Boolean,
    val authority: String,
    val keptFr: String,
)

object SelfKnowledgeCorrespondence {
    const val SOURCE_COMMIT = "3de621ee5ac8171fd765c02c86a8ad5929c5c6b7"
    const val SOURCE_FILE = "experience-2027/src/main/kotlin/com/programmesport/experience/self/SelfKnowledge.kt"

    /** Champ #207 → champ du miroir. */
    val fields: List<Pair<String, String>> = listOf(
        "SelfKnowledgeLine.id" to "SelfKnowledgeBelief.id",
        "SelfKnowledgeLine.statementFr" to "SelfKnowledgeBelief.statementFr",
        "SelfKnowledgeLine.nature" to "SelfKnowledgeBelief.nature",
        "SelfKnowledgeLine.confidence" to "SelfKnowledgeBelief.confidence",
        "SelfKnowledgeLine.evidence" to "SelfKnowledgeBelief.evidence",
        "SelfKnowledgeLine.reviewedOn" to "SelfKnowledgeBelief.reviewedOn",
        "SelfBeliefEvidence.labelFr" to "SelfBeliefEvidenceMirror.labelFr",
        "SelfBeliefEvidence.node" to "SelfBeliefEvidenceMirror.node",
        "SelfProposalLine.id" to "SelfProposalMirror.id",
        "SelfProposalLine.statementFr" to "SelfProposalMirror.statementFr",
        "SelfProposalLine.status" to "SelfProposalMirror.status",
        "SelfKnowledgePresentation.beliefs" to "SelfKnowledgeView.beliefs",
        "SelfKnowledgePresentation.proposals" to "SelfKnowledgeView.proposals",
        "SelfKnowledgePresentation.emptyReasonFr" to "SelfKnowledgeView.emptyReasonFr",
        "SelfProposalFinding.executed" to "SelfProposalMirror.executed",
    )

    val nodeKeys: List<Pair<String, String>> = listOf(
        "SelfNode.Goal" to "goal:{id}",
        "SelfNode.Session" to "session:{id}",
        "SelfNode.Exercise" to "exercise:{id}",
        "SelfNode.SetRecord" to "set:{sessionId}/{setId}",
        "SelfNode.Activity" to "activity:{id}",
        "SelfNode.Test" to "test:{id}",
        "SelfNode.HealthMetric" to "health:{metric}|{labelFr}",
        "SelfNode.Period" to "period:{from}/{until}",
    )
}

object SelfKnowledgeSurface {
    /**
     * Confiance en mots, sans score.
     * CONSTAT frais et comparable → étayée.
     * TENDANCE_CONDITIONNELLE → tendance à confirmer.
     * HYPOTHÈSE → hypothèse.
     * INSUFFISANT, ou constat sans fraîcheur → données insuffisantes.
     * ESTIMATION n'est produite que si une valeur a déjà cette nature. Aucune méthode d'estimation n'est ajoutée ici.
     */
    fun project(report: SelfReport, assistantHealthAccess: Boolean, emptyReasonFr: String): SelfKnowledgeView {
        val zone = runCatching { ZoneId.of(report.zoneId) }.getOrDefault(ZoneId.of("UTC"))
        val contradictions = report.contracts.contradictions.associateBy { it.findingId }
        val beliefs = report.findings.mapNotNull { finding ->
            val statement = finding.whyFr.trim()
            val evidence = evidenceOf(finding, zone)
            val usesHealth = evidence.any { it.node.key.startsWith("health:") }
            if (statement.isEmpty() || evidence.isEmpty() || (usesHealth && !assistantHealthAccess)) null
            else SelfKnowledgeBelief(
                id = finding.id,
                statementFr = statement,
                nature = natureOf(finding),
                confidence = confidenceOf(finding),
                evidence = evidence,
                reviewedOn = reviewedOn(finding, report, zone),
                contradictionsFr = contradictions[finding.id]?.whyFr?.let { listOf(it) }.orEmpty(),
            )
        }
        val proposals = report.suggestions.filter { !it.executes && it.motiveFr.isNotBlank() }.map { suggestion ->
            SelfProposalMirror(suggestion.id, suggestion.motiveFr.trim(), SelfProposalStatusMirror.PROPOSED, executed = false)
        }
        return SelfKnowledgeView(
            beliefs = beliefs,
            proposals = proposals,
            emptyReasonFr = emptyReasonFr.takeIf { beliefs.isEmpty() },
        )
    }

    fun contest(belief: SelfKnowledgeBelief): ContestationIntent = ContestationIntent(
        beliefId = belief.id,
        statementFr = belief.statementFr,
        capability = "correct_self_belief",
        executes = false,
        authority = "Codex-P4",
        keptFr = "Aucune autre donnée ne change. La contestation n'est pas appliquée par le moteur.",
    )

    private fun natureOf(finding: SelfFinding): SelfKnowledgeNatureMirror = when (finding.nature) {
        EpistemicNature.MEASUREMENT -> SelfKnowledgeNatureMirror.MEASURED
        EpistemicNature.DECLARATION -> SelfKnowledgeNatureMirror.DECLARED
        EpistemicNature.ESTIMATION -> SelfKnowledgeNatureMirror.ESTIMATED
        EpistemicNature.DEDUCTION -> SelfKnowledgeNatureMirror.INFERRED
    }

    private fun confidenceOf(finding: SelfFinding): SelfKnowledgeConfidenceMirror = when (finding.status) {
        EvidenceStatus.CONSTAT ->
            if (finding.sample.freshness == FreshnessLevel.FRESH && finding.sample.comparable >= SelfCriteria.CONSTAT_MIN_COMPARABLE)
                SelfKnowledgeConfidenceMirror.SUPPORTED
            else SelfKnowledgeConfidenceMirror.INSUFFICIENT
        EvidenceStatus.TENDANCE_CONDITIONNELLE -> SelfKnowledgeConfidenceMirror.CONDITIONAL_TREND
        EvidenceStatus.HYPOTHESE -> SelfKnowledgeConfidenceMirror.HYPOTHESIS
        EvidenceStatus.INSUFFISANT -> SelfKnowledgeConfidenceMirror.INSUFFICIENT
    }

    private fun evidenceOf(finding: SelfFinding, zone: ZoneId): List<SelfBeliefEvidenceMirror> {
        val activities = finding.sources.filter { it.kind == "activity" }.map { it.id }
        return finding.sources.mapNotNull { source ->
            val node = when (source.kind) {
                "activity" -> SelfNodeMirror.activity(source.id)
                "session" -> SelfNodeMirror.session(source.id)
                "exercise" -> SelfNodeMirror.exercise(source.id)
                "set" -> activities.singleOrNull()?.let { SelfNodeMirror.setRecord(it, source.id) }
                "test" -> SelfNodeMirror.test(source.id)
                "goal" -> SelfNodeMirror.goal(source.id)
                "observation" -> if (finding.method == "HEALTH_OBSERVATION" || finding.method == "SLEEP_RECORDED") {
                    val metric = finding.values.firstOrNull { it.eventId == source.id }?.code ?: source.id
                    SelfNodeMirror.health(metric, metric)
                } else null
                "pain", "settings" -> {
                    val from = Instant.ofEpochMilli(source.at ?: finding.periodFrom).atZone(zone).toLocalDate()
                    val until = Instant.ofEpochMilli(finding.periodUntil).atZone(zone).toLocalDate().plusDays(1)
                    SelfNodeMirror.period(from, until)
                }
                else -> null
            }
            node?.let { SelfBeliefEvidenceMirror(source.kind, it) }
        }.filter { it.labelFr.isNotBlank() }
    }

    private fun reviewedOn(finding: SelfFinding, report: SelfReport, zone: ZoneId): LocalDate {
        val dated = finding.sources.mapNotNull { it.at }.maxOrNull() ?: report.at
        return Instant.ofEpochMilli(dated).atZone(zone).toLocalDate()
    }
}

package com.programmesport.experience.ambition

import com.programmesport.HeldPathDecision
import com.programmesport.HeldPathSourceRef
import com.programmesport.PathDecision
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AmbitionPathDecisionKind(val labelFr: String) {
    ADOPTED("Chemin adopté"), REVISED("Chemin révisé"), KEPT("Chemin conservé"), RECONFIRMED("Même chemin relu")
}

/** A canonical decision, separate from sporting events: no duration, distance or completion count. */
data class AmbitionPathDecisionScene(val goalId: String, val goalTitleFr: String, val eventRevision: String,
    val decisionId: String, val at: Long, val day: LocalDate, val atFr: String,
    val kind: AmbitionPathDecisionKind, val detailFr: String, val sources: List<HeldPathSourceRef>) {
    val key: String get() = "path-decision:$goalId:$decisionId"
}

data class AmbitionPathNoticeScene(val goalId: String, val goalTitleFr: String, val proposalId: String,
    val canonicalRevision: String, val safetyHold: Boolean, val messageFr: String,
    val sources: List<HeldPathSourceRef>)

data class AmbitionPathFeedError(val goalId: String, val messageFr: String)

data class AmbitionPathFeedScene(val events: List<AmbitionPathDecisionScene> = emptyList(),
    val notices: List<AmbitionPathNoticeScene> = emptyList(), val unavailable: List<AmbitionPathFeedError> = emptyList()) {
    val writes: Boolean get() = false
}

/** Input is the current surviving canonical history, in supersedes order, never a concatenation of refreshes. */
data class AmbitionPathDecisionFact(val eventRevision: String, val recordedAt: Long, val decision: HeldPathDecision)

object AmbitionPathFeedScenes {
    fun decisions(goalId: String, titleFr: String, history: List<AmbitionPathDecisionFact>, zone: ZoneId): List<AmbitionPathDecisionScene> {
        require(goalId.isNotBlank() && history.all { it.eventRevision.isNotBlank() && it.recordedAt >= 0 && it.decision.validShape() })
        val unique = history.distinctBy { it.decision.id }
        require(unique.size == history.size) { "La lecture canonique doit avoir retiré les décisions répétées ou annulées." }
        var adopted = false
        return unique.map { fact ->
            val kind = when (fact.decision.decision) {
                PathDecision.ADOPT -> if (adopted) AmbitionPathDecisionKind.REVISED else AmbitionPathDecisionKind.ADOPTED
                PathDecision.KEEP_CURRENT -> AmbitionPathDecisionKind.KEPT
                PathDecision.RECONFIRM_CURRENT -> AmbitionPathDecisionKind.RECONFIRMED
            }
            if (fact.decision.decision == PathDecision.ADOPT) adopted = true
            require(adopted) { "Une conservation ou relecture nécessite une adoption canonique antérieure." }
            val at = Instant.ofEpochMilli(fact.recordedAt).atZone(zone)
            AmbitionPathDecisionScene(goalId, titleFr, fact.eventRevision, fact.decision.id, fact.recordedAt,
                at.toLocalDate(), at.format(DateTimeFormatter.ofPattern("d MMM uuuu · HH:mm", Locale.FRENCH)), kind,
                when (kind) {
                    AmbitionPathDecisionKind.ADOPTED -> "Document conditionnel adopté après validation. Aucune séance placée."
                    AmbitionPathDecisionKind.REVISED -> "Nouveau document de chemin adopté après validation. Aucune séance placée ou modifiée."
                    AmbitionPathDecisionKind.KEPT -> "Proposition refusée ; le document adopté est conservé. Les restrictions actuelles restent applicables."
                    AmbitionPathDecisionKind.RECONFIRMED -> "Contenu inchangé confirmé avec les faits relus. Aucune progression déduite."
                }, fact.decision.refs)
        }
    }
}

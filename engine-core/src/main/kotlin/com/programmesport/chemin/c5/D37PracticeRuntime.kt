package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.PathFacts

/** Ephemeral, caller-supplied protection context. Never persisted as a Health observation or a grant. */
data class D37PracticeRuntime(
    val livePrivacyRevision: String,
    val checkedAt: Long,
    val mode: Mode,
    val classifierId: String? = null,
    val origin: SourceRef? = null,
    val sleep: D37ShortSleepSignal? = null,
) {
    enum class Mode { NOT_READ, AUTHORIZED_CLASSIFICATION }
    fun refusal(facts: PathFacts): String? {
        if (livePrivacyRevision.isBlank() || checkedAt !in 0..facts.at || facts.at - checkedAt > com.programmesport.chemin.c6.AmbitionAdoption.REVIEW_MILLIS)
            return "Les protections doivent être relues avant de préparer cette pratique."
        if (mode == Mode.NOT_READ) return if (sleep != null || origin != null || classifierId != null)
            "Un sommeil non lu reste inconnu ; aucune classification n'est admise." else null
        val signal = sleep ?: return "La classification autorisée du sommeil n'est plus disponible."
        if (classifierId.isNullOrBlank() || origin?.id.isNullOrBlank() || origin?.kind.isNullOrBlank() ||
            origin?.at != signal.at || !signal.alreadyRead || signal.at !in 0..facts.at ||
            !HealthGate.admits(facts.journal.input.settings, facts.journal.health, signal.at))
            return "L'autorisation ou la source du sommeil a changé : relis les protections."
        return null
    }

    /** Stable identity of the authorized context, not the check clock. A revocation changes replay identity. */
    fun source(facts: PathFacts): SourceRef? {
        if (refusal(facts) != null) return null
        val privacy = facts.journal.health
        val identity = listOf(livePrivacyRevision, mode.name, classifierId.orEmpty(), origin?.kind.orEmpty(),
            origin?.id.orEmpty(), origin?.revision.orEmpty(), origin?.at?.toString().orEmpty(),
            facts.journal.input.settings.assistantHealthAccess.toString(), privacy.granted.toString(),
            privacy.fromInclusive?.toString().orEmpty(), privacy.untilExclusive?.toString().orEmpty()).joinToString("\u0000")
        return SourceRef("practice_runtime", AssistantGateway.digest(identity.toByteArray(Charsets.UTF_8)), livePrivacyRevision, origin?.at)
    }
    override fun toString() = "D37PracticeRuntime(PRIVATE)"
}

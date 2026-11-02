package com.programmesport

import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.chemin.c6.HeldPathCodec
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.encodeToString

/** One consistent canonical read. Historical event payloads never go to a model. */
data class HeldPathRead(
    val goal: Goal,
    val current: PathProject?,
    val before: SelfJournal?,
    val facts: PathFacts,
    val lastDecision: HeldPathDecision?,
    val history: List<PathDecisionHistory>,
    val refusedProposalIds: Set<String>,
)
data class PathDecisionHistory(val eventId: String, val recordedAt: Long, val decision: HeldPathDecision)

/** Frozen, single-use native P4 review. Contains no permission until the user confirms. */
class PathDecisionReview internal constructor(
    internal val previous: EventRow,
    after: Goal,
    internal val guards: Map<String, String>,
    internal val issuedAt: Long,
    internal val packFingerprint: String,
) {
    internal val afterPayload = Codec.json.encodeToString(after)
    val goalBefore: Goal get() = Codec.json.decodeFromString(previous.payload)
    val goalAfter: Goal get() = Codec.json.decodeFromString(afterPayload)
    val capability = "configure_ambition"
    val entity get() = previous.entity
    val objectFr get() = goalBefore.name
    val decision get() = requireNotNull(goalAfter.heldPath).lastDecision
    val before = if (goalBefore.heldPath == null) "Aucun chemin adopté." else "Chemin adopté conservé à l’identique jusqu’à confirmation."
    val after = if (decision.decision == PathDecision.ADOPT) "Adopter ce chemin conditionnel, sans placer de séance." else
        "Garder le chemin adopté et mémoriser ce refus de révision."
    val keptFr = "La phrase, la cible, l’échéance, les conditions, les activités et les séances restent inchangées."
    val provenance get() = decision.whyFr
    fun changes(zone: ZoneId): List<ActionFieldChange> = buildList {
        add(ActionFieldChange("Chemin conditionnel", before, after))
        add(ActionFieldChange("Motif daté", "non confirmé", provenance))
        if (decision.decision == PathDecision.ADOPT) {
            val previous = goalBefore.heldPath?.let(HeldPathCodec::readProject)
            val proposed = HeldPathCodec.readProject(requireNotNull(goalAfter.heldPath))
            add(ActionFieldChange("Couverture conditionnelle", previous?.seal?.name ?: "aucun chemin adopté", proposed.seal.name))
            val old = previous?.sessions.orEmpty().associateBy { it.id }
            val next = proposed.sessions.associateBy { it.id }
            (old.keys + next.keys).forEach { id ->
                if (old[id] != next[id]) add(ActionFieldChange("Option · ${(next[id] ?: old[id])!!.plan.name}",
                    old[id]?.let { describe(it, zone) } ?: "absente", next[id]?.let { describe(it, zone) } ?: "retirée"))
            }
            if (previous?.chapters != proposed.chapters) add(ActionFieldChange("Chapitres conditionnels",
                previous?.chapters.orEmpty().joinToString("\n") { it.titleFr + " · " + it.exitCriteriaFr.joinToString(" ; ") }.ifEmpty { "aucun" },
                proposed.chapters.joinToString("\n") { it.titleFr + " · " + it.exitCriteriaFr.joinToString(" ; ") }.ifEmpty { "aucun" }))
            if (previous?.milestones != proposed.milestones) add(ActionFieldChange("Critères de jalons proposés",
                previous?.milestones.orEmpty().joinToString("\n") { it.criterionFr }.ifEmpty { "aucun" },
                proposed.milestones.joinToString("\n") { it.criterionFr }.ifEmpty { "aucun" }))
        }
        add(ActionFieldChange("Objectif, activités et séances", "inchangés", "inchangés"))
    }
    private fun describe(candidate: PathSessionCandidate, zone: ZoneId) = buildString {
        append(candidate.plan.steps.joinToString(" ; ") { it.label() + " · " + it.instruction })
        candidate.envelope?.let { append("\nEnveloppe conditionnelle : ${it.civilDay} (${it.zoneId}), ${it.estimatedMinutes} min, sans heure adoptée.") }
        candidate.startAt?.let { append("\nOption datée : ${java.time.Instant.ofEpochMilli(it).atZone(zone)} ; aucune activité créée.") }
    }
    val request = GatewayRequest(AssistantOperation.WRITE_LOCAL, AssistantGateway.digest(
        Codec.json.encodeToString(listOf(UUID.randomUUID().toString(), previous.id, previous.payload, afterPayload,
            Codec.json.encodeToString(guards.entries.sortedBy { it.key }.map { listOf(it.key, it.value) }),
            issuedAt.toString(), packFingerprint)).toByteArray(Charsets.UTF_8)), DataSensitivity.PERSONAL)
}

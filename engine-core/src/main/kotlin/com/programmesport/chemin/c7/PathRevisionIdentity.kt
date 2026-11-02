package com.programmesport.chemin.c7

import com.programmesport.AssistantGateway
import com.programmesport.Codec
import com.programmesport.Plan
import com.programmesport.chemin.c4.PathSessionCandidate
import kotlinx.serialization.encodeToString

/** Identity of an executable candidate, shared by diff and host. Candidate numbering is never proof. */
object PathRevisionIdentity {
    fun samePrescription(left: PathSessionCandidate, right: PathSessionCandidate): Boolean =
        left.methodId == right.methodId && left.methodVersion == right.methodVersion &&
            left.requirementIds == right.requirementIds && left.plan == right.plan && left.startAt == right.startAt &&
            left.envelope == right.envelope && left.sources == right.sources

    fun prescriptionFingerprint(candidate: PathSessionCandidate): String = AssistantGateway.digest(buildString {
        append(Codec.json.encodeToString(listOf(candidate.methodId, candidate.methodVersion)))
        append(Codec.json.encodeToString(candidate.requirementIds.sorted()))
        append(Codec.json.encodeToString(Plan.serializer(), candidate.plan))
        append(candidate.startAt).append('|').append(candidate.envelope)
        candidate.sources.forEach { source -> append(Codec.json.encodeToString(listOf(source.kind, source.id, source.revision, source.at?.toString()))) }
    }.toByteArray(Charsets.UTF_8))
}

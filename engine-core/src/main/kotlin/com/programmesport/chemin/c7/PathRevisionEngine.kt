package com.programmesport.chemin.c7

import com.programmesport.CapacitySelection
import com.programmesport.SelfJournal
import com.programmesport.chemin.AmbitionSpec
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.PathProject

/** A voluntarily adopted path is immutable input. Only current C4 can supply a replacement.
 * The canonical P4 owner persists accept/keep decisions and rechecks every real journal head.
 */
object PathRevisionEngine {
    data class Assessment(val proposal: PathRevisionProposal?, val kind: PathRevisionKind,
        val reasonsFr: List<String>, val criticFindings: List<String>,
        /** D43 model boundary: cause types are available without reading any engine prose. */
        val causeKinds: Set<RevisionChangeKind> = emptySet()) {
        val writes: Boolean get() = false
    }

    fun evaluate(held: PathProject, before: SelfJournal, after: PathFacts,
        selections: Map<String, CapacitySelection> = held.requirements.associate { it.id to it.selection },
        refusedProposalIds: Set<String> = emptySet(),
        afterAmbitions: List<AmbitionSpec> = held.ambitions): PathRevisionProposal? =
        assess(held, before, after, selections, refusedProposalIds, afterAmbitions).proposal

    fun assess(held: PathProject, before: SelfJournal, after: PathFacts,
        selections: Map<String, CapacitySelection> = held.requirements.associate { it.id to it.selection },
        refusedProposalIds: Set<String> = emptySet(),
        afterAmbitions: List<AmbitionSpec> = held.ambitions): Assessment {
        val proposal = PathRevisionComposer.proposeFromFacts(after.pack, before, after,
            held.ambitions, afterAmbitions, held, selections)
        val admissible = proposal.decision in setOf(PathRevisionKind.REVIEW, PathRevisionKind.RECOMPOSE, PathRevisionKind.SAFETY_HOLD) &&
            proposal.recomposed != null && proposal.criticFindings.isEmpty() && proposal.id !in refusedProposalIds
        return Assessment(proposal.takeIf { admissible }, proposal.decision, proposal.whyFr, proposal.criticFindings,
            proposal.causes.map { it.kind }.toSet())
    }
}

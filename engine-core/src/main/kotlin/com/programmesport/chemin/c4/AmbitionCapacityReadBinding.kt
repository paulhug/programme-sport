package com.programmesport.chemin.c4

import com.programmesport.*

/** Read-only module boundary for ambition presentations. Same C3 reader and approved registry as C4;
 * no planning, admission, validity policy, physiological transfer or write is added here. */
object AmbitionCapacityReadBinding {
    fun read(facts: PathFacts, selections: List<CapacitySelection>, context: CapacityReadContext): CandidateCapacityReport {
        require(context.canonicalRevision == facts.canonicalRevision)
        return SelfModel.readCandidateCapacities(facts.pack, facts.journal, PathEvidenceRegistry.read(), selections, context)
    }
}

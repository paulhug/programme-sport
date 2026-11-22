package com.programmesport.chemin.c4

import com.programmesport.CapacityNature

/** D36 model boundary. Deliberately cannot carry engine prose, appointments, doses or protocol ids. */
internal data class CheminOutputContract(
    val seal: PathSeal,
    val capacities: List<Capacity>,
    val sessionCount: Int,
    val estimatedMinutes: List<Int>,
) {
    data class Capacity(val id: String, val importance: RequirementImportance, val seal: PathSeal,
        val nature: CapacityNature)

    companion object {
        fun read(project: PathProject): CheminOutputContract = CheminOutputContract(
            project.seal,
            project.coverage.map { coverage ->
                val state = project.capacities.states.singleOrNull { it.selection == coverage.requirement.selection }
                Capacity(coverage.requirement.selection.capacityId, coverage.requirement.importance,
                    coverage.seal, state?.nature ?: CapacityNature.UNKNOWN)
            },
            project.sessions.size,
            project.sessions.mapNotNull { it.envelope?.estimatedMinutes },
        )
    }
}


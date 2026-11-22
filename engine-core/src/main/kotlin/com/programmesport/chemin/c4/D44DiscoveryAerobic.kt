package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionOutcome
import com.programmesport.chemin.AmbitionSpec

/** D44 §1: discovering an unmapped sport does not require a silently chosen endurance modality.
 * The explicit selection is the existing C6 choice boundary, not an inferred protocol or a test result.
 * Admission below only checks that the chosen method exists; it never supplies a measure or a dose.
 */
internal object D44DiscoveryAerobic {
    fun importance(spec: AmbitionSpec, selection: CapacitySelection,
        explicit: CapacitySelection?, pack: Pack): RequirementImportance? {
        if (selection.capacityId != "energy.aerobic_base" || spec.outcome != AmbitionOutcome.EXPLORE ||
            spec.disciplines.none { it.startsWith("unmapped:") }) return null
        if (explicit == null || explicit != selection ||
            explicit.facets["modality"] !in setOf("run", "bike", "swim") || explicit.scopeId == null)
            return RequirementImportance.USEFUL

        // Ask the existing admission inventory with no facts and understanding unconfirmed.
        // An omitted C6 choice can be present in the map, but has no selected method and stays useful.
        val facts = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(),
            pack.equipment, Settings())), 0, "d44-method-inventory", false)
        val requirement = PathRequirement("d44-method-inventory", 0, explicit, null,
            RequirementImportance.USEFUL, "D44 explicit modality and method")
        val method = PathMethods.evaluate(listOf(requirement), facts).single().method
        return if (method != null && PathMethods.inputsAdmitted(method, facts)) RequirementImportance.IMPORTANT
            else RequirementImportance.USEFUL
    }
}

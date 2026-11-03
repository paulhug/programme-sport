package com.programmesport.chemin.c4

import com.programmesport.*
import kotlinx.serialization.json.*

/** Explicit read-only projection of C0 + D12, not a runtime registration or mutable pack.
 * Only approved measurement scopes are opened; no solver coverage is inferred by this reader. */
internal object PathEvidenceRegistry {
    fun read(): CandidateCapacityRegistry {
        val text = requireNotNull(javaClass.getResourceAsStream("/chemin/c4/evidence-registry.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = Codec.json.parseToJsonElement(text).jsonObject
        return CandidateCapacityRegistry.fromProposals(root.getValue("ontology").toString(),
            root.getValue("bindings").toString(), root.getValue("scopes").toString()).withD35ManualMeasurements().withD35LegacyMeasurements().withD35SubmaxMeasurements().withD35DownhillScope().withD35DeclarationScopes()
    }
}

package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.Magnitude
import com.programmesport.chemin.c4.*

/** Exact D35 descriptors only. A document alone never supplies a measurement or a dose. */
object D35Methods {
    const val AUTHORITY = "docs/le-chemin/DECISION-CLAUDE-C5-V1.md §4.1 (D-35)"
    const val TEST = "engine-core/src/test/kotlin/com/programmesport/chemin/c5/D35HipRomTest.kt#hipRomSplitDoseStaysBounded"
    fun hipScope(axis: String) = "mechanics.hip_mobility:split_gap:axis_$axis"
    fun handles(selection: CapacitySelection) = selection.capacityId == "mechanics.hip_mobility" &&
        selection.scopeId?.startsWith("mechanics.hip_mobility:split_gap") == true

    fun descriptor(s: CapacitySelection): PathMethod? {
        val axis = s.facets["axis"] ?: return null
        val protocol = D35HipRom.protocol(axis) ?: return null
        if (s.capacityId != "mechanics.hip_mobility" || s.facets != mapOf("axis" to axis) || s.scopeId != hipScope(axis) || s.metric != protocol) return null
        val keys = setOf("protocol", "protocol_version", "surface") + if (axis == "flexion") setOf("side") else emptySet()
        if (s.conditions.keys !in setOf(keys, keys + "measure_description") || s.conditions["protocol"] != protocol || s.conditions["protocol_version"] != D35HipRom.VERSION) return null
        val surface = s.conditions["surface"] ?: return null
        val side = s.conditions["side"]
        if (surface.isBlank() || surface.length > 200 || axis == "flexion" && side !in setOf("left", "right")) return null
        if (s.conditions["measure_description"]?.let { it != D35HipRom.conditionsDescription(axis, side, surface) } == true) return null
        return PathMethod("hip-rom-split-$axis", D35HipRom.VERSION, "SessionOnDemand.hipRomSplit", s,
            setOf(protocol), MethodSupport.QUALIFIED_SCOPED, listOf(TEST), AUTHORITY,
            listOf("Un axe ne vaut pas l’autre ; côté et sol comparables. Centimètres bassin-sol, jamais un angle.",
                "Routine flexion bilatérale : les deux côtés doivent être mesurés, progression au plus faible progrès des deux côtés.",
                "3 à 6 séances par semaine, 3 séries de 30 à 60 s ; au plus 180 s par position et par jour ; arrêt en cas de douleur.",
                "Les plafonds doivent être relus pour le jour réellement choisi avant placement ; aucune enveloppe n’est une adoption."))
    }

    fun evaluate(r: PathRequirement, facts: PathFacts): MethodOffer {
        fun result(method: PathMethod?, blockers: List<String>, measures: List<String> = emptyList(),
            plans: List<Plan> = emptyList(), sources: List<SourceRef> = emptyList(),
            measurementProtocols: Set<String> = emptySet()) =
            MethodOffer(setOf(r.id), method, if (method == null) PathSeal.OUT_OF_SCOPE else PathSeal.BUILT,
                plans, null, sources, blockers, measures, measurementProtocolIds = measurementProtocols)
        val method = descriptor(r.selection) ?: return result(null, listOf("Axe, côté, sol, métrique ou protocole/version non admis par D35."))
        if (r.target != null && !(r.target.kind == Magnitude.Kind.DISTANCE && r.target.unit == "cm" &&
                r.target.value.toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true))
            return result(null, listOf("La cible doit rester une distance bassin-sol en cm ; aucun angle ni autre unité n’est converti."))
        if (!facts.understandingConfirmed) return result(method, listOf("Confirme d’abord ce que j’ai compris."))
        val s = r.selection
        val report = SessionOnDemand.hipRomSplit(facts.pack, facts.journal, facts.at,
            D35HipRom.Request(s.facets.getValue("axis"), s.conditions["side"], s.conditions.getValue("surface")))
        return result(method, report.blockers, report.measurementsFr, listOfNotNull(report.plan), report.sources,
            report.measurementProtocolIds)
    }
}

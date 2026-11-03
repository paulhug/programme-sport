package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c6.AmbitionProtocols
import org.junit.Assert.*
import org.junit.Test

/** D44 changes importance, never the method inventory, the selected modality or measured facts. */
class D44DiscoveryAerobicTest {
    private val pack = ContentPack.load()
    private val requirementId = "a0/energy.aerobic_base"
    private val kite = AmbitionUnderstanding.understand("Me mettre au kitesurf cet été")

    private fun aerobic(phrase: String, selected: CapacitySelection? = null) = CheminProjector.requirements(
        listOf(AmbitionUnderstanding.understand(phrase)), pack,
        selected?.let { mapOf(requirementId to it) }.orEmpty())
        .single { it.selection.capacityId == "energy.aerobic_base" }

    private fun chosenRunning(): CapacitySelection {
        val protocol = pack.tests.single { it.id == "run_10k" }
        return CapacitySelection("energy.aerobic_base", mapOf("modality" to "run"),
            PathMethods.RUN_SCOPE, protocol.metric, mapOf("protocol" to protocol.id,
                "protocol_version" to protocol.version, "terrain" to "road"))
    }

    @Test fun theTwoActualKitesurfPhrasesKeepGenericAerobicUsefulWithoutChoosingRunning() {
        for (phrase in listOf(kite.phrase, "Apprendre le kitesurf en école cet été")) {
            val requirement = aerobic(phrase)
            assertEquals(phrase, RequirementImportance.USEFUL, requirement.importance)
            assertEquals(CapacitySelection("energy.aerobic_base"), requirement.selection)
            assertNull(requirement.target)
            val configuration = AmbitionProtocols.configure(phrase, pack, emptyList())
            val omitted = AmbitionProtocols.selections(phrase, pack, configuration)
            assertEquals(CapacitySelection("energy.aerobic_base"), omitted[requirementId])
            assertEquals(RequirementImportance.USEFUL, CheminProjector.requirements(
                listOf(AmbitionUnderstanding.understand(phrase)), pack, omitted)
                .single { it.id == requirementId }.importance)
        }
    }

    @Test fun theSameRuleAppliesToOtherUnmappedSportsInsteadOfOneKitesurfString() {
        for (sport in listOf("paddle", "salsa", "football", "tennis", "canoë", "kayak")) {
            val phrase = "Apprendre le $sport"
            val spec = AmbitionUnderstanding.understand(phrase)
            assertTrue(phrase, spec.disciplines.any { it.startsWith("unmapped:") })
            val requirement = aerobic(phrase)
            assertEquals(phrase, RequirementImportance.USEFUL, requirement.importance)
            assertTrue(requirement.selection.facets.isEmpty())
            assertNull(requirement.selection.scopeId)
        }
    }

    @Test fun anExplicitModalityAndAdmittedMethodBecomeImportantAndNeverDetermining() {
        val selected = chosenRunning()
        val requirement = aerobic(kite.phrase, selected)
        assertEquals(RequirementImportance.IMPORTANT, requirement.importance)
        assertEquals(selected, requirement.selection)
        // Being admissible alone proves no voluntary choice at the presentation boundary.
        assertEquals(RequirementImportance.USEFUL,
            D44DiscoveryAerobic.importance(kite, selected, null, pack))
    }

    @Test fun aProtocolOrModalityAloneAndAnUnadmittedMethodStayUseful() {
        val selected = chosenRunning()
        val incomplete = listOf(
            CapacitySelection("energy.aerobic_base"),
            CapacitySelection("energy.aerobic_base", mapOf("modality" to "run")),
            CapacitySelection("energy.aerobic_base", conditions = selected.conditions),
            selected.copy(scopeId = "SYNTHETIC-not-an-admitted-method"),
            selected.copy(conditions = selected.conditions + ("protocol_version" to "SYNTHETIC-invalid")),
            selected.copy(facets = mapOf("modality" to "bike")),
            selected.copy(facets = mapOf("modality" to "swim")))
        for (choice in incomplete) {
            val requirement = aerobic(kite.phrase, choice)
            assertEquals(choice.toString(), RequirementImportance.USEFUL, requirement.importance)
            assertEquals(choice, requirement.selection)
        }
    }

    @Test fun officialRunningAndGeneralFitnessAreNotSilentlyDemoted() {
        for (phrase in listOf("Courir un marathon en 3 h 15", "Courir deux fois par semaine", "Reprendre la course")) {
            val requirement = aerobic(phrase)
            assertEquals(phrase, RequirementImportance.DETERMINING, requirement.importance)
        }
    }
}

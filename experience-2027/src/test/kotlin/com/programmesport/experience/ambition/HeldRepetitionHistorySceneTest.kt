package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Synthetic historical C2 families from the pre-CW039 reader, not a corpus replay. */
class HeldRepetitionHistorySceneTest {
    @Test fun anAdoptedRepetitionDocumentKeepsItsOriginalUnderstandingWhileNewProposalsUseCw039() {
        val pack = ContentPack.load()
        val at = 1_800_000_000_000L
        val facts = AmbitionAdoption.facts(pack, emptyList(), at)
        val cases = mapOf(
            "Je veux réussir 20 pompes." to listOf("muscle.push_strength", "muscle.core_stability"),
            "Je veux réussir 15 tractions strictes." to listOf("muscle.pull_strength", "muscle.relative_strength", "muscle.core_stability"),
        )
        for ((phrase, previousCapacities) in cases) {
            val currentUnderstanding = AmbitionUnderstanding.understand(phrase)
            assertNotEquals(previousCapacities, currentUnderstanding.capacities)
            assertTrue(currentUnderstanding.capacities.any { it.startsWith("muscle.strength_endurance") })
            val historicalSpec = currentUnderstanding.copy(capacities = previousCapacities)
            val historical = CheminProjector.project(historicalSpec, facts)
            val held = HeldPathCodec.capture(historical, facts.journal, pack, at,
                HeldPathDecision("SYNTHETIC-history", "SYNTHETIC-reviewed", PathDecision.ADOPT, at,
                    facts.canonicalRevision, AmbitionProtocols.packFingerprint(pack), "SYNTHETIC · choix historique"))
            val bytes = Codec.json.encodeToString(held)
            val decoded = Codec.json.decodeFromString<HeldAmbitionPath>(bytes)
            val reread = HeldPathCodec.readProject(decoded)
            assertEquals(historical, reread)
            assertEquals(previousCapacities, reread.ambitions.single().capacities)
            val goal = AmbitionAdoption.goal(historical, 0, at).copy(heldPath = decoded)
            val page = AmbitionPageScenes.read(goal, reread.canonicalRevision, reread.at,
                AmbitionPageProjection(goal, reread))
            assertTrue(page.limitsFr.joinToString(" ; "), page.isCurrent)
            assertEquals(previousCapacities.toSet(), page.demands.rows.map { it.capacityId }.toSet())
            assertEquals(bytes, Codec.json.encodeToString(decoded))
            assertFalse(page.writes)
        }
    }
}

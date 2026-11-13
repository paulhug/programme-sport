package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.*
import org.junit.Assert.*
import org.junit.Test

/** Actual delivered C2 + C4, no corpus or invented conversion. */
class D42C2RoutingIntegrationTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private fun facts() = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment,
        Settings(easyPace = 390, timeZoneId = "UTC"))), at, "d42-synthetic-raccord", true)
    private fun road(spec: AmbitionSpec) = CheminProjector.requirements(listOf(spec), pack)
        .single { it.selection.capacityId == "energy.aerobic_base" }
    @Test fun unresolvedDistanceUnitNeverRecoversANamedRoadDistanceDownstream() {
        val spec = AmbitionUnderstanding.understand("Finir un marathon de 30 miles")
        assertTrue(spec.magnitudes.none { it.kind == Magnitude.Kind.DISTANCE })
        val r = road(spec)
        assertNull("C4 must retain C2's unresolved distance", r.selection.scopeId)
        assertNull(r.selection.conditions["protocol"])
        assertTrue(CheminProjector.project(spec, facts()).sessions.isEmpty())
    }

    @Test fun namedRoadFormatsConsumeC2ResolvedDistancesAndPreserveExactChronologicalTargets() {
        for ((phrase, distance, targetSeconds) in listOf(
            Triple("Courir 5 km en moins de 25 minutes", 5000.0, 1500.0),
            Triple("Courir 10 km en moins de 50 minutes", 10000.0, 3000.0),
            Triple("Courir un semi-marathon en 1 h 45", 21097.5, 6300.0),
            Triple("Courir un marathon en 3 h 30", 42195.0, 12600.0))) {
            val spec = AmbitionUnderstanding.understand(phrase)
            assertTrue(phrase, spec.magnitudes.any { it.kind == Magnitude.Kind.DISTANCE })
            val r = road(spec)
            assertEquals(phrase, PathMethods.RUN_SCOPE, r.selection.scopeId)
            val protocol = pack.tests.single { it.id == r.selection.conditions["protocol"] }
            assertEquals(phrase, distance, protocol.guided!!.distanceM!!, 0.0)
            val offer = PathMethods.evaluate(listOf(r), facts()).single()
            assertEquals(phrase, targetSeconds, offer.goal!!.target!!, 0.0)
            assertTrue(offer.plans.isEmpty()) // No personal reference has been fabricated.
        }
    }

    @Test fun numericDistancesRemainAuthoritativeAndContradictionsNeverFallBackToAnArchetype() {
        val explicit = road(AmbitionUnderstanding.understand("Finir un marathon de 30 km"))
        assertEquals(30000.0, pack.tests.single { it.id == explicit.selection.conditions["protocol"] }.guided!!.distanceM!!, 0.0)
        val contradictory = road(AmbitionUnderstanding.understand("Finir un marathon de 30 km ou de 42,195 km"))
        assertNull(contradictory.selection.scopeId)
        assertNull(contradictory.selection.conditions["protocol"])
    }
}


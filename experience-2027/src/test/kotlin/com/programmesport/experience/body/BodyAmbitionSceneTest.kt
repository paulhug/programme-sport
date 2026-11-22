package com.programmesport.experience.body

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import org.junit.Assert.*
import org.junit.Test

class BodyAmbitionSceneTest {
    private val taxonomy = AnatomyV2.default.taxonomy
    private val selection = CapacitySelection("mechanics.hip_mobility", conditions = mapOf("side" to "left", "surface" to "sol déclaré"))
    private fun proof(nature: CapacityNature = CapacityNature.MEASUREMENT, freshness: CapacityFreshness = CapacityFreshness.CURRENT_BY_RULE,
        comparison: CapacityComparison = CapacityComparison.EXACT) = CandidateCapacityState(selection, CapacityDatum("gap_cm", 12.5, "cm"),
        nature, 123L, null, freshness, comparison, listOf(SourceRef("test", "real-id", "real-revision", 123L)), emptyList(), emptyList(), emptyList(), "fixture")
    private fun demand(id: String = "r", state: CandidateCapacityState? = proof()) = BodyAmbitionDemand(id, "Mobilité de hanche", selection,
        BodyAmbitionLocations.regions(selection.capacityId, taxonomy), state)

    @Test fun onlyAuthorizedBroadLocationsAreUsedAndUnknownCapacitiesRemainConsultable() {
        assertEquals(setOf("region:hip"), BodyAmbitionLocations.regions("mechanics.hip_mobility", taxonomy))
        listOf("muscle.strength_endurance", "energy.aerobic_base", "terrain.ascent", "muscle.fake_shoulder").forEach {
            assertTrue(BodyAmbitionLocations.regions(it, taxonomy).isEmpty())
        }
        assertEquals(setOf("region:upper_back", "region:lower_back", "region:hip"), BodyAmbitionLocations.regions("muscle.core_stability", taxonomy))
    }

    @Test fun allAndIndividualFiltersPreserveExactC3ReadingsWithoutMergingGoals() {
        val reading = proof()
        val a = BodyAmbitionGoal("a", "Grand écart", 0, listOf(demand(state = reading)))
        val b = BodyAmbitionGoal("b", "Autre ambition", 1, listOf(demand("other", null)))
        val scene = BodyAmbitionScene("heads-exact", 1000, "Europe/Paris", listOf(a, b))
        assertEquals(2, scene.inRegion("region:hip", null).size)
        assertEquals(listOf(a), scene.filtered("a"))
        assertSame(reading, scene.inRegion("region:hip", "a").single().second.proof)
        assertEquals("real-revision", scene.inRegion("region:hip", "a").single().second.proof!!.sources.single().revision)
        assertTrue(scene.filtered("deleted").isEmpty())
        assertEquals(BodyAmbitionMark.UNKNOWN, scene.regionMarks(null)["region:hip"])
        assertEquals(BodyAmbitionMark.DEMONSTRATED, scene.regionMarks("a")["region:hip"])
    }

    @Test fun declaredHistoricalDifferentAndUndecidedValidityNeverBecomeDemonstrated() {
        assertEquals(BodyAmbitionMark.ESTIMATED, demand(state = proof(CapacityNature.ESTIMATION)).mark)
        listOf(proof(CapacityNature.DECLARATION), proof(CapacityNature.UNKNOWN),
            proof(freshness = CapacityFreshness.HISTORICAL_BY_RULE), proof(freshness = CapacityFreshness.POLICY_UNDECIDED),
            proof(comparison = CapacityComparison.DIFFERENT), proof(comparison = CapacityComparison.UNRESOLVED)).forEach {
            assertEquals(BodyAmbitionMark.UNKNOWN, demand(state = it).mark)
            assertSame(it, demand(state = it).proof)
        }
    }
}

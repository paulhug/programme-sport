package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString

class D42OfficialRoadEvidenceTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private fun reference(id: String): TestResult {
        val p = pack.tests.single { it.id == id }
        return TestResult("synthetic-result-$id", id, 7200.0, at - 1000, true, true, context = "standardized",
            version = p.version, attempt = "synthetic-result-$id", seconds = 7200.0,
            distanceM = p.guided!!.distanceM, lowerIsBetter = true,
            conditions = BenchmarkConditions("Parcours synthétique", warmupDose = 1, course = BenchmarkCourse("road", true, true, 300, 390)))
    }
    private fun project(phrase: String, ref: TestResult, deleted: Boolean = false): PathProject {
        val e = Entry("revision-${ref.id}", ref.id, "test", ref.at, at, "UTC", Codec.json.encodeToString(ref), deleted = deleted)
        return CheminProjector.project(AmbitionUnderstanding.understand(phrase), PathFacts(pack,
            SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(easyPace = 390, timeZoneId = "UTC")),
                tests = listOf(ref), entries = listOf(e)), at, "d42-canonical-evidence", true))
    }
    private fun state(p: PathProject) = p.capacities.states.single { it.selection.capacityId == "energy.aerobic_base" }

    @Test fun exactOfficialMeasurementKeepsItsActualValueDateProtocolAndCanonicalRevision() {
        for ((phrase, id) in listOf("Courir un semi-marathon" to "run_half_marathon_21097p5", "Courir un marathon" to "run_marathon_42195")) {
            val ref = reference(id)
            val s = state(project(phrase, ref))
            assertEquals(CapacityNature.MEASUREMENT, s.nature)
            assertEquals(CapacityComparison.EXACT, s.comparison)
            assertEquals(7200.0, s.value!!.value, 0.0)
            assertEquals(id + "_seconds", s.value!!.metric)
            assertEquals(listOf(SourceRef("test", ref.id, "revision-${ref.id}", ref.at)), s.sources)
            assertEquals(CapacityFreshness.CURRENT_BY_RULE, s.freshness)
        }
    }

    @Test fun historicalTwentyOneFortyTwoAndTenKilometresNeverBecomeOfficialEventMeasurements() {
        for ((phrase, id) in listOf("Courir un semi-marathon" to "run_21k", "Courir un marathon" to "run_42k", "Courir un marathon" to "run_10k")) {
            val p = project(phrase, reference(id))
            assertEquals(CapacityNature.UNKNOWN, state(p).nature)
            assertNull(state(p).value)
            if (id == "run_10k") {
                // D49 permits base/sustainment only; the 10km source is never an official-event measure.
                assertTrue(p.sessions.any { it.plan.id.startsWith("custom-running-easy-") })
                assertTrue(p.sessions.all { it.plan.id.startsWith("custom-running-easy-") ||
                    it.plan.id.startsWith("custom-running-support-") })
                assertTrue(p.sessions.none { it.plan.id.startsWith("custom-running-specific-") })
                val ref = reference(id)
                assertTrue(p.sessions.all { SourceRef("test", ref.id, "revision-${ref.id}", ref.at) in it.sources })
            } else assertTrue(p.sessions.isEmpty())
        }
    }

    @Test fun mislabeledDistanceOrVersionOrFutureOrDeletedResultCannotBecomeAnOfficialMeasurement() {
        for ((phrase, id, wrongDistance) in listOf(Triple("Courir un semi-marathon", "run_half_marathon_21097p5", 21000.0),
            Triple("Courir un marathon", "run_marathon_42195", 42000.0))) {
            val ref = reference(id)
            for (bad in listOf(ref.copy(distanceM = wrongDistance), ref.copy(version = "ps-running-distances-1"),
                ref.copy(at = at + 1), ref.copy(lowerIsBetter = false))) {
                val p = project(phrase, bad)
                assertNull("$bad", state(p).value)
                assertTrue(p.sessions.isEmpty())
            }
            assertNull(state(project(phrase, ref, deleted = true)).value)
        }
    }
}


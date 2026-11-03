package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionAdoption
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString

/** D43 through actual C2 and C4. No historical result, corpus, physiological measure or solver dose is converted. */
class D43RoadAndSupervisionTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun facts(tests: List<TestResult> = emptyList(), recentRun: Boolean = false): PathFacts {
        val settings = Settings(easyPace = 390, timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })
        val easy = Activity("d43-realized-easy", "run", now - 2 * 86_400_000L, "UTC", duration = 2700,
            rpe = 3.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = now - 2 * 86_400_000L)))
        val heads = listOf(Entry("d43-settings", "preferences", "settings", now - 1, now - 1, "UTC", Codec.json.encodeToString(settings))) +
            pack.equipment.map { equipment -> Entry("d43-equipment-${equipment.id}", equipment.id, "equipment", now - 1,
                now - 1, "UTC", Codec.json.encodeToString(equipment.copy(confirmed = true))) } +
            tests.map { Entry("d43-revision-${it.id}", it.id, "test", it.at, now, "UTC", Codec.json.encodeToString(it)) } +
            if (recentRun) listOf(Entry("d43-activity", easy.id, "activity", easy.at, now, "UTC", Codec.json.encodeToString(easy))) else emptyList()
        return AmbitionAdoption.facts(pack, heads, now)
    }
    private fun reference(id: String, at: Long = now - 1000): TestResult {
        val protocol = pack.tests.single { it.id == id }
        return TestResult("d43-result-$id", id, 7200.0, at, true, true, context = "standardized", version = protocol.version,
            attempt = "d43-result-$id", seconds = 7200.0, distanceM = protocol.guided!!.distanceM, lowerIsBetter = true,
            conditions = BenchmarkConditions("SYNTHETIC measured flat route", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)))
    }

    @Test fun namedHalfMarathonKeepsExactCanonicalMetresAndTheOriginalQuote() {
        for ((phrase, quote) in listOf("Courir un semi-marathon" to "semi-marathon",
            "Courir un semi en 21 km" to "21 km", "Courir un semi-marathon sur 21,1 km" to "21,1 km",
            "Courir un semi sur 21,0975 km" to "21,0975 km", "Courir un semi sur 21 097,5 m" to "21 097,5 m")) {
            val spec = AmbitionUnderstanding.understand(phrase)
            val distance = spec.magnitudes.single { it.kind == Magnitude.Kind.DISTANCE }
            assertEquals(phrase, quote, distance.raw)
            assertEquals(phrase, 21097.5, distance.value.toDouble() * if (distance.unit == "km") 1000 else 1, 0.0)
            val selection = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == "energy.aerobic_base" }.selection
            assertEquals("run_half_marathon_21097p5", selection.conditions["protocol"])
        }
        val unnamed = AmbitionUnderstanding.understand("Courir 21 km sur route")
        assertEquals("21", unnamed.magnitudes.single { it.kind == Magnitude.Kind.DISTANCE }.value)
        assertEquals(21000.0, pack.tests.single { it.id == "run_21k" }.guided!!.distanceM!!, 0.0)
        assertEquals(42000.0, pack.tests.single { it.id == "run_42k" }.guided!!.distanceM!!, 0.0)
        assertNull(CheminProjector.requirements(listOf(AmbitionUnderstanding.understand("Courir un semi de 25 unités")), pack)
            .single { it.selection.capacityId == "energy.aerobic_base" }.selection.scopeId)
    }

    @Test fun roadImportanceKeepsAdditionalStrengthRequirementsDetermining() {
        val spec = AmbitionUnderstanding.understand("Courir un marathon en 3 h 15")
        val requirements = CheminProjector.requirements(listOf(spec), pack)
        assertEquals(setOf("energy.aerobic_base"), requirements.filter { it.importance == RequirementImportance.DETERMINING }
            .map { it.selection.capacityId }.toSet())
        assertEquals(RequirementImportance.USEFUL, requirements.single { it.selection.capacityId == "energy.cardiac_recovery" }.importance)
        for (capacity in listOf("energy.threshold", "energy.max_aerobic_power", "mechanics.impact_tolerance"))
            assertEquals(capacity, RequirementImportance.IMPORTANT, requirements.single { it.selection.capacityId == capacity }.importance)
        val composite = AmbitionUnderstanding.understand("Courir un marathon en 3 h 15 et faire 15 tractions")
        assertTrue(CheminProjector.requirements(listOf(composite), pack).any {
            it.selection.capacityId.startsWith("muscle.") && it.importance == RequirementImportance.DETERMINING })
        assertEquals("15", CheminProjector.requirements(listOf(composite), pack)
            .single { it.selection.capacityId == "muscle.strength_endurance" }.target?.value)
    }

    @Test fun unknownAndOldMarathonReferencesKeepBuiltMethodButNoInventedDose() {
        val spec = AmbitionUnderstanding.understand("Courir un marathon en 3 h 15")
        for (f in listOf(facts(), facts(listOf(reference("run_marathon_42195", now - 40 * 86_400_000L))))) {
            val project = CheminProjector.project(spec, f)
            assertEquals(PathSeal.BUILT, project.seal)
            assertTrue(project.sessions.isEmpty())
            assertEquals(setOf("run_10k"), project.measurementProtocolIds)
            assertTrue(project.capacities.states.filter { it.selection.capacityId in setOf("energy.threshold", "energy.max_aerobic_power", "energy.cardiac_recovery") }
                .all { it.value == null })
            assertTrue(PathStructureCritic.check(project, f).toString(), PathStructureCritic.check(project, f).isEmpty())
        }
    }

    @Test fun oneAdmittedRunningMethodServesItsSecondaryRequirementsWithoutMeasuringThem() {
        val f = facts(listOf(reference("run_marathon_42195")), recentRun = true)
        val project = CheminProjector.project(AmbitionUnderstanding.understand("Courir un marathon en 3 h 15"), f)
        assertEquals(PathSeal.BUILT, project.seal)
        assertTrue(project.sessions.isNotEmpty())
        for (capacity in listOf("energy.threshold", "energy.max_aerobic_power", "mechanics.impact_tolerance")) {
            val coverage = project.coverage.single { it.requirement.selection.capacityId == capacity }
            assertEquals(capacity, PathSeal.BUILT, coverage.seal)
            assertEquals(listOf("running-flat"), coverage.methodIds)
            assertNull(project.capacities.states.single { it.selection.capacityId == capacity }.value)
        }
        assertTrue(project.measurementProtocolIds.isEmpty())
        assertTrue(PathStructureCritic.check(project, f).toString(), PathStructureCritic.check(project, f).isEmpty())
    }

    @Test fun wholePracticeAndTechnicalComponentKeepTheirDifferentSafetyScope() {
        val apnea = AmbitionUnderstanding.understand("Tenir une minute en apnée encadrée")
        val kite = AmbitionUnderstanding.understand("Apprendre le kitesurf en école cet été")
        assertEquals(Qualification.SupervisionScope.AMBITION, apnea.qualification.supervisionScope)
        assertEquals(Qualification.SupervisionScope.COMPONENT, kite.qualification.supervisionScope)
        assertEquals(PathSeal.ACCOMPANIED, CheminProjector.project(apnea, facts()).seal)
        val unknownKite = CheminProjector.project(kite, facts())
        assertEquals(PathSeal.OUT_OF_SCOPE, unknownKite.seal) // No physical methods have been selected or invented.
        val technique = unknownKite.coverage.single { it.requirement.selection.capacityId == "skill.unmapped:kitesurf" }
        assertEquals(PathSeal.ACCOMPANIED, technique.seal)
        assertTrue(technique.reasonsFr.any { "encadrement" in it })
        val balance = unknownKite.coverage.single { it.requirement.selection.capacityId == "mechanics.balance" }
        assertEquals(PathSeal.ACCOMPANIED, balance.seal)
        assertTrue(balance.methodIds.isEmpty()) // D42 places this component at school, not in a new solver.
        assertEquals(PathSeal.ADAPTED, CheminProjector.supervisionCeiling(PathSeal.BUILT, listOf(kite)))
        assertEquals(PathSeal.ACCOMPANIED, CheminProjector.supervisionCeiling(PathSeal.OUT_OF_SCOPE, listOf(apnea)))
        assertEquals(PathSeal.REFUSED, CheminProjector.project(AmbitionUnderstanding.understand("Tenir une minute en apnée seul dans l'eau"), facts()).seal)
        assertTrue(PathStructureCritic.check(unknownKite, facts()).isEmpty())
    }
}

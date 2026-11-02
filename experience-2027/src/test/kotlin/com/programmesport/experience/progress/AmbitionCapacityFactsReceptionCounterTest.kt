package com.programmesport.experience.progress

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35Downhill
import com.programmesport.chemin.c5.D35ManualProtocols
import com.programmesport.chemin.c6.*
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Reception-only counterexamples against canonical C3, no production repair or redefined eligibility. */
class AmbitionCapacityFactsReceptionCounterTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val day = 86_400_000L
    private fun facts(tests: List<TestResult>) = AmbitionAdoption.facts(pack, tests.map {
        Entry("head-${it.id}", it.id, "test", it.at, it.at, "UTC", Codec.json.encodeToString(it))
    }, at)
    private fun held(phrase: String, selection: CapacitySelection, baseline: List<TestResult>): Goal {
        val f = facts(baseline)
        val spec = AmbitionUnderstanding.understand(phrase)
        val requirement = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == selection.capacityId }
        val project = CheminProjector.project(spec, f, mapOf(requirement.id to selection))
        assertEquals(selection, project.requirements.single { it.selection.capacityId == selection.capacityId }.selection)
        val decision = HeldPathDecision("SYNTHETIC-reception", "SYNTHETIC-proposal", PathDecision.ADOPT, at,
            "SYNTHETIC-facts", AmbitionProtocols.packFingerprint(pack), "Synthetic read-only reception fixture")
        return AmbitionAdoption.goal(project, 0, at).copy(heldPath = HeldPathCodec.capture(project, f.journal, pack, at, decision))
    }
    private val hangProtocol get() = pack.tests.single { it.id == "hang_max" }
    private val hangSelection get() = CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
        metric = hangProtocol.metric, conditions = mapOf("protocol" to hangProtocol.id, "protocol_version" to hangProtocol.version,
            "grip" to "pronation", "load" to "bodyweight"))
    private fun hang(id: String) = TestResult(id, hangProtocol.id, 40.0, at - day, true, true,
        context = "standardized", version = hangProtocol.version, attempt = id,
        conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
    private fun assertSameUnknownAsCanonical(test: TestResult) {
        val goal = held("Je veux tenir un dead hang de 60 secondes en pronation.", hangSelection, listOf(hang("baseline")))
        val project = HeldPathCodec.readProject(goal.heldPath!!)
        val req = project.requirements.single { it.selection.capacityId == hangSelection.capacityId }
        val canonical = CheminProjector.project(AmbitionUnderstanding.understand(goal.name), facts(listOf(test)),
            mapOf(req.id to hangSelection)).capacities.states.single { it.selection == hangSelection }
        assertNull("Fixture must be rejected by the existing canonical C3 contract", canonical.value)
        val read = AmbitionCapacityFacts.read(pack, goal, listOf(test), emptyList(), at, ZoneId.of("UTC"))!!
        assertNull("Projection must preserve C3 unknown for ${test.id}", read.requirements.single { it.capacityId == hangSelection.capacityId }.current)
    }
    @Test fun aFreeContextHangCannotBecomeMeasuredWhenCanonicalC3RejectsIt() =
        assertSameUnknownAsCanonical(hang("free-context").copy(context = "free"))
    @Test fun aFutureHangCannotBecomeMeasuredWhenCanonicalC3RejectsIt() =
        assertSameUnknownAsCanonical(hang("future").copy(at = at + day))
    @Test fun continuousRunningPrerequisiteCannotMeasureEccentricTolerance() {
        val p = pack.tests.single { it.id == "run_continuous_minutes" }
        val t = TestResult("prerequisite", p.id, 60.0, at - day, true, true, context = "standardized",
            version = p.version, conditions = D35ManualProtocols.benchmarkConditions(
                ManualProtocolConditions(p.id, terrain = "road")))
        val selection = CapacitySelection("muscle.eccentric_tolerance", mapOf("modality" to "run"),
            D35Downhill.SCOPE, D35Downhill.METRIC, mapOf("protocol" to p.id, "protocol_version" to p.version,
                "terrain" to "road", "slope_percent" to "8", "technical" to "false"))
        val goal = held("Je veux préparer les descentes en course.", selection, listOf(t))
        val project = HeldPathCodec.readProject(goal.heldPath!!)
        assertNull("Existing canonical C3 deliberately has no eccentric measurement", project.capacities.states.single {
            it.selection == selection }.value)
        val read = AmbitionCapacityFacts.read(pack, goal, listOf(t), emptyList(), at, ZoneId.of("UTC"))!!
        assertNull("A prerequisite must not be relabelled downhill_exposure_seconds", read.requirements.single {
            it.capacityId == selection.capacityId }.current)
    }
}

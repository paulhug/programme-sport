package com.programmesport.chemin.c4.composition

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import org.junit.Assert.*
import org.junit.Test

class PathPrescriptionCriticTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val protocol = pack.tests.single { it.id == "run_10k" }
    private val requirement = PathRequirement("run", 0, CapacitySelection("energy.aerobic_base", mapOf("modality" to "run"),
        PathMethods.RUN_SCOPE, protocol.metric, mapOf("protocol" to protocol.id, "protocol_version" to protocol.version, "terrain" to "road")),
        null, RequirementImportance.DETERMINING, "Course plate")
    private val reference = TestResult("test-run", protocol.id, 3600.0, now - 1000, true, true,
        context = "standardized", version = protocol.version, attempt = "test-run",
        conditions = BenchmarkConditions("route", warmupDose = 1, course = BenchmarkCourse("road", true, true, 300, 390)),
        seconds = 3600.0, distanceM = protocol.guided!!.distanceM, lowerIsBetter = true)
    private val facts = PathFacts(pack, SelfJournal(Input(listOf(Activity("easy-run", "run", now - 4 * 86_400_000L, "UTC", duration = 1800, rpe = 4.0, sources = emptyList())), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390, timeZoneId = "UTC")), tests = listOf(reference)), now, "canonical", true)
    private fun project(): PathProject {
        val ambition = AmbitionSpec("Courir dix kilomètres", Qualification.OK, AmbitionOutcome.FINISH,
            emptyList(), listOf("run"), listOf("energy.aerobic_base"), emptyList(), null, null, emptyList())
        val capacities = CandidateCapacityReport(now, "UTC", "canonical", "c3", emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        return PathComposer.compose(listOf(ambition), listOf(requirement), facts, capacities, PathMethods.evaluate(listOf(requirement), facts))
    }

    @Test fun `real solver prescriptions pass independent replay`() {
        val project = project()
        assertTrue("reasons=${project.reasonsFr}; limits=${project.limitsFr}", project.sessions.isNotEmpty())
        assertEquals(emptyList<String>(), PathPrescriptionCritic.violations(project, facts))
    }

    @Test fun `legitimate method cannot authorize a forged dose or source`() {
        val project = project()
        assertTrue("reasons=${project.reasonsFr}; limits=${project.limitsFr}", project.sessions.isNotEmpty())
        val session = project.sessions.first()
        val forged = session.copy(plan = session.plan.copy(steps = session.plan.steps.map { it.copy(sets = 999) }))
        assertTrue(PathMethods.admits(PathMethods.evaluate(listOf(requirement), facts).single().method!!))
        assertTrue(PathPrescriptionCritic.violations(project.copy(sessions = listOf(forged)), facts).any { "solveurs autorisés" in it })
        val falseSource = session.copy(sources = listOf(SourceRef("test", "fabricated", null, now - 1)))
        assertTrue(PathPrescriptionCritic.violations(project.copy(sessions = listOf(falseSource)), facts).any { "sources" in it })
    }

    @Test fun `stale revision and false budget envelope fail closed`() {
        val project = project()
        assertTrue(PathPrescriptionCritic.violations(project.copy(canonicalRevision = "old"), facts).any { "Révision" in it })
        assertTrue(PathPrescriptionCritic.violations(project.copy(at = now - 1), facts).isNotEmpty())
        assertTrue("reasons=${project.reasonsFr}; limits=${project.limitsFr}", project.sessions.isNotEmpty())
        val session = project.sessions.first()
        val falseEnvelope = session.copy(envelope = session.envelope!!.copy(estimatedMinutes = 1, declaredBudgetMinutes = 180, committedMinutes = 0))
        assertTrue(PathPrescriptionCritic.violations(project.copy(sessions = listOf(falseEnvelope)), facts).any { "estimation ou budget" in it })
    }
}

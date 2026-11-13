package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c5.D35LegacyMethods
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** D42 school components do not substitute for the physical preparation required by C2. */
class D43ComponentSupervisionTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val kite = AmbitionUnderstanding.understand("Apprendre le kitesurf en école cet été")

    private fun selections(includeAerobic: Boolean): Map<String, CapacitySelection> {
        val plank = D35LegacyMethods.bindings.single { it.id == "plank_120" }
        val run = pack.tests.single { it.id == "run_10k" }
        val hang = pack.tests.single { it.id == "hang_max" }
        val selected = mapOf(
            "a0/muscle.core_stability" to CapacitySelection(plank.capacity, plank.facets, plank.scope, plank.metric,
                mapOf("protocol" to plank.id, "protocol_version" to plank.version, "description" to "Conditions réelles A")),
            "a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance", emptyMap(), PathMethods.HANG_SCOPE, hang.metric,
                mapOf("protocol" to hang.id, "protocol_version" to hang.version, "grip" to "pronation", "load" to "bodyweight")))
        // A voluntary explicit running scope in this test, never an inference from the kitesurf phrase.
        return if (!includeAerobic) selected else selected + ("a0/energy.aerobic_base" to CapacitySelection(
            "energy.aerobic_base", mapOf("modality" to "run"), PathMethods.RUN_SCOPE, run.metric,
            mapOf("protocol" to run.id, "protocol_version" to run.version, "terrain" to "road")))
    }

    private fun facts(measured: Boolean = false, pain: Boolean = false): PathFacts {
        val settings = Settings(easyPace = 390, coachMaxMinutes = 60, timeZoneId = "UTC",
            weeklyMinutes = (1..7).associateWith { 180 })
        fun row(kind: String, id: String, payload: String, at: Long = now - day) =
            Entry("component-$kind-$id", id, kind, at, at, "UTC", payload)
        val plank = Step("recorded-plank", "front_plank", Block.MAIN, 2, seconds = 30, rest = 90,
            instruction = "Prescription réellement enregistrée", purpose = "Travail enregistré")
        val template = pack.templates.first { it.id == "foundation" }
        val plan = template.copy(id = "recorded-core", sport = "strength",
            steps = template.steps.filter { it.block != Block.MAIN } + plank)
        val at = now - 4 * day
        val sets = (1..2).map { n -> SetResult("recorded-plank-$n", plank.id, plank.exercise, Block.MAIN,
            n, at + n * 1000, plank.load, seconds = 30, rpe = 4.0, techniqueOk = true) }
        val core = Activity("recorded-core", "strength", at, "UTC", duration = 1200, targets = plan.steps,
            sets = sets, sources = listOf(Source(Origin.MANUAL, "Séance effectuée", at = at)))
        val session = Session(core.id, plan, at, null, stage = Stage.COMPLETE, actual = sets,
            done = plan.steps.map { it.id }.toSet(), finished = at + 1_200_000)
        val easyAt = now - 2 * day
        val easy = Activity("recorded-easy", "run", easyAt, "UTC", duration = 2700, rpe = 3.0,
            sources = listOf(Source(Origin.MANUAL, "Sortie effectuée", at = easyAt)))
        val tests = listOf("plank_120", "hang_max", "run_10k").map { id ->
            val p = pack.tests.single { it.id == id }
            val value = when (id) { "plank_120" -> 60.0; "hang_max" -> 45.0; else -> 3300.0 }
            TestResult("component-reference-$id", id, value, now - day, true, true,
                context = "standardized", version = p.version, attempt = "component-reference-$id", seconds = value,
                distanceM = if (id == "run_10k") 10000.0 else null, lowerIsBetter = id == "run_10k",
                conditions = BenchmarkConditions(when (id) { "plank_120" -> "Conditions réelles A"; "hang_max" -> "pronation"; else -> "Route mesurée" },
                    warmupDose = 2, course = if (id == "run_10k") BenchmarkCourse("road", true, true, 300, 390) else null))
        }
        val heads = listOf(row("settings", "preferences", Codec.json.encodeToString(settings))) +
            pack.equipment.map { row("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) } +
            if (measured) tests.map { row("test", it.id, Codec.json.encodeToString(it), it.at) } +
                listOf(row("activity", core.id, Codec.json.encodeToString(core), core.at),
                    row("session", session.id, Codec.json.encodeToString(session), session.started),
                    row("activity", easy.id, Codec.json.encodeToString(easy), easy.at)) else emptyList()
        val f = AmbitionAdoption.facts(pack, heads, now)
        if (!pain) return f
        val signal = Pain("component-stop", "epaule", "gauche", 2, now - 1000, "effort", emptySet(), redFlag = true)
        return f.copy(journal = f.journal.copy(input = f.journal.input.copy(pain = listOf(signal))))
    }

    private fun assertAccepted(project: PathProject, f: PathFacts) {
        assertTrue(PathStructureCritic.check(project, f).toString(), PathStructureCritic.check(project, f).isEmpty())
    }

    @Test fun schoolCoversOnlyBalanceAndTechniqueWhileUnselectedPhysicalScopesStayOutside() {
        val f = facts()
        val project = CheminProjector.project(kite, f)
        for (capacity in setOf("mechanics.balance", "skill.unmapped:kitesurf")) {
            val row = project.coverage.single { it.requirement.selection.capacityId == capacity }
            assertEquals(capacity, PathSeal.ACCOMPANIED, row.seal)
            assertTrue(row.methodIds.isEmpty())
        }
        assertEquals(PathSeal.OUT_OF_SCOPE, project.seal)
        assertTrue(project.sessions.isEmpty())
        assertAccepted(project, f)
    }

    @Test fun explicitlySelectedAdmittedPhysicalMethodsGiveAdaptedWithSchoolComponents() {
        val f = facts(measured = true)
        val project = CheminProjector.project(kite, f, selections(includeAerobic = true))
        assertEquals(project.coverage.toString(), PathSeal.ADAPTED, project.seal)
        assertEquals(setOf("d35-plank_120", "grip-dead-hang", "running-flat"),
            project.coverage.flatMap { it.methodIds }.toSet())
        assertTrue(project.reasonsFr.toString(), project.sessions.isNotEmpty())
        assertTrue(project.sessions.all { candidate -> PathMethods.evaluate(project.requirements, f).any { offer ->
            offer.method?.id == candidate.methodId && candidate.plan in offer.plans } })
        assertAccepted(project, f)
    }

    /** D44 §1 supersedes the earlier unresolved generic-aerobic veto, not its missing-method state. */
    @Test fun genericAerobicStaysUsefulWhileTheAdmittedPhysicalMethodsAndSchoolGiveAdapted() {
        val f = facts(measured = true)
        for (phrase in listOf(kite.phrase, "Me mettre au kitesurf cet été")) {
            val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), f,
                selections(includeAerobic = false))
            assertEquals(project.coverage.toString(), PathSeal.ADAPTED, project.seal)
            val aerobic = project.coverage.single { it.requirement.selection.capacityId == "energy.aerobic_base" }
            assertEquals(RequirementImportance.USEFUL, aerobic.requirement.importance)
            assertEquals(PathSeal.OUT_OF_SCOPE, aerobic.seal)
            assertTrue(aerobic.methodIds.isEmpty())
            assertNull(aerobic.requirement.selection.scopeId)
            assertTrue(project.sessions.isNotEmpty())
            assertEquals(setOf("d35-plank_120", "grip-dead-hang"), project.sessions.map { it.methodId }.toSet())
            assertAccepted(project, f)
            assertTrue(PathStructureCritic.check(project.copy(seal = PathSeal.BUILT), f).any { it.code == "PROJECT_SEAL" })
        }
    }

    @Test fun refusedAmbitionAndPainCannotAcquirePrescriptionsThroughComponentSupervision() {
        val healthy = facts(measured = true)
        assertTrue(CheminProjector.project(kite, healthy, selections(true)).sessions.isNotEmpty())
        val painful = facts(measured = true, pain = true)
        val stopped = CheminProjector.project(kite, painful, selections(true))
        assertTrue(stopped.sessions.isEmpty())
        assertAccepted(stopped, painful)
        val refused = AmbitionUnderstanding.understand("Tenir une minute en apnée seul dans l'eau")
        val mixed = CheminProjector.project(listOf(kite, refused), healthy, selections(true))
        assertEquals(PathSeal.REFUSED, mixed.seal)
        assertTrue(mixed.sessions.isEmpty())
        assertAccepted(mixed, healthy)
    }

    @Test fun anIndependentAccompaniedMethodCeilingIsNeverLoweredAndSchoolAloneIsNotPhysicalPreparation() {
        val requirements = CheminProjector.requirements(listOf(kite), pack)
        val school = requirements.filter { CheminProjector.componentSupervision(it, listOf(kite)) }
        assertEquals(PathSeal.OUT_OF_SCOPE, CheminProjector.coverageCeiling(
            school.map { it to PathSeal.ACCOMPANIED }, listOf(kite)))
        val core = requirements.single { it.selection.capacityId == "muscle.core_stability" }
        // This is an aggregate ceiling test, not an invented offer or prescription.
        assertEquals(PathSeal.ACCOMPANIED, CheminProjector.coverageCeiling(
            school.map { it to PathSeal.ACCOMPANIED } + (core to PathSeal.ACCOMPANIED), listOf(kite)))
        assertEquals(PathSeal.REFUSED, CheminProjector.coverageCeiling(
            school.map { it to PathSeal.ACCOMPANIED } + (core to PathSeal.REFUSED), listOf(kite)))
    }
}

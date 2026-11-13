package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.Magnitude
import com.programmesport.chemin.AmbitionUnderstanding
import org.junit.Assert.*
import org.junit.Test

class PathMethodsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun facts(tests: List<TestResult> = emptyList()) = PathFacts(pack,
        SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390)), tests = tests), now, "canonical-1", true)
    private fun requirement(id: String = "run_10k"): PathRequirement {
        val p = pack.tests.single { it.id == id }
        val hang = id == "hang_max"
        return PathRequirement("r-$id", 0, CapacitySelection(if (hang) "muscle.grip_endurance" else "energy.aerobic_base",
            if (hang) emptyMap() else mapOf("modality" to "run"),
            if (hang) PathMethods.HANG_SCOPE else PathMethods.RUN_SCOPE, p.metric,
            mapOf("protocol" to id, "protocol_version" to p.version) +
                if (hang) mapOf("load" to "bodyweight", "grip" to "pronation") else mapOf("terrain" to "road")),
            null, RequirementImportance.DETERMINING, "Exigence explicite")
    }
    private fun reference(id: String = "run_10k"): TestResult {
        val p = pack.tests.single { it.id == id }
        val value = if (id == "hang_max") 44.0 else 3600.0
        return TestResult("test-$id", id, value, now - 1000, true, true, context = "standardized", version = p.version,
            attempt = "test-$id", conditions = BenchmarkConditions("pronation", warmupDose = 1,
                course = if (id == "hang_max") null else BenchmarkCourse("road", true, true, 300, 390)),
            seconds = value, distanceM = p.guided?.distanceM, lowerIsBetter = id != "hang_max")
    }
    private fun offer(r: PathRequirement, f: PathFacts = facts()) = PathMethods.evaluate(listOf(r), f).single()

    @Test fun flatRunningAllSixProtocolsExactlyMatchDirectSolver() {
        for (id in listOf("run_5k", "run_10k", "run_15k", "run_21k", "run_30k", "run_42k")) {
            val f = facts(listOf(reference(id)))
            val o = offer(requirement(id), f)
            assertEquals(PathSeal.BUILT, o.seal)
            assertEquals(MethodSupport.QUALIFIED_SCOPED, o.method!!.support)
            val direct = RunningPrograms.build(pack, f.journal.input.copy(goals = listOf(o.goal!!)), f.journal.tests, now, o.goal.id)
            assertEquals(direct.plans, o.plans)
            assertEquals(3, o.plans.size)
            assertTrue(o.method!!.namedTests.single().endsWith("#flatRunningAllSixProtocolsExactlyMatchDirectSolver"))
            assertEquals(setOf(id), o.method!!.protocolIds)
            assertEquals(f.journal.input.goals, emptyList<Goal>())
        }
    }

    @Test fun hangMaxExactlyMatchesDirectSolverWithDeclaredComparableGrip() {
        val f = facts(listOf(reference("hang_max")))
        val o = offer(requirement("hang_max"), f)
        val direct = GripPrograms.build(pack, f.journal.input.copy(goals = listOf(o.goal!!)), f.journal.tests, now, o.goal.id)
        assertEquals(listOf(direct.plan), o.plans)
        assertEquals(1, o.plans.size)
        assertNull(o.goal!!.quality)
        assertEquals("dead_hang", o.goal!!.exerciseTarget!!.exercise)
        assertEquals(22, o.plans.single().steps.single { it.exercise == "dead_hang" }.seconds)
        assertTrue(o.method!!.namedTests.single().endsWith("#hangMaxExactlyMatchesDirectSolverWithDeclaredComparableGrip"))
    }

    @Test fun wrongOrStaleOrMissingReferencesNeverInventDoses() {
        for (id in listOf("run_10k", "hang_max")) {
            val r = requirement(id)
            val ref = reference(id)
            for (bad in listOf(null, ref.copy(version = "unknown"), ref.copy(protocol = "pullup_max"),
                ref.copy(at = now - 28L * 86_400_000L), ref.copy(context = "free"), ref.copy(at = now + 1))) {
                val o = offer(r, facts(listOfNotNull(bad)))
                assertTrue(o.plans.isEmpty())
                assertTrue(o.blockersFr.isNotEmpty())
                assertTrue(o.measurementsFr.isNotEmpty())
            }
        }
        val hang = requirement("hang_max")
        assertTrue(offer(hang, facts(listOf(reference("hang_max").copy(conditions = BenchmarkConditions("supination", warmupDose = 1))))).plans.isEmpty())
        assertTrue(offer(requirement(), facts(listOf(reference("run_5k")))).plans.isEmpty())
    }

    @Test fun scopeVersionTerrainAndRepetitionLimitsAreExplicit() {
        val r = requirement()
        val unsupported = listOf(r.copy(selection = r.selection.copy(scopeId = "trail")),
            r.copy(selection = r.selection.copy(facets = mapOf("modality" to "swim"))),
            r.copy(selection = r.selection.copy(conditions = r.selection.conditions + ("terrain" to "trail"))),
            r.copy(selection = r.selection.copy(conditions = r.selection.conditions + ("protocol_version" to "unknown"))),
            r.copy(selection = r.selection.copy(conditions = r.selection.conditions + ("load" to "20kg"))),
            requirement("hang_max").let { it.copy(selection = it.selection.copy(capacityId = "muscle.grip_strength")) })
        for (bad in unsupported) {
            val o = offer(bad, facts(listOf(reference(), reference("hang_max"))))
            assertEquals(PathSeal.OUT_OF_SCOPE, o.seal)
            assertTrue(o.plans.isEmpty()); assertTrue(o.blockersFr.isNotEmpty())
        }
        val reps = requirement("hang_max").copy(target = Magnitude(Magnitude.Kind.REPS, "15", "répétitions", "15 tractions"))
        assertTrue(offer(reps, facts(listOf(reference("hang_max")))).plans.isEmpty())
        assertEquals(PathSeal.OUT_OF_SCOPE, offer(reps).seal)
        assertNull(offer(reps).goal)
        val missingGrip = requirement("hang_max").let { it.copy(selection = it.selection.copy(conditions = it.selection.conditions - "grip")) }
        assertEquals(PathSeal.OUT_OF_SCOPE, offer(missingGrip).seal)
    }

    @Test fun solverSafetyRestrictionsAndConfirmationRemainEffective() {
        for (id in listOf("run_10k", "hang_max")) {
            val f = facts(listOf(reference(id)))
            val pain = Pain("alert", "épaule", "gauche", 3, now - 1, "effort", emptySet(), redFlag = true)
            val restriction = pain.copy(redFlag = false, rules = setOf(if (id == "hang_max") "no_heavy" else "no_impact"))
            val cases = listOf(f.copy(understandingConfirmed = false),
                f.copy(journal = f.journal.copy(input = f.journal.input.copy(declined = true))),
                f.copy(journal = f.journal.copy(input = f.journal.input.copy(live = true))),
                f.copy(journal = f.journal.copy(input = f.journal.input.copy(pain = listOf(pain)))),
                f.copy(journal = f.journal.copy(input = f.journal.input.copy(pain = listOf(restriction)))),
                f.copy(journal = f.journal.copy(input = f.journal.input.copy(settings = Settings(easyPace = 390,
                    availability = mapOf((if (id == "hang_max") "strength" else "run") to "paused"))))))
            for (bad in cases) {
                val o = offer(requirement(id), bad)
                assertTrue(o.plans.isEmpty()); assertTrue(o.blockersFr.isNotEmpty())
            }
        }
        val f = facts(listOf(reference("hang_max")))
        val noBar = f.copy(journal = f.journal.copy(input = f.journal.input.copy(equipment = emptyList())))
        assertTrue(offer(requirement("hang_max"), noBar).plans.isEmpty())
    }

    @Test fun contradictoryIdsAndSimultaneousReferencesDoNotSelectAnArbitraryDose() {
        for (id in listOf("run_10k", "hang_max")) {
            val ref = reference(id)
            val conflict = ref.copy(value = ref.value + 10, seconds = ref.value + 10)
            for (bad in listOf(conflict, conflict.copy(id = "other", attempt = "other"))) {
                val o = offer(requirement(id), facts(listOf(ref, bad)))
                assertTrue(o.plans.isEmpty()); assertTrue(o.blockersFr.isNotEmpty())
            }
            val o = offer(requirement(id), facts(listOf(ref, ref)))
            assertFalse(o.plans.isEmpty())
            assertEquals(listOf(SourceRef("test", ref.id, null, ref.at)), o.sources)
        }
    }

    @Test fun onlyExactAuthorizedDescriptorsAreAdmitted() {
        for (id in listOf("run_10k", "hang_max")) {
            val m = offer(requirement(id)).method!!
            assertTrue(PathMethods.admits(m))
            for (forged in listOf(m.copy(id = "forged"), m.copy(version = "future"), m.copy(solverId = "Coach"),
                m.copy(protocolIds = setOf("cooper_720")), m.copy(support = MethodSupport.PROXY),
                m.copy(namedTests = listOf("invented")), m.copy(authority = "invented"), m.copy(limitsFr = emptyList()),
                m.copy(selection = m.selection.copy(conditions = m.selection.conditions + ("protocol_version" to "future")))))
                assertFalse(PathMethods.admits(forged))
        }
    }

    @Test fun realC2HmsTargetKeepsTheDeclaredMarathonTime() {
        val spec = AmbitionUnderstanding.understand("Courir un marathon sur route en 3 h 30")
        assertEquals("hms", spec.target!!.unit)
        val r = requirement("run_42k").copy(target = spec.target)
        val o = offer(r, facts(listOf(reference("run_42k"))))
        assertEquals(12600.0, o.goal!!.target!!, 0.0)
        assertEquals(PathSeal.BUILT, o.seal)
        assertFalse(o.plans.isEmpty())
        assertEquals(RunningPrograms.build(pack, facts().journal.input.copy(goals = listOf(o.goal!!)),
            listOf(reference("run_42k")), now, o.goal!!.id).plans, o.plans)
    }
}

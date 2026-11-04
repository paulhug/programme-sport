package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c5.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString

/** D42 counterexamples on the actual C2 -> C3 -> C4 path. Synthetic facts only. */
class D42CoverageRoutingTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private fun facts(tests: List<TestResult> = emptyList()) = PathFacts(pack,
        SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390, timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })), tests = tests),
        at, "d42-synthetic-revision", true)
    private fun hipSelection(axis: String, side: String?) = CapacitySelection("mechanics.hip_mobility", mapOf("axis" to axis),
        D35Methods.hipScope(axis), D35HipRom.protocol(axis), mapOf("protocol" to D35HipRom.protocol(axis)!!,
            "protocol_version" to D35HipRom.VERSION, "surface" to "parquet", "measure_description" to D35HipRom.conditionsDescription(axis, side, "parquet")) +
            if (side == null) emptyMap() else mapOf("side" to side))
    private fun hipResult(axis: String, side: String?) = TestResult("d42-$axis-$side", D35HipRom.protocol(axis)!!,
        20.0, at - 86_400_000L, true, true, context = "standardized", version = D35HipRom.VERSION,
        conditions = D35ManualProtocols.benchmarkConditions(ManualProtocolConditions(D35HipRom.protocol(axis)!!,
            axis = axis, side = side, surface = "parquet")), lowerIsBetter = true)

    @Test fun officialMarathonUsesAnExactNamedQualifiedProtocolInsteadOfFortyTwoKilometres() {
        val spec = AmbitionUnderstanding.understand("Je veux courir un marathon.")
        val r = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == "energy.aerobic_base" }
        assertEquals(PathMethods.RUN_SCOPE, r.selection.scopeId)
        val p = pack.tests.single { it.id == r.selection.conditions["protocol"] }
        assertEquals(42_195.0, p.guided!!.distanceM!!, 0.0)
        assertNotEquals("run_42k", p.id)
        assertTrue(PathMethods.evaluate(listOf(r), facts()).single().method?.let(PathMethods::admits) == true)
    }

    @Test fun twoMeasuredHipAxesBuildTheSplitWhileSupportingUnknownsStayVisible() {
        val spec = AmbitionUnderstanding.understand("Réussir le grand écart")
        val f = facts(listOf(hipResult("flexion", "left"), hipResult("flexion", "right"), hipResult("abduction", null)))
        val project = CheminProjector.project(spec, f, mapOf(
            "a0/mechanics.hip_mobility[axis=flexion]" to hipSelection("flexion", "left"),
            "a0/mechanics.hip_mobility[axis=abduction]" to hipSelection("abduction", null)))
        assertEquals(PathSeal.BUILT, project.seal)
        assertEquals(2, project.requirements.count { it.importance == RequirementImportance.DETERMINING })
        assertEquals(setOf("mechanics.thoracic_mobility", "mechanics.joint_stability"), project.requirements
            .filter { it.importance == RequirementImportance.USEFUL }.map { it.selection.capacityId }.toSet())
        assertTrue(project.coverage.any { it.seal == PathSeal.OUT_OF_SCOPE })
        assertTrue(project.sessions.isNotEmpty())
        assertEquals(emptyList<String>(), PathPrescriptionCritic.violations(project, f))
    }

    @Test fun actualAccompaniedApneaGuardIsAResponseEvenWithoutAPrescribingMethod() {
        val spec = AmbitionUnderstanding.understand("Apprendre l’apnée en club avec un encadrant.")
        assertEquals(Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
        val project = CheminProjector.project(spec, facts())
        assertEquals(PathSeal.ACCOMPANIED, project.seal)
        assertTrue(project.sessions.isEmpty())
        assertTrue(project.coverage.all { it.methodIds.isEmpty() })
        assertTrue(project.reasonsFr.any { it.contains("encadrement") })
        assertTrue(project.limitsFr.any { it.contains("préparation sèche") && it.contains("aucune apnée dans l’eau sans surveillance") })
        assertFalse(project.writes)
    }

    private fun roadReference(id: String): TestResult {
        val p = pack.tests.single { it.id == id }
        return TestResult("d42-reference-$id", id, 7200.0, at - 1000, true, true,
            context = "standardized", version = p.version, attempt = "d42-reference-$id",
            conditions = BenchmarkConditions("Parcours synthétique", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)),
            seconds = 7200.0, distanceM = p.guided!!.distanceM, lowerIsBetter = true)
    }
    private fun roadRequirement(phrase: String) = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
        .single { it.selection.capacityId == "energy.aerobic_base" }

    @Test fun fourNamedRoadDistancesRemainExactAndMultipleDistancesDoNotSelectAnArbitraryProtocol() {
        for ((phrase, distance) in listOf("Courir 5 km" to 5000.0, "Courir 10 km" to 10000.0,
            "Courir un semi-marathon" to 21097.5, "Courir un marathon" to 42195.0,
            "Courir un semi-marathon sur 21,1 km" to 21097.5, "Courir 42,195 km" to 42195.0)) {
            val r = roadRequirement(phrase)
            assertEquals(phrase, PathMethods.RUN_SCOPE, r.selection.scopeId)
            assertEquals(phrase, distance, pack.tests.single { it.id == r.selection.conditions["protocol"] }.guided!!.distanceM!!, 0.0)
        }
        val r = roadRequirement("Courir un marathon de 30 km ou de 42,195 km")
        assertNull(r.selection.scopeId)
    }

    @Test fun officialRoadOffersExactlyReuseTheExistingSolverAndNeverAnotherDistanceReference() {
        for ((phrase, id, historicalId) in listOf(Triple("Courir un semi-marathon", "run_half_marathon_21097p5", "run_21k"),
            Triple("Courir un marathon", "run_marathon_42195", "run_42k"))) {
            val r = roadRequirement(phrase)
            val ref = roadReference(id)
            val f = facts(listOf(ref))
            val offer = PathMethods.evaluate(listOf(r), f).single()
            assertTrue(PathMethods.admits(offer.method!!))
            assertEquals("d43-official-road-v1", offer.method!!.version)
            assertEquals(PathSeal.BUILT, offer.seal)
            assertEquals(RunningPrograms.build(pack, f.journal.input.copy(goals = listOf(offer.goal!!)), listOf(ref), at, offer.goal!!.id).plans, offer.plans)
            assertTrue(offer.plans.isNotEmpty())
            val specific = offer.plans.single { it.id.startsWith("custom-running-specific-") }.steps.single { it.block == Block.MAIN }
            assertEquals(if (id == "run_half_marathon_21097p5") 5 else 4, specific.sets)
            assertEquals(if (id == "run_half_marathon_21097p5") 180 else 300, specific.seconds)
            for (wrong in listOf(roadReference(historicalId), roadReference("run_10k"), ref.copy(distanceM = 42000.0),
                ref.copy(version = "old"), ref.copy(at = at + 1), ref.copy(context = "free")))
                if (id == "run_marathon_42195" && wrong.protocol == "run_10k") {
                    val base = PathMethods.evaluate(listOf(r), facts(listOf(wrong))).single()
                    assertTrue(base.plans.isNotEmpty())
                    assertTrue(base.plans.all { it.id.startsWith("custom-running-easy-") || it.id.startsWith("custom-running-support-") })
                    assertTrue(base.plans.none { it.id.startsWith("custom-running-specific-") })
                } else assertTrue("${r.selection}: $wrong", PathMethods.evaluate(listOf(r), facts(listOf(wrong))).single().plans.isEmpty())
            val unconfirmed = f.copy(understandingConfirmed = false)
            assertTrue(PathMethods.evaluate(listOf(r), unconfirmed).single().plans.isEmpty())
            val pain = Pain("d42-red", "genou", "gauche", 5, at - 1, "effort", setOf("no_impact"), redFlag = true)
            assertTrue(PathMethods.evaluate(listOf(r), f.copy(journal = f.journal.copy(input = f.journal.input.copy(pain = listOf(pain))))).single().plans.isEmpty())
        }
    }

    @Test fun historicalProtocolsRemainByteEquivalentAndResolveHistoricalGoalsWithoutMigration() {
        val original = requireNotNull(javaClass.getResourceAsStream("/chemin/c4/d42-legacy-road-protocols.json"))
            .bufferedReader().use { Codec.json.decodeFromString<List<TestProtocol>>(it.readText()) }
        for (p in original) {
            assertEquals(p, pack.tests.single { it.id == p.id })
            val goal = Goal("d42-historical-${p.id}", "Historique", "run", p.metric, null, "s", 1.0,
                null, GoalStatus.ACTIVE, at - 1000, at - 1000)
            assertEquals(p, RunningGoals.protocol(pack, goal))
            assertEquals(roadReference(p.id), RunningGoals.review(pack, goal, listOf(roadReference(p.id)), at).latest)
        }
        for (distance in listOf(21_100.0, 42_195.0)) {
            val metres = distance.toInt()
            val oldCustom = Goal("historical-custom-$metres", "Distance libre historique", "run", "run_custom_${metres}_seconds",
                null, "s", 1.0, null, GoalStatus.ACTIVE, at - 1000, at - 1000)
            val historical = RunningGoals.protocol(pack, oldCustom)!!
            assertEquals("custom-distance-$metres", historical.id)
            assertEquals(distance, historical.guided!!.distanceM!!, 0.0)
            assertFalse(RunningGoals.eligible(historical, roadReference(if (metres == 21100) "run_half_marathon_21097p5" else "run_marathon_42195"), at))
        }
        assertTrue(ContentPack.evidence().valid)
        assertEquals(listOf(5000.0, 10000.0, 15000.0, 21000.0, 30000.0, 42000.0, 21097.5, 42195.0),
            BenchmarkDefinitions.distances)
    }

    @Test fun accompanimentDoesNotBypassRefusalClarificationConfirmationOrAlterAnyFact() {
        val original = facts()
        val accompanied = AmbitionUnderstanding.understand("Apprendre l’apnée en club avec un encadrant.")
        for (f in listOf(original.copy(understandingConfirmed = false))) {
            val p = CheminProjector.project(accompanied, f)
            assertEquals(PathSeal.OUT_OF_SCOPE, p.seal)
            assertTrue(p.sessions.isEmpty())
        }
        val refused = CheminProjector.project(AmbitionUnderstanding.understand("Faire de l’apnée seul dans l’eau"), original)
        assertEquals(PathSeal.REFUSED, refused.seal)
        assertTrue(refused.sessions.isEmpty())
        val clarify = CheminProjector.project(accompanied.copy(qualification = Qualification(Qualification.Disposition.CLARIFY,
            "synthetic-clarification", "Précise les conditions avant de continuer.")), original)
        assertEquals(PathSeal.OUT_OF_SCOPE, clarify.seal)
        assertTrue(clarify.sessions.isEmpty())
        assertEquals(original, facts())
        assertFalse(refused.writes)
    }
}


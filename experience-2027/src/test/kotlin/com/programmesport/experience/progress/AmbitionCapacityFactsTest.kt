package com.programmesport.experience.progress

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.PathMethods
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.HeldPathCodec
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/**
 * Lecture factuelle des capacités au service des ambitions (Progrès 2027) : deux ambitions
 * détenues réelles (chemin capturé par le codec C6), exigences strictement celles du chemin
 * confirmé, faits MESURÉ/DÉCLARÉ/ESTIMÉ/INCONNU avec comparabilité, correction, retrait, version
 * différente, conditions différentes — et jamais d'attribution croisée entre ambitions.
 */
class AmbitionCapacityFactsTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val day = 86_400_000L
    private val zone = ZoneId.of("UTC")
    private val ambitions = listOf(
        AmbitionUnderstanding.understand("Je veux courir 10 km en moins de 50 minutes."),
        AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation."),
    )

    private fun testEntry(result: TestResult) =
        Entry("event-${result.id}", result.id, "test", result.at, result.at, "UTC", Codec.json.encodeToString(result))

    private fun hang(key: String, value: Double, at: Long, grip: String = "pronation", version: String? = null,
                     respected: Boolean = true, warmup: Boolean = true): TestResult {
        val p = pack.tests.single { it.id == "hang_max" }
        return TestResult(key, p.id, value, at, warmup, respected, context = "standardized",
            version = version ?: p.version, attempt = key,
            conditions = BenchmarkConditions(grip, warmupDose = 1), seconds = value)
    }

    private fun run10k(key: String, seconds: Double, at: Long): TestResult {
        val p = pack.tests.single { it.id == "run_10k" }
        return TestResult(key, p.id, seconds, at, true, true, context = "standardized", version = p.version,
            attempt = key, conditions = BenchmarkConditions("route", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = seconds, distanceM = p.guided!!.distanceM)
    }

    /** Chemin réel à deux ambitions, adopté puis conservé dans chacun des deux goals. */
    private fun adoptedGoals(baseline: List<TestResult>): List<Goal> {
        val facts = AmbitionAdoption.facts(pack, baseline.map(::testEntry), at)
        val hangProtocol = pack.tests.single { it.id == "hang_max" }
        val selections = mapOf("a1/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
            scopeId = PathMethods.HANG_SCOPE, metric = hangProtocol.metric,
            conditions = mapOf("protocol" to hangProtocol.id, "protocol_version" to hangProtocol.version,
                "load" to "bodyweight", "grip" to "pronation")))
        val project = CheminProjector.project(ambitions, facts, selections)
        val decision = HeldPathDecision("SYNTHETIC-decision", "SYNTHETIC-proposal", PathDecision.ADOPT, at,
            "SYNTHETIC-facts", AmbitionProtocols.packFingerprint(pack), "Adoption volontaire du chemin relu.")
        val held = HeldPathCodec.capture(project, facts.journal, pack, at, decision)
        return project.ambitions.mapIndexed { index, _ -> AmbitionAdoption.goal(project, index, at).copy(heldPath = held) }
    }

    @Test fun twoAmbitionsKeepTheirOwnRequirementsWithoutCrossAttribution() {
        val goals = adoptedGoals(listOf(run10k("r0", 3600.0, at - 2 * day), hang("h0", 40.0, at - 2 * day)))
        val held = AmbitionCapacityFacts.heldAmbitions(goals)
        assertEquals(2, held.size)
        // Chaque ambition est consultable seule ; les exigences du run ne parlent pas de préhension.
        val run = AmbitionCapacityFacts.read(pack, goals.first { it.name.contains("10 km") },
            listOf(run10k("r0", 3600.0, at - 2 * day)), emptyList(), at, zone)!!
        val grip = AmbitionCapacityFacts.read(pack, goals.first { it.name.contains("dead hang") },
            listOf(run10k("r0", 3600.0, at - 2 * day)), emptyList(), at, zone)!!
        assertTrue(run.requirements.all { it.capacityId != "muscle.grip_endurance" || run.phrase.contains("hang") })
        assertTrue(grip.requirements.any { it.capacityId == "muscle.grip_endurance" })
        // Le run ne fournit aucune preuve au grip : sa capacité exigée reste inconnue.
        assertTrue(grip.requirements.first { it.capacityId == "muscle.grip_endurance" }.facts.isEmpty())
        assertEquals("Pas encore de mesure comparable.",
            grip.requirements.first { it.capacityId == "muscle.grip_endurance" }.unknownFr)
    }

    @Test fun factsSeparateComparableFromVersionConditionsAndRespect() {
        val goals = adoptedGoals(listOf(hang("h0", 40.0, at - 30 * day)))
        val gripGoal = goals.first { it.name.contains("dead hang") }
        val later = listOf(
            hang("h1", 44.0, at - 10 * day),                                    // comparable
            hang("h2", 46.0, at - 8 * day, version = "other-1"),                // version différente
            hang("h3", 48.0, at - 6 * day, grip = "supination"),                // conditions différentes
            hang("h4", 50.0, at - 4 * day, respected = false),                  // protocole non respecté
        )
        val read = AmbitionCapacityFacts.read(pack, gripGoal, later, emptyList(), at, zone)!!
        val facts = read.requirements.first { it.capacityId == "muscle.grip_endurance" }.facts
        assertEquals(4, facts.size)
        val comparable = facts.filter { it.comparability == AmbitionCapacityFacts.FactComparability.COMPARABLE }
        assertEquals(listOf("h1"), comparable.map { it.id })
        assertEquals(AmbitionCapacityFacts.FactNature.MEASURED, comparable.single().nature)
        val byId = facts.associateBy { it.id }
        assertEquals(AmbitionCapacityFacts.FactComparability.DIFFERENT_VERSION, byId.getValue("h2").comparability)
        assertTrue(byId.getValue("h2").reasonFr!!.contains("version"))
        assertEquals(AmbitionCapacityFacts.FactComparability.DIFFERENT_CONDITIONS, byId.getValue("h3").comparability)
        assertEquals("Faite dans d’autres conditions.", byId.getValue("h3").reasonFr)
        assertEquals(AmbitionCapacityFacts.FactComparability.NOT_RESPECTED, byId.getValue("h4").comparability)
        // Le fait courant est le comparable le plus récent, daté et sourcé.
        val current = read.requirements.first { it.capacityId == "muscle.grip_endurance" }.current!!
        assertEquals("h1", current.id)
        assertEquals(pack.tests.single { it.id == "hang_max" }.name, current.sourceFr)
        assertTrue(current.sources.all { it.revision == null })
    }

    @Test fun correctionReplacesAndWithdrawalRemovesWithoutGhostProgress() {
        val goals = adoptedGoals(listOf(hang("h0", 40.0, at - 30 * day)))
        val gripGoal = goals.first { it.name.contains("dead hang") }
        fun factsOf(tests: List<TestResult>) = AmbitionCapacityFacts.read(pack, gripGoal, tests, emptyList(), at, zone)!!
            .requirements.first { it.capacityId == "muscle.grip_endurance" }.facts
        // Correction : même tentative, valeur remplacée — un seul fait, la valeur à jour.
        val corrected = factsOf(listOf(hang("h0", 42.0, at - 30 * day), hang("h1", 41.0, at - 5 * day)))
        assertEquals(listOf("h0" , "h1"), corrected.map { it.id })
        assertEquals(42.0, corrected.first { it.id == "h0" }.value, 1e-9)
        // Retrait : la tentative disparaît — plus aucun fait, la capacité redevient inconnue.
        val withdrawn = factsOf(emptyList())
        assertTrue(withdrawn.isEmpty())
    }

    @Test fun observationsStayUnattachedUnlessTheContractNamesTheirMetric() {
        val goals = adoptedGoals(listOf(hang("h0", 40.0, at - 2 * day)))
        val gripGoal = goals.first { it.name.contains("dead hang") }
        val weight = Observation("o1", "weight", 82.0, "kg", at - day, "UTC",
            Source(Origin.MANUAL, "Balance", at = at - day))
        val read = AmbitionCapacityFacts.read(pack, gripGoal, listOf(hang("h0", 40.0, at - 2 * day)), listOf(weight), at, zone)!!
        // Une observation de poids ne crée pas de preuve de préhension.
        assertTrue(read.requirements.first { it.capacityId == "muscle.grip_endurance" }.facts.none { it.nature == AmbitionCapacityFacts.FactNature.DECLARED })
    }

    @Test fun nonAmbitionGoalsAndUnreadablePathsNeverAppear() {
        val plain = Goal("simple-goal", "Tenir 100 kg au développé", null, "reps", 100.0, "répétitions", 1.0, null,
            GoalStatus.ACTIVE, at, at)
        val adopted = adoptedGoals(listOf(hang("h0", 40.0, at - day))).first()
        val broken = adopted.copy(heldPath = adopted.heldPath!!.copy(snapshotId = "0".repeat(64)))
        val held = AmbitionCapacityFacts.heldAmbitions(listOf(plain, broken))
        assertTrue(held.isEmpty())
        assertNull(AmbitionCapacityFacts.read(pack, broken, emptyList(), emptyList(), at, zone))
    }
}

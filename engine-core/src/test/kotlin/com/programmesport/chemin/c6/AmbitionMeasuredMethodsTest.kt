package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Real C2 requirements, qualified inventory and canonical facts; no user measurement synthesized by configuration. */
class AmbitionMeasuredMethodsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun facts(tests: List<TestResult> = emptyList()): PathFacts {
        val rows = tests.map { Entry("head-${it.id}", it.id, "test", it.at, it.at, "UTC", Codec.json.encodeToString(it)) }
        return PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(timeZoneId = "UTC", easyPace = 390, coachMaxMinutes = 60, weeklyMinutes = (1..7).associateWith { 180 },
                windows = listOf("00:00", "23:59"))), tests = tests, entries = rows), now,
            AmbitionAdoption.revision(rows), true)
    }
    private fun choice(phrase: String, protocolId: String, fields: Map<String, String?>): AmbitionProtocolChoice {
        val q = AmbitionProtocols.catalogue(facts(), phrase).single { question -> question.options.any { it.protocol.id == protocolId } }
        val p = pack.tests.single { it.id == protocolId }
        return AmbitionProtocolChoice(q.requirement.id, p.id, p.version, fields)
    }
    private fun selected(phrase: String, choice: AmbitionProtocolChoice) = AmbitionProtocols.selections(phrase, pack,
        AmbitionProtocols.configure(phrase, pack, listOf(choice))).getValue(choice.requirementId)

    @Test fun measuredPlankRequiresItsExactProtocolAndDescriptionAndNeverPreselectsAChoice() {
        val text = "Je veux tenir une planche de 60 secondes."
        val q = AmbitionProtocols.catalogue(facts(), text).single { it.options.any { p -> p.protocol.id == "plank_120" } }
        val o = q.options.single { it.protocol.id == "plank_120" }
        assertNull(q.selected); assertEquals(setOf("description"), o.conditionKeys)
        val pick = choice(text, "plank_120", mapOf("description" to "SYNTHETIC · avant-bras"))
        val selection = selected(text, pick)
        assertNotNull(D35LegacyMethods.descriptor(selection))
        val unknown = selected(text, pick.copy(conditions = mapOf("description" to null)))
        assertNull(unknown.scopeId); assertFalse(unknown.conditions.containsKey("description"))
        val protocol = pack.tests.single { it.id == pick.protocolId }
        val test = TestResult("SYNTHETIC-plank", protocol.id, 60.0, now - 1000, true, true,
            context = "standardized", version = protocol.version, attempt = "SYNTHETIC-plank",
            conditions = BenchmarkConditions("SYNTHETIC · avant-bras", warmupDose = 2), seconds = 60.0)
        val measured = CheminProjector.project(AmbitionUnderstanding.understand(text), facts(listOf(test)), mapOf(pick.requirementId to selection))
        assertTrue(measured.capacities.states.any { it.selection == selection && it.nature == CapacityNature.MEASUREMENT && it.value?.value == 60.0 })
        val different = selection.copy(conditions = selection.conditions + ("description" to "Autres appuis"))
        val outside = CheminProjector.project(AmbitionUnderstanding.understand(text), facts(listOf(test)), mapOf(pick.requirementId to different))
        assertTrue(outside.capacities.states.none { it.value != null }); assertTrue(outside.sessions.isEmpty())
        assertEquals(listOf(test), facts(listOf(test)).journal.tests)
    }

    @Test fun downhillUsesTheCanonicalRunningPrerequisiteWithoutMakingAnEccentricMeasurementOrHealthGrant() {
        val text = "Je veux préparer les descentes en course."
        val pick = choice(text, "run_continuous_minutes", mapOf("terrain" to "road", "slope_percent" to "8", "technical" to "false"))
        val s = selected(text, pick)
        assertEquals(D35Downhill.SCOPE, s.scopeId); assertEquals(mapOf("modality" to "run"), s.facets)
        assertEquals(D35Downhill.METRIC, s.metric)
        val o = AmbitionProtocols.catalogue(facts(), text).single { it.requirement.id == pick.requirementId }.options.single()
        assertEquals(setOf("terrain", "slope_percent", "technical"), o.conditionKeys)
        assertEquals(listOf("false"), o.conditionOptions["technical"])
        assertFalse(o.conditionOptions.containsKey("terrain")) // Existing exact descriptions are not silently renamed.
        assertTrue(o.labelFr!!.contains("prérequis"))
        assertEquals("Prérequis : courir 20 min sans t'arrêter. Ce n'est pas un test de descente.", o.measureLabelFr)
        val p = o.protocol
        val test = TestResult("SYNTHETIC-continuous", p.id, 60.0, now - 1000, true, true, context = "standardized", version = p.version,
            conditions = D35ManualProtocols.benchmarkConditions(ManualProtocolConditions(p.id, terrain = "road")))
        val f = facts(listOf(test)); val project = CheminProjector.project(AmbitionUnderstanding.understand(text), f, mapOf(pick.requirementId to s))
        val candidates = project.sessions.filter { it.methodId == "eccentric-downhill-run" }
        assertTrue(project.reasonsFr.toString(), candidates.isNotEmpty())
        assertTrue(candidates.all { it.plan.steps.single { step -> step.id == D35Downhill.SEGMENT }.seconds == 600 })
        assertTrue(candidates.all { it.sources.any { source -> source.id == test.id && source.revision == "head-${test.id}" } })
        assertTrue(project.capacities.states.filter { it.selection.capacityId == "muscle.eccentric_tolerance" }.all { it.value == null })
        assertEquals(HealthReadGrant.absent(), f.journal.health)
        val noTest = CheminProjector.project(AmbitionUnderstanding.understand(text), facts(), mapOf(pick.requirementId to s))
        assertTrue(noTest.sessions.none { it.methodId == "eccentric-downhill-run" })
        val partial = selected(text, pick.copy(conditions = pick.conditions + ("technical" to null)))
        assertNull(partial.scopeId)
    }

    @Test fun invalidSlopeTechnicalTerrainAndStaleVersionsCannotActivateADownhillMethod() {
        val text = "Je veux préparer les descentes en course."
        val pick = choice(text, "run_continuous_minutes", mapOf("terrain" to "road", "slope_percent" to "8", "technical" to "false"))
        for ((key, value) in listOf("slope_percent" to "0", "slope_percent" to "11", "slope_percent" to "NaN", "technical" to "true"))
            assertThrows(IllegalArgumentException::class.java) { selected(text, pick.copy(conditions = pick.conditions + (key to value))) }
        assertThrows(IllegalArgumentException::class.java) { selected(text, pick.copy(protocolVersion = "future")) }
        val p = pack.tests.single { it.id == "run_continuous_minutes" }
        val mismatched = TestResult("SYNTHETIC-other-terrain", p.id, 60.0, now - 1000, true, true, context = "standardized", version = p.version,
            conditions = D35ManualProtocols.benchmarkConditions(ManualProtocolConditions(p.id, terrain = "track")))
        val result = CheminProjector.project(AmbitionUnderstanding.understand(text), facts(listOf(mismatched)), mapOf(pick.requirementId to selected(text, pick)))
        assertTrue(result.sessions.none { it.methodId == "eccentric-downhill-run" })
    }

    @Test fun fieldAndFirstPullupStayWithinTheirNamedScopesWithoutArbitraryStrengthEnduranceAliases() {
        val field = AmbitionProtocols.catalogue(facts(), "Je veux courir plus vite sur piste.").flatMap { it.options }.filter { it.protocol.id == "leger_20m" }
        assertTrue(field.isNotEmpty()); assertTrue(field.all { it.conditionOptions["terrain"] == listOf("road", "track") })
        val first = AmbitionProtocols.catalogue(facts(), "Je veux faire ma première traction.").flatMap { it.options }.single { it.labelFr?.contains("sous-maximaux") == true }
        assertNull(first.measureLabelFr)
        val multiple = AmbitionProtocols.catalogue(facts(), "Je veux faire 15 tractions.")
        assertTrue(multiple.flatMap { it.options }.none { it.labelFr?.contains("sous-maximaux") == true })
        val squat = AmbitionProtocols.catalogue(facts(), "Je veux faire 20 squats consécutifs.")
        // CW039: a generic repetition family may ask for a protocol, but never selects or aliases one itself.
        assertTrue(squat.all { it.selected == null })
        assertTrue(AmbitionProtocols.selections("Je veux faire 20 squats consécutifs.", pack, null).isEmpty())
        assertTrue(squat.flatMap { it.options }.none { it.protocol.id == "pullup_max" })
    }
}

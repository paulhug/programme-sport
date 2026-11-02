package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35ManualProtocols
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class AmbitionProtocolsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
    private fun facts(tests: List<TestResult> = emptyList()) = PathFacts(pack,
        SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390, timeZoneId = "UTC", windows = listOf("07:00", "21:00"))), tests = tests), now, "protocol-read", true)
    private fun requirement() = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
        .single { it.selection.capacityId == "muscle.grip_endurance" }
    private fun choice(grip: String? = "pronation", load: String? = "bodyweight") = AmbitionProtocolChoice(
        requirement().id, "hang_max", pack.tests.single { it.id == "hang_max" }.version,
        mapOf("grip" to grip, "load" to load))
    private fun reference(): TestResult {
        val p = pack.tests.single { it.id == "hang_max" }
        return TestResult("SYNTHETIC-hang", p.id, 44.0, now - 1000, true, true, context = "standardized",
            version = p.version, attempt = "SYNTHETIC-hang", conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 44.0)
    }

    @Test fun oldGoalWithoutConfigurationStillDecodesAndDoesNotGainANullField() {
        val json = """{"id":"legacy","name":"Objectif libre","quality":null,"metric":"free","target":null,"unit":"","priority":1.0,"deadline":null,"status":"ACTIVE","created":1,"modified":1}"""
        val goal = Codec.json.decodeFromString<Goal>(json)
        assertNull(goal.ambitionConfiguration)
        assertFalse(Codec.json.parseToJsonElement(Codec.json.encodeToString(goal)).jsonObject.containsKey("ambitionConfiguration"))
        assertTrue(AmbitionProtocols.selections(goal, pack).isEmpty())
    }

    @Test fun catalogueUsesActualQualifiedProtocolAndNeverPreselectsConditions() {
        val question = AmbitionProtocols.catalogue(facts(), phrase).single { it.requirement.id == requirement().id }
        val option = question.options.single()
        assertEquals(pack.tests.single { it.id == "hang_max" }, option.protocol)
        assertEquals(setOf("grip", "load"), option.conditionKeys)
        assertEquals(listOf("bodyweight"), option.conditionOptions["load"])
        assertFalse(option.conditionOptions.containsKey("grip"))
        assertNull(question.selected)
        assertTrue(question.needsClarification)
        assertFalse(option.whyFr.isBlank()); assertFalse(option.consequenceFr.isBlank())
    }

    @Test fun unknownProtocolAndConditionsRoundTripAsUnknownAndCreateNoMeasurementOrDose() {
        val unknown = AmbitionProtocolChoice(requirement().id, conditions = mapOf("grip" to null, "load" to null))
        val config = AmbitionProtocols.configure(phrase, pack, listOf(unknown))
        val restored = Codec.json.decodeFromString<AmbitionConfiguration>(Codec.json.encodeToString(config))
        assertEquals(config, restored)
        assertTrue(restored.choices.single().conditions.containsKey("grip"))
        assertNull(restored.choices.single().conditions["grip"])
        val selection = AmbitionProtocols.selections(phrase, pack, restored).getValue(requirement().id)
        assertNull(selection.scopeId); assertNull(selection.metric); assertTrue(selection.conditions.isEmpty())
        val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts(), AmbitionProtocols.selections(phrase, pack, restored))
        assertTrue(project.sessions.isEmpty())
        assertTrue(project.capacities.states.all { it.value == null })
        val partial = AmbitionProtocols.configure(phrase, pack, listOf(choice(grip = null)))
        assertFalse(AmbitionProtocols.selections(phrase, pack, partial).getValue(requirement().id).conditions.containsKey("grip"))
        assertTrue(CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts(), AmbitionProtocols.selections(phrase, pack, partial)).sessions.isEmpty())
        val loadUnknown = AmbitionProtocols.configure(phrase, pack, listOf(choice(load = null)))
        val partialSelection = AmbitionProtocols.selections(phrase, pack, loadUnknown).getValue(requirement().id)
        assertNull(partialSelection.scopeId); assertNull(partialSelection.metric)
        val existingMeasure = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts(listOf(reference())),
            AmbitionProtocols.selections(phrase, pack, loadUnknown))
        assertTrue(existingMeasure.capacities.states.all { it.value == null })
        assertTrue(existingMeasure.sessions.isEmpty())
    }

    @Test fun declarationOnlyEnablesComparisonAndExistingC4RemainsTheDoseAuthority() {
        val config = AmbitionProtocols.configure(phrase, pack, listOf(choice()))
        val selections = AmbitionProtocols.selections(phrase, pack, config)
        val noMeasure = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts(), selections)
        assertTrue(noMeasure.sessions.isEmpty())
        assertTrue(noMeasure.capacities.states.all { it.value == null })
        val measured = facts(listOf(reference()))
        val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), measured, selections)
        assertTrue(project.sessions.isNotEmpty())
        assertTrue(project.sessions.all { candidate -> candidate.sources.any { it.id == reference().id } })
        assertFalse(AmbitionProtocols.catalogue(measured, phrase, config).single { it.requirement.id == requirement().id }.needsClarification)
        val otherGrip = AmbitionProtocols.configure(phrase, pack, listOf(choice("supination")))
        val notComparable = CheminProjector.project(AmbitionUnderstanding.understand(phrase), measured, AmbitionProtocols.selections(phrase, pack, otherGrip))
        assertTrue(notComparable.sessions.isEmpty())
        assertEquals(listOf(reference()), measured.journal.tests)
    }

    @Test fun stalePhrasePackVersionOrSameVersionProtocolContentNeverFallsBackToDefaults() {
        val config = AmbitionProtocols.configure(phrase, pack, listOf(choice()))
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.selections(phrase + " Autrement.", pack, config) }
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.selections(phrase, pack.copy(version = pack.version + "-changed"), config) }
        val changed = pack.copy(tests = pack.tests.map { if (it.id == "hang_max") it.copy(warmup = it.warmup + " Changed") else it })
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.selections(phrase, changed, config) }
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.configure(phrase, pack, listOf(choice(load = "external"))) }
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.configure(phrase, pack, listOf(choice().copy(protocolVersion = "unknown"))) }
    }

    @Test fun aRunningDurationCannotBeTransferredToAnotherProtocolDistance() {
        val text = "Je veux courir 10 km sur route en moins de 50 minutes."
        val questions = AmbitionProtocols.catalogue(facts(), text)
        val run = questions.single { it.requirement.selection.capacityId == "energy.aerobic_base" }
        assertEquals(listOf("run_10k"), run.options.map { it.protocol.id })
        assertEquals(listOf("road", "flat"), run.options.single().conditionOptions["terrain"])
        assertThrows(IllegalArgumentException::class.java) {
            AmbitionProtocols.configure(text, pack, listOf(AmbitionProtocolChoice(run.requirement.id, "run_5k",
                pack.tests.single { it.id == "run_5k" }.version, mapOf("terrain" to "road"))))
        }
    }
    @Test fun manualHipChoiceUsesOnlyDeclaredComparabilityFieldsAndNeedsARealMeasurement() {
        val text = "Je veux réussir le grand écart facial."
        val question = AmbitionProtocols.catalogue(facts(), text).single { q -> q.options.any { it.protocol.id == "split_straddle_gap" } }
        val option = question.options.single { it.protocol.id == "split_straddle_gap" }
        assertEquals(setOf("surface"), option.conditionKeys)
        assertNull(question.selected)
        val config = AmbitionProtocols.configure(text, pack, listOf(AmbitionProtocolChoice(question.requirement.id,
            option.protocol.id, option.protocol.version, mapOf("surface" to "parquet"))))
        val selected = AmbitionProtocols.selections(text, pack, config).getValue(question.requirement.id)
        assertEquals("split_straddle_gap", selected.metric)
        assertFalse(selected.conditions.containsKey("measure_description"))
        assertTrue(AmbitionProtocols.catalogue(facts(), text, config).single { it.requirement.id == question.requirement.id }.needsClarification)
        val measurement = TestResult("SYNTHETIC-straddle", option.protocol.id, 15.0, now - 1000, true, true,
            context = "standardized", version = D35ManualProtocols.VERSION,
            conditions = D35ManualProtocols.benchmarkConditions(ManualProtocolConditions(option.protocol.id, axis = "abduction", surface = "parquet")))
        assertFalse(AmbitionProtocols.catalogue(facts(listOf(measurement)), text, config).single { it.requirement.id == question.requirement.id }.needsClarification)
        assertEquals(listOf(measurement), facts(listOf(measurement)).journal.tests)
        assertThrows(IllegalArgumentException::class.java) {
            AmbitionProtocols.configure(text, pack, listOf(config.choices.single().copy(conditions = mapOf("surface" to "parquet", "weather" to "sec"))))
        }
    }

    @Test fun missingManualConditionsStayUnknownAndManualVersionOrGuidedImitationsAreRejected() {
        val text = "Je veux réussir le grand écart facial."
        val question = AmbitionProtocols.catalogue(facts(), text).single { q -> q.options.any { it.protocol.id == "split_straddle_gap" } }
        val p = question.options.single { it.protocol.id == "split_straddle_gap" }.protocol
        val config = AmbitionProtocols.configure(text, pack, listOf(AmbitionProtocolChoice(question.requirement.id, p.id, p.version, mapOf("surface" to null))))
        val selection = AmbitionProtocols.selections(text, pack, config).getValue(question.requirement.id)
        assertNull(selection.scopeId); assertNull(selection.metric)
        assertFalse(D35ManualProtocols.supports(p.copy(version = "future")))
        assertFalse(D35ManualProtocols.supports(p.copy(metric = "other")))
        assertFalse(D35ManualProtocols.supports(p.copy(guided = pack.tests.first { it.guided != null }.guided)))
    }

}

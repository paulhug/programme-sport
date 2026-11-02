package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

/** Local tool-boundary counterproofs only. No backend/network/paid model is called. */
class CheminToolContractTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val phrase = "Courir 10 km en 50 minutes"
    private val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 60,
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"), assistantHealthAccess = true)
    // Canonical ids remain stable when a previously adopted goal's name is edited.
    private fun goal(n: Int = 1, name: String = phrase, configuration: AmbitionConfiguration? = null) =
        Goal("ambition-${UUID(0, n.toLong())}", name, null, "free", null, "", 1.0,
            null, GoalStatus.ACTIVE, at - 1000, at - 1000, ambitionConfiguration = configuration)
    private fun facts(goals: List<Goal> = listOf(goal()), activities: List<Activity> = emptyList()): PathFacts {
        fun <T> entry(kind: String, id: String, time: Long, value: T, encode: (T) -> String) =
            Entry("revision-$kind-$id", id, kind, time, time, "UTC", encode(value))
        val protocol = pack.tests.single { it.id == "run_10k" }
        val reference = TestResult("actual-10k", protocol.id, 3600.0, at - 1000, true, true,
            context = "standardized", version = protocol.version, attempt = "actual-10k", seconds = 3600.0,
            distanceM = protocol.guided!!.distanceM, lowerIsBetter = true,
            conditions = BenchmarkConditions("Piste mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)))
        val entries = goals.map { entry("goal", it.id, it.modified, it) { g -> Codec.json.encodeToString(g) } } +
            activities.map { entry("activity", it.id, it.at, it) { a -> Codec.json.encodeToString(a) } } +
            entry("test", reference.id, reference.at, reference) { Codec.json.encodeToString(it) } +
            entry("settings", "settings", at - 1000, settings) { Codec.json.encodeToString(it) } +
            pack.equipment.map { e -> entry("equipment", e.id, at - 1000, e.copy(confirmed = true)) { Codec.json.encodeToString(it) } }
        return AmbitionAdoption.facts(pack, entries, at)
    }

    @Test fun deniedModelWorldDoesNotAllowOpeningRawHealthFactsThroughComposer() = runBlocking {
        val privateActivity = Activity("PRIVATE-health-activity", "run", at - 86_400_000L, "UTC", duration = 2400,
            sources = listOf(Source(Origin.IMPORTED, "Synthetic health source", "health-record", at - 86_400_000L,
                SourceDataDomain.HEALTH)))
        val raw = facts(activities = listOf(privateActivity))
        val deniedSettings = settings.copy(assistantHealthAccess = false) // Actual online context when Health consent is denied.
        val deniedWorld = AssistantModelPrivacy.world(AssistantWorld(pack, raw.journal.input.copy(settings = deniedSettings),
            raw.journal.input.goals, activities = raw.journal.input.activities, settings = deniedSettings, now = at, zone = ZoneId.of("UTC")))
        assertTrue(deniedWorld.activities.isEmpty()) // Existing model privacy gate worked.
        var openedRawHealthFacts = false
        val tool = CheminTool({ openedRawHealthFacts = true; raw }, pack) { "Capacité" }
        val toolbox = AssistantToolbox(CapabilityContext(deniedWorld, CapabilityCaller.COPILOT, "Compose mon chemin"), listOf(tool))
        toolbox.execute("composer_chemin", "{}")
        assertFalse("Le nouvel outil a ouvert les facts bruts HEALTH alors que le contexte modèle les refuse.", openedRawHealthFacts)
    }

    @Test fun staleNonNullConfigurationDoesNotFallBackToAnInferredRunningProtocol() = runBlocking {
        val explicitUnknown = AmbitionProtocols.configure(phrase, pack, emptyList())
        val current = goal(configuration = explicitUnknown)
        val freshOutput = CheminTool({ facts(listOf(current)) }, pack) { "Course" }.run(JsonObject(emptyMap())).text
        assertTrue(freshOutput, freshOutput.contains("Aucune séance proposée"))
        val stale = current.copy(ambitionConfiguration = explicitUnknown.copy(packFingerprint = "0".repeat(64)))
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.selections(stale, pack) }
        val output = CheminTool({ facts(listOf(stale)) }, pack) { "Course" }.run(JsonObject(emptyMap())).text
        assertFalse("La configuration périmée a été remplacée par defaults et a produit des séances : $output",
            Regex("\\d+ séance\\(s\\) proposée\\(s\\)").containsMatchIn(output))
    }

    @Test fun cloudWithoutAToolRequestDoesNotEagerlyReadRawFactsForItsOfflineFallback() = runBlocking {
        val raw = facts()
        val deniedSettings = settings.copy(assistantHealthAccess = false)
        val deniedWorld = AssistantWorld(pack, raw.journal.input.copy(settings = deniedSettings), raw.journal.input.goals,
            settings = deniedSettings, now = at, zone = ZoneId.of("UTC"))
        var factsReads = 0
        var backendCalls = 0
        val backend = object : LocalChatBackend {
            override val modelId = "SYNTHETIC-no-network"
            override val supportsTools = true
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                backendCalls++ // No toolbox execution: this cloud fixture never requests any tool.
                return ChatReply("Je peux t’accompagner.")
            }
        }
        val tool = CheminTool({ factsReads++; raw }, pack) { "Course" }
        AssistantTurnRunner.run("Où en est mon chemin ?", deniedWorld, emptyList(), "synthetic-cw041", "", backend,
            true, externalTools = listOf(tool))
        assertEquals(1, backendCalls)
        assertEquals("Le cloud n’a demandé aucun outil et refuse la Santé, mais cheminOffline ouvre déjà les facts.", 0, factsReads)
    }

    @Test fun moreThanSixteenActiveAmbitionsAreNotSilentlyClaimedAsOneCompleteProject() = runBlocking {
        val goals = (1..16).map { goal(it, "$phrase · repère ${('A'.code + it - 1).toChar()}") } + goal(17, "Faire le grand écart")
        assertTrue(AmbitionUnderstanding.understand(goals.last().name).capacities.any { it.startsWith("mechanics.hip_mobility") })
        assertFalse(AmbitionUnderstanding.understand(phrase).capacities.any { it.startsWith("mechanics.hip_mobility") })
        val output = CheminTool({ facts(goals) }, pack) { id ->
            if (id == "mechanics.hip_mobility") "Besoin de la dernière ambition" else "Course"
        }.run(JsonObject(emptyMap())).text
        val explicitBound = output.contains("limite", ignoreCase = true) && (output.contains("16") || output.contains("17"))
        assertTrue("17 ambitions actives : ni la dernière ni la troncature ne sont annoncées. $output",
            output.contains("Besoin de la dernière ambition") || explicitBound)
    }

    @Test fun ordinaryReadOnlyCompositionReturnsNoActionAndDoesNotMutateTheSnapshot() = runBlocking {
        val original = facts()
        val before = Codec.json.encodeToString(original.journal.entries)
        val result = CheminTool({ original }, pack) { "Course" }.run(JsonObject(emptyMap()))
        assertTrue(result.text, result.text.contains("Verdict du chemin commun"))
        assertTrue(result.actions.isEmpty()); assertNull(result.navigation)
        assertEquals(before, Codec.json.encodeToString(original.journal.entries))
    }
}

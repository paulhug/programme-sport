package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HeldPathCodecTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
    private fun facts(): PathFacts {
        val protocol = pack.tests.single { it.id == "hang_max" }
        val result = TestResult("SYNTHETIC-hang", protocol.id, 44.0, at - 1000, true, true,
            context = "standardized", version = protocol.version, attempt = "SYNTHETIC-hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 44.0)
        val entry = Entry("SYNTHETIC-test-event", result.id, "test", result.at, result.at, "UTC", Codec.json.encodeToString(result))
        return AmbitionAdoption.facts(pack, listOf(entry), at)
    }
    private fun held(): Pair<HeldAmbitionPath, PathProject> {
        val facts = facts()
        val composed = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts)
        // Exercise a complete prescription DTO as storage data; repository tests separately authenticate actual C4 output.
        val candidate = PathSessionCandidate("SYNTHETIC-option", "SYNTHETIC-method", "1", setOf("SYNTHETIC-requirement"),
            pack.templates.first(), null, listOf(SourceRef("test", "SYNTHETIC-hang", "SYNTHETIC-test-event", at - 1000)),
            listOf("SYNTHETIC conditional reason"), listOf("SYNTHETIC conditional constraint"),
            PathTimeEnvelope("2027-01-15", "UTC", 30, 45, 0))
        val project = composed.copy(sessions = composed.sessions + candidate)
        val decision = HeldPathDecision("SYNTHETIC-decision", "SYNTHETIC-proposal", PathDecision.ADOPT, at,
            "SYNTHETIC-facts", AmbitionProtocols.packFingerprint(pack), "Adoption volontaire du chemin relu.")
        return HeldPathCodec.capture(project, facts.journal, pack, at, decision) to project
    }
    @Test fun completePathAndFactsRoundTripExactlyWithoutCurrentSolverOrPack() {
        val (held, project) = held()
        val decoded = Codec.json.decodeFromString<HeldAmbitionPath>(Codec.json.encodeToString(held))
        assertEquals(project, HeldPathCodec.readProject(decoded))
        assertEquals(facts().journal, HeldPathCodec.readBefore(decoded, facts().journal.entries))
        assertEquals(pack.version, decoded.packVersion)
        assertEquals(AmbitionProtocols.packFingerprint(pack), decoded.packFingerprint)
        assertTrue(decoded.toString().contains("PRIVATE")); assertFalse(decoded.toString().contains(phrase))
    }
    @Test fun optionalBagMassSurvivesExactlyAndLegacyMissingMassRemainsUnknown() {
        val (old, project) = held()
        assertTrue(project.sessions.isNotEmpty())
        assertTrue(project.sessions.all { it.carriedKg == null })
        assertTrue(old.project.getValue("sessions").jsonArray.all { "carriedKg" !in it.jsonObject })
        assertEquals(project, HeldPathCodec.readProject(old))

        val loaded = project.copy(sessions = project.sessions.mapIndexed { index, candidate ->
            if (index == 0) candidate.copy(carriedKg = 2.375) else candidate
        })
        val frozen = HeldPathCodec.capture(loaded, facts().journal, pack, at, old.lastDecision)
        val read = HeldPathCodec.readProject(frozen)
        assertEquals(2.375, requireNotNull(read.sessions.first().carriedKg), 0.0)
        assertEquals(loaded, read)
        assertEquals(project.sessions.first().plan, read.sessions.first().plan)
        assertEquals(project.sessions.first().envelope, read.sessions.first().envelope)
        assertEquals(project.sessions.first().constraintsFr, read.sessions.first().constraintsFr)

        // Exact version-one legacy shape: a missing optional member does not become zero.
        val legacyJson = JsonObject(frozen.project + ("sessions" to JsonArray(frozen.project.getValue("sessions").jsonArray.map {
            JsonObject(it.jsonObject.filterKeys { key -> key != "carriedKg" })
        })))
        val legacy = frozen.copy(project = legacyJson,
            snapshotId = AssistantGateway.digest(legacyJson.toString().toByteArray(Charsets.UTF_8)))
        assertEquals(project, HeldPathCodec.readProject(legacy))
        assertNull(HeldPathCodec.readProject(legacy).sessions.first().carriedKg)
    }
    @Test fun legacyGoalWithoutHeldPathRemainsReadableWithoutAnAddedNullField() {
        val goal = AmbitionAdoption.goal(held().second, 0, at)
        val json = Codec.json.encodeToString(goal)
        assertFalse(json.contains("heldPath"))
        assertNull(Codec.json.decodeFromString<Goal>(json).heldPath)
        val legacy = JsonObject(Codec.json.parseToJsonElement(json).jsonObject.filterKeys {
            it !in setOf("baseline", "baselineAt", "exerciseTarget", "lowerIsBetter", "programId", "inheritProgramPriority", "inheritProgramDeadline")
        }).toString()
        val entry = Entry("SYNTHETIC-legacy-event", goal.id, "goal", at, at, "UTC", legacy)
        assertEquals(entry, HeldPathCodec.strip(entry))
        val previous = AmbitionAdoption.facts(pack, listOf(entry), at)
        val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), previous)
        val captured = HeldPathCodec.capture(project, previous.journal, pack, at, held().first.lastDecision)
        assertEquals(com.programmesport.chemin.c7.JournalFingerprint.of(previous.journal),
            com.programmesport.chemin.c7.JournalFingerprint.of(HeldPathCodec.readBefore(captured, listOf(entry))))
    }
    @Test fun unknownVersionCorruptContentAndOversizeFailClosed() {
        val (held, _) = held()
        for (bad in listOf(held.copy(version = 2), held.copy(snapshotId = "0".repeat(64)),
            held.copy(project = buildJsonObject { put("bad", "x".repeat(HeldAmbitionPath.MAX_PROJECT_BYTES)) }))) {
            assertTrue(runCatching { HeldPathCodec.readProject(bad) }.isFailure)
        }
        assertTrue(runCatching { HeldPathCodec.readBefore(held.copy(referenceEventIds = listOf("missing")), emptyList()) }.isFailure)
    }
    @Test fun heldPathDoesNotNestItselfInReferenceGoalPayloads() {
        val (old, project) = held()
        val goal = AmbitionAdoption.goal(project, 0, at).copy(heldPath = old)
        val entry = Entry("SYNTHETIC-goal-event", goal.id, "goal", at, at, "UTC", Codec.json.encodeToString(goal))
        val before = facts().journal.copy(input = facts().journal.input.copy(goals = listOf(goal)), entries = facts().journal.entries + entry)
        val next = HeldPathCodec.capture(project, before, pack, at, old.lastDecision)
        val restored = HeldPathCodec.readBefore(next, facts().journal.entries + entry)
        assertEquals(goal.copy(heldPath = null), restored.input.goals.single())
        assertFalse(next.referenceContext.toString().contains("referenceContext"))
    }
}

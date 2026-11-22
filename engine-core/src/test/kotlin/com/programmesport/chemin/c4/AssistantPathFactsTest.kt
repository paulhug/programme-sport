package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c6.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class AssistantPathFactsTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private fun entry(kind: String, id: String, payload: String, source: String = "manual") =
        Entry("event-$kind-$id", id, kind, at - 1000, at - 1000, "UTC", payload, source = source)
    private fun activity(id: String, origin: Origin, domain: SourceDataDomain?) = Activity(id, "run", at - 1000,
        "UTC", duration = 1200, sources = listOf(Source(origin, "SYNTHETIC", at = at - 1000, dataDomain = domain)))
    private fun references(): List<Entry> {
        val protocol = pack.tests.single { it.id == "hang_max" }
        val result = TestResult("hang", protocol.id, 44.0, at - 1000, true, true,
            context = "standardized", version = protocol.version, attempt = "hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 44.0)
        return listOf(entry("test", result.id, Codec.json.encodeToString(result)),
            entry("settings", "settings", Codec.json.encodeToString(Settings(assistantHealthAccess = true, timeZoneId = "UTC"))))
    }

    @Test fun denialAppliesTheModelBoundaryAndNeverDecodesWithheldObservations() {
        val manual = activity("manual", Origin.MANUAL, null)
        val file = activity("file", Origin.IMPORTED, SourceDataDomain.USER_FILE)
        val health = activity("health", Origin.IMPORTED, SourceDataDomain.HEALTH)
        val legacy = activity("legacy", Origin.MEASURED, null)
        val rows = references() + listOf(manual, file, health, legacy).map {
            entry("activity", it.id, Codec.json.encodeToString(it))
        } + entry("observation", "PRIVATE-observation", "not-a-decoded-observation")
        val original = Codec.json.encodeToString(rows)
        val facts = PathFacts.authorized(pack, rows, at, false)
        assertEquals(false, facts.assistantHealthAuthorized)
        assertFalse(facts.journal.input.settings.assistantHealthAccess)
        assertEquals(setOf("manual", "file"), facts.journal.input.activities.map { it.id }.toSet())
        assertTrue(facts.journal.observations.isEmpty())
        assertFalse(facts.journal.entries.any { it.kind == "observation" || it.entity in setOf("health", "legacy") })
        assertEquals(original, Codec.json.encodeToString(rows))
    }

    @Test fun anAmbiguousTestOriginDoesNotBecomeAnAuthorizedMeasurement() {
        val rows = references()
        val privateTest = rows.first().copy(id = "PRIVATE-event", entity = "PRIVATE-test", source = "health-import",
            payload = rows.first().payload.replace("hang\"", "PRIVATE-test\""))
        val facts = PathFacts.authorized(pack, rows + privateTest, at, false)
        assertEquals(listOf("hang"), facts.journal.tests.map { it.id })
        assertFalse(facts.journal.entries.any { it.id == "PRIVATE-event" })
    }

    @Test fun historicalFactsAreFilteredBeforeDecodingAndMissingReferencesStillRefuse() {
        val observation = Observation("PRIVATE-observation", "grip_seconds", 77.0, "s", at - 1000, "UTC",
            Source(Origin.IMPORTED, "SYNTHETIC", at = at - 1000, dataDomain = SourceDataDomain.HEALTH))
        val rows = references() + entry("observation", observation.id, Codec.json.encodeToString(observation))
        val original = AmbitionAdoption.facts(pack, rows, at)
        val project = CheminProjector.project(AmbitionUnderstanding.understand("Tenir un dead hang de 60 secondes en pronation"), original)
        val decision = HeldPathDecision("decision", "proposal", PathDecision.ADOPT, at, original.canonicalRevision,
            AmbitionProtocols.packFingerprint(pack), "SYNTHETIC")
        val held = HeldPathCodec.capture(project, original.journal, pack, at, decision)
        val withheldMalformed = rows.map { if (it.kind == "observation") it.copy(payload = "WITHHELD-NOT-DECODED") else it }
        val before = HeldPathCodec.readAuthorizedBefore(held, withheldMalformed, false)
        assertTrue(before.observations.isEmpty())
        assertEquals(listOf("hang"), before.tests.map { it.id })
        assertFalse(before.entries.any { it.kind == "observation" })
        assertTrue(runCatching { HeldPathCodec.readAuthorizedBefore(held, withheldMalformed.dropLast(1), false) }.isFailure)
    }

    @Test fun authorizationRemovesTheDurableHeldPayloadAndKeepsTypedMeasureRoundTrip() {
        val facts = AmbitionAdoption.facts(pack, references(), at)
        val project = CheminProjector.project(AmbitionUnderstanding.understand("Tenir un dead hang de 60 secondes en pronation"), facts)
            .copy(unknownsFr = listOf("PRIVATE-HELD-SENTINEL"), measurementProtocolIds = setOf("hang_max"))
        val decision = HeldPathDecision("decision", "proposal", PathDecision.ADOPT, at, facts.canonicalRevision,
            AmbitionProtocols.packFingerprint(pack), "SYNTHETIC")
        val held = HeldPathCodec.capture(project, facts.journal, pack, at, decision)
        assertEquals(setOf("hang_max"), HeldPathCodec.readProject(held).measurementProtocolIds)
        val goal = AmbitionAdoption.goal(project, 0, at).copy(heldPath = held)
        val authorized = PathFacts.authorized(pack, references() + entry("goal", goal.id, Codec.json.encodeToString(goal)), at, false)
        assertNull(authorized.journal.input.goals.single().heldPath)
        assertFalse(Codec.json.encodeToString(authorized.journal.entries).contains("PRIVATE-HELD-SENTINEL"))
    }
}

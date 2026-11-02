package com.programmesport.experience.progress

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** A C3 provenance bundle is not an arbitrarily chosen last point or an import timestamp. */
class AmbitionCapacityProvenanceReceptionCounterTest {
    @Test fun exactC3SourcesAndObservedDateSurviveCoincidentTestsAndLaterImportMetadata() {
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val day = 86_400_000L
        val protocol = pack.tests.single { it.id == "hang_max" }
        val selection = CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
            metric = protocol.metric, conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version,
                "load" to "bodyweight", "grip" to "pronation"))
        fun result(id: String) = TestResult(id, protocol.id, 40.0, now - day, true, true,
            context = "standardized", version = protocol.version, attempt = id,
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
        fun entry(t: TestResult) = Entry("SYNTHETIC-head-${t.id}", t.id, "test", t.at, t.at, "UTC", Codec.json.encodeToString(t))
        val initial = AmbitionAdoption.facts(pack, listOf(entry(result("first"))), now)
        val spec = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
        val requirement = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == selection.capacityId }
        val project = CheminProjector.project(spec, initial, mapOf(requirement.id to selection))
        val decision = HeldPathDecision("SYNTHETIC-provenance", "SYNTHETIC-proposal", PathDecision.ADOPT, now,
            "SYNTHETIC-facts", AmbitionProtocols.packFingerprint(pack), "Synthetic provenance fixture")
        val goal = AmbitionAdoption.goal(project, 0, now).copy(
            heldPath = HeldPathCodec.capture(project, initial.journal, pack, now, decision))
        val paired = AmbitionAdoption.facts(pack, listOf(entry(result("first")), entry(result("second"))), now)
        val context = CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC), ZoneOffset.UTC,
            CapacityReadWindow(0, now + 1), paired.canonicalRevision)
        val canonical = AmbitionCapacityReadBinding.read(paired, listOf(selection), context).states.single()
        assertEquals(2, canonical.sources.size)
        assertEquals(40.0, canonical.value!!.value, 0.0)
        val current = AmbitionCapacityFacts.read(paired, goal, now, ZoneOffset.UTC)!!.requirements.single { it.selection == selection }.current!!
        val observation = Observation("SYNTHETIC-observation", protocol.metric, 35.0, protocol.unit, now - 10 * day,
            "UTC", Source(Origin.MANUAL, "SYNTHETIC import", "SYNTHETIC-record", now - day))
        val observed = AmbitionAdoption.facts(pack, listOf(Entry("SYNTHETIC-observation-head", observation.id,
            "observation", observation.at, now - day, "UTC", Codec.json.encodeToString(observation))), now)
        val observedRead = AmbitionCapacityFacts.read(observed, goal, now, ZoneOffset.UTC)!!.requirements.single { it.selection == selection }
        assertNull(observedRead.current)
        val historical = observedRead.facts.single()
        val expected = mapOf("currentSources" to canonical.sources, "currentAt" to canonical.observedAt,
            "currentNature" to AmbitionCapacityFacts.FactNature.MEASURED,
            "observationAt" to observation.at, "observationNature" to AmbitionCapacityFacts.FactNature.DECLARED)
        val actual = mapOf("currentSources" to current.sources, "currentAt" to current.at, "currentNature" to current.nature,
            "observationAt" to historical.at, "observationNature" to historical.nature)
        assertEquals("C3 owns the complete source bundle and the observation's date, not its later import metadata", expected, actual)
    }
}

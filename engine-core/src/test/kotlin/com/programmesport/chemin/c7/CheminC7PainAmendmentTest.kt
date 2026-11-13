package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** One counterexample on actual materialized canonical heads, not mixed old entries/new fields. */
class CheminC7PainAmendmentTest {
    @Test fun amendedRestrictionOnTheSameActivePainMustReopenTheHeldPath() {
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val later = now + 1000
        val protocol = pack.tests.single { it.id == "hang_max" }
        val spec = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
        val test = TestResult("canonical-hang", protocol.id, 40.0, now - 86_400_000L,
            warmupDone = true, respected = true, context = "standardized", version = protocol.version,
            attempt = "canonical-hang", conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
        val pain = Pain("same-active-pain", "cheville", "droit", 1, now - 2 * 86_400_000L,
            "declared", emptySet(), status = "active")
        val amended = pain.copy(rules = setOf("no_heavy"))
        val beforePain = Entry("pain-revision-1", pain.id, "pain", pain.at, now - 1000, "UTC", Codec.json.encodeToString(pain))
        val afterPain = beforePain.copy(id = "pain-revision-2", recorded = later,
            supersedes = beforePain.id, payload = Codec.json.encodeToString(amended))
        val settings = Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })
        val bar = pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true)
        val unchanged = listOf(
            Entry("settings-event", "preferences", "settings", now - 1000, now - 1000, "UTC", Codec.json.encodeToString(settings)),
            Entry("bar-event", bar.id, "equipment", now - 1000, now - 1000, "UTC", Codec.json.encodeToString(bar)),
            Entry("test-event", test.id, "test", test.at, now - 1000, "UTC", Codec.json.encodeToString(test)))
        val beforeHeads = unchanged + beforePain
        val afterHeads = unchanged + afterPain
        // The standard canonical reader validates heads and derives every materialized field itself.
        val before = AmbitionAdoption.facts(pack, beforeHeads, now)
        val after = AmbitionAdoption.facts(pack, afterHeads, later)
        assertEquals(pain, before.journal.input.pain.single())
        assertEquals(amended, after.journal.input.pain.single())
        assertEquals(pain.id, amended.id)
        assertEquals("active", pain.status); assertEquals("active", amended.status)
        assertNotEquals(before.canonicalRevision, after.canonicalRevision)
        assertNotEquals(JournalFingerprint.of(before.journal), JournalFingerprint.of(after.journal))
        val selections = mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
            scopeId = PathMethods.HANG_SCOPE, metric = protocol.metric,
            conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version,
                "grip" to "pronation", "load" to "bodyweight")))
        val held = CheminProjector.project(spec, before, selections)
        assertTrue("Precondition: the actual held C4 path must contain a qualified hang prescription", held.sessions.any { it.methodId == "grip-dead-hang" })
        val blockedOffers = PathMethods.evaluate(held.requirements, after).filter { it.method?.id == "grip-dead-hang" }
        assertTrue("Precondition: the canonical hang method must remain identifiable", blockedOffers.isNotEmpty())
        assertTrue("Precondition: canonical amended restriction now blocks the existing hang adapter", blockedOffers.all { it.plans.isEmpty() })
        val facts = RevisionFactsReader.read(pack, before.journal, after.journal, listOf(spec), listOf(spec), later)
        val decision = PathRevisionDecider.decide(pack, facts, held, later)
        assertTrue("Same active pain amended to no_heavy must reopen or hold the path; actual=${decision.kind}, " +
            "changes=${facts.changes.map { it.kind }}, why=${decision.whyFr}",
            decision.kind in setOf(PathRevisionKind.SAFETY_HOLD, PathRevisionKind.REVIEW, PathRevisionKind.RECOMPOSE))
    }
}

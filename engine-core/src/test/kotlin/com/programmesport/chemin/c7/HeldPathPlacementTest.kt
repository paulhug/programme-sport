package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class HeldPathPlacementTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val protocol = pack.tests.single { it.id == "hang_max" }
    private val ambition = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
    private val selections = mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
        scopeId = PathMethods.HANG_SCOPE, metric = protocol.metric, conditions = mapOf("protocol" to protocol.id,
            "protocol_version" to protocol.version, "grip" to "pronation", "load" to "bodyweight")))
    private val test = TestResult("synthetic-hang", protocol.id, 40.0, now - day, true, true,
        context = "standardized", version = protocol.version, attempt = "synthetic-hang",
        conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
    private fun entry(kind: String, id: String, payload: String) = Entry("head-$kind-$id", id, kind,
        now - 1000, now - 1000, "UTC", payload)
    private val heads get() = listOf(
        entry("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))),
        entry("equipment", "pullbar", Codec.json.encodeToString(pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true))),
        entry("test", test.id, Codec.json.encodeToString(test)))
    private fun facts(entries: List<Entry> = heads, at: Long = now) = AmbitionAdoption.facts(pack, entries, at)
    private fun project(facts: PathFacts) = CheminProjector.project(ambition, facts, selections)
    private val fingerprint get() = AmbitionProtocols.packFingerprint(pack)

    @Test fun tomorrowUsesOnlyFreshCandidatesWithoutRevisingOrRetimingTheHeldDocument() {
        val before = facts(); val held = project(before)
        val tomorrow = facts(at = now + day); val fresh = project(tomorrow)
        assertTrue(held.sessions.isNotEmpty()); assertTrue(fresh.sessions.isNotEmpty())
        assertNull(PathRevisionEngine.evaluate(held, before.journal, tomorrow, selections))
        val result = HeldPathPlacement.review(held, before.journal, fresh, tomorrow, fingerprint)
        assertTrue(result.reasonsFr.toString(), result.matches.isNotEmpty())
        assertFalse(result.writes); assertTrue(result.requiresP4)
        result.matches.forEach { match ->
            assertSame(fresh.sessions.single { it.id == match.freshCandidate.id }, match.freshCandidate)
            assertNull(match.freshCandidate.startAt)
            assertEquals(held.sessions.single { it.id == match.heldCandidateId }.plan, match.freshCandidate.plan)
        }
        assertEquals(before.at, held.at)
        assertEquals(before.canonicalRevision, held.canonicalRevision)
        assertFalse(PathRevisionIdentity.samePrescription(held.sessions.first(), fresh.sessions.first()))
        val documentary = held.copy(sessions = held.sessions.map { it.copy(
            reasonsFr = listOf("SYNTHETIC historical explanation"), constraintsFr = emptyList()) })
        assertEquals(result.candidates, HeldPathPlacement.review(documentary, before.journal, fresh, tomorrow, fingerprint).candidates)
        assertTrue(HeldPathPlacement.review(held.copy(sessions = held.sessions.take(1)), before.journal,
            fresh, tomorrow, fingerprint).matches.size <= 1)
    }

    @Test fun doseInstructionsSourcesOrEnvelopeFieldsCannotBeSilentlyReplaced() {
        val before = facts(); val original = project(before)
        val tomorrow = facts(at = now + day); val fresh = project(tomorrow)
        val candidate = original.sessions.first()
        val alternatives = listOf(
            candidate.copy(methodVersion = "different-method-version"),
            candidate.copy(plan = candidate.plan.copy(steps = candidate.plan.steps.map { it.copy(rest = it.rest + 1) })),
            candidate.copy(plan = candidate.plan.copy(steps = candidate.plan.steps.map { it.copy(sets = it.sets + 1) })),
            candidate.copy(plan = candidate.plan.copy(steps = candidate.plan.steps.map { it.copy(instruction = "SYNTHETIC changed instruction") })),
            candidate.copy(plan = candidate.plan.copy(steps = candidate.plan.steps.map { it.copy(load = Load(LoadKind.BODYWEIGHT_PLUS, kg = 7.0)) })),
            candidate.copy(sources = candidate.sources.map { it.copy(revision = "different-source") }),
            candidate.copy(envelope = candidate.envelope!!.copy(zoneId = "Europe/Paris")),
            candidate.copy(envelope = candidate.envelope!!.copy(declaredBudgetMinutes = 179)),
            candidate.copy(envelope = candidate.envelope!!.copy(declaredBudgetMinutes = null)),
            candidate.copy(envelope = candidate.envelope!!.copy(estimatedMinutes = candidate.envelope!!.estimatedMinutes + 1)),
            candidate.copy(envelope = candidate.envelope!!.copy(committedMinutes = 1)),
            candidate.copy(startAt = now + day))
        alternatives.forEach { altered ->
            val held = original.copy(sessions = listOf(altered))
            assertTrue(HeldPathPlacement.review(held, before.journal, fresh, tomorrow, fingerprint).matches.isEmpty())
        }
        // A caller-written fresh dose is independently rejected even if the held candidate matches it.
        val forged = fresh.copy(sessions = listOf(candidate.copy(plan = candidate.plan.copy(steps = candidate.plan.steps.map { it.copy(sets = it.sets + 1) }))))
        assertTrue(HeldPathPlacement.review(original.copy(sessions = forged.sessions), before.journal,
            forged, tomorrow, fingerprint).matches.isEmpty())
    }

    @Test fun changedPainBudgetEquipmentOrTrainingLoadRequiresARealReexamination() {
        val before = facts(); val held = project(before)
        val pain = Pain("synthetic-pain", "shoulder", "right", 3, now, "declared", setOf("no_heavy"))
        val activity = Activity("synthetic-done", "run", now, "UTC", duration = 1800,
            sources = listOf(Source(Origin.MANUAL, "synthetic", at = now)), state = ActivityState.COMPLETED)
        val changedHeads = listOf(
            heads + entry("pain", pain.id, Codec.json.encodeToString(pain)),
            heads.map { if (it.kind == "settings") it.copy(payload = Codec.json.encodeToString(before.journal.input.settings.copy(weeklyMinutes = (1..7).associateWith { 170 }))) else it },
            heads.filterNot { it.kind == "equipment" },
            heads + entry("activity", activity.id, Codec.json.encodeToString(activity)),
            heads + entry("activity", activity.id, Codec.json.encodeToString(activity.copy(state = ActivityState.PLANNED, at = now + 2 * day))))
        changedHeads.forEach { entries ->
            val after = facts(entries, now + day)
            val review = HeldPathPlacement.review(held, before.journal, project(after), after, fingerprint)
            assertTrue(review.matches.isEmpty())
            assertTrue(review.reasonsFr.any { it.contains("faits canoniques") })
        }
    }

    @Test fun changedPackRegistryOrStaleFreshProjectCannotAuthorizePlacement() {
        val before = facts(); val held = project(before)
        val tomorrow = facts(at = now + day); val fresh = project(tomorrow)
        assertTrue(HeldPathPlacement.review(held, before.journal, fresh, tomorrow, "unknown-pack").matches.isEmpty())
        assertTrue(HeldPathPlacement.review(held.copy(capacities = held.capacities.copy(registryVersion = "old-registry")),
            before.journal, fresh, tomorrow, fingerprint).matches.isEmpty())
        assertTrue(HeldPathPlacement.review(held, before.journal, held, tomorrow, fingerprint).matches.isEmpty())
        assertTrue(HeldPathPlacement.review(held, before.journal, fresh.copy(sessions = fresh.sessions.reversed()),
            tomorrow, fingerprint).matches.isEmpty())
    }
}

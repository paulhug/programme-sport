package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class HeldPathReconfirmationTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val protocol = pack.tests.single { it.id == "hang_max" }
    private val ambition = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
    private val selections = mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
        scopeId = PathMethods.HANG_SCOPE, metric = protocol.metric, conditions = mapOf("protocol" to protocol.id,
            "protocol_version" to protocol.version, "grip" to "pronation", "load" to "bodyweight")))
    private val fingerprint get() = AmbitionProtocols.packFingerprint(pack)
    private fun entry(kind: String, id: String, payload: String, at: Long = now - 1000) =
        Entry("head-$kind-$id", id, kind, at, at, "UTC", payload)
    private val heads get() = listOf(
        entry("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))),
        entry("equipment", "pullbar", Codec.json.encodeToString(pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true))),
        entry("test", "synthetic-hang", Codec.json.encodeToString(TestResult("synthetic-hang", protocol.id, 40.0,
            now - 86_400_000L, true, true, context = "standardized", version = protocol.version, attempt = "synthetic-hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0))))
    private fun facts(entries: List<Entry> = heads, at: Long = now) = AmbitionAdoption.facts(pack, entries, at)
    private fun project(f: PathFacts) = CheminProjector.project(ambition, f, selections)
    private fun walk(id: String = "synthetic-walk", at: Long = now) = Activity(id, "walk", at, "UTC", duration = 1200,
        sources = listOf(Source(Origin.MANUAL, "synthetic", at = at)), state = ActivityState.COMPLETED)
    private fun activity(a: Activity) = entry("activity", a.id, Codec.json.encodeToString(a), a.at)

    @Test fun observedActivityCanOnlyPrepareExplicitReconfirmationOfAnActuallyUnchangedPath() {
        val before = facts(); val held = project(before)
        val after = facts(heads + activity(walk()), now + 1000); val fresh = project(after)
        assertEquals(PathRevisionKind.STABLE, PathRevisionEngine.assess(held, before.journal, after, selections).kind)
        assertTrue(HeldPathPlacement.review(held, before.journal, fresh, after, fingerprint).matches.isEmpty())
        val review = HeldPathReconfirmation.review(held, before.journal, fresh, after, fingerprint)
        assertTrue(review.reasonsFr.toString(), review.admissible)
        assertFalse(review.writes); assertTrue(review.requiresP4)
        assertEquals(before.at, held.at)
        assertEquals(before.canonicalRevision, held.canonicalRevision)
        assertTrue(before.journal.input.activities.isEmpty())
        assertEquals(listOf(walk()), after.journal.input.activities)
    }

    @Test fun aPainBudgetEquipmentOrProofChangeCannotBeHiddenInAReconfirmation() {
        val before = facts(); val held = project(before)
        val pain = Pain("synthetic-pain", "shoulder", "right", 3, now, "declared", setOf("no_heavy"))
        val amendments = listOf(
            heads + entry("pain", pain.id, Codec.json.encodeToString(pain)),
            heads.map { if (it.kind == "settings") it.copy(id = "new-settings", recorded = now,
                supersedes = it.id, payload = Codec.json.encodeToString(before.journal.input.settings.copy(weeklyMinutes = (1..7).associateWith { 170 }))) else it },
            heads.map { if (it.kind == "equipment") it.copy(id = "removed-bar", recorded = now, supersedes = it.id, deleted = true) else it },
            heads.map { if (it.kind == "test") it.copy(id = "corrected-test", recorded = now, supersedes = it.id,
                payload = Codec.json.encodeToString(before.journal.tests.single().copy(seconds = 41.0, value = 41.0))) else it })
        amendments.forEach { changed ->
            val after = facts(changed + activity(walk()), now + 1000)
            assertFalse(HeldPathReconfirmation.review(held, before.journal, project(after), after, fingerprint).admissible)
        }
    }

    @Test fun futureIntentCorrectionWithdrawalAndTimeAloneCannotRenewTheBaseline() {
        val before = facts(); val held = project(before)
        val variations = listOf(ActivityState.PLANNED, ActivityState.PROPOSED, ActivityState.STARTED, ActivityState.ABANDONED)
            .map { heads + activity(walk().copy(state = it)) } +
            listOf(heads + activity(walk(at = now + 86_400_000L)), heads)
        variations.forEach { changed ->
            val after = facts(changed, now + 1000)
            assertFalse(HeldPathReconfirmation.review(held, before.journal, project(after), after, fingerprint).admissible)
        }
        val prior = activity(walk("prior", now - 2000))
        val reference = facts(heads + prior); val priorHeld = project(reference)
        val corrected = prior.copy(id = "corrected-prior", recorded = now, supersedes = prior.id,
            payload = Codec.json.encodeToString(walk("prior", now - 2000).copy(duration = 1300)))
        listOf(corrected, prior.copy(id = "deleted-prior", recorded = now, supersedes = prior.id, deleted = true)).forEach { changed ->
            val after = facts(heads + changed + activity(walk()), now + 1000)
            assertFalse(HeldPathReconfirmation.review(priorHeld, reference.journal, project(after), after, fingerprint).admissible)
        }
    }

    @Test fun changedDoseSourcesOrForgedFreshContentAreNeverReconfirmedEvenWhenC7IsStable() {
        val before = facts(); val held = project(before)
        val after = facts(heads + activity(walk()), now + 1000); val fresh = project(after)
        assertTrue(HeldPathReconfirmation.review(held, before.journal, fresh, after, fingerprint).admissible)
        val candidate = held.sessions.first()
        listOf(candidate.copy(plan = candidate.plan.copy(steps = candidate.plan.steps.map { it.copy(sets = it.sets + 1) })),
            candidate.copy(sources = candidate.sources.map { it.copy(revision = "changed-reference") })).forEach { altered ->
            assertFalse(HeldPathReconfirmation.review(held.copy(sessions = listOf(altered)), before.journal,
                fresh, after, fingerprint).admissible)
            assertFalse(HeldPathReconfirmation.review(held.copy(sessions = listOf(altered)), before.journal,
                fresh.copy(sessions = listOf(altered)), after, fingerprint).admissible)
        }
        assertFalse(HeldPathReconfirmation.review(held, before.journal, held, after, fingerprint).admissible)
        assertFalse(HeldPathReconfirmation.review(held, before.journal, fresh, after, "different-pack").admissible)
    }
}

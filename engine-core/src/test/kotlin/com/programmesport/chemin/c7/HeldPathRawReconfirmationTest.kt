package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class HeldPathRawReconfirmationTest {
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

    private fun pair(a: Activity, rawId: String = "manual:${a.id}"): List<Entry> {
        val raw = RawActivityObservation(rawId, a, application = "Programme Sport", receivedAt = maxOf(a.at, now - 500))
        return listOf(activity(a.copy(rawObservationIds = setOf(rawId))).copy(recorded = raw.receivedAt),
            Entry("raw-head-${a.id}", rawId, "raw_activity", raw.receivedAt, raw.receivedAt, "UTC",
                Codec.json.encodeToString(raw), source = "manual", sourceId = rawId))
    }
    private fun review(before: PathFacts, afterHeads: List<Entry>): HeldPathReconfirmation.Review {
        val after = facts(afterHeads, now + 1000)
        return HeldPathReconfirmation.review(project(before), before.journal, project(after), after, fingerprint)
    }

    @Test fun aCanonicalObservedActivityAndItsExactNewRawCompanionCanBeReconfirmed() {
        val before = facts(); val added = pair(walk())
        val after = facts(heads + added, now + 1000)
        assertEquals(setOf("manual:synthetic-walk"), after.journal.input.activities.single().rawObservationIds)
        assertEquals(PathRevisionKind.STABLE, PathRevisionEngine.assess(project(before), before.journal, after, selections).kind)
        val result = review(before, heads + added)
        assertTrue(result.reasonsFr.toString(), result.admissible)
        assertFalse(result.writes); assertTrue(result.requiresP4)
    }

    @Test fun unrelatedMismatchedMissingFutureOrDeletedRawRecordsAreNeverDiscounted() {
        val before = facts(); val paired = pair(walk())
        val canonical = paired.first(); val rawHead = paired.last()
        val raw = Codec.json.decodeFromString(RawActivityObservation.serializer(), rawHead.payload)
        fun packet(value: RawActivityObservation) = listOf(canonical,
            rawHead.copy(payload = Codec.json.encodeToString(value)))
        val variants = listOf(
            listOf(canonical, rawHead.copy(entity = "unrelated-raw")),
            packet(raw.copy(id = "wrong-payload-id")),
            packet(raw.copy(activity = raw.activity.copy(duration = 1201))),
            packet(raw.copy(activity = raw.activity.copy(rawObservationIds = setOf("foreign-source")))),
            listOf(canonical, rawHead.copy(at = raw.receivedAt + 1)),
            listOf(canonical, rawHead.copy(recorded = now + 2000)),
            listOf(canonical, rawHead.copy(deleted = true)),
            listOf(canonical),
            paired + rawHead.copy(id = "duplicate-head", payload = "null"))
        val materialized = facts(heads + paired, now + 1000)
        variants.forEach { variant ->
            // Deliberately malformed raw packets cannot be hidden by a caller behind valid activity fields.
            val after = materialized.copy(canonicalRevision = AmbitionAdoption.revision(heads + variant),
                journal = materialized.journal.copy(entries = heads + variant))
            assertFalse(HeldPathReconfirmation.review(project(before), before.journal, project(after), after, fingerprint).admissible)
        }
    }

    @Test fun oldRawHeadsCannotBeCorrectedWithdrawnOrReusedByAnotherActivity() {
        val prior = pair(walk("prior", now - 2000))
        val before = facts(heads + prior)
        val added = pair(walk())
        val oldRaw = prior.last()
        val changed = oldRaw.copy(id = "amended-old-raw", recorded = now + 500, supersedes = oldRaw.id,
            payload = Codec.json.encodeToString(Codec.json.decodeFromString(RawActivityObservation.serializer(), oldRaw.payload).copy(application = "changed")))
        assertFalse(review(before, heads + prior.dropLast(1) + changed + added).admissible)
        assertFalse(review(before, heads + prior.dropLast(1) + added).admissible)
        assertFalse(review(before, heads + prior.dropLast(1) + oldRaw.copy(id = "deleted-old-raw", deleted = true, supersedes = oldRaw.id) + added).admissible)
        val reused = walk().copy(rawObservationIds = setOf(oldRaw.entity))
        assertFalse(review(before, heads + prior + activity(reused)).admissible)
        assertTrue(review(before, heads + prior + added).admissible)
    }

    @Test fun pairedIntentFutureOrSharedRawOwnershipCannotBecomeObservedProof() {
        val before = facts()
        listOf(ActivityState.PLANNED, ActivityState.PROPOSED).forEach { state ->
            assertFalse(review(before, heads + pair(walk().copy(state = state))).admissible)
        }
        assertFalse(review(before, heads + pair(walk(at = now + 2000))).admissible)
        val paired = pair(walk())
        val second = activity(walk("second").copy(rawObservationIds = setOf(paired.last().entity)))
        assertFalse(review(before, heads + paired + second).admissible)
    }
}

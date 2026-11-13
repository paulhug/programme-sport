package com.programmesport.adaptive

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgressCanonicalFactsRepositoryTest {
    @get:Rule val compose = createComposeRule()
    private class MutableClock(@Volatile var now: Long) : Clock() {
        override fun instant() = Instant.ofEpochMilli(now)
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }
    private fun current() = compose.onNodeWithTag("progress-requirement-current").fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()

    @Test fun progressMustKeepTheFullCanonicalRevisionIncludingRawAndDeletedHeads() = runBlocking {
        val minute = 1_800_000_000_000L
        val clock = MutableClock(minute + 1_000)
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        var mounted by mutableStateOf(true)
        try {
            val repo = Repository(db, clock)
            val pack = ContentPack.load()
            val protocol = pack.tests.single { it.id == "hang_max" }
            fun test(id: String, value: Double, at: Long) = TestResult(id, protocol.id, value, at, true, true,
                context = "standardized", version = protocol.version, attempt = id,
                conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = value)
            val baseline = test("SYNTHETIC-baseline", 40.0, minute)
            repo.put("test", baseline.id, Codec.json.encodeToString(baseline), baseline.at)
            val initial = repo.ambitionFacts(pack)
            val spec = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
            val selection = CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
                metric = protocol.metric, conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version,
                    "load" to "bodyweight", "grip" to "pronation"))
            val requirement = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == selection.capacityId }
            val project = CheminProjector.project(spec, initial, mapOf(requirement.id to selection))
            val decision = HeldPathDecision("SYNTHETIC-canonical", "SYNTHETIC-proposal", PathDecision.ADOPT, clock.now,
                "SYNTHETIC-facts", AmbitionProtocols.packFingerprint(pack), "Synthetic canonical boundary fixture")
            val goal = AmbitionAdoption.goal(project, 0, clock.now).copy(
                heldPath = HeldPathCodec.capture(project, initial.journal, pack, clock.now, decision))
            repo.put("goal", goal.id, Codec.json.encodeToString(goal), goal.created)
            val frozenDashboard = Snapshot(repo.dashboard.first(), true)
            val revisions = repo.objectSearchRevisions(Journal.kinds - setOf("assistant_turn", "conversation_meta"))
            val initialHeadIds = revisions.first()
            val reads = ConcurrentLinkedQueue<PathFacts>()
            compose.setContent {
                if (mounted) MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    ProgressAmbitionCapacities2027(frozenDashboard.goals, pack, zone = ZoneOffset.UTC,
                        readAmbitionFacts = { repo.ambitionFacts(pack).also { reads.add(it) } },
                        ambitionHeadRevisions = revisions, readAmbitionRevision = repo::ambitionRevision)
                }
            }
            compose.waitUntil(15_000) { runCatching { current().startsWith("40 ") }.getOrDefault(false) }
            val raw = RawActivityObservation("SYNTHETIC-raw", Activity("SYNTHETIC-imported", "walk", minute - 2000,
                "UTC", duration = 600, distanceM = 1000.0,
                sources = listOf(Source(Origin.IMPORTED, "SYNTHETIC import", "SYNTHETIC-record", minute - 2000))), receivedAt = clock.now)
            repo.put("raw_activity", raw.id, Codec.json.encodeToString(raw), raw.activity.at)
            val observation = Observation("SYNTHETIC-deleted", "weight", 80.0, "kg", minute - 1000,
                "UTC", Source(Origin.MANUAL, "SYNTHETIC fixture", at = minute - 1000))
            repo.put("observation", observation.id, Codec.json.encodeToString(observation), observation.at)
            repo.delete("observation", observation.id)
            val canonical = repo.ambitionFacts(pack)
            assertTrue(canonical.journal.entries.any { it.kind == "raw_activity" })
            assertTrue(canonical.journal.entries.any { it.kind == "observation" && it.deleted })
            assertEquals(frozenDashboard.entries, repo.dashboard.first())
            assertNotEquals(initialHeadIds, revisions.first())
            // Keep the red premise: the dashboard cannot supply canonical facts.
            assertNotEquals(canonical.canonicalRevision,
                AmbitionAdoption.facts(pack, repo.dashboard.first(), clock.now).canonicalRevision)
            compose.waitUntil(15_000) { reads.any { it.canonicalRevision == canonical.canonicalRevision } }
            val produced = reads.last { it.canonicalRevision == canonical.canonicalRevision }
            assertEquals(canonical.canonicalRevision, produced.canonicalRevision)
            assertTrue(produced.journal.entries.any { it.kind == "raw_activity" })
            assertTrue(produced.journal.entries.any { it.deleted })
            clock.now = minute + 31_000
            val later = test("SYNTHETIC-same-minute", 45.0, minute + 30_000)
            assertTrue(later.at > initial.at && later.at <= clock.now)
            assertEquals(initial.at / 60_000, clock.now / 60_000)
            repo.put("test", later.id, Codec.json.encodeToString(later), later.at)
            val afterFixtureWrites = repo.backup().entries
            compose.waitUntil(15_000) { runCatching { current().startsWith("45 ") }.getOrDefault(false) }
            val latest = repo.ambitionFacts(pack)
            assertTrue(reads.any { it.canonicalRevision == latest.canonicalRevision && it.at == clock.now })
            assertEquals(afterFixtureWrites, repo.backup().entries)
        } finally {
            compose.runOnIdle { mounted = false }
            compose.waitForIdle()
            db.close()
        }
    }
}

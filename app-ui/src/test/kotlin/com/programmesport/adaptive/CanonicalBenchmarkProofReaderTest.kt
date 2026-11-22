package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathMethods
import com.programmesport.chemin.c4.AmbitionCapacityReadBinding
import com.programmesport.chemin.c5.D35ManualProtocols
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Actual benchmark actions, Room heads and C3 reference, rather than a hand-written TestResult. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CanonicalBenchmarkProofReaderTest {
    @Test fun aManualMeasurementKeepsItsTestRevisionWhenAnActivityUsesTheSameEntityLater() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, "p.db").build()
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val later = Repository(db, Clock.fixed(Instant.ofEpochMilli(now + 1000), ZoneOffset.UTC))
        try {
            val conditions = ManualProtocolConditions("side_plank_hold", side = "left")
            val test = TestResult("SYNTHETIC-shared-manual-id", conditions.protocol, 40.0, now - 1000,
                true, true, context = "standardized", version = D35ManualProtocols.VERSION,
                conditions = D35ManualProtocols.benchmarkConditions(conditions))
            repo.put("test", test.id, Codec.json.encodeToString(TestResult.serializer(), test), test.at)
            val activity = Activity(test.id, "strength", now - 1000, "UTC", duration = 40,
                sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = now - 1000)))
            later.put("activity", activity.id, Codec.json.encodeToString(Activity.serializer(), activity), activity.at)
            val facts = later.ambitionFacts(pack, now + 1000)
            val testHead = facts.journal.entries.single { it.kind == "test" && it.entity == test.id }
            val activityHead = facts.journal.entries.single { it.kind == "activity" && it.entity == test.id }
            assertTrue(activityHead.recorded > testHead.recorded)
            val report = AmbitionCapacityReadBinding.read(facts,
                listOf(D35ManualProtocols.selection(conditions)), CapacityReadContext(
                    Clock.fixed(Instant.ofEpochMilli(now + 1000), ZoneOffset.UTC), ZoneOffset.UTC,
                    CapacityReadWindow(0, now + 1001), facts.canonicalRevision))
            val state = report.states.single()
            assertEquals(CapacityNature.MEASUREMENT, state.nature)
            val reference = state.sources.single()
            assertEquals("test", reference.kind)
            assertEquals(testHead.id, reference.revision)
            val before = repo.backup().entries
            val reader = ProofSourceReader(db)
            assertEquals(ProofSourceStatus.EXACT_CURRENT, reader.read(reference).status)
            assertEquals(ProofSourceStatus.REVISION_MISMATCH, reader.read(reference.copy(revision = activityHead.id)).status)
            assertEquals(ProofSourceStatus.REVISION_MISMATCH, reader.read(reference.copy(at = test.at + 1)).status)
            assertEquals(before, repo.backup().entries)
        } finally { db.close(); context.deleteDatabase("p.db") }
    }

    @Test fun aCanonicalHangScoreOpensItsExactSourceAndForgedReferencesStayRejected() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, "p.db").build()
        val now = 1_800_000_000_000L
        val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val pack = ContentPack.load()
        val protocol = pack.tests.single { it.id == "hang_max" }
        val at = now - 86_400_000L
        val created = at - 600_000L
        val id = "SYNTHETIC-canonical-proof"
        fun clock(wall: Long) = BenchmarkClock(wall, 10_000 + wall - created, "SYNTHETIC-proof-boot")
        try {
            val conditions = BenchmarkConditions("pronation", warmupDose = 1)
            val run = BenchmarkRun(id, protocol, conditions, created,
                BenchmarkPlanning.warmup(protocol, conditions.warmupDose, conditions.course),
                "SYNTHETIC-recorded-preparation", warmupClock = clock(created))
            repo.startBenchmark(run, repo.current().map { it.id }.toSet())
            suspend fun apply(action: BenchmarkAction) = repo.actBenchmark(action, repo.current().map { it.id }.toSet())
            var elapsed = 0L
            run.warmup.forEachIndexed { index, step ->
                elapsed += (step.seconds?.toLong() ?: step.reps?.let { it * 3L } ?: 20L) * 1000
                check(elapsed < 600_000)
                val current = created + elapsed
                apply(BenchmarkAction("$id-w$index", id, BenchmarkActionKind.WARMUP_DONE, clock(current),
                    BenchmarkWarmupFact(step.id, current, step.reps, step.seconds, true, step.distanceM)))
            }
            apply(BenchmarkAction("$id-begin", id, BenchmarkActionKind.BEGIN, clock(at)))
            apply(BenchmarkAction("$id-stop", id, BenchmarkActionKind.STOP, clock(at + 40_000)))
            apply(BenchmarkAction("$id-save", id, BenchmarkActionKind.SAVE, clock(at + 41_000),
                value = 40.0, seconds = 40.0, respected = true))
            val before = repo.backup().entries
            assertTrue(BenchmarkReducer.journalIssues(before).toString(), BenchmarkReducer.journalIssues(before).isEmpty())
            val heads = repo.current()
            val testHead = heads.single { it.kind == "test" && it.entity == id }
            val activityHead = heads.single { it.kind == "activity" && it.entity == id }
            val payload = Codec.json.decodeFromString(TestResult.serializer(), testHead.payload)
            val selection = CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
                metric = protocol.metric, conditions = mapOf("protocol" to protocol.id,
                    "protocol_version" to protocol.version, "grip" to "pronation", "load" to "bodyweight"))
            val project = CheminProjector.project(AmbitionUnderstanding.understand(
                "Tenir un dead hang de 60 secondes en pronation"), repo.ambitionFacts(pack, now),
                mapOf("a0/muscle.grip_endurance" to selection))
            val state = project.capacities.states.single { it.selection == selection }
            assertEquals(CapacityNature.MEASUREMENT, state.nature)
            val reference = state.sources.single { it.kind == "test" }
            println("CANONICAL_PROOF reference=$reference header=${testHead.id}/${testHead.entity}/${testHead.at} " +
                "payload=${payload.id}/${payload.at} activityRevision=${activityHead.id} " +
                "referencedKind=${heads.singleOrNull { it.id == reference.revision }?.kind}")
            val exactReference = SourceRef("test", payload.id, testHead.id, payload.at)
            val direct = ProofSourceReader(db).read(exactReference)
            println("CANONICAL_PROOF correctHeaderReference=${direct.status}, c3Reference=${ProofSourceReader(db).read(reference).status}")
            assertEquals(ProofSourceStatus.EXACT_CURRENT, direct.status)
            assertEquals(testHead.id, reference.revision)
            val activityReferences = state.evidence.flatMap { it.evidence.sources }
                .filter { it.kind == "activity" && it.id == id }
            assertTrue(activityReferences.isNotEmpty())
            assertTrue(activityReferences.toString(), activityReferences.all { it.revision == activityHead.id })
            assertEquals(payload.id, reference.id)
            assertEquals(payload.at, reference.at)
            val reader = ProofSourceReader(db)
            assertEquals(ProofSourceStatus.REVISION_MISMATCH, reader.read(reference.copy(at = payload.at + 1)).status)
            assertEquals(ProofSourceStatus.REVISION_MISMATCH, reader.read(reference.copy(revision = activityHead.id)).status)
            val read = reader.read(reference)
            println("CANONICAL_PROOF exact=${read.status}")
            assertEquals(ProofSourceStatus.EXACT_CURRENT, read.status)
            val observed = withTimeout(10_000) { reader.observe(reference).first() }
            assertEquals(ProofSourceStatus.EXACT_CURRENT, observed.status)
            assertEquals(payload, Codec.json.decodeFromString(TestResult.serializer(), observed.entry!!.payload))
            assertEquals(before, repo.backup().entries)
        } finally { db.close(); context.deleteDatabase("p.db") }
    }
}

package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c5.D35ManualProtocols
import com.programmesport.chemin.c5.ManualBenchmarkProtocols
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ManualTestRepositoryTest {
    private val pack get() = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
    private fun test(body: suspend (Repository, LocalDatabase, String) -> Unit) = runBlocking {
        // Each method has its own Robolectric directory; keep native SQLite paths below Windows MAX_PATH.
        val name = "s.db"; val db = open(name)
        try { body(Repository(db, clock), db, name) } finally { db.close(); context.deleteDatabase(name) }
    }
    private fun result(id: String = "SYNTHETIC-result") = TestResult(id, "side_plank_hold", 30.0, now - 1000,
        true, true, context = "standardized", version = D35ManualProtocols.VERSION, attempt = null,
        conditions = D35ManualProtocols.benchmarkConditions(ManualProtocolConditions("side_plank_hold", side = "left")))
    private suspend fun refuse(block: suspend () -> Unit) {
        try { block(); fail("Expected refusal") } catch (_: IllegalArgumentException) { }
    }

    @Test fun newFactAndIdenticalRetryAfterReopenProduceExactlyOneCanonicalTest() = test { repo, db, name ->
        val value = result()
        val first = repo.appendManualTest(pack, value)
        assertEquals("test", first.kind); assertEquals("manual", first.source); assertEquals(value.id, first.sourceId)
        assertEquals(value, Codec.json.decodeFromString<TestResult>(first.payload))
        assertEquals(first, repo.appendManualTest(pack, value))
        assertEquals(listOf(first), repo.backup().entries)
        assertTrue(repo.currentKinds(setOf("activity", "session", "benchmark", "observation")).isEmpty())
        db.close()
        val reopened = open(name)
        try {
            val fresh = Repository(reopened, clock)
            assertEquals(first, fresh.appendManualTest(pack, value))
            assertEquals(listOf(first), fresh.backup().entries)
        } finally { reopened.close() }
    }

    @Test fun deletedIdentityGuidedAttemptAndExistingForeignResultCanNeverBeReplaced() = test { repo, _, _ ->
        val removed = result("SYNTHETIC-deleted")
        repo.appendManualTest(pack, removed); repo.delete("test", removed.id)
        val deleted = repo.backup().entries
        refuse { repo.appendManualTest(pack, removed) }; assertEquals(deleted, repo.backup().entries)
        val foreign = result("SYNTHETIC-existing")
        repo.put("test", foreign.id, Codec.json.encodeToString(foreign), foreign.at)
        val existing = repo.backup().entries
        refuse { repo.appendManualTest(pack, foreign) }; assertEquals(existing, repo.backup().entries)
        val p = pack.tests.single { it.id == "pushup_120" }
        val run = BenchmarkRun("SYNTHETIC-guided", p, BenchmarkConditions("SYNTHETIC fixed setup", warmupDose = 3),
            now, BenchmarkPlanning.warmup(p, 3), "SYNTHETIC reference", warmupClock = BenchmarkClock(now, 10000, "SYNTHETIC-boot"))
        repo.startBenchmark(run, repo.current().map { it.id }.toSet())
        val guided = repo.backup().entries
        refuse { repo.appendManualTest(pack, result(run.id)) }; assertEquals(guided, repo.backup().entries)
        assertFalse(repo.currentKinds(setOf("test")).any { it.entity == run.id })
    }

    @Test fun invalidProtocolConditionsAttestationsFutureOrGuidedShapeWriteNothing() = test { repo, _, _ ->
        val value = result()
        val invalid = listOf(value.copy(id = ""), value.copy(value = Double.NaN), value.copy(value = -1.0),
            value.copy(value = 91.0), value.copy(at = now + 1), value.copy(warmupDone = false),
            value.copy(respected = false), value.copy(attempt = value.id), value.copy(version = "SYNTHETIC-obsolete"),
            value.copy(protocol = "pushup_120"), value.copy(conditions = value.conditions!!.copy(manual = null)))
        invalid.forEach { bad -> refuse { repo.appendManualTest(pack, bad) } }
        assertTrue(repo.backup().entries.isEmpty())
        assertTrue(repo.current().isEmpty())
    }

    @Test fun concurrentDifferentPayloadsWithOneIdentityCommitOnlyOneFact() = test { repo, _, _ ->
        val candidates = listOf(result(), result().copy(value = 31.0))
        val attempts = coroutineScope { candidates.map { value -> async(Dispatchers.Default) {
            runCatching { repo.appendManualTest(pack, value) }
        } }.awaitAll() }
        candidates.forEach { assertNotNull(ManualBenchmarkProtocols.qualified(pack, it, now)) }
        val written = attempts.mapNotNull { it.getOrNull() }
        assertEquals(1, written.size)
        val refused = attempts.mapNotNull { it.exceptionOrNull() }
        assertEquals(1, refused.size)
        assertTrue("The other admissible payload must conflict, not hide a storage failure: ${refused.single().javaClass.name}",
            refused.single() is IllegalArgumentException)
        assertEquals(written, repo.backup().entries)
        val accepted = Codec.json.decodeFromString<TestResult>(written.single().payload)
        assertTrue(accepted in candidates)
        assertEquals(written.single(), repo.appendManualTest(pack, accepted))
        assertEquals(1, repo.backup().entries.size)
        assertTrue(repo.currentKinds(setOf("activity", "session", "benchmark")).isEmpty())
    }
}

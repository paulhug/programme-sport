package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35, 36], application = TestSportApplication::class)
class BenchmarkIntegrationTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private val now = 1800000000000L

    private fun clock(ms: Long = 0) = BenchmarkClock(now + ms, 10000 + ms, "boot")

    private fun attempt(): BenchmarkRun {
        val p = ContentPack.load().tests.first { it.id == "pushup_120" }
        return BenchmarkRun(
            "benchmark",
            p,
            BenchmarkConditions("Cible fixe 90°, mêmes appuis", null, 3),
            now,
            BenchmarkPlanning.warmup(p, 3),
            "ref",
            warmupClock = clock(),
        )
    }

    private fun db() =
        Room.inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext<Context>(),
                LocalDatabase::class.java,
            )
            .build().also(restoreOwner::attach)

    private suspend fun apply(repo: Repository, action: BenchmarkAction) =
        repo.actBenchmark(action, repo.current().map { it.id }.toSet())

    private suspend fun ready(repo: Repository): BenchmarkRun {
        val run = attempt()
        repo.startBenchmark(run, repo.current().map { it.id }.toSet())
        run.warmup.forEachIndexed { n, s ->
            apply(
                repo,
                BenchmarkAction(
                    "w$n",
                    run.id,
                    BenchmarkActionKind.WARMUP_DONE,
                    clock((n + 1) * 65000L),
                    BenchmarkWarmupFact(s.id, now + (n + 1) * 65000L, s.reps, s.seconds, true),
                ),
            )
        }
        apply(repo, BenchmarkAction("b", run.id, BenchmarkActionKind.BEGIN, clock(540000)))
        return Snapshot(repo.current(), true).liveBenchmark!!
    }

    @Test
    fun ResumeCorrectDeleteAndRestoreKeepExactlyOneLinkedActivityAndScore(): Unit = runBlocking {
        val db = db()
        val repo = Repository(db)
        try {
            val live = ready(repo)
            val saved = repo.backup()
            repo.reset()
            repo.restore(Journal.inspect(Codec.json.encodeToString(saved)))
            assertEquals(live, Snapshot(repo.current(), true).liveBenchmark)
            assertTrue(Snapshot(repo.current(), true).tests.isEmpty())
            apply(repo, BenchmarkAction("stop", live.id, BenchmarkActionKind.STOP, clock(660000)))
            val action =
                BenchmarkAction(
                    "save",
                    live.id,
                    BenchmarkActionKind.SAVE,
                    clock(670000),
                    value = 25.0,
                    seconds = 120.0,
                    reps60 = 15,
                    respected = true,
                )
            apply(repo, action)
            val once = repo.backup()
            apply(repo, action)
            assertEquals(once.entries, repo.backup().entries)
            assertEquals(25.0, Snapshot(repo.current(), true).tests.single().value, 0.0)
            apply(
                repo,
                action.copy(
                    id = "correct",
                    kind = BenchmarkActionKind.CORRECT,
                    value = 24.0,
                    correctionReason = "Une répétition comptée deux fois",
                ),
            )
            val updated = Snapshot(repo.current(), true)
            assertEquals(1, updated.activities.size)
            assertEquals(24, updated.activities.single().sets.last().reps)
            assertEquals(24.0, updated.tests.single().value, 0.0)
            assertEquals(
                listOf("Une répétition comptée deux fois"),
                updated.benchmarks.single().corrections,
            )
            assertTrue(
                repo
                    .backup()
                    .entries
                    .filter { it.kind == "test" }
                    .any { Codec.json.decodeFromString<TestResult>(it.payload).value == 25.0 }
            )
            val coherent = Journal.inspect(Codec.json.encodeToString(repo.backup()))
            val beforeRejectedEdit = repo.backup()
            val rejected =
                assertThrows(IllegalStateException::class.java) {
                    runBlocking {
                        repo.put(
                            "activity",
                            live.id,
                            Codec.json.encodeToString(
                                updated.activities.single().copy(notes = "edit")
                            ),
                        )
                    }
                }
            assertTrue(rejected.message!!.contains("Corrigez le score depuis le test guidé"))
            assertEquals(beforeRejectedEdit.entries, repo.backup().entries)
            repo.delete("activity", live.id)
            assertTrue(Snapshot(repo.current(), true).tests.isEmpty())
            assertTrue(Snapshot(repo.current(), true).benchmarks.isEmpty())
            val deleted = repo.backup()
            val conflict = assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repo.restore(coherent) }
            }
            assertEquals("RESTORE_DELETED_ENTITY_CONFLICT", conflict.message)
            assertEquals("Rejected restore must be atomic", deleted.entries, repo.backup().entries)
            // The coherent backup remains restorable into a fresh database; an older
            // snapshot must not undo a deletion in the current database.
            val restoredDb = db()
            try {
                val restored = Repository(restoredDb)
                restored.restore(coherent)
                assertEquals(updated.entries, restored.current())
                assertEquals(1, Snapshot(restored.current(), true).activities.size)
                assertEquals(1, Snapshot(restored.current(), true).tests.size)
            } finally { restoredDb.close() }
        } finally {
            db.close()
        }
    }

    @Test
    fun PainStopsCurrentTestAndBackupTamperingNeverReplacesTheJournal(): Unit = runBlocking {
        val db = db()
        val repo = Repository(db)
        try {
            val live = ready(repo)
            val pain = Pain("p", "coude", "gauche", 3, now, "Pendant le test", emptySet())
            repo.put("pain", pain.id, Codec.json.encodeToString(pain))
            val stopped = Snapshot(repo.current(), true).liveBenchmark!!
            assertEquals(BenchmarkStage.REVIEW, stopped.stage)
            assertTrue(stopped.interrupted)
            assertFalse(stopped.clockReliable)
            apply(
                repo,
                BenchmarkAction(
                    "save",
                    live.id,
                    BenchmarkActionKind.SAVE,
                    clock(670000),
                    value = 12.0,
                    seconds = 80.0,
                    reps60 = 10,
                    respected = true,
                ),
            )
            assertEquals("free", Snapshot(repo.current(), true).tests.single().context)
            val before = repo.backup()
            val tampered = before.copy(entries = before.entries.filter { it.kind != "test" })
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repo.restore(tampered) }
            }
            assertEquals(before.entries, repo.backup().entries)
        } finally {
            db.close()
        }
    }

    @Test
    fun TestAndSessionStartsAreExclusiveAndStaleStageActionsCannotCommit(): Unit = runBlocking {
        val db = db()
        val repo = Repository(db)
        try {
            val revisions = repo.current().map { it.id }.toSet()
            repo.startBenchmark(attempt(), revisions)
            val plan = ContentPack.load().templates.first()
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repo.start(
                        SessionReducer.start("session", plan, now),
                        Decision("decision", now, plan.id, emptyList()),
                    )
                }
            }
            val old = repo.current().map { it.id }.toSet()
            repo.put("settings", "settings", Codec.json.encodeToString(Settings(easyPace = 400)))
            val a =
                BenchmarkAction(
                    "w",
                    attempt().id,
                    BenchmarkActionKind.WARMUP_DONE,
                    clock(240000),
                    BenchmarkWarmupFact("walk", now + 240000, seconds = 240, easy = true),
                )
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repo.actBenchmark(a, old) }
            }
            assertTrue(Snapshot(repo.current(), true).liveBenchmark!!.warmupFacts.isEmpty())
            apply(
                repo,
                BenchmarkAction("end", attempt().id, BenchmarkActionKind.DISCARD, clock(250000)),
            )
            repo.start(
                SessionReducer.start("session", plan, now),
                Decision("decision", now, plan.id, emptyList()),
            )
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repo.startBenchmark(
                        attempt().copy(id = "other"),
                        repo.current().map { it.id }.toSet(),
                    )
                }
            }
        } finally {
            db.close()
        }
    }
}

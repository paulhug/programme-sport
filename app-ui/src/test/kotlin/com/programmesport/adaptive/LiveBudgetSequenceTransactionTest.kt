package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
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
class LiveBudgetSequenceTransactionTest {
    private val pack = ContentPack.load()
    private val clock = BenchmarkClock(1_800_000_000_000, 1000, "SYNTHETIC-budget-boot")
    private fun source(): Session {
        val base = pack.templates.single { it.id == "foundation" }
        val warm = base.steps.first { it.block == Block.WARMUP }
        val current = base.steps.single { it.exercise == "wall_pushup" }.copy(rest = 90, dependsOn = setOf(warm.id))
        val futures = listOf("squat", "bridge").mapIndexed { i, id -> base.steps.single { it.exercise == id }.copy(
            id = "SYNTHETIC-future-$i", sets = 4, reps = 20, rest = 120, dependsOn = setOf(warm.id)) }
        val plan = base.copy(steps = listOf(warm, current) + futures + base.steps.last { it.block == Block.COOLDOWN })
        val initial = SessionReducer.start("SYNTHETIC-budget-session", plan, clock.wall, clock).copy(
            stage = Stage.WORK, current = current.id, done = setOf(warm.id))
        val result = SetResult("SYNTHETIC-actual", current.id, current.exercise, current.block, 1,
            clock.wall, current.load, reps = 5, rpe = 8.0)
        return SessionReducer.apply(initial, Action("SYNTHETIC-record", initial.id, ActionKind.VALIDATE,
            clock.wall, clock.mono, clock.boot, result))
    }
    private fun test(block: suspend (Repository, LocalDatabase, Session, LiveBudgetReview, Set<String>) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(clock.wall), ZoneOffset.UTC))
            val source = source()
            repo.put("session", source.id, Codec.json.encodeToString(source), source.started,
                source = "manual", sourceId = "SYNTHETIC-session-origin")
            val snapshot = Snapshot(repo.current(), true)
            val input = snapshot.input(pack)
            val shown = LiveBudgetAdaptation.propose(pack, input, source, 12, LiveBudgetBasis.REMAINING, clock)
            assertEquals(2, shown.edits.size)
            val review = LiveBudgetAdaptation.review(pack, input, source, shown, 12, LiveBudgetBasis.REMAINING, clock, clock)
            block(repo, db, source, review, snapshot.entries.map { it.id }.toSet())
        } finally { db.close() }
    }

    @Test fun twoEditsHaveOneDurableRevisionAndOneUndoAfterReopening() = test { repo, db, source, review, heads ->
        val before = repo.backup().entries
        val sourceHead = repo.current().single { it.kind == "session" }
        assertEquals(SessionCommit.APPLIED, repo.commitLiveBudget(review, heads, pack, { clock }, listOf("SYNTHETIC-budget-1", "SYNTHETIC-budget-2")))
        assertEquals(before.size + 1, repo.backup().entries.size)
        val reopened = Repository(db, Clock.fixed(Instant.ofEpochMilli(clock.wall), ZoneOffset.UTC))
        val actual = requireNotNull(reopened.activeSession())
        assertEquals(review.finalPlan, actual.plan)
        assertEquals(2, actual.timelineActions.count { it.kind == ActionKind.EDIT_PLAN })
        assertEquals(source.actual, actual.actual)
        assertEquals(source.current, actual.current)
        assertEquals(source.timer, actual.timer)
        assertNull(actual.finished)
        assertTrue(Snapshot(reopened.current(), true).activities.isEmpty())
        val head = reopened.current().single { it.kind == "session" }
        assertEquals(sourceHead.id, head.supersedes)
        assertEquals(sourceHead.source, head.source)
        assertEquals(sourceHead.sourceId, head.sourceId)
        assertEquals(SessionCommit.REPLAY, reopened.commitLiveBudget(review, heads, pack, { clock }, listOf("SYNTHETIC-budget-1", "SYNTHETIC-budget-2")))
        assertEquals(before.size + 1, reopened.backup().entries.size)
        val undo = Action("SYNTHETIC-budget-undo", source.id, ActionKind.UNDO_PLAN_EDIT, clock.wall, clock.mono, clock.boot)
        assertEquals(SessionCommit.APPLIED, reopened.act(undo, reopened.current().map { it.id }.toSet(), SessionRevision.of(actual)))
        val undone = requireNotNull(reopened.activeSession())
        assertEquals(source.plan, undone.plan)
        assertEquals(source.actual, undone.actual)
        assertEquals(source.timer, undone.timer)
        assertEquals(source.retired, undone.retired)
        assertEquals(source.skipped, undone.skipped)
    }

    @Test fun insertFailureClockExpiryAndAConcurrentCorrectionNeverLeaveAPartialReduction() = test { repo, db, source, review, heads ->
        val before = repo.backup().entries
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_budget BEFORE INSERT ON journal WHEN NEW.kind='session' BEGIN SELECT RAISE(ABORT,'SYNTHETIC'); END")
        assertThrows(Exception::class.java) { runBlocking {
            repo.commitLiveBudget(review, heads, pack, { clock }, listOf("failed-one", "failed-two"))
        } }
        assertEquals(before, repo.backup().entries)
        assertEquals(source, repo.activeSession())
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_budget")
        assertThrows(IllegalArgumentException::class.java) { runBlocking {
            repo.commitLiveBudget(review, heads, pack, { clock.copy(mono = clock.mono + 720_000, wall = clock.wall + 720_000) }, listOf("late-one", "late-two"))
        } }
        assertEquals(before, repo.backup().entries)
        val corrected = source.actual.single().copy(rpe = 7.5)
        repo.act(Action("SYNTHETIC-correction", source.id, ActionKind.EDIT_RESULT, clock.wall, clock.mono, clock.boot,
            corrected, corrected.id))
        val afterCorrection = repo.backup().entries
        assertEquals(SessionCommit.STALE, repo.commitLiveBudget(review, heads, pack, { clock }, listOf("stale-one", "stale-two")))
        assertEquals(afterCorrection, repo.backup().entries)
        assertEquals(listOf(corrected), repo.activeSession()!!.actual)
        assertEquals(source.plan, repo.activeSession()!!.plan)
        assertEquals(source.timer, repo.activeSession()!!.timer)
        assertFalse(repo.activeSession()!!.actions.any { it in setOf("failed-one", "failed-two", "late-one", "late-two", "stale-one", "stale-two") })
    }

    @Test fun anAdmittedBudgetOutlivesItsScreenAndPublishesOneCueForTheWholeCommit() = test { repo, _, source, review, heads ->
        val admitted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val store = object : ActiveSessionStore {
            override fun observeActiveSession() = repo.observeActiveSession()
            override suspend fun commitSession(command: SessionCommand) = repo.commitSession(command)
            override suspend fun commitLiveBudget(review: LiveBudgetReview, expectedHeads: Set<String>, pack: Pack,
                readClock: () -> BenchmarkClock, actionIds: List<String>): SessionCommit {
                admitted.complete(Unit)
                release.await()
                return repo.commitLiveBudget(review, expectedHeads, pack, readClock, actionIds)
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val runtime = ActiveSessionRuntime(store, SessionClock { clock }, scope)
        val cues = java.util.concurrent.CopyOnWriteArrayList<SessionCue>()
        val collector = scope.launch(start = CoroutineStart.UNDISPATCHED) { runtime.cues.collect { cues.add(it) } }
        try {
            runtime.restore()
            withTimeout(5000) { runtime.state.first { it.session == source } }
            val owner = runtime.attach()
            val command = scope.async { runtime.budget(review, heads, pack, owner) }
            withTimeout(5000) { admitted.await() }
            runtime.detach(owner)
            release.complete(Unit)
            assertEquals(RuntimeCommandStatus.APPLIED, withTimeout(5000) { command.await() })
            val canonical = requireNotNull(repo.activeSession())
            assertEquals(canonical, runtime.state.value.session)
            assertEquals(review.finalPlan, canonical.plan)
            withTimeout(5000) { while (cues.isEmpty()) yield() }
            assertEquals(1, cues.size)
            assertEquals(ActionKind.EDIT_PLAN, cues.single().kind)
            assertEquals(canonical.timelineActions.last().id, cues.single().actionId)
            val admittedAgain = runtime.attach()
            assertEquals(RuntimeCommandStatus.STALE, runtime.budget(review, heads, pack, admittedAgain))
            assertEquals(1, cues.size)
            assertEquals(RuntimeCommandStatus.DETACHED, runtime.budget(review, heads, pack, owner))
            assertEquals(1, cues.size)
            assertEquals(source.actual, canonical.actual)
            assertEquals(source.timer, canonical.timer)
            assertNull(canonical.finished)
        } finally { collector.cancel(); runtime.release(); scope.cancel() }
    }

}

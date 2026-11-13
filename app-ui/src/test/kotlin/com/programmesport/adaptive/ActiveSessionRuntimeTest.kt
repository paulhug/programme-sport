package com.programmesport.adaptive

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Room/SQLite JVM recovery; deliberately no claim of SQLCipher JNI or OS process death. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], manifest = Config.NONE, application = RuntimeTestApplication::class)
class ActiveSessionRuntimeTest {
    private val plan = ContentPack.load().templates.first { it.id == "foundation" }
    private class Clock : SessionClock {
        @Volatile var value = BenchmarkClock(100000, 1000, "boot")
        override fun now() = value
    }
    private suspend fun fixture(transform: (Session) -> Session = { it }, body: suspend (Repository, ActiveSessionRuntime, Clock, CoroutineScope, LocalDatabase) -> Unit) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(app, LocalDatabase::class.java).build()
        val repo = Repository(db)
        val clock = Clock()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val runtime = ActiveSessionRuntime(repo, clock, scope)
        try {
            val s = transform(SessionReducer.start("s", plan, clock.value.wall, clock.value))
            repo.start(s, Decision("d", s.started, plan.id, emptyList()))
            runtime.restore()
            withTimeout(5000) { runtime.state.first { it.session != null } }
            body(repo, runtime, clock, scope, db)
        } finally { runtime.release(); scope.cancel(); db.close() }
    }
    private suspend fun active(repo: Repository) = requireNotNull(repo.activeSession())
    private fun result(s: Session, id: String = "result"): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult(id, step.id, step.exercise, step.block, s.actual.count { it.step == step.id } + 1,
            100000, step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide)
    }
    private suspend fun changed(runtime: ActiveSessionRuntime, count: Int) = withTimeout(5000) {
        runtime.state.first { it.session?.actions?.size == count }
    }

    @Test fun attachDetachAndNewOwnerKeepDurableSessionAndClock() = runBlocking {
        fixture { repo, rt, clock, _, _ ->
            val one = rt.attach(); val two = rt.attach()
            rt.detach(one)
            clock.value = clock.value.copy(mono = 301000, wall = 1)
            assertEquals("s", active(repo).id)
            assertEquals(300000L, rt.duration(active(repo)).exactMillis)
            assertEquals(1, rt.resourceCounts()["owners"])
            assertEquals(1, rt.resourceCounts()["observers"])
            assertFalse(rt.attached(one)); assertTrue(rt.attached(two))
        }
    }
    @Test fun fiftyReplaysThroughTwoRuntimesCreateOneResultAndOneEvent() = runBlocking {
        fixture { repo, rt, _, scope, db ->
            val other = ActiveSessionRuntime(Repository(db), rt.clock, scope)
            val s = active(repo); val command = rt.action(s, ActionKind.VALIDATE, result(s), id = "committed")
            val outcomes = coroutineScope { (1..50).map { i -> async(Dispatchers.Default) {
                (if (i % 2 == 0) rt else other).command(command)
            } }.awaitAll() }
            assertEquals(1, outcomes.count { it == RuntimeCommandStatus.APPLIED })
            assertEquals(49, outcomes.count { it == RuntimeCommandStatus.REPLAY })
            assertEquals(1, active(repo).actual.size)
            assertEquals(2, repo.backup().entries.count { it.kind == "session" })
            other.release()
        }
    }
    @Test fun differentTapIdsAgainstSameRevisionCannotConsumeTwoSets() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val s = active(repo)
            val outcomes = coroutineScope { listOf("first", "second").map { id -> async(Dispatchers.Default) {
                rt.command(rt.action(s, ActionKind.VALIDATE, result(s, id), id = id))
            } }.awaitAll() }
            assertEquals(1, outcomes.count { it == RuntimeCommandStatus.APPLIED })
            assertEquals(1, outcomes.count { it == RuntimeCommandStatus.STALE })
            assertEquals(1, active(repo).actual.size)
        }
    }
    @Test fun screenAndNotificationPauseThenRepeatedResumeAreIdempotent() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val s = active(repo)
            val outcomes = coroutineScope { listOf("screen", "notification").map { id -> async {
                rt.command(rt.action(s, ActionKind.PAUSE, id = id))
            } }.awaitAll() }
            assertEquals(1, outcomes.count { it == RuntimeCommandStatus.APPLIED })
            assertEquals(1, outcomes.count { it == RuntimeCommandStatus.NO_CHANGE })
            val paused = active(repo)
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(paused, ActionKind.RESUME)))
            assertEquals(RuntimeCommandStatus.NO_CHANGE, rt.command(rt.action(paused, ActionKind.RESUME)))
            assertEquals(2, active(repo).timelineActions.size)
        }
    }
    @Test fun staleResumeFromAnEarlierPauseCannotResumeANewPause() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            rt.command(rt.action(active(repo), ActionKind.PAUSE))
            val old = active(repo)
            rt.command(rt.action(old, ActionKind.RESUME))
            rt.command(rt.action(active(repo), ActionKind.PAUSE))
            assertEquals(RuntimeCommandStatus.STALE, rt.command(rt.action(old, ActionKind.RESUME)))
            assertEquals(Stage.PAUSED, active(repo).stage)
        }
    }
    @Test fun finishAndAbortRepeatedHaveOneActivityAndNoZombieObserver() = runBlocking {
        for (kind in listOf(ActionKind.FINISH, ActionKind.ABORT)) fixture { repo, rt, _, _, _ ->
            val s = active(repo); val c = rt.action(s, kind)
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(c))
            assertEquals(RuntimeCommandStatus.REPLAY, rt.command(c))
            assertEquals(RuntimeCommandStatus.NO_CHANGE, rt.command(rt.action(s, kind)))
            withTimeout(5000) { rt.state.first { it.status == ActiveSessionStatus.IDLE } }
            assertNull(repo.activeSession())
            assertEquals(1, repo.backup().entries.count { it.kind == "activity" })
            withTimeout(5000) { while (rt.resourceCounts()["observers"] != 0) yield() }
        }
    }
    @Test fun destroyedOwnerCannotWriteOrClaimACueForNewActivity() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val old = rt.attach(); val newer = rt.attach(); val c = rt.action(active(repo), ActionKind.PAUSE)
            rt.detach(old)
            assertEquals(RuntimeCommandStatus.DETACHED, rt.command(c, old))
            assertTrue(active(repo).actions.isEmpty())
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(c, newer))
            assertFalse(rt.claim(SessionCue(c.action.id, ActionKind.PAUSE), old))
            assertTrue(rt.claim(SessionCue(c.action.id, ActionKind.PAUSE), newer))
            assertFalse(rt.claim(SessionCue(c.action.id, ActionKind.PAUSE), newer))
        }
    }
    @Test fun cancellingActivityAwaitDoesNotCancelAcceptedAtomicWrite() = runBlocking {
        fixture { repo, rt, _, scope, _ ->
            val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
            val store = object : ActiveSessionStore {
                override fun observeActiveSession() = repo.observeActiveSession()
                override suspend fun commitSession(command: SessionCommand): SessionCommit {
                    entered.complete(Unit); release.await(); return repo.commitSession(command)
                }
            }
            val independent = ActiveSessionRuntime(store, rt.clock, scope)
            val caller = launch { independent.command(independent.action(active(repo), ActionKind.VALIDATE, result(active(repo)))) }
            withTimeout(5000) { entered.await() }
            caller.cancelAndJoin(); release.complete(Unit)
            withTimeout(5000) { repo.observeActiveSession().first { it?.actual?.size == 1 } }
            assertEquals(1, active(repo).actual.size); independent.release()
        }
    }
    @Test fun repositoryRecreatedDuringWriteReplaysReceiptRatherThanResult() = runBlocking {
        fixture { repo, rt, _, scope, db ->
            val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
            val store = object : ActiveSessionStore {
                override fun observeActiveSession() = repo.observeActiveSession()
                override suspend fun commitSession(command: SessionCommand): SessionCommit {
                    entered.complete(Unit); release.await(); return repo.commitSession(command)
                }
            }
            val old = ActiveSessionRuntime(store, rt.clock, scope)
            val s = active(repo); val c = rt.action(s, ActionKind.VALIDATE, result(s))
            val pending = async { old.command(c) }; entered.await()
            val fresh = ActiveSessionRuntime(Repository(db), rt.clock, scope)
            assertEquals(RuntimeCommandStatus.APPLIED, fresh.command(c))
            release.complete(Unit)
            assertEquals(RuntimeCommandStatus.REPLAY, pending.await())
            assertEquals(1, active(repo).actual.size); old.release(); fresh.release()
        }
    }
    @Test fun staleFinishMustBeRecheckedAfterLastResultWrite() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val s = active(repo); val finish = rt.action(s, ActionKind.FINISH)
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(s, ActionKind.VALIDATE, result(s))))
            assertEquals(RuntimeCommandStatus.STALE, rt.command(finish))
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(active(repo), ActionKind.FINISH)))
            val activity = Snapshot(repo.current(), true).activities.single()
            assertEquals(1, activity.sets.size)
        }
    }
    @Test fun pauseAndStepAtSameClockUseRevisionInsteadOfTimeHeuristic() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val s = active(repo)
            rt.command(rt.action(s, ActionKind.VALIDATE, result(s)))
            val rest = active(repo)
            val outcomes = coroutineScope { listOf(ActionKind.PAUSE, ActionKind.READY).map { kind -> async {
                rt.command(rt.action(rest, kind))
            } }.awaitAll() }
            assertEquals(1, outcomes.count { it == RuntimeCommandStatus.APPLIED })
            assertEquals(1, outcomes.count { it == RuntimeCommandStatus.STALE })
            assertEquals(1, active(repo).actual.size)
        }
    }
    @Test fun invalidRestoredStateAndUnknownSchemaFailClosedWithoutReset() = runBlocking {
        val clock = Clock(); val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val invalid = SessionReducer.start("s", plan, 100000, clock.now()).copy(timing = SessionTiming(clock.now(), schema = 99))
        val store = object : ActiveSessionStore {
            override fun observeActiveSession() = flowOf(invalid)
            override suspend fun commitSession(command: SessionCommand) = error("must not write")
        }
        val rt = ActiveSessionRuntime(store, clock, scope)
        try {
            rt.restore()
            withTimeout(5000) { rt.state.first { it.status == ActiveSessionStatus.INVALID_DATA } }
            assertNull(rt.state.value.session)
            assertEquals(99, invalid.timing!!.schema)
        } finally { rt.release(); scope.cancel() }
    }
    @Test fun legacySessionRestoresWithExplicitUnknownTotal() = runBlocking {
        val clock = Clock(); val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val legacy = SessionReducer.start("s", plan, 100000)
        val rt = ActiveSessionRuntime(object : ActiveSessionStore {
            override fun observeActiveSession() = flowOf(legacy)
            override suspend fun commitSession(command: SessionCommand) = SessionCommit.CLOSED
        }, clock, scope)
        try {
            rt.restore(); withTimeout(5000) { rt.state.first { it.session != null } }
            assertEquals(SessionClockIssue.LEGACY_NO_ORIGIN, rt.duration(legacy).issue)
        } finally { rt.release(); scope.cancel() }
    }
    @Test fun liveAddReplaceRemoveReorderAndUndoAreObservedFromSameJournal() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            var s = active(repo)
            val main = s.plan.steps.first { it.block == Block.MAIN }
            val added = main.copy(id = "added", dependsOn = emptySet(), sets = 1, adjustment = null, prepares = null)
            val edits = listOf(PlanEdit(PlanEditKind.ADD, step = added),
                PlanEdit(PlanEditKind.REPLACE, target = main.id, step = main.copy(id = "replacement", adjustment = null, prepares = null)),
                PlanEdit(PlanEditKind.REMOVE, target = main.id),
                PlanEdit(PlanEditKind.REORDER, order = s.plan.steps.map { it.id }.toMutableList().apply { val one = this[3]; this[3] = this[4]; this[4] = one }))
            for (edit in edits) {
                val revisions = repo.current().map { it.id }.toSet()
                assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(s, ActionKind.EDIT_PLAN, edit = edit, journalRevisions = revisions)))
                s = active(repo); changed(rt, s.actions.size)
                assertEquals(s.plan, rt.state.value.session!!.plan)
                assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(s, ActionKind.UNDO_PLAN_EDIT, journalRevisions = repo.current().map { it.id }.toSet())))
                s = active(repo); changed(rt, s.actions.size)
                assertEquals(plan, s.plan); assertTrue(s.actual.isEmpty())
            }
        }
    }
    @Test fun cueIsNotReplayedAfterRuntimeRestorationAndTwoOwnersClaimOnce() = runBlocking {
        fixture { repo, rt, _, scope, _ ->
            val owner = rt.attach(); val other = rt.attach()
            val cue = async(start = CoroutineStart.UNDISPATCHED) { rt.cues(owner).first() }
            rt.command(rt.action(active(repo), ActionKind.PAUSE), owner)
            val event = withTimeout(5000) { cue.await() }
            assertTrue(rt.claim(event, owner)); assertFalse(rt.claim(event, other))
            rt.release()
            val fresh = ActiveSessionRuntime(repo, rt.clock, scope); val newOwner = fresh.attach()
            withTimeout(5000) { fresh.state.first { it.session != null } }
            assertNull(withTimeoutOrNull(100) { fresh.cues(newOwner).first() })
            fresh.release()
        }
    }
    @Test fun replacingCurrentDurationStepClearsOnlyItsWorkTimerAndKeepsPriorResults() = runBlocking {
        val timed = plan.steps.first { it.block == Block.MOBILITY && it.seconds != null }
        val prior = plan.steps.first()
        val actual = SetResult("prior", prior.id, prior.exercise, prior.block, 1, 100000,
            prior.load, prior.reps, prior.seconds, prior.distanceM, perSide = prior.perSide)
        fixture(transform = { s -> s.copy(current = timed.id, stage = Stage.WORK, actual = listOf(actual),
            done = setOf(prior.id), workTimer = Timer(100000, 1000, "boot", timed.seconds!!)) }) { repo, rt, _, _, _ ->
            val s = active(repo)
            val edit = PlanEdit(PlanEditKind.REPLACE, timed.id, timed.copy(id = "new-duration"))
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(s, ActionKind.EDIT_PLAN, edit = edit,
                journalRevisions = repo.current().map { it.id }.toSet())))
            val updated = active(repo)
            assertNull(updated.workTimer); assertEquals("new-duration", updated.current)
            assertEquals(listOf(actual), updated.actual)
            assertTrue(repo.backup().entries.filter { it.kind == "session" }.any { it.payload.contains("prior") })
        }
    }
    @Test fun duplicateCorrectionHasOneCorrectionStampAndPreservesRawResultVersion() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val s = active(repo); val raw = result(s)
            rt.command(rt.action(s, ActionKind.VALIDATE, raw))
            val before = active(repo); val corrected = raw.copy(rir = 5)
            val command = rt.action(before, ActionKind.EDIT_RESULT, corrected, raw.id, id = "correction")
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(command))
            assertEquals(RuntimeCommandStatus.REPLAY, rt.command(command))
            assertEquals(RuntimeCommandStatus.STALE, rt.command(rt.action(before, ActionKind.EDIT_RESULT, corrected, raw.id)))
            val after = active(repo)
            assertEquals(1, after.corrections.size); assertEquals(raw.id, after.actual.single().id)
            assertEquals(raw.at, after.actual.single().at)
            assertTrue(repo.backup().entries.filter { it.kind == "session" }.any {
                Codec.json.decodeFromString(Session.serializer(), it.payload).actual.contains(raw)
            })
        }
    }
    @Test fun fiveMinuteBackgroundDoesNotGenerateTicksOrJournalWrites() = runBlocking {
        fixture { repo, rt, clock, _, _ ->
            // StateFlow publishes the first session just before its diagnostic counter.
            // Finish that initial observation before measuring additional background work.
            withTimeout(5000) {
                while (rt.diagnostics.snapshot()["durable_snapshot"] == null) yield()
            }
            val before = repo.backup().entries.size
            val snapshots = rt.diagnostics.snapshot()["durable_snapshot"]
            clock.value = clock.value.copy(mono = 301000)
            val session = active(repo)
            val heapBefore = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
            repeat(1000) { assertEquals(300000L, rt.duration(session).exactMillis) }
            val heapAfter = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
            println("SESSION_RUNTIME_RESOURCES simulated_background_ms=300000 projections=1000 heap_delta_bytes=${heapAfter - heapBefore} observers=${rt.resourceCounts()["observers"]} durable_writes=${repo.backup().entries.size - before}")
            assertEquals(before, repo.backup().entries.size)
            assertEquals(snapshots, rt.diagnostics.snapshot()["durable_snapshot"])
            assertEquals(1, rt.resourceCounts()["observers"])
            assertFalse(rt.diagnostics.snapshot().containsKey("tick"))
        }
    }
    @Test fun invalidCommandClockAndMalformedRevisionCannotWrite() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val c = rt.action(active(repo), ActionKind.PAUSE)
            assertEquals(RuntimeCommandStatus.INVALID, rt.command(c.copy(action = c.action.copy(mono = -1))))
            assertEquals(RuntimeCommandStatus.INVALID, rt.command(c.copy(expectedRevision = "bad")))
            assertTrue(active(repo).actions.isEmpty())
        }
    }
    @Test fun actualDatabaseReopenRestoresActionsAndDoesNotDuplicateValidation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        // Robolectric supplies a private directory per method/SDK; retain its real disk reopen
        // without exceeding Windows' native SQLite path limit with a UUID filename.
        val name = "sr.db"
        val clock = Clock(); val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        var rt = ActiveSessionRuntime(Repository(db), clock, scope)
        try {
            val repo = Repository(db); val s = SessionReducer.start("s", plan, 100000, clock.now())
            repo.start(s, Decision("d", s.started, plan.id, emptyList()))
            val c = rt.action(s, ActionKind.VALIDATE, result(s), id = "durable-receipt")
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(c))
            rt.release(); db.close()
            db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            val recreated = Repository(db); rt = ActiveSessionRuntime(recreated, clock, scope)
            rt.restore(); withTimeout(5000) { rt.state.first { it.session != null } }
            assertEquals(RuntimeCommandStatus.REPLAY, rt.command(c))
            assertEquals(1, recreated.activeSession()!!.actual.size)
            assertEquals("s", recreated.activeSession()!!.id)
        } finally { rt.release(); scope.cancel(); db.close(); context.deleteDatabase(name) }
    }
    @Test fun redFlagAddedBeforeCommitBlocksResumeThroughNotificationPath() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            rt.command(rt.action(active(repo), ActionKind.PAUSE))
            val paused = active(repo)
            val pain = Pain("p", "knee", "left", 3, 100000, "rest", emptySet(), redFlag = true)
            repo.put("pain", pain.id, Codec.json.encodeToString(pain), pain.at)
            assertEquals(RuntimeCommandStatus.INVALID, rt.command(rt.action(paused, ActionKind.RESUME)))
            assertEquals(Stage.PAUSED, active(repo).stage)
        }
    }
    @Test fun expiredCueCannotBeReclaimedEvenAfterBoundedBookkeepingEvictsIt() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val owner = rt.attach(); var first: SessionCue? = null
            repeat(132) { index ->
                val c = rt.action(active(repo), if (index % 2 == 0) ActionKind.PAUSE else ActionKind.RESUME)
                assertEquals(RuntimeCommandStatus.APPLIED, rt.command(c, owner))
                if (index == 0) first = SessionCue(c.action.id, c.action.kind)
            }
            assertFalse(rt.claim(requireNotNull(first), owner))
        }
    }
    /**
     * CW-UX27-002. A person's next tap is built from the revision the runtime publishes.
     * Before the fix, `command()` returned APPLIED while `state` still held the superseded
     * revision, so pause → immediate resume composed from it was refused STALE.
     */
    @Test fun pauseThenImmediateResumeFromPublishedStateIsAppliedEveryCycle() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val owner = rt.attach(); val initial = requireNotNull(rt.state.value.session).stage
            repeat(40) { cycle ->
                val shown = requireNotNull(rt.state.value.session)
                val kind = if (shown.stage == Stage.PAUSED) ActionKind.RESUME else ActionKind.PAUSE
                val c = rt.action(shown, kind)
                assertEquals("cycle $cycle $kind", RuntimeCommandStatus.APPLIED, rt.command(c, owner))
                val published = requireNotNull(rt.state.value.session)
                assertTrue("cycle $cycle: $kind not published", c.action.id in published.actions)
                assertEquals(SessionRevision.of(active(repo)), SessionRevision.of(published))
            }
            assertEquals(initial, active(repo).stage)
            assertEquals(40, active(repo).timelineActions.size)
            // One durable session revision per accepted command, plus the start: no duplicate write.
            assertEquals(41, repo.backup().entries.count { it.kind == "session" })
        }
    }
    @Test fun doubleTapSameActionIdAndRapidSuccessionNeverWriteTwiceNorRefuseTheNextGesture() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val s = requireNotNull(rt.state.value.session)
            val validate = rt.action(s, ActionKind.VALIDATE, result(s, "tap"))
            val doubled = coroutineScope { (1..2).map { async(Dispatchers.Default) { rt.command(validate) } }.awaitAll() }
            assertEquals(setOf(RuntimeCommandStatus.APPLIED, RuntimeCommandStatus.REPLAY), doubled.toSet())
            // Rapid succession: each next gesture uses only what the runtime has published.
            for (kind in listOf(ActionKind.PAUSE, ActionKind.RESUME, ActionKind.READY, ActionKind.PAUSE, ActionKind.RESUME)) {
                val shown = requireNotNull(rt.state.value.session)
                assertEquals("$kind", RuntimeCommandStatus.APPLIED, rt.command(rt.action(shown, kind)))
            }
            val next = requireNotNull(rt.state.value.session)
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(next, ActionKind.VALIDATE, result(next, "next"))))
            assertEquals(listOf("tap", "next"), active(repo).actual.map { it.id })
            assertEquals(RuntimeCommandStatus.REPLAY, rt.command(validate))
            assertEquals(2, active(repo).actual.size)
            val actions = active(repo).actions
            assertEquals(actions.size, actions.toSet().size)
        }
    }
    @Test fun reconnectedRuntimeAndNewOwnerResumeImmediatelyAfterInterruption() = runBlocking {
        fixture { repo, rt, _, scope, db ->
            val screen = rt.attach(); val initial = requireNotNull(rt.state.value.session).stage
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(requireNotNull(rt.state.value.session), ActionKind.PAUSE), screen))
            // Activity recreation: the old owner leaves, a new one arrives on the same runtime.
            rt.detach(screen); val recreated = rt.attach()
            // Interruption: the application-owned runtime is released and a new one reconnects to the journal.
            rt.release()
            val reconnected = ActiveSessionRuntime(Repository(db), rt.clock, scope)
            try {
                val owner = reconnected.attach()
                val restored = withTimeout(5000) { reconnected.state.first { it.session != null } }.session!!
                assertEquals(Stage.PAUSED, restored.stage)
                assertEquals(RuntimeCommandStatus.DETACHED, rt.command(rt.action(restored, ActionKind.RESUME), recreated))
                assertEquals(RuntimeCommandStatus.APPLIED, reconnected.command(reconnected.action(restored, ActionKind.RESUME), owner))
                assertEquals(initial, requireNotNull(reconnected.state.value.session).stage)
                assertEquals(initial, active(repo).stage)
                // The pause seen before the interruption is now stale: it cannot resume a later pause.
                reconnected.command(reconnected.action(requireNotNull(reconnected.state.value.session), ActionKind.PAUSE), owner)
                assertEquals(RuntimeCommandStatus.STALE, reconnected.command(reconnected.action(restored, ActionKind.RESUME), owner))
                assertEquals(Stage.PAUSED, active(repo).stage)
            } finally { reconnected.release() }
        }
    }
    @Test fun fullGuidedRunPauseResumeSetsFinishAndReadBack() = runBlocking {
        fixture { repo, rt, _, _, _ ->
            val owner = rt.attach()
            var validated = 0
            while (true) {
                val s = requireNotNull(rt.state.value.session)
                val step = s.plan.steps.find { it.id == s.current }
                if (validated == 3 || step == null) break
                when (s.stage) {
                    Stage.WARMUP, Stage.WORK, Stage.COOLDOWN -> {
                        assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(s, ActionKind.PAUSE), owner))
                        assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(requireNotNull(rt.state.value.session), ActionKind.RESUME), owner))
                        val live = requireNotNull(rt.state.value.session)
                        assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(live, ActionKind.VALIDATE, result(live, "set-$validated")), owner))
                        validated++
                    }
                    Stage.REST, Stage.TRANSITION -> {
                        assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(s, ActionKind.PAUSE), owner))
                        assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(requireNotNull(rt.state.value.session), ActionKind.RESUME), owner))
                        assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(requireNotNull(rt.state.value.session), ActionKind.READY), owner))
                    }
                    else -> fail("unexpected ${s.stage}")
                }
            }
            val last = requireNotNull(rt.state.value.session)
            val finish = rt.action(last, ActionKind.FINISH)
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(finish, owner))
            assertEquals(ActiveSessionStatus.IDLE, rt.state.value.status)
            assertEquals(RuntimeCommandStatus.REPLAY, rt.command(finish, owner))
            assertNull(repo.activeSession())
            val journal = repo.backup().entries
            val activity = Snapshot(repo.current(), true).activities.single()
            assertEquals(1, journal.count { it.kind == "activity" })
            val stored = Codec.json.decodeFromString(Session.serializer(), journal.filter { it.kind == "session" }.maxBy { it.recorded }.payload)
            assertEquals(listOf("set-0", "set-1", "set-2"), stored.actual.map { it.id })
            assertEquals(stored.actual.map { it.id }, activity.sets.map { it.id })
            assertNotNull(stored.finished)
            assertEquals(stored.actions.size, stored.actions.toSet().size)
            assertEquals(stored.actions.size + 1, journal.count { it.kind == "session" })
        }
    }
    @Test fun ordinaryStoreFailureIsExplicitAndDoesNotExposePayload() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val rt = ActiveSessionRuntime(object : ActiveSessionStore {
            override fun observeActiveSession(): Flow<Session?> = flow { throw IllegalStateException("private payload") }
            override suspend fun commitSession(command: SessionCommand) = SessionCommit.CLOSED
        }, Clock(), scope)
        try {
            rt.restore(); withTimeout(5000) { rt.state.first { it.status == ActiveSessionStatus.STORE_UNAVAILABLE } }
            assertFalse(rt.diagnostics.snapshot().toString().contains("private"))
        } finally { rt.release(); scope.cancel() }
    }
}

class RuntimeTestApplication : SportApplication() {
    override fun createDatabase(): LocalDatabase = Room.inMemoryDatabaseBuilder(this, LocalDatabase::class.java).build()
}

package com.programmesport

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeJournalRecoveryTest {
    private lateinit var h: NativeDurabilityHarness
    @Before fun setup() { NativeJournalProbe.phase=NativeJournalPhase.SETUP; h = NativeDurabilityHarness(); h.close(); h = NativeDurabilityHarness() }
    @After fun cleanup() = h.close()

    @Test fun independentDatabaseHandlesCannotResurrectAPurgedConversation() = runBlocking {
        for (purge in listOf<suspend (Repository) -> Unit>({ it.deleteConversation("native-thread") }, { it.deleteCategory("conversations") }, { it.reset() })) {
            val old = Repository(h.open()); val other = Repository(h.open())
            val lease = old.beginAssistantCommit("native-thread")
            purge(other)
            repeat(2) {
                try { old.commitAssistantTurn(lease, AssistantTurn("late-$it", "native-thread", 1000, "SYNTHETIC_PRIVATE_MARKER", "late", "fixture")); fail("LATE_CALLBACK_RECREATED_PURGED_THREAD") }
                catch (_: CancellationException) { }
            }
            assertFalse(old.assistantCommitCurrent(lease))
            assertTrue(other.conversation("native-thread").isEmpty())
            other.seedNativeTurn("fresh")
            try { old.commitAssistantTurn(lease, AssistantTurn("retry", "native-thread", 1001, "SYNTHETIC", "late", "fixture")); fail("OLD_GENERATION_ACCEPTED") }
            catch (_: CancellationException) { }
            val fresh = Repository(h.reopen())
            assertEquals(listOf("fresh"), fresh.conversation("native-thread").map { it.id })
            fresh.reset()
        }
    }

    @Test fun concurrentPurgeAcrossDatabaseHandlesAlwaysWinsAfterBothComplete() = runBlocking {
        val a = Repository(h.open()); val b = Repository(h.open())
        repeat(12) { index ->
            val lease = a.beginAssistantCommit("native-thread")
            coroutineScope {
                val start = CompletableDeferred<Unit>()
                val writer = async(Dispatchers.IO) { start.await(); try { a.commitAssistantTurn(lease, AssistantTurn("race-$index", "native-thread", 1000, "SYNTHETIC_PRIVATE_MARKER", "answer", "fixture")) } catch (_: CancellationException) { } }
                val purger = async(Dispatchers.IO) { start.await(); b.deleteConversation("native-thread") }
                start.complete(Unit); writer.await(); purger.await()
            }
            assertTrue(b.conversation("native-thread").isEmpty())
        }
        assertTrue(Repository(h.reopen()).conversations().isEmpty())
    }

    @Test fun assistantPagesMetadataAndPurgeSurviveFreshRepositories() = runBlocking {
        val repo = Repository(h.open())
        repeat(73) { repo.seedNativeTurn("turn-$it") }
        repo.setConversationMeta("native-thread", ConversationMeta(title = "SYNTHETIC_PRIVATE_MARKER title"))
        val before = repo.backup().entries
        val fresh = Repository(h.reopen())
        assertEquals(before, fresh.backup().entries)
        assertEquals(73, fresh.conversationTurnCount("native-thread"))
        val pages = (0..2).flatMap { fresh.conversation("native-thread", 30, it*30) }
        assertEquals(73, pages.size); assertEquals(73, pages.map { it.id }.distinct().size)
        assertEquals("SYNTHETIC_PRIVATE_MARKER title", fresh.conversationMeta("native-thread")!!.title)
        fresh.deleteConversation("native-thread")
        val erased = h.reopen(); assertTrue(Repository(erased).backup().entries.isEmpty())
        erased.openHelper.writableDatabase.query("SELECT count(*) FROM journal_metadata").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        erased.openHelper.writableDatabase.query("SELECT count(*) FROM journal_search WHERE journal_search MATCH 'SYNTHETIC_PRIVATE_MARKER'").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        h.assertNoPlaintextFiles()
    }

    @Test fun editorialCommittedSelectionFavoritesAndRetiredReferencesAreStable() = runBlocking {
        val repo = Repository(h.open())
        val day = LocalDate.parse("2026-10-09")
        val shown = EditorialShown("synthetic-retired-reference", day.toString(), EditorialSlot.DAILY, EditorialUserData.week(day), "synthetic-program")
        assertEquals(shown, repo.recordEditorialShown(shown))
        repo.setEditorialFavorite(shown.entryId, true, day.toString())
        val expected = repo.editorialState()
        val fresh = Repository(h.reopen())
        assertEquals(expected, fresh.editorialState())
        assertEquals(shown, fresh.recordEditorialShown(shown.copy(entryId="different-candidate")))
        assertEquals(shown.entryId, fresh.editorialFavorites().single().entryId)
        assertTrue(fresh.backup().entries.all { it.kind in setOf("editorial_shown", "editorial_favorite") })
        fresh.deleteCategory("editorial")
        assertTrue(Repository(h.reopen()).editorialState().history.isEmpty())
        // Category erasure is a tombstone contract, not physical erasure of the audit.
        assertTrue(Repository(h.open()).backup().entries.any { it.deleted })
    }

    @Test fun sessionJournalRestoresResultsTimersPauseReplaysAndUncertainBootWithoutAutoValidation() = runBlocking {
        NativeJournalProbe.phase=NativeJournalPhase.OPEN_FIRST
        var repo = Repository(h.open())
        val now = BenchmarkClock(100000, 1000, "boot-a")
        val plan = Plan("native-plan", "SYNTHETIC", "strength", listOf(Step("step", "squat", Block.MAIN, 3, reps=5, rest=30, instruction="SYNTHETIC", purpose="fixture")))
        val initial = SessionReducer.start("native-session", plan, now.wall, now)
        NativeJournalProbe.phase=NativeJournalPhase.START_SESSION
        repo.start(initial, Decision("native-decision", now.wall, plan.id, emptyList()))
        val clock = SessionClock { now.copy(mono=2000, wall=101000) }
        var scope = CoroutineScope(SupervisorJob()+Dispatchers.Default)
        var rt = ActiveSessionRuntime(repo, clock, scope)
        NativeJournalProbe.phase=NativeJournalPhase.ATTACH_FIRST
        val owner = rt.attach()
        withTimeout(20000) { rt.state.first { it.session != null } }
        NativeJournalProbe.phase=NativeJournalPhase.READ_INITIAL
        val s = repo.activeSession()!!
        val result = SetResult("native-result", "step", "squat", Block.MAIN, 1, 101000, Load(LoadKind.BODYWEIGHT), reps=5)
        val command = rt.action(s, ActionKind.VALIDATE, result, id="native-command")
        NativeJournalProbe.phase=NativeJournalPhase.VALIDATE
        assertEquals(RuntimeCommandStatus.APPLIED, rt.command(command, owner))
        NativeJournalProbe.phase=NativeJournalPhase.READ_REST
        val rest = repo.activeSession()!!
        assertEquals(1, rest.actual.size); assertNotNull(rest.timer)
        val pause = rt.action(rest, ActionKind.PAUSE, id="native-pause")
        NativeJournalProbe.phase=NativeJournalPhase.PAUSE
        assertEquals(RuntimeCommandStatus.APPLIED, rt.command(pause, owner))
        NativeJournalProbe.phase=NativeJournalPhase.RELEASE_FIRST
        rt.release(); scope.cancel()
        NativeJournalProbe.phase=NativeJournalPhase.REOPEN_PAUSED
        repo = Repository(h.reopen())
        NativeJournalProbe.phase=NativeJournalPhase.READ_PAUSED
        val restored = repo.activeSession()!!
        assertEquals(Stage.PAUSED, restored.stage); assertEquals(1, restored.actual.size)
        scope = CoroutineScope(SupervisorJob()+Dispatchers.Default)
        rt = ActiveSessionRuntime(repo, SessionClock { BenchmarkClock(999999999, 1, "boot-b") }, scope)
        try {
            val restoreStart=android.os.SystemClock.elapsedRealtimeNanos()
            NativeJournalProbe.phase=NativeJournalPhase.ATTACH_RESTORED
            val nextOwner = rt.attach(); withTimeout(120000) { rt.state.first { it.session != null } }
            NativeDurabilityMetrics.add("session_runtime_restore",listOf((android.os.SystemClock.elapsedRealtimeNanos()-restoreStart)/1_000_000.0))
            NativeJournalProbe.phase=NativeJournalPhase.REPLAY_VALIDATION
            assertEquals(RuntimeCommandStatus.REPLAY, rt.command(command, nextOwner))
            NativeJournalProbe.phase=NativeJournalPhase.DETACHED_OWNER
            assertEquals(RuntimeCommandStatus.DETACHED, rt.command(pause, owner))
            NativeJournalProbe.phase=NativeJournalPhase.CLAIM_REPLAY
            assertFalse(rt.claim(SessionCue(command.action.id, ActionKind.VALIDATE), nextOwner))
            NativeJournalProbe.phase=NativeJournalPhase.CHECK_UNCERTAIN_CLOCK
            assertNotNull(rt.duration(restored).issue); assertNull(rt.duration(restored).exactMillis)
            val resume = rt.action(restored, ActionKind.RESUME)
            NativeJournalProbe.phase=NativeJournalPhase.RESUME
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(resume, nextOwner))
            NativeJournalProbe.phase=NativeJournalPhase.REPLAY_RESUME
            assertEquals(RuntimeCommandStatus.REPLAY, rt.command(resume, nextOwner))
            NativeJournalProbe.phase=NativeJournalPhase.READ_RESUMED
            assertEquals(1, repo.activeSession()!!.actual.size)
            NativeJournalProbe.phase=NativeJournalPhase.REPLAY_PAUSE
            assertEquals(RuntimeCommandStatus.REPLAY, rt.command(pause, nextOwner))
            val obsolete=pause.copy(action=pause.action.copy(id="native-never-applied-pause"))
            NativeJournalProbe.phase=NativeJournalPhase.REJECT_STALE
            assertEquals(RuntimeCommandStatus.STALE, rt.command(obsolete, nextOwner))
            NativeJournalProbe.phase=NativeJournalPhase.FINISH
            assertEquals(RuntimeCommandStatus.APPLIED, rt.command(rt.action(repo.activeSession()!!, ActionKind.FINISH), nextOwner))
        } finally { rt.release(); scope.cancel() }
        NativeJournalProbe.phase=NativeJournalPhase.REOPEN_FINISHED
        val finished = Repository(h.reopen())
        NativeJournalProbe.phase=NativeJournalPhase.READ_FINISHED
        assertNull(finished.activeSession()); assertEquals(1, finished.backup().entries.count { it.kind=="activity" })
    }

    @Test fun encryptedBackupRestoreRejectsTamperWrongPasswordAndCollisionsAtomically() = runBlocking {
        var repo = Repository(h.open()); repo.seedNativeTurn()
        val backup = repo.backup(); val password = "SYNTHETIC local fixture passphrase".toCharArray()
        try {
            val ciphertext = EncryptedBackup.encrypt(Codec.json.encodeToString(backup).toByteArray(), password)
            assertThrows(Exception::class.java) { EncryptedBackup.decrypt(ciphertext, "SYNTHETIC wrong secret".toCharArray()) }
            assertThrows(Exception::class.java) { EncryptedBackup.decrypt(ciphertext.copyOf(ciphertext.size-10), password) }
            assertThrows(IllegalArgumentException::class.java) { EncryptedBackup.decrypt(ciphertext.copyOf().also {it[8]=99}, password) }
            assertThrows(Exception::class.java) { EncryptedBackup.decrypt(ciphertext.copyOf().also { it[it.lastIndex]=(it.last().toInt() xor 1).toByte() }, password) }
            val decoded = Journal.inspect(String(EncryptedBackup.decrypt(ciphertext, password), Charsets.UTF_8))
            repo.reset(); repo = Repository(h.reopen())
            h.measure("journal_encrypted_restore") { runBlocking { repo.restore(decoded) } }
            repo = Repository(h.reopen()); assertEquals(backup.entries, repo.backup().entries)
            repo.restore(decoded); assertEquals(backup.entries, repo.backup().entries)
            val bad = backup.copy(entries = backup.entries.map { it.copy(payload=it.payload.replace("answer", "changed")) })
            try { repo.restore(bad); fail("IMMUTABLE_COLLISION") } catch (_: IllegalArgumentException) { }
            try { repo.restore(backup.copy(schema=999)); fail("UNSUPPORTED_VERSION") } catch (_: IllegalArgumentException) { }
            assertEquals(backup.entries, repo.backup().entries)
            repo.delete("assistant_turn", "native-turn")
            try { repo.restore(decoded); fail("TOMBSTONE_RESURRECTION") } catch (_: IllegalArgumentException) { }
            repo = Repository(h.reopen()); assertTrue(repo.backup().entries.any { it.deleted })
            repo.reset(); assertTrue(Repository(h.reopen()).backup().entries.isEmpty())
            h.assertNoPlaintextFiles()
        } finally { password.fill('\u0000') }
    }

    @Test fun olderAndNewerSnapshotsReplaceExactlyWithoutAnImplicitMerge() = runBlocking {
        var repo=Repository(h.open())
        repo.seedNativeTurn("snapshot-old")
        val older=repo.backup()
        repo.seedNativeTurn("snapshot-new")
        val newer=repo.backup()
        val inFlight=repo.beginAssistantCommit("native-thread")
        val firstRestore=repo.restore(older)
        assertFalse(repo.assistantCommitCurrent(inFlight))
        repo=Repository(h.reopen())
        assertEquals(older.entries,repo.backup().entries)
        assertEquals(listOf("snapshot-old"),repo.conversation("native-thread").map {it.id})
        // Actual protected archive survives a fresh Room/SQLCipher connection and owner.
        val protected=repo.prepareAutomaticJournalBackup(firstRestore.automaticBackup.id)
        try { assertEquals(newer.entries,protected.entries) }
        finally { (protected.entries as? java.io.Closeable)?.close() }
        assertTrue(repo.automaticJournalBackups().any {it.id==firstRestore.automaticBackup.id && it.entryCount==newer.entries.size})
        repo.restore(newer)
        repo=Repository(h.reopen())
        assertEquals(newer.entries,repo.backup().entries)
        assertEquals(2,repo.conversationTurnCount("native-thread"))
        h.assertNoPlaintextFiles()
    }

    @Test fun tamperedAutomaticBackupNeverChangesTheCurrentJournal() = runBlocking {
        var repo=Repository(h.open())
        repo.seedNativeTurn("automatic-before")
        val before=repo.backup()
        val receipt=repo.restore(before.copy(entries=emptyList()))
        val current=repo.backup()
        val file=java.io.File(h.context.noBackupFilesDir,
            "journal-restore-backups-v1/${receipt.automaticBackup.id}.psbackup")
        assertTrue(file.isFile)
        java.io.RandomAccessFile(file,"rw").use { target ->
            target.seek(target.length()-1);val value=target.readByte()
            target.seek(target.length()-1);target.writeByte(value.toInt() xor 1)
        }
        try {repo.restoreAutomaticJournalBackup(receipt.automaticBackup.id);fail("Authenticated automatic backup required")}
        catch (_: Exception) { }
        repo=Repository(h.reopen())
        assertEquals(current.entries,repo.backup().entries)
        assertTrue(file.isFile) // No repair, key replacement or silent archive deletion.
        h.assertNoPlaintextFiles()
    }

    @Test fun definitiveErasureInvalidatesAutomaticArchivesAndAlreadyOpenedPreviews() = runBlocking {
        var repo=Repository(h.open())
        val assistantCategory=DataInventory.categories.first {"assistant_turn" in it.kinds}.id
        for(erase in listOf<suspend (Repository)->Unit>({it.deleteConversation("native-thread")},
            {it.deleteCategory(assistantCategory)}, {it.reset()})) {
            repo.reset();repo.seedNativeTurn("automatic-erased")
            val receipt=repo.restore(repo.backup())
            val preview=repo.prepareAutomaticJournalBackup(receipt.automaticBackup.id)
            try {
                erase(repo)
                assertTrue(repo.automaticJournalBackups().isEmpty())
                try {repo.restore(preview);fail("An erased preview must never be restored")}
                catch (_: IllegalArgumentException) { }
                try {repo.restoreAutomaticJournalBackup(receipt.automaticBackup.id);fail("An erased automatic archive must stay unavailable")}
                catch (_: IllegalArgumentException) { }
                repo=Repository(h.reopen())
                assertTrue(repo.conversation("native-thread").isEmpty())
                assertTrue(repo.automaticJournalBackups().isEmpty())
            } finally { (preview.entries as? java.io.Closeable)?.close() }
        }
        // An ordinary reversible deletion does not purge the private archives. Its
        // protected tombstone still refuses an older snapshot instead of merging it.
        repo.reset();repo.seedNativeTurn("ordinary-delete")
        val receipt=repo.restore(repo.backup())
        repo.delete("assistant_turn","ordinary-delete")
        assertTrue(repo.automaticJournalBackups().any {it.id==receipt.automaticBackup.id})
        val tombstone=repo.backup()
        try {repo.restoreAutomaticJournalBackup(receipt.automaticBackup.id);fail("Protected deletion must not be resurrected")}
        catch (_: IllegalArgumentException) { }
        assertEquals(tombstone.entries,Repository(h.reopen()).backup().entries)
        h.assertNoPlaintextFiles()
    }

    @Test fun failedRestoreAfterRealInsertsRollsBackJournalHeadsAndIndexes() = runBlocking {
        val db=h.open();var repo=Repository(db)
        repo.seedNativeTurn("restore-first");repo.seedNativeTurn("restore-late")
        val before=repo.backup()
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER native_restore_abort BEFORE INSERT ON journal WHEN NEW.entity='restore-late' BEGIN SELECT RAISE(ABORT,'SYNTHETIC_RESTORE_INTERRUPTION'); END")
        try { repo.restore(before);fail("Restore must expose the interrupted write") } catch (_: Exception) { }
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER native_restore_abort")
        repo=Repository(h.reopen())
        assertEquals(before.entries,repo.backup().entries)
        assertEquals(2,repo.conversationTurnCount("native-thread"))
        assertEquals(2,repo.conversations().single().turnCount)
        repo.restore(before);assertEquals(before.entries,Repository(h.reopen()).backup().entries)
    }
}

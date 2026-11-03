package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Synthetic SQLite/controlled callbacks. No claim about a real model, SQLCipher or OS death. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantPurgeRaceTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private fun test(block: suspend (LocalDatabase, Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(db, Repository(db)) } finally { db.close() }
    }
    private fun turn(id: String = "synthetic-turn") = AssistantTurn(id,"synthetic-thread",1000,"Synthetic question","Synthetic answer","fixture")

    @Test fun aLeaseFromBeforePurgeCannotCommitThroughARecreatedRepository() = test { db, repo ->
        val lease = repo.beginAssistantCommit("synthetic-thread")
        Repository(db).deleteConversation("synthetic-thread")
        assertFalse(repo.assistantCommitCurrent(lease))
        try { Repository(db).commitAssistantTurn(lease, turn()); fail("Late write must be rejected") }
        catch (_: CancellationException) { }
        assertTrue(repo.current().isEmpty())
        val fresh = Repository(db)
        fresh.commitAssistantTurn(fresh.beginAssistantCommit("synthetic-thread"), turn("new-explicit-send"))
        assertEquals(listOf("new-explicit-send"), repo.conversation("synthetic-thread").map { it.id })
    }
    @Test fun committingBeforePurgeLeavesNoPayloadOrMetadata() = test { db, repo ->
        repo.commitAssistantTurn(repo.beginAssistantCommit("synthetic-thread"), turn())
        Repository(db).deleteConversation("synthetic-thread")
        assertTrue(repo.current().isEmpty())
        assertTrue(repo.conversation("synthetic-thread").isEmpty())
    }
    @Test fun simultaneousCommitAndPurgeNeverResurrectTheConversation() = test { db, repo ->
        repeat(24) { i ->
            val lease = repo.beginAssistantCommit("synthetic-thread")
            coroutineScope {
                val start = CompletableDeferred<Unit>()
                val writer = async(Dispatchers.Default) {
                    start.await()
                    try { Repository(db).commitAssistantTurn(lease, turn("race-$i")) } catch (_: CancellationException) { }
                }
                val purger = async(Dispatchers.Default) { start.await(); repo.deleteConversation("synthetic-thread") }
                start.complete(Unit); writer.await(); purger.await()
            }
            assertTrue("Iteration $i", repo.conversation("synthetic-thread").isEmpty())
        }
    }
    @Test fun aLateModelCompletionAfterPurgeNeitherStreamsNorStoresItsAnswer() = test { db, repo ->
        val entered = CompletableDeferred<Unit>(); val released = CompletableDeferred<Unit>(); val chunks = mutableListOf<String>()
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic-late-model"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                entered.complete(Unit)
                withContext(NonCancellable) { released.await(); onChunk("Synthetic late output") }
                return ChatReply("Synthetic late output")
            }
        }
        coroutineScope {
            val request = async { interpretAssistant(repo, Snapshot(emptyList(),true), ContentPack.load(),backend,"Merci !","synthetic-thread") { chunks += it } }
            entered.await(); Repository(db).deleteConversation("synthetic-thread"); released.complete(Unit)
            assertTrue(request.await().discarded)
        }
        assertTrue(chunks.isEmpty()); assertTrue(repo.current().isEmpty())
    }
    @Test fun categoryErasureAndResetInvalidatePendingSendsAcrossOwners() = test { db, repo ->
        val beforeCategory = repo.beginAssistantCommit("synthetic-thread")
        Repository(db).deleteCategory("conversations")
        assertFalse(repo.assistantCommitCurrent(beforeCategory))
        val beforeReset = repo.beginAssistantCommit("synthetic-thread")
        Repository(db).reset()
        assertFalse(repo.assistantCommitCurrent(beforeReset))
        assertTrue(repo.current().isEmpty())
    }
    @Test fun successfulRestoreInvalidatesOldSendsButRejectedRestoreDoesNot() = test { db, repo ->
        restoreOwner.attach(db)
        val lease = repo.beginAssistantCommit("synthetic-thread")
        val backup = repo.backup()
        Repository(db).restore(backup)
        assertFalse(repo.assistantCommitCurrent(lease))
        val fresh = repo.beginAssistantCommit("synthetic-thread")
        repo.commitAssistantTurn(fresh, turn("synthetic-delete"))
        val older = repo.backup()
        repo.delete("assistant_turn","synthetic-delete")
        try { repo.restore(older); fail("Deleted record must not resurrect") } catch (_: IllegalArgumentException) { }
        assertFalse(repo.assistantCommitCurrent(fresh)) // Successful callback already consumed the ticket.
    }
    @Test fun anInvalidPurgeDoesNotInvalidateAValidSend() = test { _, repo ->
        val lease = repo.beginAssistantCommit("synthetic-thread")
        try { repo.deleteConversation(""); fail("Invalid identity") } catch (_: IllegalArgumentException) { }
        assertTrue(repo.assistantCommitCurrent(lease))
        repo.commitAssistantTurn(lease,turn()); assertEquals(1,repo.conversation("synthetic-thread").size)
    }
}

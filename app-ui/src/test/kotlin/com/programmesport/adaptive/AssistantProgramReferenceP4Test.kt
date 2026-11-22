package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Canonical compound and child turns, real P4 transactions and exact receipts, never a fake writer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantProgramReferenceP4Test {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val parent = GoalProgram("exact-id", "Cap hiver", created = now - 1000, modified = now - 1000)
    private val other = parent.copy(id = "other", title = "Autre cap")
    private val command = "Renomme le programme Cap hiver «Cap printemps» puis mets ce programme en pause"
    private fun database(block: suspend (Repository, LocalDatabase) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, localAssistantEnabled = false)))
            listOf(parent, other).forEach { repo.put("goal_program", it.id, Codec.json.encodeToString(it)) }
            block(repo, db)
        } finally { db.close() }
    }
    private suspend fun world(repo: Repository) = assistantWorld(Snapshot(repo.current(), true), pack, now)
    private suspend fun confirm(repo: Repository, draft: ActionDraft): ActionReceipt {
        val gateway = AssistantGateway()
        return repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
    }
    private suspend fun queue(repo: Repository): AssistantActionQueue {
        val source = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null, command, "reference-chain").turn
        val steps = (AssistantIntentOrchestrator.resolve(command, world(repo))!!.intent as AssistantExecutableIntent.Sequence).steps
        return AssistantActionQueue(source.conversation, source.id, AssistantActionSequences.fingerprint(source), null, 1, 0, 0, 0,
            null, null, steps, AssistantActionSequences.heads(repo.current()))
    }
    private suspend fun perform(repo: Repository, q: AssistantActionQueue): Pair<AssistantActionQueue, ActionReceipt> {
        require(q.ready)
        val before = repo.current()
        val step = q.steps[q.index]
        val resolution = AssistantIntentOrchestrator.resolve(q.request(step), world(repo), q.selector(step))!!
        require(q.acceptsPreparation(step, resolution, before))
        val intent = resolution.intent as AssistantExecutableIntent.ProgramChange
        val child = interpretAssistant(repo, Snapshot(before, true), pack, null, q.request(step), q.owner, selectedContext = q.selector(step)).turn
        assertEquals(q.request(step), child.userText); assertEquals(q.selector(step), child.selectedContext)
        val draft = repo.prepareAssistantProgramChange(intent.expected, intent.after, child.id)
        val beforeConfirm = Snapshot(repo.current(), true).goalPrograms.single { it.id == parent.id }
        assertEquals(intent.expected, beforeConfirm)
        val receipt = confirm(repo, draft)
        val rows = repo.current()
        val waiting = q.copy(sending = true, beforeTurnIds = before.filter { it.kind == "assistant_turn" }.map { it.entity }.toSet())
        val next = waiting.reconcile(rows, waiting.canonicalTurns(rows), null,
            AssistantActionQueue.ReceiptEvidence(receipt.capability, receipt.entity, receipt.revision), null, null, false, false)
        return next to receipt
    }
    @Test fun namedRenameAndPronounHaveTwoOwnReceiptsOnTheSameIdAndTheSecondUsesTheRenamedCanonicalParent() = database { repo, _ ->
        val initial = queue(repo)
        val (next, renamed) = perform(repo, initial)
        assertTrue(next.ready); assertEquals(1, next.index)
        assertEquals(parent.id, renamed.entity)
        val current = Snapshot(repo.current(), true).goalPrograms.single { it.id == parent.id }
        assertEquals(parent.copy(title = "Cap printemps", modified = now), current)
        val rowsBefore = repo.current()
        assertTrue(next.referenceCurrent(next.steps[1])); assertEquals(rowsBefore, repo.current())
        val (done, paused) = perform(repo, next)
        assertTrue(done.done); assertNull(done.stopped)
        assertEquals(listOf(renamed.revision, paused.revision), done.receipts)
        assertEquals(parent.id, paused.entity)
        val saved = Snapshot(repo.current(), true)
        assertEquals(current.copy(status = GoalProgramStatus.PAUSED), saved.goalPrograms.single { it.id == parent.id })
        assertEquals(other, saved.goalPrograms.single { it.id == other.id })
        assertTrue(saved.activities.isEmpty()); assertTrue(saved.sessions.isEmpty())
        val turns = repo.conversation(initial.owner)
        assertEquals(3, turns.size); assertEquals(2, turns.count { it.confirmed })
        assertEquals(AssistantContextSelection("program", parent.id), turns.single { it.confirmed && it.receipt.endsWith(paused.revision) }.selectedContext)
    }
    @Test fun stopOrAnExternalHomonymAfterTheFirstReceiptNeverPreparesTheRemainingPronoun() = database { repo, _ ->
        val (next, renamed) = perform(repo, queue(repo))
        val stopped = next.stopManually()
        val before = repo.current()
        assertFalse(stopped.ready); assertEquals(listOf(renamed.revision), stopped.receipts)
        assertTrue(runCatching { perform(repo, stopped) }.isFailure)
        assertEquals(before, repo.current())
        repo.put("goal_program", other.id, Codec.json.encodeToString(other.copy(title = "Cap printemps", modified = now)))
        val rows = repo.current()
        val refused = next.reconcile(rows, emptyList(), null, null, null, null, false, false)
        assertNotNull(refused.stopped); assertEquals(next.receipts, refused.receipts)
        assertTrue(runCatching { perform(repo, next) }.isFailure)
        assertEquals(rows, repo.current())
        assertEquals(2, repo.conversation(next.owner).size)
    }
    @Test fun sameCanonicalWordsAndAnotherParentReceiptInTheSameThreadCannotAdvanceTheReferencedStep() = database { repo, _ ->
        val (next, _) = perform(repo, queue(repo))
        val before = repo.current()
        val step = next.steps[next.index]
        val foreign = interpretAssistant(repo, Snapshot(before, true), pack, null, next.request(step), next.owner,
            selectedContext = AssistantContextSelection("program", other.id)).turn
        val currentOther = Snapshot(repo.current(), true).goalPrograms.single { it.id == other.id }
        val receipt = confirm(repo, repo.prepareAssistantProgramChange(currentOther, currentOther.copy(status = GoalProgramStatus.PAUSED), foreign.id))
        val rows = repo.current()
        val waiting = next.copy(sending = true, beforeTurnIds = before.filter { it.kind == "assistant_turn" }.map { it.entity }.toSet())
        val result = waiting.reconcile(rows, waiting.canonicalTurns(rows), null,
            AssistantActionQueue.ReceiptEvidence(receipt.capability, receipt.entity, receipt.revision), null, null, false, false)
        assertNotNull(result.stopped); assertEquals(1, result.index); assertEquals(next.receipts, result.receipts)
        assertEquals(GoalProgramStatus.ACTIVE, Snapshot(rows, true).goalPrograms.single { it.id == parent.id }.status)
        assertEquals(GoalProgramStatus.PAUSED, Snapshot(rows, true).goalPrograms.single { it.id == other.id }.status)
    }
    @Test fun anotherRepositorySameWordsSameProgrammeAndConfirmedReceiptCannotBecomeOurUncommittedChild() = database { repo, db ->
        val (next, _) = perform(repo, queue(repo))
        val before = repo.current()
        val step = next.steps[next.index]
        val identity = Any()
        val lease = repo.beginAssistantCommit(next.owner)
        val waiting = next.copy(sending = true, requestIdentity = identity,
            beforeTurnIds = before.filter { it.kind == "assistant_turn" }.map { it.entity }.toSet())
        val replica = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
        val foreign = interpretAssistant(replica, Snapshot(before, true), pack, null, next.request(step), next.owner,
            selectedContext = next.selector(step)).turn
        assertFalse(repo.assistantCommitCurrent(lease))
        val current = Snapshot(replica.current(), true).goalPrograms.single { it.id == parent.id }
        val receipt = confirm(replica, replica.prepareAssistantProgramChange(current, current.copy(status = GoalProgramStatus.PAUSED), foreign.id))
        val rows = repo.current()
        assertTrue(waiting.canonicalTurns(rows).isEmpty()) // no words/context-based discovery for an identified request
        val stillPending = waiting.reconcile(rows, listOf(foreign.copy(confirmed = true)), next.request(step),
            AssistantActionQueue.ReceiptEvidence(receipt.capability, receipt.entity, receipt.revision), null, null, false, false)
        assertEquals(waiting, stillPending)
        val finished = waiting.reconcile(rows, waiting.canonicalTurns(rows), null,
            AssistantActionQueue.ReceiptEvidence(receipt.capability, receipt.entity, receipt.revision), null, null, false, false)
        assertNotNull(finished.stopped); assertEquals(1, finished.index); assertEquals(next.receipts, finished.receipts)
        assertNotNull(waiting.bindCommittedTurn(Any(), foreign.id).stopped)
        val own = runCatching { interpretAssistant(repo, Snapshot(before, true), pack, null, next.request(step), next.owner,
            selectedContext = next.selector(step), lease = lease) }
        assertTrue(own.isFailure || own.getOrThrow().discarded)
        assertEquals(rows, repo.current())
        assertEquals(GoalProgramStatus.PAUSED, Snapshot(rows, true).goalPrograms.single { it.id == parent.id }.status)
    }

}

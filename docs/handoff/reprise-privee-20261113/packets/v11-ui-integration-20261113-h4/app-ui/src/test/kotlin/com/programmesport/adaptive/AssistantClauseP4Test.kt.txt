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
class AssistantClauseP4Test {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val parent = GoalProgram("exact-id", "Cap hiver", created = now - 1000, modified = now - 1000)
    private val other = parent.copy(id = "other", title = "Autre cap")
    private val command = "Ne mets pas le programme Autre cap en pause ; explique comment mettre Autre cap en pause ; renomme le programme Cap hiver «Cap printemps» puis mets ce programme en pause"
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
        assertTrue(turns.single { !it.confirmed }.userText.contains("Ne mets pas"))
        assertEquals(0, initial.steps[1].programSourceStep)
        assertEquals(AssistantContextSelection("program", parent.id), turns.single { it.confirmed && it.receipt.endsWith(paused.revision) }.selectedContext)
    }
}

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

/** Actual compound/child turns, P4 transactions and canonical source rereads; no inference/provider. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantActionQueueOwnSourceTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val context = AssistantContextSelection("goal", "distance-goal")
    private val command = "Prolonge mon objectif au 20/03/2027 puis modifie ma cible à 12 km"
    private val goal = Goal("distance-goal", "Distance régulière", "aerobic", "exercise_run_distance", 10000.0, "m",
        1.0, now + 60 * 86400000L, GoalStatus.ACTIVE, now - 1000, now - 1000,
        exerciseTarget = ExerciseGoalSpec("run", GoalMeasure.DISTANCE))
    private fun database(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, localAssistantEnabled = false)))
            repo.put("goal", goal.id, Codec.json.encodeToString(goal))
            block(repo)
        } finally { db.close() }
    }
    private suspend fun confirm(repo: Repository, draft: ActionDraft): ActionReceipt {
        val gateway = AssistantGateway()
        return repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
    }
    private suspend fun world(repo: Repository) = assistantWorld(Snapshot(repo.current(), true), pack, now)
    private suspend fun firstConfirmed(repo: Repository): Pair<AssistantActionQueue, ActionReceipt> {
        val source = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null, command, "queue-own-source", selectedContext = context).turn
        val resolution = AssistantIntentOrchestrator.resolve(command, world(repo), context)!!
        val steps = (resolution.intent as AssistantExecutableIntent.Sequence).steps
        val before = repo.current()
        val queue = AssistantActionQueue(source.conversation, source.id, AssistantActionSequences.fingerprint(source), context,
            1, 0, 0, 0, null, Any(), steps, AssistantActionSequences.heads(before), sending = true,
            beforeTurnIds = before.filter { it.kind == "assistant_turn" }.map { it.entity }.toSet())
        val child = interpretAssistant(repo, Snapshot(before, true), pack, null, steps[0].text, source.conversation, selectedContext = context).turn
        val first = AssistantIntentOrchestrator.resolve(child.userText, world(repo), context)!!.intent as AssistantExecutableIntent.Capability
        val result = CapabilityCatalog.execute(first.request, CapabilityContext(world(repo), CapabilityCaller.INTERFACE, child.userText))
        val draft = repo.prepareAction(requireNotNull(result.value), child.id, pack)
        val receipt = confirm(repo, draft)
        val rows = repo.current()
        val next = queue.reconcile(rows, queue.canonicalTurns(rows), null,
            AssistantActionQueue.ReceiptEvidence(receipt.capability, receipt.entity, receipt.revision), null, null, false, false)
        assertTrue(next.ready); assertEquals(1, next.index)
        assertEquals(listOf(receipt.revision), next.receipts)
        assertEquals(mapOf("goal:${goal.id}" to receipt.revision), next.ownedRevisions)
        return next to receipt
    }
    @Test fun deadlineThenTargetUsesTheConfirmedCanonicalGoalAndStillRequiresANewP4Confirmation() = database { repo ->
        val (next, firstReceipt) = firstConfirmed(repo)
        val step = next.steps[next.index]
        val fresh = AssistantIntentOrchestrator.resolve(step.text, world(repo), context)!!
        assertNotEquals(step.binding, fresh.actionBinding())
        val before = repo.current()
        assertTrue(next.acceptsPreparation(step, fresh, before))
        assertEquals(before, repo.current()) // revalidation is read-only
        val exact = fresh.intent as AssistantExecutableIntent.GoalTarget
        val current = Snapshot(before, true).goals.single()
        assertEquals(current, exact.expected)
        assertEquals(goal.copy(deadline = LocalDate.of(2027, 3, 20).atStartOfDay(zone).toInstant().toEpochMilli(), modified = now), current)
        val child = interpretAssistant(repo, Snapshot(before, true), pack, null, step.text, "queue-own-source", selectedContext = context).turn
        val draft = repo.prepareAssistantGoalTarget(exact.expected, exact.target, child.id, pack)
        assertEquals(current, Snapshot(repo.current(), true).goals.single())
        assertFalse(repo.conversation(child.conversation).single { it.id == child.id }.confirmed)
        val secondReceipt = confirm(repo, draft)
        val rows = repo.current()
        val waiting = next.copy(sending = true, beforeTurnIds = before.filter { it.kind == "assistant_turn" }.map { it.entity }.toSet())
        val done = waiting.reconcile(rows, waiting.canonicalTurns(rows), null,
            AssistantActionQueue.ReceiptEvidence(secondReceipt.capability, secondReceipt.entity, secondReceipt.revision), null, null, false, false)
        assertTrue(done.done); assertNull(done.stopped)
        assertEquals(listOf(firstReceipt.revision, secondReceipt.revision), done.receipts)
        assertEquals(current.copy(target = 12000.0), Snapshot(rows, true).goals.single())
        assertEquals(2, repo.conversation(child.conversation).count { it.confirmed })
        assertTrue(Snapshot(rows, true).activities.isEmpty()); assertTrue(Snapshot(rows, true).sessions.isEmpty())
    }
    @Test fun cancelOrAConcurrentEditAfterTheFirstReceiptCannotPrepareTheSecondChild() = database { repo ->
        val (next, _) = firstConfirmed(repo)
        val step = next.steps[next.index]
        val fresh = AssistantIntentOrchestrator.resolve(step.text, world(repo), context)!!
        val before = repo.current()
        val hardStop = next.stop("Annulé après le premier reçu")
        assertFalse(hardStop.acceptsPreparation(step, fresh, before))
        assertEquals(2, repo.conversation("queue-own-source").size)
        val current = Snapshot(before, true).goals.single()
        repo.put("goal", current.id, Codec.json.encodeToString(current.copy(priority = 1.5)))  // valid range 0.5..1.5
        val changed = repo.current()
        val changedResolution = AssistantIntentOrchestrator.resolve(step.text, world(repo), context)!!
        assertFalse(next.acceptsPreparation(step, changedResolution, changed))
        val refused = next.reconcile(changed, emptyList(), null, null, null, null, false, false)
        assertNotNull(refused.stopped)
        assertEquals(next.receipts, refused.receipts)
        assertEquals(changed, repo.current())
        assertEquals(2, repo.conversation("queue-own-source").size)
        assertEquals(1, repo.conversation("queue-own-source").count { it.confirmed })
    }
}

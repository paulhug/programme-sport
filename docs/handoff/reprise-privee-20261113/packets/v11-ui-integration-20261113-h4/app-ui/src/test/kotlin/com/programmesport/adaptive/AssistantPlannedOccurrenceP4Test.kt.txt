package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class AssistantPlannedOccurrenceP4Test {
    private class MutableClock(var at: Long, private val zone: ZoneId = ZoneId.of("UTC")) : Clock() {
        override fun instant(): Instant = Instant.ofEpochMilli(at)
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(at, zone)
    }
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val settings = Settings(easyPace = 390, coachMaxMinutes = 180, windows = listOf("06:00", "23:00"),
        timeZoneId = zone.id, weeklyMinutes = (1..7).associateWith { 180 })
    private val plan = pack.templates.first { it.id == "foundation" }
    private fun planned(state: ActivityState = ActivityState.PLANNED) = Activity("planned", plan.sport,
        Instant.parse("2026-11-14T17:00:00Z").toEpochMilli(), zone.id,
        duration = Coach.estimateMinutes(plan) * 60L,
        sources = listOf(Source(Origin.MANUAL, plan.name, at = now, recordId = "planner:${plan.id}")),
        targets = plan.steps, state = state,
        planned = plan.steps.groupBy { it.exercise }.mapValues { (_, steps) -> steps.sumOf { it.sets } })
    private fun goal() = Goal("distance-goal", "Distance régulière", "aerobic", "exercise_run_distance", 10_000.0, "m",
        1.0, now + 60 * 86_400_000L, GoalStatus.ACTIVE, now - 86_400_000L, now - 86_400_000L,
        exerciseTarget = ExerciseGoalSpec("run", GoalMeasure.DISTANCE))
    private fun <T> database(at: Long = now, block: suspend (Repository, LocalDatabase, MutableClock) -> T): T = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val clock = MutableClock(at)
        val repo = Repository(db, clock)
        try {
            repo.put("settings", "preferences", Codec.json.encodeToString(settings))
            pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
            block(repo, db, clock)
        } finally { db.close() }
    }
    private suspend fun confirm(repo: Repository, draft: ActionDraft): ActionReceipt {
        val gateway = AssistantGateway()
        return repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
    }

    @Test fun moveReplaysTheRealPlannerAndChangesOnlyThePlannedDateWithAReceipt() = database { repo, db, clock ->
        val before = planned()
        val other=before.copy(id="homonym",at=before.at-86400000L)
        repo.put("activity",other.id,Codec.json.encodeToString(other),other.at)
        repo.put("activity", before.id, Codec.json.encodeToString(before), before.at)
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null,
            "Déplace la séance de renforcement du 14 novembre 2026 au 15 novembre 2026 à 18 heures", "move-thread")
        val resolution = AssistantIntentOrchestrator.resolve(reply.turn.userText,
            assistantWorld(Snapshot(repo.current(), true), pack, now, zone), reply.turn.selectedContext)!!
        val intent = resolution.intent as AssistantExecutableIntent.ActivityMove
        assertEquals(Instant.parse("2026-11-15T17:00:00Z").toEpochMilli(), intent.at)
        val heads = repo.current().map { it.id }
        val draft = repo.prepareAssistantActivityMove(before, intent.at, intent.zone, reply.turn.id, pack)
        assertEquals(heads, repo.current().map { it.id })
        val receipt = confirm(repo, draft)
        val reopened = Repository(db, clock)
        val after = Snapshot(reopened.current(), true)
        assertEquals(before.copy(at = intent.at, zone = intent.zone), after.activities.single {it.id==before.id})
        assertEquals(intent.at, reopened.current().single { it.kind == "activity" && it.entity == before.id }.at)
        assertTrue(after.input(pack).activities.isEmpty())
        val saved = reopened.conversation("move-thread").single()
        assertTrue(saved.confirmed)
        assertTrue(saved.receipt.contains(receipt.revision))
        assertTrue(saved.actions.any { it.kind == AssistantActions.OPEN_ACTIVITY && it.target == before.id })
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        repo.undoJournalChange(receipt.undo)
        assertEquals(before, Snapshot(reopened.current(), true).activities.single {it.id==before.id})
        assertEquals(before.at, reopened.current().single { it.kind == "activity" && it.entity == before.id }.at)
        assertFalse(reopened.conversation("move-thread").single().confirmed)
    }


    @Test fun cancellationUsesExactSourceAndReceiptAndExternalChangeRequiresANewReview() = database { repo, _, _ ->
        val before=planned()
        val other=before.copy(id="other",at=before.at-86400000L)
        listOf(before,other).forEach {repo.put("activity",it.id,Codec.json.encodeToString(it),it.at)}
        val selected=AssistantContextSelection("activity",before.id)
        val reply=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,"Annule cette séance","cancel-thread",selectedContext=selected)
        val world=assistantWorld(Snapshot(repo.current(),true),pack,now,zone)
        val proposal=AssistantIntentOrchestrator.resolve(reply.turn.userText,world,selected)!!
        assertEquals(before.id,((proposal.intent as AssistantExecutableIntent.Capability).request as CapabilityRequest.CancelPlannedActivity).id)
        val heads=repo.current()
        val oldDraft=repo.prepareAction(CapabilityValue.PlannedCancellation(before),reply.turn.id,pack)
        assertEquals(heads,repo.current())
        val changed=before.copy(notes="Source extérieure actuelle")
        repo.put("activity",changed.id,Codec.json.encodeToString(changed),changed.at)
        assertTrue(runCatching {confirm(repo,oldDraft)}.isFailure)
        assertEquals(changed,Snapshot(repo.current(),true).activities.single {it.id==before.id})
        val currentReply=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,"Annule cette séance","cancel-thread",selectedContext=selected)
        val fresh=AssistantIntentOrchestrator.resolve(currentReply.turn.userText,assistantWorld(Snapshot(repo.current(),true),pack,now,zone),selected)!!
        assertNotEquals(proposal.actionBinding(),fresh.actionBinding())
        val receipt=confirm(repo,repo.prepareAction(CapabilityValue.PlannedCancellation(changed),currentReply.turn.id,pack))
        assertEquals("cancel_planned_activity",receipt.capability)
        assertTrue(repo.conversation("cancel-thread").single {it.id==currentReply.turn.id}.confirmed)
        assertEquals(other,Snapshot(repo.current(),true).activities.single {it.id==other.id})
        repo.undoJournalChange(receipt.undo)
        assertEquals(changed,Snapshot(repo.current(),true).activities.single {it.id==before.id})
        assertFalse(repo.conversation("cancel-thread").single {it.id==currentReply.turn.id}.confirmed)
    }

    @Test fun ownMoveReceiptAllowsFreshCancellationOfTheSameIdButAnExternalRevisionStopsTheQueue() = database { repo, _, _ ->
        val before=planned();repo.put("activity",before.id,Codec.json.encodeToString(before),before.at)
        val selected=AssistantContextSelection("activity",before.id)
        val text="Déplace cette séance au 15 novembre 2026 à 18 h puis annule cette séance"
        val source=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,text,"move-cancel-thread",selectedContext=selected).turn
        fun current(rows:List<Entry>)=assistantWorld(Snapshot(rows,true),pack,now,zone)
        val rows=repo.current()
        val steps=(AssistantIntentOrchestrator.resolve(text,current(rows),selected)!!.intent as AssistantExecutableIntent.Sequence).steps
        val queue=AssistantActionQueue(source.conversation,source.id,AssistantActionSequences.fingerprint(source),selected,1,0,0,0,
            null,null,steps,AssistantActionSequences.heads(rows))
        val move=AssistantIntentOrchestrator.resolve(steps[0].text,current(rows),selected)!!.intent as AssistantExecutableIntent.ActivityMove
        val child=interpretAssistant(repo,Snapshot(rows,true),pack,null,steps[0].text,source.conversation,selectedContext=selected).turn
        val moved=confirm(repo,repo.prepareAssistantActivityMove(move.expected,move.at,move.zone,child.id,pack))
        val after=repo.current()
        val waiting=queue.copy(sending=true,beforeTurnIds=rows.filter {it.kind=="assistant_turn"}.map {it.entity}.toSet())
        val next=waiting.reconcile(after,waiting.canonicalTurns(after),null,
            AssistantActionQueue.ReceiptEvidence(moved.capability,moved.entity,moved.revision),null,null,false,false)
        assertTrue(next.ready);assertEquals(1,next.index)
        val cancellation=AssistantIntentOrchestrator.resolve(steps[1].text,current(after),selected)!!
        assertNotEquals(steps[1].binding,cancellation.actionBinding())
        assertTrue(next.acceptsPreparation(steps[1],cancellation,after))
        val changed=Snapshot(after,true).activities.single().copy(notes="Changement extérieur")
        repo.put("activity",changed.id,Codec.json.encodeToString(changed),changed.at)
        val outside=repo.current()
        assertFalse(next.acceptsPreparation(steps[1],AssistantIntentOrchestrator.resolve(steps[1].text,current(outside),selected),outside))
        assertNotNull(next.reconcile(outside,emptyList(),null,null,null,null,false,false).stopped)
        assertEquals(1,repo.conversation(source.conversation).count {it.confirmed})
    }
}

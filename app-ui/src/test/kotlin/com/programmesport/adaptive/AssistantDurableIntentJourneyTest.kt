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
class AssistantDurableIntentJourneyTest {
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

    @Test fun targetChangeIsUnitGroundedPreparedWithoutWriteAndConfirmedOnceWithDurableReceipt() = database { repo, db, clock ->
        val before = goal()
        repo.put("goal", before.id, Codec.json.encodeToString(before))
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null,
            "Modifie ma cible à 12 km", "target-thread", selectedContext = AssistantContextSelection("goal", before.id))
        val resolution = AssistantIntentOrchestrator.resolve(reply.turn.userText,
            assistantWorld(Snapshot(repo.current(), true), pack, now), reply.turn.selectedContext)!!
        val intent = resolution.intent as AssistantExecutableIntent.GoalTarget
        assertEquals(12_000.0, intent.target, 0.0)
        val heads = repo.current().map { it.id }
        val draft = repo.prepareAssistantGoalTarget(intent.expected, intent.target, reply.turn.id, pack)
        assertEquals(heads, repo.current().map { it.id })
        assertEquals(before, Snapshot(repo.current(), true).goals.single())
        val receipt = confirm(repo, draft)
        val reopened = Repository(db, clock)
        assertEquals(before.copy(target = 12_000.0, modified = clock.at), Snapshot(reopened.current(), true).goals.single())
        val saved = reopened.conversation("target-thread").single()
        assertTrue(saved.confirmed)
        assertTrue(saved.receipt.contains(receipt.revision))
        assertTrue(saved.actions.any { it.kind == AssistantActions.OPEN_GOAL && it.target == before.id })
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        assertEquals(12_000.0, Snapshot(repo.current(), true).goals.single().target!!, 0.0)
    }

    @Test fun changedGoalRevisionAndMismatchedUnitsCannotOverwriteTheCurrentGoal() = database { repo, _, _ ->
        val before = goal()
        repo.put("goal", before.id, Codec.json.encodeToString(before))
        assertNull(AssistantDurableRequests.targetFromEvidence(before, 12.0, "Modifie ma cible à 12 kg"))
        assertNull(AssistantDurableRequests.targetFromEvidence(before, 12.0, "Modifie ma cible à -12 km"))
        assertNull(AssistantDurableRequests.targetFromEvidence(before, 12.0, "Baisse ma cible de 12 km"))
        assertNull(AssistantDurableRequests.targetFromEvidence(before.copy(unit = "kg"), 5.0, "Je veux perdre 5 kg"))
        val draft = repo.prepareAssistantGoalTarget(before, 12_000.0, pack = pack)
        val changed = before.copy(priority = 1.5, modified = now)
        repo.put("goal", changed.id, Codec.json.encodeToString(changed))
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        assertEquals(changed, Snapshot(repo.current(), true).goals.single())
        assertTrue(runCatching { repo.prepareAssistantGoalTarget(changed, 0.0, pack = pack) }.isFailure)
    }

    @Test fun moveReplaysTheRealPlannerAndChangesOnlyThePlannedDateWithAReceipt() = database { repo, db, clock ->
        val before = planned()
        repo.put("activity", before.id, Codec.json.encodeToString(before), before.at)
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null,
            "Déplace cette séance au 15/11/2026 à 18 h", "move-thread", selectedContext = AssistantContextSelection("activity", before.id))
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
        assertEquals(before.copy(at = intent.at, zone = intent.zone), after.activities.single())
        assertEquals(intent.at, reopened.current().single { it.kind == "activity" && it.entity == before.id }.at)
        assertTrue(after.input(pack).activities.isEmpty())
        val saved = reopened.conversation("move-thread").single()
        assertTrue(saved.confirmed)
        assertTrue(saved.receipt.contains(receipt.revision))
        assertTrue(saved.actions.any { it.kind == AssistantActions.OPEN_ACTIVITY && it.target == before.id })
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        repo.undoJournalChange(receipt.undo)
        assertEquals(before, Snapshot(reopened.current(), true).activities.single())
        assertEquals(before.at, reopened.current().single { it.kind == "activity" && it.entity == before.id }.at)
        assertFalse(reopened.conversation("move-thread").single().confirmed)
    }

    @Test fun realizedActivitiesAndChangedAvailabilityAreNeverMoved() = database { repo, _, _ ->
        val realized = planned(ActivityState.COMPLETED)
        repo.put("activity", realized.id, Codec.json.encodeToString(realized), realized.at)
        val target = Instant.parse("2026-11-15T17:00:00Z").toEpochMilli()
        assertTrue(runCatching { repo.prepareAssistantActivityMove(realized, target, zone.id, pack = pack) }.isFailure)
        assertEquals(realized, Snapshot(repo.current(), true).activities.single())
        val before = planned()
        repo.put("activity", before.id, Codec.json.encodeToString(before), before.at)
        val draft = repo.prepareAssistantActivityMove(before, target, zone.id, pack = pack)
        repo.put("settings", "preferences", Codec.json.encodeToString(settings.copy(windows = listOf("19:00", "23:00"))))
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        assertEquals(before, Snapshot(repo.current(), true).activities.single())
        assertTrue(runCatching { repo.prepareAssistantActivityMove(before, target, zone.id, pack = pack) }.isFailure)
    }

    @Test fun restCannotCrossCivilMidnightAndARefreshedReviewHasADurableReceipt() = database(
        Instant.parse("2026-11-13T10:59:59Z").toEpochMilli()) { repo, db, clock ->
        val auckland = ZoneId.of("Pacific/Auckland")
        repo.put("settings", "preferences", Codec.json.encodeToString(settings.copy(timeZoneId = auckland.id)))
        val turn = AssistantTurn("rest-turn", "rest-thread", clock.at, "Prévois du repos aujourd’hui", "Repos à vérifier", "moteur",
            actions = listOf(AssistantActions.review("Vérifier le repos")))
        repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn), turn.at)
        val heads = repo.current().map { it.id }
        val beforeDay = AssistantDurableRequests.rest(assistantWorld(Snapshot(repo.current(), true), pack, clock.at, auckland))
        val draft = repo.prepareAssistantRestToday(turn.id)
        assertEquals(heads, repo.current().map { it.id })
        clock.at += 2_000
        val afterDay = AssistantDurableRequests.rest(assistantWorld(Snapshot(repo.current(), true), pack, clock.at, auckland))
        assertNotEquals(beforeDay.actionBinding(), afterDay.actionBinding())
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        assertTrue(Snapshot(repo.current(), true).decisions.isEmpty())
        val fresh = repo.prepareAssistantRestToday(turn.id)
        val receipt = confirm(repo, fresh)
        val reopened = Repository(db, clock)
        val after = Snapshot(reopened.current(), true)
        assertEquals(1, after.decisions.size)
        assertTrue(DayRestDecision.declined(after.decisions, after.activities, clock.at, auckland))
        val saved = reopened.conversation("rest-thread").single()
        assertTrue(saved.confirmed)
        assertTrue(saved.receipt.contains(receipt.revision))
        assertTrue(runCatching { confirm(repo, fresh) }.isFailure)
    }

    @Test fun restReviewIsRefusedAfterATimeZoneChangeAndDstMovesNeedAnExactCivilHour() = database { repo, _, _ ->
        val draft = repo.prepareAssistantRestToday()
        repo.put("settings", "preferences", Codec.json.encodeToString(settings.copy(timeZoneId = "Pacific/Auckland")))
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        assertTrue(Snapshot(repo.current(), true).decisions.isEmpty())
        val world = assistantWorld(Snapshot(), pack, Instant.parse("2027-10-30T08:00:00Z").toEpochMilli(), zone)
        assertNull(AssistantDurableRequests.move(planned(), "Déplace cette séance au 31/10/2027 à 02 h 30", world).intent)
        val spring = world.copy(now = Instant.parse("2027-03-27T08:00:00Z").toEpochMilli())
        assertNull(AssistantDurableRequests.move(planned(), "Déplace cette séance au 28/03/2027 à 02 h 30", spring).intent)
    }

    @Test fun bodyTargetUsesTheExistingBaselineCalendarAndIntakeGuardsInsideTheRepository() = database { repo, _, clock ->
        val before = goal().copy(id = "weight-goal", name = "Cible corporelle déclarée", quality = null, metric = "weight",
            target = 80.0, unit = "kg", exerciseTarget = null, baseline = 84.0, baselineAt = now,
            deadline = now + 56 * 86_400_000L)
        repo.put("goal", before.id, Codec.json.encodeToString(before))
        assertTrue(runCatching { repo.prepareAssistantGoalTarget(before, 5.0, pack = pack) }.isFailure)
        assertTrue(runCatching { repo.prepareAssistantGoalTarget(before, 60.0, pack = pack) }.isFailure)
        assertEquals(before, Snapshot(repo.current(), true).goals.single())
        val draft = repo.prepareAssistantGoalTarget(before, 81.0, pack = pack)
        assertEquals(before, Snapshot(repo.current(), true).goals.single())
        confirm(repo, draft)
        assertEquals(before.copy(target = 81.0, modified = clock.at), Snapshot(repo.current(), true).goals.single())
    }
}

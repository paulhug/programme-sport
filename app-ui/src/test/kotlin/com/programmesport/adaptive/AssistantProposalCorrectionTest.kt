package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.programme.ProgramSheet
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class AssistantProposalCorrectionTest {
    private val pack = ContentPack.load()
    private val now = System.currentTimeMillis()
    private val zone = ZoneId.of("Europe/Paris")
    private val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    private val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; " +
        "échéance le ${today.plusMonths(6).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))}"
    private fun goal() = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null, "", 1.0,
        null, GoalStatus.ACTIVE, now - 1000, now - 1000, ambitionConfiguration = AmbitionProtocols.configure(phrase, pack, emptyList()))
    private val selected get() = AssistantContextSelection("goal", goal().id)
    private fun <T> database(block: suspend (Repository) -> T): T = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
        try {
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, easyPace = 390,
                coachMaxMinutes = 180, weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))))
            repo.put("goal", goal().id, Codec.json.encodeToString(goal()))
            pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
            block(repo)
        } finally { db.close() }
    }
    private suspend fun reply(repo: Repository, text: String, context: AssistantContextSelection? = selected): AssistantReply {
        org.robolectric.shadows.ShadowSystemClock.advanceBy(Duration.ofMillis(1))
        return interpretAssistant(repo, Snapshot(repo.current(), true), pack, null, text, "correction-thread", selectedContext = context)
    }
    private suspend fun current(repo: Repository) = Snapshot(repo.current(), true)
    private suspend fun replay(repo: Repository, turn: AssistantTurn): AssistantIntentResolution {
        val rows = repo.current()
        val payload = requireNotNull(AssistantProposalCorrections.decode(turn.actions.single { it.kind == AssistantActions.REVIEW }.target))
        return requireNotNull(AssistantProposalCorrections.replay(payload, turn, assistantWorld(Snapshot(rows, true), pack, now), rows))
    }
    private suspend fun confirm(repo: Repository, draft: ActionDraft): ActionReceipt {
        val gateway = AssistantGateway()
        return repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
    }

    @Test fun correctionRetiresOldReviewAndDraftWithoutWritingAnyTargetThenNewCanonicalConfirmationKeepsSixGoals() = database { repo ->
        val initial = reply(repo, "Modifie ma cible développé couché à 150 kg").turn
        val oldIntent = AssistantIntentOrchestrator.resolve(initial.userText, assistantWorld(current(repo), pack, now), selected)!!.intent as AssistantExecutableIntent.CompositeTarget
        val oldReview = repo.assistantCompositeTargetReview(oldIntent.expected, oldIntent.selection, oldIntent.target, pack)
        val oldDraft = repo.prepareAssistantCompositeTarget(oldReview, pack, initial.id)
        val before = repo.current().filterNot { it.kind == "assistant_turn" }
        val revised = reply(repo, "Non, plutôt 160 kg").turn
        assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
        val savedOld = repo.conversation("correction-thread").single { it.id == initial.id }
        assertEquals(initial.copy(actions = initial.actions.filterNot { it.kind in setOf(AssistantActions.REVIEW, AssistantActions.ASK) }), savedOld)
        assertTrue(runCatching { confirm(repo, oldDraft) }.isFailure)
        assertTrue(runCatching { repo.prepareAssistantCompositeTarget(oldReview, pack, initial.id) }.isFailure)
        val intent = replay(repo, revised).intent as AssistantExecutableIntent.CompositeTarget
        assertEquals(160.0, intent.target, 0.0)
        val review = repo.assistantCompositeTargetReview(intent.expected, intent.selection, intent.target, pack)
        val receipt = confirm(repo, repo.prepareAssistantCompositeTarget(review, pack, revised.id))
        val after = current(repo).goals.single()
        val sheet = ProgramSheet.parse(after.name, today, pack.exercises)
        assertEquals(6, sheet.goals.size)
        assertEquals(listOf(160.0), sheet.goals.single { it.exercise == "bench" }.targets)
        assertEquals(ProgramSheet.parse(goal().name, today, pack.exercises).goals.drop(1), sheet.goals.drop(1))
        assertEquals(180, sheet.goals.single { it.exercise == "pushup" }.windowSeconds)
        assertNotNull(after.heldPath)
        val turns = repo.conversation("correction-thread")
        assertFalse(turns.single { it.id == initial.id }.confirmed)
        assertTrue(turns.single { it.id == revised.id }.confirmed)
        repo.undoJournalChange(receipt.undo)
        assertEquals(goal(), current(repo).goals.single())
    }

    @Test fun repeatedCorrectionUsesLatestExactProposalAndNeverRevivesItsRetiredAncestor() = database { repo ->
        val initial = reply(repo, "Modifie ma cible développé couché à 150 kg").turn
        val second = reply(repo, "Non, plutôt 160 kg").turn
        val third = reply(repo, "Finalement 170 kg").turn
        assertEquals(170.0, (replay(repo, third).intent as AssistantExecutableIntent.CompositeTarget).target, 0.0)
        val turns = repo.conversation("correction-thread")
        assertTrue(turns.filter { it.id in setOf(initial.id, second.id) }.all { it.actions.none { action -> action.kind == AssistantActions.REVIEW } })
        assertEquals(goal(), current(repo).goals.single())
        val invalid = reply(repo, "Non, plutôt -180 kg").turn
        assertTrue(invalid.actions.none { it.kind == AssistantActions.REVIEW })
        assertEquals(goal(), current(repo).goals.single())
    }

    @Test fun dateOnlyCorrectionKeepsPreviouslyProposedHourRatherThanOriginalActivityHourAndTomorrowRestIsNotInvented() = database { repo ->
        val plan = pack.templates.single { it.id == "foundation" }
        val activity = Activity("planned", plan.sport, today.plusDays(2).atTime(10, 0).atZone(zone).toInstant().toEpochMilli(), zone.id,
            duration = Coach.estimateMinutes(plan) * 60L, sources = listOf(Source(Origin.MANUAL, plan.name, at = now, recordId = "planner:${plan.id}")),
            targets = plan.steps, state = ActivityState.PLANNED,
            planned = plan.steps.groupBy { it.exercise }.mapValues { (_, steps) -> steps.sumOf { it.sets } })
        repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
        val context = AssistantContextSelection("activity", activity.id)
        val day = today.plusDays(4).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
        reply(repo, "Déplace cette séance au $day à 18 h", context)
        val correction = reply(repo, "Seulement demain", context).turn
        val intent = replay(repo, correction).intent as AssistantExecutableIntent.ActivityMove
        assertEquals(today.plusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli(), intent.at)
        assertEquals(activity, intent.expected)
        assertEquals(activity, repo.activity(activity.id))
        reply(repo, "Prévois du repos aujourd’hui", null)
        val rest = reply(repo, "Seulement demain", null).turn
        assertTrue(rest.actions.none { it.kind == AssistantActions.REVIEW })
        assertTrue(rest.answer.contains("ne peux pas"))
        assertTrue(current(repo).decisions.isEmpty())
        assertEquals(activity, repo.activity(activity.id))
    }

    @Test fun canonicalReplacementRollsBackNewTurnWhenExpectedSourceChangedConfirmedOrDeleted() = database { repo ->
        for (mutation in listOf("changed", "confirmed", "deleted")) {
            val old = AssistantTurn("old-$mutation", "cas-$mutation", now, "proposition", "Réponse", "local",
                actions = listOf(AssistantAction(AssistantActions.REVIEW, "Vérifier", "v11-intent:source")))
            repo.put("assistant_turn", old.id, Codec.json.encodeToString(old), old.at)
            when (mutation) {
                "changed" -> repo.put("assistant_turn", old.id, Codec.json.encodeToString(old.copy(answer = "Nouvelle tête")), old.at)
                "confirmed" -> repo.put("assistant_turn", old.id, Codec.json.encodeToString(old.copy(confirmed = true)), old.at)
                else -> repo.delete("assistant_turn", old.id)
            }
            val revised = old.copy(id = "new-$mutation", userText = "Non plutôt")
            val lease = repo.beginAssistantCommit(old.conversation)
            try { assertTrue(runCatching { repo.commitAssistantTurn(lease, revised, old) }.isFailure) }
            finally { repo.closeAssistantCommit(lease) }
            assertTrue(repo.current().none { it.kind == "assistant_turn" && it.entity == revised.id })
            if (mutation != "deleted") assertTrue(repo.conversation(old.conversation).single().actions.any { it.kind == AssistantActions.REVIEW })
        }
    }

    @Test fun changedContextCannotBorrowOldProposalAndLiveBudgetCorrectionKeepsExplicitBasisWithoutDroppingAnotherCommand() = database { repo ->
        val first = reply(repo, "Modifie ma cible développé couché à 150 kg").turn
        val wrong = AssistantContextSelection("goal", "another-goal")
        val correction = reply(repo, "Non plutôt 160 kg", wrong).turn
        assertTrue(correction.actions.none { it.kind == AssistantActions.REVIEW })
        assertTrue(repo.conversation("correction-thread").single { it.id == first.id }.actions.any { it.kind == AssistantActions.REVIEW })
        val session = SessionReducer.start("live-budget", pack.templates.single { it.id == "foundation" }, now)
        val settings = Settings(timeZoneId = zone.id)
        val world = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, settings, live = true, sessions = listOf(session)), emptyList(), now = now, zone = zone)
        val context = AssistantContextSelection("session", session.id)
        val text = "Raccourcis ma séance à 20 minutes au total"
        val initial = AssistantIntentOrchestrator.resolve(text, world, context)!!
        val source = AssistantTurn("live-proposal", "live-thread", now, text, initial.explanation, "local", actions = initial.plan(text).actions, selectedContext = context)
        val next = AssistantProposalCorrections.resolve("Garde 30 minutes restantes", world, context, listOf(source))!!
        val budget = next.resolution.intent as AssistantExecutableIntent.LiveBudget
        assertEquals(30, budget.minutes); assertEquals(LiveBudgetBasis.REMAINING, budget.basis)
        val unsupported = AssistantProposalCorrections.resolve("Garde 30 minutes restantes et supprime ma séance", world, context, listOf(source))!!
        assertNull(unsupported.resolution.intent)
        assertEquals(session, world.input.sessions.single())
    }
}

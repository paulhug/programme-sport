package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.CompositeTargetRevision
import com.programmesport.programme.ProgramSheet
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class AssistantCompositeTargetP4Test {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; " +
        "améliorer mon cardio ; échéance le 20/03/2027"
    private fun goal() = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null,
        "", 1.0, LocalDate.of(2027, 3, 20).atStartOfDay(zone).toInstant().toEpochMilli(), GoalStatus.ACTIVE, now - 1000, now - 1000,
        ambitionConfiguration = AmbitionProtocols.configure(phrase, pack, emptyList()))
    private fun sheet(value: Goal) = ProgramSheet.parse(value.name,
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), pack.exercises)
    private fun world(value: Goal = goal()): AssistantWorld {
        val base = assistantWorld(Snapshot(), pack, now, zone)
        return base.copy(goals = listOf(value), input = base.input.copy(goals = listOf(value)))
    }
    private val selected get() = AssistantContextSelection("goal", goal().id)
    private fun resolve(text: String, value: Goal = goal()) = AssistantIntentOrchestrator.resolve(text, world(value), selected)!!
    private fun <T> database(block: suspend (Repository, LocalDatabase) -> T): T = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
        try {
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id)))
            repo.put("goal", goal().id, Codec.json.encodeToString(goal()))
            block(repo, db)
        } finally { db.close() }
    }
    private fun intent(text: String) = resolve(text).intent as AssistantExecutableIntent.CompositeTarget
    private suspend fun review(repo: Repository, intent: AssistantExecutableIntent.CompositeTarget) =
        repo.assistantCompositeTargetReview(intent.expected, intent.selection, intent.target, pack)
    private suspend fun confirm(repo: Repository, draft: ActionDraft): ActionReceipt {
        val gateway = AssistantGateway()
        return repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
    }

    @Test fun sixObjectivesSelectOnlyDeclaredTargetsAndKeepUnknownMeasuresUnknown() {
        val original = sheet(goal())
        assertEquals(6, original.goals.size)
        listOf("développé couché à 150 kg" to "bench", "tractions à 30 répétitions" to "pullup",
            "pompes à 120 répétitions" to "pushup").forEach { (request, exercise) ->
            val result = intent("Modifie ma cible $request")
            assertEquals(original.goals.single { it.exercise == exercise }, result.selection.goal)
            assertEquals(goal(), result.expected)
            assertEquals(0, result.selection.targetIndex)
        }
        listOf("grip à 60 secondes", "composition corporelle à 18 %", "cardio à 10 km").forEach { request ->
            val result = resolve("Modifie ma cible $request")
            assertNull(result.intent)
            assertTrue(result.explanation.contains("mesure"))
        }
        assertEquals(180, original.goals.single { it.exercise == "pushup" }.windowSeconds)
    }

    @Test fun ambiguityUnitsDeltaWindowAndModelSelectedOldValueNeverBecomeAWriteProposal() {
        listOf("Modifie ma cible à 150 kg", "Modifie ma cible développé couché à 150 répétitions",
            "Modifie ma cible développé couché à 150", "Modifie ma cible pompes à 120 en 2 min",
            "Modifie ma cible tractions et pompes à 30 répétitions").forEach { assertNull(resolve(it).intent) }
        val text = "Modifie ma cible développé couché de 140 kg à 150 kg"
        val args = buildJsonObject {
            put("operation", "adjust_goal_target"); put("quote", text); put("goal_id", goal().id); put("target_value", "140")
        }
        // L'ancienne valeur choisie par le modèle n'est plus du tout une résolution structurée (aucune proposition,
        // aucune écriture) : le refus est désormais en amont, avant toute intention (ca29cfcc5).
        assertNull(AssistantStructuredActions.resolve(args, text, world(), selected)?.intent)
        assertNotNull(AssistantStructuredActions.resolve(buildJsonObject {
            args.forEach { (key, value) -> put(key, value) }; put("target_value", "150")
        }, text, world(), selected)!!.intent)
        assertNull(AssistantCompositeTarget.resolve("Augmente ma cible développé couché de 5 kg", goal(), 5.0, world())!!.intent)
    }

    @Test fun preparationAndAbandonedReviewWriteNothingAndConfirmationNeedsAnActualPermit() = database { repo, _ ->
        val discarded = goal().copy(id = "discarded-ambition")
        repo.put("goal", discarded.id, Codec.json.encodeToString(discarded))
        repo.delete("goal", discarded.id)
        val before = repo.current()
        val prepared = review(repo, intent("Modifie ma cible développé couché à 150 kg"))
        val draft = repo.prepareAssistantCompositeTarget(prepared, pack)
        assertEquals(before, repo.current())
        assertTrue(runCatching { repo.confirmAction(draft, AssistantGateway(), null) }.isFailure)
        assertEquals(before, repo.current())
        // Dropping this ephemeral review is cancellation; there is no pending journal mutation to undo.
        assertEquals(goal(), Snapshot(repo.current(), true).goals.single())
        assertNull(Snapshot(repo.current(), true).goals.single().heldPath)
    }

    @Test fun confirmedChangePersistsFullProgramAndCanonicalTurnAndUndoRestoresBoth() = database { repo, db ->
        val text = "Modifie ma cible pompes à 120 répétitions"
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null, text,
            "composite-thread", selectedContext = selected)
        val proposal = review(repo, intent(text))
        val draft = repo.prepareAssistantCompositeTarget(proposal, pack, reply.turn.id)
        val receipt = confirm(repo, draft)
        val reopened = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
        val after = Snapshot(reopened.current(), true).goals.single()
        assertEquals(goal().id, after.id); assertEquals(goal().created, after.created)
        assertEquals(6, sheet(after).goals.size)
        assertEquals(listOf(120.0), sheet(after).goals.single { it.exercise == "pushup" }.targets)
        assertEquals(180, sheet(after).goals.single { it.exercise == "pushup" }.windowSeconds)
        assertEquals(sheet(goal()).goals.filterNot { it.exercise == "pushup" }, sheet(after).goals.filterNot { it.exercise == "pushup" })
        assertEquals(goal().ambitionConfiguration!!.choices, after.ambitionConfiguration!!.choices)
        assertEquals(proposal.project, HeldPathCodec.readProject(requireNotNull(after.heldPath)))
        assertTrue(reopened.conversation("composite-thread").single().confirmed)
        assertTrue(reopened.conversation("composite-thread").single().receipt.contains(receipt.revision))
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        repo.undoJournalChange(receipt.undo)
        assertEquals(goal(), Snapshot(repo.current(), true).goals.single())
        assertFalse(repo.conversation("composite-thread").single().confirmed)
    }

    @Test fun changedHeadOldButtonAndRevokedConsentCannotAdoptTheOldReview() = database { repo, _ ->
        val text = "Modifie ma cible développé couché à 150 kg"
        val old = resolve(text)
        val proposal = review(repo, intent(text))
        val draft = repo.prepareAssistantCompositeTarget(proposal, pack)
        val changed = goal().copy(priority = 1.5, modified = now)
        repo.put("goal", changed.id, Codec.json.encodeToString(changed))
        assertNotEquals(old.actionBinding(), resolve(text, changed).actionBinding())
        assertTrue(runCatching { confirm(repo, draft) }.isFailure)
        assertTrue(runCatching { repo.prepareAssistantCompositeTarget(proposal, pack) }.isFailure)
        assertEquals(changed, Snapshot(repo.current(), true).goals.single())
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, assistantHealthAccess = true)))
        val current = repo.assistantCompositeTargetReview(changed, intent(text).selection, 150.0, pack)
        val next = repo.prepareAssistantCompositeTarget(current, pack)
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, assistantHealthAccess = false)))
        assertTrue(runCatching { confirm(repo, next) }.isFailure)
        assertEquals(changed, Snapshot(repo.current(), true).goals.single())
    }
}

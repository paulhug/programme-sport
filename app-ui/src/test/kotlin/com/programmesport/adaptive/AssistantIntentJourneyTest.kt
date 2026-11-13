package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class AssistantIntentJourneyTest {
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private fun goal(id: String = "goal-a", name: String = "Courir régulièrement") = Goal(
        id, name, "aerobic", "distance", 10_000.0, "m", 1.0,
        now + 30 * 86_400_000L, GoalStatus.ACTIVE, now - 86_400_000L, now - 86_400_000L)
    private fun world(goals: List<Goal> = listOf(goal()), zone: ZoneId = ZoneId.of("Europe/Paris")): AssistantWorld {
        val pack = ContentPack.load()
        return assistantWorld(Snapshot(), pack, now, zone).copy(goals = goals)
    }

    @Test fun contextualPauseWritesOnlyAfterReviewAndKeepsItsPersistedReceipt() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val initial = goal()
            repo.put("goal", initial.id, Codec.json.encodeToString(initial))
            val pack = ContentPack.load()
            val attached = AssistantContextSelection("goal", initial.id)
            val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null,
                "Mets cette ambition en pause", "intent-thread", selectedContext = attached)
            assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport?.engine)
            assertEquals(AssistantActions.REVIEW, reply.turn.actions.single().kind)
            assertEquals(GoalStatus.ACTIVE, Snapshot(repo.current(), true).goals.single().status)
            assertFalse(repo.conversation("intent-thread").single().confirmed)

            val resolution = AssistantIntentOrchestrator.resolve(reply.turn.userText,
                assistantWorld(Snapshot(repo.current(), true), pack, now), reply.turn.selectedContext)!!
            val request = (resolution.intent as AssistantExecutableIntent.Capability).request
            val result = CapabilityUi.invoke(request, Snapshot(repo.current(), true), pack, now)
            val draft = repo.prepareAction(requireNotNull(result.value), reply.turn.id, pack)
            val gateway = AssistantGateway()
            val receipt = repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))

            // A new repository owner reads the canonical goal and the same durable chat receipt.
            val reopened = Repository(db)
            assertEquals(initial.copy(status = GoalStatus.PAUSED),
                Snapshot(reopened.current(), true).goals.single().copy(modified = initial.modified))
            val saved = reopened.conversation("intent-thread").single()
            assertTrue(saved.confirmed)
            assertFalse(saved.receipt.isNullOrBlank())
            assertEquals("pause_goal", receipt.capability)
            assertTrue(saved.actions.any { it.kind == AssistantActions.OPEN_GOAL && it.target == initial.id })
            val second = runCatching { repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false)) }
            assertTrue(second.isFailure)
        } finally { db.close() }
    }

    @Test fun itineraryUsesTheSameGroundedProposalForLocalAndStructuredRequests() {
        val text = "Prépare un trajet depuis Saint-Malo vers Rennes à pied"
        val local = AssistantIntentOrchestrator.resolve(text, world())!!
        val request = (local.intent as AssistantExecutableIntent.Itinerary).request
        assertEquals("Saint-Malo", request.departure)
        val arguments = buildJsonObject {
            put("operation", "prepare_itinerary"); put("quote", text)
            put("departure", "Saint-Malo"); put("arrival", "Rennes"); put("travel", "walk")
        }
        val structured = AssistantStructuredActions.resolve(arguments, text, world(), null)!!
        assertEquals(local.actionBinding(), structured.actionBinding())
        assertNull(AssistantStructuredActions.resolve(JsonObject(arguments + ("arrival" to JsonPrimitive("Nantes"))), text, world(), null))
        assertNull(AssistantStructuredActions.resolve(JsonObject(arguments + ("travel" to JsonPrimitive("bike"))), text, world(), null))
        assertNull(AssistantIntentOrchestrator.resolve("Prépare un trajet de 8 km depuis Paris vers Lyon", world())!!.intent)
        assertNull(AssistantStructuredActions.resolve(buildJsonObject {
            put("operation", "prepare_route"); put("quote", "Prépare un trajet de 8 km depuis Paris vers Lyon")
            put("distance_km", 8); put("place", "Paris vers Lyon")
        }, "Prépare un trajet de 8 km depuis Paris vers Lyon", world(), null))
    }

    @Test fun twoNamedGoalsOrNoIdentityNeverProduceAWritableIntent() {
        val goals = listOf(goal(), goal("goal-b", "Renforcer mon dos"))
        assertNull(AssistantIntentOrchestrator.resolve("Mets mon ambition en pause", world(goals))!!.intent)
        assertNull(AssistantIntentOrchestrator.resolve("Mets Courir régulièrement en pause", world(goals),
            AssistantContextSelection("goal", "goal-b"))!!.intent)
        val resolved = AssistantIntentOrchestrator.resolve("Mets l’ambition Renforcer mon dos en pause", world(goals))!!
        assertEquals(CapabilityRequest.PauseGoal("goal-b"),
            (resolved.intent as AssistantExecutableIntent.Capability).request)
    }

    @Test fun negativeCommandsAndMedicalQuestionsKeepTheExistingConversationPipeline() {
        assertNull(AssistantIntentOrchestrator.resolve("Ne mets pas mon ambition en pause", world(), AssistantContextSelection("goal", "goal-a")))
        assertNull(AssistantIntentOrchestrator.resolve("Je veux pas de repos aujourd’hui", world()))
        assertNull(AssistantIntentOrchestrator.resolve("J’ai une douleur thoracique, prépare ma semaine", world()))
        assertNull(AssistantIntentOrchestrator.resolve("Pourquoi une sauvegarde est-elle chiffrée ?", world()))
    }

    @Test fun outdoorRequiresAnExplicitDistanceAndExactPlaceChoiceBeforeGeometry() {
        val result = AssistantIntentOrchestrator.resolve("Prépare un parcours de 8,5 km depuis Lyon", world())!!
        val route = result.intent as AssistantExecutableIntent.Outdoor
        assertEquals(8_500.0, requireNotNull(route.distanceM), 0.0)
        assertEquals("Lyon", route.place)
        assertEquals(TravelMode.RUN, route.travel)
        assertNull(AssistantIntentOrchestrator.resolve("Prépare un parcours depuis Lyon", world())!!.intent)
        assertNull(AssistantIntentOrchestrator.resolve("Prépare un parcours de 0 km depuis Lyon", world())!!.intent)
        assertNull(AssistantIntentOrchestrator.resolve("Prépare un parcours de 8 km ou 12 km depuis Lyon", world())!!.intent)
    }

    @Test fun anExplicitDateIsValidatedAndCannotSilentlyChangeAnAmbitionTarget() {
        val context = AssistantContextSelection("goal", "goal-a")
        val resolution = AssistantIntentOrchestrator.resolve("Prolonge cette ambition au 18/12/2026", world(), context)!!
        assertEquals(CapabilityRequest.ExtendGoalDeadline("goal-a",
            Instant.parse("2026-12-17T23:00:00Z").toEpochMilli()),
            (resolution.intent as AssistantExecutableIntent.Capability).request)
        assertNull(AssistantIntentOrchestrator.resolve("Prolonge cette ambition au 31/02/2027", world(), context)!!.intent)
    }

    @Test fun replacementUsesSpecificEngineValuesAndKeepsEveryRecordedSetWhenApplied() {
        val pack = ContentPack.load()
        val plan = pack.templates.first { it.id == "foundation" }
        val target = plan.steps.first { it.block == Block.MAIN }
        val recorded = SetResult("recorded", target.id, target.exercise, target.block, 1, now - 1_000,
            target.load, reps = target.reps, seconds = target.seconds, distanceM = target.distanceM,
            rir = 4, rpe = 4.0, techniqueOk = true, perSide = target.perSide)
        val session = SessionReducer.start("live", plan, now - 10_000).copy(current = target.id,
            stage = Stage.WORK, actual = listOf(recorded),
            done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet())
        val input = Input(emptyList(), emptyList(), emptyList(),
            pack.equipment.map { if (it.id == "bench") it.copy(confirmed = true) else it }, Settings(),
            live = true, sessions = listOf(session))
        val request = AssistantExecutableIntent.LiveReplacement(session.id, target.id, "incline_pushup", AssistantSessionScope.binding(session))
        val prepared = AssistantLiveReplacement.prepare(pack, input, session, request, now)
        assertNotNull(prepared.unavailable, prepared.edit)
        assertEquals(listOf(recorded), session.actual)
        val changed = SessionReducer.apply(session, Action("replace", session.id, ActionKind.EDIT_PLAN,
            now, 1, "boot", edit = prepared.edit))
        assertEquals(listOf(recorded), changed.actual)
        assertTrue(changed.retired.contains(target.id))
        val replacement = changed.plan.steps.single { it.id == prepared.edit!!.step!!.id }
        assertEquals("incline_pushup", replacement.exercise)
        assertEquals(SpecificWarmup.remainingPrerequisites(session, target), replacement.dependsOn)
        assertNotNull(replacement.suggestion)
        assertEquals(1, replacement.sets)
        assertEquals("Replacing the unfinished work must not add sets to those already recorded",
            target.sets, changed.actual.count {it.step==target.id}+replacement.sets)
        assertEquals(6, replacement.reps)
        assertEquals(4, replacement.rir)
        assertNull(AssistantLiveReplacement.prepare(pack, input,
            session.copy(done = session.done + target.id), request, now).edit)
    }

    @Test fun shortSessionKeepsItsBudgetThroughTheReviewAndRejectsAChangedSource() {
        val pack = ContentPack.load()
        val original = pack.templates.first { it.id == "foundation" }
        val source = SessionReducer.start("source-session", original, now - 86_400_000L)
            .copy(finished = now - 86_000_000L, stage = Stage.COMPLETE)
        val budget = Coach.estimateMinutes(original) - 2
        val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 420), sessions = listOf(source))
        val world = world().copy(input = input)
        val resolution = AssistantIntentOrchestrator.resolve("Raccourcis cette séance à $budget minutes", world,
            AssistantContextSelection("session", source.id))!!
        val intent = resolution.intent as AssistantExecutableIntent.ShortSession
        assertEquals(budget, intent.minutes)
        assertEquals(source.id, intent.sourceSessionId)
        val prepared = AssistantShortSession.prepare(world, intent)
        assertNotNull(prepared.unavailableFr, prepared.plan)
        assertTrue(prepared.estimatedMinutes!! <= budget)
        assertEquals(original.steps.map { it.exercise }, prepared.plan!!.steps.map { it.exercise })
        assertEquals(original, source.plan)
        val changed = world.copy(input = input.copy(sessions = listOf(source.copy(plan = original.copy(
            steps = original.steps.mapIndexed { index, step -> if (index == 1) step.copy(rest = step.rest + 1) else step })))))
        assertNull(AssistantShortSession.prepare(changed, intent).plan)
        assertNull(AssistantIntentOrchestrator.resolve("Raccourcis cette séance à 20 min ou 30 min", world,
            AssistantContextSelection("session", source.id))!!.intent)
    }

    @Test fun localModelUnderstandsAFreeRequestButOnlyTheDomainCanPrepareTheBoundAction() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val goal = goal()
            repo.put("goal", goal.id, Codec.json.encodeToString(goal))
            val original = "Peux-tu laisser cet objectif de côté pendant quelque temps ?"
            val arguments = buildJsonObject { put("operation", "pause_goal"); put("goal_id", goal.id); put("quote", original) }
            var calls = 0
            val backend = object : LocalChatBackend {
                override val modelId = "synthetic-local-understanding"
                override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                    calls++
                    assertEquals(AssistantStructuredActions.SYSTEM, conversation.preface)
                    assertTrue(message.contains(original))
                    return ChatReply(arguments.toString(), modelId = modelId)
                }
            }
            val reply = interpretAssistant(repo, Snapshot(repo.current(), true), ContentPack.load(), backend,
                original, "free-intent", selectedContext = AssistantContextSelection("goal", goal.id))
            assertEquals(1, calls)
            assertEquals(AssistantEngine.LOCAL_MODEL, reply.turn.engineReport.engine)
            assertEquals("synthetic-local-understanding", reply.turn.model)
            val payload = AssistantStructuredActions.decode(reply.turn.actions.single().target)!!
            val resolved = AssistantStructuredActions.resolve(payload.arguments, original,
                assistantWorld(Snapshot(repo.current(), true), ContentPack.load(), now), reply.turn.selectedContext)!!
            assertEquals(payload.binding, resolved.actionBinding())
            assertEquals(CapabilityRequest.PauseGoal(goal.id),
                (resolved.intent as AssistantExecutableIntent.Capability).request)
            assertEquals(GoalStatus.ACTIVE, Snapshot(repo.current(), true).goals.single().status)
            assertFalse(repo.conversation("free-intent").single().confirmed)
        } finally { db.close() }
    }

    @Test fun structuredArgumentsCannotInventNumbersPlacesOrAnUnmentionedGoal() {
        val original = "J’ai 20 minutes pour ma séance."
        fun arguments(vararg values: Pair<String, String>) = buildJsonObject { values.forEach { put(it.first, it.second) } }
        assertNull(AssistantStructuredActions.resolve(arguments("operation" to "shorten_session", "quote" to original,
            "minutes" to "200"), original, world(), null))
        assertNull(AssistantStructuredActions.resolve(arguments("operation" to "prepare_route", "quote" to original,
            "distance_km" to "8", "place" to "Lyon"), original, world(), null))
        assertNull(AssistantStructuredActions.resolve(arguments("operation" to "pause_goal", "quote" to original,
            "goal_id" to "goal-a"), original, world(), null))
        assertNull(AssistantStructuredActions.resolve(arguments("operation" to "open_backup", "quote" to "citation inventée"),
            original, world(), null))
        assertNull(AssistantStructuredActions.decode(AssistantStructuredActions.PREFIX + "{\"operation\":\"rest_today\"}"))
    }
}

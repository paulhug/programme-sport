package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.programme.ProgramSheet
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantCompositeCreationHandoffTest {
    private val pack = ContentPack.load()
    private val phrase = "Je veux un nouveau programme unique : développé couché 140 kg (actuellement 60 kg) ; " +
        "passer de 6 à 25 tractions ; 100 pompes en 180 s ; améliorer mon grip ; perdre du gras ; améliorer mon cardio. " +
        "Je souhaite relire tous les axes ensemble et choisir les mesures qui manquent dans une préparation progressive dont je pourrai préciser les conditions."
    private fun database(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = false, assistantHealthAccess = false)))
            block(repo)
        } finally { db.close() }
    }
    private suspend fun send(repo: Repository, text: String = phrase, selected: AssistantContextSelection? = null) =
        interpretAssistant(repo, Snapshot(repo.current(), true), pack, null, text, "creation-thread", selectedContext = selected).turn
    private fun offer(turn: AssistantTurn) = requireNotNull(AssistantCreationHandoff.decode(AssistantCreationHandoff.encode(turn, turn.userText)))

    @Test fun sixAxesStayOneTypedCreationAheadOfTheFourActionQueueEvenWithAnExistingGoalContext() = database { repo ->
        val now = System.currentTimeMillis()
        val old = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", "Programme existant", null, "free", null, "", 1.0,
            null, GoalStatus.ACTIVE, now, now)
        repo.put("goal", old.id, Codec.json.encodeToString(old))
        val before = repo.current()
        val selected = AssistantContextSelection("goal", old.id)
        val turn = send(repo, selected = selected)
        assertEquals(phrase, turn.userText)
        assertEquals(1, turn.actions.count { it.kind == AssistantActions.REVIEW })
        val world = assistantWorld(Snapshot(repo.current(), true), pack, now)
        val intent = requireNotNull(AssistantIntentOrchestrator.resolve(phrase, world, selected)).intent as AssistantExecutableIntent.Destination
        assertNull(AssistantActionSequences.resolve(phrase, world, selected))
        val structured = AssistantStructuredActions.resolve(buildJsonObject {
            put("operation", "adjust_goal_target"); put("quote", phrase.take(100)); put("target_value", 140)
        }, phrase, world, selected)
        assertEquals(intent, structured?.intent) // A model cannot collapse six axes into its proposed scalar edit.
        assertEquals("ambition", intent.navigation.kind); assertEquals(phrase, intent.navigation.id)
        assertEquals(6, ProgramSheet.parse(requireNotNull(intent.navigation.id), java.time.LocalDate.now(), pack.exercises).goals.size)
        assertFalse(turn.answer.contains("quatre actions")); assertFalse(turn.confirmed)
        val source = offer(turn)
        assertEquals(phrase, source.phrase)
        assertTrue(AssistantCreationHandoff.current(repo, pack, source, repo.beginAssistantCommit(source.conversation)) { true })
        assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
        assertTrue(Snapshot(repo.current(), true).sessions.isEmpty()); assertTrue(Snapshot(repo.current(), true).activities.isEmpty())
    }

    @Test fun correctionRetiresTheExactOldTransferAndCancellationThenReopeningNeedsFreshCanonicalAdmission() = database { repo ->
        val old = send(repo)
        val oldOffer = offer(old)
        val oldLease = repo.beginAssistantCommit(old.conversation)
        val corrected = phrase.replace("140 kg", "150 kg")
        val resolution = requireNotNull(AssistantIntentOrchestrator.resolve(corrected,
            assistantWorld(Snapshot(repo.current(), true), pack, System.currentTimeMillis())))
        val plan = resolution.plan(corrected)
        val next = old.copy(id = "corrected-source", userText = corrected, answer = plan.fallback, engineFacts = plan.facts, actions = plan.actions)
        repo.commitAssistantTurn(repo.beginAssistantCommit(old.conversation), next, replaces = old)
        assertFalse(AssistantCreationHandoff.current(repo, pack, oldOffer, oldLease) { true })
        val currentOffer = offer(next)
        val lease = repo.beginAssistantCommit(next.conversation)
        assertTrue(AssistantCreationHandoff.current(repo, pack, currentOffer, lease) { true })
        repo.closeAssistantCommit(lease)
        assertFalse(AssistantCreationHandoff.current(repo, pack, currentOffer, lease) { true })
        assertTrue(AssistantCreationHandoff.current(repo, pack, currentOffer, repo.beginAssistantCommit(next.conversation)) { true })
        assertTrue(Snapshot(repo.current(), true).goals.isEmpty())
        assertTrue(Snapshot(repo.current(), true).activities.isEmpty())
        assertFalse(AssistantCreationHandoff.current(repo, pack, currentOffer.copy(phrase = phrase), repo.beginAssistantCommit(next.conversation)) { true })
    }

    @Test fun aLockOrConversationChangeDuringTheActualSourceAwaitCannotSeedAnyDraft() = database { repo ->
        val turn = send(repo)
        val source = offer(turn)
        val lease = repo.beginAssistantCommit(turn.conversation)
        val entered = CompletableDeferred<Unit>()
        var current = true
        val mutex = Repository::class.java.getDeclaredField("mutex").apply { isAccessible = true }.get(repo) as Mutex
        mutex.lock()
        try {
            coroutineScope {
                val result = async(start = CoroutineStart.UNDISPATCHED) {
                    AssistantCreationHandoff.current(repo, pack, source, lease) { entered.complete(Unit); current }
                }
                entered.await(); current = false; mutex.unlock()
                assertFalse(result.await())
            }
        } finally { if (mutex.isLocked) mutex.unlock() }
        val before = repo.current()
        assertFalse(AssistantCreationHandoff.current(repo, pack, source, repo.beginAssistantCommit(turn.conversation)) { false })
        assertEquals(before, repo.current())
        repo.deleteConversation(turn.conversation)
        assertFalse(AssistantCreationHandoff.current(repo, pack, source, lease) { true })
        assertTrue(Snapshot(repo.current(), true).goals.isEmpty())
    }
}

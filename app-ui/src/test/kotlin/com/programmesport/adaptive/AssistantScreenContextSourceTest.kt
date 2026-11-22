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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantScreenContextSourceTest {
    private val pack = ContentPack.load()
    private val now = System.currentTimeMillis()
    private val parent = GoalProgram("parent", "Cap choisi", created = now, modified = now)
    private val goal = Goal("chosen", "Distance choisie", "aerobic", "exercise_run_distance", 10000.0, "m", 1.0,
        now + 86400000L, GoalStatus.ACTIVE, now, now, programId = parent.id)
    private fun database(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = true)))
            repo.put("goal_program", parent.id, Codec.json.encodeToString(parent))
            repo.put("goal", goal.id, Codec.json.encodeToString(goal))
            block(repo)
        } finally { db.close() }
    }
    @Test fun exactProgramScopeIncludesChildMembershipAndSettingsButDoesNotPickAnUnrelatedGoal() = database { repo ->
        val selection = AssistantContextSelection("program", parent.id)
        val before = repo.current()
        assertTrue(AssistantScreenContextSource.unchanged(selection, before, before))
        repo.put("goal", "other", Codec.json.encodeToString(goal.copy(id = "other", programId = null)))
        assertTrue(AssistantScreenContextSource.unchanged(selection, before, repo.current()))
        repo.put("goal", goal.id, Codec.json.encodeToString(goal.copy(programId = null)))
        assertFalse(AssistantScreenContextSource.unchanged(selection, before, repo.current()))
        repo.put("goal", goal.id, Codec.json.encodeToString(goal))
        val current = repo.current()
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = true, assistantHealthAccess = true)))
        assertFalse(AssistantScreenContextSource.unchanged(selection, current, repo.current()))
        repo.deleteGoalProgram(parent.id)
        assertFalse(AssistantScreenContextSource.unchanged(selection, current, repo.current()))
    }
    @Test fun aDeletedChosenAmbitionRefusesBeforeBackendAndCannotOpenTheOnlyOtherComposite() = database { repo ->
        val phrase = "Mon programme : développé couché 140 kg ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
        repo.put("goal", "other-composite", Codec.json.encodeToString(goal.copy(id = "other-composite", metric = "free", name = phrase, target = null, unit = "", programId = null)))
        var called = false
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic-capture"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                called = true; error("No provider call admitted for a missing chosen source")
            }
        }
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, backend, phrase, "missing-chosen",
            selectedContext = AssistantContextSelection("goal", "deleted"))
        assertFalse(called); assertTrue(reply.turn.actions.isEmpty())
        assertFalse(reply.turn.answer.contains("other-composite")); assertEquals("deleted", reply.turn.selectedContext?.id)
        assertEquals(1, repo.conversation("missing-chosen").size)
    }
    @Test fun aSourceChangedDuringBackendAwaitCannotPublishTheOldContextOrAnActionOnAnotherObject() = database { repo ->
        val state = Snapshot(repo.current(), true)
        var called = false
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic-capture"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                called = true
                repo.put("goal", goal.id, Codec.json.encodeToString(goal.copy(target = 12000.0, modified = now + 1)))
                return ChatReply("Tu peux relire la distance déclarée et conserver les données inconnues comme telles.")
            }
        }
        val reply = interpretAssistant(repo, state, pack, backend, "Explique les repères de cette progression sans modifier ma cible.", "stale-selected",
            selectedContext = AssistantContextSelection("goal", goal.id))
        assertTrue(called)
        assertTrue(reply.turn.actions.isEmpty()); assertTrue(reply.turn.engineFacts.isEmpty())
        assertTrue(reply.turn.answer.contains("a changé")); assertEquals("moteur", reply.turn.model)
        assertEquals(goal.id, reply.turn.selectedContext?.id)
        assertEquals(12000.0, Snapshot(repo.current(), true).goals.single().target!!, 0.0)
    }
}

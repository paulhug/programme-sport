package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantCanonicalProvenanceRoomTest {
    private val pack = ContentPack.load()
    private fun database(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db)) } finally { db.close() }
    }
    private fun activity(id: String) = Activity(id, "run", System.currentTimeMillis() - 60000, "Europe/Paris", duration = 1234,
        distanceM = 4444.0, sources = listOf(Source(Origin.MANUAL, "Human sport entry", at = System.currentTimeMillis() - 60000)))

    @Test fun actualManualSaveFeedsPublicModelFactsWhileOriginalRawTransportStillFeedsSafety() = database { repo ->
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = true, assistantHealthAccess = false)))
        val original = activity("manual-run")
        repo.saveActivity(original, pack)
        val before = repo.current()
        val snapshot = Snapshot(before, true)
        val canonical = snapshot.activities.single()
        assertTrue(canonical.rawObservationIds.isNotEmpty())
        val world = assistantWorld(snapshot, pack, System.currentTimeMillis())
        assertNotNull(world.activityProvenance)
        assertEquals(listOf(canonical), world.input.activities)
        assertEquals(listOf(canonical), world.activities)
        // The denial flag is copied into nested settings (7e6e6ac9c); clinical input values stay identical.
        assertEquals(world.input, AssistantModelPrivacy.modelWorld(world).input)
        assertTrue(AssistantModelPrivacy.modelWorld(world).activities.single().rawObservationIds.isEmpty())
        var seen = ""
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                seen = conversation.preface + message
                return ChatReply("Cette réalisation reste un fait enregistré, sans adaptation automatique.")
            }
        }
        val reply = interpretAssistant(repo, snapshot, pack, backend, "Explique cette activité", "manual-thread",
            selectedContext = AssistantContextSelection("activity", canonical.id))
        assertTrue(seen.contains("4444"))
        assertTrue(reply.turn.engineFacts.any { "4444" in it })
        assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
        assertEquals(canonical, Snapshot(repo.current(), true).activities.single())
        assertFalse(reply.turn.confirmed)
    }

    @Test fun aUserFileLabelWithAnUnprovedMixedRawIdStaysPrivateAcrossTheActualAppContext() = database { repo ->
        val suspicious = activity("unknown-run").copy(
            sources = listOf(Source(Origin.IMPORTED, "Voluntary renamed file", at = System.currentTimeMillis(), dataDomain = SourceDataDomain.USER_FILE)),
            rawObservationIds = setOf("unproved-private-import"))
        // Public boundary under test: health access is on by default, so it is denied explicitly here.
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(assistantHealthAccess = false)))
        repo.put("activity", suspicious.id, Codec.json.encodeToString(suspicious))
        val before = repo.current()
        val world = assistantWorld(Snapshot(before, true), pack, System.currentTimeMillis())
        assertFalse(AssistantModelPrivacy.containsHealth(suspicious)) // Legacy label alone is insufficient evidence.
        assertTrue(AssistantModelPrivacy.modelWorld(world).activities.isEmpty())
        assertEquals(listOf(suspicious), world.input.activities)
        var calls = 0
        val raw = world.copy(objectReader = AssistantObjectReader { _, _ -> calls++; error("No private read") })
        val selected = AssistantSelectedContext.resolve(AssistantContextSelection("activity", suspicious.id), raw)
        assertEquals(0, calls)
        assertTrue(selected.facts.any { it.startsWith("Santé —") })
        assertEquals(before, repo.current())
    }
}

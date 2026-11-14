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

/** Actual send/history/consent transaction flow, synthetic model and journal. No provider/permission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantPrivateCalculationRoomTest {
    private val pack = ContentPack.load()
    private fun database(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db)) } finally { db.close() }
    }
    private class Capture : LocalChatBackend {
        override val modelId = "synthetic"
        val payloads = mutableListOf<String>()
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            payloads += conversation.preface + message + conversation.replay.joinToString() + conversation.library.values.joinToString()
            return ChatReply("Les faits disponibles ont été relus sans enregistrer de changement.")
        }
    }
    @Test fun revokingConsentKeepsPrivateTrainingInSafetyButNeitherItsCalculatedPlanNorOldFactsReachTheBackend() = database { repo ->
        val now = System.currentTimeMillis()
        fun settings(allowed: Boolean) = Settings(assistantHealthAccess = allowed, localAssistantEnabled = true, easyPace = 390)
        repo.put("settings", "preferences", Codec.json.encodeToString(settings(true)))
        val activity = Activity("private-run", "run", now - 86400000, "Europe/Paris", duration = 7200, distanceM = 24321.0, rpe = 9.0,
            sources = listOf(Source(Origin.IMPORTED, "SYNTHETIC_PRIVATE_HEALTH_SOURCE", at = now - 86400000, dataDomain = SourceDataDomain.HEALTH)))
        repo.put("activity", activity.id, Codec.json.encodeToString(activity))
        val backend = Capture()
        val allowed = interpretAssistant(repo, Snapshot(repo.current(), true), pack, backend, "Explique cette activité", "thread",
            selectedContext = AssistantContextSelection("activity", activity.id))
        assertEquals(1, backend.payloads.size)
        assertTrue(backend.payloads.single().contains("24321"))
        assertEquals(true, allowed.turn.healthContextUsed)
        repo.put("settings", "preferences", Codec.json.encodeToString(settings(false)))
        val before = repo.current().filterNot { it.kind == "assistant_turn" }
        val denied = Snapshot(repo.current(), true)
        val original = assistantWorld(denied, pack, now)
        assertEquals(listOf(activity), original.input.activities)
        val local = interpretAssistant(repo, denied, pack, backend, "Qu’est-ce que j’ai prévu ?", "thread")
        assertEquals(1, backend.payloads.size)
        assertTrue(local.turn.engineFacts.any { "Santé — proposition calculée" in it })
        assertFalse(local.turn.confirmed)
        interpretAssistant(repo, Snapshot(repo.current(), true), pack, backend,
            "Explique comment répartir l’effort sur une sortie facile.", "thread")
        assertEquals(2, backend.payloads.size)
        val afterRevoke = backend.payloads.last()
        assertFalse(afterRevoke.contains("24321")); assertFalse(afterRevoke.contains("SYNTHETIC_PRIVATE_HEALTH_SOURCE"))
        assertFalse(afterRevoke.contains(activity.id))
        assertFalse(afterRevoke.contains("Santé — proposition calculée"))
        assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
        assertEquals(activity, Snapshot(repo.current(), true).activities.single())
        AssistantModelPrivacy.world(original).input.let { kept -> assertEquals(original.input, kept.copy(settings = original.input.settings)); assertSame(original.input.activities, kept.activities) }  // only the denial flag is copied (7e6e6ac9c)
    }

    @Test fun existingPublicPlanningRemainsExplainableWithoutRevealingThePrivatePainNotice() = database { repo ->
        val now = System.currentTimeMillis()
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = true, assistantHealthAccess = false)))
        (1..3).forEach { index ->
            val pain = Pain("private-$index", "genou", "gauche", 2, now - index * 86400000L, "Synthetic declaration", setOf("zone"))
            repo.put("pain", pain.id, Codec.json.encodeToString(pain))
        }
        val activity = Activity("public-planned", "run", now + 3600000, "UTC", duration = 1200,
            sources = listOf(Source(Origin.MANUAL, "Public planning", at = now)), state = ActivityState.PLANNED)
        repo.put("activity", activity.id, Codec.json.encodeToString(activity))
        val before = repo.current()
        val backend = Capture()
        val reply = interpretAssistant(repo, Snapshot(before, true), pack, backend, "Qu’est-ce que j’ai prévu ?", "public-planning")
        assertEquals(1, backend.payloads.size)
        assertFalse(backend.payloads.single().contains("signalée 3 fois"))
        assertTrue(reply.turn.engineFacts.any { "Planning des 7 prochains jours" in it })
        assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
        assertEquals(3, Snapshot(repo.current(), true).pain.size)
        assertFalse(reply.turn.confirmed)
    }
}

package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real canonical journal and volatile admission; no geolocation or routing SDK/network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantOutdoorAuthorizationTest {
    private fun database(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db)) } finally { db.close() }
    }
    private val route = RunningRoute("selected-route", "SYNTHETIC_PRIVATE_PLACE", GeoPoint(45.123456, 6.123456),
        listOf(GeoPoint(45.123456, 6.123456), GeoPoint(45.124456, 6.124456)), 1200.0, null, null,
        ascentM = 40.0, mode = RunMode.ROAD, source = "/SYNTHETIC_PRIVATE_PATH/source.gpx", computedAt = 1000L)

    @Test fun unselectedRouteCannotBeDisclosedByAToolButExactContextAndExplicitInventoryAreSupported() = database { repo ->
        repo.put("route", route.id, Codec.json.encodeToString(route))
        val state = Snapshot(repo.current(), true)
        val lease = repo.beginAssistantCommit("thread")
        assertTrue(AssistantOutdoorModelScope.read(repo, state, "Explique la préparation Outdoor", null, lease).isEmpty())
        assertTrue(AssistantOutdoorModelScope.authorizedIds("Je vais à PLACE", null, state.routes).isEmpty())
        val selected = AssistantOutdoorModelScope.read(repo, state, "Explique le relief", AssistantContextSelection("route", route.id), lease).single()
        assertEquals(route.id, selected.id)
        assertEquals(route.distanceM, selected.distanceM, 0.0)
        assertEquals(route.points, selected.points) // Geometry remains truthful local data, never a fabricated coordinate.
        assertFalse(selected.source.contains("PRIVATE_PATH"))
        assertEquals(setOf(route.id), AssistantOutdoorModelScope.authorizedIds("Liste mes parcours", null, state.routes))
        assertEquals(setOf(route.id), AssistantOutdoorModelScope.authorizedIds("Explique le parcours « ${route.name} »", null, state.routes))
        assertTrue(AssistantOutdoorModelScope.authorizedIds("Explique la citation « ${route.name} »", null, state.routes).isEmpty())
        assertTrue(AssistantOutdoorModelScope.authorizedIds("Parlons du parcours selected-route-old", null, state.routes).isEmpty())
    }

    @Test fun changedRouteHeadPreventsActualModelInvocationWithTheOldContext() = database { repo ->
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = true)))
        repo.put("route", route.id, Codec.json.encodeToString(route))
        val stale = Snapshot(repo.current(), true)
        repo.put("route", route.id, Codec.json.encodeToString(route.copy(distanceM = 2400.0)))
        var calls = 0
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                calls++; return ChatReply("No old context must reach here")
            }
        }
        val result = interpretAssistant(repo, stale, ContentPack.load(), backend, "Explique le relief de ce parcours", "thread",
            selectedContext = AssistantContextSelection("route", route.id))
        assertEquals(0, calls)
        // The earlier generic context guard now refuses first: same refusal, current source to reopen.
        assertTrue(result.turn.answer, result.turn.answer.contains("Rouvre son contexte courant") || result.turn.answer.contains("Reviens à sa source actuelle"))
        assertFalse(result.turn.engineFacts.joinToString().contains(route.name))
    }

    @Test fun modelReceivesOnlySelectedRouteAggregatesAndNoProviderPathOrOtherRouteName() = database { repo ->
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = true)))
        repo.put("route", route.id, Codec.json.encodeToString(route))
        repo.put("route", "other-route", Codec.json.encodeToString(route.copy(id = "other-route", name = "OTHER_PRIVATE_PLACE")))
        var seen = ""
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                seen = conversation.preface + message + conversation.library.values.joinToString()
                return ChatReply("Les caractéristiques enregistrées décrivent le terrain, sans garantir les conditions sur place.")
            }
        }
        val result = interpretAssistant(repo, Snapshot(repo.current(), true), ContentPack.load(), backend,
            "Explique les caractéristiques de ce parcours", "thread", selectedContext = AssistantContextSelection("route", route.id))
        assertTrue(seen.contains(route.name))
        assertFalse(seen.contains("OTHER_PRIVATE_PLACE"))
        assertFalse(seen.contains("SYNTHETIC_PRIVATE_PATH"))
        assertFalse(seen.contains("45.123456")); assertFalse(seen.contains("6.123456"))
        assertFalse(result.turn.confirmed)
        assertEquals(2, Snapshot(repo.current(), true).routes.size)
    }

    @Test fun canonicalAdmissionRejectsRetiredSourceSettingsRevisionAndOwnerChangeAfterAwait() = database { repo ->
        val turn = AssistantTurn("source", "thread", 1000L, "Prépare un parcours", "Revue", "moteur",
            actions = listOf(AssistantAction(AssistantActions.REVIEW, "Rechercher", "binding")))
        repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn))
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings()))
        val rows = repo.current()
        val source = rows.single { it.kind == "assistant_turn" }
        val settings = rows.single { it.kind == "settings" }
        val lease = repo.beginAssistantCommit("thread")
        assertTrue(assistantOutdoorSourceCurrent(repo, source, settings, lease, { true }))
        var owner = true
        assertFalse(assistantOutdoorSourceCurrent(repo, source, settings, lease, { owner }) {
            repo.current().also { owner = false }
        })
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(assistantHealthAccess = true)))
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings()))
        assertFalse(assistantOutdoorSourceCurrent(repo, source, settings, lease, { true }))
        val currentSettings = repo.current().single { it.kind == "settings" }
        assertTrue(assistantOutdoorSourceCurrent(repo, source, currentSettings, lease, { true }))
        repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn.copy(actions = emptyList())))
        assertFalse(assistantOutdoorSourceCurrent(repo, source, currentSettings, lease, { true }))
        val latestSource = repo.current().single { it.kind == "assistant_turn" }
        assertFalse(assistantOutdoorSourceCurrent(repo, latestSource, currentSettings, lease, { true }) {
            repo.current().also { repo.deleteConversation("thread") }
        })
    }

    @Test fun pendingGestureCannotRunAfterCloseOrSwitchAndCannotCancelTheNextGesture() = runBlocking {
        val gate = AssistantOutdoorActionGate()
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        var current = true; var calls = 0
        val old = async { gate.run({ current }, { entered.complete(Unit); release.await(); true }) { calls++ } }
        entered.await()
        assertEquals(AssistantOutdoorActionGate.Result.BUSY, gate.run({ true }, { true }) { calls++ })
        current = false; release.complete(Unit)
        assertEquals(AssistantOutdoorActionGate.Result.STALE, old.await())
        assertEquals(0, calls)
        assertEquals(AssistantOutdoorActionGate.Result.APPLIED, gate.run({ true }, { true }) { calls++ })
        assertEquals(1, calls)
    }
}

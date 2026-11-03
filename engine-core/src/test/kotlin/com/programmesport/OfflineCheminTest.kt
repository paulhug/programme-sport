package com.programmesport

import java.time.ZoneId
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

/** D-36 hors ligne : le modèle du téléphone, sans outils, reçoit le résumé fermé de composer_chemin. */
class OfflineCheminTest {
    private fun <T> now(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return checkNotNull(result).getOrThrow()
    }
    private val pack = ContentPack.load()
    private val world = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()), emptyList(),
        now = 1_790_000_000_000, zone = ZoneId.of("Europe/Paris"))
    private class Capture(override val supportsTools: Boolean) : LocalChatBackend {
        override val modelId = "synthetic"
        val messages = mutableListOf<String>(); var offline: String? = null
        var offlineProvider: (suspend () -> String)? = null
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            messages += message; offline = conversation.offlineMessage; offlineProvider = conversation.offlineMessageProvider
            return ChatReply("Je peux t'accompagner, mais il me manque des mesures.")
        }
    }
    private class FakeChemin : ExternalTool {
        var calls = 0
        override val spec = ToolSpec("composer_chemin", "test", buildJsonObject {})
        override suspend fun run(arguments: JsonObject): ToolOutput { calls++; return ToolOutput("Phrase cadre : Je peux t'accompagner, mais il me manque des mesures.\nVerdict du chemin commun : accompagné, mesures manquantes.") }
    }

    @Test fun thePhoneModelGetsTheClosedSummary() {
        val phone = Capture(false); val tool = FakeChemin()
        now { AssistantTurnRunner.run("Compose mon chemin pour mes ambitions", world, emptyList(), "t", "", phone, true, externalTools = listOf(tool)) }
        assertEquals(1, tool.calls)
        assertTrue(phone.messages.single(), phone.messages.single().contains("Résultat de composer_chemin"))
        assertTrue(phone.messages.single().contains("Verdict du chemin commun"))
    }

    @Test fun theCloudFallbackCarriesItToo() {
        val cloud = Capture(true)
        val tool = FakeChemin()
        now { AssistantTurnRunner.run("Où en est mon chemin ?", world, emptyList(), "t", "", cloud, true, externalTools = listOf(tool)) }
        assertFalse(cloud.messages.single().contains("Résultat de composer_chemin"))
        assertEquals("No tool request or real fallback: no journal read", 0, tool.calls)
        assertFalse(cloud.offline!!.contains("Résultat de composer_chemin"))
        assertTrue(now { cloud.offlineProvider!!.invoke() }.contains("Résultat de composer_chemin"))
        assertEquals(1, tool.calls)
    }

    @Test fun aHikingPathOrAnOrdinaryQuestionDoesNotCallIt() {
        listOf("Trouve-moi un sentier près de Cassis", "Quel temps demain ?", "Le chemin de randonnée est-il ouvert ?", "Trouve un chemin pour aller à la plage", "Le chemin le plus court vers le refuge ?").forEach { q ->
            val phone = Capture(false); val tool = FakeChemin()
            now { AssistantTurnRunner.run(q, world, emptyList(), "t", "", phone, true, externalTools = listOf(tool)) }
            assertEquals(q, 0, tool.calls)
        }
        assertTrue(CheminQuestion.matches("Quel est mon chemin ?"))
        assertTrue(CheminQuestion.matches("Fais-moi un plan pour mes objectifs"))
    }

    @Test fun withoutAnyModelTheAppShowsTheFrameItself() {
        val tool = FakeChemin()
        val turn = now { AssistantTurnRunner.run("Où en est mon chemin ?", world, emptyList(), "t", "", null, false, externalTools = listOf(tool)) }
        assertEquals(1, tool.calls)
        assertTrue(turn.answer, turn.answer.startsWith("Je peux t'accompagner, mais il me manque des mesures."))
        assertFalse(turn.answer.contains("Phrase cadre")); assertFalse(turn.answer.contains("Règles"))
        assertEquals(AssistantEngine.DETERMINISTIC, turn.report.engine)
    }

    @Test fun whyChangedUsesTheRevisionTool() {
        val compose = FakeChemin()
        val why = object : ExternalTool {
            var calls = 0
            override val spec = ToolSpec("pourquoi_chemin_change", "test", buildJsonObject {})
            override suspend fun run(arguments: JsonObject): ToolOutput { calls++; return ToolOutput("« Courir » : Ton chemin n'a pas besoin de changer.") }
        }
        val phone = Capture(false)
        now { AssistantTurnRunner.run("Pourquoi mon chemin a changé ?", world, emptyList(), "t", "", phone, true, externalTools = listOf(compose, why)) }
        assertEquals(1, why.calls); assertEquals(0, compose.calls)
        assertTrue(phone.messages.single().contains("Résultat de pourquoi_chemin_change"))
    }
}


package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LocalWithCloudRelayTest {
    private fun backend(id: String, text: String? = null, fail: Boolean = false) = object : LocalChatBackend {
        var calls = 0
        override val modelId = id
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            calls++
            if (fail) throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, "moteur arrêté")
            text!!.chunked(30).forEach(onChunk); return ChatReply(text)
        }
    }
    private val conv = ChatConversation("k", "", emptyList(), 0)

    @Test fun aWrongRefusalIsNeverShownAndOnlineAnswersInTheSameTurn() = runBlocking {
        val shown = StringBuilder(); val online = backend("mistral", "Voici une boucle de 10 km au départ du parc.")
        val relay = LocalWithCloudRelay(backend("gemma", "Je n'ai pas accès à ta position ni à Internet, désolé."), { online })
        val r = relay.chat(conv, "10 km depuis chez moi") { shown.append(it) }
        assertFalse(shown.toString(), shown.contains("pas accès"))
        assertTrue(r.text.startsWith("Voici une boucle") && r.text.endsWith("(Réponse complétée par l'IA en ligne.)"))
        assertEquals(1, online.calls); assertEquals("mistral", relay.modelId)
    }

    @Test fun aGoodLocalAnswerStaysLocalAndStreams() = runBlocking {
        val shown = StringBuilder(); val online = backend("mistral", "x")
        val good = "Pour récupérer, garde une séance facile demain et dors bien. ".repeat(6)
        val r = LocalWithCloudRelay(backend("gemma", good), { online }).chat(conv, "récup ?") { shown.append(it) }
        assertEquals(good, r.text); assertEquals(good, shown.toString()); assertEquals(0, online.calls)
    }

    @Test fun anEngineFailureRelaysAndWithoutOnlineTheFailureStays(): Unit = runBlocking {
        val online = backend("mistral", "Réponse en ligne.")
        assertTrue(LocalWithCloudRelay(backend("gemma", fail = true), { online }).chat(conv, "q") {}.text.startsWith("Réponse en ligne."))
        assertThrows(LocalInferenceUnavailable::class.java) { runBlocking { LocalWithCloudRelay(backend("gemma", fail = true), { null }).chat(conv, "q") {} } }
    }

    @Test fun moreRefusalWordingsRelay() {
        for (t in listOf("Je ne suis pas en mesure de calculer ce parcours.", "Je ne peux pas te proposer de boucle sans ta position.",
            "Il m'est impossible de consulter la carte."))
            assertTrue(t, LocalWithCloudRelay.refusal(t))
        assertFalse(LocalWithCloudRelay.refusal("Garde une séance facile demain et dors bien."))
        assertFalse(LocalWithCloudRelay.refusal("Voici une boucle de 10 km depuis ta position."))
    }
}

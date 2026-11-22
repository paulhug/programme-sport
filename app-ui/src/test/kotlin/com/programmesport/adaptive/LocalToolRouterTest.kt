package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class LocalToolRouterTest {
    private fun model(out: String) = object : LocalChatBackend {
        override val modelId = "gemma-synthetic"
        var prompt = ""
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            prompt = conversation.preface + message; return ChatReply(out) }
    }

    @Test fun aValidChoiceBecomesACheckedToolCall() = runBlocking {
        val m = model("""Voici : {"outil": "trouver_lieux", "arguments": {"categorie": "piste", "autour_de": "ma position", "rayon_km": 5, "inconnu": "x"}}""")
        val call = LocalToolRouter.choose(m, "un coin pour du fractionné pas loin")!!
        assertEquals("trouver_lieux", call.tool); assertEquals("piste", call.arguments["categorie"]!!.jsonPrimitive.content)
        assertNull("argument inconnu retiré", call.arguments["inconnu"])
        assertTrue("catalogue court, sous la fenêtre locale", m.prompt.length < 2_500)
    }

    @Test fun invalidOrUnknownChoicesFallBack() {
        assertNull(LocalToolRouter.parse("Je n'ai pas accès à ta position."))
        assertNull(LocalToolRouter.parse("""{"outil": "supprimer_journal", "arguments": {}}"""))
        assertNull(LocalToolRouter.parse("""{"outil": "meteo", "arguments": {}}"""))
        assertNull(LocalToolRouter.parse("""{"outil": "aucun"}"""))
        assertNull("nombre hors bornes retiré", LocalToolRouter.parse("{\"outil\":\"calculer_itineraire\",\"arguments\":{\"depart\":\"Lille\",\"distance_km\":1e9}}")!!.arguments["distance_km"])
        assertEquals("Chamonix", LocalToolRouter.parse("""{"outil":"meteo","arguments":{"lieu":"Chamonix","jours":2}}""")!!.arguments["lieu"]!!.jsonPrimitive.content)
    }

    @Test fun onlyToolLikeRequestsAskTheModelToChoose() {
        assertTrue(LocalToolRouter.toolish("Quelle météo demain ?")); assertTrue(LocalToolRouter.toolish("un endroit pour courir"))
        assertFalse(LocalToolRouter.toolish("Comment va ma récupération ?"))
    }
}

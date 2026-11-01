package com.programmesport

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class MistralProtocolTest {
    private val conversation = ChatConversation("k", "Tu es l'assistant.", listOf("Bonjour" to "Salut !"), 1, correction = "Note : la personne a lu une réponse raccourcie.")

    @Test fun theRequestCarriesThePrefaceTheReplayAndTheMessageInOrder() {
        val body = Json.parseToJsonElement(MistralProtocol.requestBody("mistral-large-4", conversation, "Et demain ?", 600)).jsonObject
        val roles = body["messages"]!!.jsonArray.map { it.jsonObject["role"]!!.jsonPrimitive.content }
        assertEquals(listOf("system", "user", "assistant", "user"), roles)
        val last = body["messages"]!!.jsonArray.last().jsonObject["content"]!!.jsonPrimitive.content
        assertTrue(last.startsWith("Note : la personne") && last.endsWith("Et demain ?"))
        assertEquals("low", body["reasoning_effort"]!!.jsonPrimitive.content)
        assertEquals(1600, body["max_tokens"]!!.jsonPrimitive.int)
        assertTrue(body["stream"]!!.jsonPrimitive.boolean)
    }

    @Test fun onlyVisibleTextIsStreamedNeverTheReasoning() {
        val thinking = """data: {"choices":[{"delta":{"content":[{"type":"thinking","thinking":[{"type":"text","text":"je réfléchis"}]}]}}]}"""
        val visible = """data: {"choices":[{"delta":{"content":[{"type":"text","text":"Salut "}]}}]}"""
        val plain = """data: {"choices":[{"delta":{"content":"toi."},"finish_reason":"stop"}],"usage":{"prompt_tokens":480,"completion_tokens":510}}"""
        assertEquals("", MistralProtocol.parseLine(thinking)!!.text)
        assertEquals("Salut ", MistralProtocol.parseLine(visible)!!.text)
        val end = MistralProtocol.parseLine(plain)!!
        assertEquals("toi.", end.text); assertEquals(480, end.inputTokens); assertEquals(510, end.outputTokens); assertEquals("stop", end.finishReason)
        assertTrue(MistralProtocol.parseLine("data: [DONE]")!!.done)
        assertNull(MistralProtocol.parseLine(": keep-alive"))
    }

    @Test fun costIsCountedFromThePublishedPriceAndTheReservationCoversIt() {
        // 480 jetons lus à 0,70 $/M + 510 écrits à 2,10 $/M ≈ 1 407 micro-euros (0,0014 €).
        assertEquals(1407L, MistralProtocol.costMicros("mistral-large-4", 480, 510))
        val reserved = MistralProtocol.maximumCostMicros("mistral-large-4", 3000, 600)
        assertTrue(reserved >= MistralProtocol.costMicros("mistral-large-4", 1000, 1600))
        // Trente échanges par jour pendant un mois restent très loin d'un plafond de 10 €.
        assertTrue(900 * MistralProtocol.costMicros("mistral-large-4", 3000, 900) < 10_000_000)
    }
}

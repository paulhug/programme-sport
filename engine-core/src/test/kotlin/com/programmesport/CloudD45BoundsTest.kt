package com.programmesport

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class CloudD45BoundsTest {
    @Test fun finalUtf8BodyIncludesEveryMessageEnvelopeAndTheActualReasoningCap() {
        for (text in listOf("français", "中文😀", "{\"code\":\"\\n\\\"\"}")) {
            val conversation = ChatConversation("SYNTHETIC", text, listOf(text to text), 0)
            val mistral = MistralProtocol.requestBody(MistralProtocol.DEFAULT_MODEL, conversation, text, 700)
            val claude = AnthropicProtocol.requestBody(AnthropicProtocol.SONNET, conversation, text, 700)
            // Both requests have four messages: system, replay user/assistant and latest user.
            assertEquals(MistralProtocol.costMicros(MistralProtocol.DEFAULT_MODEL, mistral.toByteArray(Charsets.UTF_8).size + 4 * 64, 1700),
                MistralProtocol.maximumCostMicros(MistralProtocol.DEFAULT_MODEL, mistral))
            assertEquals(AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, 0, 1700, cacheWrite = claude.toByteArray(Charsets.UTF_8).size + 4 * 64),
                AnthropicProtocol.maximumCostMicros(AnthropicProtocol.SONNET, claude))
        }
    }
    @Test fun webAddsTwoFeesAndEightyThousandInputTokensToItsActualDialogueRequest() {
        val body = AnthropicProtocol.requestBody(AnthropicProtocol.SONNET,
            ChatConversation("SYNTHETIC", "", emptyList(), 0, webSearch = true), "Question", 700)
        val dialogue = AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, 0, 1700,
            cacheWrite = body.toByteArray(Charsets.UTF_8).size + 2 * 64)
        assertEquals(dialogue + 20_000L + AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, 80_000, 0),
            AnthropicProtocol.maximumCostMicros(AnthropicProtocol.SONNET, body))
        assertEquals(2, Json.parseToJsonElement(body).jsonObject["tools"]!!.jsonArray.single().jsonObject["max_uses"]!!.jsonPrimitive.int)
    }
    @Test fun completeSerializedToolsAndKnownResultsIncreaseEachRequestsOwnReservation() {
        val conversation = ChatConversation("SYNTHETIC", "", emptyList(), 0)
        val tool = ToolSpec("synthetic", "中文😀 " + "schema".repeat(300), JsonObject(emptyMap()))
        val result = JsonArray(listOf(buildJsonObject { put("role", "user"); put("content", "SYNTHETIC result中文😀".repeat(1000)) }))
        for (anthropic in listOf(false, true)) {
            fun body(extra: JsonArray) = if (anthropic) AnthropicProtocol.requestBody(AnthropicProtocol.SONNET, conversation, "Question", 700, tools = listOf(tool), extraMessages = extra)
                else MistralProtocol.requestBody(MistralProtocol.DEFAULT_MODEL, conversation, "Question", 700, tools = listOf(tool), extraMessages = extra)
            val first = body(JsonArray(emptyList())); val next = body(result)
            assertTrue(next.contains("SYNTHETIC result")); assertTrue(first.contains("schema"))
            val input = next.toByteArray(Charsets.UTF_8).size + 3 * 64
            val expected = if (anthropic) AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, 0, 1700, cacheWrite = input)
                else MistralProtocol.costMicros(MistralProtocol.DEFAULT_MODEL, input, 1700)
            fun reserve(text: String) = if (anthropic) AnthropicProtocol.maximumCostMicros(AnthropicProtocol.SONNET, text)
                else MistralProtocol.maximumCostMicros(MistralProtocol.DEFAULT_MODEL, text)
            assertEquals(expected, reserve(next)); assertTrue(reserve(next) > reserve(first))
        }
    }
}

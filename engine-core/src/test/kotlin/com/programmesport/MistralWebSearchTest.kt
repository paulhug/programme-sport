package com.programmesport

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class MistralWebSearchTest {
    // Réponse réelle du 19/11 (raccourcie), API Conversations avec web_search.
    private val raw = """{"object":"conversation.response","conversation_id":"c","outputs":[{"type":"tool.execution","name":"web_search"},
        {"type":"message.output","content":[{"type":"text","text":"1. Urban Trail de Lille"},{"type":"tool_reference","tool":"web_search","title":"Urban Trail de Lille","url":"https://urbantraildelille.fr/"},
        {"type":"tool_reference","tool":"web_search","title":"Page","url":"http://non-sur.test/"},{"type":"text","text":" et le 10 km."},
        {"type":"tool_reference","tool":"web_search","title":"10 km de Lille","url":"https://semimarathondelille.com/index.php/courses/10km"}]}],
        "usage":{"prompt_tokens":796,"completion_tokens":247,"total_tokens":5883,"connector_tokens":4840,"connectors":{"web_search":1}}}"""

    @Test fun onlyHttpsLinksFromTheResultsAreKeptAndTheBillIsComplete() {
        val r = MistralWebSearch.parse(raw)
        assertEquals(listOf("https://urbantraildelille.fr/", "https://semimarathondelille.com/index.php/courses/10km"), r.sources.map { it.second })
        assertEquals("1. Urban Trail de Lille et le 10 km.", r.text)
        assertEquals(796 + 4840, r.inputTokens); assertEquals(247, r.outputTokens); assertEquals(1, r.searches)
        assertTrue(MistralWebSearch.costMicros(r) <= MistralWebSearch.maximumCostMicros())
    }

    @Test fun aReplyWithoutUsageIsRefusedAndTheRequestAsksForNoStorage() {
        assertThrows(IllegalArgumentException::class.java) { MistralWebSearch.parse("""{"outputs":[]}""") }
        val body = Json.parseToJsonElement(MistralWebSearch.requestBody("10 km à Lille")).jsonObject
        assertEquals(false, body.getValue("store").jsonPrimitive.boolean)
        assertEquals("web_search", body.getValue("tools").jsonArray.single().jsonObject.getValue("type").jsonPrimitive.content)
    }
}

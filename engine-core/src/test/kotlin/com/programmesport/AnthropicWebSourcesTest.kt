package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AnthropicWebSourcesTest {
    @Test fun publishedPagesKeepTheirRealTitleAndLinkOnly() {
        val acc = AnthropicProtocol.Accumulator()
        acc.feed("""data: {"type":"content_block_start","index":1,"content_block":{"type":"web_search_tool_result","tool_use_id":"s1","content":[""" +
            """{"type":"web_search_result","title":"Boucles de course — Parc de la Citadelle","url":"https://parcdelacitadelle.lille.fr/courir"},""" +
            """{"type":"web_search_result","title":"Page non sûre","url":"http://exemple.test/x"}]}}""")
        assertEquals(listOf("Boucles de course — Parc de la Citadelle" to "https://parcdelacitadelle.lille.fr/courir"), acc.webSources)
    }

    @Test fun routeAndPlaceRequestsConsultPublishedRoutes() {
        assertTrue(AssistantPlannerPrompt.wantsPublishedRoutes("Un parcours de 10 km à Lille"))
        assertTrue(AssistantPlannerPrompt.wantsPublishedRoutes("Où courir à Berlin ?"))
        assertFalse(AssistantPlannerPrompt.wantsPublishedRoutes("Comment va ma récupération ?"))
    }
}

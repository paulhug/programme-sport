package com.programmesport.adaptive

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationSearchToolTest {
    private fun args(q: String) = buildJsonObject { put("requete", JsonPrimitive(q)) }

    @Test fun foundExchangesAreDatedAndMarkedAsPast() = runBlocking {
        val tool = ConversationSearchTool { listOf(Triple(1_790_000_000_000L, "Prépare un trek à Ceillac", "Voici 3 étapes…")) }
        val out = tool.run(args("Ceillac")).text
        assertTrue(out.contains("Ceillac") && out.contains("Voici 3 étapes"))
        assertTrue(out.contains("ne décrivent pas forcément la situation actuelle"))
    }

    @Test fun nothingFoundForbidsPretendingToRemember() = runBlocking {
        val out = ConversationSearchTool { emptyList() }.run(args("genou")).text
        assertTrue(out.contains("Ne prétends pas t'en souvenir"))
    }
}

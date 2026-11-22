package com.programmesport.adaptive

import com.programmesport.*
import java.io.*
import java.net.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class CloudD45SpendingTest {
    private class Store : CloudBudgetStore {
        var state = CloudBudgetState()
        override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false
            state = next; return true
        }
    }
    private val conversation = ChatConversation("SYNTHETIC", "SYNTHETIC", emptyList(), 0, webSearch = true)
    private val response = """data: {"type":"message_start","message":{"usage":{"input_tokens":10}}}
        |data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"SYNTHETIC answer"}}
        |data: {"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":10}}
        |data: {"type":"message_stop"}
    """.trimMargin()
    private class Wire(url: URL, val response: String) : HttpURLConnection(url) {
        val sent = ByteArrayOutputStream()
        override fun getOutputStream() = sent
        override fun getResponseCode() = 200
        override fun getInputStream() = ByteArrayInputStream(response.toByteArray())
        override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
    }
    private fun refusesWeb(allow: Boolean, ceiling: Long) = runBlocking {
        val store = Store(); val ledger = CloudBudgetLedger(store).apply { setCeiling(ceiling) }
        val wires = mutableListOf<Wire>()
        val backend = AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET,
            connect = { Wire(it, response).also(wires::add) }, webSearchAllowed = { allow })
        val visible = StringBuilder()
        val reply = backend.chat(conversation, "Question") { visible.append(it) }
        assertEquals(1, wires.size)
        assertNull(Json.parseToJsonElement(wires.single().sent.toString()).jsonObject["tools"])
        val notice = "Je ne lance pas de recherche web : elle pourrait dépasser ton plafond du mois."
        assertTrue(reply.text.startsWith(notice)); assertEquals(reply.text, visible.toString())
        assertTrue(reply.text.endsWith("SYNTHETIC answer"))
        assertEquals(AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, 10, 10), ledger.snapshot().spentMicros)
        assertTrue(ledger.snapshot().reservations.isEmpty())
    }
    @Test fun webThatDoesNotFitIsExplicitlyRefusedBeforeSendingTheDialogue() = refusesWeb(true, 50_000)
    @Test fun monthlyWebGuardLeavesDialogueAvailableAndExplainsRefusal() = refusesWeb(false, 1_000_000)
    @Test fun webOverrunIsRecordedBeforeItsGuardAndStopsTheTurnWithoutReplay() = runBlocking {
        val store = Store(); val ledger = CloudBudgetLedger(store).apply { setCeiling(10_000_000) }
        var calls = 0; var marked = 0L
        val usage = 1_000_000
        val backend = AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET,
            connect = { url ->
                calls++
                val reserved = ledger.snapshot().reservations.values.single().maximumMicros
                val expectedBody = AnthropicProtocol.requestBody(AnthropicProtocol.SONNET, conversation, "Question", 700)
                assertEquals(AnthropicProtocol.maximumCostMicros(AnthropicProtocol.SONNET, expectedBody), reserved)
                Wire(url, response.replace("\"input_tokens\":10", "\"input_tokens\":$usage"))
            }, beginWebSearch = { reserve -> marked = reserve; "SYNTHETIC-marker" }, finishWebSearch = { token, exceeded ->
                assertEquals("SYNTHETIC-marker", token); assertTrue(exceeded)
                assertEquals(AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, usage, 10), ledger.snapshot().spentMicros)
                assertTrue(ledger.snapshot().reservations.isEmpty())
            })
        val failure = runCatching { backend.chat(conversation, "Question") {} }.exceptionOrNull()
        assertTrue(failure is LocalInferenceUnavailable && failure.cause is CloudReplayBlocked)
        assertTrue(marked > 0); assertEquals(1, calls)
    }
    @Test fun arbiterBoundsAllInputAndUsesFiftyTokensWithActualReceiptCost() = runBlocking {
        for (anthropic in listOf(false, true)) {
            val store = Store(); val ledger = CloudBudgetLedger(store).apply { setCeiling(1_000_000) }
            lateinit var wire: Wire
            val answer = "{\"kind\":\"QUESTION\",\"web\":false}"
            val payload = if (anthropic) """{"content":[{"type":"text","text":${JsonPrimitive(answer)}}],"usage":{"input_tokens":10,"output_tokens":10}}"""
                else """{"choices":[{"message":{"content":${JsonPrimitive(answer)}}}],"usage":{"prompt_tokens":10,"completion_tokens":10}}"""
            val arbiter = CloudArbiter({ if (anthropic) null else "SYNTHETIC" }, ledger, { "SYNTHETIC" }, ledger,
                connect = { Wire(it, payload).also { wire = it } })
            assertEquals(IntentVerdict(IntentVerdict.Kind.QUESTION, false), arbiter.verdict("x".repeat(10_000), "y".repeat(10_000)))
            val body = Json.parseToJsonElement(wire.sent.toString()).jsonObject
            assertEquals(50, body["max_tokens"]!!.jsonPrimitive.int)
            val input = body["messages"]!!.jsonArray.sumOf { it.jsonObject["content"]!!.jsonPrimitive.content.length } +
                (body["system"]?.jsonPrimitive?.content?.length ?: 0)
            assertTrue(input <= 2_000)
            val actual = if (anthropic) AnthropicProtocol.costMicros(AnthropicProtocol.HAIKU, 10, 10)
                else MistralProtocol.costMicros("mistral-small-latest", 10, 10)
            assertEquals(actual, ledger.snapshot().spentMicros)
        }
    }
    @Test fun failedDurableArmingReleasesOnlyTheUnsentReserveAndContinuesWithoutWeb() = runBlocking {
        val store = Store(); val ledger = CloudBudgetLedger(store).apply { setCeiling(1_000_000) }
        val wires = mutableListOf<Wire>()
        val backend = AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET,
            connect = { Wire(it, response).also(wires::add) }, beginWebSearch = { throw IOException("SYNTHETIC disk failure") })
        val reply = backend.chat(conversation, "Question") {}
        assertEquals(1, wires.size)
        assertNull(Json.parseToJsonElement(wires.single().sent.toString()).jsonObject["tools"])
        assertTrue(reply.text.startsWith("Je ne lance pas de recherche web"))
        assertTrue(ledger.snapshot().reservations.isEmpty())
        assertEquals(AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, 10, 10), ledger.snapshot().spentMicros)
    }
    @Test fun anUnfundedDialogueDoesNotEmitTheWebNoticeBeforeTheLegitimateFallback() = runBlocking {
        val store = Store(); val ledger = CloudBudgetLedger(store).apply { setCeiling(100) }
        var requests = 0; var replays = 0
        val primary = AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET,
            connect = { requests++; Wire(it, response) })
        val local = object : LocalChatBackend {
            override val modelId = "SYNTHETIC-local"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                replays++; return ChatReply("SYNTHETIC fallback")
            }
        }
        val route = DualCloudBackend(null, { CloudRouting.Budget(false, 1.0) }, { primary }, { CloudRouting.Budget(true, 0.0) }, local)
        val chunks = StringBuilder()
        val reply = route.chat(conversation.copy(demanding = true), "Question") { chunks.append(it) }
        assertEquals("SYNTHETIC fallback", reply.text)
        assertEquals("", chunks.toString()); assertEquals(0, requests); assertEquals(1, replays)
        assertTrue(reply.stats.backend.contains("Je ne lance pas de recherche web"))
    }
    @Test fun anAmbiguousPaidWebResponseRetainsItsPreSendMarker() = runBlocking {
        val ledger = CloudBudgetLedger(Store()).apply { setCeiling(1_000_000) }
        var armed = false; var finishes = 0
        val backend = AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET,
            beginWebSearch = { armed = true; "SYNTHETIC-marker" }, finishWebSearch = { _, _ -> finishes++ },
            connect = { url ->
                assertTrue(armed)
                object : HttpURLConnection(url) {
                    override fun getOutputStream() = ByteArrayOutputStream()
                    override fun getResponseCode(): Int = throw IOException("SYNTHETIC response lost")
                    override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
                }
            })
        val failure = runCatching { backend.chat(conversation, "Question") {} }.exceptionOrNull()
        assertTrue(failure is LocalInferenceUnavailable && failure.cause is CloudReplayBlocked)
        assertEquals(0, finishes); assertEquals(1, ledger.snapshot().reservations.size)
    }

    @Test fun aCompletedWebStreamWithoutFinalUsageCannotRetireItsRiskMarker() = runBlocking {
        val ledger = CloudBudgetLedger(Store()).apply { setCeiling(1_000_000) }
        var finishes = 0
        val incomplete = """data: {"type":"message_start","message":{"usage":{"input_tokens":10,"output_tokens":1}}}
            |data: {"type":"message_stop"}
        """.trimMargin()
        val backend = AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET,
            connect = { Wire(it, incomplete) }, beginWebSearch = { "SYNTHETIC-marker" }, finishWebSearch = { _, _ -> finishes++ })
        val failure = runCatching { backend.chat(conversation, "Question") {} }.exceptionOrNull()
        assertTrue(failure is LocalInferenceUnavailable && failure.cause is CloudReplayBlocked)
        assertEquals(0, finishes); assertEquals(1, ledger.snapshot().reservations.size)
        assertEquals(0L, ledger.snapshot().spentMicros)
    }

    @Test fun webSettlementUsesUpdatedInputAndCacheCountsFromTheFinalReceipt() = runBlocking {
        val ledger = CloudBudgetLedger(Store()).apply { setCeiling(1_000_000) }
        var retired = false
        val receipt = response.replace("\"output_tokens\":10", "\"input_tokens\":20,\"cache_read_input_tokens\":30,\"cache_creation_input_tokens\":40,\"output_tokens\":10,\"server_tool_use\":{\"web_search_requests\":1}")
        val backend = AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET,
            connect = { Wire(it, receipt) }, beginWebSearch = { "SYNTHETIC-marker" }, finishWebSearch = { _, exceeded ->
                assertFalse(exceeded); retired = true
            })
        backend.chat(conversation, "Question") {}
        assertTrue(retired)
        assertEquals(AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, 20, 10, 30, 40) + AnthropicProtocol.SEARCH_MICROS,
            ledger.snapshot().spentMicros)
        assertTrue(ledger.snapshot().reservations.isEmpty())
    }

}

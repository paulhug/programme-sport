package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** D-25 / D-26 : le client Mistral et l'aiguillage, contre un faux serveur. Aucun réseau. */
class CloudAssistantTest {
    private class MemoryBudget : CloudBudgetStore {
        var state = CloudBudgetState(); override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false
            state = next.copy(revision = java.util.UUID.randomUUID().toString()); return true
        }
    }
    private open class FakeConnection(private val status: Int, private val body: String) : HttpURLConnection(URL(MistralProtocol.ENDPOINT)) {
        val sent = ByteArrayOutputStream(); val headers = mutableMapOf<String, String>()
        override fun setRequestProperty(key: String, value: String) { headers[key] = value }
        override fun getOutputStream() = sent
        override fun getResponseCode() = status
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray())
        override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
    }
    private class FakeLocal(override val modelId: String = "gemma4-e4b") : LocalChatBackend {
        var calls = 0
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply { calls++; onChunk("local"); return ChatReply("local") }
    }
    private val sse = listOf(
        """data: {"choices":[{"delta":{"content":[{"type":"thinking","thinking":[{"type":"text","text":"..."}]}]}}]}""",
        """data: {"choices":[{"delta":{"content":"Dublin est "}}]}""",
        """data: {"choices":[{"delta":{"content":"la capitale de l'Irlande."},"finish_reason":"stop"}],"usage":{"prompt_tokens":500,"completion_tokens":300}}""",
        "data: [DONE]").joinToString("\n\n")
    private val conversation = ChatConversation("k", "Tu es l'assistant.", emptyList(), 0)

    private fun ledger(ceiling: Long = 10_000_000) = CloudBudgetLedger(MemoryBudget()).apply { setCeiling(ceiling) }

    @Test fun theAnswerStreamsAndTheExactCostIsSettled() = runBlocking {
        val budget = ledger(); var connection: FakeConnection? = null
        val cloud = MistralChatBackend({ "test-key-0123456789" }, budget, connect = { FakeConnection(200, sse).also { c -> connection = c } })
        val chunks = mutableListOf<String>()
        val reply = cloud.chat(conversation, "Capitale de l'Irlande ?") { chunks += it }
        assertEquals("Dublin est la capitale de l'Irlande.", reply.text)
        assertEquals(listOf("Dublin est ", "la capitale de l'Irlande."), chunks)
        assertEquals("mistral-large-4", reply.modelId)
        assertEquals(MistralProtocol.costMicros("mistral-large-4", 500, 300), budget.snapshot().spentMicros)
        assertTrue(budget.snapshot().reservations.isEmpty())
        assertEquals("Bearer test-key-0123456789", connection!!.headers["Authorization"])
        assertFalse("la clé ne part jamais dans le corps", connection!!.sent.toString().contains("test-key"))
    }

    @Test fun aRefusedKeyCostsNothingAndTheLocalModelTakesTheTurn() = runBlocking {
        val budget = ledger(); val local = FakeLocal()
        val routed = RoutedChatBackend(MistralChatBackend({ "bad-key-0123456789" }, budget, connect = { FakeConnection(401, "") }), local)
        val reply = routed.chat(conversation, "Bonjour") {}
        assertEquals("local", reply.text); assertEquals(1, local.calls); assertEquals("gemma4-e4b", routed.modelId)
        assertEquals(0L, budget.snapshot().spentMicros)
    }

    @Test fun atTheCeilingNothingIsSentAndTheLocalModelAnswers() = runBlocking {
        var sent = false; val local = FakeLocal()
        val routed = RoutedChatBackend(MistralChatBackend({ "test-key-0123456789" }, ledger(ceiling = 10), connect = { sent = true; FakeConnection(200, sse) }), local)
        assertEquals("local", routed.chat(conversation, "Bonjour") {}.text)
        assertFalse("aucune requête au-delà du plafond", sent)
    }

    @Test fun withoutAKeyTheCloudIsNeverCalled() = runBlocking {
        var sent = false; val local = FakeLocal()
        val routed = RoutedChatBackend(MistralChatBackend({ null }, ledger(), connect = { sent = true; FakeConnection(200, sse) }), local)
        assertEquals("local", routed.chat(conversation, "Bonjour") {}.text); assertFalse(sent)
    }
    @Test fun anUnknownTransportOutcomeDoesNotReleaseTheReservedBudget() = runBlocking {
        val budget=ledger()
        val cloud=MistralChatBackend({ "SYNTHETIC_FIXTURE_ONLY" },budget,connect={
            object:FakeConnection(200,"") {
                override fun getResponseCode():Int = throw java.io.IOException("SYNTHETIC response lost after upload")
            }
        })
        try { cloud.chat(conversation,"Bonjour") {};fail("transport must fail") } catch (_:LocalInferenceUnavailable) { }
        val held=budget.snapshot()
        assertTrue("unknown outcome must retain the maximum charge",held.spentMicros>0 || held.reservations.isNotEmpty())
    }

    @Test fun anAnthropicErrorAfterUsageDoesNotPretendTheTurnWasFree() = runBlocking {
        val budget=ledger()
        val events="""data: {"type":"message_start","message":{"usage":{"input_tokens":100}}}

data: {"type":"error","error":{"message":"SYNTHETIC interrupted"}}
"""
        val cloud=AnthropicChatBackend({ "SYNTHETIC_FIXTURE_ONLY" },budget,AnthropicProtocol.SONNET,
            connect={FakeConnection(200,events)})
        try { cloud.chat(conversation,"Bonjour") {};fail("provider must fail") } catch (_:LocalInferenceUnavailable) { }
        val held=budget.snapshot()
        assertTrue("usage was received before the error",held.spentMicros>0 || held.reservations.isNotEmpty())
    }

}

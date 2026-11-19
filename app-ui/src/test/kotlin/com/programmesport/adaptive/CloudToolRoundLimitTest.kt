package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

/** The last paid response may finish the answer, but cannot start a fifth tool round. */
class CloudToolRoundLimitTest {
    private class Store : CloudBudgetStore {
        var state = CloudBudgetState()
        override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false
            state = next
            return true
        }
    }
    private class Wire(private val body: String) : HttpURLConnection(URL("https://fixture.invalid")) {
        val sent = ByteArrayOutputStream()
        override fun getOutputStream() = sent
        override fun getResponseCode() = 200
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray())
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
    }
    private fun response(anthropic: Boolean, tool: Boolean, turn: Int): String {
        val input = if (tool) 800 else 900
        val output = if (tool) 40 else 12
        return if (anthropic) {
            val content = if (tool)
                """{"type":"content_block_start","index":0,"content_block":{"type":"tool_use","id":"tool_$turn","name":"synthetic_tool","input":{}}}"""
            else """{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"SYNTHETIC final answer."}}"""
            """data: {"type":"message_start","message":{"usage":{"input_tokens":$input}}}
                |data: $content
                |data: {"type":"message_delta","delta":{"stop_reason":"${if (tool) "tool_use" else "end_turn"}"},"usage":{"output_tokens":$output}}
                |data: {"type":"message_stop"}
            """.trimMargin()
        } else {
            val delta = if (tool)
                """{"tool_calls":[{"index":0,"id":"tool_$turn","function":{"name":"synthetic_tool","arguments":"{}"}}]}"""
            else """{"content":"SYNTHETIC final answer."}"""
            """data: {"choices":[{"delta":$delta,"finish_reason":"${if (tool) "tool_calls" else "stop"}"}],"usage":{"prompt_tokens":$input,"completion_tokens":$output}}
                |data: [DONE]
            """.trimMargin()
        }
    }
    private fun runScenario(anthropic: Boolean, overrun: Boolean) = runBlocking {
        val store = Store()
        val ledger = CloudBudgetLedger(store).apply { setCeiling(10_000_000) }
        var toolCalls = 0
        var otherCalls = 0
        var localCalls = 0
        val tool = object : ExternalTool {
            override val spec = ToolSpec("synthetic_tool", "SYNTHETIC", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject): ToolOutput { toolCalls++; return ToolOutput("SYNTHETIC result") }
        }
        val pack = ContentPack.load()
        val world = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()),
            emptyList(), now = 0, zone = ZoneId.of("UTC"))
        val toolbox = AssistantToolbox(CapabilityContext(world, CapabilityCaller.COPILOT, "Question"), listOf(tool))
        val wires = mutableListOf<Wire>()
        val connect: (URL) -> HttpURLConnection = {
            Wire(response(anthropic, overrun || wires.size < AssistantToolbox.MAX_ROUNDS, wires.size)).also { wires += it }
        }
        val primary = if (anthropic) AnthropicChatBackend({ "SYNTHETIC-KEY" }, ledger, AnthropicProtocol.SONNET, connect = connect)
            else MistralChatBackend({ "SYNTHETIC-KEY" }, ledger, connect = connect)
        fun fallback(local: Boolean) = object : LocalChatBackend {
            override val modelId = "SYNTHETIC-fallback"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                if (local) localCalls++ else otherCalls++
                return ChatReply("SYNTHETIC replay")
            }
        }
        val other = fallback(false)
        val route = DualCloudBackend(if (anthropic) other else primary, { CloudRouting.Budget(!anthropic, 0.0) },
            { if (anthropic) primary else other }, { CloudRouting.Budget(true, 0.0) }, fallback(true))
        val result = runCatching { route.chat(ChatConversation("SYNTHETIC", "", emptyList(), 0,
            toolbox = toolbox, demanding = anthropic), "Question") {} }
        assertEquals("at most four tool rounds", AssistantToolbox.MAX_ROUNDS, toolCalls)
        assertEquals(AssistantToolbox.MAX_ROUNDS + 1, wires.size)
        assertNull("the final request offers no app tools", Json.parseToJsonElement(wires.last().sent.toString()).jsonObject["tools"])
        assertEquals(0, otherCalls)
        assertEquals(0, localCalls)
        fun cost(input: Int, output: Int) = if (anthropic) AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, input, output)
            else MistralProtocol.costMicros(MistralProtocol.DEFAULT_MODEL, input, output)
        assertEquals(AssistantToolbox.MAX_ROUNDS * cost(800, 40) + if (overrun) cost(800, 40) else cost(900, 12), store.state.spentMicros)
        assertTrue("all completed receipts stay settled exactly once", store.state.reservations.isEmpty())
        if (overrun) {
            val failure = result.exceptionOrNull()
            assertTrue(failure.toString(), failure is LocalInferenceUnavailable)
            assertTrue(failure?.cause is CloudReplayBlocked)
        } else {
            val reply = result.getOrThrow()
            assertEquals("SYNTHETIC final answer.", reply.text)
            assertEquals(AssistantToolbox.MAX_ROUNDS * 800 + 900, reply.stats.prefillTokens)
            assertEquals(AssistantToolbox.MAX_ROUNDS * 40 + 12, reply.stats.decodeTokens)
        }
    }
    @Test fun mistralRefusesFifthToolRoundWithoutReplayingTheConversation() = runScenario(false, true)
    @Test fun anthropicRefusesFifthToolRoundWithoutReplayingTheConversation() = runScenario(true, true)
    @Test fun mistralCanFinishAfterFourToolsWithEveryReceiptAndTokenCountPreserved() = runScenario(false, false)
    @Test fun anthropicCanFinishAfterFourToolsWithEveryReceiptAndTokenCountPreserved() = runScenario(true, false)
}

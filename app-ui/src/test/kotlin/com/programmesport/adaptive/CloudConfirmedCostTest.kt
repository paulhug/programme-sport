package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

/** Synthetic completed receipts must never buy another request by hiding their real charge. */
class CloudConfirmedCostTest {
    private class Store : CloudBudgetStore {
        var state = CloudBudgetState()
        override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (expectedRevision != state.revision) return false
            state = next
            return true
        }
    }
    private fun check(anthropic: Boolean, ceiling: Long, invalid: Boolean = false) = runBlocking {
        val store = Store()
        val ledger = CloudBudgetLedger(store).apply { setCeiling(ceiling) }
        var toolsRun = 0
        var requests = 0
        var replays = 0
        val tool = object : ExternalTool {
            override val spec = ToolSpec("synthetic_tool", "SYNTHETIC", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject): ToolOutput { toolsRun++; return ToolOutput("SYNTHETIC") }
        }
        val pack = ContentPack.load()
        val world = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()), emptyList(), now = 0, zone = ZoneId.of("UTC"))
        val toolbox = AssistantToolbox(CapabilityContext(world, CapabilityCaller.COPILOT, "Question"), listOf(tool))
        val input = if (invalid) -1 else 1_000_000
        val reply = if (anthropic) """data: {"type":"message_start","message":{"usage":{"input_tokens":$input}}}
            |data: {"type":"content_block_start","index":0,"content_block":{"type":"tool_use","id":"one","name":"synthetic_tool","input":{}}}
            |data: {"type":"message_delta","delta":{"stop_reason":"tool_use"},"usage":{"output_tokens":40}}
            |data: {"type":"message_stop"}
        """.trimMargin() else """data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"one","function":{"name":"synthetic_tool","arguments":"{}"}}]},"finish_reason":"tool_calls"}],"usage":{"prompt_tokens":$input,"completion_tokens":40}}
            |data: [DONE]
        """.trimMargin()
        val connect: (URL) -> HttpURLConnection = { url ->
            requests++
            object : HttpURLConnection(url) {
                override fun getOutputStream() = ByteArrayOutputStream()
                override fun getResponseCode() = 200
                override fun getInputStream() = ByteArrayInputStream(reply.toByteArray())
                override fun connect() {}
                override fun disconnect() {}
                override fun usingProxy() = false
            }
        }
        val primary = if (anthropic) AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET, connect = connect)
            else MistralChatBackend({ "SYNTHETIC" }, ledger, connect = connect)
        val fallback = object : LocalChatBackend {
            override val modelId = "SYNTHETIC-fallback"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply { replays++; return ChatReply("SYNTHETIC replay") }
        }
        val route = DualCloudBackend(if (anthropic) fallback else primary, { CloudRouting.Budget(!anthropic, 0.0) },
            { if (anthropic) primary else fallback }, { CloudRouting.Budget(true, 0.0) }, fallback)
        val failure = runCatching { route.chat(ChatConversation("SYNTHETIC", "", emptyList(), 0, demanding = anthropic, toolbox = toolbox), "Question") {} }.exceptionOrNull()
        val actual = if (anthropic) AnthropicProtocol.costMicros(AnthropicProtocol.SONNET, input, 40)
            else MistralProtocol.costMicros(MistralProtocol.DEFAULT_MODEL, input, 40)
        assertEquals("never truncate a confirmed charge", if (invalid) 0L else actual, store.state.spentMicros)
        assertEquals("no next provider request", 1, requests)
        assertEquals("no tool after invalid/over-reservation receipt", 0, toolsRun)
        assertEquals("no local or other-provider replay", 0, replays)
        assertTrue(failure.toString(), failure is LocalInferenceUnavailable)
        assertTrue(failure?.cause is CloudReplayBlocked)
        val restarted = CloudBudgetLedger(store)
        assertEquals(store.state.spentMicros, restarted.snapshot().spentMicros)
        if (invalid) assertEquals(1, store.state.reservations.size)
        else {
            assertTrue(store.state.reservations.isEmpty())
            assertTrue(failure!!.message!!.contains("coût confirmé"))
            if (actual > ceiling) assertThrows(IllegalArgumentException::class.java) { restarted.reserve(1) }
        }
    }
    @Test fun mistralPreservesCostAboveCeilingAndStops() = check(false, 100_000)
    @Test fun anthropicPreservesCostAboveCeilingAndStops() = check(true, 100_000)
    @Test fun mistralStopsCurrentTurnEvenWhenConfirmedCostFitsMonthlyCeiling() = check(false, 10_000_000)
    @Test fun anthropicStopsCurrentTurnEvenWhenConfirmedCostFitsMonthlyCeiling() = check(true, 10_000_000)
    @Test fun mistralRejectsNegativeUsageWithoutReleasingReservation() = check(false, 100_000, true)
    @Test fun anthropicRejectsNegativeUsageWithoutReleasingReservation() = check(true, 100_000, true)
}

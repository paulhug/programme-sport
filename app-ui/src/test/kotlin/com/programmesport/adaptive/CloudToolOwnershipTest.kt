package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

/** Two tools requested in one synthetic provider response; no real network or credentials. */
class CloudToolOwnershipTest {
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
        override fun getOutputStream() = ByteArrayOutputStream()
        override fun getResponseCode() = 200
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray())
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
    }
    private fun response(anthropic: Boolean): String = if (anthropic) """
        data: {"type":"message_start","message":{"usage":{"input_tokens":800}}}
        data: {"type":"content_block_start","index":0,"content_block":{"type":"tool_use","id":"first","name":"first_tool","input":{}}}
        data: {"type":"content_block_start","index":1,"content_block":{"type":"tool_use","id":"second","name":"second_tool","input":{}}}
        data: {"type":"message_delta","delta":{"stop_reason":"tool_use"},"usage":{"output_tokens":40}}
        data: {"type":"message_stop"}
    """.trimIndent() else """
        data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"first","function":{"name":"first_tool","arguments":"{}"}},{"index":1,"id":"second","function":{"name":"second_tool","arguments":"{}"}}]},"finish_reason":"tool_calls"}],"usage":{"prompt_tokens":800,"completion_tokens":40}}
        data: [DONE]
    """.trimIndent()

    private fun refusesLateTools(anthropic: Boolean, mode: String) = runBlocking {
        val store = Store()
        val ledger = CloudBudgetLedger(store).apply { setCeiling(10_000_000) }
        var key: String? = "SYNTHETIC-NOT-A-REAL-KEY"
        var firstCalls = 0
        var committedEffect = false
        var secondCalls = 0
        var requests = 0
        lateinit var backend: LocalChatBackend
        val first = object : ExternalTool {
            override val spec = ToolSpec("first_tool", "SYNTHETIC", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject): ToolOutput {
                firstCalls++
                committedEffect = true
                when (mode) {
                    "stop" -> when (val b = backend) {
                        is AnthropicChatBackend -> b.cancel()
                        is MistralChatBackend -> b.cancel()
                    }
                    "key" -> key = null
                    "job" -> currentCoroutineContext().cancel()
                }
                return ToolOutput("SYNTHETIC retired result",
                    listOf(AssistantAction("SYNTHETIC", "Retired card")), AssistantNavigation("progress"))
            }
        }
        val second = object : ExternalTool {
            override val spec = ToolSpec("second_tool", "SYNTHETIC", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject): ToolOutput {
                secondCalls++
                return ToolOutput("SYNTHETIC unrequested continuation")
            }
        }
        val pack = ContentPack.load()
        val world = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()),
            emptyList(), now = 0, zone = ZoneId.of("UTC"))
        val toolbox = AssistantToolbox(CapabilityContext(world, CapabilityCaller.COPILOT, "Question"), listOf(first, second))
        val connect: (URL) -> HttpURLConnection = { requests++; Wire(response(anthropic)) }
        backend = if (anthropic) AnthropicChatBackend({ key }, ledger, AnthropicProtocol.SONNET, connect = connect)
            else MistralChatBackend({ key }, ledger, connect = connect)
        val failure = runCatching {
            backend.chat(ChatConversation("SYNTHETIC", "", emptyList(), 0, toolbox = toolbox), "Question") {}
        }.exceptionOrNull()
        assertTrue(failure.toString(), failure is CancellationException)
        assertEquals(1, firstCalls)
        assertTrue("retirement does not undo a connector effect already committed", committedEffect)
        assertEquals("no later connector after retirement", 0, secondCalls)
        assertTrue("no stale facts", toolbox.results.isEmpty())
        assertTrue("no stale cards", toolbox.actions.isEmpty())
        assertNull(toolbox.navigation)
        assertEquals(1, requests)
        assertTrue(store.state.spentMicros > 0)
        assertTrue(store.state.reservations.isEmpty())
    }

    @Test fun mistralStopRejectsLateResultAndSecondTool() = refusesLateTools(false, "stop")
    @Test fun anthropicStopRejectsLateResultAndSecondTool() = refusesLateTools(true, "stop")
    @Test fun mistralKeyRemovalRejectsLateResultAndSecondTool() = refusesLateTools(false, "key")
    @Test fun anthropicKeyRemovalRejectsLateResultAndSecondTool() = refusesLateTools(true, "key")
    @Test fun mistralJobCancellationRejectsLateResultAndSecondTool() = refusesLateTools(false, "job")
    @Test fun anthropicJobCancellationRejectsLateResultAndSecondTool() = refusesLateTools(true, "job")
}

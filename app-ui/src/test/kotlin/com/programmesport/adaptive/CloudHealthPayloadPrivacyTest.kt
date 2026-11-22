package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CloudHealthPayloadPrivacyTest {
    private class Store : CloudBudgetStore {
        var state = CloudBudgetState()
        override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false
            state = next; return true
        }
    }
    private class Wire(url: URL, private val reply: String) : HttpURLConnection(url) {
        val sent = ByteArrayOutputStream()
        override fun getOutputStream() = sent
        override fun getInputStream() = ByteArrayInputStream(reply.toByteArray())
        override fun getResponseCode() = 200
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
    }

    @Test fun realMistralToolRoundCannotRecoverHiddenPainThroughAPreparationRequest() = runBlocking {
        val now = 1_790_000_000_000L
        val pack = ContentPack.load()
        val settings = Settings(assistantHealthAccess = false)
        val pain = listOf(Pain("SYNTHETIC_PAIN", "hanche", "gauche", 3, now - 1000, "SYNTHETIC", setOf("zone")))
        val world = AssistantWorld(pack, Input(emptyList(), emptyList(), pain, pack.equipment, settings),
            emptyList(), pain = pain, settings = settings, now = now, zone = java.time.ZoneId.of("Europe/Paris"))
        val toolReply = """data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"SYNTHETIC_TOOL","function":{"name":"preparer_seance","arguments":"{\"demande\":\"course 30 minutes\"}"}}]},"finish_reason":"tool_calls"}],"usage":{"prompt_tokens":100,"completion_tokens":20}}

data: [DONE]
"""
        val finalReply = """data: {"choices":[{"delta":{"content":"La préparation reste dans l’application."},"finish_reason":"stop"}],"usage":{"prompt_tokens":120,"completion_tokens":10}}

data: [DONE]
"""
        val ledger = CloudBudgetLedger(Store()).apply { setCeiling(10_000_000) }
        val wires = mutableListOf<Wire>()
        val backend = MistralChatBackend({ "SYNTHETIC_KEY" }, ledger,
            connect = { url -> Wire(url, if (wires.isEmpty()) toolReply else finalReply).also { wires += it } })
        val tools = AssistantToolbox(CapabilityContext(world, CapabilityCaller.COPILOT, "Pourquoi le ciel est bleu ?", emptyList()))
        backend.chat(ChatConversation("SYNTHETIC", "SYNTHETIC instructions", emptyList(), 0, toolbox = tools),
            "Pourquoi le ciel est bleu ?") {}
        assertEquals(2, wires.size)
        val outgoing = wires.joinToString("\n") { it.sent.toString(Charsets.UTF_8.name()) }
        assertFalse(outgoing.contains("hanche"))
        assertFalse(outgoing.contains("3/10"))
        assertTrue(outgoing.contains("sans les transmettre"))
        assertTrue(tools.actions.isEmpty())
        assertEquals(pain, world.input.pain)
    }

    @Test fun measuredGpsTraceRequiresTheSameHealthConsentBeforeOpeningItsStore() = runBlocking {
        val pack = ContentPack.load()
        val settings = Settings(assistantHealthAccess = false)
        val world = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, settings),
            emptyList(), settings = settings, now = 1_790_000_000_000L, zone = java.time.ZoneId.of("UTC"))
        var opened = 0
        val trace = TraceTool({ opened++; null })
        val tools = AssistantToolbox(CapabilityContext(world, CapabilityCaller.COPILOT, "Commente ma sortie", emptyList()), listOf(trace))
        val response = tools.execute(trace.spec.name, "{}")
        assertEquals(0, opened)
        assertTrue(response.contains("désactivé"))
    }
}

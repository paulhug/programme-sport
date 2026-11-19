package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Parcours publiés : recherche web Mistral à part, avant le tour, comptée au budget ; un échec ne bloque pas le tour. */
class MistralWebSearchBackendTest {
    private class Store : CloudBudgetStore {
        var state = CloudBudgetState()
        override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false; state = next; return true
        }
    }
    private class Wire(url: URL, private val status: Int, private val body: String) : HttpURLConnection(url) {
        val sent = ByteArrayOutputStream()
        override fun getOutputStream() = sent
        override fun getResponseCode() = status
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray())
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
    }
    private val web = """{"outputs":[{"type":"message.output","content":[{"type":"text","text":"Boucles"},
        {"type":"tool_reference","title":"Boucles de la Citadelle","url":"https://parcdelacitadelle.lille.fr/courir"}]}],
        "usage":{"prompt_tokens":800,"completion_tokens":200,"connector_tokens":4000,"connectors":{"web_search":1}}}"""
    private val chat = """data: {"choices":[{"delta":{"content":"Voici deux boucles."},"finish_reason":"stop"}],"usage":{"prompt_tokens":900,"completion_tokens":12}}
        |data: [DONE]""".trimMargin()

    private fun run(webStatus: Int, webSearch: Boolean): Triple<ChatReply, Store, List<Wire>> = runBlocking {
        val store = Store(); val ledger = CloudBudgetLedger(store).apply { setCeiling(10_000_000) }
        val wires = mutableListOf<Wire>()
        val backend = MistralChatBackend({ "SYNTHETIC-KEY" }, ledger, connect = { url ->
            (if (url.toString() == MistralWebSearch.ENDPOINT) Wire(url, webStatus, web) else Wire(url, 200, chat)).also { wires += it } })
        val reply = backend.chat(ChatConversation("SYNTHETIC", "", emptyList(), 0, webSearch = webSearch), "Un parcours de 10 km à Lille") {}
        Triple(reply, store, wires)
    }

    @Test fun foundPagesReachTheTurnAsCitableLinksAndAreBilled() {
        val (reply, store, wires) = run(200, true)
        assertEquals(2, wires.size)
        assertTrue(wires.last().sent.toString().contains("https://parcdelacitadelle.lille.fr/courir"))
        assertEquals(listOf("Boucles de la Citadelle — https://parcdelacitadelle.lille.fr/courir"), reply.searches)
        val expected = MistralWebSearch.costMicros(MistralWebSearch.parse(web)) + MistralProtocol.costMicros(MistralProtocol.DEFAULT_MODEL, 900, 12)
        assertEquals(expected, store.state.spentMicros)
        assertTrue(store.state.reservations.isEmpty())
    }

    @Test fun aFailedSearchLeavesTheTurnAndInventsNoLink() {
        val (reply, _, wires) = run(503, true)
        assertEquals("Voici deux boucles.", reply.text); assertTrue(reply.searches.isEmpty())
        assertFalse(wires.last().sent.toString().contains("Résultats de la recherche web"))
    }

    @Test fun noSearchWhenTheRequestIsNotAboutARouteOrPlace() {
        val (_, _, wires) = run(200, false)
        assertEquals(1, wires.size)
    }
}

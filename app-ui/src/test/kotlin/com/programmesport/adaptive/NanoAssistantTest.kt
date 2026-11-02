package com.programmesport.adaptive

import com.google.mlkit.genai.common.FeatureStatus
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class NanoAssistantTest {
    private val conversation = ChatConversation("fixture", "Consigne locale, sans outils.", listOf("Mot ?" to "FALAISE"), 1)
    private class Engine(var statusValue: Int = FeatureStatus.AVAILABLE) : NanoEngine {
        var closed = false
        var calls = 0
        var seen = ""
        var action: suspend ((String) -> Unit) -> Unit = { it("FALAISE") }
        override suspend fun status() = statusValue
        override suspend fun name() = "nano-test"
        override suspend fun generate(prompt: String, outputTokens: Int, chunk: (String) -> Unit) { calls++; seen = prompt; action(chunk) }
        override fun close() { closed = true }
    }
    @Test fun actualStatusIsRequiredAndDownloadableNeverMeansInstalled() = runBlocking {
        for ((code, expected) in listOf(0 to NanoAssistant.Availability.UNAVAILABLE, 1 to NanoAssistant.Availability.DOWNLOADABLE,
            2 to NanoAssistant.Availability.DOWNLOADING, 3 to NanoAssistant.Availability.AVAILABLE)) {
            val engine = Engine(code); val backend = NanoAssistant { engine }
            assertEquals(expected, backend.refresh()); assertEquals(0, engine.calls); assertTrue(engine.closed)
        }
    }
    @Test fun historyAndIdentityArePreservedWithoutClaimingNativeReuse() = runBlocking {
        val engine = Engine(); val reply = NanoAssistant { engine }.chat(conversation, "Quel mot ?") {}
        assertTrue(engine.seen.contains("Assistant : FALAISE")); assertTrue(engine.seen.contains("Quel mot ?"))
        assertEquals("FALAISE", reply.text); assertEquals("nano-test", reply.modelId)
        assertFalse(reply.stats.conversationReused); assertTrue(engine.closed)
    }
    @Test fun absentNanoDoesNotStartAGeneration() = runBlocking {
        val engine = Engine(FeatureStatus.DOWNLOADABLE)
        try { NanoAssistant { engine }.chat(conversation, "Bonjour") {}; fail() }
        catch (expected: LocalInferenceUnavailable) { assertEquals(0, engine.calls) }
        assertTrue(engine.closed)
    }
    @Test fun stopPreservesPartialAndSuppressesLateCallbackThenAllowsANewTurn() = runBlocking {
        val ready = CompletableDeferred<Unit>(); var late: ((String) -> Unit)? = null
        val engine = Engine().apply { action = { emit -> late = emit; emit("FALAISE"); ready.complete(Unit); awaitCancellation() } }
        val backend = NanoAssistant { engine }; val chunks = mutableListOf<String>()
        val result = async { backend.chat(conversation, "Continue") { chunks += it } }
        ready.await(); backend.stop(); val reply = result.await(); late!!("interdit")
        assertEquals("FALAISE", reply.text); assertTrue(reply.stopped); assertEquals(listOf("FALAISE"), chunks)
        engine.action = { it("reprise") }
        assertEquals("reprise", backend.chat(conversation, "Et ensuite ?") {}.text)
    }
    @Test fun ownerCancellationRemainsCancellationAndClosesTheClient() = runBlocking {
        val ready = CompletableDeferred<Unit>()
        val engine = Engine().apply { action = { ready.complete(Unit); awaitCancellation() } }
        val backend = NanoAssistant { engine }
        val request = async { backend.chat(conversation, "Continue") {} }
        ready.await(); request.cancelAndJoin(); assertTrue(request.isCancelled); assertTrue(engine.closed)
    }
    @Test fun queriesDoNotInstantiateAClientUntilExplicitlyRequested() {
        var opened = 0; val backend = NanoAssistant { opened++; Engine() }
        assertEquals(NanoAssistant.Availability.UNKNOWN, backend.availability.value); assertEquals(0, opened)
        assertFalse(backend.supportsTools)
    }
}

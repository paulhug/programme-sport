package com.programmesport

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.*
import org.junit.Test

/** CW-UX27-030: real turn pipeline with a synchronous fake model; no inference or network. */
class ContinuationRoutingTest {
    private class Capture : LocalChatBackend {
        override val modelId = "synthetic-continuation"
        lateinit var conversation: ChatConversation
        lateinit var message: String
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            this.conversation = conversation
            this.message = message
            onChunk("Les étoiles brillent dans la nuit.")
            return ChatReply("Les étoiles brillent dans la nuit.", modelId = modelId)
        }
    }

    private fun run(text: String, previous: List<AssistantTurn>, backend: Capture, chunks: MutableList<String>) {
        var result: Result<AssistantTurnRunner.Outcome>? = null
        suspend {
            AssistantTurnRunner.run(text, AssistantTestProfile.world(), previous, "continuation", "", backend,
                modelEnabled = true, onChunk = { chunks += it })
        }.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        checkNotNull(result) { "the fake model must complete synchronously" }.getOrThrow()
    }

    @Test fun shortFollowUpsRetainTheExchangeAndStreamWithoutTheCapabilityCatalogue() {
        val prior = AssistantTestProfile.turn("Parlons des étoiles.", "Les étoiles brillent.")
        for (text in listOf("détaille", "continue", "et ensuite ?", "oui", "explique plus")) {
            val backend = Capture()
            val chunks = mutableListOf<String>()
            run(text, listOf(prior), backend, chunks)
            assertFalse(text, backend.message.contains(CapabilityCatalog.modelInstruction()))
            assertTrue(text, backend.message.contains(text))
            assertTrue(text, backend.conversation.replay.any { it.first.startsWith(prior.userText) && it.second == prior.answer })
            assertEquals(text, listOf("Les étoiles brillent dans la nuit."), chunks)
        }
    }

    @Test fun aShortUtteranceWithoutAnExchangeStillUsesTheInitialCapabilityRoute() {
        val backend = Capture()
        val chunks = mutableListOf<String>()
        run("détaille", emptyList(), backend, chunks)
        assertTrue(backend.message, backend.message.contains(CapabilityCatalog.modelInstruction()))
        assertTrue(backend.conversation.replay.isEmpty())
        assertTrue(chunks.isEmpty())
    }
}

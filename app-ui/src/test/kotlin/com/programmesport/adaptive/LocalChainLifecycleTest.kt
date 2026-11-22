package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LocalChainLifecycleTest {
    private val conversation = ChatConversation("SYNTHETIC", "Instructions", emptyList(), 0)
    private class Fake(override val modelId: String, val action: suspend ((String) -> Unit) -> ChatReply) : LocalChatBackend {
        var calls = 0
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            calls++; return action(onChunk)
        }
    }
    @Test fun anIntentionalReleaseDoesNotAllocateNanoAsAFallback() = runBlocking {
        val gemma = Fake("SYNTHETIC_GEMMA") { throw CancellationException("SYNTHETIC_GPS_RELEASE") }
        val nano = Fake("SYNTHETIC_NANO") { ChatReply("SYNTHETIC") }
        try { LocalChain(gemma, nano).chat(conversation, "Question") {}; fail("Release must remain cancellation") }
        catch (_: CancellationException) { }
        assertEquals(0, nano.calls)
    }
    @Test fun actualUnavailabilityBeforeAnyFragmentStillUsesThePhoneFallback() = runBlocking {
        val gemma = Fake("SYNTHETIC_GEMMA") { throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_PROCESS_LOST, "SYNTHETIC") }
        val nano = Fake("SYNTHETIC_NANO") { ChatReply("SYNTHETIC_NANO_REPLY", modelId = "SYNTHETIC_NANO") }
        val chain = LocalChain(gemma, nano)
        assertEquals("SYNTHETIC_NANO_REPLY", chain.chat(conversation, "Question") {}.text)
        assertEquals("SYNTHETIC_NANO", chain.modelId)
        assertEquals(1, nano.calls)
    }
    @Test fun partialGemmaOutputIsNeverReplayedByAnotherModel() = runBlocking {
        val gemma = Fake("SYNTHETIC_GEMMA") { chunk ->
            chunk("SYNTHETIC_PARTIAL")
            throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_PROCESS_LOST, "SYNTHETIC")
        }
        val nano = Fake("SYNTHETIC_NANO") { ChatReply("SYNTHETIC") }
        val chunks = mutableListOf<String>()
        try { LocalChain(gemma, nano).chat(conversation, "Question") { chunks += it }; fail() }
        catch (_: LocalInferenceUnavailable) { }
        assertEquals(listOf("SYNTHETIC_PARTIAL"), chunks)
        assertEquals(0, nano.calls)
    }
}

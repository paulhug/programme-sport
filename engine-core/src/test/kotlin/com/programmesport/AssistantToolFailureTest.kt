package com.programmesport

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

class AssistantToolFailureTest {
    private fun <T> runSuspend(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return result!!.getOrThrow()
    }
    private fun toolbox(failure: Throwable) = AssistantToolbox(
        CapabilityContext(AssistantTestProfile.world(), CapabilityCaller.COPILOT, "Question"),
        listOf(object : ExternalTool {
            override val spec = ToolSpec("synthetic_tool", "SYNTHETIC", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject): ToolOutput = throw failure
        }))

    @Test fun connectorFailureDoesNotBecomePrivateDataInModelContext() {
        val privateMessage = "SYNTHETIC_SECRET /private/health.sqlite?token=SYNTHETIC"
        val box = toolbox(IllegalStateException(privateMessage))
        val result = runSuspend { box.execute("synthetic_tool", "{}") }
        assertFalse(result, result.contains(privateMessage))
        assertTrue(box.results.none { it.contains(privateMessage) })
        assertTrue(result.isNotBlank())
        assertTrue(box.actions.isEmpty())
        assertNull(box.navigation)
    }

    @Test fun fatalConnectorFailureIsNotConvertedToAnOrdinaryToolReply() {
        val fatal = object : VirtualMachineError("SYNTHETIC_FATAL") {}
        val box = toolbox(fatal)
        val failure = runCatching { runSuspend { box.execute("synthetic_tool", "{}") } }.exceptionOrNull()
        assertSame(fatal, failure)
        assertTrue(box.results.isEmpty())
    }

    @Test fun fatalToolFailureEscapesTheWholeConversationInsteadOfCreatingFallback() {
        val fatal = object : VirtualMachineError("SYNTHETIC_FATAL_CONVERSATION") {}
        var calls = 0
        val tool = object : ExternalTool {
            override val spec = ToolSpec("synthetic_tool", "SYNTHETIC", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject): ToolOutput { calls++; throw fatal }
        }
        val backend = object : LocalChatBackend {
            override val modelId = "SYNTHETIC-provider"
            override val supportsTools = true
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                conversation.toolbox!!.execute("synthetic_tool", "{}")
                return ChatReply("SYNTHETIC unexpected reply")
            }
        }
        val failure = runCatching { runSuspend {
            AssistantTurnRunner.run("Raconte-moi l'histoire du marathon", AssistantTestProfile.world(),
                emptyList(), "SYNTHETIC", "Tu es l'assistant.", backend, modelEnabled = true,
                externalTools = listOf(tool))
        } }.exceptionOrNull()
        assertEquals(1, calls)
        assertSame(fatal, failure)
    }
}

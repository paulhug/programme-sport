package com.programmesport

import kotlin.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.*

class AssistantPrivateComputationTest {
    private fun immediate(block: suspend () -> Unit) {
        var result: Result<Unit>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        requireNotNull(result).getOrThrow()
    }

    @Test fun hiddenPainStillConstrainsTheLocalCalculationButCannotEnterAModelOrArbiterPayload() = immediate {
        val world = AssistantTestProfile.world(settings = AssistantTestProfile.settings.copy(assistantHealthAccess = false))
        var modelCalls = 0
        var arbitrationCalls = 0
        val backend = object : LocalChatBackend {
            override val modelId = "SYNTHETIC_CAPTURE"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                modelCalls++
                return ChatReply("Réponse synthétique")
            }
        }
        val result = AssistantTurnRunner.run("Adapte ma séance", world, emptyList(), "SYNTHETIC", "Instructions",
            backend, true, arbiter = { _, _ -> arbitrationCalls++; null })
        assertTrue("The local planner must still account for recorded pain", AssistantModelPrivacy.planContainsHealth(result.plan))
        assertTrue(result.plan.facts.any { "douleur" in it.lowercase() })
        assertEquals(AssistantEngine.DETERMINISTIC, result.report.engine)
        assertEquals(0, modelCalls)
        assertEquals(0, arbitrationCalls)
        assertEquals(AssistantTestProfile.pain, world.input.pain)
    }

    @Test fun aLegacyPainBearingReplyCannotBeReplayedEvenWhenItWasMarkedNonPrivate() {
        val old = AssistantTestProfile.turn("Adapte ma séance", "SYNTHETIC_PRIVATE_RESPONSE").copy(
            healthContextUsed = false, engineFacts = listOf("Douleur ouverte prise en compte : SYNTHETIC_PRIVATE_ZONE, 7/10."))
        val ordinary = AssistantTestProfile.turn("Pourquoi le ciel est bleu ?", "SYNTHETIC_ORDINARY").copy(healthContextUsed = false)
        val filtered = AssistantModelPrivacy.history(listOf(old, ordinary), false)
        val replay = AssistantConversationPrompt.replay(filtered).toString()
        assertFalse(replay.contains("SYNTHETIC_PRIVATE"))
        assertTrue(replay.contains("Adapte ma séance"))
        assertTrue(replay.contains("SYNTHETIC_ORDINARY"))
        assertEquals("SYNTHETIC_PRIVATE_RESPONSE", old.answer)
    }

    @Test fun destinationSpecificConsentAlsoReachesNestedInputsWithoutRemovingSafetyConstraints() {
        val original = AssistantTestProfile.world()
        val cloudDenied = original.copy(settings = original.settings.copy(assistantHealthAccess = false))
        val filtered = AssistantModelPrivacy.world(cloudDenied)
        assertFalse(filtered.settings.assistantHealthAccess)
        assertFalse(filtered.input.settings.assistantHealthAccess)
        assertEquals(original.input.pain, filtered.input.pain)
        assertEquals(original.pain, filtered.pain)
        assertTrue(original.input.settings.assistantHealthAccess)
    }

    @Test fun explicitHealthConsentStillAllowsTheVerifiedPrivateFactsInTheActualModelPayload() = immediate {
        val world = AssistantTestProfile.world(settings = AssistantTestProfile.settings.copy(assistantHealthAccess = true))
        val payloads = mutableListOf<String>()
        val backend = object : LocalChatBackend {
            override val modelId = "SYNTHETIC_CAPTURE"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                payloads += conversation.preface + message
                return ChatReply("La séance tient compte de tes contraintes.")
            }
        }
        AssistantTurnRunner.run("Adapte ma séance", world, emptyList(), "SYNTHETIC", "Instructions", backend, true)
        assertEquals(1, payloads.size)
        assertTrue(payloads.single().contains("hanche"))
        assertTrue(payloads.single().contains("3/10"))
    }

    @Test fun hiddenConstraintsCannotBeRetrievedByACloudToolWhileOrdinaryToolsRemainAvailable() = immediate {
        val world = AssistantTestProfile.world(settings = AssistantTestProfile.settings.copy(assistantHealthAccess = false))
        val tools = AssistantToolbox(CapabilityContext(world, CapabilityCaller.COPILOT, "Une question générale", emptyList()))
        val text = tools.execute("preparer_seance", """{"demande":"course 30 minutes"}""")
        assertFalse(text.contains("hanche"))
        assertFalse(text.contains("3/10"))
        assertTrue(text.contains("sans les transmettre"))
        assertTrue(tools.actions.isEmpty())
        assertTrue(AssistantModelPrivacy.toolAllowed("lire_objectifs", world))
        assertTrue(AssistantModelPrivacy.toolAllowed("preparer_seance", world.copy(settings = world.settings.copy(assistantHealthAccess = true))))
    }

    @Test fun anExternalToolDeclaresPrivateInputsBeforeAnyHandlerOrArchiveRead() = immediate {
        val world = AssistantTestProfile.world(settings = AssistantTestProfile.settings.copy(assistantHealthAccess = false))
        var reads = 0
        val external = object : ExternalTool {
            override val spec = ToolSpec("synthetic_private_read", "SYNTHETIC", buildJsonObject {})
            override fun requiresHealthAccess(arguments: JsonObject) = true
            override suspend fun run(arguments: JsonObject): ToolOutput {
                reads++
                return ToolOutput("SYNTHETIC_SECRET_WITHOUT_HEALTH_KEYWORDS")
            }
        }
        val tools = AssistantToolbox(CapabilityContext(world, CapabilityCaller.COPILOT, "Lis mon contexte", emptyList()), listOf(external))
        val result = tools.execute(external.spec.name, "{}")
        assertEquals(0, reads)
        assertFalse(result.contains("SYNTHETIC_SECRET"))
        assertFalse(tools.results.toString().contains("SYNTHETIC_SECRET"))
    }
}

package com.programmesport

import kotlin.coroutines.startCoroutine
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class AssistantRequestModeBindingTest {
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val grip = Goal("grip", "Grip", null, "custom_progress", null, "", 1.0, null, GoalStatus.ACTIVE, now, now)
    private val cardio = grip.copy(id = "cardio", name = "Cardio")
    private fun bind(text: String, id: String = grip.id): AssistantInterpretation {
        val plan = AssistantOrchestrator.decode("""{"tools":[{"name":"pause_goal","arguments":{"id":"$id"}}]}""")
        return AssistantOrchestrator.bind(text, plan, now, ZoneOffset.UTC, listOf(grip, cardio), emptyList(), emptyList(), "synthetic")
    }
    @Test fun informalNegativeWishesDoNotBecomeInstructions() {
        for(text in listOf("Je veux pas de repos aujourd’hui", "Je ne veux pas de repos aujourd’hui",
            "Je ne souhaite plus de séance aujourd’hui", "Je veux jamais mettre Grip en pause"))
            assertEquals(text,AssistantRequestModes.Kind.NEGATED,AssistantRequestModes.kind(text))
        assertEquals(AssistantRequestModes.Kind.INSTRUCTION,AssistantRequestModes.kind("Je veux du repos aujourd’hui"))
        assertEquals(AssistantRequestModes.Kind.INSTRUCTION,AssistantRequestModes.kind("Renomme ce programme «Je veux pas»"))
        assertEquals("mets Cardio en pause",AssistantRequestModes.instructions("Je veux pas de repos aujourd’hui ; mets Cardio en pause"))
    }
    @Test fun aQuestionAboutHowToPauseNeverPreparesAPause() {
        for (text in listOf("Explique comment mettre Grip en pause", "Comment mettre Grip en pause ?", "Faut-il mettre Grip en pause ?"))
            assertTrue(text, bind(text).proposal.intents.isEmpty())
    }
    @Test fun anUnevaluatedConditionNeverBecomesAnUnconditionalPause() {
        for (text in listOf("Mets Grip en pause seulement si je confirme", "Si j’ai le temps, mets Grip en pause", "Mets Grip en pause à condition que cela me convienne", "Mets Grip en pause si je suis disponible"))
            assertTrue(text, bind(text).proposal.intents.isEmpty())
    }
    @Test fun aPositiveIndependentClauseIsStillAvailableButCannotBorrowTheGoalNamedInTheRefusal() {
        val text = "Ne mets pas Grip en pause ; mets Cardio en pause"
        assertTrue(bind(text, grip.id).proposal.intents.isEmpty())
        assertEquals(cardio.id, bind(text, cardio.id).proposal.intents.filterIsInstance<AssistantIntent.GoalIdUpdate>().single().id)
    }
    @Test fun aPositiveIndependentClauseDoesNotTurnTheEarlierQuestionIntoAnInstruction() {
        val text = "Explique comment mettre Grip en pause ; mets Cardio en pause"
        assertTrue(bind(text, grip.id).proposal.intents.isEmpty())
        assertEquals(cardio.id, bind(text, cardio.id).proposal.intents.filterIsInstance<AssistantIntent.GoalIdUpdate>().single().id)
    }
    @Test fun courteousRequestsAndQuotedNamesAreStillRealInstructions() {
        assertEquals(grip.id, bind("Peux-tu mettre Grip en pause ?").proposal.intents.filterIsInstance<AssistantIntent.GoalIdUpdate>().single().id)
        assertEquals(grip.id, bind("Mets «Grip» en pause").proposal.intents.filterIsInstance<AssistantIntent.GoalIdUpdate>().single().id)
    }

    @Test fun conditionalScopeDoesNotLeakIntoAnIndependentInstructionOrInventAnAlias() {
        assertNull(AssistantRequestModes.instructions("Si je suis disponible, mets Grip en pause puis mets Cardio en pause"))
        assertEquals("mets Cardio en pause", AssistantRequestModes.instructions("Mets Grip en pause seulement si je confirme ; mets Cardio en pause"))
        assertEquals("mets Cardio en pause", AssistantRequestModes.instructions("Ne mets pas Grip en pause puis mets Cardio en pause"))
        assertEquals(AssistantRequestModes.Kind.INSTRUCTION, AssistantRequestModes.kind("Renomme ce programme «Ne change pas ; seulement si je confirme»"))
        assertEquals(AssistantRequestModes.Kind.CORRECTION, AssistantRequestModes.kind("Non, plutôt 150 kg"))
    }
    @Test fun questionsStillReachTheBackendWithTheirOriginalTextAndCannotReturnAReview() {
        var completion: Result<Unit>? = null
        val block: suspend () -> Unit = {
            val original = "Explique comment mettre Grip en pause seulement si je confirme"
            var sent = ""
            val backend = object : LocalChatBackend {
                override val modelId = "synthetic-question"
                override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                    sent = message
                    return ChatReply("La mise en pause demande une confirmation dans la revue de l’application.")
                }
            }
            val result = AssistantTurnRunner.run(original, AssistantTestProfile.world(goals=listOf(grip), pain=emptyList()),
                emptyList(), "synthetic-thread", "Synthetic instructions", backend, true)
            assertTrue(sent, sent.contains(original))
            assertTrue(result.plan.proposal.intents.isEmpty())
            assertNull(result.plan.capability)
            assertFalse(result.plan.actions.any { it.kind == AssistantActions.REVIEW })
        }
        block.startCoroutine(kotlin.coroutines.Continuation(kotlin.coroutines.EmptyCoroutineContext) { completion = it })
        requireNotNull(completion).getOrThrow()
    }

    @Test fun readToolsRemainUsableWhilePreparationToolsRespectTheSameQuestionScope() {
        var completion: Result<Unit>? = null
        val block: suspend () -> Unit = {
            val toolbox = AssistantToolbox(CapabilityContext(AssistantTestProfile.world(goals=listOf(grip),pain=emptyList()),
                CapabilityCaller.COPILOT,"Explique comment mettre Grip en pause"))
            val blocked = toolbox.execute("preparer_pause_objectif", "{\"id\":\"grip\"}")
            assertTrue(blocked,blocked.contains("aucune modification"))
            assertTrue(toolbox.actions.isEmpty())
            val facts = toolbox.execute("lire_objectifs", "{}")
            assertTrue(facts,facts.contains("Grip"))
            assertFalse(toolbox.actions.any { it.kind == AssistantActions.REVIEW })
        }
        block.startCoroutine(kotlin.coroutines.Continuation(kotlin.coroutines.EmptyCoroutineContext) { completion = it })
        requireNotNull(completion).getOrThrow()
    }
}

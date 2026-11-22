package com.programmesport

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.*
import org.junit.Test

class AssistantModelPrivacyTest {
    private fun runImmediate(block: suspend () -> Unit) {
        var result: Result<Unit>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        checkNotNull(result) { "This synthetic backend must complete synchronously" }.getOrThrow()
    }
    private fun world(allowed: Boolean): AssistantWorld {
        val p = AssistantTestProfile
        val settings = p.settings.copy(assistantHealthAccess = allowed)
        val observations = listOf("sleep", "rhr", "hrv", "steps", "unknown_supplier_measure").mapIndexed { i, metric ->
            Observation("synthetic-$i", metric, 7.125 + i, "synthetic-unit", p.NOW - 1_000, p.zone.id,
                Source(Origin.IMPORTED, "SYNTHETIC_PRIVATE_SOURCE", "synthetic-record-$i", p.NOW))
        }
        return p.world(settings = settings, goals = emptyList(), pain = emptyList(), tests = emptyList())
            .copy(activities = emptyList(), observations = observations)
    }

    @Test fun enabledConsentPreservesExactSourcesAndProvenance() {
        val world = world(true)
        assertSame(world, AssistantModelPrivacy.world(world))
        val sources = world.sources
        assertSame(sources, AssistantModelPrivacy.sources(sources))
        assertEquals(world.observations, AssistantModelPrivacy.world(world).observations)
    }

    @Test fun deniedConsentDoesNotInferHealthFromAMutableSupplierName() {
        val world = world(false)
        val restricted = AssistantModelPrivacy.world(world)
        assertTrue(restricted.observations.isEmpty())
        assertEquals(5, world.observations.size)
        assertEquals(world.goals, restricted.goals)
        assertEquals(world.activities, restricted.activities)
        assertEquals(world.pain, restricted.pain)
        assertEquals(world.tests, restricted.tests)
        assertEquals(world.input, restricted.input)
    }

    @Test fun prewarmingAndCurrentTurnWithholdMeasurementsWhenConsentIsDisabled() = runImmediate {
        val denied = world(false)
        val preface = AssistantConversationPrompt.preface("Synthetic instructions", denied.sources, denied.now, denied.zone)
        assertFalse(preface.contains("SYNTHETIC_PRIVATE_SOURCE"))
        assertFalse(preface.contains("Récupération disponible"))
        assertFalse(preface.contains("Dernières mesures"))
        val captures = mutableListOf<Pair<ChatConversation, String>>()
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic-capture"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                captures += conversation to message
                return ChatReply("Je peux expliquer la récupération.")
            }
        }
        AssistantTurnRunner.run("Analyse ma récupération et mon sommeil", denied, emptyList(), "synthetic-thread",
            "Synthetic instructions", backend, true)
        val (sent, message) = captures.single()
        assertEquals(preface, sent.preface)
        assertFalse(message.contains("SYNTHETIC_PRIVATE_SOURCE"))
        assertFalse(message.contains("synthetic-unit"))
        assertFalse(sent.library.values.any { it.contains("synthetic-unit") })
    }

    @Test fun explicitEnabledConsentStillSuppliesReceivedMeasurements() {
        val allowed = world(true)
        val text = "Analyse ma récupération, mon sommeil et mes mesures"
        val preface = AssistantConversationPrompt.contextualize(text, AssistantTurnPlanner.plan(text, allowed), allowed).facts.joinToString("\n")
        assertTrue(preface, preface.contains("Récupération disponible"))
        assertTrue(preface, preface.contains("SYNTHETIC_PRIVATE_SOURCE"))
        assertTrue(preface, preface.contains("synthetic-unit"))
    }

    @Test fun deniedAccessWithholdsDeclaredPainFromTheModelProfile() {
        val pain = Pain("synthetic-pain", "SYNTHZONE", "gauche", 6, AssistantTestProfile.NOW - 1_000, "course", emptySet(), redFlag = true)
        val denied = world(false).copy(pain = listOf(pain))
        assertTrue(AssistantModelPrivacy.sources(denied.sources).pain.isEmpty())
        assertEquals(listOf(pain), AssistantModelPrivacy.world(denied).pain) // la sécurité locale garde la douleur
        val profile = AthleteContext.compose("j'ai mal, que faire aujourd'hui ?", AssistantModelPrivacy.sources(denied.sources), 1600, denied.now, denied.zone)
        assertFalse(profile.contains("SYNTHZONE"))
        val allowed = world(true).copy(pain = listOf(pain))
        assertTrue(AthleteContext.compose("j'ai mal, que faire aujourd'hui ?", AssistantModelPrivacy.sources(allowed.sources), 1600, allowed.now, allowed.zone).contains("SYNTHZONE"))
    }

    @Test fun appreciationIsNotAConfirmation() {
        listOf("super", "top", "go", "exactement", "super merci").forEach { assertFalse(it, AssistantSignals.confirms(it)) }
        listOf("oui", "ok", "d'accord", "je confirme", "vas-y").forEach { assertTrue(it, AssistantSignals.confirms(it)) }
    }
}

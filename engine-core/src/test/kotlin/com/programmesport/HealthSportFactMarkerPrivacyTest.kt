package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class HealthSportFactMarkerPrivacyTest {
    @Test fun untaggedSportHealthPublicationsStayPrivateAfterConsentIsRemoved() {
        for (fact in listOf("Santé — distance : SYNTHETIC_DISTANCE", "Santé — fréquence cardiaque : SYNTHETIC_PULSE",
                "Santé — catalogue des familles importées", "santé — calories actives : SYNTHETIC_ENERGY")) {
            assertTrue(AssistantModelPrivacy.containsHealthFacts(fact))
            val turn = AssistantTurn("synthetic", "synthetic", 1, "Explique ma lecture", fact, "synthetic",
                engineFacts = listOf(fact), healthContextUsed = false,
                actions = listOf(AssistantAction(AssistantActions.ASK, "Relire", "synthetic")))
            assertTrue(AssistantModelPrivacy.automaticallyContainsHealth(turn))
            val denied = AssistantModelPrivacy.history(listOf(turn), false).single()
            assertEquals(turn.userText, denied.userText)
            assertFalse(denied.answer.contains(fact))
            assertTrue(denied.engineFacts.isEmpty())
            assertTrue(denied.actions.isEmpty())
            assertSame(turn, AssistantModelPrivacy.history(listOf(turn), true).single())
        }
    }

    @Test fun ordinarySportFactsDoNotAcquireTheNewHealthMarker() {
        for (fact in listOf("Séance de musculation proposée", "Programme de course : repère non renseigné"))
            assertFalse(AssistantModelPrivacy.containsHealthFacts(fact))
    }
}

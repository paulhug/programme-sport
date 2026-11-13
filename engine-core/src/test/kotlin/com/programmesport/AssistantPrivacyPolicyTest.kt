package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantPrivacyPolicyTest {
    @Test fun privateAutomaticFactsProtectWindowAndReplayWithoutAHealthWordInTheQuestion() {
        val ordinary=AssistantTurn("synthetic","thread",0,"Modifie ma cible","SYNTHETIC","test").copy(healthContextUsed=false)
        val body=ordinary.copy(engineFacts=listOf("Objectif corporel — cible SYNTHETIC 73,4 kg"))
        assertTrue(AssistantPrivacyPolicy.privateTurn(body))
        assertTrue(AssistantPrivacyPolicy.visibleHealth(listOf(body),setOf(body.id)))
        assertFalse(AssistantPrivacyPolicy.visibleHealth(listOf(body),emptySet()))
        assertTrue(AssistantModelPrivacy.automaticallyContainsHealth(body))
        assertFalse(AssistantModelPrivacy.history(listOf(body),false).single().answer==body.answer)
        assertTrue(AssistantPrivacyPolicy.privateTurn(ordinary.copy(healthContextUsed=true)))
        assertFalse(AssistantPrivacyPolicy.privateTurn(ordinary))
        assertFalse(AssistantPrivacyPolicy.privateTurn(ordinary.copy(engineFacts=listOf("Objectif performance — courir 5 km"))))
        assertTrue(AssistantPrivacyPolicy.privateTurn(ordinary.copy(engineFacts=listOf("Méthode — ${AssistantHealthMetricAnalysis.VERSION} ; faits locaux"))))
    }
    @Test fun generalConversationShareableButPersonalHealthRemainsProtected() {
        assertFalse(AssistantPrivacyPolicy.privateQuestion("Explique la photosynthèse"))
        assertFalse(AssistantPrivacyPolicy.privateQuestion("Comment fonctionne le sommeil ?"))
        assertTrue(AssistantPrivacyPolicy.privateQuestion("Compare mon sommeil"))
        val turn=AssistantTurn("synthetic","synthetic-thread",0,"Compare mon sommeil","SYNTHETIC","test")
        assertTrue(AssistantPrivacyPolicy.visibleHealth(listOf(turn),null))
        assertFalse(AssistantPrivacyPolicy.visibleHealth(listOf(turn),setOf("other")))
        assertTrue(AssistantPrivacyPolicy.privateTurn(turn.copy(userText="Explique",engineFacts=listOf(AssistantHealthMetricAnalysis.VERSION))))
    }
}

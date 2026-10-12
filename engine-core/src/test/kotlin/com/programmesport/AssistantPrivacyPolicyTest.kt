package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantPrivacyPolicyTest {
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

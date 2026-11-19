package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class OnlineFailureMessageTest {
    @Test fun theThreadSaysWhyAndWhatToDoNext() {
        val cap = AssistantTurnRunner.onlineFailureFr(AssistantFallbackReason.ENGINE_START_FAILED, "Plafond mensuel de Mistral atteint.")
        assertTrue(cap, cap.contains("Plafond mensuel de Mistral atteint") && cap.contains("Réglages de l'Assistant"))
        val late = AssistantTurnRunner.onlineFailureFr(AssistantFallbackReason.TIMEOUT, null)
        assertTrue(late, late.contains("pas répondu à temps") && late.contains("Réessaie"))
        val net = AssistantTurnRunner.onlineFailureFr(AssistantFallbackReason.ENGINE_START_FAILED, "java.io.IOException: reset")
        assertFalse("jamais un texte technique", net.contains("IOException")); assertTrue(net.contains("connexion"))
    }
}

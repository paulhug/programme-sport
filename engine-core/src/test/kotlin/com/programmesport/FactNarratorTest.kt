package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class FactNarratorTest {
    private val facts = listOf("Prévu : Endurance fondamentale · 45 min", "Approche : « 10 km sous 50 min » · Échéance dans 12 jours")
    private val lead = "Une séance prévue aujourd'hui et une échéance qui approche."

    @Test fun aFaithfulSentenceIsKept() {
        assertEquals("Belle journée pour 45 min d'endurance : ton 10 km arrive dans 12 jours.",
            FactNarrator.accept("« Belle journée pour 45 min d'endurance : ton 10 km arrive dans 12 jours. »", facts, lead))
    }

    @Test fun aNumberAbsentFromTheFactsIsRejected() {
        assertNull(FactNarrator.accept("Vise 5:10/km sur tes 45 min aujourd'hui.", facts, lead))
        assertNull(FactNarrator.accept("Plus que 11 jours avant ton 10 km.", facts, lead))
    }

    @Test fun listsQuestionsLengthAndPrescriptionsAreRejected() {
        assertNull(FactNarrator.accept("- 45 min\n- 12 jours", facts, lead))
        assertNull(FactNarrator.accept("Prêt pour tes 45 min ?", facts, lead))
        assertNull(FactNarrator.accept("x".repeat(FactNarrator.MAX_CHARS + 1), facts, lead))
        assertNull(FactNarrator.accept("Tu dois absolument courir tes 45 min.", facts, lead))
        assertNull(FactNarrator.accept("   ", facts, lead))
    }

    @Test fun theKeyChangesOnlyWithTheFacts() {
        val k = FactNarrator.key(FactNarrator.Scene.MORNING, facts, lead)
        assertEquals(k, FactNarrator.key(FactNarrator.Scene.MORNING, facts.toList(), lead))
        assertNotEquals(k, FactNarrator.key(FactNarrator.Scene.MORNING, facts + "Arrivé : Hier : Course", lead))
        assertNotEquals(k, FactNarrator.key(FactNarrator.Scene.SESSION_REVIEW, facts, lead))
    }

    @Test fun theMessageCarriesTheFactsAndTheEngineSentence() {
        val m = FactNarrator.message(facts, lead)
        assertTrue(m.contains("- Prévu : Endurance fondamentale · 45 min")); assertTrue(m.contains(lead))
    }
}

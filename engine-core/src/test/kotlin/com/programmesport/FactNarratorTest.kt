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

    @Test fun aHealthReadingNeverDiagnoses() {
        val sleep = listOf("Sommeil : 6 h 40 cette nuit, sous ta moyenne de 7 h 20", "Fréquence cardiaque au repos : 54, stable")
        val lead = "Santé ce matin"
        assertEquals("Nuit un peu plus courte que d'habitude (6 h 40), cœur au repos stable à 54.",
            FactNarrator.accept("Nuit un peu plus courte que d'habitude (6 h 40), cœur au repos stable à 54.", sleep, lead, FactNarrator.Scene.HEALTH))
        assertNull(FactNarrator.accept("Ta nuit de 6 h 40 évoque une insomnie.", sleep, lead, FactNarrator.Scene.HEALTH))
        assertNull(FactNarrator.accept("Un cœur à 54 n'a rien d'anormal.", sleep, lead, FactNarrator.Scene.HEALTH))
        assertTrue(FactNarrator.Scene.HEALTH.demanding && FactNarrator.Scene.HEALTH.health)
    }

    @Test fun theWeekStoryMayBeLongerButStillFaithful() {
        val week = listOf("3 séances réalisées sur 4 prévues", "Endurance : 2 sorties, 18 km au total")
        val story = "Trois séances sur quatre cette semaine, dont 2 sorties d'endurance pour 18 km. Une semaine régulière, sans excès."
        assertEquals(story, FactNarrator.accept(story, week, "Semaine revue", FactNarrator.Scene.WEEK))
        val long = story + " Le rythme tient depuis 4 séances, et les 18 km se sont répartis sans à-coup sur la semaine entière, ce qui laisse de la marge pour la suite."
        assertTrue(long.length in (FactNarrator.MAX_CHARS + 1)..400)
        assertNull(FactNarrator.accept(long, week + "4 séances", "Semaine revue", FactNarrator.Scene.MORNING))
        assertNotNull(FactNarrator.accept(long, week + "4 séances", "Semaine revue", FactNarrator.Scene.WEEK))
        assertNull(FactNarrator.accept("Bravo pour tes 25 km cette semaine.", week, "Semaine revue", FactNarrator.Scene.WEEK))
    }

    @Test fun dailyCapsLeaveRoomForTheMorningBrief() {
        val scenes = FactNarrator.Scene.entries
        assertTrue(scenes.sumOf { it.dailyCalls } <= FactNarrator.DAILY_CALLS)
        assertFalse("le Fil et les chapitres passent par Mistral", FactNarrator.Scene.PERIOD.demanding || FactNarrator.Scene.CHAPTER.demanding)
    }
}


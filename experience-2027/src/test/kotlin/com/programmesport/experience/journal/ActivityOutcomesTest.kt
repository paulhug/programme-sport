package com.programmesport.experience.journal

import com.programmesport.ActivityState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fidélité du journal : la présentation des états suit la sémantique d'`ActivityFacts` et le vocabulaire de
 * `JournalScenes.stateFr` du laboratoire Mistral (`525746d`), recopiés ici comme ATTENDUS (pas comme code).
 */
class ActivityOutcomesTest {
    /** `JournalScenes.stateFr` à `525746d` : le journal et les autres écrans disent le même mot. */
    private val journal = mapOf("COMPLETED" to "réalisée", "PLANNED" to "planifiée", "PROPOSED" to "proposée", "STARTED" to "commencée",
        "PARTIAL" to "partiellement réalisée", "ABANDONED" to "abandonnée", "CANCELLED" to "annulée")

    @Test fun everyCurrentStateIsPresentedAndNoUnknownNameIsGuessed() {
        ActivityState.entries.forEach { assertTrue(it.name, ActivityOutcome.of(it.name) != null) }
        assertNull(ActivityOutcome.of("DONE"))
        assertEquals(7, ActivityOutcome.entries.size)
    }

    @Test fun theWordsAreTheJournalsWords() {
        ActivityOutcome.entries.filter { it != ActivityOutcome.PLANNED }.forEach { assertEquals(it.name, journal.getValue(it.name), it.labelFr) }
        // « prévue » plutôt que « planifiée » : même sens, le mot du calendrier ; la seule différence assumée.
        assertEquals("prévue", ActivityOutcome.PLANNED.labelFr)
        assertEquals(ActivityOutcome.entries.size, ActivityOutcome.entries.map { it.labelFr }.toSet().size)
    }

    /** `ActivityFacts` : isCompleted = COMPLETED ; setsAreFacts = isObserved = COMPLETED ∪ PARTIAL ; isIntent = PLANNED ∪ PROPOSED. */
    @Test fun theSemanticsAreThoseOfActivityFacts() {
        assertEquals(setOf(ActivityOutcome.COMPLETED), ActivityOutcome.entries.filter { it.countsAsSession }.toSet())
        assertEquals(setOf(ActivityOutcome.COMPLETED, ActivityOutcome.PARTIAL), ActivityOutcome.entries.filter { it.setsAreFacts }.toSet())
        assertEquals(setOf(ActivityOutcome.PLANNED, ActivityOutcome.PROPOSED), ActivityOutcome.entries.filter { it.intent }.toSet())
        assertFalse("une intention n'est jamais une ligne du réalisé", ActivityOutcome.entries.any { it.intent && it.inHistory })
        assertTrue("un abandon reste lisible dans l'histoire", ActivityOutcome.ABANDONED.inHistory)
        assertFalse("une annulation ne compte nulle part", ActivityOutcome.CANCELLED.inHistory || ActivityOutcome.CANCELLED.setsAreFacts)
    }

    @Test fun aGuidedSessionIsCompletedPartialOrAbandoned() {
        assertEquals(ActivityOutcome.COMPLETED, ActivityOutcome.ofGuidedSession(true, 0))
        assertEquals(ActivityOutcome.PARTIAL, ActivityOutcome.ofGuidedSession(false, 2))
        assertEquals(ActivityOutcome.ABANDONED, ActivityOutcome.ofGuidedSession(false, 0))
    }

    /** Les compteurs ne fusionnent jamais les états : une partielle n'est pas une séance réalisée, un abandon n'est rien. */
    @Test fun countersNeverMergeStates() {
        val c = ActivityOutcome.COMPLETED; val p = ActivityOutcome.PARTIAL; val a = ActivityOutcome.ABANDONED
        assertEquals("Aucune séance cette semaine", ActivityOutcome.countFr(emptyList(), "cette semaine"))
        assertEquals("Aucune séance réalisée cette semaine", ActivityOutcome.countFr(listOf(a), "cette semaine"))
        assertEquals("Aucune séance réalisée entièrement cette semaine · 1 partielle", ActivityOutcome.countFr(listOf(p, a), "cette semaine"))
        assertEquals("1 séance réalisée cette semaine · 2 partielles", ActivityOutcome.countFr(listOf(c, p, p, a), "cette semaine"))
        assertEquals("3 séances guidées réalisées cette semaine", ActivityOutcome.countFr(listOf(c, c, c, a), "cette semaine", "séance guidée", "séances guidées"))
        assertEquals("une proposition n'est jamais comptée", "Aucune séance cette semaine",
            ActivityOutcome.countFr(listOf(ActivityOutcome.PROPOSED, ActivityOutcome.PLANNED), "cette semaine"))
    }
}

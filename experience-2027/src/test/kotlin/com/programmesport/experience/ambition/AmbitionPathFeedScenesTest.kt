package com.programmesport.experience.ambition

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AmbitionPathFeedScenesTest {
    private val at = 1_800_000_000_000L
    private fun fact(id: String, decision: PathDecision) = AmbitionPathDecisionFact("event-$id", at,
        HeldPathDecision(id, "proposal-$id", decision, at - 1000, "facts", "a".repeat(64), "SYNTHETIC · décision explicite"))

    @Test fun decisionsKeepCanonicalOrderWhenDatesAreEqualAndNeverBecomeSportingProgress() {
        val input = listOf(fact("1", PathDecision.ADOPT), fact("2", PathDecision.KEEP_CURRENT),
            fact("3", PathDecision.RECONFIRM_CURRENT), fact("4", PathDecision.ADOPT))
        val rows = AmbitionPathFeedScenes.decisions("goal", "SYNTHETIC · ambition", input, ZoneId.of("Pacific/Honolulu"))
        assertEquals(listOf(AmbitionPathDecisionKind.ADOPTED, AmbitionPathDecisionKind.KEPT,
            AmbitionPathDecisionKind.RECONFIRMED, AmbitionPathDecisionKind.REVISED), rows.map { it.kind })
        assertEquals(input.map { it.eventRevision }, rows.map { it.eventRevision })
        assertTrue(rows.all { it.at == at && it.goalId == "goal" })
        assertEquals(4, rows.map { it.key }.distinct().size)
        assertEquals("Tu as adopté le chemin révisé. Tes séances prévues n'ont pas bougé.", rows.last().detailFr)
    }

    @Test fun survivingHistoryIsRebuiltIdempotentlyAndUndoDoesNotLeaveARevision() {
        val adopted = fact("1", PathDecision.ADOPT)
        val revision = fact("2", PathDecision.ADOPT)
        fun project(input: List<AmbitionPathDecisionFact>) = AmbitionPathFeedScenes.decisions("goal", "Ambition", input, ZoneId.of("UTC"))
        assertEquals(project(listOf(adopted, revision)), project(listOf(adopted, revision)))
        assertEquals(listOf("1"), project(listOf(adopted)).map { it.decisionId })
        assertTrue(project(emptyList()).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun aRepeatedCanonicalDecisionIsNotSilentlyPromotedToAnotherRevision() {
        val fact = fact("1", PathDecision.ADOPT)
        AmbitionPathFeedScenes.decisions("goal", "Ambition", listOf(fact, fact.copy(eventRevision = "business-edit")), ZoneId.of("UTC"))
    }
}

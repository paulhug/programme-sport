package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Une remarque du moteur déterministe ne perd pas sa valeur parce que c'est le modèle qui a
 * répondu — sauf une : « rien n'a été reconnu », qui ne dit plus rien d'utile derrière une
 * question de culture générale.
 *
 * Ce test fixe la frontière. Le premier jet du cycle 0.38 vidait toutes les remarques quand
 * aucune intention n'était reconnue, ce qui aurait fait disparaître un avertissement légitime
 * — un chrono invraisemblable, un objectif introuvable — derrière une phrase du modèle.
 */
class SpokenProposalIssuesTest {

    @Test fun `a message with nothing to record carries only the nothing-recognised remark`() {
        val proposal = AssistantIntake.parse("Quelle est la capitale de la France ?", 0L)
        assertTrue(proposal.intents.isEmpty())
        assertEquals(listOf(AssistantIntake.NOTHING_RECOGNISED), proposal.issues)
    }

    @Test fun `an implausible target is a remark that survives, and is not that one`() {
        val proposal = AssistantIntake.parse("je veux un programme pour courir 42 km en 1 h", 0L)
        val kept = proposal.issues.filterNot { it == AssistantIntake.NOTHING_RECOGNISED }
        assertTrue("L'avertissement doit subsister", kept.isNotEmpty())
        assertTrue(kept.single().contains("record du monde"))
    }

    @Test fun `a goal that cannot be found is a remark that survives`() {
        val proposal = AssistantIntake.parse("mets l'objectif tractions en pause", 0L)
        val kept = proposal.issues.filterNot { it == AssistantIntake.NOTHING_RECOGNISED }
        assertTrue(kept.any { it.contains("introuvable") })
    }

    @Test fun `a greeting carries no remark at all`() {
        assertTrue(AssistantIntake.parse("bonjour", 0L).issues.isEmpty())
    }
}

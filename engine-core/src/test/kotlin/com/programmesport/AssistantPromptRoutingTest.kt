package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Les six messages que la recette 0.37 impose de faire passer de bout en bout, plus les cas
 * où se tromper de mode coûterait une donnée.
 */
class AssistantPromptRoutingTest {

    private fun mode(text: String, intents: Int = 0) = AssistantPromptRouting.modeFor(text, intents)

    @Test fun `small talk goes to the conversation prompt`() {
        assertEquals(AssistantPromptMode.CONVERSATION, mode("Bonjour, comment vas-tu ?"))
        assertEquals(AssistantPromptMode.CONVERSATION, mode("Bonjour"))
        assertEquals(AssistantPromptMode.CONVERSATION, mode("merci beaucoup"))
    }

    @Test fun `general knowledge goes to the conversation prompt`() {
        assertEquals(AssistantPromptMode.CONVERSATION, mode("Quelle est la capitale de la France ?"))
    }

    @Test fun `an arithmetic question about pace stays conversational`() {
        assertEquals(
            AssistantPromptMode.CONVERSATION,
            mode("Si je cours 5 km en 30 minutes, quelle est mon allure moyenne ?"),
        )
    }

    @Test fun `a follow-up question stays conversational`() {
        assertEquals(AssistantPromptMode.CONVERSATION, mode("Et sur 10 km, ça donnerait quoi ?"))
    }

    @Test fun `a deterministic intent always wins over the question mark`() {
        // « J'ai mal à l'épaule, je peux m'entraîner ? » porte une douleur à proposer : la
        // traiter comme une question de culture générale perdrait le signalement.
        assertEquals(AssistantPromptMode.EXTRACTION, mode("J'ai mal à l'épaule, je peux m'entraîner ?", intents = 1))
    }

    @Test fun `the recette sentence with several constraints asks for extraction`() {
        val text = "J’ai mal à la hanche et à l’épaule gauche mais je veux quand même m’entraîner aujourd’hui."
        val parsed = AssistantIntake.parse(text, 0L)
        assertEquals(AssistantPromptMode.EXTRACTION, mode(text, parsed.intents.size))
    }

    @Test fun `an explicit action verb asks for extraction even in question form`() {
        assertEquals(AssistantPromptMode.EXTRACTION, mode("Peux-tu ouvrir mon programme de course ?"))
        assertEquals(AssistantPromptMode.EXTRACTION, mode("Supprime cet objectif ?"))
    }

    @Test fun `a plain declarative sentence stays on extraction by default`() {
        assertEquals(AssistantPromptMode.EXTRACTION, mode("Hier soir séance tranquille au parc"))
    }

    @Test fun `an empty-looking message never crashes the router`() {
        assertEquals(AssistantPromptMode.CONVERSATION, mode("..."))
    }
}

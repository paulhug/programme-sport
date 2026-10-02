package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ce qui part au modèle dans la conversation persistante : court, stable, et suffisant. */
class AssistantConversationPromptTest {

    private val profile = AssistantTestProfile
    private val instructions = ContentPack.assistantChatInstructions()
    private fun preface() = AssistantConversationPrompt.preface(instructions, profile.world().sources, profile.NOW, profile.zone)

    @Test
    fun `les instructions restent courtes, parce qu elles sont preremplies a chaque ouverture`() {
        // 5 038 caractères pour le contrat d'extraction de la 0.41 : c'est l'ordre de grandeur
        // qu'un petit modèle sur processeur mettait des dizaines de secondes à lire, à chaque tour.
        assertTrue("${instructions.length} caractères", instructions.length <= 1200)
        assertFalse("plus aucun contrat JSON demandé au modèle", instructions.contains("{\"tools\""))
    }

    @Test
    fun `la preface porte le profil, une seule fois`() {
        val p = preface()
        assertTrue(p, p.contains("hanche"))
        assertTrue(p, p.contains("10 km"))
        assertTrue("la préface reste bornée : ${p.length}", p.length <= instructions.length + AssistantConversationPrompt.PROFILE_CHARACTERS + 4)
    }

    @Test
    fun `un tour sans calcul n envoie que le message`() {
        val plan = AssistantTurnPlanner.plan("Bonjour, comment vas-tu ?", profile.world())
        assertEquals("Bonjour, comment vas-tu ?", AssistantConversationPrompt.turn("Bonjour, comment vas-tu ? ", plan))
    }

    @Test
    fun `un tour avec calcul joint le bloc du moteur`() {
        val plan = AssistantTurnPlanner.plan("Combien de temps pour 15 km à 4:33/km ?", profile.world())
        val turn = AssistantConversationPrompt.turn("Combien de temps pour 15 km à 4:33/km ?", plan)
        assertTrue(turn, turn.contains("MOTEUR :"))
        assertTrue(turn, turn.contains("1 h 08 min 15 s"))
    }

    @Test
    fun `la reprise rejoue les derniers echanges avec leurs calculs`() {
        val turns = (1..6).map { i ->
            profile.turn("message $i", answer = "réponse $i").copy(engineFacts = if (i == 6) listOf("Calcul exact du moteur : x") else emptyList())
        }
        val replay = AssistantConversationPrompt.replay(turns)
        assertEquals(AssistantConversationPrompt.REPLAYED_TURNS, replay.size)
        assertEquals("message 3", replay.first().first)
        assertTrue(replay.last().first.contains("MOTEUR"))
    }

    @Test
    fun `le chiffre du moteur d un tour precedent reste citable`() {
        val previous = listOf(profile.turn("Combien de temps pour 15 km à 4:33/km ?", "1 h 08 min 15 s.")
            .copy(engineFacts = listOf("Calcul exact du moteur : 1 h 08 min 15 s")))
        val plan = AssistantTurnPlanner.plan("Et c'est bien ?", profile.world(), previous)
        val grounding = AssistantConversationPrompt.grounding(preface(), previous, "Et c'est bien ?", plan)
        val r = AssistantReplyGuard.review("Oui, 1 h 08 min 15 s est un bon temps pour 15 km.", grounding)
        assertTrue(r.checks.toString(), r.usable)
    }

    @Test
    fun `une preface changee change la cle de conversation`() {
        val a = AssistantConversationPrompt.key("conv", preface())
        val b = AssistantConversationPrompt.key("conv", preface() + " ")
        assertNotEquals(a, b)
        assertEquals(a, AssistantConversationPrompt.key("conv", preface()))
    }
}

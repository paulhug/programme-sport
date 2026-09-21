package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * L'invariant qui manquait : un profil doit pouvoir contenir ce qu'on lui envoie.
 *
 * Le profil Équilibré déclarait `maxNumTokens = 1536` alors que les seules instructions
 * système de l'assistant en pesaient plus de deux mille. Aucun message ne pouvait donc tenir
 * dans le contexte, et le symptôme observé — l'Assistant retombe toujours sur le moteur
 * déterministe pendant que le test brut répond en neuf secondes — était mécaniquement
 * inévitable. Ces tests portent sur les **vraies** valeurs du produit, pas sur des constantes
 * recopiées : ils échouent si quelqu'un rétrécit un profil ou allonge un prompt.
 */
class AssistantPromptBudgetTest {

    private val toolInstructions = ContentPack.assistantInstructions()
    private val conversationInstructions = ContentPack.assistantConversationInstructions()

    @Test fun `every profile can hold the real tool instructions plus a real question`() {
        InferenceBudgets.all.forEach { budget ->
            assertNull(
                "Le profil ${budget.id} ne peut pas contenir les instructions d'outils",
                AssistantPromptBudget.refusal(budget, toolInstructions.length),
            )
        }
    }

    @Test fun `every profile holds the conversation instructions with room to spare`() {
        InferenceBudgets.all.forEach { budget ->
            val room = AssistantPromptBudget.requestCharacterBudget(budget, conversationInstructions.length)
            assertTrue(
                "Le profil ${budget.id} ne laisse que $room caractères en conversation",
                room >= 3000,
            )
        }
    }

    @Test fun `the conversation prompt is far smaller than the extraction prompt`() {
        // C'est tout l'intérêt du mode conversation : la préchauffe d'un tour de bavardage ne
        // doit pas coûter le prix d'un tour d'extraction.
        assertTrue(conversationInstructions.length * 3 < toolInstructions.length)
    }

    @Test fun `a window smaller than the instructions is refused with an actionable sentence`() {
        val tiny = InferenceBudget("minuscule", "Minuscule", "", 512, 128, 30_000)
        val refusal = AssistantPromptBudget.refusal(tiny, toolInstructions.length)
        assertNotNull(refusal)
        assertTrue(refusal!!.contains("Minuscule"))
        assertTrue(refusal.contains("Paramètres"))
    }

    @Test fun `the token estimate is pessimistic compared with the reporting one`() {
        // Sous-estimer les jetons d'une entrée revient à déborder la fenêtre : c'est le défaut
        // corrigé. L'estimateur de budget doit donc toujours compter au moins autant que celui
        // qui décrit une sortie observée.
        listOf(1, 10, 100, 6745, 24000).forEach { characters ->
            assertTrue(
                "$characters caractères",
                AssistantPromptBudget.tokensFor(characters) >= RawInferenceReport.estimateTokens(characters),
            )
        }
    }

    @Test fun `the request budget reserves the output tokens`() {
        val budget = InferenceBudgets.BALANCED
        val room = AssistantPromptBudget.requestCharacterBudget(budget, 0)
        val total = AssistantPromptBudget.tokensFor(room) + budget.maxOutputToken +
            AssistantPromptBudget.TEMPLATE_OVERHEAD_TOKENS
        assertTrue("Le budget de requête empiète sur la réponse", total <= budget.maxNumTokens)
    }
}

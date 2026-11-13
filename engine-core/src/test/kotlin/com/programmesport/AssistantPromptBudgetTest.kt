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

/**
 * Le même invariant, appliqué au **catalogue** et non plus seulement aux profils.
 *
 * La 0.38 a découvert que la fenêtre accordée était plus petite que les instructions envoyées,
 * et en a tiré une règle : vérifier d'abord que ce qu'on envoie tient dans ce qu'on accorde.
 * Cette règle ne portait que sur les trois profils mémoire. Ce cycle ajoute des modèles dont
 * la fenêtre est bornée par le **fichier** — `…_ekv1280` ne discute pas — et la règle doit donc
 * porter aussi sur eux : ajouter au catalogue un modèle qui ne peut par construction contenir
 * aucune conversation doit faire échouer la suite, pas décevoir une recette.
 */
class LocalModelWindowTest {

    private val conversationInstructions = ContentPack.assistantConversationInstructions()
    private val toolInstructions = ContentPack.assistantInstructions()

    private fun effective(card: LocalModelCard): InferenceBudget =
        InferenceBudgets.clampTo(InferenceBudgets.byId(card.suggestedBudgetId), card.maxContextTokens)

    @Test fun `tout modele installable peut contenir une vraie conversation`() {
        LocalModels.installable().forEach { card ->
            val budget = effective(card)
            assertNull(
                "« ${card.title} » ne peut contenir aucune conversation : " +
                    "fenêtre ${budget.maxNumTokens}, instructions ${conversationInstructions.length} caractères.",
                AssistantPromptBudget.refusal(budget, conversationInstructions.length),
            )
        }
    }

    /**
     * L'extraction structurée, elle, n'est PAS exigée de tous : un modèle trop petit pour ses
     * instructions bascule en conversation et le dit. Ce cas ne vérifie donc pas qu'ils y
     * arrivent tous — il vérifie que **la carte annonce d'avance** ceux qui n'y arriveront pas,
     * pour qu'aucune recette n'ait à le découvrir.
     */
    @Test fun `un modele trop court pour l'extraction l'annonce dans son blocage`() {
        LocalModels.installable().forEach { card ->
            val fits = AssistantPromptBudget.fits(effective(card), toolInstructions.length)
            if (!fits) {
                assertTrue(
                    "« ${card.title} » ne peut pas faire d'extraction structurée et ne le dit " +
                        "nulle part : blocage = « ${card.blocker} »",
                    card.blocker.contains("extraction", ignoreCase = true),
                )
            }
        }
    }

    @Test fun `ramener un profil ne fait rien quand il tient deja`() {
        val balanced = InferenceBudgets.BALANCED
        assertEquals(balanced, InferenceBudgets.clampTo(balanced, 4096))
        assertEquals(balanced, InferenceBudgets.clampTo(balanced, balanced.maxNumTokens))
    }

    @Test fun `ramener un profil garde une sortie utilisable`() {
        val reduced = InferenceBudgets.clampTo(InferenceBudgets.FULL, 1280)
        assertEquals(1280, reduced.maxNumTokens)
        assertTrue("la sortie doit rester utilisable : ${reduced.maxOutputToken}", reduced.maxOutputToken >= 96)
        assertTrue(reduced.maxOutputToken < reduced.maxNumTokens)
        assertTrue(
            "le profil ramené doit dire qu'il l'a été",
            reduced.description.contains("Ramené à 1280"),
        )
    }

    @Test fun `un chargement lent n est pas le delai d un tour`() {
        InferenceBudgets.all.forEach { budget ->
            val load = InferenceBudgets.coldLoadTimeoutMs(budget)
            assertTrue("$load doit couvrir un tour de ${budget.turnTimeoutMs}", load > budget.turnTimeoutMs)
            assertTrue(load in 120_000..240_000)
            val wait = InferenceBudgets.requestTimeoutMs(budget)
            assertTrue(wait > load * 2 + budget.turnTimeoutMs)
        }
        assertEquals(1024, InferenceBudgets.FULL.maxOutputToken)
        assertTrue(InferenceBudgets.FULL.maxOutputToken > InferenceBudgets.BALANCED.maxOutputToken)
    }

    /** Le recommandé se propose ; le défaut ne bouge pas. Une installation existante en dépend. */
    @Test fun `le defaut reste le modele a empreinte epinglee`() {
        assertEquals(ModelTrust.PINNED, LocalModels.default.trust)
        assertEquals("gemma4-e4b", LocalModels.default.id)
        assertTrue(LocalModels.recommended.installable)
        // Le facteur trois qui figurait ici était arbitraire : il avait été écrit quand le
        // recommandé pesait 584 Mo, et il interdisait de recommander un modèle choisi pour sa
        // compétence mesurée plutôt que pour sa légèreté. La règle réelle est plus simple et
        // plus juste : proposer le recommandé ne doit jamais coûter PLUS que subir le défaut.
        // D-26 (banc du 31/10) : le recommandé EST le défaut, Gemma 4 E4B, plus juste que E2B.
        assertTrue(
            "le recommandé (${LocalModels.recommended.id}) ne doit pas coûter plus que le défaut",
            LocalModels.recommended.approximateBytes <= LocalModels.default.approximateBytes,
        )
    }

    /** Un identifiant en double rendrait `byId` arbitraire et un choix stocké instable. */
    @Test fun `les identifiants du catalogue sont uniques`() {
        assertEquals(LocalModels.all.size, LocalModels.all.map { it.id }.toSet().size)
    }

    /** Une carte installable sans URL est un bouton qui ne peut rien faire. */
    @Test fun `tout modele installable a une adresse de telechargement`() {
        LocalModels.installable().forEach { card ->
            assertTrue("« ${card.title} » n'a pas d'adresse", card.downloadUrl()?.startsWith("https://") == true)
            assertTrue("« ${card.title} » n'a pas de nom de fichier", card.filename.contains('.'))
        }
    }
}

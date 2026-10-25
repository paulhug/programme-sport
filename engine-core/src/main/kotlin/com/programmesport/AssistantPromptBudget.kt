package com.programmesport

/**
 * How much text one turn may actually send to the local model.
 *
 * ## Pourquoi ce fichier existe
 *
 * Le test brut de la 0.37 a etabli sur Galaxy que le modele fonctionne : charge, repond,
 * termine, en 8,7 a 12,8 s. L'Assistant, lui, continuait de retomber sur le moteur
 * deterministe. La difference entre les deux chemins n'etait pas le modele : c'etait la
 * taille de ce qu'on lui envoyait.
 *
 *  · le test brut envoie une invite nue — une dizaine de jetons ;
 *  · l'Assistant envoie les instructions systeme (6 745 caracteres, soit plus de 2 000 jetons
 *    en francais accentue) **plus** une requete JSON plafonnee a 24 000 caracteres.
 *
 * Or le profil Equilibre declarait `maxNumTokens = 1536` : la fenetre de contexte entiere
 * etait plus petite que les seules instructions systeme, avant meme la requete et avant de
 * reserver les 768 jetons de sortie. Aucun reglage de delai ne pouvait rattraper cela, et
 * c'est pourquoi trois cycles d'ajustement de garde-fous n'ont rien change.
 *
 * Le calcul vit ici, en fonction pure, pour deux raisons : il est verifiable par des tests
 * avec les vraies valeurs du produit, et l'invariant « chaque profil peut contenir les vraies
 * instructions systeme » devient un test qui echoue au lieu d'un appareil qui ne repond pas.
 */
object AssistantPromptBudget {

    /**
     * Jetons estimes pour [characters], deliberement pessimiste.
     *
     * [RawInferenceReport.estimateTokens] compte 4 caracteres par jeton : c'est la bonne
     * approximation pour *decrire* une sortie observee. Pour *budgeter* une entree, se
     * tromper dans ce sens revient a depasser la fenetre — exactement le defaut corrige ici.
     * Le francais accentue, ponctue et rempli d'identifiants JSON tourne plutot autour de
     * trois caracteres par jeton, et une marge est prise sur cette base.
     */
    const val CHARACTERS_PER_TOKEN = 3

    /** Marge fixe pour les jetons de structure du gabarit de conversation (roles, separateurs). */
    const val TEMPLATE_OVERHEAD_TOKENS = 64

    fun tokensFor(characters: Int): Int =
        if (characters <= 0) 0 else (characters + CHARACTERS_PER_TOKEN - 1) / CHARACTERS_PER_TOKEN

    /**
     * Nombre de caracteres que la requete peut occuper sous [budget], les instructions
     * systeme etant deja comptees, ou une valeur <= 0 si le profil ne peut rien contenir.
     *
     * La sortie est reservee : un profil qui laisserait la requete manger la place de la
     * reponse produirait une generation tronquee, c'est-a-dire un JSON invalide et un repli
     * — le meme symptome par un autre chemin.
     */
    fun requestCharacterBudget(budget: InferenceBudget, systemCharacters: Int): Int {
        val free = budget.maxNumTokens - budget.maxOutputToken - TEMPLATE_OVERHEAD_TOKENS -
            tokensFor(systemCharacters)
        return free * CHARACTERS_PER_TOKEN
    }

    /**
     * Sortie d'une réponse courte (trois phrases, [AssistantBrevity.MAX_ITEMS]) : environ
     * 90 jetons en français, doublés par prudence pour ne jamais couper la troisième phrase.
     */
    const val BRIEF_OUTPUT_TOKENS = 192

    /** Jetons de sortie à demander pour un tour : [BRIEF_OUTPUT_TOKENS] sauf détail demandé, jamais plus que le profil. */
    fun outputTokens(budget: InferenceBudget, detail: Boolean): Int =
        if (detail) budget.maxOutputToken else minOf(budget.maxOutputToken, BRIEF_OUTPUT_TOKENS)

    /** Un profil est utilisable si, instructions systeme comprises, il reste de quoi poser
     *  une vraie question. En dessous, l'annoncer vaut mieux que d'attendre un delai. */
    const val MINIMUM_USABLE_REQUEST_CHARACTERS = 600

    fun fits(budget: InferenceBudget, systemCharacters: Int): Boolean =
        requestCharacterBudget(budget, systemCharacters) >= MINIMUM_USABLE_REQUEST_CHARACTERS

    /**
     * Pourquoi ce profil ne peut pas servir, en francais, ou `null` s'il convient.
     *
     * Ce message est destine a l'utilisateur : il dit quoi faire (changer de profil), pas
     * quel champ est trop grand.
     */
    fun refusal(budget: InferenceBudget, systemCharacters: Int): String? {
        if (fits(budget, systemCharacters)) return null
        // Texte affiché : les accents sont obligatoires ici, contrairement aux commentaires.
        return "Le profil « ${budget.title} » réserve une fenêtre de ${budget.maxNumTokens} jetons, " +
            "trop courte pour les instructions de l'assistant et votre message. " +
            "Choisissez un profil plus large dans Paramètres → Assistant local."
    }
}

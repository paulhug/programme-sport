package com.programmesport

/**
 * Which of the two conversations with the local model a message deserves.
 *
 * ## Pourquoi deux modes
 *
 * Jusqu'a la 0.37 il n'y en avait qu'un : chaque message, « Bonjour » compris, partait avec
 * l'integralite des instructions d'extraction — plus de deux mille jetons de definitions
 * d'outils — et devait revenir en JSON strict. Sur l'appareil de recette, le modele genere
 * autour de onze jetons par seconde ; la seule prechauffe de ce prompt consommait donc le
 * budget du tour avant que la premiere reponse ne commence. Le test brut, lui, envoyait une
 * dizaine de jetons et repondait en neuf secondes. Le modele n'etait pas en cause : la taille
 * de ce qu'on lui envoyait l'etait.
 *
 * [CONVERSATION] envoie un prompt court et attend du texte : c'est ce qui rend « Bonjour,
 * comment vas-tu ? » et « Quelle est la capitale de la France ? » reellement repondus par le
 * modele. [EXTRACTION] garde le prompt complet et le JSON, parce qu'un message qui touche au
 * journal doit passer par la revue et les identifiants canoniques.
 *
 * ## Ce que le choix ne peut pas casser
 *
 * Se tromper vers [CONVERSATION] ne fait perdre aucune donnee : le moteur deterministe
 * ([AssistantIntake.parse]) analyse le message de toute facon, et c'est lui qui propose les
 * ecritures. Le mode ne decide que de ce qu'on demande au modele, jamais de ce qui est
 * enregistre. La regle par defaut reste malgre tout [EXTRACTION], parce qu'une phrase
 * declarative peut porter un fait a consigner.
 */
enum class AssistantPromptMode { CONVERSATION, EXTRACTION }

object AssistantPromptRouting {

    /** Verbes qui demandent une action sur les donnees ou la navigation, pas une reponse. */
    private val actionVerbs = setOf(
        "ouvre", "ouvrir", "affiche", "afficher", "montre", "montrer", "accede", "acceder", "va",
        "enregistre", "enregistrer", "note", "noter", "ajoute", "ajouter", "cree", "creer",
        "supprime", "supprimer", "efface", "effacer", "archive", "archiver", "modifie", "modifier",
        "renomme", "renommer", "pause", "suspends", "suspendre", "stoppe", "stopper", "reprends",
        "planifie", "planifier", "programme", "programmer", "corrige", "corriger",
    )

    /** Mots interrogatifs qui ouvrent une question meme sans point d'interrogation. */
    private val interrogatives = setOf(
        "quelle", "quel", "quelles", "quels", "qui", "quoi", "comment", "pourquoi", "combien",
        "ou", "quand", "est", "peux", "peut", "sais", "saurais", "pourrais", "explique",
        "expliques", "dis", "raconte", "parle",
    )

    /**
     * Le mode d'un message, connaissant le nombre d'intentions que le moteur deterministe y a
     * deja reconnues.
     *
     * L'ordre des regles est le fond du sujet : une intention deterministe l'emporte sur la
     * forme interrogative, sans quoi « J'ai mal a l'epaule, je peux m'entrainer ? » serait
     * traite comme une question de culture generale et la douleur ne serait jamais proposee
     * a l'enregistrement.
     */
    fun modeFor(text: String, deterministicIntents: Int): AssistantPromptMode {
        if (deterministicIntents > 0) return AssistantPromptMode.EXTRACTION
        val tokens = MemoryQuery.tokens(text, 4000)
        if (tokens.isEmpty()) return AssistantPromptMode.CONVERSATION
        if (tokens.any { it in actionVerbs }) return AssistantPromptMode.EXTRACTION
        if (text.trimEnd().endsWith("?")) return AssistantPromptMode.CONVERSATION
        if (tokens.first() in interrogatives) return AssistantPromptMode.CONVERSATION
        if (AssistantIntake.isGreetingOrHelp(text)) return AssistantPromptMode.CONVERSATION
        return AssistantPromptMode.EXTRACTION
    }
}

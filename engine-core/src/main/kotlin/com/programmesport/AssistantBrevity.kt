package com.programmesport

/**
 * Réponses courtes par défaut : trois phrases ou trois éléments au plus.
 *
 * Sur téléphone, une réponse de vingt lignes se lit mal et cache l'essentiel. La personne
 * obtient le détail quand elle le demande (« détaille », « explique », « pourquoi », « tout ») ;
 * sinon l'Assistant répond à la question, puis s'arrête. Le texte retiré reste disponible : il
 * suffit de le demander.
 *
 * Ce qui n'est jamais raccourci : un résultat Santé calculé, une consigne de douleur ou de
 * triage, une prescription exacte. Ces textes sont affichés tels que le moteur les a produits.
 */
object AssistantBrevity {

    const val MAX_ITEMS = 3

    /** Ajouté quand une réponse a été raccourcie : la suite existe, il suffit de la demander. */
    const val MORE_HINT = "Dis « détaille » pour la suite."

    private val DETAIL = Regex(
        "\\b(?:detaille|detailles|detailler|detaillez|en detail|le detail|les details|plus de details|" +
            "explique|expliques|expliquer|expliquez|pourquoi|toute la liste|la liste complete|en entier|" +
            "developpe|developper|developpez|en long|precisement|tous mes|toutes mes|" +
            // « tout » seul, ou demandé (« montre-moi tout ») ; pas « pas du tout » ni « tout à l'heure ».
            "(?:dis|montre|liste|affiche|donne|voir|veux)(?: moi| les| m en)? tout|tout (?:voir|afficher|lister|montrer)|^tout|tout$)\\b"
    )

    /** La personne demande-t-elle explicitement une réponse longue ? */
    fun detailRequested(text: String): Boolean =
        DETAIL.containsMatchIn(AssistantSignals.flatten(text).trimEnd('?', '.', '!', ' '))

    /** Ce que le modèle lit avant de répondre, selon que le détail est demandé ou non. */
    /**
     * D-24 / retour des bêtas (§3.5) : en ligne, la longueur suit la question. Bavarder : quelques phrases ;
     * expliquer, comparer, analyser : une vraie réponse développée. Le modèle local garde [instruction].
     */
    /** Banc du 01/11 : Claude calculait une allure de tête au lieu d'appeler le moteur. */
    const val TOOLS_INSTRUCTION = "Outils — pour une donnée de la personne ou un calcul (allure, durée, distance), appelle l'outil plutôt que de " +
        "calculer ou de supposer toi-même. Un outil « preparer_… » ne fait qu'une carte à valider : ne dis jamais que c'est fait."

    fun onlineInstruction(detail: Boolean): String = if (detail)
        "Longueur — la personne demande le détail : réponds complètement, en paragraphes courts ou en liste.\n" + TOOLS_INSTRUCTION
    else
        "Longueur — adapte-la à la question : quelques phrases pour bavarder ou une réponse simple ; jusqu'à 250 mots, " +
            "en paragraphes courts ou en liste, pour expliquer, comparer ou analyser. Commence par la réponse.\n" + TOOLS_INSTRUCTION

    fun instruction(detail: Boolean): String = if (detail)
        "Longueur — la personne demande le détail : réponds complètement, en paragraphes courts ou en liste."
    else
        "Longueur — réponds en $MAX_ITEMS phrases au plus, ou $MAX_ITEMS éléments de liste au plus. " +
            "Commence par la réponse. Ne propose ni enregistrement ni modification."

    /**
     * [items] au plus [MAX_ITEMS], puis une ligne qui dit combien il en reste et comment les voir.
     * Avec [detail], tout est rendu.
     */
    fun items(items: List<String>, detail: Boolean, noun: String): List<String> {
        if (detail || items.size <= MAX_ITEMS) return items
        val rest = items.size - MAX_ITEMS
        return items.take(MAX_ITEMS) + "… et $rest ${if (rest > 1) "autres" else "autre"} $noun, dis « tout » pour la liste."
    }

    /**
     * Le texte réduit à ses [MAX_ITEMS] premières unités (phrases, ou lignes de liste), suivi de
     * [MORE_HINT] si quelque chose a été retiré. Avec [detail], le texte est rendu tel quel.
     */
    fun limit(text: String, detail: Boolean): String {
        if (detail) return text
        val units = units(text)
        if (units.size <= MAX_ITEMS) return text
        val kept = units.take(MAX_ITEMS)
        val lists = kept.any { it.list }
        return kept.joinToString(if (lists) "\n" else " ") { it.text } + (if (lists) "\n" else " ") + MORE_HINT
    }

    /** V1.1 lot 3 : ce que [limit] a retiré de [text], dans l'ordre ; null s'il n'a rien retiré. */
    fun rest(text: String): String? {
        val units = units(text.replace(MORE_HINT, ""))
        if (units.size <= MAX_ITEMS) return null
        val left = units.drop(MAX_ITEMS)
        return left.joinToString(if (left.any { it.list }) "\n" else " ") { it.text }
    }

    /** Nombre d'unités de [text] (phrases ou éléments de liste), hors [MORE_HINT]. */
    fun count(text: String): Int = units(text.replace(MORE_HINT, "")).size

    private data class Unit(val text: String, val list: Boolean)

    private val BULLET = Regex("^\\s*(?:[-•*·]|\\d+[.)])\\s+")

    /**
     * Une fin de phrase : ponctuation forte suivie d'un blanc puis d'une majuscule, d'un chiffre ou
     * d'un guillemet. « 8 × 400 m. Puis » coupe ; « 6,5 h » et « p. ex. » ne coupent pas.
     */
    private val SENTENCE_END = Regex("(?<=[.!?…])\\s+(?=[A-ZÀÂÄÇÉÈÊËÎÏÔÖÙÛÜ0-9«\"(])")

    private fun units(text: String): List<Unit> =
        text.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }.flatMap { line ->
            if (BULLET.containsMatchIn(line)) listOf(Unit(line, list = true))
            else line.split(SENTENCE_END).map { it.trim() }.filter { it.isNotEmpty() }.map { Unit(it, list = false) }
        }

    /** Une relance courte qui demande la suite de la réponse précédente, sans nouveau sujet. */
    fun isContinuation(text: String): Boolean = Regex(
        """(?i)^\s*(d[ée]taille[sz]?|d[ée]veloppe[sz]?|continue[sz]?|vas-y|va ?s-y|la suite|et (puis|ensuite|apr[eè]s)|encore|plus de d[ée]tails?|explique(-moi)?( plus| davantage)?|pr[ée]cise|ok|oui|d'accord)\s*[.!?]*\s*$""").matches(text)
}

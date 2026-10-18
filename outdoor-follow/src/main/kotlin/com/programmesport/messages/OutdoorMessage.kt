package com.programmesport.messages

/**
 * Codes stables des messages Outdoor destinés à Claude (contrat : docs/grok/MESSAGES-CLAUDE.md).
 * Le texte français reste émis tel quel ; le code est DÉDUIT du début exact du texte (aucun changement de comportement).
 * `MessagesContractTest` vérifie l'égalité document ↔ enum et que chaque texte est réellement émis par le code.
 */
enum class OutdoorMessage(val textPrefix: String) {
    PLACE_IGN_UNAVAILABLE("Recherche IGN indisponible : résultats hors ligne seulement"),
    PLACE_IGN_UNREADABLE("Réponse IGN illisible : ignorée."),
    PLACE_NO_OFFLINE_INDEX("Index hors ligne absent : recherche limitée à la France en ligne."),
    PLACE_NO_RESULT("Aucun résultat : placez le point directement sur la carte."),
    PLACE_FRANCE_ONLY("Résultats limités à la France (IGN)."),
    PLACE_PACK_UNHEALTHY("Index hors ligne «"),
    PLACE_PACK_REJECTED_SHA("Empreinte SHA-256 différente : pack refusé"),
    GPX_TOO_MANY_TRACKS("Plus de 50 segments : la relecture par l'application refusera ce fichier"),
    GPX_TOO_MANY_POINTS("Plus de 20 000 points : la relecture par l'application refusera ce fichier"),
    GPX_RELIEF_NOT_EXPORTED("Relief échantillonné à part (IGN) non exporté"),
    GPX_GAPS_KEPT("Lacunes conservées telles quelles : aucun raccord ajouté."),
    GPX_TRANSITION_DUPLICATE("Transition(s)"),
    GPX_DISCIPLINE_MISSING("Discipline absente du fichier pour"),
    GPX_PARTS_FOREIGN("Parties d'itinéraires différents"),
    GPX_PARTS_INCOMPLETE("Parties manquantes, en double ou étrangères"),
    EXPORT_UNSTABLE("L'export GPX ne restitue pas exactement ce tracé"),
    EXPORT_LIGHTENED("Export proposé en version allégée :"),
    PRACTICABILITY_NONE("Praticabilité non évaluée : aucune source d'attributs de voie fournie."),
    PLACE_EMPTY_QUERY("Recherche vide : aucun lieu n'est proposé."),
    PLACE_HOMONYM_COMMUNES("Plusieurs communes portent exactement ce nom :");

    companion object {
        /** Code d'un message émis ; null si le texte n'appartient pas au contrat (ex. notes d'autres modules). */
        fun of(text: String): OutdoorMessage? = entries.filter { text.startsWith(it.textPrefix) }.maxByOrNull { it.textPrefix.length }
        fun codes(texts: List<String>): List<OutdoorMessage> = texts.mapNotNull(::of)
    }
}

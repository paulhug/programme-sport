package com.programmesport

/**
 * Retrouve l'objet JSON dans ce que le modele a reellement ecrit.
 *
 * ## Le defaut corrige
 *
 * [AssistantOrchestrator.decode] appelait `decodeFromString` sur la sortie brute, avec
 * `ignoreUnknownKeys = false`. Une cloture Markdown — « ```json » — ou la moindre phrase
 * avant l'accolade faisait donc echouer le decodage, et le tour entier retombait sur le
 * moteur deterministe. Les instructions systeme demandent bien un JSON nu, mais un modele
 * local de quatre milliards de parametres n'obeit pas a cette consigne a tous les coups :
 * batir le pipeline sur l'hypothese inverse revenait a faire dependre la conversation d'une
 * regle de formatage.
 *
 * ## Ce que cette tolerance n'accorde pas
 *
 * Elle porte sur **l'enveloppe**, jamais sur le contenu. Le texte extrait repart dans
 * [AssistantOrchestrator.decode], qui verifie comme avant les noms d'outils, les cles
 * d'arguments, les tailles et les types. Aucun outil inconnu, aucun argument hors schema et
 * aucune autorite supplementaire ne passe par ici : on cherche ou commence le JSON, on ne
 * decide pas ce qu'il a le droit de dire.
 */
object AssistantPlanEnvelope {

    /**
     * L'objet JSON de premier niveau contenu dans [raw], ou `null` s'il n'y en a pas.
     *
     * L'equilibrage compte les accolades hors chaine, en tenant compte de l'echappement :
     * un `}` a l'interieur d'une valeur textuelle — cas courant, les reponses citent des
     * exemples — ne doit pas fermer l'objet prematurement.
     */
    fun extract(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val start = text.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (index in start until text.length) {
            val c = text[index]
            when {
                escaped -> escaped = false
                inString && c == '\\' -> escaped = true
                c == '"' -> inString = !inString
                inString -> Unit
                c == '{' -> depth++
                c == '}' -> {
                    depth--
                    if (depth == 0) return text.substring(start, index + 1)
                }
            }
        }
        return null
    }

    /**
     * La prose du modele une fois l'objet JSON retire, ou `null` s'il ne reste rien d'utile.
     *
     * Sert au cas ou le modele repond en texte seul alors qu'un plan etait demande : plutot
     * que de perdre sa phrase et d'afficher une description deterministe, on la garde comme
     * reponse. Elle ne devient jamais un accuse d'execution — elle n'est que du texte.
     */
    fun prose(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val json = extract(text)
        val remainder = if (json == null) text else text.replace(json, " ")
        val cleaned = remainder
            .replace(Regex("```+[a-zA-Z]*"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.takeIf { it.length >= 2 }
    }
}
